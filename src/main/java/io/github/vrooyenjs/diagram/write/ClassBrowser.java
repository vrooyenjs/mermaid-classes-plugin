package io.github.vrooyenjs.diagram.write;

import io.github.vrooyenjs.diagram.read.JavaField;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.read.NamePart;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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

    /** The first character of ASCII that is not a control character. */
    private static final char FIRST_PLAIN = ' ';

    /** The last one. */
    private static final char LAST_PLAIN = '~';

    /** Not used: this class has only static methods. */
    private ClassBrowser() {}

    /**
     * Writes the page, and makes the folder.
     *
     * @param folder the folder
     * @param title the title of the page
     * @param types the types of the project, with the relations and the methods to show
     * @param levels how many connections a diagram follows from its type
     * @throws IOException if a file cannot be written
     */
    public static void write(Path folder, String title, List<JavaType> types, int levels)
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
        Files.writeString(folder.resolve(CLASSES), scriptOf(title, types, levels));
    }

    /**
     * Writes the classes as a script.
     *
     * @param title the title of the page
     * @param types the types of the project
     * @param levels how many connections a diagram follows from its type
     * @return the script
     */
    private static String scriptOf(String title, List<JavaType> types, int levels) {
        SortedMap<String, List<JavaType>> packages =
                types.stream()
                        .collect(
                                Collectors.groupingBy(
                                        JavaType::packageName, TreeMap::new, Collectors.toList()));
        OtherTypes others = new OtherTypes(types, new PackageGraph(packages.keySet(), Map.of()));
        Set<String> known =
                types.stream().map(JavaType::fullName).collect(Collectors.toUnmodifiableSet());
        StringJoiner all = new StringJoiner(",\n", "", "\n");
        packages.forEach((name, own) -> {
            TypeGraph graph = new TypeGraph(own);
            for (JavaType type : own) {
                all.add(
                        "{\"package\": "
                                + quote(PackageDiagram.titleOf(name))
                                + ", \"name\": "
                                + quote(type.name())
                                + ", \"id\": "
                                + quote(type.fullName())
                                + ", \"kind\": "
                                + quote(type.kind().mark())
                                + ", \"fields\": "
                                + fieldsOf(type, known)
                                + ", \"diagram\": "
                                + quote(diagramOf(type, graph, levels, others))
                                + "}");
            }
        });
        return "const project = {\"title\": " + quote(title) + ", \"types\": [\n" + all + "]};\n";
    }

    /**
     * Writes the fields of a type. In the type of a field, a name with a link is a pair.
     *
     * @param type the type
     * @param known the full names of the types that the page shows
     * @return a list of JavaScript
     */
    private static String fieldsOf(JavaType type, Set<String> known) {
        StringJoiner fields = new StringJoiner(", ", "[", "]");
        for (JavaField field : type.fields()) {
            StringJoiner parts = new StringJoiner(", ", "[", "]");
            for (NamePart part : field.type()) {
                String text = quote(part.text());
                parts.add(
                        known.contains(part.target())
                                ? "[" + text + ", " + quote(part.target()) + "]"
                                : text);
            }
            fields.add(
                    "{\"name\": "
                            + quote(field.name())
                            + ", \"access\": "
                            + quote(
                                    field.visibility().name().toLowerCase(Locale.ROOT)
                                            + (field.isStatic() ? " static" : ""))
                            + ", \"constant\": "
                            + field.isEnumConstant()
                            + ", \"type\": "
                            + parts
                            + "}");
        }
        return fields.toString();
    }

    /**
     * Draws a type and the types near it. Each box is a link to its type.
     *
     * @param type the type in the middle
     * @param graph the types of its package
     * @param levels how many connections to follow from it
     * @param others the types of the other packages
     * @return the text for Mermaid
     */
    private static String diagramOf(JavaType type, TypeGraph graph, int levels, OtherTypes others) {
        List<JavaType> near = graph.near(type.fullName(), levels);
        List<JavaType> outside = others.of(graph.near(type.fullName(), levels - 1));
        StringJoiner lines = new StringJoiner("\n");
        Map<String, String> ids = ClassDiagram.draw(near, outside, others, lines);
        new TreeMap<>(ids)
                .forEach((name, id) ->
                        lines.add("    click " + id + " href \"" + linkTo(name) + "\""));
        return lines.toString();
    }

    /**
     * The address of a type in the page.
     *
     * @param name the full name of the type
     * @return for example {@code #shop.Order}
     */
    private static String linkTo(String name) {
        return "#" + URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
    }

    /**
     * Writes a text as a string of JavaScript. It uses only ASCII.
     *
     * @param text the text
     * @return the text in quotes
     */
    private static String quote(String text) {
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
