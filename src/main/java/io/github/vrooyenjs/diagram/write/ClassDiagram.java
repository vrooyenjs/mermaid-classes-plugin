package io.github.vrooyenjs.diagram.write;

import io.github.vrooyenjs.diagram.read.JavaMethod;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.read.Relation;
import io.github.vrooyenjs.diagram.read.RelationKind;
import io.github.vrooyenjs.diagram.read.TypeName;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.stream.Collectors;

/** One Mermaid class diagram. */
final class ClassDiagram {

    /** Not used: this class has only static methods. */
    private ClassDiagram() {}

    /**
     * Adds the diagram as a code block of Markdown.
     *
     * @param types the types of the package, in the order of the diagram
     * @param near the types of other packages to show
     * @param others the names of those types
     * @param lines gets the lines
     */
    static void add(
            List<JavaType> types, List<JavaType> near, OtherTypes others, StringJoiner lines) {
        lines.add("```mermaid");
        draw(types, near, others, lines);
        lines.add("```");
    }

    /**
     * Adds the diagram. It shows only relations from the types of the package. A type with an
     * unusual name gets a number, and its name as a label. So does a type of another package, which
     * has a dashed border.
     *
     * @param types the types of the package, in the order of the diagram
     * @param near the types of other packages to show
     * @param others the names of those types
     * @param lines gets the lines
     * @return the names in the diagram, by the full names of the types
     */
    static Map<String, String> draw(
            List<JavaType> types, List<JavaType> near, OtherTypes others, StringJoiner lines) {
        lines.add("classDiagram");
        Map<String, String> ids = new HashMap<>();
        int unusual = 0;
        for (JavaType type : types) {
            String id = type.name();
            String box = id;
            if (!Names.isPlain(id)) {
                unusual++;
                id = "type" + unusual;
                box = id + "[\"" + Names.label(type.name()) + "\"]";
            }
            ids.put(type.fullName(), id);
            String mark = type.kind().mark();
            String start = "    class " + box + (mark.isEmpty() ? "" : " <<" + mark + ">>");
            if (type.methods().isEmpty()) {
                lines.add(start);
                continue;
            }
            lines.add(start + " {");
            for (JavaMethod method : type.methods()) {
                lines.add("        " + textOf(method));
            }
            lines.add("    }");
        }
        Set<String> outside = new HashSet<>();
        for (JavaType type : near) {
            outside.add(type.fullName());
            String id = "other" + outside.size();
            ids.put(type.fullName(), id);
            String mark = type.kind().mark();
            lines.add(
                    "    class "
                            + id
                            + "[\""
                            + Names.label(others.labelOf(type))
                            + "\"]"
                            + (mark.isEmpty() ? "" : " <<" + mark + ">>"));
            // Mermaid refuses a style that starts with a property that has a hyphen.
            lines.add("    style " + id + " stroke:#999,stroke-dasharray:5");
        }
        for (JavaType type : types) {
            addRelations(type, ids, outside, lines);
        }
        return ids;
    }

    /**
     * Writes a method. Mermaid shows {@code *} at the end as abstract, and {@code $} as static.
     *
     * @param method the method
     * @return for example {@code +find(String) Order$}
     */
    private static String textOf(JavaMethod method) {
        String type = method.result().text();
        String result = type.isEmpty() ? "" : " " + Names.label(type);
        String parameters =
                method.parameters().stream().map(TypeName::text).collect(Collectors.joining(", "));
        String end = method.isStatic() ? "$" : method.isAbstract() ? "*" : "";
        return method.visibility().sign()
                + Names.label(method.name())
                + "("
                + Names.label(parameters)
                + ")"
                + result
                + end;
    }

    /**
     * Adds the lines from one type to the others. A line to another package is never a dependency.
     *
     * @param type the type
     * @param ids the names in the diagram, by the full names of the types
     * @param outside the full names of the types of other packages
     * @param lines gets the lines
     */
    private static void addRelations(
            JavaType type, Map<String, String> ids, Set<String> outside, StringJoiner lines) {
        for (Relation relation : type.relations()) {
            String self = ids.get(type.fullName());
            String other = ids.get(relation.target());
            if (other == null
                    || relation.kind() == RelationKind.DEPENDENCY
                            && outside.contains(relation.target())) {
                continue;
            }
            String arrow = " " + relation.kind().arrow() + " ";
            String count = relation.count().isEmpty() ? "" : "\"" + relation.count() + "\" ";
            lines.add(
                    relation.kind().isParent()
                            ? "    " + other + arrow + self
                            : "    " + self + arrow + count + other);
        }
    }
}
