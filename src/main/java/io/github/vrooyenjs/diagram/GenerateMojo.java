package io.github.vrooyenjs.diagram;

import io.github.vrooyenjs.diagram.write.DiagramFolder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.SortedMap;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;

/**
 * Writes one Markdown file, with a Mermaid class diagram, for each package of the project. It
 * deletes each file that no longer belongs, such as that of a package that is gone.
 */
@Mojo(name = "generate", defaultPhase = LifecyclePhase.PROCESS_CLASSES, threadSafe = true)
public class GenerateMojo extends DiagramMojo {

    /** Makes the goal; Maven sets its parameters. */
    public GenerateMojo() {
        super();
    }

    /**
     * Writes the diagrams.
     *
     * @throws MojoExecutionException if a setting is wrong, a class cannot be read, or a file
     *     cannot be written
     */
    @Override
    public void execute() throws MojoExecutionException {
        if (skip) {
            getLog().info("Class diagrams skipped.");
            return;
        }
        try {
            SortedMap<String, String> files = diagrams();
            DiagramFolder folder = new DiagramFolder(outputDirectory.toPath());
            List<Path> leftOver = folder.leftOver(files.keySet());
            if (files.isEmpty() && !leftOver.isEmpty()) {
                // Without compiled classes, each diagram looks left over.
                getLog().warn(
                                "No compiled classes in "
                                        + classesDirectory
                                        + ". The diagrams stay as they are.");
                return;
            }
            // A file system that ignores case can have the old and the new file under one name.
            for (Path file : leftOver) {
                Files.delete(file);
                getLog().info("Deleted " + file + ", because it is left over.");
            }
            folder.write(files);
            getLog().info("Class diagrams written: " + files.size() + ".");
        } catch (IOException e) {
            throw new MojoExecutionException("The class diagrams failed: " + e.getMessage(), e);
        }
    }
}
