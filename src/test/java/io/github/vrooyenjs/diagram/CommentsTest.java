package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Covers the Javadoc comments on the page to browse the classes. */
class CommentsTest {

    /** The source file of the type with the comments. */
    private static final String ORDER = "shop/Order.java";

    @TempDir private Path folder;

    /** The source files to compile. */
    private Sources sources;

    /** The goal, set as Maven does. */
    private final BrowseMojo goal = new BrowseMojo();

    /** Sets the folders, and adds types to link to. */
    @BeforeEach
    void setUp() throws IOException {
        sources = new Sources(folder.resolve("src"));
        goal.classesDirectory = folder.resolve("classes").toFile();
        goal.browserDirectory = folder.resolve("page").toFile();
        goal.sourceRoots =
                List.of(folder.resolve("src").toString(), folder.resolve("none").toString());
        sources.add(
                "bank/Money.java",
                "package bank; public class Money { public static class Cent {} }");
        sources.add("bank/card/Card.java", "package bank.card; public class Card {}");
        sources.add("shop/Item.java", "package shop; class Item {}");
        sources.add("shop/package-info.java", "/** Not a type. */ package shop;");
    }

    @Test
    void linksATypeAsTheCompilerFindsIt() throws IOException, MojoExecutionException {
        assertThat(
                        docOf(
                                "{@link Item} {@link Money} {@link Card#pay(int) a <b>card</b>}"
                                        + " {@linkplain Money.Cent} {@link bank.Money}"
                                        + " {@link Line} {@link String} {@link #total} {@link Order}"))
                .isEqualTo(
                        "<a href='#shop.Item'><code>Item</code></a>"
                                + " <a href='#bank.Money'><code>Money</code></a>"
                                + " <a href='#bank.card.Card'><code>a <b>card</b></code></a>"
                                + " <a href='#bank.Money'>Money.Cent</a>"
                                + " <a href='#bank.Money'><code>bank.Money</code></a>"
                                + " <code>Line</code> <code>String</code>"
                                + " <a href='#shop.Order:total'><code>total</code></a>"
                                + " <code>Order</code>");
    }

    @Test
    void linksAMember() throws IOException, MojoExecutionException {
        sources.add(
                "shop/Shop.java",
                "package shop; import java.util.*; public class Shop<T> { int size;"
                        + " public void size() {} public void add(String a) {}"
                        + " public void add(List<Map<String, T>> a, int... b) {}"
                        + " public void only(T a) {} private void hidden() {}"
                        + " static class Inner { int size; } }");

        assertThat(
                        docOf(
                                "{@link Shop#size} {@link Shop#size()} {@link Shop#add}"
                                        + " {@link Shop#add(java.lang.String name)}"
                                        + " {@link Shop#add(List, int...) more}"
                                        + " {@link Shop#only(Object)} {@link Shop#hidden()}"
                                        + " {@link Shop#add(int)} {@link Shop.Inner#size}"
                                        + " {@link #none}"))
                .isEqualTo(
                        "<a href='#shop.Shop:size'><code>Shop.size</code></a>"
                                + " <a href='#shop.Shop:size%28%29'><code>Shop.size()</code></a>"
                                + " <a href='#shop.Shop:add%28List%3CMap%3CString%2C%20T%3E%3E%2C%20int%5B%5D%29'>"
                                + "<code>Shop.add</code></a>"
                                + " <a href='#shop.Shop:add%28String%29'>"
                                + "<code>Shop.add(java.lang.String name)</code></a>"
                                + " <a href='#shop.Shop:add%28List%3CMap%3CString%2C%20T%3E%3E%2C%20int%5B%5D%29'>"
                                + "<code>more</code></a>"
                                + " <a href='#shop.Shop:only%28T%29'><code>Shop.only(Object)</code></a>"
                                + " <a href='#shop.Shop'><code>Shop.hidden()</code></a>"
                                + " <a href='#shop.Shop'><code>Shop.add(int)</code></a>"
                                + " <a href='#shop.Shop'><code>Shop.Inner.size</code></a>"
                                + " <code>none</code>");
    }

    @Test
    void keepsOnlySafeHtml() throws IOException, MojoExecutionException {
        assertThat(
                        docOf(
                                "<p onclick='x()'>A &lt; B <script>x()</script><img src='x'"
                                        + " onerror='x()'><A HREF='https://a.example/?b=1'>web</A>"
                                        + " <a href='javascript:x()'>no</a> <a name='x'>none</a>"
                                        + " {@code <i>} {@literal <u>}<!-- gone --></div>"))
                .isEqualTo(
                        "<p>A &lt; B x()<a href='https://a.example/?b=1'>web</a>"
                                + " <a>no</a> <a>none</a>"
                                + " <code>&lt;i&gt;</code> &lt;u&gt;");
    }

    @Test
    void writesTheOtherTagsInAText() throws IOException, MojoExecutionException {
        assertThat(
                        docOf(
                                "{@summary One.} {@index two} {@systemProperty a.b} {@value #MAX}"
                                        + " {@snippet :\n int a = 1 < 2; } {@snippet file=a.txt}"
                                        + " {@other x}{@inheritDoc}"))
                .startsWith(
                        "One. two <code>a.b</code>"
                                + " <a href='#shop.Order:MAX'><code>MAX</code></a> <pre><code>")
                .contains("int a = 1 &lt; 2;")
                .doesNotContain("other", "inheritDoc", "a.txt");
    }

    @Test
    void givesEachTagAtTheEndATitle() throws IOException, MojoExecutionException {
        assertThat(
                        docOf(
                                "Text.\n@see Item an item\n@see \"A book\"\n@author Me\n@since 2\n"
                                        + "@param <T> what\n@deprecated Use {@link Item}.\n"))
                .isEqualTo(
                        "<p><strong>Deprecated.</strong> Use"
                                + " <a href='#shop.Item'><code>Item</code></a>.</p>Text."
                                + "<dl><dt>Parameters</dt><dd><code>&lt;T&gt;</code> what</dd>"
                                + "<dt>Since</dt><dd>2</dd>"
                                + "<dt>See also</dt>"
                                + "<dd><a href='#shop.Item'><code>an item</code></a></dd>"
                                + "<dd>\\\"A book\\\"</dd></dl>");
    }

    @Test
    void findsEachMember() throws IOException, MojoExecutionException {
        goal.usualMethods = List.of("all");
        sources.add(
                ORDER,
                """
                package shop;
                import java.util.*;
                public class Order {
                    /** The total. */
                    int total;
                    { /** No member. */ int inside = 1; }
                    /** Makes it. */
                    public Order() {}
                    /**
                     * Finds one.
                     * @param all where
                     * @return it
                     * @throws IllegalStateException if none
                     */
                    public Item find(Map.Entry<String, ? extends java.util.List<?>>[] all) {
                        /** No type. */
                        class Local {}
                        return null;
                    }
                    /** By name. */
                    public Item find(String... names) { return null; }
                    /** {@return the size} */
                    public int size(Set<? super Item> of) { return 0; }
                }
                """);

        assertThat(classes())
                .contains("\"type\": [\"int\"], \"doc\": \"The total.\"")
                .contains("\"name\": \"Order\", \"access\": \"public\", \"parameters\": []")
                .contains("\"doc\": \"Makes it.\"")
                .contains(
                        "\"doc\": \"Finds one.<dl><dt>Parameters</dt><dd><code>all</code> where</dd>"
                                + "<dt>Returns</dt><dd>it</dd><dt>Throws</dt>"
                                + "<dd><code>IllegalStateException</code> if none</dd></dl>\"")
                .contains("\"parameters\": [[\"String\", \"[]\"]]")
                .contains("\"doc\": \"By name.\"")
                .contains("\"doc\": \"Returns the size.\"")
                .doesNotContain("No member", "No type");
    }

    @Test
    void givesTheFieldsOfARecordTheirParameters() throws IOException, MojoExecutionException {
        sources.add(
                ORDER,
                "package shop; /** One. @see Item\n * @param total the cost\n * @param <T> any */"
                        + " record Order<T>(int total) {}");

        assertThat(classes())
                .contains("\"type\": [\"int\"], \"doc\": \"the cost\"")
                .contains("<code>&lt;T&gt;</code> any")
                .doesNotContain("<code>total</code>");
    }

    @Test
    void findsTheConstructorAndTheValuesOfAnEnum() throws IOException, MojoExecutionException {
        goal.methods = List.of("all");
        goal.usualMethods = List.of("constructors");
        sources.add(
                ORDER,
                "package shop; enum Order { /** Large. */ BIG(1); /** Makes it. */ Order(int a) {} }");

        assertThat(classes()).contains("\"doc\": \"Large.\"", "\"doc\": \"Makes it.\"");
    }

    @Test
    void readsMarkdown() throws IOException, MojoExecutionException {
        sources.add(
                ORDER,
                "package shop;\n/// Has `a < b`.\n///\n/// See {@link Item}.\nclass Order {}");

        assertThat(classes())
                .contains("Has <code>a &lt; b</code>.<p>See <a href=\\\"#shop.Item\\\">");
    }

    @Test
    void usesTheEncodingOfTheProject() throws IOException, MojoExecutionException {
        sources.compile(goal.classesDirectory.toPath());
        Files.write(
                folder.resolve("src/shop/Item.java"),
                "package shop; /** Caf\u00e9 */ class Item {}"
                        .getBytes(StandardCharsets.ISO_8859_1));
        goal.encoding = "ISO-8859-1";
        goal.execute();

        assertThat(goal.browserDirectory.toPath().resolve("classes.js"))
                .content()
                .contains("\"doc\": \"Caf\\u00e9\"");
        goal.encoding = "no such";
        assertThatThrownBy(goal::execute)
                .isInstanceOf(MojoExecutionException.class)
                .hasMessage("Java does not know the encoding no such.");
    }

    /** Gives the page the comment of a class, with single quotes in place of escaped ones. */
    private String docOf(String comment) throws IOException, MojoExecutionException {
        sources.add(
                ORDER,
                "package shop; import bank.Money; import bank.card.*; import static java.lang.Math.*;"
                        + "\n/** "
                        + comment
                        + " */ class Order<T> { int total; static final int MAX = 1; }");
        String all = classes();
        String start = "\"id\": \"shop.Order\", \"kind\": \"\", \"doc\": \"";
        int from = all.indexOf(start) + start.length();
        return all.substring(from, all.indexOf("\",\n\"fields\"", from))
                .replaceAll("=\\\\\"([^\"]*)\\\\\"", "='$1'");
    }

    /** Compiles the sources, runs the goal and reads the classes of the page. */
    private String classes() throws IOException, MojoExecutionException {
        sources.compile(goal.classesDirectory.toPath());
        goal.execute();
        return Files.readString(goal.browserDirectory.toPath().resolve("classes.js"));
    }
}
