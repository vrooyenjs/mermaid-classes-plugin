package io.github.vrooyenjs.diagram.write;

import io.github.vrooyenjs.diagram.doc.ProjectDocs;
import io.github.vrooyenjs.diagram.doc.TypeLink;
import io.github.vrooyenjs.diagram.read.JavaType;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** The HTML page to browse the classes. Only one of its files depends on the classes. */
public final class ClassBrowser {

    /** The file to open. */
    public static final String PAGE = "index.html";

    /** The files that are the same for each project. The build adds those of Mermaid. */
    private static final List<String> FIXED =
            List.of(PAGE, "browser.css", "browser.js", "mermaid.min.js", "mermaid-LICENSE.txt");

    /** The file with the classes. It is a script, because a page on a disk cannot load data. */
    private static final String CLASSES = "classes.js";

    /** Not used: this class has only static methods. */
    private ClassBrowser() {}

    /**
     * Writes the page, and makes the folder.
     *
     * @param folder the folder
     * @param title the title of the page
     * @param types the types of the project, with the relations and the methods to show
     * @param levels how many connections a diagram follows from its type
     * @param docs the comments of the types
     * @throws IOException if a file cannot be written
     */
    public static void write(
            Path folder, String title, List<JavaType> types, int levels, ProjectDocs docs)
            throws IOException {
        Files.createDirectories(folder);
        for (String name : FIXED) {
            try (InputStream file = ClassBrowser.class.getResourceAsStream("browser/" + name)) {
                if (file == null) {
                    throw new FileNotFoundException("The plugin has no file " + name + ".");
                }
                Files.copy(file, folder.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        Files.writeString(folder.resolve(CLASSES), scriptOf(title, types, levels, docs));
    }

    /**
     * Writes the classes as a script.
     *
     * @param title the title of the page
     * @param types the types of the project
     * @param levels how many connections a diagram follows from its type
     * @param docs the comments of the types
     * @return the script
     */
    private static String scriptOf(
            String title, List<JavaType> types, int levels, ProjectDocs docs) {
        SortedMap<String, List<JavaType>> packages =
                types.stream()
                        .collect(
                                Collectors.groupingBy(
                                        JavaType::packageName, TreeMap::new, Collectors.toList()));
        PackageGraph names = new PackageGraph(packages.keySet(), Map.of());
        OtherTypes others = new OtherTypes(types, names);
        ClassScript script =
                new ClassScript(
                        types.stream()
                                .map(JavaType::fullName)
                                .collect(Collectors.toUnmodifiableSet()),
                        docs);
        StringJoiner all = new StringJoiner(",\n", "", "\n");
        packages.forEach((name, own) -> {
            TypeGraph graph = new TypeGraph(own);
            for (JavaType type : own) {
                all.add(
                        script.of(
                                type, names.labelOf(name), diagramOf(type, graph, levels, others)));
            }
        });
        return "const project = {\"title\": "
                + ClassScript.quote(title)
                + ", \"types\": [\n"
                + all
                + "]};\n";
    }

    /**
     * Draws a type and the types near it. Each box is a link to its type. Only the type itself
     * shows its methods, because those of the others make a diagram too large to read.
     *
     * @param type the type in the middle
     * @param graph the types of its package
     * @param levels how many connections to follow from it
     * @param others the types of the other packages
     * @return the text for Mermaid
     */
    private static String diagramOf(JavaType type, TypeGraph graph, int levels, OtherTypes others) {
        List<JavaType> near =
                graph.near(type.fullName(), levels).stream()
                        .map(other -> other.equals(type) ? other : withoutMethods(other))
                        .toList();
        List<JavaType> outside = others.of(graph.near(type.fullName(), levels - 1));
        StringJoiner lines = new StringJoiner("\n");
        Map<String, String> ids = ClassDiagram.draw(near, outside, others, lines);
        new TreeMap<>(ids)
                .forEach((name, id) ->
                        lines.add("    click " + id + " href \"" + TypeLink.to(name) + "\""));
        return lines.toString();
    }

    /**
     * Leaves out the methods of a type.
     *
     * @param type the type
     * @return the type with the rest
     */
    private static JavaType withoutMethods(JavaType type) {
        return new JavaType(
                type.packageName(),
                type.name(),
                type.kind(),
                type.relations(),
                type.fields(),
                List.of());
    }
}
