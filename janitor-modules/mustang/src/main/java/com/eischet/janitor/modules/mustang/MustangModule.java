// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.mustang;

import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.modules.JanitorModule;
import com.eischet.janitor.api.modules.JanitorModuleRegistration;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;

/** The script module "mustang", which creates electronic invoices with the Mustang library. */
public class MustangModule extends JanitorComposed<MustangModule> implements JanitorModule {

    public static final JanitorModuleRegistration REGISTRATION = new JanitorModuleRegistration("mustang", MustangModule::new).withDispatcher(() -> MustangModule.DISPATCH);

    public static final DispatchTable<MustangModule> DISPATCH = new DispatchTable<>(MustangModule.class, MustangModule::new, false);

    static {
        DISPATCH.setMetaData(com.eischet.janitor.api.Janitor.MetaData.HELP, "Creates electronic invoices in the ZUGFeRD / Factur-X / XRechnung formats, based on the Mustang project.");
    }

    static {
        DISPATCH.addConstructor("BankDetails", MustangBankDetails::new)
            .setMetaData(Janitor.MetaData.HELP, "BankDetails(): Creates new, empty bank details of a trade party.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangBankDetails.DISPATCH));
        DISPATCH.addConstructor("Invoice", MustangInvoice::new)
            .setMetaData(Janitor.MetaData.HELP, "Invoice(): Creates a new, empty electronic invoice (ZUGFeRD/Factur-X).")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangInvoice.DISPATCH));
        DISPATCH.addConstructor("Item", MustangItem::new)
            .setMetaData(Janitor.MetaData.HELP, "Item(): Creates a new, empty invoice item (line).")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangItem.DISPATCH));
        DISPATCH.addConstructor("Product", MustangProduct::new)
            .setMetaData(Janitor.MetaData.HELP, "Product(): Creates a new, empty product for an invoice item.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangProduct.DISPATCH));
        DISPATCH.addConstructor("TradeParty", MustangTradeParty::new)
            .setMetaData(Janitor.MetaData.HELP, "TradeParty(): Creates a new, empty trade party, i.e. the sender or recipient of an invoice.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangTradeParty.DISPATCH));
        DISPATCH.addConstructor("Exporter", MustangExporter::new)
            .setMetaData(Janitor.MetaData.HELP, "Exporter(): Creates a new exporter, which embeds invoice data into PDF files.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangExporter.DISPATCH));
        DISPATCH.addConstructor("Contact", MustangContact::new)
            .setMetaData(Janitor.MetaData.HELP, "Contact(): Creates a new, empty contact person of a trade party.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangContact.DISPATCH));
        DISPATCH.addConstructor("LegalOrganisation", MustangLegalOrganisation::new)
            .setMetaData(Janitor.MetaData.HELP, "LegalOrganisation(): Creates a new, empty legal registration of a trade party.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangLegalOrganisation.DISPATCH));
        DISPATCH.addConstructor("SchemedID", MustangSchemedID::new)
            .setMetaData(Janitor.MetaData.HELP, "SchemedID(): Creates a new, empty scheme-qualified identifier.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangSchemedID.DISPATCH));
        DISPATCH.addConstructor("DirectDebit", MustangDirectDebit::new)
            .setMetaData(Janitor.MetaData.HELP, "DirectDebit(): Creates new, empty SEPA direct debit details.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangDirectDebit.DISPATCH));
        DISPATCH.addConstructor("CashDiscount", MustangCashDiscount::new)
            .setMetaData(Janitor.MetaData.HELP, "CashDiscount(): Creates a new, empty early-payment discount.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangCashDiscount.DISPATCH));
        DISPATCH.addConstructor("PaymentTerms", MustangPaymentTerms::new)
            .setMetaData(Janitor.MetaData.HELP, "PaymentTerms(): Creates new, empty payment terms.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangPaymentTerms.DISPATCH));
        DISPATCH.addConstructor("IncludedNote", MustangIncludedNote::new)
            .setMetaData(Janitor.MetaData.HELP, "IncludedNote(): Creates a new, empty free-text note for an invoice or item.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangIncludedNote.DISPATCH));
        DISPATCH.addConstructor("ReferencedDocument", MustangReferencedDocument::new)
            .setMetaData(Janitor.MetaData.HELP, "ReferencedDocument(): Creates a new, empty reference to another document.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangReferencedDocument.DISPATCH));
        DISPATCH.addConstructor("FileAttachment", MustangFileAttachment::new)
            .setMetaData(Janitor.MetaData.HELP, "FileAttachment(): Creates a new, empty file attachment for an invoice.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangFileAttachment.DISPATCH));
        DISPATCH.addConstructor("Charge", MustangCharge::new)
            .setMetaData(Janitor.MetaData.HELP, "Charge(): Creates a new, empty charge (surcharge) on item or document level.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangCharge.DISPATCH));
        DISPATCH.addConstructor("Allowance", MustangAllowance::new)
            .setMetaData(Janitor.MetaData.HELP, "Allowance(): Creates a new, empty allowance (discount) on item or document level.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(MustangAllowance.DISPATCH));
    }

    public MustangModule() {
        super(DISPATCH);
    }


}
