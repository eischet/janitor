// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.mustang;

import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.types.builtin.JBinary;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import com.eischet.janitor.logging.JanitorLogger;
import org.jetbrains.annotations.Nullable;
import org.mustangproject.ZUGFeRD.IExportableTransaction;
import org.mustangproject.ZUGFeRD.IZUGFeRDExporter;
import org.mustangproject.ZUGFeRD.ZUGFeRDExporterFromA1;
import org.mustangproject.ZUGFeRD.ZUGFeRDExporterFromA3;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Wrapper for the Mustang ZUGFeRD exporter, which embeds invoice data into PDF files. */
public class MustangExporter extends JanitorWrapper<IZUGFeRDExporter> {

    public static final JanitorLogger log = JanitorLogger.getLogger(MustangExporter.class);

    public static final WrapperDispatchTable<IZUGFeRDExporter> DISPATCH = new WrapperDispatchTable<>(MustangExporter.class, MustangExporter::new);

    static {
        DISPATCH.setMetaData(Janitor.MetaData.HELP, "Embeds the data of an Invoice into a PDF, which makes it a ZUGFeRD / Factur-X invoice: load(source) the PDF, setTransaction(invoice), then export(path) or toBinary(). Created with mustang.Exporter().");
        DISPATCH.addBuilderMethod("setProducer", (self, process, args) ->
            self.janitorGetHostValue().setProducer(args.require(1).getRequiredStringValue(0)))
                .setMetaData(Janitor.MetaData.HELP, "setProducer(producer): Sets the producer in the PDF's metadata. Returns this exporter.");
        DISPATCH.addBuilderMethod("setCreator", (self, process, args) ->
            self.janitorGetHostValue().setCreator(args.require(1).getRequiredStringValue(0)))
                .setMetaData(Janitor.MetaData.HELP, "setCreator(creator): Sets the creator in the PDF's metadata. Returns this exporter.");
        DISPATCH.addBuilderMethod("setZUGFeRDVersion", (self, process, args) ->
            self.janitorGetHostValue().setZUGFeRDVersion(args.require(1).getRequiredIntValue(0)))
                .setMetaData(Janitor.MetaData.HELP, "setZUGFeRDVersion(version): Sets the ZUGFeRD version to write, as a number. Returns this exporter.");
        // same but less room for typing errors:
        DISPATCH.addBuilderMethod("setVersion", (self, process, args) ->
            self.janitorGetHostValue().setZUGFeRDVersion(args.require(1).getRequiredIntValue(0)))
                .setMetaData(Janitor.MetaData.HELP, "setVersion(version): Same as setZUGFeRDVersion(version). Returns this exporter.");
        DISPATCH.addBuilderMethod("ignorePDFAErrors", (self, process, args) -> {
            if (self.janitorGetHostValue() instanceof ZUGFeRDExporterFromA3 a3) {
                a3.ignorePDFAErrors();
            } else {
                log.warn("ignorePDFAErrors called on non-ZUGFeRDExporterFromA3 exporter");
            }
        }).setMetaData(Janitor.MetaData.HELP, "ignorePDFAErrors(): Accepts a source PDF that is not valid PDF/A; only works for exporters from PDF/A-3, otherwise it only logs a warning. Returns this exporter.");
        DISPATCH.addBuilderMethod("load", (self, process, args) -> {
            try {
                if (args.require(1).get(0) instanceof JBinary binary) {
                    self.janitorGetHostValue().load(binary.janitorGetHostValue());
                } else {
                    self.janitorGetHostValue().load(args.getRequiredStringValue(0));
                }
            } catch (IOException e) {
                throw new JanitorNativeException(process, "error loading pdf '" + (args.get(0) instanceof JBinary ? "binary data" : args.get(0).janitorToString()) + "'", e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "load(source): Loads the PDF to embed the invoice into, from a file path or from binary data. Returns this exporter.");
        DISPATCH.addBuilderMethod("setTransaction", (self, process, args) -> {
            @Nullable final Object transaction = args.require(1).get(0).janitorGetHostValue();
            try {
                if (transaction instanceof IExportableTransaction transporter) {
                    self.janitorGetHostValue().setTransaction(transporter);
                } else {
                    throw new JanitorNativeException(process, "setTransaction called with non-IExporter object: " + transaction, null);
                }
            } catch (IOException e) {
                throw new JanitorNativeException(process, "setTransaction failed with: " + transaction, e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "setTransaction(invoice): Sets the invoice whose data is embedded into the PDF. Returns this exporter.");
        DISPATCH.addVoidMethod("export", (self, process, args) -> {
            try {
                self.janitorGetHostValue().export(args.getRequiredStringValue(0));
            } catch (IOException e) {
                throw new JanitorNativeException(process, "export failed", e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "export(path): Writes the PDF with the embedded invoice data to a file.");
        DISPATCH.addMethod("toBinary", (self, process, args) -> {
            args.require(0);
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            try {
                self.janitorGetHostValue().export(out);
            } catch (IOException e) {
                throw new JanitorNativeException(process, "export failed", e);
            }
            return Janitor.binary(out.toByteArray());
        }).setMetaData(Janitor.MetaData.HELP, "toBinary(): Returns the PDF with the embedded invoice data as binary data, like export(path) without a file.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.BINARY);

        DISPATCH.addBuilderMethod("setProfile", (self, process, args) -> {
            final String profileName = args.getRequiredStringValue(0);
            if (self.janitorGetHostValue() instanceof ZUGFeRDExporterFromA1 a1) {
                a1.setProfile(profileName);
            } else if (self.janitorGetHostValue() instanceof ZUGFeRDExporterFromA3 a3) {
                a3.setProfile(profileName);
            } else {
                log.warn("setProfile called on unsupported exporter type {}", self.janitorGetHostValue().getClass());
            }
        }).setMetaData(Janitor.MetaData.HELP, "setProfile(profileName): Sets the ZUGFeRD/Factur-X profile by name; on other exporter types, it only logs a warning. Returns this exporter.");
        DISPATCH.addBuilderMethod("disableAutoClose", (self, process, args) ->
            self.janitorGetHostValue().disableAutoClose(args.getRequiredBooleanValue(0)))
                .setMetaData(Janitor.MetaData.HELP, "disableAutoClose(yes): If true, the PDF is not closed after export, so close() must be called. Returns this exporter.");
        DISPATCH.addBuilderMethod("disableFacturX", (self, process, args) -> self.janitorGetHostValue().disableFacturX())
                .setMetaData(Janitor.MetaData.HELP, "disableFacturX(): Writes the invoice data as zugferd-invoice.xml instead of factur-x.xml, the default since ZUGFeRD 2.1. Returns this exporter.");
        DISPATCH.addBuilderMethod("setFacturX", (self, process, args) -> {
            if (self.janitorGetHostValue() instanceof ZUGFeRDExporterFromA3 a3) {
                a3.setFacturX();
            } else {
                log.warn("setFacturX called on non-ZUGFeRDExporterFromA3 exporter");
            }
        })
                .setMetaData(Janitor.MetaData.HELP, "setFacturX(): Writes the invoice data as factur-x.xml, which is the default anyway; only works for exporters from PDF/A-3, otherwise it only logs a warning. Returns this exporter.");
        DISPATCH.addBuilderMethod("attachFile", (self, process, args) ->
            self.janitorGetHostValue().attachFile(args.getRequired(0, MustangFileAttachment.class).janitorGetHostValue()))
                .setMetaData(Janitor.MetaData.HELP, "attachFile(attachment): Attaches an additional file to the PDF. Returns this exporter.");
        DISPATCH.addVoidMethod("close", (self, process, args) -> {
            try {
                self.janitorGetHostValue().close();
            } catch (IOException e) {
                throw new JanitorNativeException(process, "error closing exporter", e);
            }
        }).setMetaData(Janitor.MetaData.HELP, "close(): Closes the exporter and its PDF.");

    }

    public MustangExporter() {
        super(DISPATCH, new ZUGFeRDExporterFromA1());
    }

    public MustangExporter(final IZUGFeRDExporter exporter) {
        super(DISPATCH, exporter);
    }

}
