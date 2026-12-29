// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.credentials.JanitorCredentials;
import com.eischet.janitor.api.credentials.UsernamePasswordCredential;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.modules.JanitorModule;
import com.eischet.janitor.api.modules.JanitorModuleRegistration;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.builtin.JMap;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.modules.enet.client.EnetClient;
import com.eischet.janitor.modules.enet.client.EnetException;

/**
 * The script module "enet", which wraps {@link EnetClient}:
 * <pre>
 * import enet;
 * server = enet.connect("http://192.168.1.10", {credential: "ENET"});
 * server.channel("Desk lamp").dim(40);
 * </pre>
 */
public class EnetModule extends JanitorComposed<EnetModule> implements JanitorModule {

    public static final JanitorModuleRegistration REGISTRATION = new JanitorModuleRegistration("enet", EnetModule::new).withDispatcher(() -> EnetModule.DISPATCH);

    public static final DispatchTable<EnetModule> DISPATCH = new DispatchTable<>(EnetModule.class, EnetModule::new, false);

    static {
        DISPATCH.setMetaData(Janitor.MetaData.HELP, "Controls lights and blinds through an eNet SMART HOME server (Gira, Jung) on the local network.");
        DISPATCH.addMethod("connect", (self, process, args) -> {
            args.require(2);
            final String url = args.getRequiredStringValue(0);
            final EnetOptions options = new EnetOptions();
            args.getRequired(1, JMap.class).applyTo(process, options);
            final String username;
            final String password;
            if (options.getCredential() != null) {
                final UsernamePasswordCredential credential = JanitorCredentials.require(process, options.getCredential(), "enet.connect", UsernamePasswordCredential.class);
                username = credential.getUsername();
                password = credential.getPassword();
            } else if (options.getUsername() != null && options.getPassword() != null) {
                username = options.getUsername();
                password = options.getPassword();
            } else {
                throw new JanitorArgumentException(process, "enet.connect: the options need a username and a password, or a credential");
            }
            final EnetServer server = call(process, () -> {
                final EnetClient client = new EnetClient(url, username, password, options.getFingerprint(), options.timeout());
                try {
                    client.login();
                } catch (EnetException e) {
                    client.close();
                    throw e;
                }
                return new EnetServer(client);
            });
            process.registerCleanable(server); // logs out when the script ends
            return server;
        }).setMetaData(Janitor.MetaData.HELP, "connect(url, options): Logs in to the eNet server at the address and returns it; options is a map with username and password or credential, and optionally fingerprint and timeout.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(EnetServer.DISPATCH));
    }

    public EnetModule() {
        super(DISPATCH);
    }

    /** A call of the Java client. */
    interface ClientCall<T> {
        T run();
    }

    /** A command of the Java client, which returns nothing. */
    interface ClientCommand {
        void run();
    }

    /**
     * Runs a call of the Java client and turns its exceptions into script errors.
     */
    static <T> T call(final JanitorScriptProcess process, final ClientCall<T> call) throws JanitorRuntimeException {
        try {
            return call.run();
        } catch (EnetException e) {
            throw new JanitorNativeException(process, e.getMessage(), e);
        }
    }

    /**
     * Runs a command of the Java client and turns its exceptions into script errors.
     */
    static void command(final JanitorScriptProcess process, final ClientCommand command) throws JanitorRuntimeException {
        call(process, () -> {
            command.run();
            return null;
        });
    }
}
