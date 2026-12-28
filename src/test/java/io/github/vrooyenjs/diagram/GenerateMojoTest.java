package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.vrooyenjs.diagram.sample.Drawing;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.apache.maven.plugin.MojoExecutionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Covers the goal on the compiled classes of the package {@code sample}. */
class GenerateMojoTest {

    /** The package of the sample types. */
    private static final String SAMPLE = "io.github.vrooyenjs.diagram.sample";

    @TempDir private Path folder;

    /** The goal, set as Maven does. */
    private final GenerateMojo goal = new GenerateMojo();

    /** Copies the compiled sample types to a folder of their own. */
    @BeforeEach
    void setUp() throws IOException, URISyntaxException {
        Path source = Path.of(Drawing.class.getResource("Drawing.class").toURI()).getParent();
        Path target = Files.createDirectories(folder.resolve("classes"));
        try (Stream<Path> files = Files.list(source)) {
            for (Path file : files.toList()) {
                Files.copy(file, target.resolve(file.getFileName()));
            }
        }
        goal.classesDirectory = target.toFile();
        goal.outputDirectory = folder.resolve("docs").toFile();
    }

    @Test
    void drawsEachKindOfTypeAndRelation() throws IOException, MojoExecutionException {
        goal.execute();

        assertThat(Files.readString(folder.resolve("docs").resolve(SAMPLE + ".md")))
                .isEqualTo(
                        """
                        # Package io.github.vrooyenjs.diagram.sample

                        ```mermaid
                        classDiagram
                            class BaseShape <<Abstract>>
                            class Colour <<Enumeration>>
                            class Drawing
                            class Marked <<Annotation>>
                            class Named <<Interface>>
                            class Point <<Record>>
                            class Shape <<Interface>>
                            Shape <|.. BaseShape
                            BaseShape <|-- Drawing
                            Drawing --> Colour
                            Drawing --> Point
                            Shape <|.. Point
                            Named <|-- Shape
                        ```
                        """);
    }

    @Test
    void writesNothingWhenSkipped() throws MojoExecutionException {
        goal.skip = true;

        goal.execute();

        assertThat(goal.outputDirectory).doesNotExist();
    }

    @Test
    void aProjectWithNoClassesHasNoDiagram() throws MojoExecutionException {
        goal.classesDirectory = folder.resolve("none").toFile();

        goal.execute();

        assertThat(goal.outputDirectory).doesNotExist();
    }

    @Test
    void namesTheFileThatIsNotAClass() throws IOException {
        Files.writeString(goal.classesDirectory.toPath().resolve("Broken.class"), "text");

        assertThatThrownBy(goal::execute)
                .isInstanceOf(MojoExecutionException.class)
                .hasMessageContaining("Broken.class is not a class file");
    }
}
