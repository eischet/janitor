// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.pdf;

import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.types.builtin.JBinary;
import com.eischet.janitor.api.types.functions.JCallArgs;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.jetbrains.annotations.NotNull;
import org.openpdf.text.DocumentException;
import org.openpdf.text.pdf.BaseFont;

import java.io.IOException;

/**
 * Wraps org.openpdf.text.pdf.BaseFont: the low-level font used to embed a specific typeface (as opposed
 * to org.openpdf.text.Font, which is family/size/style/color and defers to a BaseFont for the actual glyphs).
 * <p>
 * Use pdf.BaseFont.HELVETICA etc. (see BaseFont's own String constants, exposed unchanged) as the "name" argument
 * for the standard 14 fonts, a TrueType/OTF file path, or the font file's content as binary data to embed a custom font.
 */
public class JPDFBaseFont extends JanitorWrapper<BaseFont> {

    public static final WrapperDispatchTable<BaseFont> DISPATCH_TABLE = new WrapperDispatchTable<>(JPDFBaseFont.class);

    private static final String BINARY_FONT_NAME = "binary.ttf";

    static {
        DISPATCH_TABLE.addStringProperty("postscriptFontName", self -> self.janitorGetHostValue().getPostscriptFontName())
                .setMetaData(Janitor.MetaData.HELP, "postscriptFontName: The PostScript name of the font; read-only.");
        DISPATCH_TABLE.addMethod("getWidthPoint", (self, process, args) -> com.eischet.janitor.api.Janitor.floatingPoint(
                self.janitorGetHostValue().getWidthPoint(args.getRequiredStringValue(0), PdfElements.floatArg(process, args, 1))))
                .setMetaData(Janitor.MetaData.HELP, "getWidthPoint(text, fontSize): Returns the width of the text in points when set in this font at the given size.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.FLOAT);
        DISPATCH_TABLE.addMethod("getFont", (self, process, args) -> new JPDFFont(
                new org.openpdf.text.Font(self.janitorGetHostValue(), PdfElements.optionalFloatArg(process, args, 0, org.openpdf.text.Font.UNDEFINED))))
                .setMetaData(Janitor.MetaData.HELP, "getFont(size): Returns a Font using this base font at the given size; without a size, the size is left undefined.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(JPDFFont.DISPATCH_TABLE));
        // TODO: getFullFontName, getFamilyFontName, setSubset/isSubset, and the CJK/embedding-related APIs -- left out, add on request.
    }

    public JPDFBaseFont(final @NotNull BaseFont baseFont) {
        super(DISPATCH_TABLE, baseFont);
    }

    /**
     * @return the wrapped BaseFont object
     */
    public BaseFont getBaseFont() {
        return wrapped;
    }

    static JPDFBaseFont fromArgs(final JanitorScriptProcess process, final JCallArgs args) throws JanitorRuntimeException {
        args.require(1, 3);
        final String encoding = args.getOptionalStringValue(1, BaseFont.WINANSI);
        final boolean embedded = args.size() >= 3 && args.getRequiredBooleanValue(2);
        if (args.get(0) instanceof JBinary binary) {
            // OpenPDF picks the font parser by the name's extension; ".ttf" also covers OpenType data, whose CFF table it
            // detects from the content. Not cached: the cache is keyed by name, and every binary font has the same one.
            try {
                return new JPDFBaseFont(BaseFont.createFont(BINARY_FONT_NAME, encoding, embedded, false, binary.janitorGetHostValue(), null));
            } catch (DocumentException | IOException e) {
                throw new JanitorNativeException(process, "error creating font from binary data", e);
            }
        }
        final String name = args.getRequiredStringValue(0);
        try {
            return new JPDFBaseFont(BaseFont.createFont(name, encoding, embedded));
        } catch (DocumentException | IOException e) {
            throw new JanitorNativeException(process, "error creating font '" + name + "'", e);
        }
    }

}
