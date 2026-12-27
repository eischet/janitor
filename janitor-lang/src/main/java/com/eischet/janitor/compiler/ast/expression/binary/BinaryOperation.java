// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.compiler.ast.expression.binary;

import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.compiler.ast.AstNode;
import com.eischet.janitor.compiler.ast.expression.Expression;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonOutputStream;
import org.jetbrains.annotations.NotNull;

import static com.eischet.janitor.api.util.ObjectUtilities.describe;
import static com.eischet.janitor.api.util.ObjectUtilities.simpleClassNameOf;

/**
 * Binary operation.
 */
public abstract class BinaryOperation extends AstNode implements Expression {
    protected final Expression left;
    protected final Expression right;
    private final BinaryOperationDelegate functor;

    /**
     * Constructor.
     * @param location where
     * @param left left operand
     * @param right right operand
     * @param functor what to do with the operands
     */
    protected BinaryOperation(final Location location,
                           final Expression left,
                           final Expression right,
                           final BinaryOperationDelegate functor) {
        super(location);
        this.left = left;
        this.right = right;
        this.functor = functor;
    }


    @Override
    public @NotNull JanitorObject evaluate(final JanitorScriptProcess process) throws JanitorRuntimeException {
        process.setCurrentLocation(getLocation());
        process.countInstruction();
        final JanitorObject leftObject = left.evaluate(process);
        final JanitorObject rightObject = right.evaluate(process);
        process.trace(() -> String.format("evaluating %s with left = %s ==> %s [%s] -- right = %s ==> %s [%s]",
                this, left, leftObject, simpleClassNameOf(leftObject),  right, rightObject, simpleClassNameOf(rightObject)));
        if (leftObject == null || rightObject == null) {
            throw new JanitorArgumentException(process, "an operand has no value: left=" + describe(leftObject) + ", right=" + describe(rightObject));
        }
        try {
            final JanitorObject leftValue = leftObject.janitorUnpack();
            final JanitorObject rightValue = rightObject.janitorUnpack();
            process.trace(() -> "  left = " + leftValue + ", right = "+ rightValue);
            if (leftValue == null || rightValue == null) {
                throw new JanitorArgumentException(process, "an operand has no value: left=" + describe(leftObject) + ", right=" + describe(rightObject));
            }
            final JanitorObject result = functor.perform(process, leftValue, rightValue).janitorUnpack();
            process.trace(() -> "  result = " + result);
            return result;
        } catch (RuntimeException e) {
            throw new JanitorArgumentException(process, "error in an operation with two values: left=" + describe(leftObject) + ", right=" + describe(rightObject), e);
        }
    }

    @Override
    public void writeJson(JsonOutputStream producer) throws JsonException {
        producer.beginObject()
                .optional("type", simpleClassNameOf(this))
                .optional("left", left)
                .optional("right", right)
                .endObject();
        // there's no need to emit the functor because the class name of "this" implies it.
    }

    /** @return the left operand */
    public Expression getLeft() {
        return left;
    }

    /** @return the right operand */
    public Expression getRight() {
        return right;
    }
}
