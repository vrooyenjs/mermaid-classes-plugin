package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.logging.SystemStreamLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Covers the limit of a diagram and the focus on a class, on a chain of types: A to B to C to D.
 */
class LargePackageTest {

    /** The file of the package. */
    private static final String SHOP = "shop.md";

    /** A type in the chain. */
    private static final String B = "shop.B";

    /** The file that zooms into it. */
    private static final String FOCUS_B = "focus-shop.B.md";

    @TempDir private Path folder;

    /** The warnings that the goal logs. */
    private final List<String> warnings = new ArrayList<>();

    /** The goal, set as Maven does. */
    private final GenerateMojo goal = new GenerateMojo();

    /** Makes the chain, and a limit that it is over. */
    @BeforeEach
    void setUp() throws IOException {
        goal.classesDirectory = Files.createDirectories(folder.resolve("classes")).toFile();
        goal.outputDirectory = folder.resolve("docs").toFile();
        goal.maxTypes = 3;
        goal.setLog(
                new SystemStreamLog() {
                    @Override
                    public void warn(CharSequence content) {
                        warnings.add(content.toString());
                    }
                });
        addClass("shop.A", B);
        addClass(B, "shop.C");
        addClass("shop.C", "shop.D");
        addClass("shop.D");
    }

    @Test
    void aPackageAtTheLimitHasOneDiagram() throws IOException, MojoExecutionException {
        goal.maxTypes = 4;

        goal.execute();

        assertThat(read(SHOP)).contains("# Package shop\n\n```mermaid\n");
        assertThat(warnings).isEmpty();
    }

    @Test
    void zeroIsNoLimit() throws IOException, MojoExecutionException {
        goal.maxTypes = 0;

        goal.execute();

        assertThat(read(SHOP)).contains("# Package shop\n\n```mermaid\n");
        assertThat(warnings).isEmpty();
    }

    @Test
    void splitsAPackageIntoGroupsWithoutAWarning() throws IOException, MojoExecutionException {
        goal.maxTypes = 4;
        addClass("shop.X", "shop.Y", "shop.Z");
        addClass("shop.Y");
        addClass("shop.Z");
        addClass("shop.Alone", "bank.Account");

        goal.execute();

        assertThat(read(SHOP))
                .endsWith(
                        """
                        # Package shop

                        This package has 8 types. Each part has connected types.

                        ## Around B

                        ```mermaid
                        classDiagram
                            class A
                            class B
                            class C
                            class D
                            A --> B
                            B --> C
                            C --> D
                        ```

                        ## Around X

                        ```mermaid
                        classDiagram
                            class X
                            class Y
                            class Z
                            X --> Y
                            X --> Z
                        ```

                        ## Types with no connection in this package

                        - `Alone`
                        """);
        assertThat(warnings).isEmpty();
    }

    @Test
    void warnsAboutAGroupThatIsTooLargeAndStillDrawsIt()
            throws IOException, MojoExecutionException {
        goal.execute();

        assertThat(read(SHOP)).contains("    class A\n", "    C --> D\n");
        assertThat(warnings)
                .containsExactly(
                        "shop.md has a diagram of 4 types, which is too large. The limit is 3. "
                                + "Make a focused diagram instead: set \"focus\" to a class, for "
                                + "example shop.B, and \"levels\" to how far to go from it.");
    }

    @Test
    void aFocusFollowsConnectionsBothWaysAndReplacesTheLargeDiagram()
            throws IOException, MojoExecutionException {
        goal.focus = List.of(B);

        goal.execute();

        assertThat(read(FOCUS_B))
                .endsWith(
                        """
                        # Around shop.B

                        Levels from this type: 1.

                        ```mermaid
                        classDiagram
                            class A
                            class B
                            class C
                            A --> B
                            B --> C
                        ```
                        """);
        assertThat(read(SHOP))
                .contains("- [B](focus-shop.B.md)\n", "It has 4 types:\n", "- `D`\n")
                .doesNotContain("```mermaid");
        assertThat(warnings).isEmpty();
    }

    @Test
    void moreLevelsGoFurtherAndCanBeTooLarge() throws IOException, MojoExecutionException {
        goal.focus = List.of(B);
        goal.levels = 2;

        goal.execute();

        assertThat(read(FOCUS_B)).contains("Levels from this type: 2.\n", "    C --> D\n");
        assertThat(warnings)
                .containsExactly(
                        "focus-shop.B.md has a diagram of 4 types, which is too large. The limit is"
                                + " 3. Use fewer levels, or a class with fewer connections.");
    }

    @Test
    void aCircleOfTypesEnds() throws IOException, MojoExecutionException {
        addClass("shop.D", "shop.A");
        goal.focus = List.of(B);
        goal.levels = Integer.MAX_VALUE;

        goal.execute();

        assertThat(read(FOCUS_B)).contains("    D --> A\n");
    }

    @Test
    void aFocusInASmallPackageKeepsTheDiagramOfThePackage()
            throws IOException, MojoExecutionException {
        goal.maxTypes = 4;
        goal.focus = List.of(B);

        goal.execute();

        assertThat(read(SHOP)).contains("```mermaid");
        assertThat(goal.outputDirectory.toPath().resolve(FOCUS_B)).exists();
    }

    @Test
    void warnsAboutAClassThatIsNotThere() throws MojoExecutionException {
        goal.maxTypes = 4;
        goal.focus = Arrays.asList(" shop.B ", null, "", "B");

        goal.execute();

        assertThat(goal.outputDirectory.list()).containsExactlyInAnyOrder(SHOP, FOCUS_B);
        assertThat(warnings)
                .containsExactly(
                        "No class B to focus on. Give a top-level class with its package.");
    }

    @Test
    void deletesTheFileOfAFocusThatIsNoLongerSet() throws MojoExecutionException {
        goal.focus = List.of(B);
        goal.execute();
        goal.focus = List.of();

        goal.execute();

        assertThat(goal.outputDirectory.list()).containsExactly(SHOP);
    }

    @Test
    void refusesSettingsThatAreTooLow() {
        goal.levels = 0;
        assertThatThrownBy(goal::execute).hasMessage("levels is 0. Use 1 or more.");

        goal.levels = 1;
        goal.maxTypes = -1;
        assertThatThrownBy(goal::execute).hasMessage("maxTypes is -1. Use 0 or more.");

        goal.maxTypes = 0;
        goal.maxPackages = -1;
        assertThatThrownBy(goal::execute).hasMessage("maxPackages is -1. Use 0 or more.");
        assertThat(goal.outputDirectory).doesNotExist();
    }

    @Test
    void checkUsesTheSameSettings() throws MojoExecutionException {
        goal.focus = List.of(B);
        goal.execute();
        CheckMojo check = new CheckMojo();
        check.classesDirectory = goal.classesDirectory;
        check.outputDirectory = goal.outputDirectory;
        check.maxTypes = goal.maxTypes;
        check.focus = goal.focus;

        assertThatCode(check::execute).doesNotThrowAnyException();
        check.levels = 2;
        assertThatThrownBy(check::execute).hasMessageContaining("Wrong class diagrams: 1.");
    }

    /** Reads a file that the goal made. */
    private String read(String name) throws IOException {
        return Files.readString(goal.outputDirectory.toPath().resolve(name));
    }

    /** Adds a class with a field of each of the other types. */
    private void addClass(String name, String... fields) throws IOException {
        byte[] bytes =
                ClassFile.of()
                        .build(
                                ClassDesc.of(name),
                                builder -> {
                                    for (String field : fields) {
                                        builder.withField(
                                                "f" + field.replace('.', '_'),
                                                ClassDesc.of(field),
                                                ClassFile.ACC_PRIVATE);
                                    }
                                });
        Files.write(goal.classesDirectory.toPath().resolve(name + ".class"), bytes);
    }
}
