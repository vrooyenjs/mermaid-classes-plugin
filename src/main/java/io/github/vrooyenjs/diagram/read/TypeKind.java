package io.github.vrooyenjs.diagram.read;

/** The kind of a type, with the mark that a diagram shows for it. */
public enum TypeKind {

    /** A class that can have objects. */
    CLASS(""),

    /** A class that needs a subclass. */
    ABSTRACT_CLASS("Abstract"),

    /** An interface. */
    INTERFACE("Interface"),

    /** An annotation. */
    ANNOTATION("Annotation"),

    /** An enum. */
    ENUM("Enumeration"),

    /** A record. */
    RECORD("Record");

    /** The word between the marks. */
    private final String word;

    /**
     * Makes a kind.
     *
     * @param mark the word that a diagram shows; empty for none
     */
    TypeKind(String mark) {
        this.word = mark;
    }

    /**
     * The word that a diagram shows.
     *
     * @return the word; empty for a normal class
     */
    public String mark() {
        return word;
    }
}
