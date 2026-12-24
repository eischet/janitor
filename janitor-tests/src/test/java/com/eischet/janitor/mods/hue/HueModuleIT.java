// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.mods.hue;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.credentials.TokenCredential;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.env.JanitorDefaultEnvironment;
import com.eischet.janitor.modules.hue.HueModule;
import com.eischet.janitor.toolbox.tls.DeviceTrustManager;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The module "hue" against an imitated bridge, which answers in the documented format and records the commands it gets.
 * <p>
 * An integration test, run by failsafe from {@code mvn verify} on: the bridge needs a loopback connection.
 * </p>
 */
public class HueModuleIT extends JanitorTest {

    private static final char[] PASSWORD = "testtest".toCharArray();

    private static final String RESOURCES = """
            {"errors": [], "data": [
              {"id": "d1", "type": "device", "metadata": {"name": "Desk device"}, "services": [{"rid": "l1", "rtype": "light"}]},
              {"id": "d2", "type": "device", "metadata": {"name": "Plug"}},
              {"id": "z2", "type": "zigbee_connectivity", "owner": {"rid": "d2", "rtype": "device"}, "status": "connectivity_issue"},
              {"id": "l1", "type": "light", "owner": {"rid": "d1", "rtype": "device"}, "metadata": {"name": "Desk"}, "on": {"on": true}, "dimming": {"brightness": 42.5}},
              {"id": "l2", "type": "light", "owner": {"rid": "d2", "rtype": "device"}, "on": {"on": false}},
              {"id": "r1", "type": "room", "metadata": {"name": "Office"}, "children": [{"rid": "d1", "rtype": "device"}, {"rid": "d2", "rtype": "device"}], "services": [{"rid": "g1", "rtype": "grouped_light"}]},
              {"id": "r2", "type": "room", "metadata": {"name": "Empty"}, "children": [], "services": []},
              {"id": "x1", "type": "zone", "metadata": {"name": "Table"}, "children": [{"rid": "l1", "rtype": "light"}], "services": [{"rid": "g2", "rtype": "grouped_light"}]},
              {"id": "g1", "type": "grouped_light", "owner": {"rid": "r1", "rtype": "room"}, "on": {"on": true}, "dimming": {"brightness": 42.5}},
              {"id": "g2", "type": "grouped_light", "owner": {"rid": "x1", "rtype": "zone"}, "on": {"on": false}},
              {"id": "s1", "type": "scene", "metadata": {"name": "Relax"}, "group": {"rid": "r1", "rtype": "room"}, "status": {"active": "static"}},
              {"id": "s2", "type": "scene", "metadata": {"name": "Relax"}, "group": {"rid": "x1", "rtype": "zone"}, "status": {"active": "inactive"}}
            ]}""";

    private final List<String> commands = new CopyOnWriteArrayList<>();
    private HttpsServer server;
    private String host;
    private X509Certificate certificate;
    private String fingerprint;
    private boolean buttonPressed;

    @BeforeEach
    void startBridge() throws Exception {
        final KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = HueModuleIT.class.getResourceAsStream("/tls/server.p12")) {
            store.load(in, PASSWORD);
        }
        certificate = (X509Certificate) store.getCertificate(store.aliases().nextElement());
        fingerprint = DeviceTrustManager.fingerprintOf(certificate);
        final KeyManagerFactory keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store, PASSWORD);
        final SSLContext context = SSLContext.getInstance("TLS");
        context.init(keys.getKeyManagers(), null, null);
        server = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(context));
        server.createContext("/api", exchange -> {
            commands.add(read(exchange));
            answer(exchange, 200, buttonPressed
                    ? "[{\"success\": {\"username\": \"new-key\"}}]"
                    : "[{\"error\": {\"type\": 101, \"address\": \"\", \"description\": \"link button not pressed\"}}]");
        });
        server.createContext("/clip/v2/resource", exchange -> {
            final String body = read(exchange);
            if (!"secret".equals(exchange.getRequestHeaders().getFirst("hue-application-key"))) {
                answer(exchange, 403, "<html>forbidden</html>");
            } else if ("GET".equals(exchange.getRequestMethod())) {
                answer(exchange, 200, RESOURCES);
            } else {
                commands.add(exchange.getRequestURI().getPath().substring("/clip/v2/resource/".length()) + " " + body);
                if (exchange.getRequestURI().getPath().endsWith("/light/l2")) {
                    answer(exchange, 400, "{\"errors\": [{\"description\": \"out of order\"}], \"data\": []}");
                } else {
                    answer(exchange, 200, "{\"errors\": [], \"data\": [{\"rid\": \"x\", \"rtype\": \"light\"}]}");
                }
            }
        });
        server.start();
        host = "127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopBridge() {
        server.stop(0);
    }

    private static String read(final HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void answer(final HttpExchange exchange, final int status, final String text) throws IOException {
        final byte[] body = text.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    private record Token(String name, String token) implements TokenCredential {
    }

    private String run(final String script) throws Exception {
        return evaluate("import hue;\n" + script, env -> {
            env.addModule(HueModule.REGISTRATION);
            ((JanitorDefaultEnvironment) env).setCredentialProvider((process, name) -> "HUE".equals(name) ? new Token(name, "secret") : null);
        }, globals -> globals.bind("host", host).bind("fp", fingerprint)).janitorToString();
    }

    private String withBridge(final String script) throws Exception {
        return run("bridge = hue.connect(host, {credential: \"HUE\", fingerprint: fp});\n" + script);
    }

    @Test
    void readsLightsGroupsAndScenes() throws Exception {
        assertEquals("[Desk, true, 42.5, true]", withBridge("l = bridge.light(\"desk\"); return [l.name, l.on, l.brightness, l.reachable];"));
        assertEquals("[Plug, false, null, false]", withBridge("l = bridge.light(\"l2\"); return [l.name, l.on, l.brightness, l.reachable];"));
        assertEquals("[Office, Empty, Table]", withBridge("return bridge.groups().map(g -> g.name);"));
        assertEquals("[false, true, 2, Relax, true]", withBridge("g = bridge.group(\"Office\"); return [g.zone, g.on, g.lights.size(), g.scenes[0].name, g.scenes[0].active];"));
        assertEquals("[true, 1, s2]", withBridge("g = bridge.group(\"Table\"); return [g.zone, g.lights.size(), g.scene(\"relax\").id];"));
        assertEquals("null", withBridge("return \"\" + bridge.group(\"Kitchen\");"));
    }

    @Test
    void sendsCommands() throws Exception {
        withBridge("""
                bridge.light("Desk").turnOff();
                bridge.light("Desk").dim(0);
                bridge.group("Office").turnOn();
                bridge.group("Office").scene("Relax").activate();
                """);
        assertEquals(List.of("light/l1 {\"on\":{\"on\":false}}", "light/l1 {\"on\":{\"on\":false}}",
                "grouped_light/g1 {\"on\":{\"on\":true}}", "scene/s1 {\"recall\":{\"action\":\"active\"}}"), commands);
        commands.clear();
        withBridge("bridge.group(\"Office\").dim(40);");
        assertTrue(commands.getFirst().contains("\"dimming\":{\"brightness\":40") && commands.getFirst().contains("\"on\":{\"on\":true}"), commands.toString());
    }

    @Test
    void failuresAreScriptErrors() {
        assertMessage("out of order", "bridge.light(\"l2\").turnOn();");
        assertMessage("has no lights", "bridge.group(\"Empty\").turnOn();");
        assertMessage("between 0 and 100", "bridge.light(\"Desk\").dim(101);");
        assertMessage("does not accept the application key", "hue.connect(host, {key: \"wrong\", fingerprint: fp}).lights();");
    }

    private void assertMessage(final String expected, final String script) {
        final JanitorRuntimeException e = assertThrows(JanitorRuntimeException.class, () -> withBridge(script));
        assertTrue(e.getMessage().contains(expected), e.getMessage());
    }

    @Test
    void pairs() throws Exception {
        final JanitorRuntimeException e = assertThrows(JanitorRuntimeException.class, () -> run("hue.pair(host, \"office\", {fingerprint: fp});"));
        assertTrue(e.getMessage().contains("press the button"), e.getMessage());
        buttonPressed = true;
        assertEquals("new-key", run("return hue.pair(host, \"office\", {fingerprint: fp});"));
        assertEquals("{\"devicetype\":\"janitor#office\"}", commands.getLast());
    }

    @Test
    void refusesUnknownCertificates() {
        final JanitorRuntimeException unknown = assertThrows(JanitorRuntimeException.class, () -> run("hue.connect(host, {credential: \"HUE\"}).lights();"));
        assertTrue(unknown.getMessage().contains(fingerprint), "the error names the fingerprint: " + unknown.getMessage());
        final String other = "00".repeat(32);
        assertThrows(JanitorRuntimeException.class, () -> run("hue.connect(host, {credential: \"HUE\", fingerprint: \"" + other + "\"}).lights();"));
    }

    /** The bridge's certificate does not name its IP address, so with the root certificates of the manufacturer the host name must not matter. */
    @Test
    void rootCertificatesDoNotNeedTheHostName() throws Exception {
        final SSLContext context = new DeviceTrustManager(null, List.of(certificate)).createContext();
        try (HttpClient client = HttpClient.newBuilder().sslContext(context).build()) {
            final HttpRequest request = HttpRequest.newBuilder(URI.create("https://" + host + "/api")).POST(HttpRequest.BodyPublishers.noBody()).build();
            assertEquals(200, client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
        }
    }
}
