"""The overworld ruins' chests: what people left in them over a hundred and three years.

    py -3 tools/generate-ruin-loot.py

Writes data/heroesevolved/loot_table/chests/<table>.json for every ruin (see KINDS in generate-scattered-ruins.py) and
the shared pool of tales, ruin_tales.json. Each table is ordinary scavenging plus the written tales of the people who
lived there; a few tales from later decades turn up in any of them. Claire's own days are not here: ClaireJournals
(story/ClaireJournals) holds them and ClaireLoot puts the next one each player has not found into these chests.
isaac_studio.json is written by hand and left alone.

Every tale here is also a story note (StoryDiscoveries.RUIN_TALES lists title and author); StoryNoteGameTests checks
that each one can drop. Pages stay under about 230 characters so a page never runs off the bottom of the book.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TABLES = ROOT / 'src/main/resources/data/heroesevolved/loot_table/chests'
PAGE = 236


def item(name, weight=1, lo=1, hi=1, extra=()):
    functions = list(extra)
    if hi > 1:
        functions.insert(0, {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}})
    entry = {'type': 'minecraft:item', 'name': name, 'weight': weight}
    if functions:
        entry['functions'] = functions
    return entry


def book(title, author, *pages, weight=1):
    for page in pages:
        assert len(page) <= PAGE, f'{title}: a page of {len(page)} characters runs off the page: {page[:40]}...'
    assert len(title) <= 32, title
    return item('minecraft:written_book', weight, extra=[
        {'function': 'minecraft:set_book_cover', 'title': title, 'author': author, 'generation': 3},
        {'function': 'minecraft:set_written_book_pages', 'pages': list(pages), 'mode': 'replace_all'}])


def named(name, label, lore=None, weight=1):
    extra = [{'function': 'minecraft:set_name', 'name': label}]
    if lore:
        extra.append({'function': 'minecraft:set_lore', 'lore': [{'text': lore, 'italic': True, 'color': 'gray'}], 'mode': 'replace_all'})
    return item(name, weight, extra=extra)


def pool(entries, rolls=1, chance=None, lo=None, hi=None, name=None):
    p = {}
    if name:
        p['name'] = name
    p['rolls'] = {'type': 'minecraft:uniform', 'min': lo, 'max': hi} if lo is not None else rolls
    if chance is not None:
        p['conditions'] = [{'condition': 'minecraft:random_chance', 'chance': chance}]
    p['entries'] = entries
    return p


def table(value, chance, name):
    return pool([{'type': 'minecraft:loot_table', 'value': f'heroesevolved:chests/{value}'}], chance=chance, name=name)


def write(name, pools):
    path = TABLES / f'{name}.json'
    path.write_text(json.dumps({'type': 'minecraft:chest', 'pools': pools}, indent=2) + '\n', encoding='utf-8', newline='\n')
    print('wrote', path.relative_to(ROOT))


# ===================================================================================================== the year of
# The first year, from the street. These three were the house ruins' only notes before; their words are unchanged.
FIRST_YEAR = [
    book('To Whoever Finds This', 'A neighbor',
         "We waited three days for the rescue trucks. The radio said Primatech had shelters.\n\nNobody came for this street.",
         "The well behind the Garcias' place is still clean. Take what you need. We won't be back for it."),
    book('Day 9', 'Unsigned',
         "The ash falls like snow that never melts. Mira coughs at night.",
         "Today the sun went black for an hour and the birds stopped singing. When it came back, my hands were warm.\n\nI don't know what that means. I'm afraid I do."),
    book('The Men in Suits', 'R.',
         "They came in black cars the week before it happened. Men in suits, asking which of us had been feeling strange.",
         "Old Mrs. Kim said she could hear what people were thinking. They took her somewhere.\n\nI hope it was somewhere kind."),
]

RATION_BOOK = book('Ration Book, Second Winter', 'The Okafors',
    "Week 1. Flour: half the sack. Beans: 11 tins. Apples from the Garcia trees, dried: 2 jars. Candles: 6. Ada is counting with me so she learns.",
    "Week 9. Flour gone. We trade the good coat to the Pruitts for a sack of potatoes. Ada says the coat was ugly anyway. She's right.",
    "Week 14. Snow to the windowsills. Ada's tooth came out. We gave it to the Tooth Fairy, who pays in raisins this year, and is sorry.",
    "Week 20. Thaw. Green at the bottom of the garden. We made it. Writing that down so I believe it.")

# ================================================================================================== the businesses
PUMP_LOG = book('Pump Log', 'Dale, night shift',
    "5:40 PM. Black sedan, pump 2, topped off. Man in a suit and horn-rimmed glasses paid cash, exact. Told me to close up and go home to my family.",
    "5:52. Thought about it. Didn't. Who closes a station at six on a weekday?\n\n6:14. The windows came in.",
    "Day 4. No power. Pumped the tanks by hand for anybody with a jar. Told them it was free. Seemed wrong to charge for the end of the world.",
    "Day 30. Tanks dry. Sleeping in the back. If the man in the glasses comes back I want to ask him how he knew.")

WAYPOINT = book('Waypoint: Odessa East', 'Convoy lead, K. Raines',
    "Overnight at the old filling station on the Odessa road. Canopy half down, store sound enough. No fuel here since before my grandfather. Good sightlines. Mark it.",
    "Asset in the second truck quiet all day. She asked where we're taking her. I said somewhere safe, which is what the card says to say.",
    "Locals watched us from the treeline at dusk. Nobody came close. They know the drones. Doubled the watch anyway.",
    "Note for whoever runs this route next: the old woman in the farmhouse west of here keeps a dog that does not like us. Go round.")

ON_THE_HOUSE = book('On the House', 'Mae, Sunrise Diner',
    "We were open twenty-four hours for thirty-one years. I wasn't going to let a little thing like the end of the world close us.",
    "No power, so the grill's a fire in a barrel out back. No coffee, so it's hot water with a spoon of chicory and we call it coffee. Nobody has complained once.",
    "The Webers' boy washes dishes for his supper. Pastor Doyle says grace over the beans for anybody who wants it, and for the ones who don't.",
    "Third winter. Last of the flour. I'm writing ON THE HOUSE on the door in paint. When we're out, we're out, but nobody pays in here again.")

REGISTER = book('The Chapel Register', 'Pastor E. Doyle',
    "We read the names every Sunday, all of them, the ones we know are gone and the ones we only fear for. It takes longer every week.",
    "Kim, Sun-hee. Garcia, Luis and Rosa. Pruitt, J. Weber, Annelise. The Henderson boys. Mrs. Okafor's sister, who was visiting from Lubbock.",
    "Somebody asked me why God let it happen. I said I didn't know, and that I'd stay with them while we didn't know together.",
    "The chapel bell is gone; men in a black truck took it for the metal. We ring a pot lid now. It carries further than you'd think.")

GRACE = book('When the Sun Goes Dark', 'R. Doyle',
    "Father called it grace. Every tenth day the sun goes out at noon, and when it comes back, sometimes one of us has been given something.",
    "The Albright girl can mend a broken bowl by holding it. The miller hears the wind before it changes. Father said gifts are for giving away.",
    "The men in suits call them assets. They came for the Albright girl in the spring and her mother hid her in our crypt for a week.",
    "I am writing this down because Father is old now. If you are gifted and you are reading this in our chapel: you are welcome here. You are not an asset.")

UNDER_THE_DOOR = book('Notes Under the Door', 'Apt. 3B',
    "Slid under 3B, day 2: Do you have water? We have a baby. -2A\n\nUnder 2A, same day: Two jugs outside your door. -3B",
    "Under 3B, day 6: The stairwell lights are out. Mr. Ortiz fell. He's okay. Can you look in on him tomorrow? -2A\n\nDone. He wants cards. -3B",
    "Under 3B, day 19: We're going north with the Okafors. Thank you for everything. We will never forget this building. -2A",
    "Kept all of these. Building's quiet now. Mr. Ortiz and I play gin rummy at four and he cheats and I let him. -3B")

GRANDMA_SAYS = book('Grandma Says', 'Lina, age 9',
    "Grandma says there was a city here with lights on all night, and you could buy ice cream in a paper cup, and nobody had a cow.",
    "She says the big building with the tree in it was where they made medicine. She says something went wrong there and the sky turned white.",
    "She says she was eleven, and her mother pulled her into the cellar, and when they came out the city was gone. I asked where it went. She cried.",
    "I'm going to write down everything Grandma says, so when she's gone, somebody still knows. That's what she did for her grandma, she said.")

# ============================================================================== later decades: any ruin's tales
THE_GIRL_AT_THE_RIVER = book('The Girl at the River', 'Teo',
    "I was seven. A wolf came out of the trees at the river and a girl with yellow hair got between us. It bit her arm to the bone. I watched it close.",
    "She left that night. My mother never said her name again. I never forgot her face, so I can tell you this: last spring she walked through our market.",
    "Same face. Same yellow hair. I am forty-six years old and she is still sixteen. She saw me and she smiled, and held up her arm, where the wolf had her.",
    "If you meet her, be kind to her. I think she has been walking a long time, and I think she remembers everyone.")

STARFALL = book('Starfall Night', 'J. Pell',
    "Every tenth night the stars fall, the night before the sun goes dark. Most burn out up high. Last night one came down in the west field.",
    "It left a hole you could lose a cow in, still hot, and a lump of glassy green rock in the bottom that hummed when I put my hand near it.",
    "The suits came at dawn with a cart and a paper that said the field was theirs now. My grandfather's field. They dug out the rock and left the hole.",
    "My boy says next time he's getting there first. He's twelve. I told him no. I am going to be there first myself.")

WHAT_THEY_PAY = book('What the Company Pays', 'Unsigned',
    "They pay in emeralds. A pouch of them, more than a year's wool. All you have to do is tell them who in the village got a gift at the last dark sun.",
    "I told them about the Haskell boy. He could make a lantern of his hands. He used to light the way home for the little ones after dark.",
    "They took him in the night. His mother still leaves the door open. I bought a cow with the emeralds and the cow died in the spring.",
    "I am leaving this here because I can't say it out loud in the village. I'm sorry, Davey. I'm so sorry.")

ROAD_NOTES = book('Road Notes', 'Wen, peddler',
    "North road: the walled village trades wool for salt and does not want to hear about the Company. East road: the river village, kind people, wolves.",
    "Old Odessa: trees through the streets and stone underfoot. Good scavenging, bad sleeping. Things fall down in there at night.",
    "Don't follow the stairs down into the hill under the big ruined building. The steps are full of bones and there's a round iron door at the bottom.",
    "If you find a cabin with a sign that says TAKE WHAT YOU NEED: do. Then leave something. That's the rule. I don't know who made it but I keep it.")

LATER_TALES = [THE_GIRL_AT_THE_RIVER, STARFALL, WHAT_THEY_PAY, ROAD_NOTES]


# ================================================================================================== scavenging
def household(weight=1.0):
    return [item('minecraft:bread', 10, 1, 3), item('minecraft:coal', 8, 1, 4), item('minecraft:stick', 8, 2, 6),
            item('minecraft:iron_nugget', 6, 1, 5), item('minecraft:torch', 5, 1, 4), item('minecraft:string', 5, 1, 3),
            item('minecraft:apple', 6, 1, 2), item('minecraft:leather', 4, 1, 2), item('minecraft:bone', 4, 1, 3),
            item('minecraft:glass_bottle', 3, 1, 2), item('minecraft:paper', 4, 1, 3)]


def ordinary(name, stuff, own, journals=.25):
    """Scavenging, then one of this place's own tales (or none), then sometimes a later tale or an Odessa journal."""
    pools = [pool(stuff, lo=2, hi=5), pool(own + [{'type': 'minecraft:empty', 'weight': max(1, len(own) // 2)}])]
    pools.append(table('ruin_tales', .35, 'heroesevolved:ruin_tales'))
    pools.append(table('survivor_journals', journals if name != 'ruins_house' else .4, 'heroesevolved:survivor_journals'))
    write(name, pools)


def main():
    write('ruin_tales', [pool(LATER_TALES)])

    ordinary('ruins_house', household(), FIRST_YEAR + [RATION_BOOK])
    ordinary('ruins_gas_station', [
        item('minecraft:coal', 8, 2, 6), item('minecraft:string', 5, 1, 4), item('minecraft:iron_nugget', 8, 2, 7),
        item('minecraft:leather', 4, 1, 3), item('minecraft:glass_bottle', 6, 1, 3), item('minecraft:paper', 5, 1, 4),
        item('minecraft:map', 2), item('minecraft:compass', 1), item('minecraft:dried_kelp', 6, 2, 5),
        item('minecraft:cookie', 4, 1, 4)], [PUMP_LOG, WAYPOINT])
    ordinary('ruins_diner', [
        item('minecraft:bread', 8, 1, 3), item('minecraft:bowl', 6, 1, 3), item('minecraft:glass_bottle', 6, 1, 3),
        item('minecraft:sugar', 5, 1, 4), item('minecraft:cocoa_beans', 3, 1, 3), item('minecraft:cookie', 5, 2, 6),
        item('minecraft:pumpkin_pie', 2), item('minecraft:coal', 4, 1, 3), item('minecraft:paper', 3, 1, 2)],
        [ON_THE_HOUSE])
    ordinary('ruins_chapel', [
        item('minecraft:candle', 8, 1, 4), item('minecraft:white_candle', 5, 1, 3), item('minecraft:paper', 6, 1, 4),
        item('minecraft:bread', 5, 1, 2), item('minecraft:white_wool', 4, 1, 3), item('minecraft:feather', 4, 1, 3),
        item('minecraft:ink_sac', 3, 1, 2), item('minecraft:poppy', 3, 1, 3), item('minecraft:book', 2)],
        [REGISTER, GRACE])
    ordinary('ruins_apartments', household() + [item('minecraft:white_bed', 1), item('minecraft:painting', 2)],
             [UNDER_THE_DOOR, GRANDMA_SAYS])

    # The Bennet house: the note Claire left her father on her third day up, his other glasses, the dog's lead.
    write('bennet_house', [
        pool([book('Dad', 'Claire',
                   "Dad,\n\nI woke up. Sixty-one years, the counter said. I came home because I didn't know where else to go. The garage burned. There's an oak tree in it now.",
                   "Your other glasses were on the kitchen table, folded, the way you leave them when you're home. Same dust on them as on everything. I put them in here with this.",
                   "So you didn't come back. Or you came back and were careful, which would be like you. You always said if you lose the date, count the days. So I'm counting.",
                   "If you ever come home: I'm okay. I'm always okay. I'm out there.\n\nLove,\nClaire\n\nP.S. Mr. Muggles' lead was still on its hook. It's in here too. I couldn't leave it hanging there.")]),
        pool([named('heroesevolved:horn_rimmed_glasses', "Dad's Other Glasses", 'Found folded on the kitchen table')]),
        pool([named('minecraft:lead', "Mr. Muggles' Lead", 'Worn soft where a small hand held it')]),
        pool([item('minecraft:yellow_dye', 3, 1, 3), item('minecraft:bread', 4, 1, 3), item('minecraft:cookie', 3, 2, 6),
              item('minecraft:pink_wool', 2, 1, 3), item('minecraft:paper', 2, 1, 4)], lo=2, hi=4),
    ])

    # Claire's refuge: what she kept. Her journals are added by ClaireLoot, three at a time.
    write('claire_refuge', [
        pool([item('minecraft:candle', 6, 1, 3), item('minecraft:dried_kelp', 4, 2, 5), item('minecraft:sweet_berries', 6, 2, 6),
              item('minecraft:paper', 6, 2, 5), item('minecraft:string', 4, 1, 3), item('minecraft:poppy', 3, 1, 3),
              item('minecraft:white_wool', 2, 1, 2), item('minecraft:red_wool', 2, 1, 2), item('minecraft:map', 2),
              item('minecraft:spyglass', 1), item('minecraft:book', 3)], lo=3, hi=5),
        pool([named('minecraft:writable_book', 'Spare Pages', 'Claire kept a few blank ones for whoever came next')], chance=.5),
    ])


if __name__ == '__main__':
    main()
