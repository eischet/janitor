// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.mods.enet;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.credentials.UsernamePasswordCredential;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.env.JanitorDefaultEnvironment;
import com.eischet.janitor.modules.enet.EnetModule;
import com.eischet.janitor.toolbox.json.JsonValues;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The module "enet" against an imitated server, which checks the login and the session cookie and records the calls.
 * <p>
 * An integration test, run by failsafe from {@code mvn verify} on: the server needs a loopback connection.
 * </p>
 */
public class EnetModuleIT extends JanitorTest {

    private static final String LOCATIONS = """
            {"locations": [{"uid": "h", "name": "Home", "type": 1, "deviceUIDs": [], "childLocations": [
              {"uid": "f", "name": "Ground floor", "type": 2, "deviceUIDs": [], "childLocations": [
                {"uid": "r", "name": "Office", "type": 3, "childLocations": [], "deviceUIDs": [
                  {"deviceUID": "dim"}, {"deviceUID": "act"}, {"deviceUID": "planned"}]}]}]}]}""";

    private final List<String> calls = new CopyOnWriteArrayList<>();
    private final List<String> bodies = new CopyOnWriteArrayList<>();
    private HttpServer server;
    private String url;
    private int session;
    private boolean expireSession;

    private static String function(final String uid, final String type, final boolean active, final String value) {
        return "{\"uid\": \"" + uid + "\", \"typeID\": \"" + type + "\", \"active\": " + active
                + (value == null ? "" : ", \"currentValues\": [{\"value\": " + value + ", \"valueTypeID\": \"X\"}]") + "}";
    }

    private static String channel(final int number, final String name, final String mode, final String inputs, final String outputs) {
        return "{\"no\": " + number + ", \"channelTypeID\": \"CT\", \"active\": true, \"effectArea\": \"" + name + "\", \"inputDeviceFunctions\": [" + inputs
                + "], \"outputDeviceFunctions\": [" + outputs + "], \"deviceParameters\": [{\"typeID\": \"PT_X.APPLICATION_MODE_DUMMY\", \"active\": true, \"currentValues\": [{\"value\": \""
                + mode + "\"}]}]}";
    }

    private static String device(final String uid, final String serialNumber, final String... channels) {
        return "{\"uid\": \"" + uid + "\", \"typeID\": \"T\", \"installationArea\": \"" + uid + "\", \"metaData\": {\"serialNumber\": \"" + serialNumber
                + "\"}, \"deviceChannelConfigurationGroups\": [{\"no\": 1, \"deviceChannels\": [" + String.join(",", channels) + "]}]}";
    }

    private static final String DEVICES = "{\"devices\": [" + String.join(",",
            device("dim", "1", channel(1, "Desk", "LIGHT_DIMMING",
                    function("i-soo", "FT_INDA.SOO", true, null) + "," + function("i-asc", "FT_INDA.ASC", true, null),
                    function("o1", "FT_INDA.IOO", true, "true") + "," + function("o2", "FT_INDA.ADV", true, "35"))),
            device("act", "2",
                    channel(1, "Blind", "BLINDS",
                            function("i-mud", "FT_INBA.MUD", true, null) + "," + function("i-stop", "FT_INBA.STOP", true, null) + ","
                                    + function("i-pos", "FT_INBA.SAPBP", true, null) + "," + function("i-slat", "FT_INBA.SAPSP", false, null),
                            function("o3", "FT_INBA.CAPBP", true, "100") + "," + function("o4", "FT_INBA.CAPSP", false, "0")),
                    channel(2, "Unused", "UNUSED", function("i-x", "FT_INSA.SOO", true, null), function("o5", "FT_INSA.IOO", true, "false")),
                    channel(3, "Button", "ROCKER", "", function("o6", "FT_INGBRS.GBR", true, "0"))),
            device("planned", "", channel(1, "Later", "SWITCHING", function("i-y", "FT_INSA.SOO", true, null), ""))) + "]}";

    @BeforeEach
    void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/jsonrpc/", exchange -> {
            final String text = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            bodies.add(text);
            final Object request = JsonValues.parse(text);
            final String method = JsonValues.string(request, "method");
            final Object params = JsonValues.get(request, "params");
            final String cookie = exchange.getRequestHeaders().getFirst("Cookie");
            String error = null;
            String result = "null";
            if ("userLogin".equals(method)) {
                if ("pass".equals(JsonValues.string(params, "userPassword"))) {
                    exchange.getResponseHeaders().add("Set-Cookie", "session=" + ++session + "; Path=/");
                } else {
                    error = "{\"code\": -29000, \"message\": \"wrong password\"}";
                }
            } else if (cookie == null || !cookie.contains("session=" + session) || expireSession) {
                expireSession = false;
                error = "{\"code\": -29998, \"message\": \"not logged in\"}";
            } else {
                result = switch (method) {
                    case "getLocations" -> LOCATIONS;
                    case "getDevicesWithParameterFilter" -> DEVICES;
                    case "getSceneActionUIDs" -> "{\"sceneActionUIDs\": [{\"sceneActionUID\": \"s1\", \"sceneActionName\": \"Evening\"}, {\"sceneActionUID\": \"s2\", \"sceneActionName\": \"~LocSceneLightsOff\"}]}";
                    default -> "null";
                };
            }
            calls.add(exchange.getRequestURI().getPath().substring("/jsonrpc/".length()) + " " + method
                    + ("callInputDeviceFunction".equals(method) || "executeAction".equals(method) ? " " + describe(params) : ""));
            final byte[] body = ("{\"jsonrpc\": \"2.0\", \"id\": \"1\", " + (error == null ? "\"result\": " + result : "\"error\": " + error) + "}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
    }

    private static String describe(final Object params) {
        final List<?> values = JsonValues.list(params, "values");
        return values.isEmpty() ? JsonValues.string(params, "actionUID")
                : JsonValues.string(params, "deviceFunctionUID") + " " + JsonValues.get(values.getFirst(), "value") + " " + JsonValues.string(values.getFirst(), "valueTypeID");
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private record Login(String name, String username, String password) implements UsernamePasswordCredential {
    }

    private String run(final String script) throws Exception {
        return evaluate("import enet;\n" + script, env -> {
            env.addModule(EnetModule.REGISTRATION);
            ((JanitorDefaultEnvironment) env).setCredentialProvider((process, name) -> "ENET".equals(name) ? new Login(name, "me", "pass") : null);
        }, globals -> globals.bind("url", url)).janitorToString();
    }

    private String withServer(final String script) throws Exception {
        return run("server = enet.connect(url, {credential: \"ENET\"});\n" + script);
    }

    @Test
    void readsChannelsAndScenes() throws Exception {
        assertEquals("[Desk, Blind]", withServer("return server.channels().map(c -> c.name);"));
        assertEquals("[dim-1, dimmer, Office, Ground floor, true, 35, null]",
                withServer("c = server.channel(\"desk\"); return [c.id, c.kind, c.room, c.floor, c.on, c.brightness, c.position];"));
        assertEquals("[blind, null, null, 100, null]",
                withServer("c = server.channel(\"act-1\"); return [c.kind, c.on, c.brightness, c.position, c.slats];"));
        assertEquals("[Evening]", withServer("return server.scenes().filter(s -> not s.automatic).map(s -> s.name);"));
    }

    @Test
    void sendsCommandsAndLogsOutAtTheEnd() throws Exception {
        withServer("""
                desk = server.channel("Desk");
                desk.turnOn();
                desk.dim(40);
                desk.dim(0);
                blind = server.channel("Blind");
                blind.down();
                blind.up();
                blind.stop();
                blind.moveTo(70);
                server.scene("Evening").activate();
                """);
        assertEquals(List.of("i-soo true VT_SWITCH", "i-asc 40.0 VT_SCALING_RANGE_0_100_DEF_0", "i-soo false VT_SWITCH", "i-mud true VT_UP_DOWN",
                        "i-mud false VT_UP_DOWN", "i-stop true VT_TRIGGER", "i-pos 70.0 VT_SCALING_RANGE_0_100_DEF_0"),
                calls.stream().filter(call -> call.contains("callInputDeviceFunction")).map(call -> call.substring(call.indexOf("Function ") + 9)).toList());
        assertTrue(bodies.stream().anyMatch(body -> body.matches(".*\"value\":40[,}].*")), "percentages are sent as integers");
        assertTrue(calls.contains("visualization executeAction s1"), calls.toString());
        assertEquals("management userLogout", calls.getLast());
    }

    @Test
    void logsInAgainWhenTheSessionExpired() throws Exception {
        assertEquals("2", withServer("return server.scenes().size();"));
        expireSession = false;
        calls.clear();
        // the first request after the login finds the session gone
        final String result = evaluate("import enet; server = enet.connect(url, {username: \"me\", password: \"pass\"}); expire(); return server.scenes().size();",
                env -> env.addModule(EnetModule.REGISTRATION),
                globals -> globals.bind("url", url).bindF("expire", (process, args) -> {
                    expireSession = true;
                    return com.eischet.janitor.api.Janitor.NULL;
                })).janitorToString();
        assertEquals("2", result);
        assertEquals(2, calls.stream().filter("management userLogin"::equals).count());
    }

    @Test
    void failuresAreScriptErrors() {
        final JanitorRuntimeException login = assertThrows(JanitorRuntimeException.class, () -> run("enet.connect(url, {username: \"me\", password: \"hidden\"});"));
        assertTrue(login.getMessage().contains("refused the login") && login.getMessage().contains("wrong password"), login.getMessage());
        final JanitorRuntimeException dim = assertThrows(JanitorRuntimeException.class, () -> withServer("server.channel(\"Blind\").dim(10);"));
        assertTrue(dim.getMessage().contains("\"Blind\" cannot be dimmed"), dim.getMessage());
        final JanitorRuntimeException slats = assertThrows(JanitorRuntimeException.class, () -> withServer("server.channel(\"Blind\").turnSlats(10);"));
        assertTrue(slats.getMessage().contains("cannot turn slats"), slats.getMessage());
    }
}
