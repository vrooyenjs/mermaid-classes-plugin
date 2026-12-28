package io.github.vrooyenjs.diagram;

import io.github.vrooyenjs.diagram.write.DiagramFolder;
import java.io.IOException;
import java.util.List;
import java.util.SortedMap;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;

/** Fails the build when the diagrams are not those of the classes. It changes no file. */
@Mojo(name = "check", defaultPhase = LifecyclePhase.VERIFY, threadSafe = true)
public class CheckMojo extends DiagramMojo {

    /** Makes the goal; Maven sets its parameters. */
    public CheckMojo() {
        super();
    }

    /**
     * Compares the files with the classes, and logs each file that is wrong.
     *
     * @throws MojoExecutionException if a setting is wrong, or a class or a diagram cannot be read
     * @throws MojoFailureException if a file is wrong
     */
    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        if (skip) {
            getLog().info("Class diagram check skipped.");
            return;
        }
        SortedMap<String, String> files;
        List<String> problems;
        try {
            files = diagrams();
            problems = new DiagramFolder(outputDirectory.toPath()).problems(files);
        } catch (IOException e) {
            throw new MojoExecutionException(
                    "The class diagram check failed: " + e.getMessage(), e);
        }
        if (files.isEmpty() && !problems.isEmpty()) {
            throw new MojoFailureException(
                    "There are diagrams in "
                            + outputDirectory
                            + ", but no classes to draw in "
                            + classesDirectory
                            + ". Compile the project first. If it has none to draw, delete the"
                            + " diagrams.");
        }
        problems.forEach(getLog()::error);
        if (!problems.isEmpty()) {
            throw new MojoFailureException(
                    "Wrong class diagrams: "
                            + problems.size()
                            + ". Each is listed above. To correct them, run: "
                            + COMMAND);
        }
        getLog().info("Class diagrams checked: " + files.size() + ".");
    }
}
