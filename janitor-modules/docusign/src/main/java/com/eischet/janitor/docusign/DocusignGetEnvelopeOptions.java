// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.docusign;

import com.docusign.esign.api.EnvelopesApi;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;

/** Wrapper for the DocuSign get envelope options. */
public class DocusignGetEnvelopeOptions extends JanitorComposed<DocusignGetEnvelopeOptions> {
    public static final DispatchTable<DocusignGetEnvelopeOptions> DISPATCH = new DispatchTable<>(DocusignGetEnvelopeOptions.class);

    protected final EnvelopesApi.GetEnvelopeOptions wrapped;

    static {
        DISPATCH.addStringProperty("advancedUpdate", self -> self.wrapped.getAdvancedUpdate(), (self, value) -> self.wrapped.setAdvancedUpdate(value));
        DISPATCH.addStringProperty("include", self -> self.wrapped.getInclude(), (self, value) -> self.wrapped.setInclude(value))
                .setMetaData(Janitor.MetaData.HELP, "include: A comma-separated list of additional information to return with the envelope, e.g. \"recipients,documents\"; writable.");
        DISPATCH.addStringProperty("includeAnchorTabLocations", self -> self.wrapped.getIncludeAnchorTabLocations(), (self, value) -> self.wrapped.setIncludeAnchorTabLocations(value))
                .setMetaData(Janitor.MetaData.HELP, "includeAnchorTabLocations: \"true\" to include the locations of anchor tabs; writable.");
    }

    public DocusignGetEnvelopeOptions(final EnvelopesApi.GetEnvelopeOptions wrapped) {
        super(DISPATCH);
        this.wrapped = wrapped;
    }

    /**
     * @return the wrapped DocuSign options
     */
    public EnvelopesApi.GetEnvelopeOptions getWrapped() {
        return wrapped;
    }

}
