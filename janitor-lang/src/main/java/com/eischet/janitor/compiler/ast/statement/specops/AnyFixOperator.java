// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.compiler.ast.statement.specops;

import com.eischet.janitor.api.types.JAssignable;
import com.eischet.janitor.compiler.ast.statement.assignment.Assignment;
import com.eischet.janitor.runtime.JanitorSemantics;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.glue.JanitorControlFlowException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.scopes.ScopedVariable;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.compiler.ast.expression.Expression;
import com.eischet.janitor.compiler.ast.expression.Identifier;
import com.eischet.janitor.compiler.ast.statement.Statement;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonExportableObject;
import com.eischet.janitor.toolbox.json.api.JsonOutputStream;
import org.jetbrains.annotations.NotNull;

import static com.eischet.janitor.api.util.ObjectUtilities.simpleClassNameOf;

/**
 * Abstract base class for any fix operator (prefix or postfix).
 * You might have noticed that most operators are statements, not expressions.
 * These operators are expressions, to, so you can use them in other expressions: foo = bar++.
 * However, you cannot say this in Janitor: foo = bar += 1
 */
public abstract class AnyFixOperator extends Statement implements Expression, JsonExportableObject {
    private final Expression expr;

    /**
     * Constructor.
     *
     * @param location where
     * @param expr     what to operate on
     */
    public AnyFixOperator(final Location location, final Expression expr) {
        super(location);
        this.expr = expr;
    }

    @Override
    public @NotNull JanitorObject evaluate(final JanitorScriptProcess process) throws JanitorRuntimeException {
        process.setCurrentLocation(getLocation());
        process.trace(() -> this + " : expr=" + expr);
        if (expr instanceof Identifier) {
            process.countInstruction();
            final String id = ((Identifier) expr).getText();
            final ScopedVariable scoped = process.lookupScopedVar(id);
            if (scoped == null) {
                throw new JanitorArgumentException(process, "variable not bound: '" + id + "'. cannot apply " + describe() + " to it.");
            }
            final JanitorObject currentValue = scoped.getVariable().janitorUnpack(); // or this?? final Variable currentValue = expr.evaluate(runningScript);
            final JanitorObject newValue = operate(process, currentValue);
            scoped.getScope().assign(process, id, newValue);
            return pick(currentValue, newValue);
        }
        // e.g. list[0]++ or map.key++; the target is evaluated only once, like in list[0] += 1
        final JanitorObject target = expr.evaluateForAssignment(process);
        process.countInstruction();
        if (target instanceof JAssignable assignable) {
            final JanitorObject currentValue = Assignment.currentValue(process, target).janitorUnpack();
            final JanitorObject newValue = operate(process, currentValue);
            JanitorSemantics.assign(process, assignable, newValue);
            return pick(currentValue, newValue);
        }
        throw new JanitorArgumentException(process, "cannot apply " + describe() + " to this expression, only to variables, properties and elements");
    }

    /**
     * @return the operator, for error messages
     */
    protected abstract String describe();

    /**
     * Pick the value to return.
     * Some operators return the previous value, e.g. i++, some return the new value, e.g. ++i.
     *
     * @param currentValue current value
     * @param newValue     new value
     * @return whatever is appropriate for the operator
     */
    protected abstract @NotNull JanitorObject pick(final JanitorObject currentValue, final JanitorObject newValue);

    /**
     * Apply the operator.
     *
     * @param process script
     * @param currentValue  current value
     * @return new value
     * @throws JanitorRuntimeException on errors
     */
    protected abstract JanitorObject operate(final JanitorScriptProcess process, final JanitorObject currentValue) throws JanitorRuntimeException;

    @Override
    public void execute(final JanitorScriptProcess process) throws JanitorRuntimeException, JanitorControlFlowException {
        process.setCurrentLocation(getLocation());
        evaluate(process); // just pass it on
    }

    @Override
    public void writeJson(JsonOutputStream producer) throws JsonException {
        producer.beginObject()
                .optional("type", simpleClassNameOf(this))
                .optional("expression", expr)
                .endObject();
    }

}
