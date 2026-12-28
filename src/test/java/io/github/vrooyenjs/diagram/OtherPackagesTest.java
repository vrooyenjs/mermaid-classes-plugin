package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.logging.SystemStreamLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Covers the parents and the field types that a diagram shows from other packages. */
class OtherPackagesTest {

    /** The file of the package under test. */
    private static final String FILE = "org.shop.md";

    /** The source file of the type that most cases have. */
    private static final String ORDER = "org/shop/Order.java";

    /** The start of the part with the links. */
    private static final String LINKS = "## Types from other packages";

    /** A setting that selects each value. */
    private static final List<String> ALL = List.of("all");

    @TempDir private Path folder;

    /** The warnings that the goal logs. */
    private final List<String> warnings = new ArrayList<>();

    /** The source files to compile. */
    private Sources sources;

    /** The goal, set as Maven does. */
    private final GenerateMojo goal = new GenerateMojo();

    /** Adds two packages to use. */
    @BeforeEach
    void setUp() throws IOException {
        sources = new Sources(folder.resolve("src"));
        goal.classesDirectory = folder.resolve("classes").toFile();
        goal.outputDirectory = folder.resolve("docs").toFile();
        goal.setLog(
                new SystemStreamLog() {
                    @Override
                    public void warn(CharSequence content) {
                        warnings.add(content.toString());
                    }
                });
        source("org/base/Thing.java", "package org.base; public abstract class Thing {}");
        source(
                "org/base/Named.java",
                "package org.base; public interface Named { Thing thing(); }");
        source(
                "org/bank/Money.java",
                "package org.bank; public class Money extends org.base.Thing"
                        + " { Cent cent; public void pay() {} }");
        source("org/bank/Cent.java", "package org.bank; public class Cent {}");
    }

    @Test
    void showsEachParentAndFieldTypeAsABoxWithALink() throws IOException, MojoExecutionException {
        source(
                ORDER,
                "package org.shop; class Order extends org.base.Thing implements org.base.Named {"
                        + " java.util.List<org.bank.Money> paid; org.bank.Money total;"
                        + " org.bank.Cent tip = new org.bank.Cent(); Item item;"
                        + " public org.base.Thing thing() { return null; } }");
        source("org/shop/Item.java", "package org.shop; class Item { org.bank.Money price; }");

        assertThat(shop())
                .contains(
                        """
                        # Package org.shop

                        ```mermaid
                        classDiagram
                            class Item
                            class Order {
                                +thing() Thing
                            }
                            class other1["bank.Cent"]
                            style other1 stroke:#999,stroke-dasharray:5
                            class other2["bank.Money"]
                            style other2 stroke:#999,stroke-dasharray:5
                            class other3["base.Named"] <<Interface>>
                            style other3 stroke:#999,stroke-dasharray:5
                            class other4["base.Thing"] <<Abstract>>
                            style other4 stroke:#999,stroke-dasharray:5
                            Item --> other2
                            other4 <|-- Order
                            other3 <|.. Order
                            Order *-- other1
                            Order o-- "*" other2
                            Order --> Item
                        ```

                        ## Types from other packages

                        - [org.bank](org.bank.md): `Cent`, `Money`
                        - [org.base](org.base.md): `Named`, `Thing`

                        ## Packages around it
                        """);
    }

    @Test
    void neverShowsAnotherUseOrTheUserOfAType() throws IOException, MojoExecutionException {
        source(
                ORDER,
                "package org.shop; class Order { void m(org.bank.Money money) {} String text; }");
        goal.relations = ALL;
        goal.focus = List.of("org.shop.Order");

        assertThat(shop()).doesNotContain("other", LINKS);
        assertThat(read("focus-org.shop.Order.md")).doesNotContain("other", LINKS);
        // The bank shows its own parent, and nothing of the shop.
        assertThat(read("org.bank.md")).contains("other1 <|-- Money").doesNotContain("Order");
        assertThat(read("org.base.md")).doesNotContain("other1", "Money");
    }

    @Test
    void aDependencyOnATypeThatIsShownHasNoLine() throws IOException, MojoExecutionException {
        source(ORDER, "package org.shop; class Order { org.bank.Money total; }");
        source(
                "org/shop/Till.java",
                "package org.shop; class Till { void m(org.bank.Money money) {} }");
        goal.relations = ALL;

        assertThat(shop()).contains("Order --> other1").doesNotContain("Till ..>");
    }

    @Test
    void theRelationsSettingSelectsTheLines() throws IOException, MojoExecutionException {
        source(
                ORDER,
                "package org.shop; class Order extends org.base.Thing { org.bank.Money total; }");
        goal.relations = List.of("inheritance");

        assertThat(shop()).contains("[\"base.Thing\"]").doesNotContain("bank.Money");
        goal.relations = List.of("none");
        goal.execute();
        assertThat(read(FILE)).doesNotContain("other1", LINKS);
    }

    @Test
    void showsNoTypeThatIsLeftOutOrInALibrary() throws IOException, MojoExecutionException {
        source(ORDER, "package org.shop; class Order extends Thread { org.bank.Money total; }");
        goal.excludes = List.of("org.bank");

        assertThat(shop()).contains("class Order").doesNotContain("other1", LINKS);
    }

    @Test
    void aNestedTypeAndThePackageWithNoNameKeepTheirNames()
            throws IOException, MojoExecutionException {
        source(
                "org/base/Shape.java",
                "package org.base; public sealed interface Shape"
                        + " { record Dot() implements Shape {} }");
        source("Main.java", "class Main { org.base.Shape.Dot dot; note item; }");
        source("note.java", "class note {}");
        sources.compile(goal.classesDirectory.toPath());

        goal.execute();

        assertThat(read("(no name).md"))
                .contains(
                        "class type1[\"note\"]",
                        "class other1[\"org.base.Shape.Dot\"] <<Record>>",
                        "Main --> other1",
                        "- [org.base](org.base.md): `Shape.Dot`\n");
    }

    @Test
    void aFocusShowsAnotherPackageOnlyWithinItsLevels() throws IOException, MojoExecutionException {
        source("org/shop/A.java", "package org.shop; class A { B b; org.base.Named named; }");
        source("org/shop/B.java", "package org.shop; class B { org.bank.Money total; }");
        goal.focus = List.of("org.shop.A");
        String file = "focus-org.shop.A.md";
        sources.compile(goal.classesDirectory.toPath());

        goal.execute();
        assertThat(read(file))
                .contains("A --> B", "other1[\"base.Named\"]", "- [org.base](org.base.md): `Named`")
                .doesNotContain("Money");

        goal.levels = 2;
        goal.execute();
        assertThat(read(file)).contains("B --> other1", "other1[\"bank.Money\"]");
    }

    @Test
    void aLargePackageDrawsTheTypesWithLinesOnlyToOthersWithinTheLimit()
            throws IOException, MojoExecutionException {
        source("org/shop/A.java", "package org.shop; class A extends org.base.Thing {}");
        source("org/shop/B.java", "package org.shop; class B { org.bank.Money total; }");
        source("org/shop/C.java", "package org.shop; class C extends org.base.Thing {}");
        source("org/shop/D.java", "package org.shop; class D {}");
        goal.maxTypes = 2;

        assertThat(shop())
                .contains(
                        """
                        ## Types with a line only to other packages

                        ```mermaid
                        classDiagram
                            class B
                            class A
                            class other1["bank.Money"]
                            style other1 stroke:#999,stroke-dasharray:5
                            class other2["base.Thing"] <<Abstract>>
                            style other2 stroke:#999,stroke-dasharray:5
                            B --> other1
                            other2 <|-- A
                        ```

                        ```mermaid
                        classDiagram
                            class C
                            class other1["base.Thing"] <<Abstract>>
                            style other1 stroke:#999,stroke-dasharray:5
                            other1 <|-- C
                        ```

                        ## Types without a line

                        - `D`

                        ## Types from other packages
                        """);
        assertThat(warnings).isEmpty();
    }

    @Test
    void theLimitCountsOnlyTheTypesOfThePackage() throws IOException, MojoExecutionException {
        source(
                ORDER,
                "package org.shop; class Order extends org.base.Thing { org.bank.Money total; }");
        source("org/shop/Item.java", "package org.shop; class Item { Order order; }");
        goal.maxTypes = 2;

        assertThat(shop()).contains("# Package org.shop\n\n```mermaid\n", "class other2");
        assertThat(warnings).isEmpty();
    }

    /** Adds a source file. */
    private void source(String name, String code) throws IOException {
        sources.add(name, code);
    }

    /** Compiles the source files, runs the goal and reads the file of the package under test. */
    private String shop() throws IOException, MojoExecutionException {
        sources.compile(goal.classesDirectory.toPath());
        goal.execute();
        return read(FILE);
    }

    /** Reads a file that the goal made. */
    private String read(String name) throws IOException {
        return Files.readString(goal.outputDirectory.toPath().resolve(name));
    }
}
