# The plan

The goal: the class diagrams of a project are always true, easy to read, and made by the build.
The first user is the game Line Must Go Up, which has 31 packages. Its largest one has 51 classes.

Each part below is one commit. It builds and passes every gate on its own.

## Done

1. [x] **The start.** The goal `generate` reads the compiled classes, and writes one file for each
   package. It shows each top-level type, its kind, its parents and the types of its fields.
2. [x] **`check`.** This goal fails the build when a file differs from what `generate` would write,
   when a file is missing, and when a file is left over from a package that is gone. It names each
   file, and says which command corrects it. `generate` then deletes a file that is left over, but
   only one that the plugin made.
3. [x] **Large packages.** A package with more than 15 types gets one diagram for each group of
   connected types. A group that is still too large gives a warning. `focus` and `levels` then make a
   diagram of the types near one class, which takes the place of the large one.
4. [x] **An overview** of all packages, and which package uses which. It counts each type that the
   compiled code names, and not only fields and parents. The file of each package shows the packages around
   it. An overview with more than 15 packages has only links.
5. [x] **Methods.** A type shows its public methods, without the usual ones such as getters and
   `toString`. `methods` selects other visibilities, and `usualMethods` shows the usual ones.
   [x] **Relationships.** A diagram shows inheritance, realization, composition, aggregation,
   association and dependency, each with its own arrow. Only a focused diagram shows dependencies by
   default. `relations` and `focusRelations` change this.
6. [x] **Nested types.** A diagram shows the variants inside a sealed type, because they say what it can
   be. Any other nested type counts as the type around it. `nestedTypes` changes this.
7. [x] **Filters.** `excludes` has patterns for the packages and types to leave out.

## Before version 1.0.0

8. [ ] **Names that Mermaid refuses.** Test each reserved word and each unusual name.
9. [ ] **Projects with modules.** One sample with a parent and two modules.
10. [ ] **Release 1.0.0** on Maven Central. The owner makes the GitHub repository, pushes, and tags.

## Questions for the owner

- **The name.** `mermaid-classes-maven-plugin` is a proposal. `class-diagram-maven-plugin` is in use by
  another project on Maven Central.
- **Other packages:** does a diagram show a parent or a field from another package of the project?
  Today no diagram does, and a focused one does not either.
- **Java 25:** the plugin reads classes with `java.lang.classfile`, which is final since Java 24. The
  sibling plugins run on Java 21. Is Java 25 fine for every project that uses this one?
