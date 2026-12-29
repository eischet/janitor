// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue.client;

import com.eischet.janitor.toolbox.json.JsonValues;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.tls.DeviceTrustManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A small client for a Philips Hue bridge on the local network (CLIP API v2): it reads lights, rooms, zones and scenes,
 * switches and dims lights and groups, and recalls scenes. Plain Java, usable without Janitor scripts:
 * <pre>
 * String key = HueClient.pair("192.168.1.20", "office", null, timeout); // once, after pressing the button on the bridge
 * try (HueClient hue = new HueClient("192.168.1.20", key, null, timeout)) {
 *     for (Group group : hue.read().groups()) {
 *         if (group.on()) hue.setGroup(group, false, null);
 *     }
 * }
 * </pre>
 * <p>
 * The bridge identifies itself with a certificate issued by its manufacturer, whose root certificates this client brings
 * along. For a bridge with another certificate, e.g. an old self-signed one, pass its fingerprint.
 * </p>
 * <p>
 * The manufacturer asks for no more than about ten commands per second to lights and one per second to groups. The client
 * does not slow down callers that send more; the bridge then drops or refuses commands.
 * </p>
 */
public class HueClient implements AutoCloseable {

    /** What the bridge answers to {@link #pair} as long as nobody has pressed its button. */
    private static final int LINK_BUTTON_NOT_PRESSED = 101;

    private final @NotNull String base;
    private final @NotNull String applicationKey;
    private final @NotNull Duration timeout;
    private final @NotNull HttpClient http;

    /**
     * Creates a client; nothing is sent yet.
     * @param host the address of the bridge, e.g. "192.168.1.20"
     * @param applicationKey the key from {@link #pair}
     * @param fingerprint the SHA-256 fingerprint of the bridge's certificate, or null to accept those of the manufacturer
     * @param timeout the time limit for connecting and for each request
     * @throws HueException if the arguments are invalid
     */
    public HueClient(final @NotNull String host, final @NotNull String applicationKey, final @Nullable String fingerprint, final @NotNull Duration timeout) {
        if (applicationKey.isBlank()) {
            throw new HueException("the application key of the Hue bridge is missing");
        }
        this.base = baseUrl(host);
        this.applicationKey = applicationKey.strip();
        this.timeout = timeout;
        this.http = createHttpClient(fingerprint, timeout);
    }

    /**
     * Registers an application with the bridge. Somebody has to press the button on the bridge up to 30 seconds before.
     * @param host the address of the bridge
     * @param name a name for this application or installation, which the bridge stores with the key
     * @param fingerprint the SHA-256 fingerprint of the bridge's certificate, or null to accept those of the manufacturer
     * @param timeout the time limit for connecting and for the request
     * @return the application key, which gives full control over the bridge and does not expire
     * @throws HueException if the button was not pressed or the request fails
     */
    public static @NotNull String pair(final @NotNull String host, final @NotNull String name, final @Nullable String fingerprint, final @NotNull Duration timeout) {
        final String base = baseUrl(host);
        // the bridge allows 19 characters after the "#"
        final String deviceType = "janitor#" + (name.length() > 19 ? name.substring(0, 19) : name);
        final HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/api"))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JsonValues.write(Map.of("devicetype", deviceType))))
                .build();
        try (HttpClient http = createHttpClient(fingerprint, timeout)) {
            final HttpResponse<String> response = send(http, request, base);
            final Object answer = parse(response, base);
            for (final Object entry : answer instanceof List<?> list ? list : List.of()) {
                final String key = JsonValues.string(entry, "success", "username");
                if (key != null) {
                    return key;
                }
                final Double type = JsonValues.number(entry, "error", "type");
                if (type != null && type.intValue() == LINK_BUTTON_NOT_PRESSED) {
                    throw new HueException("press the button on the Hue bridge, then try again within 30 seconds");
                }
                final String description = JsonValues.string(entry, "error", "description");
                if (description != null) {
                    throw new HueException("the Hue bridge at " + base + " refused to register the application: " + description);
                }
            }
            throw new HueException("unexpected answer of the Hue bridge at " + base + " (HTTP status " + response.statusCode() + ")");
        }
    }

    /**
     * Reads all lights, rooms, zones and scenes with their current state.
     * @return the state of everything the bridge controls
     * @throws HueException if the request fails
     */
    public @NotNull Home read() {
        final List<?> resources = JsonValues.list(request("GET", "/clip/v2/resource", null), "data");

        final Map<String, Object> groupedLights = new HashMap<>();
        final Map<String, String> deviceNames = new HashMap<>();
        final Set<String> unreachableDevices = new HashSet<>();
        for (final Object resource : resources) {
            final String id = JsonValues.string(resource, "id");
            switch (String.valueOf(JsonValues.string(resource, "type"))) {
                case "grouped_light" -> groupedLights.put(id, resource);
                case "device" -> deviceNames.put(id, JsonValues.string(resource, "metadata", "name"));
                case "zigbee_connectivity" -> {
                    final String status = JsonValues.string(resource, "status");
                    if (status != null && !"connected".equals(status)) {
                        unreachableDevices.add(JsonValues.string(resource, "owner", "rid"));
                    }
                }
                default -> {
                }
            }
        }

        final List<Light> lights = new ArrayList<>();
        final Map<String, List<String>> lightsOfDevice = new HashMap<>();
        for (final Object resource : ofType(resources, "light")) {
            final String id = JsonValues.string(resource, "id");
            final String device = JsonValues.string(resource, "owner", "rid");
            final String ownName = JsonValues.string(resource, "metadata", "name");
            final String name = ownName != null ? ownName : deviceNames.get(device);
            lights.add(new Light(id, name == null ? id : name, isOn(resource), JsonValues.number(resource, "dimming", "brightness"),
                    !unreachableDevices.contains(device)));
            lightsOfDevice.computeIfAbsent(device, key -> new ArrayList<>()).add(id);
        }

        final List<Group> groups = new ArrayList<>();
        for (final String type : List.of("room", "zone")) {
            for (final Object resource : ofType(resources, type)) {
                groups.add(readGroup(resource, "zone".equals(type), groupedLights, lightsOfDevice));
            }
        }

        final List<Scene> scenes = new ArrayList<>();
        for (final Object resource : ofType(resources, "scene")) {
            final String id = JsonValues.string(resource, "id");
            final String active = JsonValues.string(resource, "status", "active");
            scenes.add(new Scene(id, nameOf(resource, id), JsonValues.string(resource, "group", "rid"), active != null && !"inactive".equals(active)));
        }
        return new Home(List.copyOf(lights), List.copyOf(groups), List.copyOf(scenes));
    }

    private static Group readGroup(final Object resource, final boolean zone, final Map<String, Object> groupedLights, final Map<String, List<String>> lightsOfDevice) {
        String controlId = null;
        for (final Object service : JsonValues.list(resource, "services")) {
            if ("grouped_light".equals(JsonValues.string(service, "rtype"))) {
                controlId = JsonValues.string(service, "rid");
            }
        }
        // the children of a room are devices, which may have several lights or none; those of a zone are the lights
        final List<String> lightIds = new ArrayList<>();
        for (final Object child : JsonValues.list(resource, "children")) {
            final String childId = JsonValues.string(child, "rid");
            if ("light".equals(JsonValues.string(child, "rtype"))) {
                lightIds.add(childId);
            } else {
                lightIds.addAll(lightsOfDevice.getOrDefault(childId, List.of()));
            }
        }
        final String id = JsonValues.string(resource, "id");
        final Object control = groupedLights.get(controlId);
        return new Group(id, nameOf(resource, id), zone, controlId, isOn(control), JsonValues.number(control, "dimming", "brightness"), List.copyOf(lightIds));
    }

    private static List<?> ofType(final List<?> resources, final String type) {
        return resources.stream().filter(resource -> type.equals(JsonValues.string(resource, "type")) && JsonValues.string(resource, "id") != null).toList();
    }

    private static String nameOf(final Object resource, final String id) {
        final String name = JsonValues.string(resource, "metadata", "name");
        return name == null ? id : name;
    }

    private static boolean isOn(final Object resource) {
        return Boolean.TRUE.equals(JsonValues.bool(resource, "on", "on"));
    }

    /**
     * Switches a light, and dims it.
     * @param light the light
     * @param on whether it shall be on
     * @param brightness the brightness in percent, or null to leave it as it is
     * @throws HueException if the request fails
     */
    public void setLight(final @NotNull Light light, final boolean on, final @Nullable Double brightness) {
        request("PUT", "/clip/v2/resource/light/" + light.getId(), state(on, brightness));
    }

    /**
     * Switches all lights of a room or zone at once, and dims them.
     * @param group the room or zone
     * @param on whether the lights shall be on
     * @param brightness the brightness in percent, or null to leave it as it is
     * @throws HueException if the group has no lights or the request fails
     */
    public void setGroup(final @NotNull Group group, final boolean on, final @Nullable Double brightness) {
        if (group.getControlId() == null) {
            throw new HueException("\"" + group.getName() + "\" has no lights");
        }
        request("PUT", "/clip/v2/resource/grouped_light/" + group.getControlId(), state(on, brightness));
    }

    private static Map<String, Object> state(final boolean on, final @Nullable Double brightness) {
        if (brightness != null && !(brightness >= 0 && brightness <= 100)) {
            throw new HueException("the brightness must be between 0 and 100: " + brightness);
        }
        final Map<String, Object> state = new HashMap<>();
        state.put("on", Map.of("on", on));
        if (brightness != null) {
            state.put("dimming", Map.of("brightness", brightness));
        }
        return state;
    }

    /**
     * Recalls a scene, which turns on the lights of its room or zone as stored in the scene.
     * @param scene the scene
     * @throws HueException if the request fails
     */
    public void recall(final @NotNull Scene scene) {
        request("PUT", "/clip/v2/resource/scene/" + scene.getId(), Map.of("recall", Map.of("action", "active")));
    }

    private @Nullable Object request(final String method, final String path, final @Nullable Object body) {
        final HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path))
                .timeout(timeout)
                .header("hue-application-key", applicationKey);
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(JsonValues.write(body)));
        }
        final HttpResponse<String> response = send(http, request.build(), base);
        final int status = response.statusCode();
        if (status == 401 || status == 403) {
            throw new HueException("the Hue bridge at " + base + " does not accept the application key (HTTP status " + status + ")");
        }
        if (status == 429 || status == 503) {
            throw new HueException("the Hue bridge at " + base + " gets too many requests (HTTP status " + status + ")");
        }
        final Object answer = status >= 400 ? parseLeniently(response) : parse(response, base);
        final String errors = JsonValues.list(answer, "errors").stream()
                .map(error -> JsonValues.string(error, "description"))
                .collect(Collectors.joining("; "));
        // a command can succeed with a remark in "errors", e.g. that a light may be without power; then there is data, too
        if (status >= 400 || (!errors.isEmpty() && JsonValues.list(answer, "data").isEmpty())) {
            throw new HueException("the Hue bridge at " + base + " refused the request (HTTP status " + status + ")" + (errors.isEmpty() ? "" : ": " + errors));
        }
        return answer;
    }

    private static HttpResponse<String> send(final HttpClient http, final HttpRequest request, final String base) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new HueException("cannot reach the Hue bridge at " + base + ": " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new HueException("interrupted while waiting for the Hue bridge at " + base, e);
        }
    }

    private static @Nullable Object parse(final HttpResponse<String> response, final String base) {
        try {
            return JsonValues.parse(response.body());
        } catch (JsonException e) {
            throw new HueException("the answer from " + base + " is not JSON (HTTP status " + response.statusCode() + "); is this a Hue bridge?", e);
        }
    }

    private static @Nullable Object parseLeniently(final HttpResponse<String> response) {
        try {
            return JsonValues.parse(response.body());
        } catch (JsonException e) {
            return null; // an error page; the caller reports the status
        }
    }

    private static String baseUrl(final String host) {
        final String url = "https://" + host.strip().replaceFirst("(?i)^https?://", "").replaceFirst("/+$", "");
        try {
            if (URI.create(url).getHost() != null) {
                return url;
            }
        } catch (IllegalArgumentException e) {
            throw new HueException("not the address of a Hue bridge: " + host, e);
        }
        throw new HueException("not the address of a Hue bridge: " + host);
    }

    private static HttpClient createHttpClient(final @Nullable String fingerprint, final Duration timeout) {
        try {
            return HttpClient.newBuilder()
                    .connectTimeout(timeout)
                    .version(HttpClient.Version.HTTP_1_1)
                    .sslContext(new DeviceTrustManager(fingerprint, manufacturerRoots()).createContext())
                    .build();
        } catch (GeneralSecurityException | IOException e) {
            throw new HueException("cannot set up TLS for the Hue bridge: " + e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new HueException(e.getMessage(), e);
        }
    }

    private static List<X509Certificate> manufacturerRoots() throws GeneralSecurityException, IOException {
        try (InputStream in = HueClient.class.getResourceAsStream("hue-roots.pem")) {
            if (in == null) {
                throw new IOException("hue-roots.pem is missing");
            }
            return CertificateFactory.getInstance("X.509").generateCertificates(in).stream().map(X509Certificate.class::cast).toList();
        }
    }

    /** Closes the connections to the bridge without waiting for requests that are still running. */
    @Override
    public void close() {
        http.shutdownNow();
    }
}
