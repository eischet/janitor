// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.HtmlInline;

/** Wrapper for the CommonMark html inline node. */
public class CMHtmlInline extends CMNode {
    public static final WrapperDispatchTable<HtmlInline> dispatch = new WrapperDispatchTable<>(CMHtmlInline.class);

    static {
        // TODO: method accept
        dispatch.addStringProperty("literal",
            node -> node.janitorGetHostValue().getLiteral(),
            (self, value) -> self.janitorGetHostValue().setLiteral(value)
        )
                .setMetaData(Janitor.MetaData.HELP, "literal: The raw inline HTML; writable.");
    }

    public CMHtmlInline(final HtmlInline node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }

    public CMHtmlInline() {
        this(new HtmlInline());
    }
}
