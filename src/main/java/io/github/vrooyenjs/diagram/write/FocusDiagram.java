package io.github.vrooyenjs.diagram.write;

import io.github.vrooyenjs.diagram.read.JavaType;
import java.util.List;
import java.util.StringJoiner;

/** The Markdown file of one type and the types near it. */
public final class FocusDiagram {

    /** Not used: this class has only static methods. */
    private FocusDiagram() {}

    /**
     * Makes the file. It shows only types of the same package.
     *
     * @param start the type in the middle
     * @param types the types of its package, in the order of the diagram
     * @param levels how many connections to follow from it
     * @param maxTypes how many types a diagram can have; 0 for no limit
     * @return the file
     */
    public static DiagramFile of(JavaType start, List<JavaType> types, int levels, int maxTypes) {
        List<JavaType> near = new TypeGraph(types).near(start.fullName(), levels);
        String file = fileOf(start);
        StringJoiner lines = new StringJoiner("\n", "", "\n");
        lines.add(PackageDiagram.MARK)
                .add("")
                .add("# Around " + Names.markdown(start.fullName()))
                .add("");
        lines.add("Levels from this type: " + levels + ".").add("");
        ClassDiagram.add(near, lines);
        List<String> warnings =
                PackageDiagram.isTooLarge(near, maxTypes)
                        ? List.of(
                                file
                                        + " has a diagram of "
                                        + near.size()
                                        + " types, which is too large. The limit is "
                                        + maxTypes
                                        + ". Use fewer levels, or a class with fewer connections.")
                        : List.of();
        return new DiagramFile(file, lines.toString(), warnings);
    }

    /**
     * The name of the file. A package has no {@code -} in its name, so the two never mix.
     *
     * @param start the type in the middle
     * @return for example {@code focus-shop.Order.md}
     */
    static String fileOf(JavaType start) {
        return "focus-" + start.fullName() + ".md";
    }
}
