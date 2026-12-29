// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.brrr;

import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.credentials.JanitorCredentials;
import com.eischet.janitor.api.credentials.TokenCredential;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.modules.JanitorModule;
import com.eischet.janitor.api.modules.JanitorModuleRegistration;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JMap;
import com.eischet.janitor.api.types.builtin.JString;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.api.types.functions.JCallArgs;

import java.util.List;

/** The script module "brrr", which sends push notifications through the Brrr service. */
public class BrrrModule extends JanitorComposed<BrrrModule> implements JanitorModule {

    public static final JanitorModuleRegistration REGISTRATION = new JanitorModuleRegistration("brrr", BrrrModule::new).withDispatcher(() -> BrrrModule.DISPATCH);

    public static final DispatchTable<BrrrModule> DISPATCH = new DispatchTable<>(BrrrModule.class, BrrrModule::new, false);

    static {
        DISPATCH.setMetaData(com.eischet.janitor.api.Janitor.MetaData.HELP, "Sends push notifications through the Brrr service.");
    }

    static {
        DISPATCH.addMethod("send", (self, process, args) -> {
            if (args.size() == 2) {
                return self.sendMessage(process, args.getRequiredStringValue(0), args.get(1));
            } else if (args.size() == 1) {
                return self.sendMessage(process, null, args.get(0));
            } else {
                throw new JanitorArgumentException(process, "send requires at least 1 argument: send([url], message)");
            }
        })
                .setMetaData(Janitor.MetaData.HELP, "send(url, message): Sends a message, given as a Message, a map of its properties or a string with the text, and returns null; the URL is optional and defaults to the BRRR_URL environment variable.");
        DISPATCH.addMethod("sendWithCredential", (self, process, args) -> {
            args.require(2);
            final String name = args.getRequiredStringValue(0);
            final TokenCredential credential = JanitorCredentials.require(process, name, "brrr.sendWithCredential", TokenCredential.class);
            return self.toMessage(process, args.get(1)).sendToSecretUrl(process, credential.getToken(), "brrr.sendWithCredential: credentials " + name);
        })
                .setMetaData(Janitor.MetaData.HELP, "sendWithCredential(credential, message): Like send, but takes the webhook URL from the host's credentials with that name, a token that holds the whole URL, so the script never sees the secret in it; errors do not show the URL.");
        DISPATCH.addMethod("Message", (self, process, args) -> {
            final BrrrMessage message = new BrrrMessage();
            if (args.size() > 0) {
                final JMap map = args.getRequired(0, JMap.class);
                map.applyTo(process, message);
            }
            return message;
        })
                .setMetaData(Janitor.MetaData.HELP, "Message(properties): Creates a new push notification message; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(BrrrMessage.DISPATCHER));
    }

    /**
     * Sends a message.
     * @param process the running script process
     * @param url the URL of the Brrr webhook, or null to use the BRRR_URL environment variable
     * @param messageArg the message, as a BrrrMessage, a map or a string
     * @return null
     * @throws JanitorRuntimeException if the argument is invalid or the message cannot be sent
     */
    public JanitorObject sendMessage(final JanitorScriptProcess process, final String url, final JanitorObject messageArg) throws JanitorRuntimeException {
        final JCallArgs sendArgs = url == null ? JCallArgs.empty("send", process) : new JCallArgs("send", process, List.of(Janitor.string(url)));
        return toMessage(process, messageArg).send(process, sendArgs);
    }

    /**
     * Turns a script's message argument into a message.
     * @param process the running script process
     * @param messageArg the message, as a BrrrMessage, a map or a string
     * @return the message
     * @throws JanitorRuntimeException if the argument is of another type
     */
    private BrrrMessage toMessage(final JanitorScriptProcess process, final JanitorObject messageArg) throws JanitorRuntimeException {
        if (messageArg instanceof BrrrMessage msg) {
            return msg;
        }
        if (messageArg instanceof JMap map) {
            final BrrrMessage message = new BrrrMessage();
            map.applyTo(process, message);
            return message;
        }
        if (messageArg instanceof JString str) {
            final BrrrMessage message = new BrrrMessage();
            message.setMessage(str.janitorGetHostValue());
            return message;
        }
        throw new JanitorArgumentException(process, "send requires a message argument of type BrrrMessage, Map or String");
    }


    public BrrrModule() {
        super(DISPATCH);
    }

}
