// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.compiler.ast.statement;

import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.types.functions.JCallArgs;
import com.eischet.janitor.api.errors.glue.JanitorControlFlowException;
import com.eischet.janitor.api.errors.runtime.JanitorNameException;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.types.JAssignable;
import com.eischet.janitor.api.types.functions.JCallable;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.compiler.ast.expression.Expression;
import com.eischet.janitor.compiler.ast.expression.ArgumentList;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonExportableObject;
import com.eischet.janitor.toolbox.json.api.JsonOutputStream;
import org.jetbrains.annotations.NotNull;

import static com.eischet.janitor.api.util.ObjectUtilities.describe;
import static com.eischet.janitor.api.util.ObjectUtilities.simpleClassNameOf;


/**
 * Function call statement.
 * Wraps a function call expression.
 * @see ExpressionStatement
 */
public class FunctionCallStatement extends Statement implements Expression, JsonExportableObject {
    private final String functionName;
    private final Expression onExpression;
    private final ArgumentList expressionList;

    /**
     * Constructor.
     * @param location where
     * @param functionName name of the function
     * @param onExpression preceding expression
     * @param expressionList list of arguments
     */
    public FunctionCallStatement(final Location location, final String functionName, final Expression onExpression, final ArgumentList expressionList) {
        super(location);
        this.functionName = functionName;
        this.onExpression = onExpression;
        this.expressionList = expressionList;
    }

    /**
     * @return the name of the called function or method; {@code __get__} for index and slice expressions like {@code list[1]}
     */
    public String getFunctionName() {
        return functionName;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + " for " + functionName + "@" + getLocation();
    }

    @Override
    public void execute(final JanitorScriptProcess process) throws JanitorRuntimeException, JanitorControlFlowException {
        process.trace(() -> "execute via evaluate in " + this);
        evaluate(process); // just pass it on
    }

    @Override
    public @NotNull JanitorObject evaluate(final JanitorScriptProcess process) throws JanitorRuntimeException {
        process.trace(() -> "evaluating " + this);
        process.setCurrentLocation(getLocation());
        JanitorObject function = null;
        if (onExpression != null) {
            process.trace(() -> "looking up function from expression");

            final JanitorObject object = onExpression.evaluate(process);
            process.trace(() -> "object = " + object);


            function = object.janitorGetAttribute(process, functionName, true);

        } else if (functionName != null) {
            process.trace(() -> "looking up function '" + functionName + "' from scopes");
            function = process.lookup(functionName);

        }
        final JanitorObject finalFunction = function;
        process.trace(() -> "1 trying to call function: " + finalFunction);
        process.countInstruction();

        final JCallArgs args = expressionList == null ? JCallArgs.empty(functionName, process) : expressionList.toCallArguments(functionName, process);

        //for (int i = 0; i < expressionList.length(); i++) {
        //    argumentList.bind("#"+i, expressionList.get(i).evaluate(process));
        //}
        if (function instanceof JCallable) {
            try {
                final JanitorObject result = ((JCallable) function).call(process, args);
                args.requireNamesUsed();
                process.trace(() -> "function call result: " + result);

                if (result == null) {
                    process.warn("no result from the call of " + args);
                }

                // LATER: double-check where/when we need to unpack here!
                if (result instanceof JAssignable) {
                    return process.guard(result);
                }
                return process.guard(result.janitorUnpack());
            } catch (RuntimeException e) {
                throw new JanitorNativeException(process, "function call failed for " + args, e);
            }
        }
        throw new JanitorNameException(process, "invalid callable: " + functionName + (function == null
                ? ", there is no function with this name (yet)"
                : ", it is not a function, but: " + describe(function)));
    }

    @Override
    public void writeJson(JsonOutputStream producer) throws JsonException {
        producer.beginObject()
                .optional("type", simpleClassNameOf(this))
                .optional("name", functionName)
                .optional("expression", onExpression)
                .optional("expressionList", expressionList)
                .endObject();
    }

    /** @return the object the function is called on, or null for a function called by name */
    public Expression getOnExpression() {
        return onExpression;
    }

    /** @return the arguments, or null if there are none */
    public ArgumentList getExpressionList() {
        return expressionList;
    }
}
