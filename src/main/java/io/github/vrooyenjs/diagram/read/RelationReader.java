package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Attributes;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.FieldModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.Signature;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.reflect.AccessFlag;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.BaseStream;
import java.util.stream.Stream;

/** Finds how one compiled class is connected to other types. */
final class RelationReader {

    /** The count of a field that holds many objects. */
    private static final String MANY = "*";

    /** The count of a field that can be empty. */
    private static final String ONE_OR_NONE = "0..1";

    /** The class of Java that holds one object or none. */
    private static final String OPTIONAL = "java.util.Optional";

    /** The types that a diagram shows. */
    private final TypeHomes homes;

    /** The class itself. */
    private final ClassDesc self;

    /** The fields that the class fills with an object that it makes itself. */
    private final Set<String> made;

    /** The strongest relation of the fields to each type. */
    private final Map<String, Relation> fields = new HashMap<>();

    /**
     * Makes a reader for one class.
     *
     * @param model the class
     * @param homes the types that a diagram shows
     */
    private RelationReader(ClassModel model, TypeHomes homes) {
        this.homes = homes;
        self = model.thisClass().asSymbol();
        made = madeFields(model);
    }

    /**
     * Reads the relations. A type can be a parent and also the type of a field.
     *
     * @param model the class
     * @param homes the types that a diagram shows
     * @param names the types that the code of the class names
     * @return the relations, the strongest first, and then in the order of the names
     */
    static List<Relation> read(ClassModel model, TypeHomes homes, Set<String> names) {
        RelationReader reader = new RelationReader(model, homes);
        List<Relation> relations = new ArrayList<>();
        model.superclass()
                .ifPresent(parent ->
                        reader.addParent(parent.asSymbol(), RelationKind.INHERITANCE, relations));
        RelationKind toInterface =
                model.flags().has(AccessFlag.INTERFACE)
                        ? RelationKind.INHERITANCE
                        : RelationKind.REALIZATION;
        model.interfaces()
                .forEach(type -> reader.addParent(type.asSymbol(), toInterface, relations));
        model.fields().forEach(reader::addField);
        relations.addAll(reader.fields.values());

        Set<String> known = new HashSet<>();
        known.add(homes.of(reader.self));
        relations.forEach(relation -> known.add(relation.target()));
        // A sealed type names its children, and each child already has a line to it.
        model.findAttribute(Attributes.permittedSubclasses())
                .ifPresent(attribute ->
                        attribute
                                .permittedSubclasses()
                                .forEach(child -> known.add(homes.of(child.asSymbol()))));
        for (String name : names) {
            if (!known.contains(name)) {
                relations.add(new Relation(name, RelationKind.DEPENDENCY, ""));
            }
        }
        relations.sort(Comparator.comparing(Relation::kind).thenComparing(Relation::target));
        return relations;
    }

    /**
     * Adds the relation to a parent. A nested parent that no diagram shows is not a parent: its
     * place is taken by the type around it, which the class does not extend.
     *
     * @param type the parent
     * @param kind how the class is connected to it
     * @param relations gets the relation
     */
    private void addParent(ClassDesc type, RelationKind kind, List<Relation> relations) {
        if (homes.shows(type)) {
            relations.add(new Relation(homes.of(type), kind, ""));
        }
    }

    /**
     * Finds the fields that the class fills with {@code new}. The field gets its value right after
     * the constructor of the object ends.
     *
     * @param model the class
     * @return the names of the fields
     */
    private static Set<String> madeFields(ClassModel model) {
        Set<String> made = new HashSet<>();
        for (MethodModel method : model.methods()) {
            boolean afterNew = false;
            for (CodeElement element :
                    method.code().stream().flatMap(code -> code.elementStream()).toList()) {
                if (element instanceof Instruction instruction) {
                    if (afterNew
                            && instruction instanceof FieldInstruction field
                            && field.opcode() == Opcode.PUTFIELD
                            && field.owner().equals(model.thisClass())) {
                        made.add(field.name().stringValue());
                    }
                    afterNew =
                            instruction instanceof InvokeInstruction call
                                    && call.name().equalsString(ConstantDescs.INIT_NAME);
                }
            }
        }
        return made;
    }

    /**
     * Adds the types of a field.
     *
     * @param field the field
     */
    private void addField(FieldModel field) {
        if (field.flags().has(AccessFlag.SYNTHETIC)) {
            // The compiler gives an inner class a field for the object around it.
            return;
        }
        Signature type =
                field.findAttribute(Attributes.signature())
                        .map(attribute -> attribute.asTypeSignature())
                        .orElseGet(() -> Signature.of(field.fieldTypeSymbol()));
        boolean isStatic = field.flags().has(AccessFlag.STATIC);
        boolean isMade = made.contains(field.fieldName().stringValue());
        add(type, "", isStatic, isMade ? RelationKind.COMPOSITION : RelationKind.ASSOCIATION);
    }

    /**
     * Adds a type and its type arguments.
     *
     * @param type the type
     * @param count how many of it the field holds
     * @param isStatic true if the field belongs to the class, and not to an object
     * @param kind the relation if the field holds one
     */
    private void add(Signature type, String count, boolean isStatic, RelationKind kind) {
        switch (type) {
            case Signature.ArrayTypeSig array ->
                    add(array.componentSignature(), MANY, isStatic, kind);
            case Signature.ClassTypeSig named -> {
                add(named.classDesc(), count, isStatic, kind);
                String inside = MANY.equals(count) ? MANY : countIn(named.classDesc(), count);
                for (Signature.TypeArg argument : named.typeArgs()) {
                    if (argument instanceof Signature.TypeArg.Bounded bounded) {
                        add(bounded.boundType(), inside, isStatic, RelationKind.ASSOCIATION);
                    }
                }
            }
            case Signature.BaseTypeSig _, Signature.TypeVarSig _ -> {
                // A number or a type variable is not a type of the project.
            }
        }
    }

    /**
     * Adds a class. The strongest relation to it wins. The class itself counts only for a field of
     * an object, because each value of an enum is a static field.
     *
     * @param type the class
     * @param count how many of it the field holds
     * @param isStatic true if the field belongs to the class
     * @param kind the relation if the field holds one
     */
    private void add(ClassDesc type, String count, boolean isStatic, RelationKind kind) {
        String name = homes.of(type);
        boolean ownName = name.equals(homes.of(self));
        if (ownName && (isStatic || !type.equals(self))) {
            return;
        }
        RelationKind real = MANY.equals(count) ? RelationKind.AGGREGATION : kind;
        fields.merge(
                name,
                new Relation(name, real, count),
                (first, second) ->
                        Stream.of(first, second)
                                .min(
                                        Comparator.comparing(Relation::kind)
                                                .thenComparing(
                                                        Relation::count, Comparator.reverseOrder()))
                                .orElseThrow());
    }

    /**
     * How many objects a type holds of its type arguments. It loads only classes of Java itself.
     *
     * @param type the type
     * @param outside the count of the type itself
     * @return the count
     */
    private static String countIn(ClassDesc type, String outside) {
        String name = TypeHomes.binaryNameOf(type);
        if (!name.startsWith("java.")) {
            return outside;
        }
        if (OPTIONAL.equals(name)) {
            return ONE_OR_NONE;
        }
        try {
            Class<?> loaded = Class.forName(name, false, ClassLoader.getPlatformClassLoader());
            return Stream.of(Iterable.class, Map.class, BaseStream.class)
                            .anyMatch(many -> many.isAssignableFrom(loaded))
                    ? MANY
                    : outside;
        } catch (ClassNotFoundException _) {
            return outside;
        }
    }
}
