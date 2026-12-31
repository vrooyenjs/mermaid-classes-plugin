package io.github.vrooyenjs.diagram.doc;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** The address of a type in the page to browse the classes. */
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
        return "#" + URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
