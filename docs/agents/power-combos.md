# True Blue and what is left of the combo engine: notes for agents

One combo is in the game, Aurora's and Sunborn's True Blue (`combo/TrueBlue`). What the player sees:
[power-combos.md](../power-combos.md). Volume One's twenty-four went in January 2027, with the glow, the window and the camera they shared: how
they were made is in [their notes](../volume-one/notes/combos.md), and the code in commit `73bb94f4`.

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## What `combat/PowerCombos` still does

- **Who may take part, and when:** `partners(player, other)` (any player who isn't a foe), `ready` (not in their own Super, a Vibe vision or
  another combo), `enabled`/`toggle` (Shift + C), the shared cooldown (`rest`, `readyAt`, `resetCooldown`). It outlasts a logout: a relog used
  to skip it.
- **Moving a body along a path:** `glide` hands a player's client the next point (`GlidePayload`; `still` when it ends), `hover` holds a flying
  one up (never a bare `setNoGravity`: it is saved), `move` anything else. `later` runs something a number of ticks on.
- **Framing a big body:** `body` is what to aim at on one of many parts (the Dragon's chest), `feet`, `width` and `height` frame it, held to 3.5 by
  5 from its feet. Art that goes round a foe reads these, never `getBbWidth`.
- **Root the players on the client's input, never with a speed attribute** (vanilla zooms the view as walk speed
  drops): `ComboClient.hold` zeroes movement input while the combo plays, and gives up ten ticks after it should have
  ended even if the end packet is lost.
- **One viewer's outline** is `ForcedGlowMixin` (`shouldEntityAppearGlowing`) and `GlowColourMixin` (`getTeamColor`); Space-Time's awakening
  vision uses it (`VisionReach`).
- **Client state counts its own ticks.** `network/ClientCombo` advances only when the game isn't paused, so the cooldown ring pauses with the
  game; the server resends only on a change.

## True Blue (Aurora and Sunborn)

The user, December 23, 2026: "Aurora and Sunborn cannot have interactions unless they want a very powerful destructive beam
(Can destroy blocks)". So **the two powers have no reaction of any kind**: `sunborn/Light` once bent through an Aurora's
Field Lens and Curtain, and that is gone (`SunbornGameTests.lightGoesStraightThroughAnAurorasLensAndCurtain`). Never add
one back. An admin can let two players have Aurora, or Sunborn: whoever presses takes the nearest hand held out
(`TrueBlue.held`), the one their screen shows. Their combo is `combo/TrueBlue`:

- **It is a class of its own,** played on no foe. It uses the combo key (`ComboPayload.HANDS`), Shift + C, `PowerCombos.partners`, `ready`,
  `running` and the cooldown (`PowerCombos.rest`). The Guide, the console and `PowerBalanceGameTests` each ask for it by name.
- **Consent is two presses,** an `Offer` and a `take`. Nothing else starts it but the console.
- **`TrueBlueGeometry` holds the beats, the aim, the width and the strength,** read by the server (`bore`, `burn`), the
  bodies (`TrueBlueMotion`, `client/TrueBluePoses`) and the art (`TrueBlueArt`, drawn live from `ClientTrueBlue`, no
  `Piece`). Chapter One's own beam scene is the story's and separate.
- **Something can answer it in its own way** (`TrueBlue.Struck`, asked in `burn` before the hurt): the Navigator loses every
  coil and reels. Implement it on the entity; never test for the entity here.
- **The story teaches it early** (`reborn/ColdRoom.teaches`, asked by `wields`): in the ship's last hold at any level, at a story's
  wall of force that has never been torn (`QuestWalls.teaches`), and for good for whoever has `Deed.NAVIGATOR`.
- **A force field stops it, and only it breaks one** (`forcefield/Fields.met` and `burn`, asked each tick before `bore`): the beam's reach ends at the
  wall until its last skin goes ([force-field.md](force-field.md)).
- **What it may break is `TrueBlue.may`:** never `WITHER_IMMUNE`, a block entity, protected or story ground, or a stranger's
  block (`entropy/Surfaces.theirs`); `WorldMutationPolicy.canEdit` is asked last, at the real break. A refused cell is
  remembered for the run, so a claim mod is asked once. `BORES` caps a tick's work.
- **A body held in place for seconds is held by its own client** (`ComboClient.walkIn`, a velocity each client tick).
  `PowerCombos.glide` sends the gap as a velocity; a client running several ticks to a frame spends it on each of them,
  overshoots, and is then sent back further. A combo's few ticks hide it. Three seconds of it walked the Aurora out of the
  picture at 8 frames a second.
- **A `Radiance.column` looks about half as wide as it is told,** since it fades to its edge. One that has to match a hole
  is drawn at one and a half times the hole's radius. In your own view, which is inside it, it is narrowed to a shaft at
  your side, or the Aurora couldn't see what they aim at.
- **A console test that stops every combo sits in a batch of its own,** or it breaks the ones its neighbours are playing.
- Photograph it: `tools/new-powers-preview.init.gradle -Ppower=together "-Pscenes=k.*"`.
