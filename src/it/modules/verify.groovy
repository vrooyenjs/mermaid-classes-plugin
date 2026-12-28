// Each module has its own diagrams, and the parent has none.
def log = new File(basedir, 'build.log').text
assert log.count('BUILD SUCCESS') == 2
assert !log.contains('[WARNING] No class')
assert !new File(basedir, 'docs').exists()
def bank = new File(basedir, 'bank/docs/diagrams')
def shop = new File(basedir, 'shop/docs/diagrams')
assert bank.list().sort() == ['bank.card.md', 'bank.md', 'package-overview.md']
assert shop.list().sort() == ['focus-shop.Order.md', 'shop.md']

// A module shows a type from another package, but not from another module.
def card = new File(bank, 'bank.card.md').text
assert card.contains('class other1["bank.Money"] <<Record>>')
assert card.contains('Card --> other1')
assert card.contains('- [bank](bank.md): `Money`')
def shopFile = new File(shop, 'shop.md').text
assert shopFile.contains('Order o-- "*" Item')
assert !shopFile.contains('Money')
