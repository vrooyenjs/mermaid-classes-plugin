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
7. [x] **Filters.** `includes` has patterns for the only packages and types to show, and `excludes` for
   those to leave out.
8. [x] **Names that Mermaid refuses.** A type with an unusual name, such as `note` or `_a_`, gets a number
   and its name as a label. Each reserved word was drawn with the latest Mermaid.

9. [x] **Types from other packages.** A diagram shows a parent or a field type from another package as a
   box with a name, and links to the file of that package. It shows nothing else of that package.
   [x] **Projects with modules.** Each module gets its own diagrams. A sample has a parent and two modules.

## Before version 1.0.0

10. [ ] **Release 1.0.0** on Maven Central. The owner makes the GitHub repository, pushes, and tags.

## Questions for the owner

- **Other modules:** does a diagram show a parent or a field type from another module of the project?
  Today it shows only those of its own module.
