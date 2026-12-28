package io.github.vrooyenjs.diagram.read;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Patterns for the names of types, such as {@code shop.internal.*}. */
public final class TypePatterns {

    /** The patterns, as regular expressions. */
    private final List<Pattern> patterns;

    /**
     * Reads the patterns.
     *
     * @param texts the patterns, where {@code *} stands for any characters, also dots; empty ones
     *     do not count
     */
    public TypePatterns(List<String> texts) {
        patterns =
                texts.stream()
                        .filter(text -> text != null && !text.isBlank())
                        .map(TypePatterns::compile)
                        .toList();
    }

    /**
     * Whether a pattern matches a type, a type around it, or its package.
     *
     * @param packageName the package; empty for the package with no name
     * @param fullName the type, with its package
     * @return true if one pattern matches one of the names
     */
    boolean match(String packageName, String fullName) {
        if (matches(packageName)) {
            return true;
        }
        String name = fullName;
        while (name.length() > packageName.length()) {
            if (matches(name)) {
                return true;
            }
            name = name.substring(0, Math.max(0, name.lastIndexOf('.')));
        }
        return false;
    }

    /**
     * Whether a pattern matches a name.
     *
     * @param name the name
     * @return true if one matches all of it; never for an empty name
     */
    private boolean matches(String name) {
        return !name.isEmpty()
                && patterns.stream().anyMatch(pattern -> pattern.matcher(name).matches());
    }

    /**
     * Makes a regular expression.
     *
     * @param text the pattern
     * @return the expression
     */
    private static Pattern compile(String text) {
        return Pattern.compile(
                Stream.of(text.strip().split("\\*", -1))
                        .map(Pattern::quote)
                        .collect(Collectors.joining(".*")));
    }
}
