package io.github.vrooyenjs.diagram.write;

import java.util.List;

/**
 * One file with diagrams.
 *
 * @param name the name of the file
 * @param text its text
 * @param warnings one sentence for each diagram that is too large
 */
public record DiagramFile(String name, String text, List<String> warnings) {

    /** Keeps a copy of the list. */
    public DiagramFile {
        warnings = List.copyOf(warnings);
    }
}
