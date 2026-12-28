package io.github.vrooyenjs.diagram.write;

import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.read.TypeKind;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The Markdown file of one package: a title and a Mermaid class diagram. */
public final class PackageDiagram {

    /** Not used: this class has only static methods. */
    private PackageDiagram() {}

    /**
     * Writes the file. It shows only relations between types of this package.
     *
     * @param packageName the package
     * @param types its types, in the order of the diagram
     * @return the text, with {@code \n} at the end of each line on every system
     */
    public static String of(String packageName, List<JavaType> types) {
        Map<String, JavaType> byName =
                types.stream().collect(Collectors.toMap(JavaType::fullName, Function.identity()));
        StringJoiner lines = new StringJoiner("\n", "", "\n");
        lines.add("# Package " + packageName);
        lines.add("");
        lines.add("```mermaid");
        lines.add("classDiagram");
        for (JavaType type : types) {
            String mark = type.kind().mark();
            lines.add("    class " + type.name() + (mark.isEmpty() ? "" : " <<" + mark + ">>"));
        }
        for (JavaType type : types) {
            addRelations(type, byName, lines);
        }
        lines.add("```");
        return lines.toString();
    }

    /**
     * Adds the lines from one type to the others. A parent that is also a field shows once.
     *
     * @param type the type
     * @param byName the types of the package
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
