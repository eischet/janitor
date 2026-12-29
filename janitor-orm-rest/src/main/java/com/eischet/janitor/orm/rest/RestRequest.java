// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.rest;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * A request as the {@link OrmRestHandler} sees it, independent of any HTTP framework.
 *
 * @param <U>     the type of the user
 */
public class RestRequest<U> {
    private final @NotNull String method;
    private final @NotNull String path;
    private final @NotNull Map<String, List<String>> query;
    private final @NotNull Map<String, String> headers;
    private final @Nullable String body;
    private final @Nullable U user;

    /**
     * @param method the HTTP method, e.g. "GET"
     * @param path the path below the place where the API is mounted, already decoded, e.g. "/items/5"
     * @param query the decoded query parameters; a parameter can occur several times
     * @param headers the request headers; the names are compared case-insensitively
     * @param body the body as text, or null if there is none
     * @param user who is calling, as the HTTP binding found out; handed to the {@link RestPolicy}; null for an anonymous caller
     */
    public RestRequest(@NotNull String method,
                       @NotNull String path,
                       @NotNull Map<String, List<String>> query,
                       @NotNull Map<String, String> headers,
                       @Nullable String body,
                       @Nullable U user) {
        method = method.toUpperCase(Locale.ROOT);
        final Map<String, String> lowered = new HashMap<>();
        headers.forEach((name, value) -> lowered.put(name.toLowerCase(Locale.ROOT), value));
        headers = Map.copyOf(lowered);
        query = Map.copyOf(query);
    
        this.method = method;
        this.path = path;
        this.query = query;
        this.headers = headers;
        this.body = body;
        this.user = user;
    }

    /**
     * @return the HTTP method, e.g. "GET"
     */
    public @NotNull String getMethod() {
        return method;
    }

    /**
     * @return the path below the place where the API is mounted, already decoded, e.g. "/items/5"
     */
    public @NotNull String getPath() {
        return path;
    }

    /**
     * @return the decoded query parameters; a parameter can occur several times
     */
    public @NotNull Map<String, List<String>> getQuery() {
        return query;
    }

    /**
     * @return the request headers; the names are compared case-insensitively
     */
    public @NotNull Map<String, String> getHeaders() {
        return headers;
    }

    /**
     * @return the body as text, or null if there is none
     */
    public @Nullable String getBody() {
        return body;
    }

    /**
     * @return who is calling, as the HTTP binding found out; handed to the {@link RestPolicy}; null for an anonymous caller
     */
    public @Nullable U getUser() {
        return user;
    }

    /**
     * @param method the HTTP method
     * @param path   the path
     * @param user   the user, or null
     * @param <U>    the type of the user
     * @return a request without parameters, headers and body
     */
    public static <U> @NotNull RestRequest<U> of(final @NotNull String method, final @NotNull String path, final @Nullable U user) {
        return new RestRequest<>(method, path, Map.of(), Map.of(), null, user);
    }

    /**
     * @param name the name of a query parameter
     * @return its first value, or null if it is absent
     */
    public @Nullable String param(final @NotNull String name) {
        final List<String> values = query.get(name);
        return values == null || values.isEmpty() ? null : values.get(0);
    }

    /**
     * @param name the name of a header, in any case
     * @return its value, or null if it is absent
     */
    public @Nullable String header(final @NotNull String name) {
        return headers.get(name.toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof RestRequest<?> that)) {
            return false;
        }
        return Objects.equals(method, that.method)
                && Objects.equals(path, that.path)
                && Objects.equals(query, that.query)
                && Objects.equals(headers, that.headers)
                && Objects.equals(body, that.body)
                && Objects.equals(user, that.user);
    }

    @Override
    public int hashCode() {
        return Objects.hash(method, path, query, headers, body, user);
    }

    @Override
    public String toString() {
        return "RestRequest[method=" + method + ", path=" + path + ", query=" + query + ", headers=" + headers + ", body=" + body + ", user=" + user + "]";
    }
}
