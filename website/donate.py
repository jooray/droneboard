"""The donation block of the main page: three tiny GET forms and CSS-only currency tabs.

No script and no request until a visitor clicks an amount; the click opens the shared checkout
(hackyourself.io) with the amount preselected. The checkout speaks en, sk and cs only, so de and es send lang=en.
"""
CHECKOUT = "https://hackyourself.io/support/s/droneboard"

X = dict(
    en=dict(h="Support the project", lang="en",
            p="Droneboard is free and open source. Support it and you get an e-book. You choose the amount and pay on the next page."),
    sk=dict(h="Podporiť projekt", lang="sk",
            p="Droneboard je zadarmo a open source. Podporte ho a dostanete e-knihu. Sumu si vyberiete a platíte na ďalšej stránke."),
    cs=dict(h="Podpořit projekt", lang="cs",
            p="Droneboard je zdarma a open source. Podpořte ho a dostanete e-knihu. Částku si vyberete a platíte na další stránce."),
    de=dict(h="Projekt unterstützen", lang="en",
            p="Droneboard ist kostenlos und quelloffen. Unterstützen Sie es und erhalten Sie ein E-Book. Den Betrag wählen Sie und bezahlen auf der nächsten Seite."),
    es=dict(h="Apoya el proyecto", lang="en",
            p="Droneboard es gratis y de código abierto. Apóyalo y recibe un libro electrónico. Eliges la cantidad y pagas en la página siguiente."),
)

PANES = (
    ("eur", "EUR", ((5, "5 €"), (10, "10 €"), (25, "25 €"))),
    ("usd", "USD", ((5, "5 $"), (10, "10 $"), (25, "25 $"))),
    ("sats", "SATS", ((10000, "10 000"), (25000, "25 000"), (50000, "50 000"))),
)


def section(code):
    d = X[code]
    radios = "".join(
        f'<input type="radio" name="dc" id="dc-{k}" aria-label="{c if k != "sats" else "sats"}"{" checked" if i == 0 else ""}>'
        for i, (k, c, _) in enumerate(PANES)
    )
    tabs = "".join(f'<label for="dc-{k}">{c if k != "sats" else "sats"}</label>' for k, c, _ in PANES)
    forms = "".join(
        f'<form class="pane pane-{k}" method="get" action="{CHECKOUT}">'
        f'<input type="hidden" name="lang" value="{d["lang"]}"><input type="hidden" name="ref" value="web">'
        f'<input type="hidden" name="currency" value="{c}">'
        + "".join(f'<button name="amount" value="{v}">{label}</button>' for v, label in btns)
        + "</form>"
        for k, c, btns in PANES
    )
    return (
        f'<section class="panel" id="support" aria-labelledby="support-h">\n'
        f'  <h2 id="support-h">{d["h"]}</h2>\n'
        f'  <p class="lede">{d["p"]}</p>\n'
        f'  <div class="donate">{radios}<div class="donate-tabs">{tabs}</div>{forms}</div>\n'
        f"</section>"
    )
