package io.github.vrooyenjs.diagram.write;

import java.util.regex.Pattern;

/** Writes names so that Mermaid and Markdown show them as they are. */
final class Names {

    /** A name that Mermaid never reads as a word of its own, or as Markdown. */
    private static final Pattern PLAIN =
            Pattern.compile("[A-Z][A-Za-z0-9]*(\\.[A-Z][A-Za-z0-9]*)*");

    /** The characters, besides letters and digits, that a label can have. */
    private static final String SAFE = " .,?[]";

    /** The characters that mean something in Markdown, or start a formula on GitHub. */
    private static final Pattern SPECIAL = Pattern.compile("[\\\\`*_{}\\[\\]<>#|~$]");

    /** Not used: this class has only static methods. */
    private Names() {}

    /**
     * Whether a type can have its own name in a diagram.
     *
     * @param name the name
     * @return false for a name such as {@code note}, {@code _a_} or {@code $Foo}
     */
    static boolean isPlain(String name) {
        return PLAIN.matcher(name).matches();
    }

    /**
     * Writes a text for a label of Mermaid. An unsafe character becomes its number.
     *
     * @param text the text
     * @return for example {@code #95;a} for {@code _a}, and {@code List&lt;A&gt;} for a type
     */
    static String label(String text) {
        StringBuilder label = new StringBuilder();
        text.codePoints()
                .forEach(point -> {
                    if (Character.isLetterOrDigit(point) || SAFE.indexOf(point) >= 0) {
                        label.appendCodePoint(point);
                    } else {
                        label.append(escape(point));
                    }
                });
        return label.toString();
    }

    /**
     * Writes a character that Mermaid can read as something else.
     *
     * @param point the character
     * @return its name for the two that each generic type has, and its number for any other one
     */
    private static String escape(int point) {
        return switch (point) {
            case '<' -> "&lt;";
            case '>' -> "&gt;";
            default -> "#" + point + ";";
        };
    }

    /**
     * Writes a text for a heading or a link of Markdown.
     *
     * @param text the text
     * @return for example {@code \_a} for {@code _a}
     */
    static String markdown(String text) {
        return SPECIAL.matcher(text).replaceAll("\\\\$0");
    }
}
