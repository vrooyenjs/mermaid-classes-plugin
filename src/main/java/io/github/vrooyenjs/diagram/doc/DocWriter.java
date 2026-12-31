package io.github.vrooyenjs.diagram.doc;

import com.sun.source.doctree.AttributeTree;
import com.sun.source.doctree.DeprecatedTree;
import com.sun.source.doctree.DocCommentTree;
import com.sun.source.doctree.DocTree;
import com.sun.source.doctree.EndElementTree;
import com.sun.source.doctree.EntityTree;
import com.sun.source.doctree.IndexTree;
import com.sun.source.doctree.LinkTree;
import com.sun.source.doctree.LiteralTree;
import com.sun.source.doctree.ParamTree;
import com.sun.source.doctree.RawTextTree;
import com.sun.source.doctree.ReferenceTree;
import com.sun.source.doctree.ReturnTree;
import com.sun.source.doctree.SeeTree;
import com.sun.source.doctree.SinceTree;
import com.sun.source.doctree.SnippetTree;
import com.sun.source.doctree.StartElementTree;
import com.sun.source.doctree.SummaryTree;
import com.sun.source.doctree.SystemPropertyTree;
import com.sun.source.doctree.TextTree;
import com.sun.source.doctree.ThrowsTree;
import com.sun.source.doctree.ValueTree;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Writes one comment as HTML. A comment can have any HTML, so only known elements stay, without
 * their attributes. The text of the others stays.
 */
final class DocWriter {

    /** The elements that stay. */
    private static final Set<String> ELEMENTS =
            Set.of(
                    "p",
                    "br",
                    "hr",
                    "ul",
                    "ol",
                    "li",
                    "dl",
                    "dt",
                    "dd",
                    "pre",
                    "code",
                    "b",
                    "strong",
                    "i",
                    "em",
                    "sub",
                    "sup",
                    "blockquote",
                    "table",
                    "caption",
                    "thead",
                    "tbody",
                    "tfoot",
                    "tr",
                    "th",
                    "td",
                    "h2",
                    "h3",
                    "h4",
                    "h5",
                    "h6");

    /** The element of a link. */
    private static final String LINK = "a";

    /** The addresses that a link can have. */
    private static final Pattern ADDRESS = Pattern.compile("https?://[^\\s\"'<>]+");

    /** An empty line, which starts a paragraph in Markdown. */
    private static final Pattern EMPTY_LINE = Pattern.compile("\\n\\s*\\n");

    /** Code in Markdown. */
    private static final Pattern MARKDOWN_CODE = Pattern.compile("`([^`]+)`");

    /** What ends the name of a type in a reference: its member or its type arguments. */
    private static final Pattern AFTER_TYPE = Pattern.compile("[#<].*", Pattern.DOTALL);

    /** Finds the types that the comment names. */
    private final TypeFinder finder;

    /** The full name of the type with the comment. */
    private final String type;

    /** The HTML. */
    private final StringBuilder html = new StringBuilder();

    /**
     * Makes a writer for one comment.
     *
     * @param finder finds the types that the comment names
     * @param type the full name of the type with the comment
     */
    private DocWriter(TypeFinder finder, String type) {
        this.finder = finder;
        this.type = type;
    }

    /**
     * Writes a comment.
     *
     * @param doc the comment
     * @param finder finds the types that it names
     * @param type the full name of the type with the comment
     * @param leaveOut the names of the parameters to leave out
     * @return the HTML
     */
    static String write(DocCommentTree doc, TypeFinder finder, String type, Set<String> leaveOut) {
        DocWriter writer = new DocWriter(finder, type);
        for (DocTree tag : doc.getBlockTags()) {
            if (tag instanceof DeprecatedTree deprecated) {
                writer.html.append("<p><strong>Deprecated.</strong> ");
                writer.addAll(deprecated.getBody());
                writer.html.append("</p>");
            }
        }
        writer.addAll(doc.getFullBody());
        writer.addTags(doc, leaveOut);
        return writer.html.toString().strip();
    }

    /**
     * Writes a part of a comment.
     *
     * @param parts the part
     * @param finder finds the types that it names
     * @param type the full name of the type with the comment
     * @return the HTML
     */
    static String write(List<? extends DocTree> parts, TypeFinder finder, String type) {
        DocWriter writer = new DocWriter(finder, type);
        writer.addAll(parts);
        return writer.html.toString().strip();
    }

    /**
     * Adds the tags at the end of the comment. Each kind has a title.
     *
     * @param doc the comment
     * @param leaveOut the names of the parameters to leave out
     */
    private void addTags(DocCommentTree doc, Set<String> leaveOut) {
        Map<Integer, StringJoiner> groups = new TreeMap<>();
        List<String> titles = List.of("Parameters", "Returns", "Throws", "Since", "See also");
        for (DocTree tag : doc.getBlockTags()) {
            DocWriter part = new DocWriter(finder, type);
            int group = part.addTag(tag, leaveOut);
            if (group >= 0) {
                groups.computeIfAbsent(group, key -> new StringJoiner("</dd><dd>", "<dd>", "</dd>"))
                        .add(part.html);
            }
        }
        if (!groups.isEmpty()) {
            html.append("<dl>");
            groups.forEach((group, texts) ->
                    html.append("<dt>").append(titles.get(group)).append("</dt>").append(texts));
            html.append("</dl>");
        }
    }

    /**
     * Adds a tag.
     *
     * @param tag the tag
     * @param leaveOut the names of the parameters to leave out
     * @return the number of its title; -1 for a tag that does not show
     */
    private int addTag(DocTree tag, Set<String> leaveOut) {
        return switch (tag) {
            case ParamTree param -> {
                String name = param.getName().toString();
                if (!param.isTypeParameter() && leaveOut.contains(name)) {
                    yield -1;
                }
                addCode(param.isTypeParameter() ? "<" + name + ">" : name);
                html.append(' ');
                addAll(param.getDescription());
                yield 0;
            }
            case ReturnTree result -> {
                addAll(result.getDescription());
                yield 1;
            }
            case ThrowsTree error -> {
                addReference(error.getExceptionName(), List.of(), true);
                html.append(' ');
                addAll(error.getDescription());
                yield 2;
            }
            case SinceTree since -> {
                addAll(since.getBody());
                yield 3;
            }
            case SeeTree see -> {
                List<? extends DocTree> parts = see.getReference();
                if (parts.getFirst() instanceof ReferenceTree reference) {
                    addReference(reference, parts.subList(1, parts.size()), true);
                } else {
                    addAll(parts);
                }
                yield 4;
            }
            default -> -1;
        };
    }

    /**
     * Adds parts of a comment.
     *
     * @param parts the parts
     */
    private void addAll(List<? extends DocTree> parts) {
        parts.forEach(this::add);
    }

    /**
     * Adds a part of a comment. It leaves out a part that it does not know.
     *
     * @param part the part
     */
    private void add(DocTree part) {
        switch (part) {
            case TextTree text -> html.append(escape(text.getBody()));
            case RawTextTree markdown -> html.append(ofMarkdown(markdown.getContent()));
            case EntityTree entity -> html.append('&').append(entity.getName()).append(';');
            case LiteralTree literal -> {
                if (literal.getKind() == DocTree.Kind.CODE) {
                    addCode(literal.getBody().getBody());
                } else {
                    html.append(escape(literal.getBody().getBody()));
                }
            }
            case StartElementTree start -> addStart(start);
            case EndElementTree end -> {
                String name = nameOf(end.getName());
                if (LINK.equals(name) || ELEMENTS.contains(name)) {
                    html.append("</").append(name).append('>');
                }
            }
            case LinkTree link ->
                    addReference(
                            link.getReference(),
                            link.getLabel(),
                            link.getKind() == DocTree.Kind.LINK);
            case ReturnTree result -> {
                html.append("Returns ");
                addAll(result.getDescription());
                html.append('.');
            }
            case SummaryTree summary -> addAll(summary.getSummary());
            case SnippetTree snippet -> {
                if (snippet.getBody() != null) {
                    html.append("<pre>");
                    addCode(snippet.getBody().getBody().stripIndent());
                    html.append("</pre>");
                }
            }
            case ValueTree value -> {
                if (value.getReference() != null) {
                    addReference(value.getReference(), List.of(), true);
                }
            }
            case IndexTree index -> add(index.getSearchTerm());
            case SystemPropertyTree property -> addCode(property.getPropertyName().toString());
            default -> {
                // Such as a tag of another tool, or a comment of HTML.
            }
        }
    }

    /**
     * Adds the start of an element, if it is a known one.
     *
     * @param start the start
     */
    private void addStart(StartElementTree start) {
        String name = nameOf(start.getName());
        if (LINK.equals(name)) {
            Optional<String> address = addressOf(start);
            html.append(address.map(to -> "<a href=\"" + to + "\">").orElse("<a>"));
        } else if (ELEMENTS.contains(name)) {
            html.append('<').append(name).append('>');
        }
    }

    /**
     * Finds the address of a link.
     *
     * @param start the start of the link
     * @return the address; empty if it is not one of the web
     */
    private static Optional<String> addressOf(StartElementTree start) {
        return start.getAttributes().stream()
                .filter(AttributeTree.class::isInstance)
                .map(AttributeTree.class::cast)
                .filter(attribute -> "href".equals(nameOf(attribute.getName())))
                .filter(attribute -> attribute.getValue() != null)
                .map(attribute ->
                        attribute.getValue().stream()
                                .map(DocTree::toString)
                                .collect(Collectors.joining()))
                .filter(address -> ADDRESS.matcher(address).matches())
                .findFirst();
    }

    /**
     * Adds the name of a type or a member. It is a link to a type of the page.
     *
     * @param reference the name, for example {@code Order#find(String)}
     * @param label the text to show; empty for the name
     * @param isCode true to show the text as code
     */
    private void addReference(
            ReferenceTree reference, List<? extends DocTree> label, boolean isCode) {
        String signature = reference.getSignature();
        String name = AFTER_TYPE.matcher(signature).replaceFirst("");
        // A link to the same type goes nowhere.
        Optional<String> target =
                name.isEmpty()
                        ? Optional.empty()
                        : finder.find(name, type).filter(found -> !found.equals(type));
        target.ifPresent(to -> html.append("<a href=\"").append(TypeLink.to(to)).append("\">"));
        if (isCode) {
            html.append("<code>");
        }
        if (label.isEmpty()) {
            html.append(escape(signature.replaceFirst("^#", "").replace('#', '.')));
        } else {
            addAll(label);
        }
        if (isCode) {
            html.append("</code>");
        }
        target.ifPresent(to -> html.append("</a>"));
    }

    /**
     * Adds code.
     *
     * @param text the code
     */
    private void addCode(String text) {
        html.append("<code>").append(escape(text)).append("</code>");
    }

    /**
     * Writes a comment of Markdown. It knows only paragraphs and code, and the rest stays as it is.
     *
     * @param text the text
     * @return the HTML
     */
    private static String ofMarkdown(String text) {
        String code = MARKDOWN_CODE.matcher(escape(text)).replaceAll("<code>$1</code>");
        return EMPTY_LINE.matcher(code).replaceAll("<p>");
    }

    /**
     * The name of an element or an attribute.
     *
     * @param name the name in the comment
     * @return the name in small letters
     */
    private static String nameOf(CharSequence name) {
        return name.toString().toLowerCase(Locale.ROOT);
    }

    /**
     * Writes a text so that HTML shows it as it is.
     *
     * @param text the text
     * @return for example {@code &lt;} for {@code <}
     */
    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
