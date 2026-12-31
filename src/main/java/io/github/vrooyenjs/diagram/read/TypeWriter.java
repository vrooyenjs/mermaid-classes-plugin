package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Signature;
import java.lang.constant.ClassDesc;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Writes the type of a field or a method for a reader, without its package. */
final class TypeWriter {

    /** The types that a diagram shows. */
    private final TypeHomes homes;

    /**
     * Makes a writer.
     *
     * @param homes the types that a diagram shows
     */
    TypeWriter(TypeHomes homes) {
        this.homes = homes;
    }

    /**
     * Writes a type as one text.
     *
     * @param signature the type
     * @return for example {@code Map<String, Order[]>}
     */
    String textOf(Signature signature) {
        return partsOf(signature).stream().map(NamePart::text).collect(Collectors.joining());
    }

    /**
     * Writes a type in parts, so that each class in it can be a link.
     *
     * @param signature the type
     * @return the parts
     */
    List<NamePart> partsOf(Signature signature) {
        List<NamePart> parts = new ArrayList<>();
        add(signature, parts);
        return parts;
    }

    /**
     * Adds a type.
     *
     * @param signature the type
     * @param parts gets the parts
     */
    private void add(Signature signature, List<NamePart> parts) {
        switch (signature) {
            case Signature.BaseTypeSig base ->
                    add(
                            ClassDesc.ofDescriptor(String.valueOf(base.baseType())).displayName(),
                            parts);
            case Signature.TypeVarSig variable -> add(variable.identifier(), parts);
            case Signature.ArrayTypeSig array -> {
                add(array.componentSignature(), parts);
                add("[]", parts);
            }
            case Signature.ClassTypeSig named -> {
                ClassDesc type = named.classDesc();
                parts.add(new NamePart(simpleNameOf(type), homes.of(type)));
                String before = "<";
                for (Signature.TypeArg argument : named.typeArgs()) {
                    add(before, parts);
                    add(argument, parts);
                    before = ", ";
                }
                if (!named.typeArgs().isEmpty()) {
                    add(">", parts);
                }
            }
        }
    }

    /**
     * Adds a type argument, for example {@code ? extends Order}.
     *
     * @param argument the type argument
     * @param parts gets the parts
     */
    private void add(Signature.TypeArg argument, List<NamePart> parts) {
        switch (argument) {
            case Signature.TypeArg.Unbounded _ -> add("?", parts);
            case Signature.TypeArg.Bounded bounded -> {
                switch (bounded.wildcardIndicator()) {
                    case NONE -> {
                        // A type without a wildcard has no word in front of it.
                    }
                    case EXTENDS -> add("? extends ", parts);
                    case SUPER -> add("? super ", parts);
                }
                add(bounded.boundType(), parts);
            }
        }
    }

    /**
     * Adds a text that is not a class.
     *
     * @param text the text
     * @param parts gets the part
     */
    private static void add(String text, List<NamePart> parts) {
        parts.add(new NamePart(text, ""));
    }

    /**
     * The name of a class without its package and the classes around it.
     *
     * @param type the class
     * @return for example {@code Entry} for {@code java.util.Map.Entry}
     */
    private String simpleNameOf(ClassDesc type) {
        if (homes.shows(type)) {
            String name = homes.of(type);
            return name.substring(name.lastIndexOf('.') + 1);
        }
        String name = type.displayName();
        return name.substring(name.lastIndexOf('$') + 1);
    }
}
