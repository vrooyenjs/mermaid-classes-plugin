package io.github.vrooyenjs.diagram.write;

import io.github.vrooyenjs.diagram.read.JavaMethod;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.read.Relation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/** One Mermaid class diagram, as a code block of Markdown. */
final class ClassDiagram {

    /** Not used: this class has only static methods. */
    private ClassDiagram() {}

    /**
     * Adds the diagram. It shows only relations between the given types. A type with an unusual
     * name gets a number, and its name as a label.
     *
     * @param types the types, in the order of the diagram
     * @param lines gets the lines
     */
    static void add(List<JavaType> types, StringJoiner lines) {
        lines.add("```mermaid");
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
        for (JavaType type : types) {
            addRelations(type, ids, lines);
        }
        lines.add("```");
    }

    /**
     * Writes a method. Mermaid shows {@code *} at the end as abstract, and {@code $} as static.
     *
     * @param method the method
     * @return for example {@code +find(String) Order$}
     */
    private static String textOf(JavaMethod method) {
        String result = method.result().isEmpty() ? "" : " " + Names.label(method.result());
        String end = method.isStatic() ? "$" : method.isAbstract() ? "*" : "";
        return method.visibility().sign()
                + Names.label(method.name())
                + "("
                + Names.label(String.join(", ", method.parameters()))
                + ")"
                + result
                + end;
    }

    /**
     * Adds the lines from one type to the others.
     *
     * @param type the type
     * @param ids the names in the diagram, by the full names of the types
     * @param lines gets the lines
     */
    private static void addRelations(JavaType type, Map<String, String> ids, StringJoiner lines) {
        for (Relation relation : type.relations()) {
            String self = ids.get(type.fullName());
            String other = ids.get(relation.target());
            if (other == null) {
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
