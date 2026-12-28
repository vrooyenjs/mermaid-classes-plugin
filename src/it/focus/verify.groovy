// Only the first build warns. The settings of the POM and the command line give the same files.
def log = new File(basedir, 'build.log').text
assert log.count('[WARNING] shop.md has a diagram of 4 types, which is too large.') == 1
assert log.contains('for example shop.Line, and "levels" to how far to go from it.')
assert log.contains('Class diagrams checked: 3.')
def docs = new File(basedir, 'docs/diagrams')
assert docs.list().sort() == ['focus-shop.Item.md', 'focus-shop.Shop.md', 'shop.md']
def focus = new File(docs, 'focus-shop.Shop.md').text
assert focus.contains('Order --> Line')
assert !focus.contains('class Item')
assert new File(docs, 'shop.md').text.contains('- [Shop](focus-shop.Shop.md)')
assert focus.contains('''    class Order <<Record>> {
        +Order(Line)
        #hide()$
        +line() Line
        +total() int
    }
''')
