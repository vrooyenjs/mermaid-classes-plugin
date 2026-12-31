package io.github.vrooyenjs.diagram.doc;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** The address of a type or a member in the page to browse the classes. */
public final class TypeLink {

    /** Not used: this class has only static methods. */
    private TypeLink() {}

    /**
     * Makes the address.
     *
     * @param name the full name of the type
     * @return for example {@code #shop.Order}
     */
    public static String to(String name) {
        return "#" + encode(name);
    }

    /**
     * Makes the address of a member.
     *
     * @param name the full name of its type
     * @param member its name, with the types of the parameters for a method
     * @return for example {@code #shop.Order:total}
     */
    static String to(String name, String member) {
        return to(name) + ":" + encode(member);
    }

    /**
     * Writes a name so that an address can have it.
     *
     * @param name the name
     * @return for example {@code find%28%29} for {@code find()}
     */
    private static String encode(String name) {
        return URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
