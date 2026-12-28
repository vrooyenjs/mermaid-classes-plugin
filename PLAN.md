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
   compiled code names, and not only fields and parents.

## Before version 1.0.0

5. [ ] **Methods.** Show the public methods of a type, with a setting for none, some or all.
6. [ ] **Nested types.** Today they count as the type around them. Show the variants of a sealed
   interface, because they say what it can be.
7. [ ] **Filters:** packages and types to leave out.
8. [ ] **Names that Mermaid refuses.** Test each reserved word and each unusual name.
9. [ ] **Projects with modules.** One sample with a parent and two modules.
10. [ ] **Release 1.0.0** on Maven Central. The owner makes the GitHub repository, pushes, and tags.

## Questions for the owner

- **A large overview:** the 30 packages of Line Must Go Up have 132 arrows, which is hard to read. Show
  the neighbours of each package in its own file, and leave the large overview out?
- **The name.** `mermaid-classes-maven-plugin` is a proposal. `class-diagram-maven-plugin` is in use by
  another project on Maven Central.
- **Methods:** which ones matter? A diagram with all of them is too large.
- **Other packages:** does a diagram show a parent or a field from another package of the project?
  Today no diagram does, and a focused one does not either.
- **Java 25:** the plugin reads classes with `java.lang.classfile`, which is final since Java 24. The
  sibling plugins run on Java 21. Is Java 25 fine for every project that uses this one?
