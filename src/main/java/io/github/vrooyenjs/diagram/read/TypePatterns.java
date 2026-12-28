package io.github.vrooyenjs.diagram.read;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The types to show, by patterns for their names, such as {@code shop.internal.*}. */
public final class TypePatterns {

    /** The patterns for the types to show; empty to show each type. */
    private final List<Pattern> includes;

    /** The patterns for the types to leave out. */
    private final List<Pattern> excludes;

    /**
     * Reads the patterns. In a pattern, {@code *} stands for any characters, also dots. An empty
     * one does not count.
     *
     * @param includes the types to show; null or no patterns for each type
     * @param excludes the types to leave out, also if they are in the other list; can be null
     */
    public TypePatterns(List<String> includes, List<String> excludes) {
        this.includes = compile(includes);
        this.excludes = compile(excludes);
    }

    /**
     * Whether the diagrams leave a type out.
     *
     * @param packageName the package; empty for the package with no name
     * @param fullName the type, with its package
     * @return true if it is excluded, or if there are includes and it is not one of them
     */
    boolean leaveOut(String packageName, String fullName) {
        return match(excludes, packageName, fullName)
                || !includes.isEmpty() && !match(includes, packageName, fullName);
    }

    /**
     * Whether a pattern matches a type, a type around it, or its package.
     *
     * @param patterns the patterns
     * @param packageName the package; empty for the package with no name
     * @param fullName the type, with its package
     * @return true if one pattern matches one of the names
     */
    private static boolean match(List<Pattern> patterns, String packageName, String fullName) {
        if (matches(patterns, packageName)) {
            return true;
        }
        String name = fullName;
        while (name.length() > packageName.length()) {
            if (matches(patterns, name)) {
                return true;
            }
            name = name.substring(0, Math.max(0, name.lastIndexOf('.')));
        }
        return false;
    }

    /**
     * Whether a pattern matches a name.
     *
     * @param patterns the patterns
     * @param name the name
     * @return true if one matches all of it; never for an empty name
     */
    private static boolean matches(List<Pattern> patterns, String name) {
        return !name.isEmpty()
                && patterns.stream().anyMatch(pattern -> pattern.matcher(name).matches());
    }

    /**
     * Makes regular expressions.
     *
     * @param texts the patterns; null for none
     * @return the expressions, without the empty patterns
     */
    private static List<Pattern> compile(List<String> texts) {
        if (texts == null) {
            return List.of();
        }
        return texts.stream()
                .filter(text -> text != null && !text.isBlank())
                .map(TypePatterns::compile)
                .toList();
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
