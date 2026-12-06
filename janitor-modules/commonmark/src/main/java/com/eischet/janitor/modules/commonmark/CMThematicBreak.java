// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.ThematicBreak;

/** Wrapper for the CommonMark thematic break node. */
public class CMThematicBreak extends CMNode {
    public static final WrapperDispatchTable<ThematicBreak> dispatch = new WrapperDispatchTable<>(CMThematicBreak.class);

    static {
        // TODO: method accept
        dispatch.addStringProperty("literal",
            node -> node.janitorGetHostValue().getLiteral(),
            (self, value) -> self.janitorGetHostValue().setLiteral(value)
        )
                .setMetaData(Janitor.MetaData.HELP, "literal: The source characters of the thematic break, e.g. \"---\"; writable.");
    }

    public CMThematicBreak(final ThematicBreak node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }

    public CMThematicBreak() {
        this(new ThematicBreak());
    }
}
