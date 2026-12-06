// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.CustomNode;

/** Wrapper for custom CommonMark nodes, which come from extensions. */
public class CMCustomNode extends CMNode {
    public static final WrapperDispatchTable<CustomNode> dispatch = new WrapperDispatchTable<>(CMCustomNode.class);

    static {
        // TODO: method accept
    }

    public CMCustomNode(final CustomNode node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }
}
