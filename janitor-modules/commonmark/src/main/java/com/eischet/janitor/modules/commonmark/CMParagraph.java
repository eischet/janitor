// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.Paragraph;

/** Wrapper for the CommonMark paragraph node. */
public class CMParagraph extends CMNode {
    public static final WrapperDispatchTable<Paragraph> dispatch = new WrapperDispatchTable<>(CMParagraph.class);

    static {
        // TODO: method accept
    }

    public CMParagraph(final Paragraph node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }

    public CMParagraph() {
        this(new Paragraph());
    }
}
