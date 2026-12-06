// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.mustang;

import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.mustangproject.Allowance;
import org.mustangproject.Charge;

/**
 * An absolute or percentage-based allowance (a discount, e.g. a rebate) on item or document
 * level. See {@link MustangCharge} for the "positive" counterpart (a surcharge); as in Mustang,
 * an allowance is a charge whose {@code isCharge()} reports {@code false}, so it inherits all
 * members of {@link MustangCharge}.
 */
public class MustangAllowance extends MustangCharge {

    public static final WrapperDispatchTable<Charge> DISPATCH = new WrapperDispatchTable<>(MustangAllowance.class, MustangCharge.DISPATCH, it -> it);

    public MustangAllowance() {
        super(DISPATCH, new Allowance());
    }

    public MustangAllowance(final Allowance allowance) {
        super(DISPATCH, allowance);
    }

    /**
     * Returns the wrapped allowance, for the host methods that take only an allowance.
     *
     * @return the wrapped allowance
     */
    public Allowance getAllowance() {
        return (Allowance) janitorGetHostValue();
    }

}
