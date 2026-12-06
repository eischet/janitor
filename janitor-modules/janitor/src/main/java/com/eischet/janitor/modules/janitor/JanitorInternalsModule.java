// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.janitor;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.modules.JanitorModuleRegistration;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.version.Revision;

import java.util.Arrays;

/** The script module "janitor", which offers information about the Janitor runtime and its host. */
public class JanitorInternalsModule extends JanitorComposed<JanitorInternalsModule> implements com.eischet.janitor.api.modules.JanitorModule {

    public static final DispatchTable<JanitorInternalsModule> dispatcher = new DispatchTable<>(JanitorInternalsModule.class, JanitorInternalsModule::new, false);

    static {
        dispatcher.setMetaData(com.eischet.janitor.api.Janitor.MetaData.HELP, "Information about the Janitor runtime.");
    }

    public static final JanitorModuleRegistration REGISTRATION = new JanitorModuleRegistration("janitor", JanitorInternalsModule::new).withDispatcher(() -> JanitorInternalsModule.dispatcher);

    /**
     * The "host" is the hosting application.
     * You can set this to a name identifying your own application.
     *
     */
    public static String host = "unknown";

    /**
     * Host name for the standalone interpreter (module "janitor-repl").
     */
    public static final String HOST_STANDALONE = "standalone";

    /**
     * Host name for the maven plugin (module "janitor-maven-plugin").
     */
    public static final String HOST_MAVEN = "maven";

    /**
     * Command line arguments, to be set externally.
     */
    public static String[] args;

    static {
        dispatcher.addStringProperty("revision", self -> Revision.REVISION)
                .setMetaData(Janitor.MetaData.HELP, "revision: The revision (version) of the Janitor runtime; read-only.");
        dispatcher.addStringProperty("host", self -> host)
                .setMetaData(Janitor.MetaData.HELP, "host: Name of the host application that runs the script, e.g. \"standalone\" or \"maven\", or \"unknown\"; read-only.");
        dispatcher.addListProperty("args", self -> {
            if (args == null) {
                return Janitor.list();
            } else {
                return Janitor.list(Arrays.stream(args).map(Janitor::string));
            }
        }).setMetaData(Janitor.MetaData.HELP, "args: List of the command line arguments as strings; empty if there are none; read-only.");
    }

    public JanitorInternalsModule() {
        super(dispatcher);
    }

}
