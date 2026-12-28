# mermaid-classes-maven-plugin

A Maven plugin that draws the classes of a project. Its `generate` goal writes one Markdown file for
each package, with a [Mermaid](https://mermaid.js.org/syntax/classDiagram.html) class diagram. GitHub
shows such a diagram as a picture. Its `check` goal fails the build when a file is out of date.

**Status:** in development, and not on Maven Central yet. [The plan](PLAN.md) says what comes next.

## What a diagram shows

Each top-level type of the package, with its kind: class, abstract class, interface, annotation, enum
or record. And how the types of the package are connected:

| Line | Meaning |
|------|---------|
| `A <\|-- B` | B extends A. |
| `A <\|.. B` | B implements the interface A. |
| `A --> B` | A has a field of the type B, or a field such as `List<B>`. |

For example, three small types give this file:

```mermaid
classDiagram
    class Book
    class Item <<Interface>>
    class Order <<Record>>
    Item <|.. Book
    Order --> Item
```

The plugin reads the compiled classes and never runs them. The same classes always give the same text.

## Use

It needs Java 25 or newer to run Maven. The build here runs on Maven 3.9.

```xml
<plugin>
  <groupId>io.github.vrooyenjs</groupId>
  <artifactId>mermaid-classes-maven-plugin</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <executions>
    <execution>
      <goals>
        <goal>generate</goal>
      </goals>
    </execution>
  </executions>
</plugin>
```

## Goals

**`generate`** runs in the phase `process-classes`. It writes the diagrams, and deletes the file of a
package that is gone. The first line of each file is a comment that says that the plugin made it. The
plugin deletes only a file with that line, so your own files can be in the same folder. If there are
no compiled classes, it deletes nothing.

**`check`** runs in the phase `verify` and changes no file. It fails the build when a file:

- differs from what `generate` writes. The line ends of Windows are not a difference.
- is missing.
- is left over from a package that is gone.

It names each file. This command corrects them:

```
mvn process-classes mermaid-classes:generate
```

Use one goal in a build. With `generate`, each build updates the files. With `check`, you update them
with the command, and the build says when you forget. `check` after `generate` always passes.

The command does not read the `<configuration>` of an `<execution>`. Put your settings in the
`<configuration>` of the `<plugin>`, so that both goals use them.

## Settings

Each module of a project needs an `outputDirectory` of its own. In a shared folder, the files of one
module look left over to the others.


| Setting | Property | Default | What it does |
|---------|----------|---------|--------------|
| `outputDirectory` | `mermaid-classes.outputDirectory` | `docs/diagrams` | The folder for the diagrams. |
| `classesDirectory` | none | `target/classes` | The compiled classes to read. |
| `skip` | `mermaid-classes.skip` | `false` | `true` skips both goals. |

## Build from source

```
./mvnw verify
```

This runs the unit tests, the sample projects in `src/it` and every quality gate. The OWASP dependency
check needs `NVD_API_KEY` and `OSS_INDEX_TOKEN`. To build without it, pass `-Ddependency-check.skip`.

## Security

To report a vulnerability, see the [security policy](SECURITY.md).
