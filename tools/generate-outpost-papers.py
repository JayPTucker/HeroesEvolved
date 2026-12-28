"""What the Bureau of Meridian Survey wrote down and hid: the chests of the new world's relay stations and of Noonday.

    py -3 tools/generate-outpost-papers.py

Writes data/heroesevolved/loot_table/chests/{relay,noonday}_*.json, for the containers tools/generate-outposts.py marks.
Every paper is also a story note (StoryDiscoveries.MERIDIAN_PAPERS lists title and author; OutpostGameTests checks that each
can drop). "The Noonday Readings" is the one that starts the countdown (flare/FlareWatch), so its last reading is "today",
whichever day that is. The papers may say flare; nobody in a town may, until the readings are found. Nobody who wrote them
has heard of the old world: no Company, no Eclipse, no city, no Sylar.

The sun is whole until the day it is struck (reborn/Girders), so nothing here may have known of it before. A chest is filled as it is
first opened: a relay station found before that day has QUIET in it instead of the trace and the order (flare/SunStruck).
"""
import importlib.util
from pathlib import Path

spec = importlib.util.spec_from_file_location('ruins', Path(__file__).with_name('generate-ruin-loot.py'))
ruins = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ruins)
item, book, named, pool, write = ruins.item, ruins.book, ruins.named, ruins.pool, ruins.write

# The night the players fell, which is the day before the sun is struck (or a few): both logs have it.
TORN = "Day 60. It tore again. Purple, from one side to the other, and things came down out of it, burning. Then it shut, as if it never had."

QUIET = book('Relay Log: Nothing to Report', 'Operator 14',
    "Day 1 at the set. They want to know if the sky means to tear again. I sit under it with a box and write down how loud it is. A quiet job. That's what they promised me.",
    "Day 19. Nothing. Sent it to Noonday. No answer.",
    "Day 40. Nothing. There are starlings on the mast. I've named them.",
    "Day 52. Nothing. Lost Geoffrey. Found Geoffrey.",
    TORN + "\n\nI finally have something to report, and nobody at Noonday is picking up.")
LOG = book('Relay Log: The Noon Trace', 'Operator 14',
    TORN + "\n\nSent it to Noonday. No answer.",
    "Day 61. A bang that put me on the floor. Then a light went over, so bright I saw the bones of my hand, and it went into the sun. Every needle in the hut went with it.",
    "There's a dark line across the face of it now, like a cut that won't close. The trace is up, and always from the same place. Sent that to Noonday. No answer.",
    "Day 62. Every radio for miles hisses at noon. Lamps dip. The pump ran backwards. They ask me in town what it was, and I'm to say weather.",
    "Day 63. Did the sums on the back of a ration card. It isn't a spot. It's building to a flare, and we're what it's pointed at.",
    "Sent that to Noonday. Was told to check my sums.\n\nI have checked my sums.")
ORDER = book('Standing Order 9', 'The Director',
    "TO ALL RELAY STATIONS.\n\nWhat you record of the sun belongs to this Bureau. It goes to Noonday. It goes nowhere else.",
    "You will not say the word flare on the air, in a town, or in a letter home. Asked about the lights, the hiss or the lamps, you will answer: weather.",
    "A frightened town can't be moved and can't be helped. They are not to be told. This is a kindness. Do not mistake it for anything else.",
    "An operator who can't keep this order will be relieved of his post.\n\nNo one relieved has asked for it back.\n\nThe Director")
FOLDED = book('Folded Small, Under the Rug', 'Operator 14',
    "If you've found this you lifted the rug, so you're not one of theirs. They never look down.",
    "I drove batteries out to Noonday once. There are two fuel tanks behind the building. I rapped on both of them, for something to do. One's full. The west one rings like a bell.",
    "It has never held a drop. He comes and goes by it, the Director: a hatch on the fence side, a ladder, a passage, and out through his own wardrobe.",
    "They only watch the gate. Go and read what's on the desk, under the light. Then tell everybody. I was too frightened to, and I'm sorry.")
RECOVERY = book('The Recovery Book', 'Recovery Party 2',
    "CRATER 1. Reported as a meteor, violet. No stone. Glass at the bottom, still warm, in the shape of somebody lying down.",
    "CRATER 4. No stone. Footprints that start in the middle and walk out. Whoever it was stopped at the rim, both feet together, to look at the view.",
    "The Director says they aren't meteors and never were. They were people, and they came through the tear in the sky. He wants to know what sort of person walks away from that.",
    "Orders: bring one in. Unharmed, if it can be done. The rooms below are ready.\n\nWhat do you feed a person who fell out of the sky? I've put in for blankets and soup.")
WATCH = book('Night Watch', 'Sgt. Ames',
    "GATE. One warning each. After that it's trespass. Deer don't get a warning, Hobbs, because deer aren't trespassing.",
    "Nobody goes below who isn't on the list. No, you can't see the list. I asked to see the list.",
    "The light in the hall doesn't go out at night. I asked about that too. Same answer as the list.",
    "If you hear a ladder of an evening, over by the tanks, you did not hear a ladder.")
READINGS = book('The Noonday Readings', 'Bureau of Meridian Survey',
    "NOONDAY OBSERVATORY\nFor the Director only\n\nSubject: the wound on the sun, first seen the day it was struck. By what, nobody will sign for.",
    "It has opened wider every day since. Output is up on every instrument we have, and on three we built because we didn't believe the others.",
    "When the trace crosses the red line, the sun will flare, and this world will be in front of it. From that crossing we have weeks, not months. We've run it two hundred and eleven times.",
    "The trace crossed the red line today, at noon.\n\nIt has begun.",
    "Recommended by all staff, and signed by all staff: tell them. Tell everyone, now, while there's time to dig.\n\nReturned by the Director. One word on it.\n\nNo.")
UNSENT = book('Not To Be Sent', 'The Director',
    "They want me to tell the towns. So I'll write down what I'd say, and then I'll put it in a drawer.",
    "I'd say that I've known since the day it was struck. That there's no cellar deep enough, and I went and looked. That I let you go on hanging out your washing.",
    "And I'd say this: people came down out of that tear, alive. We have the holes they made and nobody in them.",
    "Anybody who can fall that far and walk away can do something about a sun. I'll have them in a room under my feet before it comes. I don't need the towns to help. I need them not to watch.")
QUILL = book('From the Mirror Deck', 'L. Quill, glazier',
    "I polish the big mirror, mornings, before the sun's on it. You'd think they'd tell the man who polishes it what it's for.",
    "It maps noon, they said. On a clear day you can see chimneys from up here. I count them. Nobody down there knows to look up.",
    "Then somebody left a door open, and I saw what lands on that table of theirs. I know what noon looks like. That's not noon.",
    "Whoever comes up here next: that's my savings and my good cloth. Give it a wipe for me. Somebody ought to see it coming.")

MAP = {'type': 'minecraft:item', 'name': 'minecraft:map', 'functions': [
    {'function': 'minecraft:exploration_map', 'destination': 'heroesevolved:noonday', 'decoration': 'minecraft:red_x', 'zoom': 2, 'search_radius': 10, 'skip_existing_chunks': False},
    {'function': 'minecraft:set_name', 'name': 'Dispatch Route: Noonday', 'target': 'item_name'}]}
one = lambda entry: pool([entry])
STRUCK = {'condition': 'heroesevolved:sun_struck'}
after = lambda entry: pool([entry]) | {'conditions': [STRUCK]}
before = lambda entry: pool([entry]) | {'conditions': [{'condition': 'minecraft:inverted', 'term': STRUCK}]}

INSTRUMENTS = [item('minecraft:redstone', 5, 2, 6), item('minecraft:copper_ingot', 4, 2, 5), item('minecraft:paper', 4, 2, 6), item('minecraft:glass_pane', 2, 2, 4),
               item('minecraft:clock', 1), item('minecraft:compass', 1), item('minecraft:spyglass', 1), item('minecraft:iron_ingot', 3, 1, 4)]
FOOD = [item('minecraft:bread', 5, 1, 4), item('minecraft:baked_potato', 4, 2, 5), item('minecraft:cooked_beef', 3, 1, 3), item('minecraft:apple', 3, 1, 4), item('minecraft:mushroom_stew', 1)]
KIT = [item('minecraft:iron_ingot', 4, 2, 5), item('minecraft:leather', 3, 1, 4), item('minecraft:iron_helmet', 1), item('minecraft:iron_boots', 1), item('minecraft:shield', 1),
       item('minecraft:gunpowder', 3, 2, 5), item('minecraft:bread', 3, 1, 3), item('minecraft:torch', 3, 4, 10)]


def main():
    # -------------------------------------------------------------------------------------------- the relay stations
    write('relay_findings', [before(QUIET), after(LOG), after(ORDER), one(MAP), pool(INSTRUMENTS, lo=2, hi=4)])
    write('relay_findings_left', [before(QUIET), after(LOG), after(ORDER), one(MAP), pool(INSTRUMENTS, lo=1, hi=3)])
    write('relay_hidden', [one(FOLDED), pool([item('minecraft:gold_ingot', 3, 2, 5), item('minecraft:emerald', 3, 2, 5), item('minecraft:ender_pearl', 1, 1, 2)], lo=1, hi=2)])
    write('relay_stores', [pool(FOOD, lo=2, hi=4), pool([item('minecraft:coal', 4, 3, 8), item('minecraft:string', 2, 1, 4), item('minecraft:torch', 4, 4, 12), item('minecraft:iron_ingot', 2, 1, 3)], lo=1, hi=3)])
    write('relay_deck', [pool([item('minecraft:spyglass', 2), item('minecraft:lightning_rod', 1), item('minecraft:copper_ingot', 3, 3, 8), item('minecraft:iron_pickaxe', 1), item('minecraft:bread', 3, 1, 2)], lo=2, hi=3)])
    # -------------------------------------------------------------------------------------------- Noonday
    write('noonday_readings', [one(READINGS)])
    write('noonday_director', [one(UNSENT), one(ORDER), pool([item('minecraft:diamond', 2, 1, 3), item('minecraft:emerald', 4, 4, 10), item('minecraft:gold_ingot', 4, 3, 7), item('minecraft:golden_apple', 1)], lo=2, hi=3),
                               pool([item('minecraft:ink_sac', 2, 1, 3), item('minecraft:paper', 3, 2, 6), item('minecraft:clock', 1)], lo=1, hi=2)])
    write('noonday_recovery', [one(RECOVERY), pool([item('minecraft:amethyst_shard', 2, 1, 4), item('minecraft:glass_bottle', 3, 1, 3), item('minecraft:iron_shovel', 1), item('minecraft:tinted_glass', 1, 1, 2)], lo=2, hi=3)])
    write('noonday_stores', [pool(FOOD, lo=2, hi=4), pool(INSTRUMENTS, lo=1, hi=3), pool([item('minecraft:white_wool', 2, 2, 5), item('minecraft:mushroom_stew', 1)], lo=1, hi=1)])
    write('noonday_lockers', [one(WATCH), pool(KIT, lo=3, hi=5)])
    write('noonday_tower', [pool(INSTRUMENTS, lo=2, hi=4), pool(FOOD, lo=1, hi=2)])
    write('noonday_mirror', [one(QUILL), pool([item('minecraft:emerald', 3, 3, 8), item('minecraft:gold_nugget', 3, 6, 16)], lo=1, hi=2), one(named('minecraft:white_carpet', "Quill's Good Cloth"))])


if __name__ == '__main__':
    main()
