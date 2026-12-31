package io.github.vrooyenjs.diagram.write;

import io.github.vrooyenjs.diagram.doc.ProjectDocs;
import io.github.vrooyenjs.diagram.read.JavaField;
import io.github.vrooyenjs.diagram.read.JavaMethod;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.read.NamePart;
import io.github.vrooyenjs.diagram.read.Relation;
import io.github.vrooyenjs.diagram.read.TypeName;
import io.github.vrooyenjs.diagram.read.Visibility;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Writes the types as objects of JavaScript, for the page to browse the classes. */
final class ClassScript {

    /** The first character of ASCII that is not a control character. */
    private static final char FIRST_PLAIN = ' ';

    /** The last one. */
    private static final char LAST_PLAIN = '~';

    /** The full names of the types that the page shows. */
    private final Set<String> shown;

    /** The comments. */
    private final ProjectDocs docs;

    /**
     * Makes a writer.
     *
     * @param shown the full names of the types that the page shows
     * @param docs the comments
     */
    ClassScript(Set<String> shown, ProjectDocs docs) {
        this.shown = shown;
        this.docs = docs;
    }

    /**
     * Writes a type.
     *
     * @param type the type
     * @param label the name of its package, without the start that all packages share
     * @param diagram the text of its diagram
     * @return the object
     */
    String of(JavaType type, String label, String diagram) {
        String id = type.fullName();
        return "{\"package\": "
                + quote(PackageDiagram.titleOf(type.packageName()))
                + ", \"label\": "
                + quote(label)
                + ", \"name\": "
                + quote(type.name())
                + ", \"id\": "
                + quote(id)
                + ", \"kind\": "
                + quote(type.kind().mark())
                + ", \"doc\": "
                + quote(docs.ofType(id))
                + ",\n\"fields\": "
                + listOf(type.fields().stream().map(field -> of(id, field)).toList())
                + ",\n\"methods\": "
                + listOf(type.methods().stream().map(method -> of(id, method)).toList())
                + ",\n\"relations\": "
                + listOf(
                        type.relations().stream()
                                .filter(relation -> shown.contains(relation.target()))
                                .map(ClassScript::of)
                                .toList())
                + ",\n\"diagram\": "
                + quote(diagram)
                + "}";
    }

    /**
     * Writes a field.
     *
     * @param type the full name of its type
     * @param field the field
     * @return the object
     */
    private String of(String type, JavaField field) {
        return startOf(field.name(), field.visibility(), field.isStatic() ? " static" : "")
                + ", \"constant\": "
                + field.isEnumConstant()
                + ", \"type\": "
                + of(field.type())
                + ", \"doc\": "
                + quote(docs.ofField(type, field.name()))
                + "}";
    }

    /**
     * Writes a method.
     *
     * @param type the full name of its type
     * @param method the method
     * @return the object
     */
    private String of(String type, JavaMethod method) {
        String word = method.isStatic() ? " static" : method.isAbstract() ? " abstract" : "";
        return startOf(method.name(), method.visibility(), word)
                + ", \"parameters\": "
                + listOf(method.parameters().stream().map(this::of).toList())
                + ", \"type\": "
                + of(method.result())
                + ", \"doc\": "
                + quote(docs.ofMethod(type, method))
                + "}";
    }

    /**
     * Writes a relation.
     *
     * @param relation the relation
     * @return the object
     */
    private static String of(Relation relation) {
        return "{\"kind\": "
                + quote(relation.kind().name().toLowerCase(Locale.ROOT))
                + ", \"count\": "
                + quote(relation.count())
                + ", \"target\": "
                + quote(relation.target())
                + "}";
    }

    /**
     * Writes the start of a member.
     *
     * @param name its name
     * @param visibility who can use it
     * @param word what else to say about it
     * @return the start of the object
     */
    private static String startOf(String name, Visibility visibility, String word) {
        return "{\"name\": "
                + quote(name)
                + ", \"access\": "
                + quote(visibility.name().toLowerCase(Locale.ROOT) + word);
    }

    /**
     * Writes the name of a type. A part with a link is a pair.
     *
     * @param name the name
     * @return a list
     */
    private String of(TypeName name) {
        return listOf(name.parts().stream().map(this::of).toList());
    }

    /**
     * Writes a part of the name of a type.
     *
     * @param part the part
     * @return its text; for a type of the page, a list of the text and the full name
     */
    private String of(NamePart part) {
        String text = quote(part.text());
        return shown.contains(part.target()) ? listOf(List.of(text, quote(part.target()))) : text;
    }

    /**
     * Writes a list.
     *
     * @param items the text of each item
     * @return the list
     */
    private static String listOf(List<String> items) {
        return items.stream().collect(Collectors.joining(", ", "[", "]"));
    }

    /**
     * Writes a text as a string of JavaScript. It uses only ASCII.
     *
     * @param text the text
     * @return the text in quotes
     */
    static String quote(String text) {
        StringBuilder quoted = new StringBuilder("\"");
        for (char character : text.toCharArray()) {
            switch (character) {
                case '\n' -> quoted.append("\\n");
                case '"', '\\' -> quoted.append('\\').append(character);
                default -> {
                    if (character < FIRST_PLAIN || character > LAST_PLAIN) {
                        quoted.append(String.format("\\u%04x", (int) character));
                    } else {
                        quoted.append(character);
                    }
                }
            }
        }
        return quoted.append('"').toString();
    }
}
