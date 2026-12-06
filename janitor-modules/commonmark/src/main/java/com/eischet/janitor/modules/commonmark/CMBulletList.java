// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.commonmark.node.BulletList;

/** Wrapper for the CommonMark bullet list node. */
public class CMBulletList extends CMListBlock {
    public static final WrapperDispatchTable<BulletList> dispatch = new WrapperDispatchTable<>(CMBulletList.class);

    static {
        // TODO: method accept
        dispatch.addStringProperty("marker",
            node -> node.janitorGetHostValue().getMarker(),
            (self, value) -> self.janitorGetHostValue().setMarker(value)
        )
                .setMetaData(Janitor.MetaData.HELP, "marker: The character used as the bullet marker, e.g. \"-\", \"*\" or \"+\"; writable.");
        // TODO: property bulletMarker
    }

    public CMBulletList(final BulletList node) {
        super(Dispatcher.inherit(CMListBlock.dispatch, dispatch), node);
    }

    public CMBulletList() {
        this(new BulletList());
    }
}
