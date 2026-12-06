// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.generator;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.modules.JanitorModule;
import com.eischet.janitor.api.modules.JanitorModuleRegistration;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;

/** The script module "generator", which lets scripts generate Java code. */
public class GeneratorModule extends JanitorComposed<GeneratorModule> implements JanitorModule {

    public static final DispatchTable<GeneratorModule> DISPATCH = new DispatchTable<>(GeneratorModule.class, GeneratorModule::new);

    static {
        DISPATCH.setMetaData(com.eischet.janitor.api.Janitor.MetaData.HELP, "Generates Java source code, e.g. entity classes with their dispatch tables, from a description written in a script.");
    }

    public static final JanitorModuleRegistration REGISTRATION = new JanitorModuleRegistration("generator", GeneratorModule::new).withDispatcher(() -> GeneratorModule.DISPATCH);

    static {
        DISPATCH.addMethod("Generator", (self, process, arguments) -> arguments.applyOptionalMap(process, new Generator()))
                .setMetaData(Janitor.MetaData.HELP, "Generator(properties): Creates a new Java code generator; an optional map argument is applied to its properties.");
    }

    public GeneratorModule() {
        super(DISPATCH);
    }

}
