// A real build writes one diagram for the package.
def log = new File(basedir, 'build.log').text
assert log.contains('Class diagrams written: 1.')
assert log.contains('BUILD SUCCESS')
def diagram = new File(basedir, 'docs/diagrams/shop.md').text
assert diagram == '''# Package shop

```mermaid
classDiagram
    class Book
    class Item <<Interface>>
    class Order <<Record>>
    Item <|.. Book
    Order --> Item
```
'''
