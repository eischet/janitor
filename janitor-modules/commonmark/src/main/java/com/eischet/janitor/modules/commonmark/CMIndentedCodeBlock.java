// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.IndentedCodeBlock;

/** Wrapper for the CommonMark indented code block node. */
public class CMIndentedCodeBlock extends CMNode {
    public static final WrapperDispatchTable<IndentedCodeBlock> dispatch = new WrapperDispatchTable<>(CMIndentedCodeBlock.class);

    static {
        // TODO: method accept
        dispatch.addStringProperty("literal",
            node -> node.janitorGetHostValue().getLiteral(),
            (self, value) -> self.janitorGetHostValue().setLiteral(value)
        )
                .setMetaData(Janitor.MetaData.HELP, "literal: The code inside the block; writable.");
    }

    public CMIndentedCodeBlock(final IndentedCodeBlock node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }

    public CMIndentedCodeBlock() {
        this(new IndentedCodeBlock());
    }
}
