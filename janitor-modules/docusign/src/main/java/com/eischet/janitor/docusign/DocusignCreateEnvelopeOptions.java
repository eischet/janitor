// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.docusign;

import com.docusign.esign.api.EnvelopesApi;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;

/** Wrapper for the options that are used when an envelope is created. */
public class DocusignCreateEnvelopeOptions extends JanitorComposed<DocusignEnvelopeDefinition> {

    public static final DispatchTable<DocusignEnvelopeDefinition> DISPATCHER = new DispatchTable<>(DocusignCreateEnvelopeOptions.class);

    protected final EnvelopesApi.CreateEnvelopeOptions wrapped;

    /**
     * Create a new JanitorComposed.
     *
     * @param options the options
     */
    public DocusignCreateEnvelopeOptions(final EnvelopesApi.CreateEnvelopeOptions options) {
        super(DISPATCHER);
        this.wrapped = options;
    }

}
