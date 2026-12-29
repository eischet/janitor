// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.rest;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The parts of an API description that the entities cannot tell.
 */
public class OpenApiOptions {
    private final @NotNull String title;
    private final @NotNull String version;
    private final @Nullable String description;
    private final @Nullable String serverUrl;
    private final @NotNull Map<String, ApiSecurityScheme> securitySchemes;
    private final @NotNull List<ApiSecurityRequirement> security;

    /**
     * @param title the title of the API
     * @param version the version of the API (not of OpenAPI)
     * @param description a description of the API, or null for none
     * @param serverUrl the URL under which the API is mounted, e.g. {@code "/api"}, or null to leave it out
     * @param securitySchemes how callers authenticate, by name; empty if the description should not say
     * @param security what it takes to call an operation unless {@link RestSecurityDescription} says otherwise: alternatives, of which one is enough; empty if nothing is said
     */
    public OpenApiOptions(@NotNull String title,
                          @NotNull String version,
                          @Nullable String description,
                          @Nullable String serverUrl,
                          @NotNull Map<String, ApiSecurityScheme> securitySchemes,
                          @NotNull List<ApiSecurityRequirement> security) {
        securitySchemes = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(securitySchemes)); // keeps the order of definition
        security = List.copyOf(security);
    
        this.title = title;
        this.version = version;
        this.description = description;
        this.serverUrl = serverUrl;
        this.securitySchemes = securitySchemes;
        this.security = security;
    }

    /**
     * @return the title of the API
     */
    public @NotNull String getTitle() {
        return title;
    }

    /**
     * @return the version of the API (not of OpenAPI)
     */
    public @NotNull String getVersion() {
        return version;
    }

    /**
     * @return a description of the API, or null for none
     */
    public @Nullable String getDescription() {
        return description;
    }

    /**
     * @return the URL under which the API is mounted, e.g. {@code "/api"}, or null to leave it out
     */
    public @Nullable String getServerUrl() {
        return serverUrl;
    }

    /**
     * @return how callers authenticate, by name; empty if the description should not say
     */
    public @NotNull Map<String, ApiSecurityScheme> getSecuritySchemes() {
        return securitySchemes;
    }

    /**
     * @return what it takes to call an operation unless {@link RestSecurityDescription} says otherwise: alternatives, of which one is enough; empty if nothing is said
     */
    public @NotNull List<ApiSecurityRequirement> getSecurity() {
        return security;
    }

    /** @return options with a generic title and version 1.0, and nothing about authentication */
    public static @NotNull OpenApiOptions defaults() {
        return new OpenApiOptions("Janitor ORM API", "1.0", null, null, Map.of(), List.of());
    }

    /**
     * @param serverUrl the URL under which the API is mounted
     * @return a copy of these options with that URL
     */
    public @NotNull OpenApiOptions withServerUrl(final @Nullable String serverUrl) {
        return new OpenApiOptions(title, version, description, serverUrl, securitySchemes, security);
    }

    /**
     * @param description a description of the API
     * @return a copy of these options with that description
     */
    public @NotNull OpenApiOptions withDescription(final @Nullable String description) {
        return new OpenApiOptions(title, version, description, serverUrl, securitySchemes, security);
    }

    /**
     * Declares a way to authenticate. Declaring it does not make the API require it: say that with {@link #withSecurity}.
     * @param name   the name of the scheme, which requirements refer to
     * @param scheme the scheme
     * @return a copy of these options with that scheme
     */
    public @NotNull OpenApiOptions withSecurityScheme(final @NotNull String name, final @NotNull ApiSecurityScheme scheme) {
        final Map<String, ApiSecurityScheme> schemes = new LinkedHashMap<>(securitySchemes);
        schemes.put(name, scheme);
        return new OpenApiOptions(title, version, description, serverUrl, schemes, security);
    }

    /**
     * Says what it takes to call the operations of the API, unless a {@link RestSecurityDescription} says otherwise for one of them. The
     * requirements are alternatives, of which one is enough, e.g. {@code withSecurity(ApiSecurityRequirement.of("bearer"))}.
     * @param requirements the alternatives
     * @return a copy of these options with them, replacing earlier ones
     */
    public @NotNull OpenApiOptions withSecurity(final @NotNull ApiSecurityRequirement... requirements) {
        return new OpenApiOptions(title, version, description, serverUrl, securitySchemes, List.of(requirements));
    }

    /**
     * Makes authentication optional: callers may authenticate, but do not have to; whether anonymous callers get anywhere is up to the policy.
     * Adds to the requirements that were given before.
     * @return a copy of these options
     */
    public @NotNull OpenApiOptions withAnonymousAllowed() {
        final List<ApiSecurityRequirement> requirements = new ArrayList<>(security);
        requirements.add(ApiSecurityRequirement.anonymous());
        return new OpenApiOptions(title, version, description, serverUrl, securitySchemes, requirements);
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof OpenApiOptions that)) {
            return false;
        }
        return Objects.equals(title, that.title)
                && Objects.equals(version, that.version)
                && Objects.equals(description, that.description)
                && Objects.equals(serverUrl, that.serverUrl)
                && Objects.equals(securitySchemes, that.securitySchemes)
                && Objects.equals(security, that.security);
    }

    @Override
    public int hashCode() {
        return Objects.hash(title, version, description, serverUrl, securitySchemes, security);
    }

    @Override
    public String toString() {
        return "OpenApiOptions[title=" + title + ", version=" + version + ", description=" + description + ", serverUrl=" + serverUrl + ", securitySchemes=" + securitySchemes + ", security=" + security + "]";
    }
}
