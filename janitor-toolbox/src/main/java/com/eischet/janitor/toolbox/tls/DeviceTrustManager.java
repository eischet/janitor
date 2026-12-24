// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.toolbox.tls;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedTrustManager;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Checks the certificate of a device on the local network, which usually has none that a browser would accept: it is
 * self-signed or issued by the manufacturer, and does not name the IP address the device is reached at.
 * <ul>
 *     <li>With a fingerprint, exactly the certificate with this SHA-256 fingerprint is accepted.</li>
 *     <li>Without one, but with the manufacturer's root certificates, a certificate issued by one of them is accepted,
 *     whatever host name it is for.</li>
 *     <li>With neither, the usual rules of the JVM apply, including the host name.</li>
 * </ul>
 * This affects only the connections that use the {@link #createContext() context}, never the rest of the JVM. The error for a
 * rejected certificate names its fingerprint, so that it can be compared and configured.
 */
public class DeviceTrustManager extends X509ExtendedTrustManager {

    private final @Nullable String fingerprint;
    private final @NotNull X509ExtendedTrustManager delegate;
    private final boolean checkHostName;

    /**
     * @param fingerprint the SHA-256 fingerprint of the only accepted certificate in hex, with or without colons, or null
     * @param roots the root certificates of the manufacturer; may be empty
     * @throws GeneralSecurityException if the root certificates cannot be used
     */
    public DeviceTrustManager(final @Nullable String fingerprint, final @NotNull List<X509Certificate> roots) throws GeneralSecurityException {
        this.fingerprint = fingerprint == null || fingerprint.isBlank() ? null : normalize(fingerprint);
        this.checkHostName = roots.isEmpty();
        final TrustManagerFactory factory;
        if (roots.isEmpty()) {
            factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            factory.init((KeyStore) null);
        } else {
            // "PKIX" and not the default algorithm, which a host application may have replaced by one that trusts more
            factory = TrustManagerFactory.getInstance("PKIX");
            final KeyStore store = KeyStore.getInstance("PKCS12");
            try {
                store.load(null, null);
            } catch (java.io.IOException e) {
                throw new GeneralSecurityException("cannot create an empty key store", e);
            }
            for (int i = 0; i < roots.size(); i++) {
                store.setCertificateEntry("root" + i, roots.get(i));
            }
            factory.init(store);
        }
        this.delegate = extended(factory.getTrustManagers());
    }

    private static X509ExtendedTrustManager extended(final TrustManager[] managers) throws GeneralSecurityException {
        for (final TrustManager manager : managers) {
            if (manager instanceof X509ExtendedTrustManager extended) {
                return extended;
            }
        }
        throw new GeneralSecurityException("the JVM offers no X509ExtendedTrustManager");
    }

    private static String normalize(final String fingerprint) {
        final String hex = fingerprint.replaceAll("[:\\s]", "").toLowerCase(Locale.ROOT);
        if (!hex.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("not a SHA-256 fingerprint, which has 64 hex digits: " + fingerprint);
        }
        return hex;
    }

    /**
     * @param certificate a certificate
     * @return its SHA-256 fingerprint, as upper case hex with colons
     * @throws CertificateException if the certificate cannot be encoded
     */
    public static @NotNull String fingerprintOf(final @NotNull X509Certificate certificate) throws CertificateException {
        try {
            return HexFormat.ofDelimiter(":").withUpperCase().formatHex(MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded()));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new CertificateException("SHA-256 is not available", e);
        }
    }

    /**
     * @return a TLS context whose connections are checked by this trust manager
     * @throws GeneralSecurityException if the context cannot be created
     */
    public @NotNull SSLContext createContext() throws GeneralSecurityException {
        final SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, new TrustManager[]{this}, null);
        return context;
    }

    /** The regular check, which the variants of checkServerTrusted do with what they know about the connection. */
    private interface Check {
        void run() throws CertificateException;
    }

    private void check(final X509Certificate[] chain, final Check regular) throws CertificateException {
        final String actual = fingerprintOf(chain[0]);
        if (fingerprint != null) {
            if (!normalize(actual).equals(fingerprint)) {
                throw new CertificateException("the certificate has another SHA-256 fingerprint than expected: " + actual);
            }
            return;
        }
        try {
            regular.run();
        } catch (CertificateException e) {
            throw new CertificateException("the certificate is not trusted; its SHA-256 fingerprint is " + actual + " (" + e.getMessage() + ")", e);
        }
    }

    @Override
    public void checkServerTrusted(final X509Certificate[] chain, final String authType) throws CertificateException {
        check(chain, () -> delegate.checkServerTrusted(chain, authType));
    }

    @Override
    public void checkServerTrusted(final X509Certificate[] chain, final String authType, final Socket socket) throws CertificateException {
        // the variant with the socket also checks the host name
        check(chain, checkHostName ? () -> delegate.checkServerTrusted(chain, authType, socket) : () -> delegate.checkServerTrusted(chain, authType));
    }

    @Override
    public void checkServerTrusted(final X509Certificate[] chain, final String authType, final SSLEngine engine) throws CertificateException {
        // the variant with the engine also checks the host name
        check(chain, checkHostName ? () -> delegate.checkServerTrusted(chain, authType, engine) : () -> delegate.checkServerTrusted(chain, authType));
    }

    @Override
    public void checkClientTrusted(final X509Certificate[] chain, final String authType) throws CertificateException {
        delegate.checkClientTrusted(chain, authType);
    }

    @Override
    public void checkClientTrusted(final X509Certificate[] chain, final String authType, final Socket socket) throws CertificateException {
        delegate.checkClientTrusted(chain, authType, socket);
    }

    @Override
    public void checkClientTrusted(final X509Certificate[] chain, final String authType, final SSLEngine engine) throws CertificateException {
        delegate.checkClientTrusted(chain, authType, engine);
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
        return delegate.getAcceptedIssuers();
    }
}
