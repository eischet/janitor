// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.Text;

/** Wrapper for the CommonMark text node. */
public class CMText extends CMNode {

    public static final WrapperDispatchTable<Text> dispatch = new WrapperDispatchTable<>(CMText.class);

    static {
        // TODO: method accept
        dispatch.addStringProperty("literal",
            text -> text.janitorGetHostValue().getLiteral(),
            (self, value) -> self.janitorGetHostValue().setLiteral(value)
            )
                .setMetaData(Janitor.MetaData.HELP, "literal: The text of the node; writable.");
    }

    public CMText(final Text text) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), text);
    }

    public CMText() {
        this(new Text());
    }
}
