// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.BlockQuote;

/** Wrapper for the CommonMark block quote node. */
public class CMBlockQuote extends CMNode {
    public static final WrapperDispatchTable<BlockQuote> dispatch = new WrapperDispatchTable<>(CMBlockQuote.class);

    static {
        // TODO: method accept
    }

    public CMBlockQuote(final BlockQuote node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }

    public CMBlockQuote() {
        this(new BlockQuote());
    }

}
