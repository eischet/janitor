// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.ListBlock;

/** Base class for the script wrappers of CommonMark list blocks, i.e. bullet lists and ordered lists. */
public abstract class CMListBlock extends CMNode {
    public static final WrapperDispatchTable<ListBlock> dispatch = new WrapperDispatchTable<>(CMListBlock.class);

    static {
        dispatch.addBooleanProperty("tight",
            node -> node.janitorGetHostValue().isTight(),
            (self, value) -> self.janitorGetHostValue().setTight(value)
        )
                .setMetaData(Janitor.MetaData.HELP, "tight: True if the list is tight, i.e. its items are not separated by blank lines; writable.");
    }

    public CMListBlock(final ListBlock node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }

    public CMListBlock(final Dispatcher dispatcher, final ListBlock node) {
        super(dispatcher, node);
    }
}
