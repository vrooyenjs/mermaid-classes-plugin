package io.github.vrooyenjs.diagram;

import io.github.vrooyenjs.diagram.read.ClassFolder;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.write.PackageDiagram;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

/** Writes one Markdown file, with a Mermaid class diagram, for each package of the project. */
@Mojo(name = "generate", defaultPhase = LifecyclePhase.PROCESS_CLASSES, threadSafe = true)
public class GenerateMojo extends AbstractMojo {

    /** True to write nothing. */
    @Parameter(property = "mermaid-classes.skip", defaultValue = "false")
    boolean skip;

    /** The folder of the compiled classes. */
    @Parameter(defaultValue = "${project.build.outputDirectory}", required = true)
    File classesDirectory;

    /** The folder for the diagrams. */
    @Parameter(
            property = "mermaid-classes.outputDirectory",
            defaultValue = "${project.basedir}/docs/diagrams",
            required = true)
    File outputDirectory;

    /** Makes the goal; Maven sets its parameters. */
    public GenerateMojo() {
        super();
    }

    /**
     * Writes the diagrams.
     *
     * @throws MojoExecutionException if a class cannot be read, or a file cannot be written
     */
    @Override
    public void execute() throws MojoExecutionException {
        if (skip) {
            getLog().info("Class diagrams skipped.");
            return;
        }
        try {
            Map<String, List<JavaType>> packages =
                    ClassFolder.read(classesDirectory.toPath()).stream()
                            .collect(
                                    Collectors.groupingBy(
                                            JavaType::packageName,
                                            TreeMap::new,
                                            Collectors.toList()));
            write(packages, outputDirectory.toPath());
            getLog().info("Class diagrams written: " + packages.size() + ".");
        } catch (IOException e) {
            throw new MojoExecutionException("The class diagrams failed: " + e.getMessage(), e);
        }
    }

    /**
     * Writes one file for each package.
     *
     * @param packages the types of each package
     * @param folder the folder for the files
     * @throws IOException if a file cannot be written
     */
    private static void write(Map<String, List<JavaType>> packages, Path folder)
            throws IOException {
        if (!packages.isEmpty()) {
            Files.createDirectories(folder);
        }
        for (Map.Entry<String, List<JavaType>> entry : packages.entrySet()) {
            String name = entry.getKey().isEmpty() ? "(no name)" : entry.getKey();
            Files.writeString(
                    folder.resolve(name + ".md"), PackageDiagram.of(name, entry.getValue()));
        }
    }
}
