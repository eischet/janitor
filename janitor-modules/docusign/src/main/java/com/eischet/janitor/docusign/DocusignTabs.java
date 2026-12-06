// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.docusign;

import com.eischet.janitor.api.metadata.ScriptType;
import com.docusign.esign.model.Tabs;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;

/** Wrapper for the DocuSign tabs. */
public class DocusignTabs extends JanitorComposed<DocusignTabs> {

    public static final DispatchTable<DocusignTabs> DISPATCHER = new DispatchTable<>(DocusignTabs.class);

    static {
        DISPATCHER.addMethod("addSignHere", (self, process, args) -> {
            DocusignSignHere signHere = args.getRequired(0, DocusignSignHere.class);
            self.wrapped.addSignHereTabsItem(signHere.getWrapped());
            return self;
        }).setMetaData(Janitor.MetaData.HELP, "addSignHere(signHere): Adds a sign-here tab and returns these tabs.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.SELF);
    }

    private final Tabs wrapped;

    public DocusignTabs() {
        this(new Tabs());
    }

    public DocusignTabs(final Tabs wrapped) {
        super(DISPATCHER);
        this.wrapped = wrapped;
    }

    /**
     * @return the wrapped DocuSign object
     */
    public Tabs getWrapped() {
        return wrapped;
    }

    @Override
    public String toString() {
        return "DocusignTabs [wrapped=" + wrapped + "]";
    }
}
