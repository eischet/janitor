// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;

/** Options for connecting to an eNet server, which scripts pass as a map. */
public class EnetOptions extends JanitorComposed<EnetOptions> {

    public static final DispatchTable<EnetOptions> DISPATCH = new DispatchTable<>(EnetOptions.class, EnetOptions::new);

    static {
        DISPATCH.addStringProperty("username", EnetOptions::getUsername, EnetOptions::setUsername)
                .setMetaData(Janitor.MetaData.HELP, "username: The name of a user of the server; writable.");
        DISPATCH.addStringProperty("password", EnetOptions::getPassword, EnetOptions::setPassword)
                .setMetaData(Janitor.MetaData.HELP, "password: The password of the user; writable.");
        DISPATCH.addStringProperty("credential", EnetOptions::getCredential, EnetOptions::setCredential)
                .setMetaData(Janitor.MetaData.HELP, "credential: The name of the host's credentials, a user name and password, instead of username and password; the script never sees them; writable.");
        DISPATCH.addStringProperty("fingerprint", EnetOptions::getFingerprint, EnetOptions::setFingerprint)
                .setMetaData(Janitor.MetaData.HELP, "fingerprint: The SHA-256 fingerprint of the server's certificate, needed for https with a self-signed certificate; writable.");
        DISPATCH.addSecondsProperty("timeout", EnetOptions::getTimeoutSeconds, EnetOptions::setTimeoutSeconds)
                .setMetaData(Janitor.MetaData.HELP, "timeout: Time limit for connecting and for each request (default 30 seconds; 0 or less means the default); writable, as a number of seconds or a duration like @10s.");
    }

    private String username;
    private String password;
    private String credential;
    private String fingerprint;
    private int timeoutSeconds = 30;

    public EnetOptions() {
        super(DISPATCH);
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(final String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(final String password) {
        this.password = password;
    }

    public String getCredential() {
        return credential;
    }

    public void setCredential(final String credential) {
        this.credential = credential;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public void setFingerprint(final String fingerprint) {
        this.fingerprint = fingerprint;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(final int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds > 0 ? timeoutSeconds : 30;
    }

    @NotNull Duration timeout() {
        return Duration.ofSeconds(timeoutSeconds);
    }
}
