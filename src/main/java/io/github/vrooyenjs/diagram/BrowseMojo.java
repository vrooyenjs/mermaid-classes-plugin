package io.github.vrooyenjs.diagram;

import io.github.vrooyenjs.diagram.doc.ProjectDocs;
import io.github.vrooyenjs.diagram.doc.SourceReader;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.write.ClassBrowser;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

/**
 * Writes an HTML page to browse the classes of the project. It shows a diagram of each class and
 * the types near it, its members and its Javadoc comments. A click on a type goes to that type. The
 * page works without a network.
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

    /** The folders with the source files, for the comments. */
    @Parameter(defaultValue = "${project.compileSourceRoots}", readonly = true)
    List<String> sourceRoots = List.of();

    /** The encoding of the source files. */
    @Parameter(defaultValue = "${project.build.sourceEncoding}", readonly = true)
    String encoding;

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
            ProjectDocs docs =
                    SourceReader.read(
                            sourceRoots.stream().map(Path::of).toList(),
                            charset(),
                            types.stream().map(JavaType::fullName).collect(Collectors.toSet()));
            ClassBrowser.write(browserDirectory.toPath(), title, types, levels, docs);
            getLog().info(
                            "Class browser written: "
                                    + browserDirectory.toPath().resolve(ClassBrowser.PAGE)
                                    + ".");
        } catch (IOException e) {
            throw new MojoExecutionException("The class browser failed: " + e.getMessage(), e);
        }
    }

    /**
     * Reads the encoding of the source files.
     *
     * @return the encoding; UTF-8 if the project names none
     * @throws MojoExecutionException if Java does not know it
     */
    private Charset charset() throws MojoExecutionException {
        try {
            return encoding == null ? StandardCharsets.UTF_8 : Charset.forName(encoding);
        } catch (IllegalArgumentException e) {
            throw new MojoExecutionException(
                    "Java does not know the encoding " + encoding + ".", e);
        }
    }
}
