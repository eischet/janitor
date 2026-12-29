// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor;

import com.eischet.janitor.api.credentials.CertificateCredential;
import com.eischet.janitor.api.credentials.ClientSecretCredential;
import com.eischet.janitor.api.credentials.PrivateKeyCredential;
import com.eischet.janitor.api.credentials.TokenCredential;
import com.eischet.janitor.api.credentials.UsernamePasswordCredential;
import org.jetbrains.annotations.NotNull;

import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.List;

/**
 * Credentials with fixed values, for tests that play the host.
 */
public class TestCredentials {

    private TestCredentials() {
    }

    /**
     * A user name and password.
     */
    public static class Password implements UsernamePasswordCredential {
        private final String name;
        private final String username;
        private final String password;

        public Password(final String name, final String username, final String password) {
            this.name = name;
            this.username = username;
            this.password = password;
        }

        @Override
        public @NotNull String getName() {
            return name;
        }

        @Override
        public @NotNull String getUsername() {
            return username;
        }

        @Override
        public @NotNull String getPassword() {
            return password;
        }
    }

    /**
     * A token.
     */
    public static class Token implements TokenCredential {
        private final String name;
        private final String token;

        public Token(final String name, final String token) {
            this.name = name;
            this.token = token;
        }

        @Override
        public @NotNull String getName() {
            return name;
        }

        @Override
        public @NotNull String getToken() {
            return token;
        }
    }

    /**
     * A client id and its secret.
     */
    public static class Client implements ClientSecretCredential {
        private final String name;
        private final String clientId;
        private final String clientSecret;

        public Client(final String name, final String clientId, final String clientSecret) {
            this.name = name;
            this.clientId = clientId;
            this.clientSecret = clientSecret;
        }

        @Override
        public @NotNull String getName() {
            return name;
        }

        @Override
        public @NotNull String getClientId() {
            return clientId;
        }

        @Override
        public @NotNull String getClientSecret() {
            return clientSecret;
        }
    }

    /**
     * A private key as text, with the client and the user it stands for.
     */
    public static class Key implements PrivateKeyCredential {
        private final String name;
        private final String clientId;
        private final String subject;
        private final String privateKey;

        public Key(final String name, final String clientId, final String subject, final String privateKey) {
            this.name = name;
            this.clientId = clientId;
            this.subject = subject;
            this.privateKey = privateKey;
        }

        @Override
        public @NotNull String getName() {
            return name;
        }

        @Override
        public @NotNull String getClientId() {
            return clientId;
        }

        @Override
        public @NotNull String getSubject() {
            return subject;
        }

        @Override
        public @NotNull String getPrivateKey() {
            return privateKey;
        }
    }

    /**
     * A private key with its certificate chain.
     */
    public static class Certificate implements CertificateCredential {
        private final String name;
        private final PrivateKey privateKey;
        private final List<X509Certificate> certificateChain;

        public Certificate(final String name, final PrivateKey privateKey, final List<X509Certificate> certificateChain) {
            this.name = name;
            this.privateKey = privateKey;
            this.certificateChain = certificateChain;
        }

        @Override
        public @NotNull String getName() {
            return name;
        }

        @Override
        public @NotNull PrivateKey getPrivateKey() {
            return privateKey;
        }

        @Override
        public @NotNull List<X509Certificate> getCertificateChain() {
            return certificateChain;
        }
    }
}
