// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;

/** Options for connecting to a Hue bridge, which scripts pass as a map. */
public class HueOptions extends JanitorComposed<HueOptions> {

    public static final DispatchTable<HueOptions> DISPATCH = new DispatchTable<>(HueOptions.class, HueOptions::new);

    static {
        DISPATCH.addStringProperty("key", HueOptions::getKey, HueOptions::setKey)
                .setMetaData(Janitor.MetaData.HELP, "key: The application key, as returned by hue.pair; writable.");
        DISPATCH.addStringProperty("credential", HueOptions::getCredential, HueOptions::setCredential)
                .setMetaData(Janitor.MetaData.HELP, "credential: The name of the host's credentials, a token that holds the application key, instead of key; the script never sees the key; writable.");
        DISPATCH.addStringProperty("fingerprint", HueOptions::getFingerprint, HueOptions::setFingerprint)
                .setMetaData(Janitor.MetaData.HELP, "fingerprint: The SHA-256 fingerprint of the bridge's certificate, only needed for a bridge whose certificate was not issued by the manufacturer; writable.");
        DISPATCH.addSecondsProperty("timeout", HueOptions::getTimeoutSeconds, HueOptions::setTimeoutSeconds)
                .setMetaData(Janitor.MetaData.HELP, "timeout: Time limit for connecting and for each request (default 10 seconds; 0 or less means the default); writable, as a number of seconds or a duration like @5s.");
    }

    private String key;
    private String credential;
    private String fingerprint;
    private int timeoutSeconds = 10;

    public HueOptions() {
        super(DISPATCH);
    }

    public String getKey() {
        return key;
    }

    public void setKey(final String key) {
        this.key = key;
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
        this.timeoutSeconds = timeoutSeconds > 0 ? timeoutSeconds : 10;
    }

    @NotNull Duration timeout() {
        return Duration.ofSeconds(timeoutSeconds);
    }
}
