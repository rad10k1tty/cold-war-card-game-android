# -*- coding: utf-8 -*-
"""
French and German card texts (labels, names, rule summaries) added to the app's
app/src/main/assets/catalog/card_localizations.json by tools/add_card_languages.py.
Translated from the EN V6 paraphrase; the original hand-off file (design-sources/) stays unchanged.
Status: draft translation — native-speaker review recommended before release.
"""

LABELS = {
    "fr": {
        "agent": "Agent", "group": "Groupe", "nation": "Nation", "event": "Événement",
        "military": "Militaire", "political": "Politique", "economic": "Économique", "media": "Médias",
        "initiative": "Initiative", "influence": "Influence", "stability": "Stabilité", "population": "Population",
        "vp": "Points de victoire", "bias": "Ordre de priorité", "classified": "Confidentiel", "objective": "Objectif",
        "all": "Toutes les cartes", "search": "Rechercher une carte",
        "hint": "Touchez pour retourner. Les descriptions résument les règles.",
        "cost": "Utiliser l’événement coûte ses points de victoire.",
        "CIA": "CIA", "KGB": "KGB",
        "available": "Disponible", "mobilized": "Mobilisé", "leave": "En congé", "terminated": "Éliminé",
    },
    "de": {
        "agent": "Agent", "group": "Gruppe", "nation": "Nation", "event": "Ereignis",
        "military": "Militär", "political": "Politik", "economic": "Wirtschaft", "media": "Medien",
        "initiative": "Initiative", "influence": "Einfluss", "stability": "Stabilität", "population": "Bevölkerung",
        "vp": "Siegpunkte", "bias": "Prioritätsreihenfolge", "classified": "Verschlusssache", "objective": "Ziel",
        "all": "Alle Karten", "search": "Karten suchen",
        "hint": "Antippen zum Umdrehen. Die Beschreibungen fassen die Regeln zusammen.",
        "cost": "Das Ereignis zu nutzen kostet seine Siegpunkte.",
        "CIA": "CIA", "KGB": "KGB",
        "available": "Verfügbar", "mobilized": "Mobilisiert", "leave": "Im Urlaub", "terminated": "Ausgeschaltet",
    },
}

_FR = {
    "master": "Le camp sans le jeton de domination remporte l’objectif. Sans effet si l’objectif a déjà été remporté à cause de troubles civils.",
    "deputy": "N’influe pas sur l’objectif. Ne peut pas être éliminé ; retourne directement au quartier général, jamais en congé.",
    "double": "Envoie en congé un agent du quartier général adverse, ou permet de voir son agent X avant de choisir le vôtre au tour suivant. Si les deux sont des agents doubles, seul le camp dominant agit.",
    "analyst": "Après le prochain briefing, réorganisez les trois premières cartes de groupe. Si les deux sont des analystes, seul le camp non dominant agit.",
    "assassin": "Si vous dominez, éliminez l’agent X adverse (sauf le directeur adjoint) et placez l’objectif non remporté sous sa pioche. Sans effet après une victoire due à des troubles civils.",
    "director": "Si vous dominez, remportez immédiatement la carte objectif du dessous en plus de la résolution normale.",
    "nation": "Disputez cet objectif en respectant ses limites de stabilité et de population. Son ordre de priorité départage les égalités.",
    "political": "Déplacez un autre groupe dans le camp opposé en conservant son état. Respectez les deux limites de population ; ne donnez jamais un groupe à un adversaire déjà au-dessus de la stabilité et ne la lui faites pas dépasser.",
    "economic": "Faites passer un autre groupe non économique de prêt à mobilisé ou inversement. Le mobiliser ainsi ne déclenche pas son pouvoir.",
    "media": "Regardez la première carte de groupe. Recrutez-la si la population le permet, défaussez-la ou laissez-la sur le dessus.",
    "military": "Détruisez n’importe quel autre groupe, dans un camp ou l’autre ; placez-le dans la défausse.",
}

_DE = {
    "master": "Die Seite ohne Dominanzmarker erhält das Ziel. Keine Wirkung, wenn das Ziel wegen Unruhen bereits vergeben wurde.",
    "deputy": "Beeinflusst das Ziel nicht. Kann nicht ausgeschaltet werden; kehrt direkt ins Hauptquartier zurück, nie in den Urlaub.",
    "double": "Schickt einen Agenten aus dem gegnerischen Hauptquartier in den Urlaub oder zeigt dir dessen Agent X, bevor du in der nächsten Runde deinen wählst. Sind beide Doppelagenten, handelt nur die dominante Seite.",
    "analyst": "Ordne nach dem nächsten Briefing die obersten drei Gruppenkarten neu. Sind beide Analysten, handelt nur die nicht dominante Seite.",
    "assassin": "Wenn du dominierst: Schalte den gegnerischen Agent X aus (außer den stellvertretenden Direktor) und lege das nicht vergebene Ziel unter seinen Stapel. Keine Wirkung, wenn das Ziel wegen Unruhen vergeben wurde.",
    "director": "Wenn du dominierst, erhältst du zusätzlich zur normalen Auswertung sofort die unterste Zielkarte.",
    "nation": "Kämpfe um dieses Ziel innerhalb seiner Stabilitäts- und Bevölkerungsgrenzen. Gleichstände entscheidet seine Prioritätsreihenfolge.",
    "political": "Verschiebe eine andere Gruppe mit ihrem Zustand auf die Gegenseite. Beachte beide Bevölkerungsgrenzen; gib einem Gegner nie eine Gruppe, wenn er schon über der Stabilität liegt oder sie dadurch überschreiten würde.",
    "economic": "Schalte eine andere Nicht-Wirtschaftsgruppe zwischen bereit und mobilisiert um. Wird sie so mobilisiert, wird ihre Fähigkeit nicht ausgelöst.",
    "media": "Sieh dir die oberste Gruppenkarte an. Rekrutiere sie, wenn die Bevölkerung es erlaubt, wirf sie ab oder lass sie oben liegen.",
    "military": "Vernichte eine beliebige andere Gruppe auf einer der beiden Seiten; lege sie auf den Ablagestapel.",
}

_NAMES = {
    # id: (fr, de)
    "cia_1": ("Maître espion", "Meisterspion"), "kgb_1": ("Maître espion", "Meisterspion"),
    "cia_2": ("Directeur adjoint", "Stellvertretender Direktor"), "kgb_2": ("Directeur adjoint", "Stellvertretender Direktor"),
    "cia_3": ("Agent double", "Doppelagent"), "kgb_3": ("Agent double", "Doppelagent"),
    "cia_4": ("Analyste", "Analyst"), "kgb_4": ("Analyste", "Analyst"),
    "cia_5": ("Assassin", "Attentäter"), "kgb_5": ("Assassin", "Attentäter"),
    "cia_6": ("Directeur", "Direktor"), "kgb_6": ("Directeur", "Direktor"),
    "obj_angola": ("Angola", "Angola"), "obj_congo": ("Congo", "Kongo"), "obj_honduras": ("Honduras", "Honduras"),
    "obj_afghanistan": ("Afghanistan", "Afghanistan"), "obj_panama": ("Panama", "Panama"), "obj_cuba": ("Cuba", "Kuba"),
    "obj_czechoslovakia": ("Tchécoslovaquie", "Tschechoslowakei"), "obj_greece": ("Grèce", "Griechenland"),
    "obj_vietnam": ("Viêt Nam", "Vietnam"), "obj_libya": ("Libye", "Libyen"), "obj_korea": ("Corée", "Korea"),
    "obj_chile": ("Chili", "Chile"), "obj_egypt": ("Égypte", "Ägypten"), "obj_turkey": ("Turquie", "Türkei"),
    "obj_iran": ("Iran", "Iran"),
    "event_nobel_peace_prize": ("Prix Nobel de la paix", "Friedensnobelpreis"),
    "event_olympic_games": ("Jeux olympiques", "Olympische Spiele"),
    "event_live_benefit": ("Concert caritatif", "Benefizkonzert"),
    "event_nuclear_escalation": ("Escalade nucléaire", "Nukleare Eskalation"),
    "event_space_race": ("Course à l’espace", "Wettlauf ins All"),
    "event_summit_meeting": ("Sommet", "Gipfeltreffen"),
    "political_1": ("Étudiants", "Studenten"), "political_2": ("Syndicats", "Gewerkschaften"),
    "political_3": ("Nationalistes", "Nationalisten"), "political_4": ("Fondamentalistes", "Fundamentalisten"),
    "political_5": ("Opposition", "Opposition"), "political_6": ("Gouvernement", "Regierung"),
    "economic_1": ("Ouvriers", "Arbeiter"), "economic_2": ("Mafia", "Mafia"),
    "economic_3": ("Agroalimentaire", "Lebensmittelkonzerne"), "economic_4": ("Industrie", "Industrie"),
    "economic_5": ("Magnats du pétrole", "Ölbarone"), "economic_6": ("Banquiers", "Bankiers"),
    "media_1": ("Artistes", "Künstler"), "media_2": ("ONG", "NGOs"), "media_3": ("Compagnie de téléphone", "Telefongesellschaft"),
    "media_4": ("Journaux", "Zeitungen"), "media_5": ("Radio", "Radio"), "media_6": ("Télévision", "Fernsehen"),
    "military_1": ("Guérilleros", "Guerillas"), "military_2": ("Milice", "Miliz"), "military_3": ("Mercenaires", "Söldner"),
    "military_4": ("Police", "Polizei"), "military_5": ("Infanterie", "Infanterie"), "military_6": ("Généraux", "Generäle"),
}

_EVENTS = {
    "event_nobel_peace_prize": (
        "Cessez-le-feu : lorsque vous provoquez des troubles civils, votre agent X n’est pas éliminé ; il part en congé.",
        "Waffenstillstand: Wenn du Unruhen auslöst, wird dein Agent X nicht ausgeschaltet, sondern geht in den Urlaub.",
    ),
    "event_olympic_games": (
        "Détente : remettez en jeu un agent éliminé, en congé plutôt qu’au quartier général.",
        "Entspannung: Bringe einen ausgeschalteten Agenten zurück ins Spiel – in den Urlaub statt ins Hauptquartier.",
    ),
    "event_live_benefit": (
        "Lutte d’influence : au lieu de votre action normale, recrutez le groupe du dessus de la défausse, dans la limite de population.",
        "Einflusskampf: Rekrutiere statt deiner normalen Aktion die oberste Gruppe des Ablagestapels, im Rahmen der Bevölkerungsgrenze.",
    ),
    "event_nuclear_escalation": (
        "Lutte d’influence : au lieu de votre action normale, défaussez tous les groupes militaires en jeu, dans l’ordre de votre choix.",
        "Einflusskampf: Wirf statt deiner normalen Aktion alle Militärgruppen im Spiel ab, in einer Reihenfolge deiner Wahl.",
    ),
    "event_space_race": (
        "Détente : regardez les trois prochaines cartes objectif et remettez-les dans l’ordre de votre choix.",
        "Entspannung: Sieh dir die nächsten drei Zielkarten an und lege sie in beliebiger Reihenfolge zurück.",
    ),
    "event_summit_meeting": (
        "Lutte d’influence : révélez l’identité de l’agent X adverse.",
        "Einflusskampf: Decke die Identität des gegnerischen Agent X auf.",
    ),
}

_AGENT_KEY = {1: "master", 2: "deputy", 3: "double", 4: "analyst", 5: "assassin", 6: "director"}


def description(card_id: str, lang: str) -> str:
    table = _FR if lang == "fr" else _DE
    idx = 0 if lang == "fr" else 1
    if card_id in _EVENTS:
        return _EVENTS[card_id][idx]
    if card_id.startswith(("cia_", "kgb_")):
        return table[_AGENT_KEY[int(card_id.split("_")[1])]]
    if card_id.startswith("obj_"):
        return table["nation"]
    return table[card_id.split("_")[0]]


def cards(lang: str) -> dict:
    idx = 0 if lang == "fr" else 1
    return {cid: {"name": names[idx], "description": description(cid, lang)} for cid, names in _NAMES.items()}
