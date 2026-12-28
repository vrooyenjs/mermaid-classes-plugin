package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Attributes;
import java.lang.classfile.ClassModel;
import java.lang.classfile.attribute.InnerClassInfo;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Knows which nested types a diagram shows. Each class has a home: itself, or a type around it. */
final class TypeHomes {

    /** What the compiler puts between the names of a class and its nested class. */
    private static final char NESTED = '$';

    /** The full name of each type that a diagram shows, by its binary name. */
    private final Map<String, String> shown = new HashMap<>();

    /**
     * Selects the nested types to show.
     *
     * @param models the classes of the project
     * @param nested which nested types to show
     */
    TypeHomes(Collection<ClassModel> models, NestedTypes nested) {
        Map<String, InnerClassInfo> members = new HashMap<>();
        Set<String> all = new HashSet<>();
        Set<String> variants = new HashSet<>();
        for (ClassModel model : models) {
            String name = binaryNameOf(model.thisClass().asSymbol());
            all.add(name);
            memberInfo(model).ifPresent(info -> members.put(name, info));
            addVariants(name, model, variants);
        }
        for (ClassModel model : models) {
            String name = binaryNameOf(model.thisClass().asSymbol());
            // A person can also write a "$" in the name of a top-level class.
            if (!isNested(name) || !isInside(model) && !all.contains(around(name))) {
                shown.put(name, name);
            }
        }
        Set<String> topLevel = Set.copyOf(shown.keySet());
        for (String name : members.keySet()) {
            boolean selected =
                    nested == NestedTypes.ALL
                            || nested == NestedTypes.VARIANTS && variants.contains(name);
            if (selected) {
                fullNameOf(name, members, topLevel).ifPresent(full -> shown.put(name, full));
            }
        }
    }

    /**
     * Adds the types that a sealed type permits, and the sealed type.
     *
     * @param name the binary name of the type
     * @param model the type
     * @param variants gets the binary names
     */
    private static void addVariants(String name, ClassModel model, Set<String> variants) {
        // The compiler also seals an enum whose values have classes of their own.
        if (model.flags().has(AccessFlag.ENUM)) {
            return;
        }
        model.findAttribute(Attributes.permittedSubclasses())
                .ifPresent(attribute -> {
                    variants.add(name);
                    attribute
                            .permittedSubclasses()
                            .forEach(type -> variants.add(binaryNameOf(type.asSymbol())));
                });
    }

    /**
     * The full name of a nested class.
     *
     * @param name its binary name
     * @param members the nested classes that belong to a class
     * @param topLevel the binary names of the top-level classes
     * @return for example {@code shop.Shape.Circle}; empty for a class inside a method or inside a
     *     class with no name
     */
    private static Optional<String> fullNameOf(
            String name, Map<String, InnerClassInfo> members, Set<String> topLevel) {
        InnerClassInfo info = members.get(name);
        if (info == null) {
            return topLevel.contains(name) ? Optional.of(name) : Optional.empty();
        }
        String outer = binaryNameOf(info.outerClass().orElseThrow().asSymbol());
        String own = info.innerName().orElseThrow().stringValue();
        return fullNameOf(outer, members, topLevel).map(around -> around + "." + own);
    }

    /**
     * The name of a class as the class loader knows it.
     *
     * @param type the class
     * @return for example {@code java.util.Map$Entry}
     */
    static String binaryNameOf(ClassDesc type) {
        String descriptor = type.descriptorString();
        return descriptor.substring(1, descriptor.length() - 1).replace('/', '.');
    }

    /**
     * Finds the type that a diagram shows for a class.
     *
     * @param type the class
     * @return the full name, for example {@code shop.Shape.Circle}
     */
    String of(ClassDesc type) {
        String name = binaryNameOf(type);
        while (!shown.containsKey(name) && isNested(name)) {
            name = around(name);
        }
        return shown.getOrDefault(name, name);
    }

    /**
     * Whether a diagram shows a class itself, and not a type around it.
     *
     * @param type the class
     * @return true if it is its own home
     */
    boolean shows(ClassDesc type) {
        String name = binaryNameOf(type);
        return shown.containsKey(name) || !isNested(name);
    }

    /**
     * Whether two classes are in the same top-level class.
     *
     * @param first a class
     * @param second the other class
     * @return true if one is around the other, or the same class is around both
     */
    static boolean areTogether(ClassDesc first, ClassDesc second) {
        return outermost(binaryNameOf(first)).equals(outermost(binaryNameOf(second)));
    }

    /**
     * Finds the top-level class.
     *
     * @param name the binary name of a class
     * @return the binary name of the class around all others
     */
    private static String outermost(String name) {
        String outer = name;
        while (isNested(outer)) {
            outer = around(outer);
        }
        return outer;
    }

    /**
     * What a class file says about a nested class that belongs to a class, and has a name.
     *
     * @param model the class
     * @return empty for a top-level class, and for one inside a method
     */
    private static Optional<InnerClassInfo> memberInfo(ClassModel model) {
        return ownInfo(model).filter(TypeHomes::belongsToClass);
    }

    /**
     * Whether a class is inside another one.
     *
     * @param model the class
     * @return true also for a class inside a method
     */
    private static boolean isInside(ClassModel model) {
        return ownInfo(model).isPresent();
    }

    /**
     * What a class file says about its own place in another class.
     *
     * @param model the class
     * @return empty for a top-level class
     */
    private static Optional<InnerClassInfo> ownInfo(ClassModel model) {
        return model.findAttribute(Attributes.innerClasses()).stream()
                .flatMap(attribute -> attribute.classes().stream())
                .filter(info -> info.innerClass().equals(model.thisClass()))
                .findFirst();
    }

    /**
     * Whether a nested class belongs to a class.
     *
     * @param info what the class file says about it
     * @return true if it has a name and a class around it
     */
    private static boolean belongsToClass(InnerClassInfo info) {
        return info.outerClass().isPresent()
                && info.innerName().isPresent()
                && !info.has(AccessFlag.SYNTHETIC);
    }

    /**
     * Whether a name is that of a nested class. A class can also have {@code $} as its first
     * letter.
     *
     * @param name the binary name
     * @return true if there is a class around it
     */
    private static boolean isNested(String name) {
        return name.lastIndexOf(NESTED) > name.lastIndexOf('.') + 1;
    }

    /**
     * The class around a nested class.
     *
     * @param name the binary name of the nested class
     * @return the binary name of the class around it
     */
    private static String around(String name) {
        return name.substring(0, name.lastIndexOf(NESTED));
    }
}
