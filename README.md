# mermaid-classes-maven-plugin

[![Build](https://github.com/vrooyenjs/mermaid-classes-plugin/actions/workflows/build.yml/badge.svg)](https://github.com/vrooyenjs/mermaid-classes-plugin/actions/workflows/build.yml)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.vrooyenjs/mermaid-classes-maven-plugin)](https://central.sonatype.com/artifact/io.github.vrooyenjs/mermaid-classes-maven-plugin)

A Maven plugin that draws the classes of a project. Its `generate` goal writes one Markdown file for
each package, with a [Mermaid](https://mermaid.js.org/syntax/classDiagram.html) class diagram. GitHub
shows such a diagram as a picture. The diagrams use the syntax of the latest Mermaid. The `check` goal
fails the build when a file is out of date. The `browse` goal writes an [HTML page](#browse-the-classes)
to go from class to class, with the diagram and the Javadoc of each.

## What a diagram shows

Each type of the package, with its kind: class, abstract class, interface, annotation, enum
or record. And how the types of the package are connected:

| Line | Relationship | When |
|------|--------------|------|
| `A <\|-- B` | Inheritance | B extends A. |
| `A <\|.. B` | Realization | B implements the interface A. |
| `A *-- B` | Composition | A has a field of the type B, and fills it with its own `new`. |
| `A o-- "*" B` | Aggregation | A has a field that holds many B, such as `List<B>`, `Map<String, B>` or `B[]`. |
| `A --> B` | Association | A has any other field of the type B. For `Optional<B>` the line shows `"0..1"`. |
| `A ..> B` | Dependency | A has no field for B, but its code uses B: in a method, a type argument or an annotation. |

Two types have one line for a parent, and one line for the strongest of the other relationships. The
table lists the strongest first. A field of the class's own type gives a line from the class to itself.

A compiled class does not say who owns an object, so composition and aggregation follow the rules
above. A collection of a library, such as an `ImmutableList`, counts as an association. A sealed type
has no dependency on the types that it permits, because each of them has a line to it.

The diagram of a package leaves dependencies out, because they are most of the lines. A focused diagram
shows them. `relations` selects the lines for a package, and `focusRelations` those for a focused
diagram. Both use the names in the table in small letters, and also take `all` and `none`:

```xml
<relations>all</relations>
```

For example, three small types give this file:

```mermaid
classDiagram
    class Book
    class Item <<Interface>>
    class Order <<Record>>
    Item <|.. Book
    Order o-- "*" Item
```

### Methods

A class also shows its public methods, for example `+find(String) Order`. A static method has a line
under it, and an abstract one is in italics. Methods that most classes have are left out. Two settings
change this, and both also take `all` and `none`.

`methods` says which methods to show, by who can call them:

| Word | Sign |
|------|------|
| `public` | `+` |
| `protected` | `#` |
| `package` | `~` |
| `private` | `-` |

`usualMethods` says which of the usual methods to show too:

| Word | Methods |
|------|---------|
| `constructors` | Each constructor. |
| `accessors` | `getName`, `isName` and `setName` for a field `name`, and the methods of a record's fields. |
| `object` | `equals`, `hashCode` and `toString`. |
| `enum` | `values` and `valueOf`. |

A usual method shows only if `methods` selects it too. This shows the public and protected methods, and
the constructors:

```xml
<configuration>
  <methods>public,protected</methods>
  <usualMethods>constructors</usualMethods>
</configuration>
```

### Nested types

A sealed type often has its variants inside it. They say what the type can be, so the diagram shows
them, with the name of the type around them:

```mermaid
classDiagram
    class Shape <<Interface>>
    class Shape.Circle <<Record>>
    class Shape.Square <<Record>>
    Shape <|.. Shape.Circle
    Shape <|.. Shape.Square
```

Any other nested type counts as the type around it. `nestedTypes` changes this: `all` shows each nested
type that has a name and is not inside a method, and `none` shows no nested type.

### Types from other packages

A diagram also shows each parent and each field type that is in another package of the project. It has
a dashed border and the name of its package, and nothing more: no methods, and no lines of its own. The
file links to the diagram of that package, so you can go on from there:

```mermaid
classDiagram
    class Order <<Record>>
    class other1["bank.Money"] <<Record>>
    style other1 stroke:#999,stroke-dasharray:5
    Order --> other1
```

Any other use of a type in another package gives no line. A type that the diagrams leave out does not
show, and neither does a type of a library or of another module.

### Select packages and types

`includes` names the only packages and types to show, and `excludes` those to leave out. Without
`includes`, the diagrams show all. A type in both is left out. A `*` stands for any characters, also
dots:

```xml
<includes>
  <include>shop.cart</include>
  <include>shop.bank.*</include>
</includes>
<excludes>
  <exclude>*Exception</exclude>
</excludes>
```

| Pattern | Selects |
|---------|---------|
| `shop.cart` | The types of this package. |
| `shop.bank.*` | The types of this package, and of each package below it. |
| `*Exception` | Each type whose name ends like this. |
| `shop.Order` | This type, and the types inside it. |

Both use full names. A type that is left out also gives no arrow, and the overview leaves out a package
without types.

To draw only some packages once, use the command line. Give another folder, because `generate` deletes
the files of the other packages:

```
mvn process-classes mermaid-classes:generate "-Dmermaid-classes.includes=shop.cart,shop.bank.*" "-Dmermaid-classes.outputDirectory=target/diagrams"
```

### All packages

A project with two or more packages also gets the file `package-overview.md`. It shows which package
uses which, and links to the file of each. Above `maxPackages` packages it has only
the links. The file of each package always shows the packages around it: those that it uses, and those
that use it.

A package uses another one when its compiled code names a type of it: in a field, a
method, a type argument, an annotation or a nested class. It shows only the packages of the project.
The compiler copies the value of a constant, so a constant alone is not a use.

### Large packages

A diagram with many types is hard to read. When a package has more than `maxTypes` types, its file has
one diagram for each group of connected types, and a list of the types without a line. Types with a line
only to other packages get diagrams of their own. The limit counts only the types of the package.

A group can still have more than `maxTypes` types. Then the build gives a warning that the diagram is
too large, and names a class to focus on.

### Focus on a class

`focus` names the classes to zoom into. Each one gets a file of its own, such as
`focus-shop.Order.md`. It shows the class and the types near it in the same package. `levels` says how
many connections to follow: 1 shows each type with a line to or from the class. 2 also shows the types next to those. The last connection can go to a parent or a field type in
another package.

```xml
<configuration>
  <focus>
    <type>shop.Order</type>
    <type>shop.Customer</type>
  </focus>
  <levels>2</levels>
</configuration>
```

The file of the package then links to the focused diagrams, in place of the large diagram that they
come from. To try a class first, use the command line:

```
mvn process-classes mermaid-classes:generate "-Dmermaid-classes.focus=shop.Order" "-Dmermaid-classes.levels=2"
```

Put the settings in the POM to keep the file. The next `generate` without them deletes it.

A type with an unusual name, such as `note` or `_a_`, has a number in the text of the diagram. The
picture shows its real name.

The plugin reads the compiled classes and never runs them. The same classes always give the same text.

## Browse the classes

The `browse` goal writes a page to `target/class-browser`. Open its `index.html` in a web browser:

```
mvn process-classes mermaid-classes:browse
```

![The page: the list of the types, the diagram of one class, and its Javadoc](docs/browse.png)

On this page you can:

- find a type by its name, and click from type to type in the diagram, the Javadoc and the lists.
- read the comment of a type, a field, a method or an enum value beside the diagram.
- read in short sentences what each line of the diagram means.
- hide the private members with one switch.
- zoom and drag the diagram, and resize or hide the panels around it.
- keep a link to a type or a member, because the address of the page names it.

The page works without a network and without a server, because the folder also has a copy of Mermaid.
To give the page to someone, give the whole folder.

### The panels

The list of the types is on the left, the diagram is in the middle, and the details of the selected type
are on the right. Each panel scrolls by itself.

- **Resize:** drag the line between two panels, or select the line and use the left and right arrow keys.
- **Hide:** click the small arrow on the line. It then points back, and shows the panel again.

The web browser keeps these choices, and that of `Show private`. In a narrow window, the panels are under
each other.

The list leaves out the start that all packages share.

### The diagram

The diagram shows the selected type and the types near it. Only the selected type has its methods, which
keeps the diagram small. A click on a type goes to that type, also in another package.

A large diagram opens at its full size, with the selected type in the middle. Drag it to see the rest. The
buttons and Ctrl with the mouse wheel change its size, and `Fit` shows all of it.

Under the diagram, short sentences describe the lines of the selected type, such as "holds Money" or "is
used by Shop". They leave out the lines between the other types.

### The details

The details are the Javadoc comment of the type, and its fields, methods and enum values with their
comments. The switch `Show private` hides or shows the private fields and methods, also in the diagram.

Click the name of a member to see its comment at the top of the details. A click on a method in the
diagram does the same, and shows the details if they are hidden.

In the type of a field or a method, each type of the project is a link: in `List<Order>`, a click on
`Order` goes to it. A `{@link}` or `@see` of a comment goes to the type or the member that it names. If
the page does not show the member, it goes to the type.

The plugin reads the comments from the source files of the project. The page shows the usual elements of
HTML, but no picture and no style. Of a Markdown comment it shows the paragraphs, the code and the
`{@link}`, and the rest as plain text. A method does not get the comment of the method that it overrides.

### Settings of the page

The diagrams use the settings for a focused diagram, `levels` and `focusRelations`. `nestedTypes`,
`includes` and `excludes` select the types, and `usualMethods` says which of the usual methods to show
too. The page does not use `methods`, because it has the switch `Show private`. In a project with
modules, each module gets a page of its own.

## Use

It needs Java 25 or newer to run Maven. The build here runs on Maven 3.9.

```xml
<plugin>
  <groupId>io.github.vrooyenjs</groupId>
  <artifactId>mermaid-classes-maven-plugin</artifactId>
  <version>1.1.0</version>
  <executions>
    <execution>
      <goals>
        <goal>generate</goal>
      </goals>
    </execution>
  </executions>
</plugin>
```

To try it without a change to the POM, use the full name of the plugin:

```
mvn compile io.github.vrooyenjs:mermaid-classes-maven-plugin:1.1.0:generate "-Dmermaid-classes.outputDirectory=target/diagrams"
```

## Goals

**`generate`** runs in the phase `process-classes`. It writes the diagrams, and deletes each file
that no longer belongs, such as that of a package that is gone. The first line of each file is a comment that says that the plugin made it. The
plugin deletes only a file with that line, so your own files can be in the same folder. If there are
no compiled classes, it deletes nothing.

**`check`** runs in the phase `verify` and changes no file. It fails the build when a file:

- differs from what `generate` writes. The line ends of Windows are not a difference.
- is missing.
- is left over, for example from a package that is gone.

It names each file. This command corrects them:

```
mvn process-classes mermaid-classes:generate
```

**`browse`** runs in the phase `process-classes`. It writes the page to [browse the
classes](#browse-the-classes). `check` does not look at the page.

Use `generate` or `check` in a build, and not both. With `generate`, each build updates the files. With `check`, you update them
with the command, and the build says when you forget. `check` after `generate` always passes.

The command does not read the `<configuration>` of an `<execution>`. Put your settings in the
`<configuration>` of the `<plugin>`, so that all goals use them.

## Projects with modules

Put the plugin in the parent POM. Each module then gets its own diagrams, in its own `docs/diagrams`. A
parent without classes gets none.

- Each module needs an `outputDirectory` of its own, as the default gives. In a shared folder, the
  files of one module look left over to the others.
- Put `focus` in the POM of the module that has the class. The other modules warn that they do not have it.
- A diagram and the overview show only the types and packages of their own module.

## Settings

| Setting | Property | Default | What it does |
|---------|----------|---------|--------------|
| `outputDirectory` | `mermaid-classes.outputDirectory` | `docs/diagrams` | The folder for the diagrams. |
| `browserDirectory` | `mermaid-classes.browserDirectory` | `target/class-browser` | The folder for the page of `browse`. |
| `classesDirectory` | none | `target/classes` | The compiled classes to read. |
| `maxTypes` | `mermaid-classes.maxTypes` | `15` | How many types of its package one diagram can have. `0` is no limit. |
| `maxPackages` | `mermaid-classes.maxPackages` | `15` | How many packages the overview can show. `0` is no limit. |
| `focus` | `mermaid-classes.focus` | none | The classes to zoom into, with their package. |
| `levels` | `mermaid-classes.levels` | `1` | How many connections to follow from each of them. |
| `methods` | `mermaid-classes.methods` | `public` | The methods to show in the Markdown files, by who can call them. |
| `usualMethods` | `mermaid-classes.usualMethods` | `none` | The usual methods to show too. |
| `relations` | `mermaid-classes.relations` | all but `dependency` | The lines that the diagram of a package shows. |
| `focusRelations` | `mermaid-classes.focusRelations` | `all` | The lines that a focused diagram shows and follows. |
| `nestedTypes` | `mermaid-classes.nestedTypes` | `variants` | The nested types to show: `variants` of a sealed type, `all` or `none`. |
| `includes` | `mermaid-classes.includes` | all | The only packages and types to show. |
| `excludes` | `mermaid-classes.excludes` | none | The packages and types to leave out. |
| `skip` | `mermaid-classes.skip` | `false` | `true` skips each goal. |

## Build from source

```
./mvnw verify
```

This runs the unit tests, the sample projects in `src/it` and every quality gate. The OWASP dependency
check needs `NVD_API_KEY` and `OSS_INDEX_TOKEN`. To build without it, pass `-Ddependency-check.skip`.

## Security

To report a vulnerability, see the [security policy](SECURITY.md).
