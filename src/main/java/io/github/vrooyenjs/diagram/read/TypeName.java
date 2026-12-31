package io.github.vrooyenjs.diagram.read;

import java.util.List;
import java.util.stream.Collectors;

/**
 * The name of a type for a reader, without its package.
 *
 * @param parts the parts, so that each class in it can be a link; empty for no type
 */
public record TypeName(List<NamePart> parts) {

    /** Keeps a copy of the list. */
    public TypeName {
        parts = List.copyOf(parts);
    }

    /**
     * The name as one text.
     *
     * @return for example {@code Map<String, Order[]>}
     */
    public String text() {
        return parts.stream().map(NamePart::text).collect(Collectors.joining());
    }
}
