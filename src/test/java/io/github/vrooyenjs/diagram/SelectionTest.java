package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Covers the types to show and to leave out, on three packages. */
class SelectionTest {

    /** The file of the main package. */
    private static final String SHOP = "shop.md";

    /** The file of a package that is used. */
    private static final String BANK = "shop.bank.md";

    /** The file of a package below that one. */
    private static final String CARD = "shop.bank.card.md";

    /** The file with all packages. */
    private static final String OVERVIEW = "package-overview.md";

    /** The line of a type that most cases keep. */
    private static final String ORDER = "class Order";

    @TempDir private Path folder;

    /** The goal, set as Maven does. */
    private final GenerateMojo goal = new GenerateMojo();

    /** Compiles the packages. Only {@code ShopError} uses the package of the cards. */
    @BeforeEach
    void setUp() throws IOException {
        goal.classesDirectory = folder.resolve("classes").toFile();
        goal.outputDirectory = folder.resolve("docs").toFile();
        Sources sources = new Sources(folder.resolve("src"));
        sources.add("shop/Order.java", "package shop; class Order { shop.bank.Money m; Shape s; }");
        sources.add(
                "shop/ShopError.java",
                "package shop; class ShopError extends Error { shop.bank.card.Card card; }");
        sources.add(
                "shop/Shape.java",
                "package shop; sealed interface Shape { record Circle() implements Shape {} "
                        + "record Square() implements Shape {} }");
        sources.add("shop/bank/Money.java", "package shop.bank; public class Money {}");
        sources.add("shop/bank/card/Card.java", "package shop.bank.card; public class Card {}");
        sources.compile(goal.classesDirectory.toPath());
    }

    @Test
    void leavesOutNothingByDefault() throws MojoExecutionException {
        for (List<String> none : Arrays.asList(null, Arrays.asList(null, " "))) {
            goal.includes = none;
            goal.excludes = none;

            goal.execute();

            assertThat(goal.outputDirectory.list())
                    .containsExactlyInAnyOrder(SHOP, BANK, CARD, OVERVIEW);
        }
    }

    @Test
    void leavesOutATypeAndItsLines() throws IOException, MojoExecutionException {
        goal.excludes = List.of(" shop.Order ");

        goal.execute();

        assertThat(read(SHOP)).contains("class ShopError", "class Shape").doesNotContain("Order");
        assertThat(read(OVERVIEW)).contains("p1 --> p3").doesNotContain("p1 --> p2");
    }

    @Test
    void leavesOutATypeWithTheTypesInsideIt() throws IOException, MojoExecutionException {
        goal.excludes = List.of("shop.Shape");
        goal.execute();
        assertThat(read(SHOP)).contains(ORDER).doesNotContain("Shape");

        goal.excludes = List.of("shop.Shape.Circle");
        goal.execute();
        assertThat(read(SHOP)).contains("Shape <|.. Shape.Square").doesNotContain("Circle");
    }

    @Test
    void leavesOutEachArrowThatOnlyAnExcludedTypeGives()
            throws IOException, MojoExecutionException {
        goal.excludes = List.of("*Error");

        goal.execute();

        assertThat(read(SHOP)).contains(ORDER).doesNotContain("ShopError", "bank.card");
        // Now p2 is the bank and p3 is the card.
        assertThat(read(OVERVIEW)).contains("p1 --> p2").doesNotContain("--> p3");
    }

    @Test
    void aPackageNameLeavesOutOnlyThatPackage() throws MojoExecutionException {
        goal.excludes = List.of("shop.bank");

        goal.execute();

        assertThat(goal.outputDirectory.list()).containsExactlyInAnyOrder(SHOP, CARD, OVERVIEW);
    }

    @Test
    void aStarLeavesOutThePackagesBelowToo() throws MojoExecutionException {
        goal.excludes = List.of("shop.bank.*");

        goal.execute();

        assertThat(goal.outputDirectory.list()).containsExactly(SHOP);
    }

    @Test
    void aPatternMatchesTheWholeName() throws MojoExecutionException {
        // A dot is only a dot, and a part of a name is not enough.
        goal.excludes = List.of("Order", "shop.Ord", "shop?bank", "shop.b", "shop.bank.Mone.", "(");

        goal.execute();

        assertThat(goal.outputDirectory.list())
                .containsExactlyInAnyOrder(SHOP, BANK, CARD, OVERVIEW);
    }

    @Test
    void keepsTheDiagramsWhenEachTypeIsLeftOut() throws MojoExecutionException {
        goal.execute();
        goal.excludes = List.of("*");

        goal.execute();

        assertThat(goal.outputDirectory.list()).hasSize(4);
        CheckMojo check = new CheckMojo();
        check.classesDirectory = goal.classesDirectory;
        check.outputDirectory = goal.outputDirectory;
        check.excludes = goal.excludes;
        assertThatThrownBy(check::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("no classes to draw");
    }

    @Test
    void showsOnlyThePackagesThatAreIncluded() throws IOException, MojoExecutionException {
        goal.includes = List.of("shop", " shop.bank ");

        goal.execute();

        assertThat(goal.outputDirectory.list()).containsExactlyInAnyOrder(SHOP, BANK, OVERVIEW);
        assertThat(read(SHOP)).contains(ORDER, "class Shape.Circle");
        assertThat(read(OVERVIEW)).contains("p1 --> p2").doesNotContain("card");
    }

    @Test
    void aStarIncludesThePackagesBelowToo() throws MojoExecutionException {
        goal.includes = List.of("shop.bank.*");

        goal.execute();

        assertThat(goal.outputDirectory.list()).containsExactlyInAnyOrder(BANK, CARD, OVERVIEW);
    }

    @Test
    void includesATypeWithTheTypesInsideIt() throws IOException, MojoExecutionException {
        goal.includes = List.of("shop.Shape");

        goal.execute();

        assertThat(goal.outputDirectory.list()).containsExactly(SHOP);
        assertThat(read(SHOP)).contains("Shape <|.. Shape.Circle").doesNotContain("Order");
    }

    @Test
    void anExcludeIsStrongerThanAnInclude() throws IOException, MojoExecutionException {
        goal.includes = List.of("shop", "shop.bank.*");
        goal.excludes = List.of("shop.bank.card", "*Error");

        goal.execute();

        assertThat(goal.outputDirectory.list()).containsExactlyInAnyOrder(SHOP, BANK, OVERVIEW);
        assertThat(read(SHOP)).contains(ORDER).doesNotContain("ShopError");
    }

    @Test
    void keepsTheDiagramsWhenNoTypeIsIncluded() throws MojoExecutionException {
        goal.execute();
        goal.includes = List.of("shpo");

        goal.execute();

        assertThat(goal.outputDirectory.list()).hasSize(4);
    }

    /** Reads a file that the goal made. */
    private String read(String name) throws IOException {
        return Files.readString(goal.outputDirectory.toPath().resolve(name));
    }
}
