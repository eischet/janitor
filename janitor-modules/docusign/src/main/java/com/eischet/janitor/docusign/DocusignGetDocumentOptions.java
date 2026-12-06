// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.docusign;

import com.docusign.esign.api.EnvelopesApi;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;

/** Wrapper for the DocuSign get document options. */
public class DocusignGetDocumentOptions extends JanitorComposed<DocusignGetDocumentOptions> {
    public static final DispatchTable<DocusignGetDocumentOptions> DISPATCH = new DispatchTable<>(DocusignGetDocumentOptions.class);

    static {
        DISPATCH.addStringProperty("certificate", self -> self.options.getCertificate(), (self, value) -> self.options.setCertificate(value))
                .setMetaData(Janitor.MetaData.HELP, "certificate: \"true\" to include the certificate of completion in the combined PDF; writable.");
        DISPATCH.addStringProperty("documentsByUserid", self -> self.options.getDocumentsByUserid(), (self, value) -> self.options.setDocumentsByUserid(value));
        DISPATCH.addStringProperty("encoding", self -> self.options.getEncoding(), (self, value) -> self.options.setEncoding(value));
        DISPATCH.addStringProperty("encrypt", self -> self.options.getEncrypt(), (self, value) -> self.options.setEncrypt(value));
        DISPATCH.addStringProperty("language", self -> self.options.getLanguage(), (self, value) -> self.options.setLanguage(value))
                .setMetaData(Janitor.MetaData.HELP, "language: The language code for the certificate of completion; writable.");
        DISPATCH.addStringProperty("recipientId", self -> self.options.getRecipientId(), (self, value) -> self.options.setRecipientId(value));
        DISPATCH.addStringProperty("sharedUserId", self -> self.options.getSharedUserId(), (self, value) -> self.options.setSharedUserId(value));
        DISPATCH.addStringProperty("showChanges", self -> self.options.getShowChanges(), (self, value) -> self.options.setShowChanges(value))
                .setMetaData(Janitor.MetaData.HELP, "showChanges: \"true\" to highlight changed fields in the returned PDF; writable.");
        DISPATCH.addStringProperty("watermark", self -> self.options.getWatermark(), (self, value) -> self.options.setWatermark(value))
                .setMetaData(Janitor.MetaData.HELP, "watermark: \"true\" to add the account's watermark to the PDF of an envelope that is not completed yet; writable.");
    }

    private final EnvelopesApi.GetDocumentOptions options;

    public DocusignGetDocumentOptions(final EnvelopesApi.GetDocumentOptions options) {
        super(DISPATCH);
        this.options = options;
    }

    /**
     * @return the wrapped DocuSign options
     */
    public EnvelopesApi.GetDocumentOptions getOptions() {
        return options;
    }
}
