// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.credentials.JanitorCredentials;
import com.eischet.janitor.api.credentials.TokenCredential;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.modules.JanitorModule;
import com.eischet.janitor.api.modules.JanitorModuleRegistration;
import com.eischet.janitor.api.types.builtin.JMap;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.api.types.functions.JCallArgs;
import com.eischet.janitor.modules.hue.client.HueClient;
import com.eischet.janitor.modules.hue.client.HueException;

/**
 * The script module "hue", which wraps {@link HueClient}:
 * <pre>
 * import hue;
 * bridge = hue.connect("192.168.1.20", {credential: "HUE"});
 * bridge.group("Office").dim(40);
 * </pre>
 */
public class HueModule extends JanitorComposed<HueModule> implements JanitorModule {

    public static final JanitorModuleRegistration REGISTRATION = new JanitorModuleRegistration("hue", HueModule::new).withDispatcher(() -> HueModule.DISPATCH);

    public static final DispatchTable<HueModule> DISPATCH = new DispatchTable<>(HueModule.class, HueModule::new, false);

    static {
        DISPATCH.setMetaData(Janitor.MetaData.HELP, "Controls the lights of a Philips Hue bridge on the local network.");
        DISPATCH.addMethod("connect", (self, process, args) -> {
            args.require(1, 2);
            final HueOptions options = options(process, args);
            final String key;
            if (options.getCredential() != null) {
                key = JanitorCredentials.require(process, options.getCredential(), "hue.connect", TokenCredential.class).getToken();
            } else if (options.getKey() != null) {
                key = options.getKey();
            } else {
                throw new JanitorArgumentException(process, "hue.connect: the options need a key or a credential; hue.pair creates a key");
            }
            final HueBridge bridge = new HueBridge(call(process, () -> new HueClient(args.getRequiredStringValue(0), key, options.getFingerprint(), options.timeout())));
            process.registerCleanable(bridge);
            return bridge;
        }).setMetaData(Janitor.MetaData.HELP, "connect(host, options): Returns the bridge at the address; options is a map with key or credential, and optionally fingerprint and timeout. Sends nothing yet, so a wrong key shows on the first use.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(HueBridge.DISPATCH));
        DISPATCH.addMethod("pair", (self, process, args) -> {
            args.require(1, 3);
            final HueOptions options = new HueOptions();
            final JMap map = args.size() > 2 ? args.getNullable(2, JMap.class) : null;
            if (map != null) {
                map.applyTo(process, options);
            }
            final String host = args.getRequiredStringValue(0);
            final String name = args.getOptionalStringValue(1, "script");
            return Janitor.string(call(process, () -> HueClient.pair(host, name, options.getFingerprint(), options.timeout())));
        }).setMetaData(Janitor.MetaData.HELP, "pair(host, name, options): Registers with the bridge and returns the application key, which gives full control over the bridge and does not expire; press the button on the bridge up to 30 seconds before. The optional name (up to 19 characters) is stored with the key; options is an optional map with fingerprint and timeout.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.STRING);
    }

    public HueModule() {
        super(DISPATCH);
    }

    private static HueOptions options(final JanitorScriptProcess process, final JCallArgs args) throws JanitorRuntimeException {
        final HueOptions options = new HueOptions();
        final JMap map = args.size() > 1 ? args.getNullable(1, JMap.class) : null;
        if (map != null) {
            map.applyTo(process, options);
        }
        return options;
    }

    /** A call of the Java client that may also read script arguments. */
    interface ClientCall<T> {
        T run() throws JanitorRuntimeException;
    }

    /**
     * Runs a call of the Java client and turns its exceptions into script errors.
     */
    static <T> T call(final JanitorScriptProcess process, final ClientCall<T> call) throws JanitorRuntimeException {
        try {
            return call.run();
        } catch (HueException e) {
            throw new JanitorNativeException(process, e.getMessage(), e);
        }
    }
}
