// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet.client;

import com.eischet.janitor.toolbox.json.JsonValues;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.tls.DeviceTrustManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A small client for an eNet SMART HOME server (Gira, Jung) on the local network: it reads the channels of the actuators
 * (lamps, sockets, blinds) and the scenes, and controls them. Plain Java, usable without Janitor scripts:
 * <pre>
 * try (EnetClient enet = new EnetClient("http://192.168.1.10", "user", "password", null, timeout)) {
 *     for (Channel channel : enet.channels()) {
 *         if (Boolean.TRUE.equals(channel.on())) enet.setOn(channel, false);
 *     }
 * }
 * </pre>
 * <p>
 * The server offers JSON-RPC over HTTP, the interface of its own web pages. The manufacturers do not document it, so an
 * update of the server may change it. It logs in with a user of the server, and keeps the session in a cookie. The older
 * eNet Mobile Gate speaks another protocol and is not supported.
 * </p>
 * <p>
 * A command returns when the server has accepted it. The server then sends it by radio, so {@link #channels()} reports the
 * new state only a moment later.
 * </p>
 */
public class EnetClient implements AutoCloseable {

    private static final String MANAGEMENT = "/jsonrpc/management";
    private static final String VISUALIZATION = "/jsonrpc/visualization";
    private static final String SCENES = "/jsonrpc/visualization/app_scene";

    /** The codes with which the server says that there is no valid session. */
    private static final List<Integer> NOT_LOGGED_IN = List.of(-29998, -29997);

    private static final int LOCATION_FLOOR = 2;
    private static final int LOCATION_ROOM = 3;

    /** Limits the device parameters in the answer, of which there are hundreds, to a few; this client needs none of them. */
    private static final String PARAMETER_FILTER = ".+\\.(SCV1|SCV2|SNA|PSN)\\[(.|1.|2.|3.|4.|5.)\\]+";

    private static final String TYPE_SWITCH = "VT_SWITCH";
    private static final String TYPE_PERCENT = "VT_SCALING_RANGE_0_100_DEF_0";
    private static final String TYPE_UP_DOWN = "VT_UP_DOWN";
    private static final String TYPE_TRIGGER = "VT_TRIGGER";

    private final @NotNull String base;
    private final @NotNull String user;
    private final @NotNull String password;
    private final @NotNull Duration timeout;
    private final @NotNull HttpClient http;
    private boolean loggedIn;
    private long requestCounter;

    /** An error that the server reported in its answer. */
    private static class ServerError extends EnetException {
        private final int code;

        ServerError(final int code, final String message) {
            super(message);
            this.code = code;
        }
    }

    /**
     * Creates a client; it logs in with the first request.
     * @param url the address of the server, e.g. "http://192.168.1.10"; without a scheme, http is used
     * @param user the name of a user of the server
     * @param password the password; sent as it is, so it is readable on the network unless the server is set up for https
     * @param fingerprint the SHA-256 fingerprint of the server's certificate, for https with a self-signed certificate, or null
     * @param timeout the time limit for connecting and for each request
     * @throws EnetException if the arguments are invalid
     */
    public EnetClient(final @NotNull String url, final @NotNull String user, final @NotNull String password, final @Nullable String fingerprint, final @NotNull Duration timeout) {
        this.base = baseUrl(url);
        this.user = user;
        this.password = password;
        this.timeout = timeout;
        try {
            this.http = HttpClient.newBuilder()
                    .connectTimeout(timeout)
                    .version(HttpClient.Version.HTTP_1_1)
                    .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
                    .sslContext(new DeviceTrustManager(fingerprint, List.of()).createContext())
                    .build();
        } catch (GeneralSecurityException e) {
            throw new EnetException("cannot set up TLS for the eNet server: " + e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new EnetException(e.getMessage(), e);
        }
    }

    private static String baseUrl(final String url) {
        final String trimmed = url.strip().replaceFirst("/+$", "");
        final String full = trimmed.matches("(?i)https?://.*") ? trimmed : "http://" + trimmed;
        try {
            if (URI.create(full).getHost() != null) {
                return full;
            }
        } catch (IllegalArgumentException e) {
            throw new EnetException("not the address of an eNet server: " + url, e);
        }
        throw new EnetException("not the address of an eNet server: " + url);
    }

    /**
     * Logs in, unless this client is logged in already. Other methods do this themselves; call it to check the login.
     * @throws EnetException if the server cannot be reached or refuses the login
     */
    public synchronized void login() {
        if (loggedIn) {
            return;
        }
        try {
            send(MANAGEMENT, "userLogin", Map.of("userName", user, "userPassword", password));
            send(MANAGEMENT, "setClientRole", Map.of("clientRole", "CR_VISU"));
        } catch (ServerError e) {
            throw new EnetException("the eNet server at " + base + " refused the login of user " + user + ": " + e.getMessage(), e);
        }
        loggedIn = true;
    }

    /**
     * Reads all channels that can be controlled, with the state the server knows. Sensors, unused channels and devices that
     * are planned but not installed are left out.
     * @return the channels, in the order of the server
     * @throws EnetException if a request fails
     */
    public @NotNull List<Channel> channels() {
        final Map<String, Place> places = new LinkedHashMap<>();
        collectPlaces(JsonValues.list(call(VISUALIZATION, "getLocations", Map.of("locationUIDs", List.of())), "locations"), null, places);
        if (places.isEmpty()) {
            return List.of();
        }
        final Object answer = call(VISUALIZATION, "getDevicesWithParameterFilter",
                Map.of("deviceUIDs", List.copyOf(places.keySet()), "filter", PARAMETER_FILTER));
        final List<Channel> channels = new ArrayList<>();
        for (final Object device : JsonValues.list(answer, "devices")) {
            final String serialNumber = JsonValues.string(device, "metaData", "serialNumber");
            if (serialNumber == null || serialNumber.isEmpty()) {
                continue; // planned, but not installed
            }
            for (final Object group : JsonValues.list(device, "deviceChannelConfigurationGroups")) {
                for (final Object raw : JsonValues.list(group, "deviceChannels")) {
                    final Channel channel = readChannel(device, raw, places);
                    if (channel != null) {
                        channels.add(channel);
                    }
                }
            }
        }
        return List.copyOf(channels);
    }

    /** Where a device is. */
    private static class Place {
        private final @Nullable String room;
        private final @Nullable String floor;

        Place(final @Nullable String room, final @Nullable String floor) {
            this.room = room;
            this.floor = floor;
        }

        public @Nullable String getRoom() {
            return room;
        }

        public @Nullable String getFloor() {
            return floor;
        }

        @Override
        public boolean equals(final Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Place that)) {
                return false;
            }
            return Objects.equals(room, that.room) && Objects.equals(floor, that.floor);
        }

        @Override
        public int hashCode() {
            return Objects.hash(room, floor);
        }

        @Override
        public String toString() {
            return "Place[room=" + room + ", floor=" + floor + "]";
        }
    }

    private static void collectPlaces(final List<?> locations, final @Nullable String parentFloor, final Map<String, Place> places) {
        for (final Object location : locations) {
            final Double type = JsonValues.number(location, "type");
            final String name = JsonValues.string(location, "name");
            final String floor = type != null && type.intValue() == LOCATION_FLOOR ? name : parentFloor;
            final String room = type != null && type.intValue() == LOCATION_ROOM ? name : null;
            for (final Object device : JsonValues.list(location, "deviceUIDs")) {
                final String id = JsonValues.string(device, "deviceUID");
                if (id != null) {
                    places.put(id, new Place(room, floor));
                }
            }
            collectPlaces(JsonValues.list(location, "childLocations"), floor, places);
        }
    }

    /**
     * Reads a channel. The types of its functions look like "FT_INDA.SOO": the part before the dot differs between the
     * generations of actuators, the part after it says what the function does and is the same for all of them.
     */
    private static @Nullable Channel readChannel(final Object device, final Object raw, final Map<String, Place> places) {
        if (Boolean.FALSE.equals(JsonValues.bool(raw, "active")) || isUnused(raw)) {
            return null;
        }
        final Map<String, Object> inputs = activeFunctions(raw, "inputDeviceFunctions");
        final Channel.Functions functions = new Channel.Functions(uid(inputs, "SOO"), uid(inputs, "ASC"), uid(inputs, "MUD"),
                uid(inputs, "STOP"), uid(inputs, "SAPBP"), uid(inputs, "SAPSP"));
        final Channel.Kind kind;
        if (functions.getUpDown() != null) {
            kind = Channel.Kind.BLIND;
        } else if (functions.getBrightness() != null) {
            kind = Channel.Kind.DIMMER;
        } else if (functions.getOnOff() != null) {
            kind = Channel.Kind.SWITCH;
        } else {
            return null;
        }
        final Map<String, Object> outputs = activeFunctions(raw, "outputDeviceFunctions");
        final String deviceId = JsonValues.string(device, "uid");
        final Double number = JsonValues.number(raw, "no");
        final String id = deviceId + "-" + (number == null ? 0 : number.intValue());
        final String ownName = JsonValues.string(raw, "effectArea");
        final String name = ownName == null || ownName.isBlank() ? JsonValues.string(device, "installationArea") : ownName;
        final Place place = places.getOrDefault(deviceId, new Place(null, null));
        return new Channel(id, name == null || name.isBlank() ? id : name, place.getRoom(), place.getFloor(), kind,
                currentValue(outputs, "IOO") instanceof Boolean on ? on : null,
                percent(outputs, "ADV"), percent(outputs, "CAPBP"), percent(outputs, "CAPSP"), functions);
    }

    private static boolean isUnused(final Object channel) {
        for (final Object parameter : JsonValues.list(channel, "deviceParameters")) {
            final String type = JsonValues.string(parameter, "typeID");
            if (type != null && type.endsWith(".APPLICATION_MODE_DUMMY")) {
                final List<?> values = JsonValues.list(parameter, "currentValues");
                return !values.isEmpty() && "UNUSED".equals(JsonValues.string(values.getFirst(), "value"));
            }
        }
        return false;
    }

    private static Map<String, Object> activeFunctions(final Object channel, final String key) {
        final Map<String, Object> functions = new HashMap<>();
        for (final Object function : JsonValues.list(channel, key)) {
            final String type = JsonValues.string(function, "typeID");
            if (type != null && Boolean.TRUE.equals(JsonValues.bool(function, "active"))) {
                functions.put(type.substring(type.lastIndexOf('.') + 1), function);
            }
        }
        return functions;
    }

    private static @Nullable String uid(final Map<String, Object> functions, final String what) {
        return JsonValues.string(functions.get(what), "uid");
    }

    private static @Nullable Object currentValue(final Map<String, Object> functions, final String what) {
        final List<?> values = JsonValues.list(functions.get(what), "currentValues");
        return values.isEmpty() ? null : JsonValues.get(values.getFirst(), "value");
    }

    private static @Nullable Integer percent(final Map<String, Object> functions, final String what) {
        return currentValue(functions, what) instanceof Number number ? (int) Math.round(number.doubleValue()) : null;
    }

    /**
     * Reads the names of all scenes, including those the server created itself.
     * @return the scenes
     * @throws EnetException if the request fails
     */
    public @NotNull List<Scene> scenes() {
        final List<Scene> scenes = new ArrayList<>();
        for (final Object raw : JsonValues.list(call(SCENES, "getSceneActionUIDs", null), "sceneActionUIDs")) {
            final String id = JsonValues.string(raw, "sceneActionUID");
            final String name = JsonValues.string(raw, "sceneActionName");
            if (id != null) {
                scenes.add(new Scene(id, name == null ? id : name));
            }
        }
        return List.copyOf(scenes);
    }

    /**
     * Switches a channel on or off.
     * @param channel a switch or a dimmer
     * @param on whether it shall be on
     * @throws EnetException if the channel cannot do this or the request fails
     */
    public void setOn(final @NotNull Channel channel, final boolean on) {
        callFunction(channel, channel.getFunctions().getOnOff(), "be switched on and off", on, TYPE_SWITCH);
    }

    /**
     * Dims a channel, which also turns it on.
     * @param channel a dimmer
     * @param percent the brightness from 1 to 100, or 0 to turn it off
     * @throws EnetException if the channel cannot do this, the value is out of range or the request fails
     */
    public void setBrightness(final @NotNull Channel channel, final int percent) {
        if (percent == 0 && channel.getFunctions().getBrightness() != null && channel.getFunctions().getOnOff() != null) {
            setOn(channel, false);
            return;
        }
        callFunction(channel, channel.getFunctions().getBrightness(), "be dimmed", checkPercent(percent), TYPE_PERCENT);
    }

    /**
     * Moves a blind all the way.
     * @param channel a blind
     * @param down true to close it, false to open it
     * @throws EnetException if the channel cannot do this or the request fails
     */
    public void move(final @NotNull Channel channel, final boolean down) {
        callFunction(channel, channel.getFunctions().getUpDown(), "be moved up and down", down, TYPE_UP_DOWN);
    }

    /**
     * Stops a moving blind.
     * @param channel a blind
     * @throws EnetException if the channel cannot do this or the request fails
     */
    public void stop(final @NotNull Channel channel) {
        callFunction(channel, channel.getFunctions().getStop(), "be stopped", true, TYPE_TRIGGER);
    }

    /**
     * Moves a blind to a position.
     * @param channel a blind
     * @param percent how far it shall be closed, from 0 (open) to 100 (closed)
     * @throws EnetException if the channel cannot do this, the value is out of range or the request fails
     */
    public void setPosition(final @NotNull Channel channel, final int percent) {
        callFunction(channel, channel.getFunctions().getPosition(), "be moved to a position", checkPercent(percent), TYPE_PERCENT);
    }

    /**
     * Turns the slats of a blind.
     * @param channel a blind with slats
     * @param percent how far they shall be closed, from 0 (open) to 100 (closed)
     * @throws EnetException if the channel cannot do this, the value is out of range or the request fails
     */
    public void setSlats(final @NotNull Channel channel, final int percent) {
        callFunction(channel, channel.getFunctions().getSlats(), "turn slats", checkPercent(percent), TYPE_PERCENT);
    }

    /**
     * Activates a scene.
     * @param scene the scene
     * @throws EnetException if the request fails
     */
    public void activate(final @NotNull Scene scene) {
        call(VISUALIZATION, "executeAction", Map.of("actionUID", scene.getId()));
    }

    private static int checkPercent(final int percent) {
        if (percent < 0 || percent > 100) {
            throw new EnetException("the value must be between 0 and 100: " + percent);
        }
        return percent;
    }

    private void callFunction(final Channel channel, final @Nullable String functionId, final String ability, final Object value, final String valueType) {
        if (functionId == null) {
            throw new EnetException("\"" + channel.getName() + "\" cannot " + ability);
        }
        call(VISUALIZATION, "callInputDeviceFunction", Map.of("deviceFunctionUID", functionId,
                "values", List.of(Map.of("value", value, "valueTypeID", valueType))));
    }

    /**
     * Calls a method of the server, for what this client does not cover. Logs in first if necessary, and once more if the
     * session has expired.
     * @param path the path of the interface, e.g. "/jsonrpc/visualization"
     * @param method the name of the method
     * @param params its parameters, as for {@link JsonValues#write}, or null
     * @return the result, as from {@link JsonValues#parse}
     * @throws EnetException if the request fails or the server reports an error
     */
    public synchronized @Nullable Object call(final @NotNull String path, final @NotNull String method, final @Nullable Map<String, ?> params) {
        final boolean oldSession = loggedIn;
        login();
        try {
            return send(path, method, params);
        } catch (ServerError e) {
            if (!NOT_LOGGED_IN.contains(e.code)) {
                throw e;
            }
            loggedIn = false;
            if (!oldSession) {
                throw e; // refused right after logging in, so the user lacks the permission
            }
        }
        login();
        return send(path, method, params);
    }

    private @Nullable Object send(final String path, final String method, final @Nullable Map<String, ?> params) {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("jsonrpc", "2.0");
        body.put("method", method);
        body.put("params", params);
        body.put("id", String.valueOf(++requestCounter));
        final HttpRequest request = HttpRequest.newBuilder(URI.create(base + path))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JsonValues.write(body)))
                .build();
        final HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new EnetException("cannot reach the eNet server at " + base + ": " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EnetException("interrupted while waiting for the eNet server at " + base, e);
        }
        final Object answer;
        try {
            answer = JsonValues.parse(response.body());
        } catch (JsonException e) {
            throw new EnetException("the answer from " + base + path + " is not JSON (HTTP status " + response.statusCode() + "); is this an eNet server?", e);
        }
        if (JsonValues.get(answer, "error") != null) {
            final Double code = JsonValues.number(answer, "error", "code");
            final String message = JsonValues.string(answer, "error", "message");
            throw new ServerError(code == null ? 0 : code.intValue(),
                    method + " failed" + (message == null ? "" : ": " + message) + (code == null ? "" : " (code " + code.intValue() + ")"));
        }
        if (response.statusCode() >= 400) {
            throw new EnetException(method + " failed with HTTP status " + response.statusCode());
        }
        return JsonValues.get(answer, "result");
    }

    /** Logs out, if logged in, and closes the connections; an error while logging out is ignored. */
    @Override
    public synchronized void close() {
        if (loggedIn) {
            loggedIn = false;
            try {
                send(MANAGEMENT, "userLogout", null);
            } catch (EnetException ignored) {
                // the session then ends on the server by itself
            }
        }
        http.shutdownNow();
    }
}
