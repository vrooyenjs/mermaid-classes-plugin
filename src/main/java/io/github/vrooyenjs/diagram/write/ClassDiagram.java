package io.github.vrooyenjs.diagram.write;

import io.github.vrooyenjs.diagram.read.JavaMethod;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.read.TypeKind;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.stream.Collectors;

/** One Mermaid class diagram, as a code block of Markdown. */
final class ClassDiagram {

    /** Not used: this class has only static methods. */
    private ClassDiagram() {}

    /**
     * Adds the diagram. It shows only relations between the given types.
     *
     * @param types the types, in the order of the diagram
     * @param lines gets the lines
     */
    static void add(List<JavaType> types, StringJoiner lines) {
        Map<String, JavaType> byName =
                types.stream().collect(Collectors.toMap(JavaType::fullName, Function.identity()));
        lines.add("```mermaid");
        lines.add("classDiagram");
        for (JavaType type : types) {
            String mark = type.kind().mark();
            String start = "    class " + type.name() + (mark.isEmpty() ? "" : " <<" + mark + ">>");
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
            addRelations(type, byName, lines);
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
        String result = method.result().isEmpty() ? "" : " " + method.result();
        String end = method.isStatic() ? "$" : method.isAbstract() ? "*" : "";
        String text =
                method.name() + "(" + String.join(", ", method.parameters()) + ")" + result + end;
        // Mermaid reads "<" as HTML, and its own "~" fails for a type argument inside another one.
        return method.visibility().sign() + text.replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Adds the lines from one type to the others. A parent that is also a field shows once.
     *
     * @param type the type
     * @param byName the types of the diagram
     * @param lines gets the lines
     */
    private static void addRelations(
            JavaType type, Map<String, JavaType> byName, StringJoiner lines) {
        JavaType superclass = byName.get(type.superclass());
        if (superclass != null) {
            lines.add("    " + superclass.name() + " <|-- " + type.name());
        }
        String toInterface = type.kind() == TypeKind.INTERFACE ? " <|-- " : " <|.. ";
        for (String name : type.interfaces()) {
            if (byName.containsKey(name)) {
                lines.add("    " + byName.get(name).name() + toInterface + type.name());
            }
        }
        for (String name : type.uses()) {
            boolean parent = name.equals(type.superclass()) || type.interfaces().contains(name);
            if (byName.containsKey(name) && !parent) {
                lines.add("    " + type.name() + " --> " + byName.get(name).name());
            }
        }
    }
}
