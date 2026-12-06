// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.pdf;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.jetbrains.annotations.NotNull;
import org.openpdf.text.Meta;

/**
 * Wraps org.openpdf.text.Meta: a piece of document meta-information (title, author, ...). Usually you'll
 * want the Document.addTitle()/addAuthor()/... convenience methods instead of building one of these
 * directly, but Meta(tag, content) is available for arbitrary/custom meta tags.
 */
public class JPDFMeta extends JanitorWrapper<Meta> {

    public static final WrapperDispatchTable<Meta> DISPATCH_TABLE = new WrapperDispatchTable<>(JPDFMeta.class);

    static {
        DISPATCH_TABLE.addStringProperty("name", self -> self.janitorGetHostValue().getName())
                .setMetaData(Janitor.MetaData.HELP, "name: The name (tag) of the meta-information, e.g. title or author; read-only.");
        DISPATCH_TABLE.addStringProperty("content", self -> self.janitorGetHostValue().getContent())
                .setMetaData(Janitor.MetaData.HELP, "content: The value of the meta-information; read-only.");
    }

    public JPDFMeta(final @NotNull Meta meta) {
        super(DISPATCH_TABLE, meta);
    }

    public JPDFMeta(final @NotNull String tag, final @NotNull String content) {
        super(DISPATCH_TABLE, new Meta(tag, content));
    }

    /**
     * @return the wrapped Meta object
     */
    public Meta getMeta() {
        return wrapped;
    }

}
