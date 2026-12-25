// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.compiler.ast.statement.assignment;

import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.glue.JanitorGlueException;
import com.eischet.janitor.api.errors.runtime.JanitorNameException;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.scopes.NameDoc;
import com.eischet.janitor.api.scopes.Scope;
import com.eischet.janitor.api.scopes.ScopedVariable;
import com.eischet.janitor.api.scopes.VariableScope;
import com.eischet.janitor.api.types.JAssignable;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.TemporaryAssignable;
import com.eischet.janitor.runtime.JanitorSemantics;
import com.eischet.janitor.compiler.ast.expression.Expression;
import com.eischet.janitor.compiler.ast.expression.Identifier;
import com.eischet.janitor.compiler.ast.statement.Statement;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonExportableObject;
import com.eischet.janitor.toolbox.json.api.JsonOutputStream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.eischet.janitor.api.util.ObjectUtilities.simpleClassNameOf;

/**
 * Any assignment: left operator right.
 * Concrete subclasses will implement the actual assignment operation.
 */
public abstract class Assignment extends Statement implements JsonExportableObject {
    private final Expression left;
    private final Expression right;
    private @Nullable String documentedName;
    private @Nullable NameDoc doc;

    /**
     * Constructor.
     * @param location where
     * @param left left operand
     * @param right operand
     */
    public Assignment(final Location location, final Expression left, final Expression right) {
        super(location);
        this.left = left;
        this.right = right;
    }

    /**
     * Records the documentation from the doc comment in front of this assignment, to be stored with the variable whenever
     * the assignment runs.
     *
     * @param name the variable, e.g. {@code foo} for {@code foo.bar.baz = 1}
     * @param members the members below the variable, e.g. {@code ["bar", "baz"]}; empty when assigning to the variable itself
     * @param documentation the documentation of the assigned name
     * @return this assignment
     */
    public Assignment document(final @NotNull String name, final @NotNull List<String> members, final @NotNull NameDoc documentation) {
        this.documentedName = name;
        this.doc = documentation.nestedIn(members);
        return this;
    }

    /**
     * Stores the documentation with the variable, in the scope that holds it; null looks that scope up, e.g. after an
     * assignment that may have shadowed the name in the main scope.
     */
    private void storeDoc(final JanitorScriptProcess process, final @Nullable VariableScope scope) {
        if (doc == null || documentedName == null) {
            return;
        }
        final Scope target;
        if (scope != null) {
            target = scope;
        } else {
            final ScopedVariable scoped = process.lookupScopedVar(documentedName);
            target = scoped == null ? null : scoped.scope();
        }
        if (target instanceof VariableScope variables) {
            variables.document(documentedName, doc);
        }
    }

    @Override
    public void execute(final JanitorScriptProcess process) throws JanitorRuntimeException {
        process.setCurrentLocation(getLocation());
        process.trace(() -> "executing " + this + " with left " + left + " and right " + right);
        process.countInstruction();
        if (left instanceof Identifier) {
            final String id = ((Identifier) left).getText();
            process.trace(() -> "assigning to identifier " + id);

            // Resolve which scope the variable actually lives in. This must also consult the
            // process's closure-scope stack, not just the parent chain -- otherwise assigning to a
            // variable captured from an enclosing function (a real closure) would never find it,
            // fall through to the "not found anywhere" case below, and silently create a brand new
            // local shadow variable instead of updating the captured one. AnyFixOperator /
            // PostfixIncrement (i++, ++i, --i, ...) already use the same process.lookupScopedVar(id)
            // for this exact reason (this used to be a plain scope.getParent() walk here, which is
            // exactly why it missed the closure-scope stack; see ClosureVariableAssignmentTestCase
            // for what broke because of it -- e.g. a counter closure like
            // "() -> { n = n + 1; return n; }" could never accumulate state across calls, since every
            // call kept creating and discarding its own fresh local shadow of "n").
            final ScopedVariable scoped = process.lookupScopedVar(id);
            // LATER: the module scope must be taken into account here as well!
            // This probably does not work if a function from a module tries to assign to one of its own
            // variables (defined in the module). That is not a good idea anyway, because modules
            // may be in use by several scripts in parallel.
            final JanitorObject valueToAssign = produce(() -> left.evaluate(process), right, process).janitorUnpack();
            if (scoped == null) {
                process.trace(() -> "  will assign " + id + " = " + valueToAssign + " in current scope of script = " + process.getCurrentScope());
                process.getCurrentScope().bind(process, id, valueToAssign);
                storeDoc(process, process.getCurrentScope());
                return;
            } else {
                final Scope targetScope = scoped.scope();
                process.trace(() -> "  will assign " + id + " = " + valueToAssign + " in its original scope " + targetScope);
                if (targetScope.getParent() == null) {
                    process.trace(() -> "warning: trying to assign something to the top level scope!");
                }
                targetScope.assign(process, id, valueToAssign);
                storeDoc(process, null);
                return;
            }
        }

        final JanitorObject evalLeft = left.evaluateForAssignment(process); // do NOT unpack here, or we would no longer know where to assign to!
        // compound assignments like "foo.bar += 1" read the current value from the target we already have, so "foo" is evaluated only once
        final JanitorObject evalRight = produce(() -> currentValue(process, evalLeft), right, process).janitorUnpack();

        process.trace(() -> "assigning " + evalRight + " to " + evalLeft);
        if (evalLeft instanceof JAssignable assignable) {
            JanitorSemantics.assign(process, assignable, evalRight);
            storeDoc(process, null);
        } else {

            // runningScript.getCurrentScope().lookup()
            process.trace(() -> "TODO: assign left " + left + " with right " + right);
            process.trace(() -> "eval left " + evalLeft + " eval right " + evalRight);

            final String diag = "cannot assign value " + simpleClassNameOf(evalRight) + " " + evalRight + " to " + simpleClassNameOf(evalLeft) + " " + evalLeft + " in " + getClass().getSimpleName() + "; left expression: " + left;
            process.trace(() -> diag);

            throw new JanitorNameException(process, diag);

            // throw new JanitorAssignmentException(runningScript, "cannot assign rvalue " + evalRight + " to non-lvalue " + evalLeft + " in " + getClass().getSimpleName());
        }
    }

    /**
     * Reads the current value of the left-hand side, for compound assignments like "foo += 1".
     */
    @FunctionalInterface
    protected interface LeftValue {
        /**
         * @return the current value of the left-hand side
         * @throws JanitorRuntimeException if it cannot be read
         */
        JanitorObject get() throws JanitorRuntimeException;
    }

    /**
     * Reads the current value of an assignment target, reporting a failing getter like a normal property read would.
     * @param process the running script process
     * @param target what {@link Expression#evaluateForAssignment} returned
     * @return the current value
     * @throws JanitorRuntimeException if it cannot be read
     */
    public static JanitorObject currentValue(final JanitorScriptProcess process, final JanitorObject target) throws JanitorRuntimeException {
        if (target instanceof TemporaryAssignable assignable) {
            try {
                return assignable.resolve();
            } catch (JanitorRuntimeException e) {
                throw e;
            } catch (JanitorGlueException e) {
                throw e.toRuntimeException(process);
            } catch (Exception e) {
                throw new JanitorNativeException(process, "unhandled exception in native code", e);
            }
        }
        return target.janitorUnpack();
    }

    /**
     * Produces the value to assign to the left-hand side.
     * @param left reads the current value of the left-hand side; a plain assignment must not call it
     * @param right the expression on the right-hand side
     * @param process the running script process
     * @return the value to assign
     * @throws JanitorRuntimeException if the value cannot be produced
     */
    protected abstract JanitorObject produce(final LeftValue left, final Expression right, final JanitorScriptProcess process) throws JanitorRuntimeException;

    @Override
    public void writeJson(JsonOutputStream producer) throws JsonException {
        producer.beginObject()
                .optional("type", simpleClassNameOf(this))
                .optional("left", left)
                .optional("right", right)
                .endObject();
    }

}
