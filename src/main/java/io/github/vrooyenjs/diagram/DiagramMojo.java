package io.github.vrooyenjs.diagram;

import io.github.vrooyenjs.diagram.read.ClassFolder;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.write.PackageDiagram;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugins.annotations.Parameter;

/** The settings that the goals share, and the diagrams that the classes give. */
abstract class DiagramMojo extends AbstractMojo {

    /** The command that corrects the diagrams. It compiles first, because a diagram needs it. */
    static final String COMMAND = "mvn process-classes mermaid-classes:generate";

    /** True to do nothing. */
    @Parameter(property = "mermaid-classes.skip", defaultValue = "false")
    boolean skip;

    /** The folder of the compiled classes. */
    @Parameter(defaultValue = "${project.build.outputDirectory}", required = true)
    File classesDirectory;

    /** The folder for the diagrams. Each module needs a folder of its own. */
    @Parameter(
            property = "mermaid-classes.outputDirectory",
            defaultValue = "${project.basedir}/docs/diagrams",
            required = true)
    File outputDirectory;

    /** Makes the goal; Maven sets its parameters. */
    DiagramMojo() {
        super();
    }

    /**
     * Makes the diagram of each package.
     *
     * @return the text of each file, by the name of the file
     * @throws IOException if a class cannot be read
     */
    SortedMap<String, String> diagrams() throws IOException {
        SortedMap<String, List<JavaType>> packages =
                ClassFolder.read(classesDirectory.toPath()).stream()
                        .collect(
                                Collectors.groupingBy(
                                        JavaType::packageName, TreeMap::new, Collectors.toList()));
        SortedMap<String, String> files = new TreeMap<>();
        packages.forEach((name, types) -> {
            String title = name.isEmpty() ? "(no name)" : name;
            files.put(title + ".md", PackageDiagram.of(title, types));
        });
        return files;
    }
}
