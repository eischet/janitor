// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.httpclient;

import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.credentials.CertificateCredential;
import com.eischet.janitor.api.credentials.JanitorCredential;
import com.eischet.janitor.api.credentials.JanitorCredentials;
import com.eischet.janitor.api.credentials.TokenCredential;
import com.eischet.janitor.api.credentials.UsernamePasswordCredential;
import com.eischet.janitor.api.errors.JanitorException;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorInternalException;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.types.JanitorCleanupRequired;
import com.eischet.janitor.api.types.JanitorScopeAware;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JMap;
import com.eischet.janitor.api.types.builtin.JString;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.logging.JanitorLogger;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonWriteOptions;
import com.eischet.janitor.toolbox.json.api.JsonWriter;
import com.eischet.janitor.toolbox.memory.RefCounter;
import com.eischet.janitor.toolbox.strings.StringHelpers;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import javax.net.ssl.KeyManager;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

import static com.eischet.janitor.api.util.ObjectUtilities.simpleClassNameOf;

/**
 * Simple HTTP Client for the Janitor scripting language.
 */
public class JanitorHttpClient extends JanitorComposed<JanitorHttpClient> implements JanitorCleanupRequired, JanitorScopeAware {

    public static final DispatchTable<JanitorHttpClient> DISPATCH = new DispatchTable<>(JanitorHttpClient.class);

    /**
     * The type of binary data, which has no constant in {@link ScriptType}.
     */
    private static final ScriptType BINARY = new ScriptType.Builtin("binary");

    public static final String authHeaderName = "Authorization";

    /**
     * If you enable this, module users will be able to ignore "security issues".
     * In a perfect world, this should never be enabled.
     * <p>
     * Enabling it lets scripts disable TLS hostname verification via
     * {@code jdk.internal.httpclient.disableHostnameVerification}, a JVM-wide system property that
     * applies to every {@link HttpClient} in the process and is never reset -- not just the instance
     * the script is building. In a multi-tenant embedding, a single script could otherwise permanently
     * disable hostname verification for all HTTPS connections in the process, including the host
     * application itself and other, concurrently running scripts. Gating the method behind this flag
     * (false by default) keeps that path unreachable unless the embedding application deliberately
     * enables it.
     * <p>
     * There's an issue from 2018 for this in the JDK: <a href="https://bugs.openjdk.org/browse/JDK-8213309">JDK-8213309</a>
     */
    public static boolean ALLOW_IGNORE_SECURITY_ISSUES = false;

    protected static final JanitorLogger log = JanitorLogger.getLogger(JanitorHttpClient.class);

    static {
        DISPATCH.addBuilderMethod("proxy", (self, process, args) -> self.setProxy(args.getString(0).janitorGetHostValue(), args.getInt(1).getAsInt()))
                .setMetaData(Janitor.MetaData.HELP, "proxy(host, port): Sends requests through the given HTTP proxy. Returns this client.");
        DISPATCH.addBuilderMethod("allowCookies", (self, process, args) -> self.allowCookies())
                .setMetaData(Janitor.MetaData.HELP, "allowCookies(): Makes the client remember cookies set by servers and send them with later requests. Returns this client.");
        DISPATCH.addBuilderMethod("basic", (self, process, args) -> self.basic(args.getRequiredStringValue(0), args.getRequiredStringValue(1)))
                .setMetaData(Janitor.MetaData.HELP, "basic(username, password): Enables HTTP basic authentication; an empty user name disables it. Returns this client.");
        DISPATCH.addBuilderMethod("credential", (self, process, args) -> {
            final JanitorCredential credential = JanitorCredentials.require(process, args.getRequiredStringValue(0), "httpclient.credential",
                    List.of(UsernamePasswordCredential.class, TokenCredential.class));
            if (credential instanceof UsernamePasswordCredential userAndPassword) {
                self.basic(userAndPassword.username(), userAndPassword.password());
            } else if (credential instanceof TokenCredential token) {
                self.authHeaderContents = "Bearer " + token.token();
            }
        }).setMetaData(Janitor.MetaData.HELP, "credential(name): Authenticates every request with the host's credentials of that name: a user name and password as HTTP basic authentication, a token as \"Authorization: Bearer\" header. The script never sees the secret. Returns this client.");
        DISPATCH.addBuilderMethod("clientCertificate", (self, process, args) -> {
            final CertificateCredential credential = JanitorCredentials.require(process, args.getRequiredStringValue(0), "httpclient.clientCertificate", CertificateCredential.class);
            try {
                self.clientCertificate(credential.privateKey(), credential.certificateChain());
            } catch (GeneralSecurityException e) {
                throw new JanitorArgumentException(process, "httpclient.clientCertificate: credentials " + credential.name() + " cannot be used: " + e.getMessage(), e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "clientCertificate(name): Presents the certificate from the host's credentials of that name to servers that ask for one (TLS client authentication). The script never sees the key. Returns this client.");
        DISPATCH.addBuilderMethod("verbose",(self, process, args) -> self.verbose())
                .setMetaData(Janitor.MetaData.HELP, "verbose(): Logs every request and response in detail. Returns this client.");
        DISPATCH.addBuilderMethod("setTimeout", (self, process, args) -> self.setConnectTimeoutSeconds(Math.toIntExact(args.getSeconds(0))))
                .setMetaData(Janitor.MetaData.HELP, "setTimeout(seconds): Sets the timeout for connecting, as a number of seconds or a duration like @60s (default 60 seconds). Returns this client.");
        DISPATCH.addBuilderMethod("setRequestTimeout", (self, process, args) -> self.requestTimeoutSeconds = Math.toIntExact(args.getSeconds(0)))
                .setMetaData(Janitor.MetaData.HELP, "setRequestTimeout(seconds): Sets the timeout for a whole request, as a number of seconds or a duration like @5mi (default 300 seconds). Returns this client.");
        DISPATCH.addBuilderMethod("ignoreSecurityIssues", (self, process, args) -> {
            if (!ALLOW_IGNORE_SECURITY_ISSUES) {
                throw new JanitorArgumentException(process, "ignoreSecurityIssues is not allowed");
            }
            self.ignoreSecurityIssues(args.get(0).janitorIsTrue());
        }).setMetaData(Janitor.MetaData.HELP, "ignoreSecurityIssues(yes): Accepts invalid certificates and host names when true; insecure, and an error unless the host application allows it. Returns this client.");
        DISPATCH.addBuilderMethod("addHeader", (self, process, args) -> self.addHeader(args.getRequiredStringValue(0), args.getRequiredStringValue(1)))
                .setMetaData(Janitor.MetaData.HELP, "addHeader(name, value): Adds a header that is sent with every request. Returns this client.");
        DISPATCH.addBuilderMethod("setBearerToken", (self, process, args) -> self.setBearerToken(args.getRequiredStringValue(0)))
                .setMetaData(Janitor.MetaData.HELP, "setBearerToken(token): Sends the token as \"Authorization: Bearer\" header with every request. Returns this client.");
        DISPATCH.addBuilderMethod("setPrettyJson", (self, process, args) -> self.prettyJson = args.get(0).janitorIsTrue())
                .setMetaData(Janitor.MetaData.HELP, "setPrettyJson(yes): Indents JSON that the client creates from script values when true. Returns this client.");
        DISPATCH.addBuilderMethod("convertJsonToPureAscii", (self, process, args) -> self.convertJsonToPureAscii = args.get(0).janitorIsTrue())
                .setMetaData(Janitor.MetaData.HELP, "convertJsonToPureAscii(yes): Escapes all non-ASCII characters in JSON request bodies as \\uXXXX when true. Returns this client.");
        DISPATCH.addBooleanProperty("prettyJson", self -> self.prettyJson, (self, value) -> self.prettyJson = value)
                .setMetaData(Janitor.MetaData.HELP, "prettyJson: Whether JSON that the client creates from script values is indented; writable.");
        DISPATCH.addVoidMethod("close", (self, process, args) -> self.close())
                .setMetaData(Janitor.MetaData.HELP, "close(): Closes the underlying connection; the client can still be used and opens a new one when needed.");

        DISPATCH.addVoidMethod("delete", (self, process, args) -> {
            try {
                self.delete(args.getString(0).janitorGetHostValue());
            } catch (HttpException e) {
                throw new JanitorNativeException(process, e.getMessage(), e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "delete(url): Sends a DELETE request; a failed request is an error.");
        DISPATCH.addMethod("getString", (self, process, args) -> {
            try {
                return process.getBuiltins().nullableString(self.getString(args.getRequiredStringValue(0)));
            } catch (HttpException e) {
                throw new JanitorNativeException(process, e.getMessage(), e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "getString(url): Sends a GET request and returns the response body as a string; a failed request is an error.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.STRING);
        DISPATCH.addMethod("getBinary", (self, process, args) -> {
            try {
                final byte[] bytes = self.getBinary(args.getRequiredStringValue(0));
                if (bytes == null || bytes.length == 0) {
                    return Janitor.NULL;
                } else {
                    return Janitor.binary(bytes);
                }
            } catch (HttpException e) {
                throw new JanitorNativeException(process, e.getMessage(), e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "getBinary(url): Sends a GET request and returns the response body as binary data, or null if it is empty; a failed request is an error.")
                .setMetaData(Janitor.MetaData.RETURNS, BINARY);

        DISPATCH.addMethod("getJson", (self, process, args) -> {
            try {
                return process.getBuiltins().nullableString(self.getJson(args.getRequiredStringValue(0)));
            } catch (HttpException e) {
                throw new JanitorNativeException(process, e.getMessage(), e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "getJson(url): Sends a GET request that accepts JSON and returns the response body as a string; a failed request is an error.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.STRING);
        DISPATCH.addMethod("postForm", (self, process, args) -> {
            try {
                return process.getBuiltins().nullableString(self.postForm(args.getRequiredStringValue(0), convertToStringStringMap(args.get(1))));
            } catch (HttpException e) {
                throw new JanitorNativeException(process, e.getMessage(), e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "postForm(url, fields): Sends a POST request with the map of fields as URL-encoded form data and returns the response body as a string; a failed request is an error.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.STRING);
        DISPATCH.addMethod("postJson", (self, process, args) -> {
            try {
                return process.getBuiltins().nullableString(self.postJson(args.getRequiredStringValue(0), self.convertToValidJson(process, args.get(1))));
            } catch (HttpException e) {
                throw new JanitorNativeException(process, e.getMessage(), e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "postJson(url, body): Sends a POST request with a JSON body (a JSON string or a value that can be written as JSON) and returns the response body as a string; a failed request is an error.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.STRING);
        DISPATCH.addMethod("putJson", (self, process, args) -> {
            try {
                return process.getBuiltins().nullableString(self.putJson(args.getRequiredStringValue(0), self.convertToValidJson(process, args.get(1))));
            } catch (HttpException e) {
                throw new JanitorNativeException(process, e.getMessage(), e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "putJson(url, body): Sends a PUT request with a JSON body (a JSON string or a value that can be written as JSON) and returns the response body as a string; a failed request is an error.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.STRING);
        DISPATCH.addMethod("patchJson", (self, process, args) -> {
            try {
                return process.getBuiltins().nullableString(self.patchJson(args.getRequiredStringValue(0), self.convertToValidJson(process, args.get(1))));
            } catch (HttpException e) {
                throw new JanitorNativeException(process, e.getMessage(), e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "patchJson(url, body): Sends a PATCH request with a JSON body (a JSON string or a value that can be written as JSON) and returns the response body as a string; a failed request is an error.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.STRING);
    }

    private final Map<String, String> additionalHeaders = new HashMap<>();
    private final Set<String> ignoreErrorHeaders = new HashSet<>();
    private String authHeaderContents = null;
    private int connectTimeoutSeconds = 60;
    private int requestTimeoutSeconds = 300;
    private CopyOnWriteArrayList<String> cookies = null;
    private boolean verbose = false;
    private boolean prettyJson = false;
    private boolean insecure;
    private volatile KeyManager[] keyManagers;
    private InetSocketAddress proxy;
    private boolean convertJsonToPureAscii = false;
    // builtClient/mustRebuild can be read/written from concurrently running scripts that share the
    // same JanitorHttpClient instance (e.g. one bound at module scope, imported by several scripts
    // running in parallel), so both need volatile visibility, and buildClient()/close() need to be
    // mutually exclusive -- see buildClient()/close() below.
    private volatile boolean mustRebuild = false;
    private volatile HttpClient builtClient = null;
    private final Object clientLock = new Object();
    private final RefCounter refCounter = new RefCounter(this::cleanClose);

    public JanitorHttpClient() {
        super(DISPATCH);
    }

    /**
     * @return a new client
     */
    public static JanitorHttpClient create() {
        return new JanitorHttpClient();
    }

    private static Map<String, String> convertToStringStringMap(final JanitorObject janitorObject) {
        final Map<String, String> result = new HashMap<>();
        if (janitorObject instanceof JMap map) {
            for (final JanitorObject key : map.keySet()) {
                final JanitorObject value = map.get(key);
                result.put(key.janitorToString(), value.janitorToString());
            }
        } else {
            throw new IllegalArgumentException("Invalid argument, expected Map: " + janitorObject);
        }
        return result;
    }

    /**
     * Adds a header that is sent with every request.
     * @param header the name of the header
     * @param value the value
     * @return this client
     */
    public JanitorHttpClient addHeader(final String header, final String value) {
        additionalHeaders.put(header, value);
        return this;
    }

    /**
     * @return the timeout for connecting, in seconds
     */
    public int getConnectTimeoutSeconds() {
        return connectTimeoutSeconds;
    }

    /**
     * Sets the timeout for connecting.
     * @param connectTimeoutSeconds the timeout in seconds
     */
    public void setConnectTimeoutSeconds(final int connectTimeoutSeconds) {
        this.connectTimeoutSeconds = connectTimeoutSeconds;
        this.mustRebuild = true;
    }

    /**
     * Makes this client remember the cookies that servers set.
     * @return this client
     */
    public JanitorHttpClient allowCookies() {
        cookies = new CopyOnWriteArrayList<>();
        return this;
    }

    /**
     * Enables HTTP basic authentication.
     * @param username the user name; an empty one disables authentication
     * @param password the password
     * @return this client
     */
    public JanitorHttpClient basic(final String username, final String password) {
        if (username == null || username.isEmpty()) {
            authHeaderContents = null;
        } else {
            authHeaderContents = "Basic " + Base64.getEncoder()
                    .encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
        }
        return this;
    }

    /**
     * Sets whether to ignore security problems such as invalid certificates and host names. This is insecure.
     * @param yes true to ignore them
     * @return this client
     */
    public JanitorHttpClient ignoreSecurityIssues(final boolean yes) {
        insecure = yes;
        mustRebuild = true;
        return this;
    }

    private HttpRequest configureRequest(final HttpRequest.Builder req) {
        if (authHeaderContents != null) {
            req.header(authHeaderName, authHeaderContents);
        }
        if (requestTimeoutSeconds > 0) {
            req.timeout(Duration.of(requestTimeoutSeconds, ChronoUnit.SECONDS));
        }
        additionalHeaders.forEach(req::header);
        if (cookies != null) {
            for (final String cookie : cookies) {
                req.header("Cookie", cookie);
            }
        }
        return req.build();
    }

    private HttpClient buildClient() {
        synchronized (clientLock) {
            if (builtClient == null || mustRebuild) {
                builtClient = _buildClient();
                mustRebuild = false;
            }
            return builtClient;
        }
    }

    private HttpClient _buildClient() {
        try {
            if (insecure) {
                // The JDK still offers no proper way to disable hostname verification, so we need this workaround:
                // https://stackoverflow.com/questions/52988677/allow-insecure-https-connection-for-java-jdk-11-httpclient
                System.setProperty("jdk.internal.httpclient.disableHostnameVerification", "true");
                return HttpClient.newBuilder().sslContext(BlindSSLSocketFactory.getSSLContext(keyManagers))
                        .connectTimeout(Duration.of(connectTimeoutSeconds, ChronoUnit.SECONDS))
                        .followRedirects(HttpClient.Redirect.ALWAYS)
                        .build();
            }
        } catch (Exception e) {
            log.error("FAILED to create an insecure HTTP client!");
        }
        final HttpClient.Builder builder = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .connectTimeout(Duration.of(connectTimeoutSeconds, ChronoUnit.SECONDS));
        if (proxy != null) {
            builder.proxy(ProxySelector.of(proxy));
        }
        if (keyManagers != null) {
            try {
                final SSLContext context = SSLContext.getInstance("TLS");
                context.init(keyManagers, null, null);
                builder.sslContext(context);
            } catch (GeneralSecurityException e) {
                throw new IllegalStateException("cannot set up the client certificate: " + e.getMessage(), e);
            }
        }
        return builder.build();
    }

    /**
     * Makes this client present a certificate to servers that ask for one (TLS client authentication).
     * @param key the private key of the certificate
     * @param chain the certificate, followed by its chain
     * @return this client
     * @throws GeneralSecurityException if the key and the certificate cannot be used together
     */
    public JanitorHttpClient clientCertificate(final PrivateKey key, final List<X509Certificate> chain) throws GeneralSecurityException {
        final char[] password = new char[0];
        final KeyStore store = KeyStore.getInstance("PKCS12");
        try {
            store.load(null, null);
        } catch (IOException e) {
            throw new KeyStoreException(e);
        }
        store.setKeyEntry("client", key, password, chain.toArray(new X509Certificate[0]));
        final KeyManagerFactory factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        factory.init(store, password);
        keyManagers = factory.getKeyManagers();
        mustRebuild = true;
        return this;
    }

    /**
     * Sets the proxy to use.
     * @param proxy the address of the proxy
     * @return this client
     */
    public JanitorHttpClient setProxy(final InetSocketAddress proxy) {
        // Authentication for the proxy has to be supplied separately: https://stackoverflow.com/questions/53333556/proxy-authentication-with-jdk-11-httpclient
        // As the header "Proxy-Authorization".
        this.proxy = proxy;
        return this;
    }

    /**
     * Sets the proxy to use.
     * @param host the host name of the proxy
     * @param port the port of the proxy
     * @return this client
     */
    @SuppressWarnings("UnusedReturnValue")
    public JanitorHttpClient setProxy(final String host, final int port) {
        setProxy(InetSocketAddress.createUnresolved(host, port));
        return this;
    }

    private void report(HttpRequest req, final String body) {
        if (verbose) {
            if (log.isInfoEnabled()) {
                log.info("HTTP {} {}, headers {}, body {}", req.method(), req.uri(), req.headers(), StringHelpers.cut(body, 4000));
            }
        }
    }

    private void report(HttpResponse<?> resp) {
        if (verbose) {
            log.info("HTTP response: status {}, body {}, headers {}", resp.statusCode(), resp.body(), resp.headers());
        }
    }

    /**
     * Sends a DELETE request.
     * @param url the URL
     * @throws HttpException if the request fails or the status is not successful
     */
    public void delete(final String url) throws HttpException {
        final HttpRequest req = configureRequest(HttpRequest.newBuilder(URI.create(url)).DELETE());
        report(req, null);
        var future = buildClient().sendAsync(req, HttpResponse.BodyHandlers.ofString());
        try {
            final HttpResponse<String> resp = future.orTimeout(requestTimeoutSeconds, TimeUnit.SECONDS).join();
            report(resp);
            if (!isSuccess(resp.statusCode())) {
                throw new HttpException(null, resp.statusCode(), "DELETE", url, cleanHeaders(resp.headers().map()), resp.body(), null);
            }
        } catch (RuntimeException e) {
            future.cancel(true);
            throw new HttpException("DELETE", url, e);
        }
    }

    /**
     * @param code an HTTP status code
     * @return true if the code means success; redirects are followed by the client, so a 3xx status that still arrives counts as success, too
     */
    private static boolean isSuccess(final int code) {
        return code >= 200 && code < 400;
    }

    /**
     * Sends a GET request and returns the response body as binary data.
     * @param url the URL
     * @return the response body
     * @throws HttpException if the request fails or the status is not successful
     */
    public byte[] getBinary(final String url) throws HttpException {
        final HttpRequest req = configureRequest(HttpRequest.newBuilder(URI.create(url)).GET());
        report(req, null);
        final CompletableFuture<HttpResponse<byte[]>> future = buildClient().sendAsync(req, HttpResponse.BodyHandlers.ofByteArray());
        try {
            final HttpResponse<byte[]> resp = future.orTimeout(requestTimeoutSeconds, TimeUnit.SECONDS).join();
            report(resp);
            if (isSuccess(resp.statusCode())) {
                return resp.body();
            } else {
                final String body = resp.body() == null || resp.body().length == 0 ? null : new String(resp.body(), StandardCharsets.UTF_8);
                throw new HttpException(null, resp.statusCode(), "GET", url, cleanHeaders(resp.headers().map()), body, null);
            }
        } catch (RuntimeException e) {
            future.cancel(true);
            throw new HttpException("GET", url, e);
        }
    }

    /**
     * Sends a GET request and returns the response body as a string.
     * @param url the URL
     * @return the response body
     * @throws HttpException if the request fails or the status is not successful
     */
    public String getString(final String url) throws HttpException {
        final HttpRequest req = configureRequest(HttpRequest.newBuilder(URI.create(url)).GET());
        report(req, null);
        final var client = buildClient();
        var future = client.sendAsync(req, HttpResponse.BodyHandlers.ofString());
        try {
            final HttpResponse<String> resp = future.orTimeout(requestTimeoutSeconds, TimeUnit.SECONDS).join();
            report(resp);
            if (isSuccess(resp.statusCode())) {
                return resp.body();
            } else {
                throw new HttpException(null, resp.statusCode(), "GET", url, cleanHeaders(resp.headers().map()), resp.body(), null);
            }
        } catch (RuntimeException e) {
            future.cancel(true);
            throw new HttpException("GET", url, e);
        }
    }

    /**
     * Remove unwanted headers, join lists.
     * This method is only useful for displaying headers, not for sending them!
     *
     * @param map a map of headers
     * @return a cleaned version of the map
     */
    private Map<String, String> cleanHeaders(final Map<String, List<String>> map) {
        if (map == null || map.isEmpty()) {
            return Collections.emptyMap();
        }
        final Map<String, String> result = new HashMap<>();
        map.forEach((key, value) -> {
            if (!ignoreErrorHeaders.contains(key.toLowerCase(Locale.ROOT))) {
                if (value.size() == 1) {
                    result.put(key, value.getFirst());
                } else {
                    result.put(key, value.toString());
                }
            }
        });
        return result;
    }

    private Map<String, String> cleanHeadersPlain(final Map<String, String> map) {
        if (map == null || map.isEmpty()) {
            return Collections.emptyMap();
        }
        final Map<String, String> result = new HashMap<>();
        map.forEach((key, value) -> {
            if (!ignoreErrorHeaders.contains(key.toLowerCase(Locale.ROOT))) {
                result.put(key, value);
            }
        });
        return result;
    }

    /**
     * Sends a GET request that asks for JSON, and returns the response body.
     * @param url the URL
     * @return the response body
     * @throws HttpException if the request fails or the status is not successful
     */
    public String getJson(final String url) throws HttpException {
        final HttpRequest req = configureRequest(HttpRequest.newBuilder(URI.create(url)).GET().header("Accept", "application/json; charset=utf-8"));
        report(req, null);
        final var client = buildClient();
        if (verbose) {
            log.info("GET {} with connect timeout {}s, request timeout {}s", url, connectTimeoutSeconds, requestTimeoutSeconds);
        }
        var future = client.sendAsync(req, HttpResponse.BodyHandlers.ofString());
        try {
            final HttpResponse<String> httpResponse = future.orTimeout(requestTimeoutSeconds, TimeUnit.SECONDS).join();
            report(httpResponse);
            final JanitorJsonResponse resp = new JanitorJsonResponse(httpResponse, url, "GET");
            resp.throwIfFailed(resp);
            return resp.getBody();
        } catch (IOException | RuntimeException e) {
            future.cancel(true);
            throw new HttpException("GET", url, e);
        }
    }

    /**
     * Sends a POST request with form data.
     * @param url the URL
     * @param values the form fields
     * @return the response body
     * @throws HttpException if the request fails or the status is not successful
     */
    public String postForm(final String url, final Map<String, String> values) throws HttpException {
        final String body = encodeForm(values);
        final HttpRequest req = configureRequest(
                HttpRequest.newBuilder(
                                URI.create(url))
                        .header("content-type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofByteArray(body.getBytes(StandardCharsets.UTF_8)))

        );
        report(req, body);
        final HttpClient client = buildClient();
        final var future = client.sendAsync(req, HttpResponse.BodyHandlers.ofString());
        try {
            final HttpResponse<String> httpResponse = future.orTimeout(requestTimeoutSeconds, TimeUnit.SECONDS).join();
            report(httpResponse);
            final JanitorJsonResponse resp = new JanitorJsonResponse(httpResponse, url, "POST");
            resp.throwIfFailed(resp);
            return resp.getBody();
        } catch (RuntimeException | IOException e) {
            future.cancel(true);
            throw HttpException.failedPost(url, values.toString(), e);
        }
    }

    private String encodeForm(final Map<String, String> values) {
        final StringBuilder sb = new StringBuilder();
        values.forEach((key, value) -> {
            if (!sb.isEmpty()) {
                sb.append("&");
            }
            sb.append(URLEncoder.encode(key, StandardCharsets.UTF_8));
            sb.append("=");
            sb.append(URLEncoder.encode(value, StandardCharsets.UTF_8));
        });
        return sb.toString();
    }

    /**
     * Sends a POST request with a JSON body.
     * @param url the URL
     * @param json the JSON text
     * @return the response body
     * @throws HttpException if the request fails or the status is not successful
     */
    public String postJson(final String url, final String json) throws HttpException {
        final HttpRequest req = configureRequest(
                HttpRequest.newBuilder(
                                URI.create(url)).POST(HttpRequest.BodyPublishers.ofString(json))
                        .header("Content-Type", "application/json")
                        .header("Accept", "application/json; charset=utf-8")

        );
        report(req, json);
        final var client = buildClient();
        final var future = client.sendAsync(req, HttpResponse.BodyHandlers.ofString());
        try {
            final HttpResponse<String> httpResponse = future.orTimeout(requestTimeoutSeconds, TimeUnit.SECONDS).join();
            report(httpResponse);
            final JanitorJsonResponse resp = new JanitorJsonResponse(httpResponse, url, "POST");
            resp.throwIfFailed(resp);
            return resp.getBody();
        } catch (RuntimeException | IOException e) {
            try {
                future.cancel(true);
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
            throw HttpException.failedPost(url, json, e);
        }
    }

    /**
     * Sends a PUT request with a JSON body.
     * @param url the URL
     * @param json the JSON text
     * @return the response body
     * @throws HttpException if the request fails or the status is not successful
     */
    public String putJson(final String url, final String json) throws HttpException {
        final HttpRequest req = configureRequest(
                HttpRequest.newBuilder(URI.create(url)).PUT(HttpRequest.BodyPublishers.ofString(json))
                        .header("Content-Type", "application/json")
                        .header("Accept", "application/json; charset=utf-8")

        );
        report(req, json);
        final var client = buildClient();
        final var future = client.sendAsync(req, HttpResponse.BodyHandlers.ofString());
        try {
            final HttpResponse<String> httpResponse = future.orTimeout(requestTimeoutSeconds, TimeUnit.SECONDS).join();
            report(httpResponse);
            final JanitorJsonResponse resp = new JanitorJsonResponse(httpResponse, url, "PUT");
            resp.throwIfFailed(resp);
            return resp.getBody();
        } catch (RuntimeException | IOException e) {
            future.cancel(true);
            throw HttpException.failedPut(url, json, e);
        }
    }

    /**
     * Sends a PATCH request with a JSON body.
     * @param url the URL
     * @param json the JSON text
     * @return the response body
     * @throws HttpException if the request fails or the status is not successful
     */
    public String patchJson(final String url, final String json) throws HttpException {
        final HttpRequest req = configureRequest(
                HttpRequest.newBuilder(
                                URI.create(url)).method("PATCH", HttpRequest.BodyPublishers.ofString(json))
                        .header("Content-Type", "application/json")
                        .header("Accept", "application/json; charset=utf-8")

        );
        report(req, json);
        final var client = buildClient();
        final var future = client.sendAsync(req, HttpResponse.BodyHandlers.ofString());
        try {
            final HttpResponse<String> httpResponse = future.orTimeout(requestTimeoutSeconds, TimeUnit.SECONDS).join();
            report(httpResponse);
            final JanitorJsonResponse resp = new JanitorJsonResponse(httpResponse, url, "PATCH");
            resp.throwIfFailed(resp);
            return resp.getBody();

        } catch (RuntimeException | IOException e) {
            future.cancel(true);
            throw HttpException.failedPatch(url, json, e);
        }
    }

    @Override
    public JanitorHttpClient janitorGetHostValue() {
        return this;
    }

    @Override
    public @NotNull String janitorClassName() {
        return "http-client";
    }

    /**
     * Switches on detailed logging of the requests and responses.
     * @return this client
     */
    public JanitorHttpClient verbose() {
        this.verbose = true;
        return this;
    }

    /**
     * Sets response headers that are left out of error reports.
     * @param ignoreResponseHeaders the names of the headers
     */
    public void ignoreErrorHeaders(final Set<String> ignoreResponseHeaders) {
        ignoreResponseHeaders.forEach(header -> ignoreErrorHeaders.add(header.toLowerCase(Locale.ROOT)));
    }

    /* This code from an older HTTP client implementation might still become interesting. As of August 2021, there is no way
       to supply a hostname verifier to the new JDK HttpClient... they apparently just forgot about that.
        https://bugs.openjdk.java.net/browse/JDK-8213309

    private static CloseableHttpClient createAcceptSelfSignedCertificateClient() throws Exception {

        // via https://memorynotfound.com/ignore-certificate-errors-apache-httpclient/

        // use the TrustSelfSignedStrategy to allow Self Signed Certificates
        //SSLContext sslContext = SSLContextBuilder
        //    .create()
        //    .loadTrustMaterial(new TrustSelfSignedStrategy())
        //    .build();

        SSLContext sslContext = BlindSSLSocketFactory.getSSLContext();

        // we can optionally disable hostname verification.
        // if you don't want to further weaken the security, you don't have to include this.
        HostnameVerifier allowAllHosts = new NoopHostnameVerifier();

        // create an SSL Socket Factory to use the SSLContext with the trust self signed certificate strategy
        // and allow all hosts verifier.
        SSLConnectionSocketFactory connectionFactory = new SSLConnectionSocketFactory(sslContext, allowAllHosts);

        final HttpClientConnectionManager cm = PoolingHttpClientConnectionManagerBuilder.create()
            .setSSLSocketFactory(connectionFactory)
            .build();

        // finally create the HttpClient using HttpClient factory methods and assign the ssl socket factory
        return HttpClients
            .custom()
            .setConnectionManager(cm)
            .build();
    }
    */

    /**
     * Sets the bearer token that is sent in the Authorization header.
     * @param token the token
     * @return this client
     */
    public JanitorHttpClient setBearerToken(final String token) {
        return addHeader("Authorization", "Bearer " + token);
    }

    /**
     * Converts a script value to JSON text; strings are used as they are. Depending on the settings, non-ASCII characters are escaped.
     * @param proc the running script process
     * @param arg the value
     * @return the JSON text
     * @throws JanitorArgumentException if the value cannot be converted
     */
    public String convertToValidJson(final JanitorScriptProcess proc, final JanitorObject arg) throws JanitorArgumentException {
        final String json = _convertToValidJson(proc, arg);
        if (json != null && convertJsonToPureAscii) {
            return json.chars()
                    .mapToObj(c -> c < 128 ? String.valueOf((char) c) : String.format("\\u%04x", c))
                    .collect(Collectors.joining());
        }
        return json;
    }

    /**
     * Converts a script value to JSON text; strings are used as they are.
     * @param proc the running script process
     * @param arg the value
     * @return the JSON text
     * @throws JanitorArgumentException if the value cannot be converted
     */
    public String _convertToValidJson(final JanitorScriptProcess proc, final JanitorObject arg) throws JanitorArgumentException {
        if (arg instanceof JString str) {
            return str.janitorGetHostValue();
        }
        if (arg instanceof JsonWriter jw) { // includes every JsonExportable
            try {
                // the process's options apply, e.g. leaving out confidential fields; prettyJson only changes the indentation
                final JsonWriteOptions options = prettyJson ? proc.getJsonWriteOptions().withIndent("  ") : proc.getJsonWriteOptions();
                return proc.getRuntime().getEnvironment().getJsonStreams().write(options, jw);
            } catch (JsonException e) {
                throw new JanitorArgumentException(proc, "failed to convert to JSON: " + arg + " [" + simpleClassNameOf(arg) + "]", e);
            }
        }
        throw new JanitorArgumentException(proc, "failed to convert to JSON: " + arg + " [" + simpleClassNameOf(arg) + "]");
    }

    /**
     * @return the timeout for requests, in seconds
     */
    public int getRequestTimeoutSeconds() {
        return requestTimeoutSeconds;
    }

    /**
     * Sets the timeout for requests.
     * @param requestTimeoutSeconds the timeout in seconds
     */
    public void setRequestTimeoutSeconds(final int requestTimeoutSeconds) {
        this.requestTimeoutSeconds = requestTimeoutSeconds;
    }

    /** Closes the underlying client; called automatically when the reference count drops to zero. */
    public void cleanClose() {
        if (verbose) {
            log.info("closing HTTP client (auto closed via ref counter)");
        }
        close();
    }

    /**
     * Close the currently built HTTP client, if any, and reset our state so that the next call that
     * needs a client (e.g. getString(), postJson(), ...) transparently builds a fresh one via
     * buildClient() -- self-healing, so that closing this object (whether intentionally, via
     * janitorCleanup(), or via a script/closure-scope leaving) never leaves it stuck holding a dead
     * client. This matters in particular because a JanitorHttpClient bound at module scope can be
     * shared and reused by many scripts over a long time, possibly running concurrently -- it must
     * keep working correctly after being "closed" once, not just the first time it's used.
     */
    public void close() {
        final HttpClient clientToClose;
        synchronized (clientLock) {
            clientToClose = builtClient;
            builtClient = null;
            mustRebuild = false;
        }
        if (clientToClose != null && !clientToClose.isTerminated()) {
            if (verbose) {
                log.info("closing HTTP client");
            }
            // client.close can go into a loop for one full day (!) when called, so we work around that by spawning a shutdown thread.
            final Thread cleanupThread = new Thread(clientToClose::shutdownNow);
            cleanupThread.setDaemon(true);
            cleanupThread.start();
        }
    }

    @Override
    public void janitorEnterScope() {
        if (verbose) {
            log.info("entering scope");
        }
        try {
            refCounter.acquire();
        } catch (IllegalStateException e) {
            log.warn("ref counter error {}", e.getMessage());
        }
    }

    @Override
    public void janitorLeaveScope() {
        if (verbose) {
            log.info("leaving scope");
        }
        try {
            refCounter.release();
        } catch (IllegalStateException e) {
            log.warn("ref counter error", e);
        }
    }

    @Override
    public void janitorCleanup() {
        // Used to call builtClient.close() directly here -- the one that can block for up to a full
        // day (see close() above) -- reintroducing exactly the hang close() was written to avoid.
        // Delegating to close() gets the same safe, non-blocking, self-healing behavior here too.
        if (verbose) {
            log.info("auto-closing HTTP client (janitorCleanup)");
        }
        close();
    }

    /** The response to a request, from which errors can be derived. */
    public class JanitorJsonResponse {
        private final String url;
        private final String method;
        private final int code;
        private final Map<String, String> headers;
        private final String body;

        public JanitorJsonResponse(final HttpResponse<String> response, final String url, final String method) throws IOException {
            this.url = url;
            this.method = method;
            code = response.statusCode();
            headers = new HashMap<>();

            for (final var header : response.headers().map().entrySet()) {
                for (final String s : header.getValue()) {
                    if (cookies != null && Objects.equals("Set-Cookie", header.getKey())) {
                        cookies.add(s);
                    }
                    headers.put(header.getKey(), s);
                }
            }
            body = response.body();
        }

        /**
         * @return the HTTP status code
         */
        public int getCode() {
            return code;
        }

        /**
         * @return the response headers
         */
        public Map<String, String> getHeaders() {
            return headers;
        }

        /**
         * @return the response body
         */
        public String getBody() {
            return body;
        }

        /**
         * Throws an exception if the status code indicates a failure, i.e. it is below 200 or 400 and above.
         * @param resp the response
         * @throws HttpException if the request failed
         */
        public void throwIfFailed(final JanitorJsonResponse resp) throws HttpException {
            if (!isSuccess(code)) {
                final String respBody = resp.getBody();
                throw new HttpException(null, code, method, url, cleanHeadersPlain(headers), respBody, null);
            }
        }
    }
}

