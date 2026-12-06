// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.Link;

/** Wrapper for the CommonMark link node. */
public class CMLink extends CMNode {
    public static final WrapperDispatchTable<Link> dispatch = new WrapperDispatchTable<>(CMLink.class);

    static {
        // TODO: method accept
        dispatch.addStringProperty("destination",
            node -> node.janitorGetHostValue().getDestination(),
            (self, value) -> self.janitorGetHostValue().setDestination(value)
        )
                .setMetaData(Janitor.MetaData.HELP, "destination: The URL that the link points to; writable.");
        dispatch.addStringProperty("title",
            node -> node.janitorGetHostValue().getTitle(),
            (self, value) -> self.janitorGetHostValue().setTitle(value)
        )
                .setMetaData(Janitor.MetaData.HELP, "title: The title of the link; writable.");
    }

    public CMLink(final Link node) {
        super(Dispatcher.inherit(CMNode.dispatch, dispatch), node);
    }

    public CMLink() {
        this(new Link());
    }
}
