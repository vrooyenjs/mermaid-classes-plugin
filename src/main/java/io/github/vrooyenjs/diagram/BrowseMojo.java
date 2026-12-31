package io.github.vrooyenjs.diagram;

import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.write.ClassBrowser;
import java.io.File;
import java.io.IOException;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

/**
 * Writes an HTML page to browse the classes of the project. It shows a diagram of each class and
 * the types near it, and a click on a type goes to that type. The page works without a network.
 */
@Mojo(name = "browse", defaultPhase = LifecyclePhase.PROCESS_CLASSES, threadSafe = true)
public class BrowseMojo extends ClassesMojo {

    /** The folder for the page. Each module needs a folder of its own. */
    @Parameter(
            property = "mermaid-classes.browserDirectory",
            defaultValue = "${project.build.directory}/class-browser",
            required = true)
    File browserDirectory;

    /** The title of the page. */
    @Parameter(defaultValue = "${project.name}", readonly = true)
    String title = "";

    /** Makes the goal; Maven sets its parameters. */
    public BrowseMojo() {
        super();
    }

    /**
     * Writes the page.
     *
     * @throws MojoExecutionException if a setting is wrong, a class cannot be read, or a file
     *     cannot be written
     */
    @Override
    public void execute() throws MojoExecutionException {
        if (skip) {
            getLog().info("Class browser skipped.");
            return;
        }
        try {
            TypeFilter filter = focusFilter();
            List<JavaType> types = classes().types().stream().map(filter::apply).toList();
            if (types.isEmpty()) {
                getLog().info("No classes to browse in " + classesDirectory + ".");
                return;
            }
            ClassBrowser.write(browserDirectory.toPath(), title, types, levels);
            getLog().info(
                            "Class browser written: "
                                    + browserDirectory.toPath().resolve(ClassBrowser.PAGE)
                                    + ".");
        } catch (IOException e) {
            throw new MojoExecutionException("The class browser failed: " + e.getMessage(), e);
        }
    }
}
