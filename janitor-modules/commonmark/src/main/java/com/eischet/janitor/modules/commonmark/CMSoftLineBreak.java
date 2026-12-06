// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.SoftLineBreak;

/** Wrapper for the CommonMark soft line break node. */
public class CMSoftLineBreak extends CMNode {
    public static final WrapperDispatchTable<SoftLineBreak> dispatch = new WrapperDispatchTable<>(CMSoftLineBreak.class);

    static {
        // TODO: method accept
    }

    public CMSoftLineBreak(final SoftLineBreak node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }

    public CMSoftLineBreak() {
        this(new SoftLineBreak());
    }
}
