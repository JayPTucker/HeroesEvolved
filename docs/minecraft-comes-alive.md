# Minecraft Comes Alive

Heroes Evolved works with **Minecraft Comes Alive** (MCA Reborn for NeoForge 1.21.1), the mod that turns villagers into
people with names, faces, families and homes. MCA is optional: the mod plays the same without it.

## What changes when MCA is installed

- **MCA's people are villagers to every power and event.** They can carry a gift, wake as guardians or turn renegade,
  melt down, overload, be carried to safety, be questioned by the Company, and be counted and remembered by their village.
- **People the mod brings in arrive as MCA's people.** Caravan drovers, travelling healers, refugee families, wanderers
  and the newcomers who move into a village's new houses get an MCA face, clothes and name, and keep any gift they carry.
  On the road, using a wanderer opens their dialogue box in place of MCA's menu; once they settle, MCA's menu is back.
  Someone who walks from
  one town to another ([How many live there](village-growth.md#how-many-live-there)) arrives as the same person.
- **Story scenes keep their own cast.** The people of Odessa (the Last Day, the Avenue, the vision, the bunker's
  sleepers, the Last Signal) aren't villagers at all: they are the mod's own civilians in everyday clothes, and MCA
  never touches them. The facility's captives stay ordinary villagers, so every scene plays as written; they look like
  vanilla villagers even when the rest of your world is human.
- **Powers show on MCA's people as on anyone.** Frost, fields, stuns and every other effect draw over their own faces and
  clothes. A Vibe echo of a person looks like that person, a carried person's name stays upright over them, and a
  shapeshifter who studies one takes **that person's** face, hair and clothes: each person is a form of their own in
  your library, kept through saves.
- **A village's mayor is one of MCA's people** ([The mayor](lasting-consequences.md#the-mayor)), chosen from its
  settled townsfolk (never an outlaw, cultist, mercenary, adventurer or child), keeping the name MCA gave them, with the
  sash drawn over their own clothes. Walking up to them for your thanks opens the mayor's dialogue box; afterwards
  using them opens MCA's menu as usual. A golden statue's fifth off applies however you trade with someone of that
  village, by crouching or through MCA's Trade button.
- **MCA founds no villages.** Villages and towns come only with the world
  ([Villages that grow](village-growth.md#only-the-world-makes-villages)). MCA used to make a village of any home its
  people lived in, with a name of its own. Now a family you bring home stays a family: they sleep, work, marry and raise
  children there as before, with no village round them. MCA's Blueprint can't start one either, and says so when you try.
  Villages MCA made before this stay as they are. In a generated village everything of MCA's works as usual.
- **Your MCA settings are respected.** If MCA is set not to replace villagers, in a dimension or a share of villages, the
  people Heroes Evolved brings in there stay vanilla too.

## Your start is the story's

Heroes Evolved decides how a new player begins: the Last Day in Odessa, then waking in a stasis pod in the bunker. So
with both mods installed, MCA's own start is switched off:

- **No "Who are you?" screen on your first join**, and no "Set your destiny!" or "Customize your player!" toast.
- **You look like an ordinary Minecraft player.** MCA only gives you a body of its own if you open its editor yourself
  (`/mca editor`, the limited editor, which only an operator can widen).
- **Nobody can choose where they start through MCA.** `/mca destiny` is refused, and even an operator who opens the
  destiny screen is not moved anywhere by it.

This is done in MCA's settings while the game runs; your MCA config file keeps its own values (MCA's chat-AI commands
save that file, and then write these settings into it too).

## Using a villager

| You do this | What happens |
| --- | --- |
| Use them | MCA's menu opens, as usual |
| Use someone in a [town of the new world](the-new-world.md#talking-to-people) | They talk in the dialogue box first. **Can we talk about something else?** opens MCA's menu |
| Use them holding what a guardian asked for | The favour is handed over, and the menu stays shut |
| Use them with a power that acts on touch | The power acts first, and the menu stays shut |
| Crouch and use them, with a power that can carry | You pick them up |
| Crouch and use them, otherwise | You trade with them |

## Adding MCA to an existing world

Villagers already in your world stay vanilla until an admin runs MCA's own command:

```
/mca-admin convertVanillaVillagers <radius>
```

Anyone it converts keeps their UUID, job, trades, reputation and gift. Anyone busy at that moment stays as they are, so
nothing in progress breaks: story casts, travellers, Company prisoners, couriers, and anyone being carried, melting down
or at the heart of a storm. Run the command again once they are free.
