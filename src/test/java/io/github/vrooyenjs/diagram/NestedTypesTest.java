package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Covers the types inside other types, on source code that each test compiles. */
class NestedTypesTest {

    /** The word that shows each nested type. */
    private static final String ALL = "all";

    @TempDir private Path folder;

    /** The source files to compile. */
    private Sources sources;

    /** The goal, set as Maven does. */
    private final GenerateMojo goal = new GenerateMojo();

    /** Sets the folders, and shows each relation. */
    @BeforeEach
    void setUp() {
        sources = new Sources(folder.resolve("src"));
        goal.classesDirectory = folder.resolve("classes").toFile();
        goal.outputDirectory = folder.resolve("docs").toFile();
        goal.relations = List.of(ALL);
    }

    @Test
    void showsTheVariantsOfASealedTypeAtEachLevel() throws IOException, MojoExecutionException {
        source(
                "Event",
                """
                sealed interface Event {
                    record Start(Clock clock) implements Event { void go() {} }
                    sealed interface End extends Event {
                        record Won() implements End {}
                        final class Lost implements End { Won other; }
                    }
                }
                """);
        source("Clock", "class Clock { Event.Start start; }");

        assertThat(diagram())
                .isEqualTo(
                        """
                            class Clock
                            class Event <<Interface>>
                            class Event.End <<Interface>>
                            class Event.End.Lost
                            class Event.End.Won <<Record>>
                            class Event.Start <<Record>>
                            Clock --> Event.Start
                            Event <|-- Event.End
                            Event.End <|.. Event.End.Lost
                            Event.End.Lost --> Event.End.Won
                            Event.End <|.. Event.End.Won
                            Event <|.. Event.Start
                            Event.Start --> Clock
                        """);
    }

    @Test
    void showsASealedTypeInsideAClassWithItsVariants() throws IOException, MojoExecutionException {
        source(
                "Parser",
                """
                class Parser {
                    sealed interface Token {}
                    record Word() implements Token {}
                    static class Helper {}
                    enum Mode { FAST { } }
                }
                """);

        assertThat(diagram())
                .isEqualTo(
                        """
                            class Parser
                            class Parser.Token <<Interface>>
                            class Parser.Word <<Record>>
                            Parser.Token <|.. Parser.Word
                        """);
    }

    @Test
    void anotherNestedTypeCountsAsTheTypeAroundIt() throws IOException, MojoExecutionException {
        source("Order", "class Order { static class Line { Item item; } }");
        source("Item", "class Item {}");
        source("Cart", "class Cart { Order.Line line; }");

        assertThat(diagram())
                .isEqualTo(
                        """
                            class Cart
                            class Item
                            class Order
                            Cart --> Order
                            Order ..> Item
                        """);
    }

    @Test
    void aUseOfTheTypeAroundAVariantStillCounts() throws IOException, MojoExecutionException {
        source("Shape", "sealed interface Shape { record Circle() implements Shape {} }");
        source(
                "Both",
                "class Both { Shape.Circle c; boolean m(Object o) { return o instanceof Shape; } }");
        source("One", "class One { Shape.Circle c; }");

        assertThat(diagram())
                .contains("    Both --> Shape.Circle\n    Both ..> Shape\n")
                .contains("    One --> Shape.Circle\n")
                .doesNotContain("One ..>");
    }

    @Test
    void aHiddenParentIsNotShownAsTheTypeAroundIt() throws IOException, MojoExecutionException {
        source("Tools", "class Tools { static class Base {} interface Part {} }");
        source("Saw", "class Saw extends Tools.Base implements Tools.Part {}");

        assertThat(diagram()).contains("    Saw ..> Tools\n").doesNotContain("<|");

        goal.nestedTypes = ALL;
        assertThat(diagram())
                .contains("    Tools.Base <|-- Saw\n", "    Tools.Part <|.. Saw\n")
                .doesNotContain("Saw ..> Tools\n");
    }

    @Test
    void allShowsEachNestedTypeThatBelongsToAClass() throws IOException, MojoExecutionException {
        goal.nestedTypes = " All ";
        source(
                "Outer",
                """
                class Outer {
                    static class Unused {}
                    static class Built { Inner[] many; }
                    class Inner { private enum Deep { ONE } }
                    Built built = new Built();
                    void run() {
                        class Local { class InLocal {} }
                        new Object() { class InAnonymous {} };
                    }
                }
                """);

        assertThat(diagram())
                .isEqualTo(
                        """
                            class Outer
                            class Outer.Built
                            class Outer.Inner
                            class Outer.Inner.Deep <<Enumeration>>
                            class Outer.Unused
                            Outer *-- Outer.Built
                            Outer.Built o-- "*" Outer.Inner
                            Outer.Inner ..> Outer
                        """);
    }

    @Test
    void findsEachUseBetweenTypesInsideOneType() throws IOException, MojoExecutionException {
        goal.nestedTypes = ALL;
        source(
                "O",
                """
                class O {
                    static class T extends RuntimeException { static void go() {} }
                    static class Call { void m() { T.go(); } }
                    static class Cast { Object m(Object o) { return (T) o; } }
                    static class Is { boolean m(Object o) { return o instanceof T; } }
                    static class Catch { void m() { try { hashCode(); } catch (T e) { } } }
                    static class Throws { void m() throws T {} }
                    static class Literal { Object m() { return T.class; } }
                    static class Array { Object m() { return new T[1]; } }
                    static class Grid { Object m() { return new T[1][1]; } }
                    static class Match { int m(Object o) { return switch (o) { case T t -> 1; default -> 2; }; } }
                    static class Apart {}
                }
                """);

        assertThat(diagram().lines().filter(line -> line.contains("..>")).map(String::strip))
                .containsExactly(
                        "O.Array ..> O.T",
                        "O.Call ..> O.T",
                        "O.Cast ..> O.T",
                        "O.Catch ..> O.T",
                        "O.Grid ..> O.T",
                        "O.Is ..> O.T",
                        "O.Literal ..> O.T",
                        "O.Match ..> O.T",
                        "O.Throws ..> O.T");
    }

    @Test
    void noneShowsNoNestedType() throws IOException, MojoExecutionException {
        goal.nestedTypes = "none";
        source(
                "Shape",
                "sealed interface Shape { record Circle(Point middle) implements Shape {} }");
        source("Point", "class Point {}");

        assertThat(diagram())
                .isEqualTo(
                        """
                            class Point
                            class Shape <<Interface>>
                            Shape ..> Point
                        """);
    }

    @Test
    void aFocusCanStartFromAVariant() throws IOException, MojoExecutionException {
        source("Shape", "sealed interface Shape { record Circle() implements Shape {} }");
        goal.usualMethods = List.of("constructors");
        goal.methods = List.of(ALL);
        goal.focus = List.of("shop.Shape.Circle");

        assertThat(diagram())
                .contains("class Shape.Circle <<Record>> {\n        +Circle()\n    }\n");
        assertThat(goal.outputDirectory.toPath().resolve("focus-shop.Shape.Circle.md"))
                .content()
                .contains("# Around shop.Shape.Circle\n", "    Shape <|.. Shape.Circle\n");
    }

    @Test
    void refusesAWordThatIsWrong() {
        goal.nestedTypes = "some";

        assertThatThrownBy(goal::execute)
                .hasMessage("nestedTypes has the word \"some\". Use none, variants or all.");
    }

    /** Adds a type of the package {@code shop}. */
    private void source(String name, String code) throws IOException {
        sources.add("shop/" + name + ".java", "package shop; " + code);
    }

    /** Compiles the source files, runs the goal and reads the lines of the diagram. */
    private String diagram() throws IOException, MojoExecutionException {
        sources.compile(goal.classesDirectory.toPath());
        goal.execute();
        String text = Files.readString(goal.outputDirectory.toPath().resolve("shop.md"));
        String start = "classDiagram\n";
        return text.substring(text.indexOf(start) + start.length(), text.lastIndexOf("```"));
    }
}
