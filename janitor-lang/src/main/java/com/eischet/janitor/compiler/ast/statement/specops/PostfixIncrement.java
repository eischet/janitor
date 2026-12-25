// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.compiler.ast.statement.specops;

import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.compiler.ast.expression.Expression;
import com.eischet.janitor.runtime.JanitorSemantics;

/**
 * Postfix increment operator: i++;
 */
public class PostfixIncrement extends PostfixOperator {

    /**
     * Constructor.
     *
     * @param location where
     * @param expr     expression
     */
    public PostfixIncrement(final Location location, final Expression expr) {
        super(location, expr);
    }

    @Override
    protected JanitorObject operate(final JanitorScriptProcess process, final JanitorObject currentValue) throws JanitorRuntimeException {
        return JanitorSemantics.increment(process, currentValue);
    }

    @Override
    protected String describe() {
        return "postfix++";
    }

}
