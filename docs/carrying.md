# Carrying mobs and players

Sneak and right-click a nearby entity to pick it up. Sneak and right-click a clear block face to set
it down. An animal is picked up with an empty hand even when another mod (Carry On, or a mod that adds animals)
also answers that click; with something in your hand, that item's own use on the animal comes first. A carried player can press Sneak to get free. Flight's Skyhook uses the same system for
grabs, gentle releases and throws, and to carry a foe 48 blocks up before spinning and throwing them.

You can open and cross a Vibe breach with a mob or player in your arms. They stay in your arms
when you step out, including through a link between dimensions.

## How things are held

What you carry is held in front of you, in your arms, and is drawn where your arms actually are.

| What | Hold | Looks like |
| --- | --- | --- |
| A person: a player, villager, illager, witch, zombie, skeleton or piglin | **In your arms** | A bridal carry. They lie back across both arms, head toward your left shoulder and knees over your right arm. A carried player's arm goes up around your neck. Your arms reach forward under them. |
| Anything else your size or smaller (up to 1 block wide and 2.1 tall): a pig, sheep, cow, cat, chicken | **Against your chest** | Held in both arms, facing your left. |
| Bigger, up to 2 blocks wide and 3 tall (such as a horse) | **Overhead** | **Only Flight's Skyhook** has the strength. It goes up over your head, arms raised. |

Your own hands can't pick up anything bigger than you, and you get a "Too big to carry" message
when you try. Iron golems are too heavy to carry, even with Skyhook. Bosses, Sylar included, can't be carried
at all. Left-handed carriers are mirrored.

While you carry something your body turns with your view. The cargo model follows your position and
facing every frame, including during flight. You can look down to see cargo in your arms in first person.
You can still click the ground to set it down, mine and use items.

During Flight, speed level 1 keeps you upright. Above level 1, you ease into the normal horizontal flying
pose with your arms still supporting the mob. Your cargo follows the same pitch and bank through acceleration,
turns and Skyburst, then returns upright with you when you brake to a hover.

A carried player's camera is where their head is drawn, in front of your left shoulder. It follows your smoothed
position and facing every frame (`mixin/CarriedCameraMixin`), the same way their body is drawn, so it doesn't
jolt when you turn or walk.

## Rules

The carrier, an invisible anchor and the cargo form one vanilla passenger chain. Clients work out
the seat from their local copy of the carrier. The anchor syncs both endpoints and the hold so clients
can attach cargo as soon as both entities are in view. A carried player keeps their view direction and can't steer.

- **Pickup** checks reach, solid cover, size and ownership on the server. Ordinary pickup reaches 4
  blocks; Skyhook reaches 7.
- Someone else's pet or tamed horse can't be picked up; only its owner can carry it. You also can't pick up
  animals where you may not interact (spawn protection, or a claim mod that blocks interacting there). A viber
  walking in a vision can't carry anything.
- An occupied carrier or cargo can't be picked up again, and circular or stacked carry chains are
  rejected. A set-down attempt that fails leaves the carry as it was.
- Cargo in your arms stays within your own height, so it only comes loose if you crawl under
  something chest-high. An overhead lift needs the space above your head. Released cargo is put on
  the ground just in front of you, or at the nearest safe spot.
- **Cleanup:** death, disconnects and ordinary dimension changes clean up both sides of a player carry, and so
  does dismounting, the anchor disappearing, or something else changing the mount.
  - External teleports and new vehicles keep their position and control.
  - Gravity, collision, invulnerability and mob AI return to their previous values.
  - A carry saved mid-way records the original values, so a reloaded entity doesn't keep its
    temporary protection.
- Server shutdown releases every carry before saving. Forced releases give a short Slow Falling
  cushion; intentional throws keep their launch speed.

## Verification

```bash
./gradlew build
./gradlew runGameTestServer --init-script tools/rewind-gametest.init.gradle
./gradlew runClient --init-script tools/carry-preview.init.gradle
./gradlew runClient --init-script tools/flight-carry-preview.init.gradle
```

Fifteen carry gametests use real server players. They cover:

- Ownership in both directions.
- Movement and turning without repeated player teleports, and view clearance.
- Placement, and external dismounts and mounts.
- Lifecycle cleanup, restoring the original state, and recovering saved state.
- The size limits (a pig in your arms, a horse overhead with Skyhook) and iron golems refused even by Skyhook.
- Pickup of animals still working when another mod cancels the same sneak-click first.
- The bridal hold, with the carried player's head in front of your left shoulder.

The preview captures both viewpoints, plus third-person shots of the bridal and chest holds, under
`build/carry-preview/screenshots/`.
The Flight carry preview captures villagers and pigs through hover, acceleration, fast flight, turns,
first person, Skyburst and braking in `build/flight-carry-preview/screenshots/`.
