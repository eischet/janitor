// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.HardLineBreak;

/** Wrapper for the CommonMark hard line break node. */
public class CMHardLineBreak extends CMNode {
    public static final WrapperDispatchTable<HardLineBreak> dispatch = new WrapperDispatchTable<>(CMHardLineBreak.class);

    public CMHardLineBreak(final HardLineBreak node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }

    public CMHardLineBreak() {
        this(new HardLineBreak());
    }
}
