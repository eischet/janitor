// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.rest;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;

/**
 * What the {@link OrmRestHandler} answers, independent of any HTTP framework.
 */
public class RestResponse {
    private final int status;
    private final @Nullable String contentType;
    private final @NotNull Map<String, String> headers;
    private final @Nullable String body;

    /**
     * @param status the HTTP status code
     * @param contentType the media type of the body, or null if there is no body
     * @param headers further response headers
     * @param body the body as text (JSON), or null if there is none
     */
    public RestResponse(int status,
                        @Nullable String contentType,
                        @NotNull Map<String, String> headers,
                        @Nullable String body) {
        headers = Map.copyOf(headers);
    
        this.status = status;
        this.contentType = contentType;
        this.headers = headers;
        this.body = body;
    }

    /**
     * @return the HTTP status code
     */
    public int getStatus() {
        return status;
    }

    /**
     * @return the media type of the body, or null if there is no body
     */
    public @Nullable String getContentType() {
        return contentType;
    }

    /**
     * @return further response headers
     */
    public @NotNull Map<String, String> getHeaders() {
        return headers;
    }

    /**
     * @return the body as text (JSON), or null if there is none
     */
    public @Nullable String getBody() {
        return body;
    }

    /** @return a response without body */
    public static @NotNull RestResponse empty(final int status, final @NotNull Map<String, String> headers) {
        return new RestResponse(status, null, headers, null);
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof RestResponse that)) {
            return false;
        }
        return status == that.status
                && Objects.equals(contentType, that.contentType)
                && Objects.equals(headers, that.headers)
                && Objects.equals(body, that.body);
    }

    @Override
    public int hashCode() {
        return Objects.hash(status, contentType, headers, body);
    }

    @Override
    public String toString() {
        return "RestResponse[status=" + status + ", contentType=" + contentType + ", headers=" + headers + ", body=" + body + "]";
    }
}
