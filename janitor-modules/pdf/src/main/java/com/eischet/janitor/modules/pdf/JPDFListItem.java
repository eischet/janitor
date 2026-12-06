// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.pdf;

import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.types.functions.JCallArgs;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.jetbrains.annotations.NotNull;
import org.openpdf.text.ListItem;

/**
 * Wraps org.openpdf.text.ListItem, a Paragraph that can be added to a List.
 */
public class JPDFListItem extends JanitorWrapper<ListItem> {

    public static final WrapperDispatchTable<ListItem> DISPATCH_TABLE = new WrapperDispatchTable<>(JPDFListItem.class);

    static {
        JPDFPhrase.addCommonPhraseAttributes(DISPATCH_TABLE);
        DISPATCH_TABLE.addIntegerProperty("alignment", self -> self.janitorGetHostValue().getAlignment(), (self, value) -> self.janitorGetHostValue().setAlignment(value))
                .setMetaData(Janitor.MetaData.HELP, "alignment: The horizontal alignment, one of pdf.ALIGN_LEFT, ALIGN_CENTER, ALIGN_RIGHT or ALIGN_JUSTIFIED; writable.");
        DISPATCH_TABLE.addDoubleProperty("indentationLeft", self -> self.janitorGetHostValue().getIndentationLeft(), (self, value) -> self.janitorGetHostValue().setIndentationLeft((float) value))
                .setMetaData(Janitor.MetaData.HELP, "indentationLeft: The left indentation in points; writable.");
        DISPATCH_TABLE.addDoubleProperty("indentationRight", self -> self.janitorGetHostValue().getIndentationRight(), (self, value) -> self.janitorGetHostValue().setIndentationRight((float) value))
                .setMetaData(Janitor.MetaData.HELP, "indentationRight: The right indentation in points; writable.");
        DISPATCH_TABLE.addObjectProperty("listSymbol",
                self -> new JPDFChunk(self.janitorGetHostValue().getListSymbol()),
                (self, value) -> self.janitorGetHostValue().setListSymbol(value.getChunk()),
                JPDFChunk::new)
                .setMetaData(Janitor.MetaData.HELP, "listSymbol: The symbol (bullet or number) in front of the item, as a Chunk; writable.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(JPDFChunk.DISPATCH_TABLE));
    }

    public JPDFListItem(final @NotNull ListItem listItem) {
        super(DISPATCH_TABLE, listItem);
    }

    public JPDFListItem() {
        super(DISPATCH_TABLE, new ListItem());
    }

    public JPDFListItem(final @NotNull String text) {
        super(DISPATCH_TABLE, new ListItem(text));
    }

    public JPDFListItem(final @NotNull String text, final @NotNull JPDFFont font) {
        super(DISPATCH_TABLE, new ListItem(text, font.getFont()));
    }

    /**
     * @return the wrapped ListItem object
     */
    public ListItem getListItem() {
        return wrapped;
    }

    static JPDFListItem fromArgs(final JanitorScriptProcess process, final JCallArgs args) throws JanitorRuntimeException {
        return switch (args.size()) {
            case 0 -> new JPDFListItem();
            case 1 -> new JPDFListItem(args.getRequiredStringValue(0));
            case 2 -> new JPDFListItem(args.getRequiredStringValue(0), args.getRequired(1, JPDFFont.class));
            default -> throw new JanitorArgumentException(process, "ListItem() takes 0, 1 (text) or 2 (text, font) arguments");
        };
    }

}
