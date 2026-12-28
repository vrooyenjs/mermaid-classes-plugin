// The first build names each wrong file and the command. The command corrects them.
def log = new File(basedir, 'build.log').text
assert log =~ /\[ERROR\] .*shop\.md is missing\./
assert log =~ /\[ERROR\] .*gone\.md is left over: no package or focus gives it\./
assert log.contains('Wrong class diagrams: 2. Each is listed above. ' +
        'To correct them, run: mvn process-classes mermaid-classes:generate')
assert log.count('BUILD FAILURE') == 1
assert log.contains('Class diagrams checked: 1.')
assert log.count('BUILD SUCCESS') == 2
assert new File(basedir, 'docs/diagrams').list().sort() == ['notes.md', 'shop.md']
