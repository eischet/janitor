// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.commonmark;

import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.functions.JCallable;
import com.eischet.janitor.api.types.functions.Signature;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import com.eischet.janitor.logging.JanitorLogger;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableBody;
import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.ext.gfm.tables.TableHead;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.node.Block;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.CustomBlock;
import org.commonmark.node.CustomNode;
import org.commonmark.node.Document;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.LinkReferenceDefinition;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.renderer.markdown.MarkdownRenderer;
import org.commonmark.renderer.text.TextContentRenderer;
import org.slf4j.Logger;

/** Base class for the script wrappers of CommonMark nodes. */
public abstract class CMNode extends JanitorWrapper<Node> {

    protected static final Logger LOG = JanitorLogger.getLogger(CMNode.class);

    public static final WrapperDispatchTable<Node> dispatch = new WrapperDispatchTable<>(CMNode.class);

    private static final Signature TO_HTML = Signature.method("toHtml")
            .returns(ScriptType.STRING)
            .help("Renders the node and its children as HTML, including GitHub-flavored tables.");
    private static final Signature TO_MARKDOWN = Signature.method("toMarkdown")
            .returns(ScriptType.STRING)
            .help("Renders the node and its children as Markdown text.");
    private static final Signature TO_TEXT = Signature.method("toText")
            .returns(ScriptType.STRING)
            .help("Renders the text of the node and its children as plain text, without markup.");

    static {
        dispatch.addStringProperty("type", self -> self.janitorGetHostValue().getClass().getSimpleName())
                .setMetaData(Janitor.MetaData.HELP, "type: The kind of node, e.g. \"Paragraph\", \"Heading\" or \"Text\"; read-only.");
        dispatch.addObjectProperty("firstChild", self -> CMNode.createNullable(self.janitorGetHostValue().getFirstChild()))
                .setMetaData(Janitor.MetaData.HELP, "firstChild: The first child node, or null if the node has no children; read-only.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMNode.dispatch));
        dispatch.addObjectProperty("lastChild", self -> CMNode.createNullable(self.janitorGetHostValue().getLastChild()))
                .setMetaData(Janitor.MetaData.HELP, "lastChild: The last child node, or null if the node has no children; read-only.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMNode.dispatch));
        dispatch.addObjectProperty("next", self -> CMNode.createNullable(self.janitorGetHostValue().getNext()))
                .setMetaData(Janitor.MetaData.HELP, "next: The next sibling node, or null if there is none; read-only.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMNode.dispatch));
        dispatch.addObjectProperty("previous", self -> CMNode.createNullable(self.janitorGetHostValue().getPrevious()))
                .setMetaData(Janitor.MetaData.HELP, "previous: The previous sibling node, or null if there is none; read-only.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMNode.dispatch));
        dispatch.addObjectProperty("parent", self -> CMNode.createNullable(self.janitorGetHostValue().getParent()))
                .setMetaData(Janitor.MetaData.HELP, "parent: The parent node, or null if the node has none; read-only.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(CMNode.dispatch));
        dispatch.addVoidMethod("unlink", (self, process, args) -> self.janitorGetHostValue().unlink())
                .setMetaData(Janitor.MetaData.HELP, "unlink(): Removes the node, with its children, from its parent and siblings.");
        dispatch.addVoidMethod("insertBefore", (self, process, args) -> {
            self.janitorGetHostValue().insertBefore(args.getRequired(0, CMNode.class).janitorGetHostValue());
        })
                .setMetaData(Janitor.MetaData.HELP, "insertBefore(node): Inserts the given node as the previous sibling of this node.");
        dispatch.addVoidMethod("insertAfter", (self, process, args) -> {
            self.janitorGetHostValue().insertAfter(args.getRequired(0, CMNode.class).janitorGetHostValue());
        })
                .setMetaData(Janitor.MetaData.HELP, "insertAfter(node): Inserts the given node as the next sibling of this node.");
        dispatch.addVoidMethod("appendChild", (self, process, args) -> {
            self.janitorGetHostValue().appendChild(args.getRequired(0, CMNode.class).janitorGetHostValue());
        })
                .setMetaData(Janitor.MetaData.HELP, "appendChild(node): Adds the given node as the last child of this node.");
        dispatch.addVoidMethod("prependChild", (self, process, args) -> {
            self.janitorGetHostValue().prependChild(args.getRequired(0, CMNode.class).janitorGetHostValue());
        })
                .setMetaData(Janitor.MetaData.HELP, "prependChild(node): Adds the given node as the first child of this node.");
        dispatch.addMethod(TO_HTML, (self, process, args) -> {
            var renderer = HtmlRenderer.builder().extensions(CommonMarkModule.EXTENSIONS).build();
            return Janitor.nullableString(renderer.render(self.janitorGetHostValue()));
        });
        dispatch.addMethod(TO_MARKDOWN, (self, process, args) -> {
            var renderer = MarkdownRenderer.builder().extensions(CommonMarkModule.EXTENSIONS).build();
            return Janitor.nullableString(renderer.render(self.janitorGetHostValue()));
        });
        dispatch.addMethod(TO_TEXT, (self, process, args) -> {
            var renderer = TextContentRenderer.builder().extensions(CommonMarkModule.EXTENSIONS).build();
            return Janitor.nullableString(renderer.render(self.janitorGetHostValue()));
        });
        dispatch.addVoidMethod("visit", (self, process, args) -> {
            final JanitorObject callback = args.getRequired(0, JanitorObject.class);
            if (callback instanceof JCallable callable) {
                final var v = new CMVisitor(process, callable);
                self.janitorGetHostValue().accept(v);
                return;
            }
            throw new JanitorArgumentException(process, "visit() expects a function(node) as first argument");
        });
    }

    public CMNode(final Node node) {
        super(dispatch, node);
    }

    public CMNode(final Dispatcher<JanitorWrapper<Node>> dispatcher, final Node wrapped) {
        super(dispatcher, wrapped);
    }

    /**
     * @return the simple class name of the wrapped node
     */
    public String getType() {
        return wrapped.getClass().getSimpleName();
    }

    /**
     * @param node the node, may be null
     * @return the wrapper for the node, or the Janitor null value if the node is null
     */
    public static JanitorObject createNullable(final Node node) {
        if (node == null) {
            return Janitor.NULL;
        } else {
            return create(node);
        }
    }

    /**
     * @return the node and its children, rendered as HTML
     */
    public String toHtml() {
        var renderer = HtmlRenderer.builder().extensions(CommonMarkModule.EXTENSIONS).build();
        return renderer.render(janitorGetHostValue());
    }

    /**
     * Creates the wrapper that matches the type of a node.
     * @param node the node
     * @return the wrapper; nodes of unknown types are wrapped as {@link CMUnknown}
     * @throws IllegalArgumentException if the node is null
     */
    public static CMNode create(final Node node) {
        if (node == null) {
            throw new IllegalArgumentException("Node cannot be null");
        } else if (node instanceof BlockQuote blockQuote) {
            return new CMBlockQuote(blockQuote);
        } else if (node instanceof BulletList bulletList) {
            return new CMBulletList(bulletList);
        } else if (node instanceof Code code) {
            return new CMCode(code);
        } else if (node instanceof TableBlock tableBlock) {
            return new CMTableBlock(tableBlock);
        } else if (node instanceof TableHead tableHead) {
            return new CMTableHead(tableHead);
        } else if (node instanceof TableBody tableBody) {
            return new CMTableBody(tableBody);
        } else if (node instanceof TableRow tableRow) {
            return new CMTableRow(tableRow);
        } else if (node instanceof TableCell tableCell) {
            return new CMTableCell(tableCell);
        } else if (node instanceof CustomBlock customBlock) {
            return new CMCustomBlock(customBlock);
        } else if (node instanceof CustomNode customNode) {
            return new CMCustomNode(customNode);
        } else if (node instanceof Document document) {
            return new CMDocument(document);
        } else if (node instanceof Emphasis emphasis) {
            return new CMEmphasis(emphasis);
        } else if (node instanceof FencedCodeBlock fencedCodeBlock) {
            return new CMFencedCodeBlock(fencedCodeBlock);
        } else if (node instanceof HardLineBreak hardLineBreak) {
            return new CMHardLineBreak(hardLineBreak);
        } else if (node instanceof Heading heading) {
            return new CMHeading(heading);
        } else if (node instanceof HtmlBlock htmlBlock) {
            return new CMHtmlBlock(htmlBlock);
        } else if (node instanceof HtmlInline htmlInline) {
            return new CMHtmlInline(htmlInline);
        } else if (node instanceof Image image) {
            return new CMImage(image);
        } else if (node instanceof IndentedCodeBlock indentedCodeBlock) {
            return new CMIndentedCodeBlock(indentedCodeBlock);
        } else if (node instanceof Link link) {
            return new CMLink(link);
        } else if (node instanceof LinkReferenceDefinition linkReferenceDefinition) {
            return new CMLinkReferenceDefinition(linkReferenceDefinition);
        } else if (node instanceof ListItem listItem) {
            return new CMListItem(listItem);
        } else if (node instanceof OrderedList orderedList) {
            return new CMOrderedList(orderedList);
        } else if (node instanceof Paragraph paragraph) {
            return new CMParagraph(paragraph);
        } else if (node instanceof SoftLineBreak softLineBreak) {
            return new CMSoftLineBreak(softLineBreak);
        } else if (node instanceof StrongEmphasis strongEmphasis) {
            return new CMStrongEmphasis(strongEmphasis);
        } else if (node instanceof Text text) {
            return new CMText(text);
        } else if (node instanceof ThematicBreak thematicBreak) {
            return new CMThematicBreak(thematicBreak);
        } else if (node instanceof Block block) {
            return new CMBlock(block);
        } else {
            LOG.warn("Node type not yet implemented: " + node.getClass());
            return new CMUnknown(node);
        }
    }

    /**
     * @return the wrapped node
     */
    public Node getNode() {
        return wrapped;
    }


}
