# Company agents

The Company's agents first appeared in the earlier Night Three mission. They remain available as
`heroesevolved:company_agent` entities. The look, lines and numbers are original game adaptations.

## Guards

A guard stands a post and stays near it, going no more than ten blocks after anyone. He turns on any
stranger he can see within sixteen blocks (anyone in survival or adventure), says so once, and shoots.

- **The shot is aimed, not instant.** He stops, raises the rifle to his shoulder, and a thin red line
  runs from the barrel toward you for most of a second (16 ticks). Then he fires. Two seconds later he
  can aim again.
- **Break his line of sight** while he is aiming and the shot never comes: he walks to find you
  again. **Move fast** and it may miss: at a sprint about half of his darts miss, and at anything
  faster than half a block a tick (Superspeed, fast Flight) most of them do.
- **Up close** (within two and a half blocks) he puts the rifle down and hits you with it.

### Armed guards in the present

Outside the past a guard carries TaCZ guns instead of the dart rifle: a **Glock 17** and the **Company Taser**
(see [weapons.md](weapons.md)). He aims the pistol the same way (stop, raise, red line), fires a pair of real
rounds, waits two seconds, and changes magazines when he runs dry. Come within seven blocks and he swaps to the taser:
one cartridge that locks you up for a second and a half, then back to the pistol while it recharges. Tased himself,
he does nothing until it wears off. If TaCZ can't make the guns he falls back to the dart rifle.

### At your door

The two agents who knock on doors ([company-notices.md](company-notices.md), "At your door") carry a **Nullifier** as
well as the Glock. Against anyone with a power the Nullifier comes first: one dampener round at a time, and once the
target's power is off (or against anyone without one) they go back to the Glock. While they wait for an answer or warn
you, the Nullifier is in their hand and pointed at you, not fired. The one who does the talking holds his notebook until
the trouble starts. Each drops his Nullifier when killed, and the one who talked drops his **Canvass Log**.

### In a raid

A home raid's agents ([company-notices.md](company-notices.md), "The raid") come kitted for it and fight as a squad:

| Kit | Carries | Does |
| --- | --- | --- |
| Rifleman | an M4A1 (reach 30), the taser | pairs from cover; one of a squad of three or more goes round the side |
| Nullifier gunner | a Nullifier besides the Glock and taser | dampener rounds first at anyone with a power |
| Field tech | a Glock, the taser and one Dampener pylon | kneels two seconds to set the pylon down (hit him to stop it) |
| Breacher | an MP5 (reach 18), the taser, two flashbangs | opens doors, smashes glass in his way, flashbangs anyone who hides |

They take cover (crouched behind a wall, a block and a half tall), come up or step out to fire, and get back down;
never more than half of them run for cover at once. In the open they strafe like skeletons. Up close (within 7 blocks)
they still switch to the taser.

### Holstered

A scene's guards can stand easy with their gun in a **holster on the right hip** (barrel down along the thigh, the grip
by his hand) and empty hands, until the trouble starts: then he draws, with the creak of leather and the click of the
slide. On the Last Day, Primatech's agents keep their pistols holstered all evening and draw the moment Peter and Sylar's
fight begins.

### Tranquilizer darts

Each dart that lands adds a dose of **Tranquilized** for ten seconds, and each dose makes you slower.
Another dart before it wears off deepens it. The **third dose puts you under**:

| Where you are | Going under |
| --- | --- |
| In the past (Night Three) | You are thrown back to the present, as lethal harm would. |
| Anywhere else | Blind and barely able to move for six seconds, weak for twelve. Agents leave you alone for ten seconds afterwards. |

Nobody dies of a dart. In the original Night Three encounter, Gray's telekinesis deflects darts
unless he is staggered, busy opening a pod, or inside the Suppressor's field.

## The Suppressor

The man in the gray suit carries no rifle and stands with his hands folded. Within **nine blocks** of
him **no power answers**, a player's or Gray's, through walls, as during the Eclipse. A slow ring of
grey motes on the floor marks the edge of his quiet, and trying to use a power inside it says why. Up
close he still hits you. Put him down and the quiet lifts at once.

His quiet was the **Haitian's necklace**: the first Suppressor killed in the world drops it, and no other Suppressor
ever does ([relics.md](relics.md)). Wearing it quiets your own power and hides you from the Company.

## In the past

An agent in the past is **non-lethal**: nobody from the present can kill anyone there. A blow that would
kill him puts him on the floor instead, out cold for the rest of the night. Out cold, he gives no
orders, takes no more blows, and his field (if he is the Suppressor) is gone. In the present, agents
are as mortal as anyone.

## Using them

```text
/summon heroesevolved:company_agent
/summon heroesevolved:company_agent ~ ~ ~ {role:"SUPPRESSOR"}
```

summon a guard and a Suppressor, standing watch where they appear. From code, `CompanyAgentEntity.create(type, level, role, position, yaw, nonLethal)`
returns an agent at his post that hasn't been added to the world yet, so a scene can tag him first.
Agents fire on any Sylar tagged `heroesevolved_loose`.

In the open world, agents come out on the Company's own errands when it notices a player: an investigator who asks
villagers questions, a convoy that takes a gifted villager, a raid with a Suppressor
([The Company notices](company-notices.md)). An agent on an errand stops only whom his operation says, and walks where it
sends him. Each errand also sends up drones (`company/CompanyDrone`, `heroesevolved:company_drone`): quadcopters that
watch by day and sweep searchlights at night, and that anyone can shoot down ([Drones](company-notices.md#drones)). A
drone is only ever launched by its operation (`CompanyOps.Op.launch`), so it isn't saved and has no summon of its own.
A Suppressor's quiet also switches off gifted mobs' powers (`Dampening.dampened` asks `SuppressorField`). `Tranquilizer.onGoingUnder` lets a place decide
what going under means there, and `Tranquilizer.onDeflect` lets a target turn darts aside.


The skins and the effect icon are drawn by `tools/GenerateCompanyTextures.java`:

```bash
java tools/GenerateCompanyTextures.java
```

`WeaponGameTests` covers armed guards shooting at range and tasing up close. `CompanyAgentGameTests` covers a guard seeing, aiming at and darting a stranger, darts deepening and the
third putting you under, fast movement making darts miss, agents going down instead of dying in the
past, and the Suppressor's quiet.
