// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.modules.JanitorModule;
import com.eischet.janitor.api.modules.JanitorModuleRegistration;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.parser.Parser;

import java.util.List;

/** The script module "commonmark", which parses Markdown and offers the document as a tree of nodes. */
public class CommonMarkModule extends JanitorComposed<CommonMarkModule> implements JanitorModule {

    /**
     * The extensions the parser and all renderers use: GitHub-flavored tables.
     */
    public static final List<Extension> EXTENSIONS = List.of(TablesExtension.create());

    public static final DispatchTable<CommonMarkModule> dispatch = new DispatchTable<>(CommonMarkModule.class, CommonMarkModule::new, false);

    static {
        dispatch.setMetaData(com.eischet.janitor.api.Janitor.MetaData.HELP, "Reads, changes and writes Markdown documents (CommonMark).");
    }

    public static final JanitorModuleRegistration REGISTRATION = new JanitorModuleRegistration("commonmark", CommonMarkModule::new).withDispatcher(() -> CommonMarkModule.dispatch);

    static {
        // Factory methods for the various node types
        dispatch.addConstructor("BlockQuote", CMBlockQuote::new)
                .setMetaData(Janitor.MetaData.HELP, "BlockQuote(properties): Creates a new, empty block quote node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMBlockQuote.dispatch));
        dispatch.addConstructor("BulletList", CMBulletList::new)
                .setMetaData(Janitor.MetaData.HELP, "BulletList(properties): Creates a new, empty bullet list node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMBulletList.dispatch));
        dispatch.addConstructor("Document", CMDocument::new)
                .setMetaData(Janitor.MetaData.HELP, "Document(properties): Creates a new, empty document node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMDocument.dispatch));
        dispatch.addConstructor("Emphasis", CMEmphasis::new)
                .setMetaData(Janitor.MetaData.HELP, "Emphasis(properties): Creates a new, empty emphasis node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMEmphasis.dispatch));
        dispatch.addConstructor("FencedCodeBlock", CMFencedCodeBlock::new)
                .setMetaData(Janitor.MetaData.HELP, "FencedCodeBlock(properties): Creates a new, empty fenced code block node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMFencedCodeBlock.dispatch));
        dispatch.addConstructor("HardLineBreak", CMHardLineBreak::new)
                .setMetaData(Janitor.MetaData.HELP, "HardLineBreak(properties): Creates a new, empty hard line break node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMHardLineBreak.dispatch));
        dispatch.addConstructor("Heading", CMHeading::new)
                .setMetaData(Janitor.MetaData.HELP, "Heading(properties): Creates a new, empty heading node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMHeading.dispatch));
        dispatch.addConstructor("HtmlBlock", CMHtmlBlock::new)
                .setMetaData(Janitor.MetaData.HELP, "HtmlBlock(properties): Creates a new, empty HTML block node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMHtmlBlock.dispatch));
        dispatch.addConstructor("HtmlInline", CMHtmlInline::new)
                .setMetaData(Janitor.MetaData.HELP, "HtmlInline(properties): Creates a new, empty inline HTML node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMHtmlInline.dispatch));
        dispatch.addConstructor("Image", CMImage::new)
                .setMetaData(Janitor.MetaData.HELP, "Image(properties): Creates a new, empty image node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMImage.dispatch));
        dispatch.addConstructor("IndentedCodeBlock", CMIndentedCodeBlock::new)
                .setMetaData(Janitor.MetaData.HELP, "IndentedCodeBlock(properties): Creates a new, empty indented code block node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMIndentedCodeBlock.dispatch));
        dispatch.addConstructor("Link", CMLink::new)
                .setMetaData(Janitor.MetaData.HELP, "Link(properties): Creates a new, empty link node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMLink.dispatch));
        dispatch.addConstructor("LinkReferenceDefinition", CMLinkReferenceDefinition::new)
                .setMetaData(Janitor.MetaData.HELP, "LinkReferenceDefinition(properties): Creates a new, empty link reference definition node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMLinkReferenceDefinition.dispatch));
        dispatch.addConstructor("ListItem", CMListItem::new)
                .setMetaData(Janitor.MetaData.HELP, "ListItem(properties): Creates a new, empty list item node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMListItem.dispatch));
        dispatch.addConstructor("OrderedList", CMOrderedList::new)
                .setMetaData(Janitor.MetaData.HELP, "OrderedList(properties): Creates a new, empty ordered list node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMOrderedList.dispatch));
        dispatch.addConstructor("Paragraph", CMParagraph::new)
                .setMetaData(Janitor.MetaData.HELP, "Paragraph(properties): Creates a new, empty paragraph node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMParagraph.dispatch));
        dispatch.addConstructor("SoftLineBreak", CMSoftLineBreak::new)
                .setMetaData(Janitor.MetaData.HELP, "SoftLineBreak(properties): Creates a new, empty soft line break node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMSoftLineBreak.dispatch));
        dispatch.addConstructor("StrongEmphasis", CMStrongEmphasis::new)
                .setMetaData(Janitor.MetaData.HELP, "StrongEmphasis(properties): Creates a new, empty strong emphasis node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMStrongEmphasis.dispatch));
        dispatch.addConstructor("TableBlock", CMTableBlock::new)
                .setMetaData(Janitor.MetaData.HELP, "TableBlock(properties): Creates a new, empty table node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMTableBlock.dispatch));
        dispatch.addConstructor("TableBody", CMTableBody::new)
                .setMetaData(Janitor.MetaData.HELP, "TableBody(properties): Creates a new, empty table body node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMTableBody.dispatch));
        dispatch.addConstructor("TableCell", CMTableCell::new)
                .setMetaData(Janitor.MetaData.HELP, "TableCell(properties): Creates a new, empty table cell node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMTableCell.dispatch));
        dispatch.addConstructor("TableHead", CMTableHead::new)
                .setMetaData(Janitor.MetaData.HELP, "TableHead(properties): Creates a new, empty table head node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMTableHead.dispatch));
        dispatch.addConstructor("TableRow", CMTableRow::new)
                .setMetaData(Janitor.MetaData.HELP, "TableRow(properties): Creates a new, empty table row node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMTableRow.dispatch));
        dispatch.addConstructor("Text", CMText::new)
                .setMetaData(Janitor.MetaData.HELP, "Text(properties): Creates a new, empty text node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMText.dispatch));
        dispatch.addConstructor("ThematicBreak", CMThematicBreak::new)
                .setMetaData(Janitor.MetaData.HELP, "ThematicBreak(properties): Creates a new, empty thematic break node; an optional map argument is applied to its properties.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMThematicBreak.dispatch));

        // main parser entry point
        dispatch.addMethod("parse", (self, process, args) -> {
            final var parser = Parser.builder().extensions(EXTENSIONS).build();
            final var text = args.getRequiredStringValue(0);
            final var doc = parser.parse(text);
            return CMNode.createNullable(doc);

        })
                .setMetaData(Janitor.MetaData.HELP, "parse(markdown): Parses the Markdown text, including GitHub-flavored tables, and returns the document node of the resulting tree.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMDocument.dispatch));
    }

    public CommonMarkModule() {
        super(dispatch);
    }

}
