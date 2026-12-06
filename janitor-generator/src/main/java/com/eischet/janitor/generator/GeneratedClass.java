// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.generator;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.generator.types.SimpleBuiltinType;
import com.eischet.janitor.generator.writing.CodeOutputStream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.LinkedList;
import java.util.List;
import java.util.function.Consumer;

/** A Java class that is going to be generated: it consists of a name and fields, for which accessors and a dispatch table are generated. */
public class GeneratedClass extends JanitorComposed<GeneratedClass> implements JavaType {

    public static final DispatchTable<GeneratedClass> DISPATCH = new DispatchTable<>(GeneratedClass.class);

    static {
        DISPATCH.addStringProperty("name", GeneratedClass::getName)
                .setMetaData(Janitor.MetaData.HELP, "name: The name of the class to generate; read-only.");
    }


    private final @NotNull Generator generator;
    private final @NotNull String name;
    private final @NotNull List<GeneratedField> fields = new LinkedList<>();

    public GeneratedClass(final @NotNull Generator generator, final @NotNull String name) {
        super(DISPATCH);
        this.generator = generator;
        this.name = name;
    }

    /**
     * Generates the source code of this class.
     * @param generator the generator that this class belongs to, which supplies the package name
     * @return the Java source code
     */
    public String generate(final Generator generator) {
        final var out = new CodeOutputStream();
        out.write("package ").write(generator.getJavaPackageName()).write(";").newline();
        out.emptyLine();

        out.writeLine("import com.eischet.janitor.api.types.dispatch.DispatchTable;");
        // TODO: import all required external types, sorted by package
        out.writeLine("import org.jetbrains.annotations.NotNull;");
        out.writeLine("import org.jetbrains.annotations.Nullable;");

        out.newline();
        out.write("public class ").write(name).space().startBlock();

        out.emptyLine();
        out.write("    public static final DispatchTable<").write(name).write("> DISPATCH = new DispatchTable<>(").write(name).write(".class);").newline();
        out.emptyLine();
        out.writeIndent().write("static {").newline();
        for (final var field : fields) {
            field.generateDispatch(out);
        }
        // TODO: iterate all fields and create DISPATCH entries where possible
        // TODO: add an optional static block
        out.writeIndent().write("}").newline();
        out.emptyLine();

        for (final var field : fields) {
            field.generateDeclaration(out);
        }
        out.emptyLine();

        // TODO: constructor

        for (final var field : fields) {
            field.generateGetter(out);
            field.generateSetter(out);
            field.generateWither(out);
        }

        out.endBlock();
        return out.toString();
    }


    @Override
    public String getPackageName() {
        return generator.getJavaPackageName();
    }

    @Override
    public String getName() {
        return name;
    }

    /**
     * @return the fields of this class
     */
    public @NotNull @Unmodifiable List<GeneratedField> getFields() {
        return List.copyOf(fields);
    }


    /**
     * Adds a field.
     * @param type the type of the field
     * @param name the name of the field
     * @return this class
     */
    public GeneratedClass addField(final @NotNull JavaType type,
                                   final @NotNull String name) {
        return addField(type, name, null);
    }

    /**
     * Adds a field, and lets a customizer adjust it.
     * @param type the type of the field
     * @param name the name of the field
     * @param customizer adjusts the field, may be null
     * @return this class
     */
    public GeneratedClass addField(final @NotNull JavaType type,
                                   final @NotNull String name,
                                   final @Nullable Consumer<@NotNull GeneratedField> customizer) {
        final var field = new GeneratedField(this, name, type);
        fields.add(field);
        if (customizer != null) {
            customizer.accept(field);
        }
        return this;
    }



}
