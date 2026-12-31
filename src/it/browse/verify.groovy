// A real build writes the page, with the files that the jar of the plugin has.
def log = new File(basedir, 'build.log').text
assert log.contains('Class browser written: ')
assert log.contains('BUILD SUCCESS')
def folder = new File(basedir, 'target/class-browser')
assert folder.list().sort() == ['browser.css', 'browser.js', 'classes.js', 'index.html',
        'mermaid-LICENSE.txt', 'mermaid.min.js']
assert new File(folder, 'mermaid.min.js').length() > 1000000
assert new File(folder, 'mermaid-LICENSE.txt').text.contains('MIT')
def classes = new File(folder, 'classes.js').text
assert classes.startsWith('const project = {"title": "Shop \\"1\\"", "types": [\n')
assert classes.contains('"id": "shop.Order"')
assert classes.contains('click other1 href \\"#bank.Money\\"')
assert classes.contains('{"name": "items", "access": "private", "constant": false, ' +
        '"type": ["List", "<", ["Item", "shop.Item"], ">"]}')
assert !new File(basedir, 'docs').exists()
