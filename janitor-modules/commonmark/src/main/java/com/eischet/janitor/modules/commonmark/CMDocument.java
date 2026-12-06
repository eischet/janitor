// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.Document;

/** Wrapper for the CommonMark document node. */
public class CMDocument extends CMNode {
    public static final WrapperDispatchTable<Document> dispatch = new WrapperDispatchTable<>(CMDocument.class);

    static {
        // TODO: method accept
    }

    public CMDocument(final Document node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }

    public CMDocument() {
        this(new Document());
    }
}
