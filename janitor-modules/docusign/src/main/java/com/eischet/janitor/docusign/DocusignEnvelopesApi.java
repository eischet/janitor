// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.docusign;

import com.eischet.janitor.api.metadata.ScriptType;
import com.docusign.esign.api.EnvelopesApi;
import com.docusign.esign.client.ApiClient;
import com.docusign.esign.client.ApiResponse;
import com.docusign.esign.model.Envelope;
import com.docusign.esign.model.EnvelopeSummary;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.types.builtin.JMap;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;

/** Wrapper for the DocuSign envelopes API: it creates envelopes and fetches envelopes and their documents. */
public class DocusignEnvelopesApi extends JanitorComposed<DocusignEnvelopesApi> {

    public static final DispatchTable<DocusignEnvelopesApi> DISPATCHER = new DispatchTable<>(DocusignEnvelopesApi.class);

    static {
        // EnvelopesApi.CreateEnvelopeOptions
        DISPATCHER.addMethod("CreateEnvelopeOptions", (self, process, arguments) ->
                DocusignModule.enableApply(process, new DocusignCreateEnvelopeOptions(self.getCreateEnvelopeOptions()), arguments))
                .setMetaData(Janitor.MetaData.HELP, "CreateEnvelopeOptions(properties): Creates a new set of options for creating an envelope; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(DocusignCreateEnvelopeOptions.DISPATCHER));
        DISPATCHER.addMethod("createEnvelope", (self, process, arguments) -> {
            final String accountId = arguments.getRequiredStringValue(0);
            final DocusignEnvelopeDefinition envDef = arguments.getRequired(1, DocusignEnvelopeDefinition.class);
            try {
                final EnvelopeSummary result = self.envelopesApi.createEnvelope(
                        accountId, envDef.getWrapped());
                return new DocusignEnvelopeSummary(result);
            } catch (Exception e) {
                throw new JanitorNativeException(process, "Failed to create envelope", e);
            }

        })
                .setMetaData(Janitor.MetaData.HELP, "createEnvelope(accountId, envelopeDefinition): Creates an envelope in the account from the envelope definition and returns the envelope summary.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(DocusignEnvelopeSummary.DISPATCHER));

        DISPATCHER.addMethod("getEnvelope", (self, process, arguments) -> {
            final String accountId = arguments.getRequiredStringValue(0);
            final String envelopeId = arguments.getRequiredStringValue(1);
            final JMap optionsMap = arguments.size() > 2 ? arguments.getRequired(2, JMap.class) : null;
            final EnvelopesApi.GetEnvelopeOptions options = self.envelopesApi.new GetEnvelopeOptions();
            final DocusignGetEnvelopeOptions docusignOptions = new DocusignGetEnvelopeOptions(options);
            if (optionsMap != null) {
                optionsMap.applyTo(process, docusignOptions);
            }
            try {
                final Envelope response = self.envelopesApi.getEnvelope(accountId, envelopeId, options);
                return new DocusignEnvelope(response);
            } catch (Exception e) {
                throw new JanitorNativeException(process, "Failed to get document", e);
            }
        })
                .setMetaData(Janitor.MetaData.HELP, "getEnvelope(accountId, envelopeId, options): Fetches the envelope from the account and returns it; options is an optional map with the get envelope options, e.g. include.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(DocusignEnvelope.DISPATCH));


        DISPATCHER.addMethod("getDocumentWithHttpInfo", (self, process, arguments) -> {
            final String accountId = arguments.getRequiredStringValue(0);
            final String envelopeId = arguments.getRequiredStringValue(1);
            final String documentId = arguments.getRequiredStringValue(2);
            final JMap optionsMap = arguments.size() > 3 ? arguments.getRequired(3, JMap.class) : null;
            final EnvelopesApi.GetDocumentOptions options = self.envelopesApi.new GetDocumentOptions();
            final DocusignGetDocumentOptions docusignOptions = new DocusignGetDocumentOptions(options);
            if (optionsMap != null) {
                optionsMap.applyTo(process, docusignOptions);
            }
            try {
                final ApiResponse<byte[]> response = self.envelopesApi.getDocumentWithHttpInfo(accountId, envelopeId, documentId, options);
                final byte[] data = response.getData();
                return Janitor.nullableBinary(data);
            } catch (Exception e) {
                throw new JanitorNativeException(process, "Failed to get document", e);
            }
        })
                .setMetaData(Janitor.MetaData.HELP, "getDocumentWithHttpInfo(accountId, envelopeId, documentId, options): Downloads a document of the envelope and returns its content as binary, or null; options is an optional map with the get document options, e.g. certificate.")
                .setMetaData(Janitor.MetaData.RETURNS, new ScriptType.Builtin("binary"));

    }

    protected final EnvelopesApi envelopesApi;

    public DocusignEnvelopesApi(final EnvelopesApi envelopesApi) {
        super(DISPATCHER);
        this.envelopesApi = envelopesApi;
    }

    public DocusignEnvelopesApi(final ApiClient apiClient) {
        super(DISPATCHER);
        this.envelopesApi = new EnvelopesApi(apiClient);
    }

    /**
     * @return new options for creating an envelope
     */
    public EnvelopesApi.CreateEnvelopeOptions getCreateEnvelopeOptions() {
        return envelopesApi.new CreateEnvelopeOptions(); // I learned about this syntax just now.
    }

}
