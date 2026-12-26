# Stamina and balance

Every power spends one stamina bar. This page is the rulebook and the table; `tools/balance.py` holds the same
rules as code and writes `data/heroesevolved/power_balance.json` and the skill numbers in `skill_trees.json`.
Change a number there and re-run it, not here.

## The bar

- **Size:** 100 at Power Level 1, 4 more each level: 136 at Level 10, 156 at 15, 176 at 20.
  Leveling is the permanent max-stamina upgrade path for every power; it does not require a particular item or build.
- **Practice:** a move costs 4% less for every Power Level since it unlocked, up to 30% off (eight levels
  later). A Level 1 move is at the cap by Level 9; an ultimate that opened at Level 15 is 16% off at Level 19.
  The table's numbers below are full price; the HUD and menus show what you actually pay. Rank III's 10% stacks
  on top. Held drains (Freeze's per-second cost, flying) aren't discounted.
- **Recovery:** 3 a second at Level 1, 0.12 more each level (5.3 at Level 20), and **double** after five seconds
  without dealing or taking damage. It runs every tick, so the bar fills smoothly.
- **The pause:** spending stamina on a move stops recovery for 1.5 seconds. A fight is paid for out of the bar; the
  quiet afterwards refills it.
- **Held powers** drain a little every tick while they last. They don't restart the pause, so recovery works against
  a light drain (flying, Fade, Accelerate). Freeze and Between Seconds hold recovery while they run: nothing
  comes back until time moves again. Past an empty bar they don't stop: they over-exert (below).
- **Overexertion** with a move: hold Shift to use a move you can't afford, and pay in health, Weakness and Nausea.
- **Server config** (`energy` section): `baseEnergy`, `staminaPerPowerLevel`, `staminaRegenerationPerSecond`,
  `staminaRegenerationPerPowerLevel`, `staminaCalmRegenerationMultiplier`, `staminaRecoveryDelayTicks`, and
  `staminaCostScale` / `cooldownScale`, which multiply every cost and cooldown after the table.

## Over-exertion

Pushing a power past an empty stamina bar costs your body instead (December 2026).

- **Held powers keep going.** Anything you switch on and keep up (Flight and Tempest, Flame Flight, Between Seconds,
  Freeze, Superspeed's run, Cyclone, Wind Arms and Perception, Levitate and a held meteor, Maelstrom, the
  Meltdown Beam, the lightning stream, the palm flame, Quake's blast, the sonic channel, the cold stream, the ice ride,
  Fade and a reactor bubble, Read Mind and Puppet, the Vibe stream, a large or boss form, and an absorber's draw)
  keeps running when the bar is empty. Your body pays instead.
- **A heart and a half at a time, faster and faster.** The first goes a second and a half after the bar empties,
  then the gaps shrink each time (1.3 s, 1.1 s, 0.9 s and so on, never under 0.4 s). A power that pays once a second,
  like Flight, costs at most a heart and a half a second. From full health that is about six strains, a few seconds
  of pushing. Each strain also leaves Weakness II for 30 seconds. Armour, Resistance and absorption hearts don't help.
- **Nothing heals you while you strain.** Natural regeneration, Regeneration potions, a healer's touch, the
  Regeneration power and other mods' healing all wait until you let go, so pushing too long always ends low.
- **Stamina doesn't recover while you strain.** Let go of the power, or press its key again, and the strain stops at
  once; recovery starts again a second later.
- **What you see.** Your nose bleeds (everyone near sees it), and a red edge pulses at the edges of your sight. The
  lower your health, the further it closes in and the faster it beats.
- **It never kills.** Over-exertion never takes you below one heart. At one heart your body gives out: every held
  power ends, you drop to the ground (the fall doesn't hurt you), blind and unable to move, lie there about four
  seconds, then blink awake with Weakness II. Anything else can still hurt you while you are down.
- **A move you can't afford** (hold Shift) costs health, Weakness and Nausea as before. It never takes you below one
  heart either: a price that would knocks you out the same way.
- **Upkeep that isn't a power being pushed** still simply ends at an empty bar: a conjured coat or armour, the End
  portal offering and the Living Seal's altars.
- **Admins:** `/heroesevolved stamina collapse <players>` knocks someone out as over-exertion would, and
  `/heroesevolved stamina wake <players>` brings them round at once.

## The HUD

The bar sits over the hunger bar in your power's colour, with a notch every 20 stamina so costs can be read off it.
What a move just took stays as a pale chunk that shrinks away. While stamina recovers a glint runs along the fill
and the right-hand number shows the rate (`+4.2/s`, green when calm); right after a move a thin line under the bar
counts down the pause. A held power draws moving stripes at the end of the fill and shows what it takes and how
long that leaves (`-12/s  9s`). Under a fifth the frame pulses red, and a move refused for lack of stamina flashes
and shakes the bar. Full and idle, the numbers fade away.

The bar always takes the first row above the hunger bar. Anything else that stacks there (air bubbles, a horse's
hearts, the action bar text, and other mods' bars such as Iron's Spells' mana bar) moves up above it instead of
covering it. The ability keys stay in the top-left corner; Simple Voice Chat's group heads and FTB Ultimine's panel
move down below them. If another mod draws in that corner, **Effects Settings → Ability keys** moves the keys and
rings down (or set `hudKeysX` and `hudKeysY` in `heroesevolved-client.toml`).

![The stamina bar: full, just spent, recovering, Freeze held, low, refused](artwork/stamina-bar.png)

Photographed by `tools/stamina-preview.init.gradle` (`uitest/StaminaHudPreview`, flag `heroes.preview.stamina`).

## Held and distance costs

| Move | Cost |
| --- | --- |
| Freeze | 20 to start (21 at Level 15 after its practice discount), then 12 a second at Level 6, 10 at
  Level 10, 8 at Level 15. It lasts until you press the key again or your body gives out from over-exertion
  (recovery stops meanwhile); a full bar alone lasts about 8 s at Level 6, 11 at Level 10, 17 at Level 15 and 19
  at Level 20. |
| Between Seconds | 10 to start, then 5 a second (4 at Level 15), recovery stopped; press again to end. |
| Fold Space | 4 to start plus 0.3 for every block folded, at full price: 9 for a 16-block fold, 28 for 80, 49
  for 150. Practice takes up to 30% off (35 for a 150-block fold at Level 15). |
| Breach to a frequency | The breach's own cost plus 1 for every 40 blocks to the frequency (up to 30 more), or 15
  more to another world. A breach where you look costs nothing extra. |
| Free Flight | 4 a second cruising, 9 boosting (recovery still runs). |
| Accelerate | 3 a second running, 6 in Redline. |
| Fade | 2 a second, +1 for each friend faded with you. |
| Glacier Ride | 8 a second moving, 4 standing; 6 for each leap; a ram at speed costs 2 for each point of damage
  it deals (2 to 5, more with momentum), so 4 to 10. |
| Flame Flight | 10 a second moving, 6 hovering (4 with Pillar of Flame). |
| Live Current, Dragon's Breath, the held Canary Cry | 12-15 a second. |

## How a cost is worked out

Stamina pays for effect, measured at the tier the move unlocks:

- **2** per point of damage to one target. Damage over time counts 0.6 a point, a flurry 0.85, and a telegraphed or
  slow, dodgeable hit 0.75.
- **+40%** of that for each extra target a move usually catches, up to four.
- **3** per second of hard control (a hold, a root, a lift, a fear), with the same +40% per target.
- **0.35** per block a move carries you, plus 2.
- Utility (information, building, portals, shields) priced by judgement in the same units.
- **+15** for a tier-5 ultimate.

Each key has a band, so no key costs more or less than its place in the kit: slot 1 6-16, slot 2 10-26, slot 3
14-34, slot 4 16-40, slot 5 55-95. When the formula leaves the band, the cost is clamped and the move's **damage**
changes instead, so damage always follows stamina.

Cooldown follows cost by role, in seconds per point of stamina: basic 0.08 (at least half a second), quick 0.15,
skill 0.3, heavy 0.45, ultimate 0.75. Toggles and held powers get a short cooldown and pay by the second.

Damage scales with tier inside the code (4 + tier, 5 + 1.5 x tier...), a move gets cheaper with practice, and
the bar grows by 76%, so a move gets more for its stamina as you level, while the newest and biggest moves
stay at full price until you have had them a while.

## Unlock levels

One new key at each stage: Power Level 1, 3, 6, 10 and 15 (tiers 1 to 5). A kit whose first key is a toggle
(Free Flight, Accelerate, Fade, Shift) opens its second key at Level 1 too. Superspeed's Cyclone moved from
Level 10 to 6, and Flight's Meteor Drop and Skyhook from 6 and 10 to 3 and 6, so neither kit skips a stage.
Skill trees open by row: row 1 at Level 1, row 2 at Level 3, rows 3 and 4 at Level 6, row 5 at Level 10 and the
capstones at Level 18; signature skills at Level 10. Evolving (Level 20) lets a build take a second
capstone. Skill points: 3 at Level 1, then one every level (17 at Level 15, 21 at 19) and 2 for Evolving (23),
plus up to 2 from training, 3 from story notes and 4 from bosses (32 at most), against 33 to 36 for a whole tree. Classes open at
Level 1; their Supers at Level 15.

The new world's powers (Aurora, Sunborn, Worldwalking, Redshift, Heavyweight, Shade, Overgrowth, Entropy, Duplication, Mirage) climb to Level 30: a fourth branch opens at Level 20, a point a level makes
33 from Levels alone against about 54 for a whole tree, and Level 30 allows a third capstone. Their skills open at
the Level each one names, and any earlier skill in the branch is enough to go on.

A skill never opens before the move it changes or needs (1.3): `unlock_order` reads each description, and a node
that would do nothing yet opens when its move does, with everything under it. These open later than their row:

| Skill | Power | Opens at | Waits for |
| --- | --- | --- | --- |
| Architectural Memory (`cryokinesis_0_0`) | cryokinesis | 3 | Glacial Sculpt (3) |
| Sure Footing (`cryokinesis_1_0`) | cryokinesis | 3 | Glacial Sculpt (3) |
| Echoing Fracture (`cryokinesis_2_2`) | cryokinesis | 10 | Crystal Prison's shatter (10) |
| Steady Heart (`empathic_mimicry_2_0`) | empathic_mimicry | 3 | Calm (3) |
| Steady Hands (`amp_2_0`) | power_amplification | 3 | Shock Therapy (3) |
| Pressure Skin (`quake_1_0`) | quake | 3 | Vibration Shell (3), Counterforce or Quake Blast |
| Sympathetic Frequency (`quake_2_0`) | quake | 3 | Resonate (3) |
| Fallout Boots (`radiation_2_0`) | radiation | 3 | Fission Leap (3) |
| Shared Blood (`regeneration_0_0`) | regeneration | 3 | Blood Gift (3) or Bloodletting |
| Natural Weapons (`shapeshifting_1_0`) | shapeshifting | 3 | Instinct (3) |
| Perfect Pitch (`sonic_resonance_1_0`) | sonic_resonance | 3 | Resonant Note (3) |
| Sympathetic Strings (`sonic_resonance_2_0`) | sonic_resonance | 3 | Resonant Guard (3, under it) or Wall of Sound |
| Grounding (`telekinesis_2_0`) | telekinesis | 3 | Vector Step (3) |
| Whispered Orders (`telepathy_0_0`) | telepathy | 3 | Suggestion (3) |
| Shared Burden (`telepathy_2_0`) | telepathy | 3 | Suggestion (3), where Strain starts |
| Strings Attached (`telepathy_0_2`) | telepathy | 10 | Puppet's release (10) |

## Damage that changed

- **speed_cyclone**: Cyclone's wind: 2 + 0.5/tier every half second -> 1.2 + 0.3/tier (SpeedKit). It hit ultimate numbers (about 21 per target at Level 6) from a slot-4 key.
- **quake_0_1**: 7+tier -> 10+tier; airborne x2. Weighted damage at unlock: 6.75 -> 9; budget 10 from 23 stamina. Code: `quake/QuakeSkills#land`.
- **quake_liquefaction**: 2+tier to everyone in a 3.5-block zone as it sets, after 0.6 s of warning and up to 3 s of slurry. Weighted damage at unlock: 0 -> 4.5; budget 5.25 from 27 stamina. Code: `quake/Liquefaction#set`.
- **quake_shake_loose**: 2+tier/2 as the weapon tears loose; 4 s disarmed, its blows and shots at half. Weighted damage at unlock: 0 -> 4; budget 4.75 from 21 stamina. Code: `quake/ShakeLoose#snap`.
- **quake_skipping_stone**: 4+tier/2, half again per skip (two at most): 6 straight, 9 after one skip, 12 after two. Weighted damage at unlock: 1.5 -> 7.5; budget 8 from 16 stamina. Code: `quake/SkippingStone#strike`.
- **flight_2_1**: 2 -> 6 on the single updraft; second pulse needs an upgrade. Weighted damage at unlock: 1.5 -> 4.5; budget 4.57 from 23 stamina. Code: `flight/FlightSkillService#tickThermal`.
- **flight_thunderclap**: 4+Momentum*.05 -> 7+Momentum*.05. Weighted damage at unlock: 3 -> 5.25; budget 4.89 from 28 stamina. Code: `flight/FlightSkillService#tickVacuum`.
- **flight_cutback**: three passes of 2+tier/2 within 3 s of each other; the third throws the foe up and away. Weighted damage at unlock: 0 -> 10.5; budget 9.75 from 24 stamina. Code: `flight/Cutback#cut`.
- **flight_wind_shear**: 5+tier to each foe on a 22-block line, once; thrown aside. Weighted damage at unlock: 0 -> 8; budget 7.46 from 23 stamina. Code: `flight/WindShear#cut`.
- **cryokinesis_0_1**: 6+tier -> 8+tier; one forged lance. Weighted damage at unlock: 6 -> 7.5; budget 9 from 24 stamina. Code: `cryo/CryoCombatSkills#tickForge`.
- **cryokinesis_2_1**: 2 -> 5 in Cold Snap's single wave. Weighted damage at unlock: 1.5 -> 3.75; budget 3.89 from 26 stamina. Code: `cryo/CryoCombatSkills#tick`.
- **cryokinesis_brittle_constellation**: 4 -> 6 per unique hop (strong: 7 -> 9). Weighted damage at unlock: 3.4 -> 5.1; budget 5.28 from 27 stamina. Code: `cryo/CryoTechniqueService#tickStars`.
- **cryokinesis_frost_wheel**: two cuts of 2+tier/2 (out and back) on each foe in its path, 30 Frost each. Weighted damage at unlock: 0 -> 6; budget 5.56 from 24 stamina. Code: `cryo/FrostWheel#strike`.
- **cryokinesis_permafrost**: 3 to each foe in a ring of radius 3 after a 14-tick telegraph; feet frozen 3 s (2 s players). Weighted damage at unlock: 0 -> 3; budget 3.19 from 25 stamina. Code: `cryo/Permafrost#close`.
- **regeneration_last_one_standing**: 4+tier to everyone within 8 after a 6 s stand; + half of what she banked (cap 16). Weighted damage at unlock: 0 -> 8; budget 8.67 from 52 stamina. Code: `regeneration/LastOneStanding#release`.
- **quake_epicenter**: 6+tier to everyone standing in a 10-block ring after a 24-tick telegraph; dragged in and slowed. Weighted damage at unlock: 0 -> 10; budget 10.3 from 52 stamina. Code: `quake/Epicenter#heave`.
- **flight_microburst**: 6+tier inside a 6-block ring after a 20-tick telegraph; 2 s pin; outflow shove beyond. Weighted damage at unlock: 0 -> 10; budget 11.8 from 52 stamina. Code: `flight/Microburst#slam`.
- **telepathy_puppeteer**: 3+tier to each of up to 4 puppets when the strings are cut, after 6 s of fighting each other. Weighted damage at unlock: 0 -> 7; budget 9.19 from 52 stamina. Code: `telepathy/Puppeteer#cut`.
- **radiation_fission_star**: 8+tier within 5 with line of sight after a 30-tick charge; sickness and a 5 s zone. Weighted damage at unlock: 0 -> 12; budget 12.8 from 52 stamina. Code: `radiation/FissionStar#detonate`.
- **sonic_resonance_standing_wave**: four pulses of 1+tier/4, then 6+tier on the fifth beat, inside a 6-block column. Weighted damage at unlock: 0 -> 13.5; budget 12.9 from 52 stamina. Code: `sonic/StandingWave#pulse,shatter`.
- **superspeed_lightning_round**: 4+tier to each of up to 6 foes, one every 3 ticks. Weighted damage at unlock: 0 -> 8; budget 10.5 from 52 stamina. Code: `speed/LightningRound#strike`.
- **invisibility_bastion**: 3+tier to every foe within 9 when the dome bursts. Weighted damage at unlock: 0 -> 7; budget 7.39 from 52 stamina. Code: `invisibility/Bastion#burst`.
- **phasing_mountain_armor**: 5+tier within 5 when the plates blast off. Weighted damage at unlock: 0 -> 9; budget 10 from 52 stamina. Code: `phasing/MountainArmor#blast`.
- **empathic_mimicry_chorus**: five bolts of 2+tier/2 at the nearest foe, then one 2+tier/4 bolt per voice (3 at least). Weighted damage at unlock: 0 -> 20.3; budget 18.6 from 52 stamina. Code: `mimicry/Chorus#sing`.
- **matter_assembly_ballista**: six bolts of 2+tier/2, one a second, at the nearest foe within 18. Weighted damage at unlock: 0 -> 24; budget 26 from 52 stamina. Code: `assembly/Ballista#tick`.
- **hydrokinesis_leviathan**: three telegraphed bites of 5 at the nearest foe within 10 of wherever the water was. Weighted damage at unlock: 0 -> 16.2; budget 17.1 from 52 stamina. Code: `hydro/Leviathan#bite`.
- **power_amplification_overdrive**: 4+tier per fork, one fork per linked body (3 alone). Weighted damage at unlock: 0 -> 8; budget 8.89 from 52 stamina. Code: `amplify/Overdrive#discharge`.
- **power_absorption_heartstrings**: five beads of 1+tier/4, then 4+tier when the strings tear, on up to 6 strung foes. Weighted damage at unlock: 0 -> 13.5; budget 11.4 from 55 stamina. Code: `absorption/Heartstrings#beads,tearAll`.
- **cryokinesis_absolute_zero**: 4+tier cold hit on each drained foe (up to 16) after a 30-tick channel; 3 s solid freeze. Weighted damage at unlock: 0 -> 8; budget 7.32 from 52 stamina. Code: `cryo/AbsoluteZero#release`.
- **electrokinesis_opposites_attract**: 3+tier to each of two charged foes when the pull brings them together; 1 s Slowness IV. Weighted damage at unlock: 0 -> 6; budget 6 from 24 stamina. Code: `electro/OppositesAttract#meet`.
- **electrokinesis_circuit_breaker**: 4+tier back into the attacker when a blow on you or a friend within 4 trips it; 4 s Weakness II. Weighted damage at unlock: 0 -> 7; budget 6.75 from 23 stamina. Code: `electro/CircuitBreaker#trip`.
- **telekinesis_0_1**: Vector Lance 10 -> Pin: 6 (+.5 per tier over 2) against the wall, then 3 s held. Weighted damage at unlock: 10 -> 6; budget 7 from 23 stamina. Code: `telekinesis/TelekinesisSkillService#land`.
- **telekinesis_kinetic_volley**: Kinetic Volley 3 shards*4 -> Juggle: 3 pops*2 on each of up to 3 foes. Weighted damage at unlock: 10.2 -> 5.1; budget 4.42 from 24 stamina. Code: `telekinesis/TelekinesisSkillService#tickJuggle`.
- **telekinesis_skyfall**: 12+tier to the hauled foe after a 40-tick haul and drop; 6+tier/2 within 5 blocks. Weighted damage at unlock: 6.4 -> 22.4; budget 23 from 52 stamina. Code: `telekinesis/TelekinesisSkillService#tickSkyfall`.
- **telekinesis_flick**: 5+tier to one foe up to 32 blocks off; a head flick 1.5x and 1.5 s reeling. Weighted damage at unlock: 0 -> 8; budget 9.25 from 20 stamina. Code: `telekinesis/Flick#land`.
- **telekinesis_knock_heads**: 4+tier to each of two foes dashed together; both slowed and weakened 2 s. Weighted damage at unlock: 0 -> 8; budget 7.43 from 25 stamina. Code: `telekinesis/KnockHeads#clash`.
- **telekinesis_hand_over_hand**: moves the caster up to 24 blocks; 2+tier to a foe hauled to. Weighted damage at unlock: 0 -> 6; budget 5.3 from 21 stamina. Code: `telekinesis/HandOverHand#strike`.
- **telepathy_own_worst_enemy**: three self-blows of 2+tier/2 within 3 s, each 10 Focus deeper; the last leaves it slowed 2 s. Weighted damage at unlock: 0 -> 12; budget 11.2 from 24 stamina. Code: `telepathy/OwnWorstEnemy#land`.
- **regeneration_no_holding_back**: 8+tier to one foe in front within 4; thrown back (a boss is not); her arm breaks for 2 s. Weighted damage at unlock: 0 -> 12; budget 11.8 from 25 stamina. Code: `regeneration/NoHoldingBack#strike`.
- **time_manipulation_singularity**: 9*(3+.5*tier) + (8+tier) collapse -> 9*(.6+.1*tier) + (3+.5*tier). Weighted damage at unlock: 36 -> 9.15; budget 10.5 from 51 stamina. Code: `time/SingularityService#pull,collapse`.
- **time_manipulation_shortcut**: three strikes of 2+tier/2 within 3 s; the last folds the foe to your feet. Weighted damage at unlock: 0 -> 10.5; budget 11.2 from 24 stamina. Code: `time/Shortcut#strike`.
- **radiation_0_1**: 8+tier -> 4+.5*tier; 7 s stage-I sickness adds 3.5. Weighted damage at unlock: 12.1 -> 7.1; budget 6.79 from 19 stamina. Code: `radiation/RadiationSkills#lance`.
- **radiation_heat_vent**: 3+vented/5 -> 1.5+vented/30; 4 s burning. Weighted damage at unlock: 5.4 -> 3.9; budget 3.93 from 14 stamina. Code: `radiation/RadiationSkills#heatVent`.
- **radiation_blowback**: 2+tier to each foe within 6 in front; 3 s burning; the caster is thrown ~9 blocks back. Weighted damage at unlock: 1.8 -> 6.8; budget 6 from 24 stamina. Code: `radiation/Blowback#activate`.
- **radiation_fuel_rod**: 2+tier where it sticks, 1+tier/2 torn free; 8 s of stage-I doses within 3. Weighted damage at unlock: 3.3 -> 7.8; budget 7.86 from 25 stamina. Code: `radiation/FuelRod#land,recall,radiate`.
- **radiation_quarantine**: 2+tier/2 once to each foe that tries to cross; 2 s burning; a 5 s contaminated patch. Weighted damage at unlock: 1.2 -> 4.7; budget 4.33 from 27 stamina. Code: `radiation/Quarantine#hold`.
- **sonic_resonance_supersonic**: 3+tier to each foe on her planned path as the boom reaches it; thrown aside, left Ringing. Weighted damage at unlock: 0 -> 7; budget 6.25 from 25 stamina. Code: `sonic/Supersonic#boom`.
- **sonic_resonance_slapback**: 4+tier, +2 for every bounce before the strike (up to 4); once per foe; glows 5 s. Weighted damage at unlock: 0 -> 7.65; budget 7.86 from 24 stamina. Code: `sonic/Slapback#cast`.
- **sonic_resonance_counterpoint**: 0 until struck; then the blow is cancelled and its thrower takes 4+tier and is left Ringing. Weighted damage at unlock: 0 -> 6; budget 6.5 from 23 stamina. Code: `sonic/Counterpoint#answer`.
- **superspeed_special_delivery**: 4+tier/2 when dropped; 2+tier/2 more if a wall ends the carry. Weighted damage at unlock: 0 -> 6; budget 5.95 from 24 stamina. Code: `speed/SpecialDelivery#cast`.
- **superspeed_delayed_reaction**: three strikes of 2+tier/2 (one foe or several), all landing together 1.5 s after the first. Weighted damage at unlock: 0 -> 12; budget 12 from 24 stamina. Code: `speed/DelayedReaction#land`.
- **pyrokinesis_0_1**: 4 and alight; reeled in within 0.6 s and left dark, so what is left of the burning goes into the burst. Weighted damage at unlock: 3 -> 7; budget 8.1 from 23 stamina. Code: `pyro/PyroNodes#lash`.
- **pyrokinesis_ember_mine**: 6 to each foe within 2.5 when a foot or any fire opens it; it is dark, so a foe that is dark there opens too. Weighted damage at unlock: 2.4 -> 6.9; budget 7.5 from 21 stamina. Code: `pyro/Mines#tick`.
- **pyrokinesis_1_1**: no damage by itself; foes within 2.5 are kept alight, and each shot eaten flies out as a 1.5 spark (4 s burn) on the next breath out. Weighted damage at unlock: 3 -> 4.5; budget 6.07 from 25 stamina. Code: `pyro/PyroNodes.Mantle`.
- **pyrokinesis_flashover**: every burning foe in sight within 16 (up to 8) goes dark, and 0.6 s later bursts: 5 + .6 a second put out, 60% to those by it. Weighted damage at unlock: 4.08 -> 9.18; budget 7.78 from 28 stamina. Code: `pyro/PyroNodes#flashover`.
- **pyrokinesis_wingbeat**: 2+tier/2 in a 3.5-block ring marked where you stood, bursting 0.4 s later; 3 s burn; thrown out. Weighted damage at unlock: 1.8 -> 4.8; budget 5.06 from 25 stamina. Code: `pyro/Wingbeat#burst`.
- **invisibility_cloak_field**: (6+2*tier+1.5*held) -> same*.12 for Shell bubbles only; hold up to 3 s. Weighted damage at unlock: 12.4 -> 1.48; budget 1.86 from 28 stamina. Code: `invisibility/ForceFieldService#kineticShell,finishCrush`.
- **invisibility_skipping_lens**: 4+tier/2 to each of up to 4 foes, each once, skipping up to 8 blocks; then home. Weighted damage at unlock: 0 -> 6; budget 6.67 from 24 stamina. Code: `invisibility/SkippingLens#strike`.
- **invisibility_pressure_mine**: (5+tier)*(1-.35*d/4) within 4 after a 10-tick telegraph; thrown up and out. Weighted damage at unlock: 0 -> 4.95; budget 5.64 from 23 stamina. Code: `invisibility/PressureMine#burst`.
- **phasing_phase_carry**: five*(5+tier) -> five*(.8+.2*tier). Weighted damage at unlock: 34 -> 5.95; budget 6.11 from 25 stamina. Code: `phasing/Stones#damage,avalanche`.
- **phasing_rockfall**: 4+tier/2 to all within 3 of the marked spot; knocked back, 1.5 s Slowness II. Weighted damage at unlock: 0 -> 6; budget 6.19 from 25 stamina. Code: `phasing/Rockfall#land`.
- **phasing_landslip**: slide into the bowl + 2 s Slowness II; free second press: 3+tier/2, thrown up. Weighted damage at unlock: 0 -> 5; budget 5.17 from 24 stamina. Code: `phasing/Landslip#heaveNow`.
- **phasing_burrowing_fang**: 3+tier/2 per fang, one fang per felt foe (up to 3), thrown up. Weighted damage at unlock: 0 -> 5; budget 5.92 from 24 stamina. Code: `phasing/BurrowingFang#burst`.
- **matter_assembly_felled_span**: 4+tier to every body on the strip it lands on, fixed at the cast and lit for 26 ticks first; knocked along the fall. Weighted damage at unlock: 0 -> 5.25; budget 5.56 from 24 stamina. Code: `assembly/FelledSpan#strike`.
- **matter_assembly_round_trip**: 3+tier/2 a pass, out and back, each foe once a way; x1.5 on a foe a Launch Pad threw. Weighted damage at unlock: 0 -> 6.75; budget 6.39 from 23 stamina. Code: `assembly/RoundTrip#cut`.
- **matter_assembly_breakaway**: 2+tier/2 at the striker within 6 as a plate bursts; up to four plates. Weighted damage at unlock: 0 -> 3.5; budget 3.5 from 23 stamina. Code: `assembly/Breakaway#struck`.
- **vibe_prism_lock**: 4+tier -> three rings of 1.5+.5*tier, each in time; whoever stays for the third is opened. Weighted damage at unlock: 4.8 -> 7.88; budget 7.11 from 31 stamina. Code: `vibe/VibeService#ringLock`.
- **vibe_rift_beast**: 45 s / 2 s attack interval; attack attribute 6+tier -> 1.8+.1*tier; random roll f/2+nextInt(int(f)). Weighted damage at unlock: 125 -> 21.1; budget 21 from 52 stamina. Code: `vibe/VibeBeast#summon; vanilla HoglinBase#hurtAndThrowTarget`.
- **vibe_kickback**: 3+tier in a 4-block heavy wave (one strike list); recoil throws the viber ~7 blocks, a free air kick ~5 more. Weighted damage at unlock: 0 -> 5.1; budget 4.93 from 20 stamina. Code: `vibe/Kickback#release; vibe/VibeService#shortWave`.
- **vibe_same_wavelength**: pluck 3+tier to both; meanwhile half of each blow on one (cap 4) rings into the other. Weighted damage at unlock: 0 -> 6; budget 6.07 from 23 stamina. Code: `vibe/SameWavelength#pluck,land`.
- **shapeshifting_feral_hand**: three strikes of 2+tier/2 within 2 s each; the horn throws, the jaw holds 1 s. Weighted damage at unlock: 0 -> 10.5; budget 10.5 from 24 stamina. Code: `shapeshift/FeralHand#strike`.
- **hydro_0_1**: 6 to each foe within 2.2 of the one it comes up under, 0.7 s after the ring; thrown up. Weighted damage at unlock: 0 -> 4.5; budget 6.38 from 21 stamina. Code: `hydro/HydroNodes#geyser`.
- **hydro_water_spout**: 8 on the landing; no damage from the rising pillar. Weighted damage at unlock: 0 -> 6; budget 6.14 from 24 stamina. Code: `hydro/HydroNodes.Spout`.
- **amp_1_1**: 6+tier+spent/10 -> spent/30; enclosure and Second Coming x2 each. Weighted damage at unlock: 8 -> 0; budget 0 from 20 stamina. Code: `amplify/AmpSkills#vanFull`.
- **amp_doorbuster**: 3 -> 1.5 around the broken door; three-second stun. Weighted damage at unlock: 3 -> 1.5; budget 1.5 from 18 stamina. Code: `amplify/AmpSkills#doorbuster`.
- **aurora_rail_line**: 3 to each foe on the line, once, and dragged along. Weighted damage at unlock: 0 -> 3; budget 2.61 from 17 stamina. Code: `aurora/AuroraNodes.Rail`.
- **aurora_anvil_call**: (7+.8 a Lode, up to 5)*(1-.4*distance) within 3.2 of a spot fixed at the press, 26 ticks later. Weighted damage at unlock: 0 -> 7.15; budget 7.5 from 27 stamina. Code: `aurora/AuroraNodes#anvil`.
- **aurora_curtain**: 1 to each foe that crosses, Slowness III for 3 s. Weighted damage at unlock: 0 -> 1; budget 1.36 from 19 stamina. Code: `aurora/AuroraNodes.Curtain`.
- **aurora_scrapstorm**: nine turns of .4+.05*tier, then 4+tier/2; 2.5 more on what they are thrown into. Weighted damage at unlock: 0 -> 8.55; budget 7.69 from 52 stamina. Code: `aurora/Scrapstorm#tick,let`.
- **aurora_flux_tap**: 2+1.2 a piece of armour (two counted); as many Lodes back. Weighted damage at unlock: 0 -> 4.4; budget 4.44 from 24 stamina. Code: `aurora/AuroraNodes#tap`.
- **aurora_pole_shift**: 2 as they rise, 7+.4*tier as they are slammed down. Weighted damage at unlock: 0 -> 9.9; budget 9.21 from 58 stamina. Code: `aurora/PoleShift#tick`.
- **sunborn_light_step**: 3 to each foe passed through, blinded 2.5 s. Weighted damage at unlock: 0 -> 3; budget 2.73 from 21 stamina. Code: `sunborn/SunbornNodes#lightStep`.
- **sunborn_searing_point**: 10 to the foe kept in sight for 2.5 s; 4 to anyone within 3. Weighted damage at unlock: 3.2 -> 12.2; budget 12.5 from 25 stamina. Code: `sunborn/SunbornNodes.Sear`.
- **sunborn_prominence**: 8 to the first, 4 to those beside it; two more leaps at three quarters. Weighted damage at unlock: 0 -> 7.2; budget 7.5 from 27 stamina. Code: `sunborn/SunbornNodes.Prominence`.
- **sunborn_sun_walk**: 3 to each foe passed through, blinded 3 s. Weighted damage at unlock: 0 -> 3; budget 4.11 from 24 stamina. Code: `sunborn/SunbornNodes#walk`.
- **sunborn_second_dawn**: nine turns of (1.4+.2*tier) after a full 5 s of drinking; or a pillar of (8+tier) that fades over 30 blocks and blinds. Weighted damage at unlock: 0 -> 16.8; budget 16.4 from 52 stamina. Code: `sunborn/SecondDawn#tick`.
- **sunborn_sunburst**: 8+.6*tier to each foe marked for 2 s, and 8% more for each lens past the first (three foes: four lenses each). Weighted damage at unlock: 0 -> 13.6; budget 16.1 from 58 stamina. Code: `sunborn/Sunburst#tick`.
- **worldwalking_splinter**: 3 as the shard goes in; then a seam that goes wherever they go, for 12 s. Weighted damage at unlock: 0 -> 3; budget 2.75 from 23 stamina. Code: `worldwalking/WorldwalkingNodes#splinter`.
- **heavyweight_carry_this**: 3, 25% more for each weight past the first, after 4 s of standing there holding it; a boss takes 6 at once. Weighted damage at unlock: 0 -> 3; budget 3 from 18 stamina. Code: `heavyweight/HeavyweightNodes#carryThis`.
- **heavyweight_punt**: 3.5 off the boot and 4 where it lands. Weighted damage at unlock: 0 -> 6.75; budget 6.2 from 18 stamina. Code: `heavyweight/HeavyweightNodes#punt`.
- **heavyweight_pull_the_rug**: 2.5 as the ground is pulled, then 7+.8*tier as the wave throws them and 3 as they land. Weighted damage at unlock: 0 -> 12.6; budget 12.4 from 52 stamina. Code: `heavyweight/PullTheRug#tick`.
- **heavyweight_is_that_all**: 4 in the bowl, then 7.5+.9*tier+1.2 for each thing in the heap (10 at most; four counted); those thrown take .55 of it and 5. Weighted damage at unlock: 0 -> 16.6; budget 13.3 from 56 stamina. Code: `heavyweight/IsThatAll#tick`.
- **worldwalking_closing_seams**: 9+.8*tier as the cage slams; 2 to whoever tries to walk out of it. Weighted damage at unlock: 0 -> 11; budget 12.6 from 52 stamina. Code: `worldwalking/ClosingSeams#tick`.
- **worldwalking_old_self**: eleven strikes of 1.8+.2*tier, one every 18 ticks, each through an open seam. Weighted damage at unlock: 0 -> 26.5; budget 24 from 55 stamina. Code: `worldwalking/OldSelf#tick`.
- **shade_do_as_i_do**: your own blows again at 50%, from the far side, for 10 s: about eight of 2.6 land. Weighted damage at unlock: 0 -> 9.36; budget 9 from 27 stamina. Code: `shade/ShadeNodes#echo`.
- **shade_low_sun**: 7+1.4*tier as everyone's shadow is pulled in under the hand; dragged into a heap, off their feet. Weighted damage at unlock: 0 -> 11.3; budget 11.1 from 52 stamina. Code: `shade/LowSun#tick`.
- **shade_cut_loose**: its own shadow, one strike of 1.2+.25*tier every 22 ticks for 15 s, and each blow the foe lands given back to it (20 at most). Weighted damage at unlock: 0 -> 24.7; budget 23.5 from 54 stamina. Code: `shade/CutLoose#tick`.
- **redshift_long_exposure**: 7+1.7*tier to every foe within 16 (twelve at most), all at once as the shutter closes. Weighted damage at unlock: 0 -> 12.4; budget 12.8 from 51 stamina. Code: `redshift/LongExposure#tick`.
- **redshift_the_long_way_round**: 16+2.4*tier to whoever is on the line as they come through it. Weighted damage at unlock: 0 -> 21; budget 20 from 56 stamina. Code: `redshift/LongWayRound#tick`.
- **redshift_escape_velocity**: 2 to whoever stands close to the laps; 20 blocks up, out of anything that holds. Weighted damage at unlock: 0 -> 2; budget 2.14 from 20 stamina. Code: `redshift/RedshiftNodes.Escape`.
- **overgrowth_quills**: 6 to everyone within 3.6, thrown back; it also costs two rings of bark. Weighted damage at unlock: 0 -> 5.4; budget 5.83 from 18 stamina. Code: `overgrowth/OvergrowthNodes#quills`.
- **overgrowth_knot**: 3 to each foe on a leash as they meet, tied for 3 s. Weighted damage at unlock: 0 -> 3; budget 2.64 from 23 stamina. Code: `overgrowth/Tendril#knot`.
- **overgrowth_four_seasons**: 3.5 in spring, 1.7 five times in autumn, 7 in winter; hung up through summer. Weighted damage at unlock: 0 -> 15.2; budget 12.5 from 52 stamina. Code: `overgrowth/FourSeasons#tick`.
- **overgrowth_wood_walks**: a bough of 5+2.5*size every 1.3 s from each tree that reaches somebody, for 12 s. Weighted damage at unlock: 0 -> 24; budget 18.5 from 54 stamina. Code: `overgrowth/WoodWalks#tick`.
- **entropy_scrap**: 10 s of 1.5+.2*tier more on every open hand, reaching further, and each cut a print (about four land). Weighted damage at unlock: 0 -> 9.78; budget 9.5 from 21 stamina. Code: `entropy/EntropyNodes#scrap`.
- **entropy_carrier**: a print on everyone within 5 of it, once, whenever it is next among friends (within a minute); a print is worth about 6 of the break it leads to. Weighted damage at unlock: 0 -> 4.8; budget 5.28 from 22 stamina. Code: `entropy/EntropyNodes#carrier`.
- **entropy_undercut**: 9 to everyone a felled tree or tower comes down on over 1.2 s, held 1.2 s, and a print. Weighted damage at unlock: 0 -> 7.2; budget 7.67 from 26 stamina. Code: `entropy/EntropyNodes#undercut`.
- **entropy_ashfall**: 8 s of blindness within 6, and a print on whoever it settles on. Weighted damage at unlock: 0 -> 2.4; budget 3.41 from 28 stamina. Code: `entropy/EntropyNodes#ashfall`.
- **entropy_taken_apart**: 2 as the palm lands, then 0.8 of each place it uses in 6 s (4, 6, 10, 6), then 2+(1.5+.3*tier) for each that went. Weighted damage at unlock: 0 -> 21.4; budget 19.8 from 48 stamina. Code: `entropy/TakenApart#tick`.
- **entropy_handful**: 3+.4*tier as it sinks, then all four places (26) at .7+.04*tier as the fist closes, to whoever is under the hand and not between its fingers. Weighted damage at unlock: 0 -> 14.2; budget 15.6 from 56 stamina. Code: `entropy/Handful#sink,close`.
- **duplication_chain_reaction**: 2.7+.55*tier to whoever the line of seven meets, again 0.55 s later at the soonest: two and a half turns, faster as it goes. Weighted damage at unlock: 0 -> 13.1; budget 12.4 from 48 stamina. Code: `duplication/ChainReaction#sweep`.
- **duplication_doubling**: 3.6+.55*tier every 0.35 s to whoever the tide runs over, 16 abreast at its widest (about three each). Weighted damage at unlock: 0 -> 14.3; budget 13.9 from 56 stamina. Code: `duplication/Doubling#tramples`.
- **mirage_the_floor_is_lava**: 5 a step of belief, and 4 s alight, to whoever is still standing on it. Weighted damage at unlock: 0 -> 8.75; budget 9.03 from 48 stamina. Code: `mirage/FloorIsLava#burns`.
- **mirage_fata_morgana**: 8.5 a step of belief, to whoever is still under it, and off balance for 2 s. Weighted damage at unlock: 0 -> 16.5; budget 13.3 from 58 stamina. Code: `mirage/FataMorgana#falls`.
- **amp_lightning_cannon**: five jolts of 1.5, then 14 as the ball is driven home; 5 to up to four near. Weighted damage at unlock: 0 -> 27.7; budget 36.5 from 88 stamina. Code: `combat/Ultimates; AmpUltimates.FeedbackLoop`.
- **matter_assembly_forge_cannon**: 2 as the cage shuts, 18 from the hammer; shards 6 within 6. Weighted damage at unlock: 0 -> 26.8; budget 35.8 from 88 stamina. Code: `combat/Ultimates; AssemblyUltimates.GrandDesign`.
- **cryokinesis_hailstorm**: 3 as the prism seals, 18 as the glacier shatters it; 6 within the impact. Weighted damage at unlock: 0 -> 27.9; budget 36.5 from 88 stamina. Code: `combat/Ultimates; CryoUltimates.GlacierFall`.
- **electrokinesis_tesla_spire**: five bolts of 2 in the cloud, 12 on the slam; 4 arcs into up to four near. Weighted damage at unlock: 0 -> 27.4; budget 35.8 from 88 stamina. Code: `combat/Ultimates; ElectroUltimates.Thunderhead`.
- **flight_tempest_drill**: 2 from the dash punch, 4 from the launching uppercut, two blows of 2 in the sky, 11 driven into the ground; 6 within 6 of the crater. Weighted damage at unlock: 0 -> 27.9; budget 34.2 from 88 stamina. Code: `combat/Ultimates; FlightUltimates.Stratosphere`.
- **hydro_tsunami**: six tumbles of 1.5, 6 from the geyser, 10 from the slam; the closing barrel 6 and the whirlpool 3 to those near. Weighted damage at unlock: 0 -> 34.7; budget 35.8 from 88 stamina. Code: `combat/Ultimates; HydroUltimates.RiptideBarrel`.
- **invisibility_shadow_strike**: four slams of 2.5, 12 as the box bursts; shards 6 within 5. Weighted damage at unlock: 0 -> 29; budget 36.5 from 88 stamina. Code: `combat/Ultimates; ForceUltimates.CrushBox`.
- **empathic_mimicry_prismatic_overflow**: one 2.5 strike per remembered power (three at least, five at most; three counted), 14 from the braided lance; 4 within 4. Weighted damage at unlock: 0 -> 26.9; budget 35.8 from 88 stamina. Code: `combat/Ultimates; MimicUltimates.EverythingAtOnce`.
- **phasing_phase_eruption**: 8 as the walls clap, 2 from the pillar, 12 from the boulder; 6 within 4. Weighted damage at unlock: 0 -> 29; budget 35.8 from 88 stamina. Code: `combat/Ultimates; DensityUltimates.EarthsEmbrace`.
- **pyrokinesis_sunfall**: 2 from the knee, six blows of 1.5, 4 from the wheel, 8 from the axe kick, dark at the fifth and opened at the sixth; 6 within 5. Weighted damage at unlock: 0 -> 30.1; budget 35.8 from 88 stamina. Code: `combat/Ultimates; PyroUltimates.RisingSun`.
- **quake_fissure_maw**: seven shakes of 1, 12 from the blast, 4 as the fault erupts; 6 along the fault. Weighted damage at unlock: 0 -> 30.1; budget 35.8 from 88 stamina. Code: `combat/Ultimates; QuakeUltimates.Heartquake`.
- **radiation_ground_zero**: five burns of 1, 16 from the blast and a stage-II dose; 8 and a stage-I dose within 8. Weighted damage at unlock: 0 -> 29.5; budget 35.8 from 88 stamina. Code: `combat/Ultimates; RadiationUltimates.PointOfNoReturn`.
- **regeneration_vital_burst**: six blows of 1.5, 14 over the knee; 4 within 4; costs her 4 health, healed back as she lands blows. Weighted damage at unlock: 0 -> 28.5; budget 36.5 from 88 stamina. Code: `combat/Ultimates; RegenUltimates.CantStopMe`.
- **shapeshifting_many_hands**: 2 on the pounce, four mauls of 2.5, 12 on the slam; 5 within 5. Weighted damage at unlock: 0 -> 30.4; budget 36.5 from 88 stamina. Code: `combat/Ultimates; ShapeUltimates.ApexPredator`.
- **sonic_resonance_resonance_cascade**: five notes of 3, 10 from the scream; 6 in the cone. Weighted damage at unlock: 0 -> 32.3; budget 35.8 from 88 stamina. Code: `combat/Ultimates; SonicUltimates.FinalMovement`.
- **superspeed_lightning_flurry**: 3 from the jab, 10 from the uppercut, 2 on the way down, 10 on landing; 6 within 5. Weighted damage at unlock: 0 -> 32.3; budget 34.2 from 88 stamina. Code: `combat/Ultimates; SpeedUltimates.AroundTheWorld`.
- **telekinesis_implosion**: four swings into rock of 2.5, 12 from the spike; 6 within 5 as the ball bursts. Weighted damage at unlock: 0 -> 29; budget 35.8 from 88 stamina. Code: `combat/Ultimates; KineticUltimates.WreckingHand`.
- **telepathy_psychic_storm**: three fears of 2, 16 from the spike, then a stun; 4 to minds near, which turn on one another. Weighted damage at unlock: 0 -> 27.4; budget 35.8 from 88 stamina. Code: `combat/Ultimates; TelepathyUltimates.Mindbreak`.
- **time_manipulation_hour_hand**: eight cuts in stopped time, all landing at once for 22; 6 within 4. With Hiro's sword, on everyone in the circle. Weighted damage at unlock: 0 -> 29; budget 36.5 from 88 stamina. Code: `combat/Ultimates; TimeUltimates.TenPastTen`.
- **vibe_crosswave**: five blasts of 2.5 between breaches, 12 from the fall; 5 within 4. Weighted damage at unlock: 0 -> 31; budget 35.8 from 88 stamina. Code: `combat/Ultimates; VibeUltimates.DimensionDrop`.
- **absorb_hollow**: five pulls of 2, 14 from the last tear; 4 within 4. Weighted damage at unlock: 0 -> 29.6; budget 35.8 from 88 stamina. Code: `combat/Ultimates; AbsorptionUltimates.HollowOut`.
- **aurora_iron_tide**: 5+tier/2 as the wave takes them, 1.5 every 8 ticks while it carries them, 8+tier as it crashes. Weighted damage at unlock: 0 -> 23.9; budget 21.4 from 88 stamina. Code: `aurora/AuroraUltimates.IronTide`.
- **worldwalking_thousand_doors**: ten selves for 1.3+.1*tier each, then 8+tier as the bearer comes through; 5 to those near. Weighted damage at unlock: 0 -> 38.1; budget 38.3 from 88 stamina. Code: `worldwalking/WorldwalkingUltimates.ThousandDoors`.
- **heavyweight_big_swing**: 11+tier to everything it meets going round, 9 blocks out, then 15+1.6*tier down a line. Weighted damage at unlock: 0 -> 29.8; budget 22.9 from 88 stamina. Code: `heavyweight/HeavyweightUltimates.BigSwing`.
- **shade_falls_first**: 2 s in the dark, then 15+2.6*tier as each foe's shadow falls and it follows. Weighted damage at unlock: 0 -> 25.2; budget 21.4 from 88 stamina. Code: `shade/ShadeUltimates.FallsFirst`.
- **overgrowth_flytrap**: 4+.4*tier as it shuts and three times as it chews, 7+tier as it spits; 4, then 3 three times, to those near. Weighted damage at unlock: 0 -> 41.2; budget 39.5 from 88 stamina. Code: `overgrowth/OvergrowthUltimates.Flytrap`.
- **sunborn_sunspear**: 12+2*tier on the mark after a 2 s warning, then 3+.4*tier every 7 ticks to whoever its sweep stands on. Weighted damage at unlock: 2.5 -> 24.5; budget 24.4 from 88 stamina. Code: `sunborn/SunbornUltimates.Sunspear`.
- **redshift_dark_star**: .6+.1*tier a second for 5 s to whoever is inside the ring, then 12+1.6*tier as the light comes out. Weighted damage at unlock: 0 -> 22.9; budget 19.9 from 88 stamina. Code: `redshift/RedshiftUltimates.DarkStar`.
- **mirage_nothing_under_them**: 5 s of falling, then 16+2.6*tier as the ground comes true. Weighted damage at unlock: 0 -> 24.6; budget 19.9 from 88 stamina. Code: `mirage/MirageUltimates.NothingUnderThem`.
- **entropy_everything_goes**: all four places (26) at .5+.04*tier as the edge comes back, and 3+.6*tier. Weighted damage at unlock: 0 -> 24.2; budget 24.4 from 88 stamina. Code: `entropy/EntropyUltimates.EverythingGoes`.
- **duplication_pile_on**: 12 of them at .7+.06*tier as they land, then 10+2*tier as it folds; 5+.6*tier to those near. Weighted damage at unlock: 0 -> 40; budget 39.5 from 88 stamina. Code: `duplication/DuplicationUltimates.PileOn`.
- **style_pyrokinesis_lead**: 2+.4*tier + 2 s ignition -> .8+.2*tier, jab lights them 3 s, cross takes the fire off again (dark). Weighted damage at unlock: 3.6 -> 1; budget 1 from 2 stamina. Code: `pyro/PyroCombat`.
- **style_pyrokinesis_rear**: 2+.4*tier + 2 s ignition -> .8+.2*tier, jab lights them 3 s, cross takes the fire off again (dark). Weighted damage at unlock: 3.6 -> 1; budget 1 from 2 stamina. Code: `pyro/PyroCombat`.
- **style_pyrokinesis_flourish**: 3+tier + 4 s ignition -> .4+.2*tier + 2 s ignition, and opens whoever the cross left dark (a third of a burst: the three strikes pay for it). Weighted damage at unlock: 7.4 -> 1.4; budget 1.39 from 5 stamina. Code: `pyro/PyroCombat`.
- **style_pyrokinesis_low**: unlock-tier low strike 3.5 -> 0.8. Weighted damage at unlock: 5.3 -> 1.4; budget 1.39 from 5 stamina. Code: `pyro/PyroCombat`.
- **style_electrokinesis_lead**: unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained. Weighted damage at unlock: 2.4 -> 1; budget 1 from 2 stamina. Code: `electro/ElectroCombat`.
- **style_electrokinesis_rear**: unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained. Weighted damage at unlock: 2.4 -> 1; budget 1 from 2 stamina. Code: `electro/ElectroCombat`.
- **style_electrokinesis_flourish**: unlock-tier finisher 5 -> 1.2. Weighted damage at unlock: 5 -> 1.2; budget 1.11 from 5 stamina. Code: `electro/ElectroCombat`.
- **style_electrokinesis_low**: unlock-tier low strike 3.5 -> 1.2. Weighted damage at unlock: 3.5 -> 1.2; budget 1.11 from 5 stamina. Code: `electro/ElectroCombat`.
- **style_hydrokinesis_lead**: 2+.4*tier -> 1.1 out, 1.2 round (times the Level's growth); nothing while the water is away and out of reach of them. Weighted damage at unlock: 2.4 -> 1; budget 1 from 2 stamina. Code: `hydro/HydroCombat`.
- **style_hydrokinesis_rear**: 2+.4*tier -> 1.1 out, 1.2 round (times the Level's growth); nothing while the water is away and out of reach of them. Weighted damage at unlock: 2.4 -> 1; budget 1 from 2 stamina. Code: `hydro/HydroCombat`.
- **style_hydrokinesis_flourish**: 5 daggers*(1.5+.3*tier) -> 2.4 to each it goes through on the way home, as it freezes. Weighted damage at unlock: 8.92 -> 2.17; budget 2.5 from 5 stamina. Code: `hydro/HydroCombat`.
- **style_hydrokinesis_low**: unlock-tier low strike 3.5 -> 1.2. Weighted damage at unlock: 3.5 -> 1.2; budget 1.39 from 5 stamina. Code: `hydro/HydroCombat`.
- **style_superspeed_lead**: 3*(1+.3*tier) -> 3*(.3+.09*tier); all three invulnerability-reset hits land. Weighted damage at unlock: 3.31 -> 0.994; budget 1 from 2 stamina. Code: `speed/SpeedStyle`.
- **style_superspeed_rear**: 3*(1+.3*tier) -> 3*(.3+.09*tier); all three invulnerability-reset hits land. Weighted damage at unlock: 3.31 -> 0.994; budget 1 from 2 stamina. Code: `speed/SpeedStyle`.
- **style_superspeed_flourish**: unlock-tier finisher 5 -> 1.2. Weighted damage at unlock: 5 -> 1.2; budget 1.25 from 5 stamina. Code: `speed/SpeedStyle`.
- **style_superspeed_low**: unlock-tier low strike 3 -> 1. Weighted damage at unlock: 3 -> 1; budget 1.11 from 5 stamina. Code: `speed/SpeedStyle`.
- **style_quake_lead**: unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained. Weighted damage at unlock: 2.4 -> 1; budget 1 from 2 stamina. Code: `quake/QuakeStyle`.
- **style_quake_rear**: unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained. Weighted damage at unlock: 2.4 -> 1; budget 1 from 2 stamina. Code: `quake/QuakeStyle`.
- **style_quake_flourish**: unlock-tier finisher 5 -> 1.6. Weighted damage at unlock: 5 -> 1.6; budget 1.67 from 6 stamina. Code: `quake/QuakeStyle`.
- **style_quake_low**: unlock-tier low strike 3.5 -> 1.6. Weighted damage at unlock: 3.5 -> 1.6; budget 1.67 from 6 stamina. Code: `quake/QuakeStyle`.
- **style_cryokinesis_lead**: unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained. Weighted damage at unlock: 2.4 -> 1; budget 1 from 2 stamina. Code: `cryo/CryoStyle`.
- **style_cryokinesis_rear**: unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained. Weighted damage at unlock: 2.4 -> 1; budget 1 from 2 stamina. Code: `cryo/CryoStyle`.
- **style_cryokinesis_flourish**: unlock-tier finisher 6 -> 2. Weighted damage at unlock: 6 -> 2; budget 1.75 from 5 stamina. Code: `cryo/CryoStyle`.
- **style_cryokinesis_low**: unlock-tier low strike 2.8 -> 1. Weighted damage at unlock: 2.8 -> 1; budget 1.11 from 5 stamina. Code: `cryo/CryoStyle`.
- **style_phasing_lead**: 2.4+.35*tier -> .7+.15*tier, times Root. Weighted damage at unlock: 2.75 -> 0.85; budget 1 from 2 stamina. Code: `phasing/EarthStyle`.
- **style_phasing_rear**: (2.4+.35*tier)*1.4 -> (.7+.15*tier)*1.4; the rear hand always wears its gauntlet, times Root. Weighted damage at unlock: 3.85 -> 1.19; budget 1 from 2 stamina. Code: `phasing/EarthStyle`.
- **style_phasing_flourish**: unlock-tier finisher 6.5 -> 1.2. Weighted damage at unlock: 6.5 -> 1.2; budget 1.11 from 5 stamina. Code: `phasing/EarthStyle`.
- **style_phasing_low**: unlock-tier low strike 2.8 -> 1. Weighted damage at unlock: 2.8 -> 1; budget 1.11 from 5 stamina. Code: `phasing/EarthStyle`.
- **style_regeneration_lead**: unlock-tier hit 3.5 -> 1; optional resource/counter multipliers retained. Weighted damage at unlock: 3.5 -> 1; budget 1 from 2 stamina. Code: `regeneration/RegenStyle`.
- **style_regeneration_rear**: unlock-tier hit 3.5 -> 1; optional resource/counter multipliers retained. Weighted damage at unlock: 3.5 -> 1; budget 1 from 2 stamina. Code: `regeneration/RegenStyle`.
- **style_regeneration_flourish**: unlock-tier finisher 6 -> 2. Weighted damage at unlock: 6 -> 2; budget 2 from 5 stamina. Code: `regeneration/RegenStyle`.
- **style_regeneration_low**: unlock-tier low strike 4 -> 1.6. Weighted damage at unlock: 4 -> 1.6; budget 2 from 5 stamina. Code: `regeneration/RegenStyle`.
- **style_invisibility_lead**: unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained. Weighted damage at unlock: 2.4 -> 1; budget 1 from 2 stamina. Code: `invisibility/ForceStyle`.
- **style_invisibility_rear**: unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained. Weighted damage at unlock: 2.4 -> 1; budget 1 from 2 stamina. Code: `invisibility/ForceStyle`.
- **style_invisibility_flourish**: unlock-tier finisher 5 -> 1.2. Weighted damage at unlock: 5 -> 1.2; budget 1.39 from 5 stamina. Code: `invisibility/ForceStyle`.
- **style_invisibility_low**: unlock-tier low strike 3.5 -> 1.2. Weighted damage at unlock: 3.5 -> 1.2; budget 1.39 from 5 stamina. Code: `invisibility/ForceStyle`.
- **style_telekinesis_lead**: 2+.3*tier -> .5+.1*tier; collision adds .5x to body and .8x to next foe. Weighted damage at unlock: 4.54 -> 1.09; budget 1 from 2 stamina. Code: `telekinesis/KineticStyle`.
- **style_telekinesis_rear**: 2+.3*tier -> .5+.1*tier; collision adds .5x to body and .8x to next foe. Weighted damage at unlock: 4.54 -> 1.09; budget 1 from 2 stamina. Code: `telekinesis/KineticStyle`.
- **style_telekinesis_flourish**: lift 1.5+.2*tier + slam 4+tier -> .4+.1*tier + .8+.2*tier; hangs 9 ticks. Weighted damage at unlock: 6.71 -> 1.53; budget 1.82 from 5 stamina. Code: `telekinesis/KineticStyle`.
- **style_telekinesis_low**: unlock-tier low strike 2.3 -> 1.2. Weighted damage at unlock: 2.3 -> 1.2; budget 1.39 from 5 stamina. Code: `telekinesis/KineticStyle`.
- **style_vibe_lead**: 2+.4*tier -> .6+.15*tier; secondary 1+.3*tier -> .3+.1*tier, counted at 40%. Weighted damage at unlock: 2.92 -> 0.91; budget 1 from 2 stamina. Code: `vibe/VibeStyle`.
- **style_vibe_rear**: 2+.4*tier -> .6+.15*tier; secondary 1+.3*tier -> .3+.1*tier, counted at 40%. Weighted damage at unlock: 2.92 -> 0.91; budget 1 from 2 stamina. Code: `vibe/VibeStyle`.
- **style_vibe_flourish**: unlock-tier finisher 5.5 -> 2.5. Weighted damage at unlock: 5.5 -> 2.5; budget 2.5 from 5 stamina. Code: `vibe/VibeStyle`.
- **style_vibe_low**: unlock-tier low strike 3.5 -> 1.2. Weighted damage at unlock: 3.5 -> 1.2; budget 1.11 from 5 stamina. Code: `vibe/VibeStyle`.
- **radiation_1_1**: repeated doses stacking to amplifier 5 -> stage-I dose only when not already sick; at most 13 s stage I including tail. Weighted damage at unlock: 21.6 -> 3.9; budget 3.5 from 23 stamina. Code: `radiation/RadiationSkills#onHurt`.
- **phasing_2_1**: 6+tier -> 3+tier on surfacing; Uproot doubles a previously embedded target. Weighted damage at unlock: 8 -> 5; budget 4.61 from 19 stamina. Code: `phasing/DensityService#surface`.
- **style_pyrokinesis_counter**: loaded (.8+.2*tier)*2.2; ignition 5 -> 1 s (normal strike's old base 2+.4*tier). Weighted damage at unlock: 8.28 -> 2.8; budget 2.16 from 8 stamina. Code: `pyro/PyroCombat`.
- **style_electrokinesis_counter**: loaded (2+.4*tier)*1.6 -> (.8+.2*tier)*1.5; three .7x hops add .84x at 40% spread. Weighted damage at unlock: 7.07 -> 2.76; budget 2.21 from 8 stamina. Code: `electro/ElectroCombat`.
- **style_hydrokinesis_counter**: loaded (2+.4*tier)*1.6 -> one trip home through them, plus a short pull. Weighted damage at unlock: 3.84 -> 1.6; budget 1.82 from 8 stamina. Code: `hydro/HydroCombat`.
- **style_superspeed_counter**: 6*(.9+.3*tier) -> 6*(.18+.06*tier). Weighted damage at unlock: 6.12 -> 1.22; budget 1.12 from 6 stamina. Code: `speed/SpeedStyle`.
- **style_quake_counter**: Rebound 4+tier -> .8+.2*tier PLUS a loaded 1.8x palm. Weighted damage at unlock: 9.32 -> 2.8; budget 2.3 from 8 stamina. Code: `quake/QuakeStyle`.
- **style_cryokinesis_counter**: loaded (2+.4*tier)*1.6*2 -> (.8+.2*tier)*1.2*2; hitting shatters and ENDS the 40-tick freeze. Weighted damage at unlock: 7.68 -> 2.4; budget 2.15 from 8 stamina. Code: `cryo/CryoStyle`.
- **style_phasing_counter**: pillar 1.5+.5*tier -> .5+.2*tier PLUS (.7+.15*tier)*1.4 gauntlet*1.5 loaded; Root is conditional. Weighted damage at unlock: 7.77 -> 2.48; budget 2.39 from 8 stamina. Code: `phasing/EarthStyle`.
- **style_invisibility_counter**: five shards*(2+.4*tier) -> five*(.4+.1*tier), StyleHits resets invulnerability for each. Weighted damage at unlock: 10.2 -> 2.12; budget 2.3 from 8 stamina. Code: `invisibility/ForceStyle`.
- **style_telekinesis_counter**: loaded swat 2x base; body collision 1.5 -> .5x damage and a second foe .8x, weighted .4; swat ENDS the grip. Weighted damage at unlock: 7.57 -> 2.18; budget 2.15 from 8 stamina. Code: `telekinesis/KineticStyle`.
- **style_vibe_counter**: 4+tier -> 1.5+.5*tier, from a tear behind the attacker. Weighted damage at unlock: 5 -> 2; budget 2.37 from 8 stamina. Code: `vibe/VibeStyle`.
- **style_pyrokinesis_back_dodge**: flip 3+.6*tier -> 1+.3*tier; ignition 3 -> 1 s. Weighted damage at unlock: 6 -> 2.2; budget 2.65 from 11 stamina. Code: `pyro/PyroCombat`.
- **style_hydrokinesis_back_dodge**: Geyser Vault 3+.6*tier -> 1.6 (times the Level's growth). Weighted damage at unlock: 4.2 -> 2; budget 1.9 from 11 stamina. Code: `hydro/HydroCombat`.
- **style_aurora_lead**: jab .7+.1*tier, pulling the foe onto the next. Weighted damage at unlock: 0 -> 0.8; budget 1 from 2 stamina. Code: `aurora/LodestoneStyle`.
- **style_aurora_rear**: jab .7+.1*tier, pulling the foe onto the next. Weighted damage at unlock: 0 -> 0.8; budget 1 from 2 stamina. Code: `aurora/LodestoneStyle`.
- **style_aurora_flourish**: kick 1.1+.2*tier; 1.5+.2*tier more on the wall it meets (conditional). Weighted damage at unlock: 0 -> 1.5; budget 2 from 5 stamina. Code: `aurora/LodestoneStyle`.
- **style_aurora_low**: sweep .8+.15*tier, off their feet. Weighted damage at unlock: 0 -> 1.1; budget 1.39 from 5 stamina. Code: `aurora/LodestoneStyle`.
- **style_aurora_counter**: ring 1, then a jab at 2x. Weighted damage at unlock: 0 -> 2.6; budget 2.12 from 8 stamina. Code: `aurora/LodestoneStyle`.
- **style_sunborn_lead**: shot from the hip .65+.1*tier, 18 blocks. Weighted damage at unlock: 0 -> 0.75; budget 1 from 2 stamina. Code: `sunborn/SunshotStyle`.
- **style_sunborn_rear**: shot from the hip .65+.1*tier, 18 blocks. Weighted damage at unlock: 0 -> 0.75; budget 1 from 2 stamina. Code: `sunborn/SunshotStyle`.
- **style_sunborn_flourish**: both hands 1.2+.2*tier, through the first foe. Weighted damage at unlock: 0 -> 1.6; budget 1.79 from 5 stamina. Code: `sunborn/SunshotStyle`.
- **style_sunborn_low**: crescent kick 1+.2*tier, then a step out of reach. Weighted damage at unlock: 0 -> 1.4; budget 1.79 from 5 stamina. Code: `sunborn/SunshotStyle`.
- **style_sunborn_counter**: the afterimage's shot 1.2, then a shot at 2x. Weighted damage at unlock: 0 -> 2.7; budget 2.12 from 8 stamina. Code: `sunborn/SunshotStyle`.
- **style_worldwalking_lead**: cut .75+.12*tier. Weighted damage at unlock: 0 -> 0.87; budget 1 from 2 stamina. Code: `worldwalking/ShardStyle`.
- **style_worldwalking_rear**: cut .75+.12*tier. Weighted damage at unlock: 0 -> 0.87; budget 1 from 2 stamina. Code: `worldwalking/ShardStyle`.
- **style_worldwalking_flourish**: the third cut 1.3+.2*tier, leaving a seam. Weighted damage at unlock: 0 -> 1.5; budget 1.79 from 5 stamina. Code: `worldwalking/ShardStyle`.
- **style_worldwalking_low**: low turning cut .9+.15*tier. Weighted damage at unlock: 0 -> 1.05; budget 1.39 from 5 stamina. Code: `worldwalking/ShardStyle`.
- **style_worldwalking_counter**: the pieces cut on their way back .9, then a cut at 2x. Weighted damage at unlock: 0 -> 2.64; budget 2.12 from 8 stamina. Code: `worldwalking/ShardStyle`.
- **style_redshift_lead**: palm or elbow in passing .75+.12*tier. Weighted damage at unlock: 0 -> 0.87; budget 1 from 2 stamina. Code: `redshift/PassingStyle`.
- **style_redshift_rear**: palm or elbow in passing .75+.12*tier. Weighted damage at unlock: 0 -> 0.87; budget 1 from 2 stamina. Code: `redshift/PassingStyle`.
- **style_redshift_flourish**: shoulder 1.3+.2*tier, and two images after it at .6 (earned by running). Weighted damage at unlock: 0 -> 1.5; budget 2 from 5 stamina. Code: `redshift/PassingStyle`.
- **style_redshift_low**: low sweep .9+.15*tier, off their feet. Weighted damage at unlock: 0 -> 1.05; budget 1.39 from 5 stamina. Code: `redshift/PassingStyle`.
- **style_redshift_counter**: the image they hit runs through them for .98, then a palm at 2x. Weighted damage at unlock: 0 -> 2.72; budget 2.12 from 8 stamina. Code: `redshift/PassingStyle`.
- **style_heavyweight_lead**: forearm .75+.12*tier, shoulder .85+.13*tier (15% more for each weight held). Weighted damage at unlock: 0 -> 0.93; budget 1 from 2 stamina. Code: `heavyweight/GrapplerStyle`.
- **style_heavyweight_rear**: forearm .75+.12*tier, shoulder .85+.13*tier (15% more for each weight held). Weighted damage at unlock: 0 -> 0.93; budget 1 from 2 stamina. Code: `heavyweight/GrapplerStyle`.
- **style_heavyweight_flourish**: up, over and down 1.4+.22*tier, on their back. Weighted damage at unlock: 0 -> 1.62; budget 2 from 5 stamina. Code: `heavyweight/GrapplerStyle`.
- **style_heavyweight_low**: boot 1.3+.16*tier, shoved. Weighted damage at unlock: 0 -> 1.46; budget 1.79 from 5 stamina. Code: `heavyweight/GrapplerStyle`.
- **style_heavyweight_counter**: over backwards .8+.15*tier, then a strike at 2x. Weighted damage at unlock: 0 -> 2.69; budget 2.12 from 8 stamina. Code: `heavyweight/GrapplerStyle`.
- **style_shade_lead**: blow .75+.12*tier. Weighted damage at unlock: 0 -> 0.87; budget 1 from 2 stamina. Code: `shade/ShadowboxingStyle`.
- **style_shade_rear**: blow .75+.12*tier. Weighted damage at unlock: 0 -> 0.87; budget 1 from 2 stamina. Code: `shade/ShadowboxingStyle`.
- **style_shade_flourish**: their own shadow from behind, 1.4+.22*tier. Weighted damage at unlock: 0 -> 1.62; budget 2 from 5 stamina. Code: `shade/ShadowboxingStyle`.
- **style_shade_low**: a cross at the shadow on the ground .9+.15*tier, off their feet. Weighted damage at unlock: 0 -> 1.05; budget 1.39 from 5 stamina. Code: `shade/ShadowboxingStyle`.
- **style_shade_counter**: a hand under the chin .95+.05 a Power Level, then a blow at 2x. Weighted damage at unlock: 0 -> 2.74; budget 2.12 from 8 stamina. Code: `shade/ShadowboxingStyle`.
- **style_overgrowth_lead**: a cane .75+.1*tier, .6x to anyone beside. Weighted damage at unlock: 0 -> 0.85; budget 1 from 2 stamina. Code: `overgrowth/WillowStyle`.
- **style_overgrowth_rear**: a cane .75+.1*tier, .6x to anyone beside. Weighted damage at unlock: 0 -> 0.85; budget 1 from 2 stamina. Code: `overgrowth/WillowStyle`.
- **style_overgrowth_flourish**: a root 1.2+.2*tier that throws them up, with a burr on. Weighted damage at unlock: 0 -> 2.2; budget 2 from 5 stamina. Code: `overgrowth/WillowStyle`.
- **style_overgrowth_low**: a low turn .8+.15*tier, off their feet. Weighted damage at unlock: 0 -> 1.55; budget 1.39 from 5 stamina. Code: `overgrowth/WillowStyle`.
- **style_overgrowth_counter**: the bend comes out of the back: a cane at 2x that throws. Weighted damage at unlock: 0 -> 1.7; budget 2.12 from 8 stamina. Code: `overgrowth/WillowStyle`.
- **style_entropy_lead**: open hand .7+.1*tier (heel) or .75+.12*tier (back of it). Weighted damage at unlock: 0 -> 0.83; budget 1 from 2 stamina. Code: `entropy/OpenHandStyle`.
- **style_entropy_rear**: open hand .7+.1*tier (heel) or .75+.12*tier (back of it). Weighted damage at unlock: 0 -> 0.83; budget 1 from 2 stamina. Code: `entropy/OpenHandStyle`.
- **style_entropy_flourish**: both palms 1.2+.2*tier, and a free print. Weighted damage at unlock: 0 -> 1.4; budget 2 from 5 stamina. Code: `entropy/OpenHandStyle`.
- **style_entropy_low**: palm to the knee 1.2+.2*tier, and old legs get older. Weighted damage at unlock: 0 -> 1.4; budget 2 from 5 stamina. Code: `entropy/OpenHandStyle`.
- **style_entropy_counter**: a hand down the arm that swung (what it holds breaks on its next blow), then a palm at 1.8x. Weighted damage at unlock: 0 -> 2.66; budget 2.12 from 8 stamina. Code: `entropy/OpenHandStyle`.
- **style_duplication_lead**: jab .75+.11*tier, and the next one's hook .8+.13*tier (each of them in reach adds half again). Weighted damage at unlock: 0 -> 0.86; budget 1 from 2 stamina. Code: `duplication/TagStyle`.
- **style_duplication_rear**: jab .75+.11*tier, and the next one's hook .8+.13*tier (each of them in reach adds half again). Weighted damage at unlock: 0 -> 0.86; budget 1 from 2 stamina. Code: `duplication/TagStyle`.
- **style_duplication_flourish**: over its bent back with a heel 1.35+.24*tier. Weighted damage at unlock: 0 -> 1.6; budget 2 from 5 stamina. Code: `duplication/TagStyle`.
- **style_duplication_low**: both go low 1.2+.2*tier, off its feet. Weighted damage at unlock: 0 -> 1.4; budget 2 from 5 stamina. Code: `duplication/TagStyle`.
- **style_duplication_counter**: both sides of them shut with it in between .9+.05 a Power Level, then a jab at 1.8x. Weighted damage at unlock: 0 -> 2.65; budget 2.12 from 8 stamina. Code: `duplication/TagStyle`.
- **style_mirage_lead**: a blow from the side they aren't watching .75+.12*tier (first) or .8+.13*tier (second). Weighted damage at unlock: 0 -> 0.87; budget 1 from 2 stamina. Code: `mirage/MisdirectionStyle`.
- **style_mirage_rear**: a blow from the side they aren't watching .75+.12*tier (first) or .8+.13*tier (second). Weighted damage at unlock: 0 -> 0.87; budget 1 from 2 stamina. Code: `mirage/MisdirectionStyle`.
- **style_mirage_flourish**: a hammer that isn't there, 1.4+.22*tier to whoever is under it. Weighted damage at unlock: 0 -> 1.62; budget 2 from 5 stamina. Code: `mirage/MisdirectionStyle`.
- **style_mirage_low**: their feet from under them .9+.15*tier. Weighted damage at unlock: 0 -> 1.05; budget 1.39 from 5 stamina. Code: `mirage/MisdirectionStyle`.
- **style_mirage_counter**: just in reach .95+.05 a Power Level, then a blow at 2x. Weighted damage at unlock: 0 -> 2.74; budget 2.12 from 8 stamina. Code: `mirage/MisdirectionStyle`.
- **style_time_manipulation_lead**: two fingers or a palm .75+.1*tier; takes its second. Weighted damage at unlock: 0 -> 0.85; budget 1 from 2 stamina. Code: `time/TimeCombat`.
- **style_time_manipulation_rear**: two fingers or a palm .75+.1*tier; takes its second. Weighted damage at unlock: 0 -> 0.85; budget 1 from 2 stamina. Code: `time/TimeCombat`.
- **style_time_manipulation_flourish**: a snap of the fingers 1.25+.2*tier, and every second held ends at once. Weighted damage at unlock: 0 -> 1.45; budget 2 from 5 stamina. Code: `time/TimeCombat`.
- **style_time_manipulation_low**: two fingers behind the knee 1.2+.2*tier, off its feet. Weighted damage at unlock: 0 -> 1.4; budget 2 from 5 stamina. Code: `time/TimeCombat`.
- **style_time_manipulation_counter**: Not There: the blow it threw, turned round on the next strike: 1.5 at least, and its own damage, 8 at most, if it hits harder than that. Weighted damage at unlock: 0 -> 2.35; budget 2.12 from 8 stamina. Code: `time/TimeCombat`.

## Core moves

### Telepathy

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `telepathy_read_mind` | 1 | 8 + 2/s | 0.75s | 7 / 0.7s, Level 1 | held read; builds Focus; 2 a second while held (up to 6 s) |
| 2 | `telepathy_suggestion` | 3 | 21 | 9.5s | 25 / 12s, Level 3 | a 5 s command on one mind |
| 3 | `telepathy_mind_link` | 6 | 18 | 5.5s | 27 / 0.6s, Level 6 | links willing minds (no damage) |
| 4 | `telepathy_puppet` | 10 | 16 + 6/s | 12s | 50 / 51.75s, Level 10 | a short windup, then held for as long as it is paid for: 6 a second at Level 10, falling evenly to 3 at Level 20 (recovery stops; no Strain); a mob's tricks are its own small blows, and your own body stands defenceless meanwhile (Trello, December 2026: was 40 for a fixed hold under Strain) |
| 5 | `telepathy_nightmare` | 15 | 63 | 47s | 72 / 63s, Level 15 | 5 s of fear on everyone linked |

### Superspeed

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `speed_accelerate` | 1 | 0 | 0s | 0 / 0s, Level 1 | toggle; 3 a second while running (6 in Redline) |
| 2 | `speed_blitz` | 1 | 23 | 2.5s | 14 / 2s, Level 1 | four blows of 2.5 after a 22-block rush (a gap-closer: half its distance counts) |
| 3 | `speed_snatch` | 3 | 16 | 4.75s | 20 / 10s, Level 3 | takes items, shots and a weapon |
| 4 | `speed_cyclone` | 6 | 38 + 4/s | 17s | 30 / 12s, Level 10 | 3 s of wind: 1.2 + 0.3/tier every half second, lift, no air; 4/s throughout the owned vortex, including its first ticks and anchored storm; Wind Arms on the same key also drains 4/s |
| 5 | `speed_lightspeed` | 15 | 88 | 66s | 50 / 45s, Level 15 | 8 + tier + Momentum/5 to everything on a 48-block line |

### Regeneration

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `regeneration_rapid_mending` | 1 | 16 | 15s | 25 / 25s, Level 1 | spends Regrowth on an instant heal (Regrowth limits it) |
| 2 | `regeneration_blood_gift` | 3 | 16 | 4.75s | 21 / 22.5s, Level 3 | heals a friend; held, a stream |
| 3 | `regeneration_indestructible` | 6 | 32 | 14s | 40 / 60s, Level 6 | 10 s: no knockback, dulled pain, hard punches |
| 4 | `regeneration_healing_aura` | 10 | 34 | 15s | 36 / 36s, Level 10 | 10 s: friends heal with you; you share their wounds |
| 5 | `regeneration_second_life` | 15 | 55 | 90s | 40 / 90s, Level 15 | a friend heals fully and cheats death once (also 50 Regrowth) |

### Flight

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `flight_toggle` | 1 | 0 + 4/s | 0s | 0 / 0s, Level 1 | toggle; 4 a second flying forward, 1.5 hovering (Trello, November 2026: was 9 and 4); cruise's own strikes (the boom's shockwave, ram, dive strike, wingtip vortices; December 2026) are paid in speed and Momentum, not stamina |
| 2 | `flight_launch` | 1 | 12 | 2s | 18 / 3s, Level 1 | Skyburst: a dash of up to 20 blocks; driven into the ground, a 1-5 blast (unpriced: it ends the dash); its wait counts from the dash's end |
| 3 | `flight_dive_bomb` | 3 | 29 | 8.75s | 28 / 6s, Level 6 | 6 + tier + Momentum on landing, a pressure wave of 4.9 to 9.5 blocks |
| 4 | `flight_skyward_grab` | 6 | 31 | 9.25s | 30 / 5s, Level 10 | a foe is carried 48 blocks up, spun and thrown (a fall most mobs die of; priced at 10, since water, slow fallers and big mobs live and it takes 2 s); a friend is carried |
| 5 | `flight_cyclone` | 15 | 70 + 12/s | 52s | 47 / 22.5s, Level 15 | Tempest: lifts and bursts everything round its eye; 12/s while the storm runs |

### Electrokinesis

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `electro_chain_lightning` | 1 | 8 + 15/s | 0.7s | 18 / 1.5s, Level 1 | a bolt of 3.6 and a turn on the line. Also a rung; held, Live Current (15 a second) |
| 2 | `electro_ball_lightning` | 1 | 12 | 3s | 25 / 3s, Level 3 | a drifting knot: 2.4 to each foe it passes, and each is on the line. Also a rung for each |
| 3 | `electro_storm_surge` | 3 | 12 + 6/s | 3s | 94 / 72s, Level 15 | Dead Short: the line closes, 1.2 x (2 + its turns) to everyone on it (its price is the strikes that laid it); held, 6 a second |
| 4 | `electro_ride_the_lightning` | 6 | 18 + 10/s | 5s | 30 / 5s, Level 10 | along the line, 2.5 to what is passed; held, nothing can touch you (10 a second) |
| 5 | `electro_thunderstrike` | 10 | 30 + 5/s | 8s | 39 / 8s, Level 6 | 7.2 where it was called, and the line closes half as hard again; held, one strike a second (5 a second) |

### Vibe

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `vibe_blast` | 1 | 10 + 9/s | 0.6s | 9 / 1.1s, Level 1 | one ring, 4 + tier; held, 1.2 + 0.35/tier every 6 ticks while it drains |
| 2 | `vibe_breach` | 1 | 20 | 6s | 20 / 6.5s, Level 3 | two-way portals; quick ones under your feet, ahead of you or under a blow |
| 3 | `vibe_read` | 3 | 14 + 5/s | 4.25s | 12 / 5s, Level 6 | replays a scene's fights; held, every beat within 32 blocks (5 a second) |
| 4 | `vibe_breach_guard` | 6 | 22 + 6/s | 6.5s | 21 / 8.5s, Level 10 | a round door that swallows shots and gives them back; held, as wide as a doorway (6 a second) |
| 5 | `vibe_frequency_lock` | 10 | 42 | 17s | 42 / 17s, Level 15 | Rift Fall: everyone in the ring drops out of a sky breach, 6 + 2/tier. Warned for a second, so they can walk out of it |

### Matter Assembly

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `matter_assembly_barricade` | 1 | 8 | 1.5s | 12 / 3s, Level 1 | a 3x2 crystal panel, floor or mirror (6 Matter) |
| 2 | `matter_assembly_shard_lance` | 1 | 12 | 1s | 14 / 1.5s, Level 1 | a shard up to 64 blocks; ricochets twice off your own matter |
| 3 | `matter_assembly_causeway` | 3 | 20 | 6s | 22 / 8s, Level 3 | 8 s of walking on air |
| 4 | `matter_assembly_cage` | 6 | 19 | 5.75s | 30 / 11s, Level 6 | a Launch Pad for 20 s: throws friends, launches foes (4 Matter) |
| 5 | `matter_assembly_cathedral` | 15 | 70 | 52s | 70 / 50s, Level 15 | three turrets for 20 s |

### Invisibility

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `invisibility_fade` | 1 | 6 + 2/s | 0.5s | 6 / 0.5s, Level 1 | toggle; 2 a second walking, 1 crouched or still, 4 sprinting, +1 per friend |
| 2 | `invisibility_silent_step` | 1 | 14 | 2s | 14 / 4s, Level 1 | Lens Shield: 3 s, 70% off frontal harm, stops shots |
| 3 | `invisibility_unseen_strike` | 3 | 14 | 2s | 16 / 4s, Level 3 | Force Bridge: a 12-block span |
| 4 | `invisibility_shroud` | 6 | 29 | 13s | 25 / 10s, Level 6 | Bubble: 5 s hold, then a crush (6 + 2/tier) |
| 5 | `invisibility_ghost_protocol` | 15 | 77 | 58s | 90 / 90s, Level 15 | Force Nova: heavy damage and a throw in 12 blocks |

### Telekinesis

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `telekinesis_push` | 1 | 8 | 0.75s | 12 / 1.5s, Level 1 | Shove: a palm along the cone (2 + tier/4) |
| 2 | `telekinesis_grip` | 3 | 24 + 6/s | 7.25s | 30 / 10s, Level 3 | hold (swing it through foes), then a throw; a meteor held pays this table drain times MeteorGeometry.gripCost: a falling star 3 a second, a great meteor 2.4 to 6 by the rock left (December 2026) |
| 3 | `telekinesis_bullet_stop` | 6 | 22 | 10s | 32 / 21s, Level 6 | catches every shot, then turns them |
| 4 | `telekinesis_disarm` | 10 | 16 | 4.75s | 20 / 8s, Level 10 | plucks a weapon away; a free second press flings it back |
| 5 | `telekinesis_storm` | 15 | 79 | 59s | 94 / 72s, Level 15 | lifts and slams everyone round you |

### Hydrokinesis

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `hydro_water_whip` | 1 | 10 | 0.75s | 10 / 0.7s, Level 1 | 5 where it cracks, and there it lies; held, it drags them back |
| 2 | `hydro_wave_rider` | 1 | 15 | 4.5s | 22 / 8s, Level 6 | Call the Tide: 5.5 to everyone between it and you, once each; sprinting, it is ridden (pays as it goes) |
| 3 | `hydro_crashing_wave` | 3 | 22 | 6.5s | 26 / 6s, Level 1 | 6 to what it carries, 16 blocks; held, up to 10.2; sneaking, a wall that eats shots |
| 4 | `hydro_octopus_form` | 6 | 30 | 14s | 30 / 14s, Level 3 | 5 s of eight arms wherever it lies, or 10 s worn: shots eaten, a third off blows |
| 5 | `hydro_maelstrom` | 10 | 79 + 12/s | 59s | 95 / 75s, Level 15 | a whirl that pulls in and ends (9), or a waterspout that drags and drowns; 12/s while the spout runs |

### Power Amplification

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `amp_supercharge` | 1 | 14 | 4.25s |  | 15 s Surge on an ally (+25% harm, -25% cost and cooldowns); held, an Overcharge (50 Charge) |
| 2 | `amp_red_lightning` | 1 | 11 | 1s |  | a bolt of 4 + tier (more with Charge), or a beam through a line |
| 3 | `amp_shock_therapy` | 3 | 14 | 2s |  | clears mind control, stuns and slows; stands a downed friend up |
| 4 | `amp_jumpstart` | 6 | 16 | 2.5s |  | doors, levers, furnaces x4 for 30 s, batteries, a mount x2 |
| 5 | `amp_thousand_times` | 15 | 60 | 45s |  | every ally within 10 blocks overcharged, no backlash |

### Shapeshifting

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `shapeshift_morph` | 1 | 0 | 1s | 0 / 1s, Level 1 | a form pays its own size cost and drain |
| 2 | `shapeshift_instinct` | 3 | 0 | 0.3s | 0 / 0.3s, Level 3 | each form's move pays its own cost |
| 3 | `shapeshift_decoy` | 6 | 16 | 4.75s | 16 / 10s, Level 6 | a shell that draws the hunt for 6 s |
| 4 | `shapeshift_reflection` | 10 | 21 | 6.25s | 18 / 12s, Level 10 | become your attacker; its kind forget you |
| 5 | `shapeshift_nightmare` | 15 | 55 | 41s | 40 / 30s, Level 15 | 5 s of fear in 12 blocks |

### Pyrokinesis

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `pyro_flare` | 1 | 16 | 1.25s | 14 / 1.25s, Level 1 | a spear of 4 that sets one foe alight; drawn out, up to 8 through three. Sneaking, a fire snatched and thrown back |
| 2 | `pyro_flame_palm` | 1 | 9 + 12/s | 2s | 12 / 4s, Level 1 | a puff that opens what is dark (its price is most of a burst); held, the cone, 1.4 four times a second (12 a second); sneaking, the long breath in |
| 3 | `pyro_ring_of_fire` | 3 | 27 | 12s | 35 / 15s, Level 3 | a ring that lights whoever it lands round (3) and stands 5.5 s; sneaking, all in it go dark |
| 4 | `pyro_backdraft` | 6 | 12 | 4s | 25 / 5s, Level 6 | Flame Flight toggle; 6-10 a second |
| 5 | `pyro_inferno` | 10 | 61 | 46s | 76 / 48s, Level 15 | Sunfall: 11 where it is dropped, up to 18 once it has drunk what burns; sneaking, the black sun |

### Cryokinesis

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `cryo_frost_bolt` | 1 | 8 | 1s | 14 / 1s, Level 1 | held stream; pulses pay as they go |
| 2 | `cryo_flash_freeze` | 3 | 18 | 5.5s | 35 / 15s, Level 3 | an ice wall or ramp |
| 3 | `cryo_ice_wall` | 6 | 12 | 4s | 20 / 4s, Level 6 | Glacier Ride: held; 4-8 a second, 6 a leap, 2 a point of ram damage (2-5) |
| 4 | `cryo_glacial_spikes` | 10 | 27 | 12s | 30 / 10s, Level 10 | Crystal Prison: a hold, then a shatter (5 + tier) |
| 5 | `cryo_blizzard` | 15 | 79 | 59s | 88 / 72s, Level 15 | Whiteout |

### Empathic Mimicry

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `mimicry_echo_1` | 1 | copied x1.2 | copied x1.5 | 0 / 1s, Level 1 | the copied move's own cost x1.2 (x1 with Peter's Burden, or within reach of whoever it came from with Kindred Echo), and its cooldown x1.5 (x1 overcharged with Twin Echo) |
| 2 | `mimicry_echo_2` | 3 | copied x1.2 | copied x1.5 | 0 / 1s, Level 3 | the copied move's own cost x1.2 (x1 with Peter's Burden, or within reach of whoever it came from with Kindred Echo), and its cooldown x1.5 (x1 overcharged with Twin Echo) |
| 3 | `mimicry_echo_3` | 6 | copied x1.2 | copied x1.5 | 0 / 1s, Level 6 | the copied move's own cost x1.2 (x1 with Peter's Burden, or within reach of whoever it came from with Kindred Echo), and its cooldown x1.5 (x1 overcharged with Twin Echo) |
| 4 | `mimicry_echo_4` | 10 | copied x1.2 | copied x1.5 | 0 / 1s, Level 10 | the copied move's own cost x1.2 (x1 with Peter's Burden, or within reach of whoever it came from with Kindred Echo), and its cooldown x1.5 (x1 overcharged with Twin Echo) |
| 5 | `mimicry_echo_5` | 15 | copied x1.2 | copied x1.5 | 0 / 1s, Level 15 | the copied move's own cost x1.2 (x1 with Peter's Burden, or within reach of whoever it came from with Kindred Echo), and its cooldown x1.5 (x1 overcharged with Twin Echo) |

Switching sets on the memory wheel (or a tap of B) costs 5 stamina (2.5 with Light Heart), `mimicry_switch`; it never pauses recovery.

### Power Absorption

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `power_absorption_absorb` | 1 | 10 + 6/s | 2s |  | a tap senses every power within 48 blocks; held on someone with a power, a 3 s draw (6 a second) takes it; Shift lets it go (free); 30 s before another can be taken |
| 2 | `power_absorption_taken_1` | 1 | copied x1 | copied x1 |  | the held power's own move: its owner's cost and cooldown, at your own level |
| 3 | `power_absorption_taken_2` | 1 | copied x1 | copied x1 |  | the held power's own move: its owner's cost and cooldown, at your own level |
| 4 | `power_absorption_taken_3` | 1 | copied x1 | copied x1 |  | the held power's own move: its owner's cost and cooldown, at your own level |
| 5 | `power_absorption_taken_4` | 1 | copied x1 | copied x1 |  | the held power's own move: its owner's cost and cooldown, at your own level |

### Radiation

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `radiation_radiant_touch` | 1 | 14 | 1s | 15 / 1s, Level 1 | a cone of 3 + tier to up to six |
| 2 | `radiation_pulse` | 3 | 22 | 6.5s | 26 / 6.4s, Level 3 | Fission Leap: a blast and a launch; the slam is free |
| 3 | `radiation_emp` | 6 | 20 | 9s | 24 / 14s, Level 6 | kills machines for 10 s, shoves, reveals, vents Core |
| 4 | `radiation_meltdown_beam` | 10 | 18 + 12/s | 6s | 25 / 6s, Level 10 | a held beam that spends Core; 12 a second while held (up to 5 s) |
| 5 | `radiation_exploding_man` | 15 | 120 | 300s | 140 / 450s, Level 15 | Critical Mass: a 24-block nuclear blast after 25 s |

### Phasing

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `phasing_shift` | 1 | 10 | 4s | 4 / 0.3s, Level 1 | Earth Stamp: 2 x Root to foes within 3.5 blocks, a shove and a second's slow, and Root filled at once; every 4 s (Trello, December 2026: Horse Stance, a held toggle, was removed). Shift: Seismic Stomp |
| 2 | `phasing_reach` | 1 | 14 | 2s | 16 / 3s, Level 1 | Rock Strike: lift a stone (6 + tier) or hold for a boulder; the punch is free |
| 3 | `phasing_embed` | 3 | 19 | 5.75s | 24 / 10s, Level 3 | Earth Shackle: a 3 + tier s hold, 50% more taken; Crush (4 + tier) is free |
| 4 | `phasing_sink` | 6 | 20 | 3s | 20 / 2s, Level 6 | Pillar (4 + tier and a throw, or a lift for you) or a wall that stops shots and shoves (5 + tier) |
| 5 | `phasing_hollow` | 15 | 80 | 60s | 60 / 45s, Level 15 | Rising Mountain: a telegraphed lift and slam, 8 + 2/tier to all on it |

### Time Manipulation

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `time_blink` | 1 | 4 + 0.3/block | 3s | 25 / 6s, Level 1 | Fold Space: 4 to start, 0.3 for every block folded; 3 s cooldown at Levels 1-2, 2 s, 1 s, 0.5 s, then 0.25 s from Level 15. Behind a foe, it takes its second |
| 2 | `time_slow` | 1 | 10 + 5/s | 2s | 56 / 27s, Level 1 | Between Seconds: held at Slow, Slower or Slowest for 3, 4 or 5 a second (the drain here is the Slowest's; recovery stops); Shift + press from Level 6 is Freeze, the time_stop row (Trello #271) |
| 2 | `time_stop` | 6 | 20 + 12/s | 10s | 60 / 31.5s, Level 6 | Freeze, Shift + Between Seconds: held, 12/10/8 a second by tier (recovery stops); always takes one companion touching you |
| 3 | `time_trade_places` | 6 | 14 | 6s |  | Trade Places: swap places with a creature or player you see within 32 blocks; a foe arrives without its second and has to find you again |
| 4 | `time_rewind` | 3 | 120 | 240s | 130 / 240s, Level 10 | Rewrite the Moment: most of a tank and a long recovery for the tap's 15 s; held, the dial winds 5 to 30 s and both scale by 0.6 + 0.4 x seconds/15 (73% at 5 s, 140% at 30 s; Trello #200) |
| 4 | `time_rewind_self` | 3 | 26 | 20s |  | Rewrite the Moment, only a part of it: the fall, the road, you (5 s), or them (4 s) |
| 5 | `time_second_self` | 10 | 70 | 120s |  | The Other You: a second body for half a minute (a minute from Level 15) that fights, mines and takes your place (swaps and orders are free; Trello #200, replacing Walk the Past) |

### Sonic Resonance

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `sonic_cry` | 1 | 12 | 1s | 18 / 1.25s, Level 1 | tap: 4 + 1.2/tier in a narrow cone; held: 12 a second |
| 2 | `sonic_note` | 3 | 14 | 4.25s | 16 / 4.8s, Level 3 | a lure that plays 8 s |
| 3 | `sonic_wall` | 6 | 22 | 10s | 23 / 11.25s, Level 6 | 5 s that turns shots back |
| 4 | `sonic_vault` | 10 | 16 | 2.5s | 25 / 4s, Level 10 | a leap and a safe landing |
| 5 | `sonic_crescendo` | 15 | 68 | 51s | 48 / 48s, Level 15 | a charged cone, 6 + 10 x charge + tier, after up to 3 s of build |

### Quake

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `quake_shockwave` | 1 | 13 | 1s | 15 / 1.5s, Level 1 | 3 + 1.5/tier, a throw, shots shaken to dust |
| 2 | `quake_resonate` | 3 | 24 | 7.25s | 18 / 8s, Level 3 | 3 s of shaking (1.5 + tier/2 a pulse), a stagger |
| 3 | `quake_fault_line` | 6 | 28 | 8.5s | 30 / 4.8s, Level 6 | a racing crack: (4 + tier) and a launch |
| 4 | `quake_blast` | 10 | 10 | 0s | 10 / 0s, Level 10 | held beam; it drains per second |
| 5 | `quake_earthquake` | 15 | 81 | 61s | 102 / 78s, Level 15 | seconds of shaking, then an aftershock |

### Aurora

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `aurora_pull` | 1 | 11 + 4/s | 1.2s |  | yanks a foe about 10 blocks: 1.6, or 3 in iron; held, a reel (4 a second) |
| 2 | `aurora_ribbons` | 1 | 10 + 5/s | 3s |  | a whip of 2 that binds the legs about 2 s; held, hung up (5 a second) |
| 3 | `aurora_volley` | 3 | 14 + 5/s | 1.25s |  | three Lodes that go out and come home; held, a grinding ring (5 a second) |
| 4 | `aurora_repulse` | 6 | 16 | 3.5s |  | a ring that throws foes and turns shots; held, a bigger one |
| 5 | `aurora_field` | 10 | 12 + 5/s | 2.5s |  | a quick field in front; held, a dome over friends (5 a second) |

### Sunborn

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `sunborn_sunshot` | 1 | 6 | 0.5s |  | a shot of 4 a foe can step out of; also spends Daylight |
| 2 | `sunborn_burning_glass` | 1 | 10 + 4/s | 1.25s |  | a short beam of about 4; held, it burns on (4 a second and Daylight) |
| 3 | `sunborn_flash` | 3 | 14 | 5s |  | blinds a cone: foes can still move and swing, so it counts as a third of its 3 s |
| 4 | `sunborn_sunspot` | 6 | 18 + 4/s | 4.5s |  | a telegraphed column on a fixed spot; held, steered (4 a second and Daylight) |
| 5 | `sunborn_prism` | 10 | 12 | 4s |  | splits the next three shots; each shot is paid for by itself |

### Worldwalking

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `worldwalking_drawing_cut` | 1 | 9 | 0.6s |  | a cut of 5 that leaves a seam; held, a shard thrown up to 24 blocks |
| 2 | `worldwalking_step_aside` | 1 | 8 | 0.8s |  | up to 4 blocks in pieces, or out of a seam up to 48 off; held, 5 s in the old land |
| 3 | `worldwalking_sheathe` | 3 | 11 | 1.2s |  | 3.8 through whoever a shard passes or a seam shuts on; mends cracks. Fixed: calling the shards home is half of every other move |
| 4 | `worldwalking_exile` | 6 | 16 + 4.4/s | 3.5s |  | a foe out of the fight for 4 s, then 2.5 as it is thrown out; held, up to 8 s (4.4 a second) |
| 5 | `worldwalking_borrowed_ground` | 10 | 16 | 4.5s |  | a wall, bridge, platform or ramp for 20 s; a boulder of 9 where it lands |

### Redshift

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `redshift_flyby` | 1 | 8 + 4/s | 0.7s |  | past a foe up to 10 blocks off, and a palm of 2.4 that turns it round; held, on to the next (4 a second) |
| 2 | `redshift_orbit` | 1 | 8 + 2/s | 0.8s |  | round whatever they look at and off faster, 2 to a foe in the middle; held, lap after lap (2 a second) |
| 3 | `redshift_dead_stop` | 3 | 10 + 3/s | 1s |  | the late light brought home, 1.5 for each image that goes through somebody (three at Level 3); held, Slow Light, 3 a second and an image a second |
| 4 | `redshift_wake` | 6 | 14 | 3s |  | foes, shots and TNT towed along the road, 1.8 as they are thrown off it; held, a road for friends for 10 s |
| 5 | `redshift_bow_shock` | 10 | 16 + 4/s | 4s |  | a front of 4.6 up to 16 blocks out, turning shots; held, carried ahead as they run (4 a second) |

### Heavyweight

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `heavyweight_take_hold` | 1 | 8 | 0.7s |  | a foe or a thing up on the shoulder (2.5 as its feet leave the ground), 1 a second for each weight past the first |
| 2 | `heavyweight_hurl` | 1 | 10 + 2/s | 0.6s |  | a throw of 6, 25% more for each weight past the first; held, a whirl of 3.2 a turn (2 a second) |
| 3 | `heavyweight_come_down` | 3 | 14 | 2.5s |  | a leap of up to 12 blocks (40 held) and a dent of 5.5 round where it ends |
| 4 | `heavyweight_barge` | 6 | 16 + 3/s | 3s |  | 8 blocks through whatever stands there, 5 and 2 more for the wall; held, up to 5 s (3 a second) |
| 5 | `heavyweight_got_it` | 10 | 12 + 3/s | 2s |  | one blow or shot caught in a second; held, the load is a shield (3 a second) |

### Shade

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `shade_underhand` | 1 | 10 + 2/s | 0.7s |  | a blow of 5 from behind, wherever the two shadows meet; held, it waits unseen and lands up to x2.2 (2 a second) |
| 2 | `shade_go_under` | 1 | 9 + 4/s | 1.2s |  | out of another shadow up to 24 blocks off; held, flat on the ground (4 a second on lit ground, 2.2 in the dark) |
| 3 | `shade_stay_put` | 3 | 14 + 3.2/s | 2.5s |  | legs held 3 s, though it can still turn and swing (half control); held, pulled under (3.2 a second) |
| 4 | `shade_lights_out` | 6 | 12 + 3.6/s | 2s |  | one light covered for 30 s; held, every light within 12 (3.6 a second) |
| 5 | `shade_hand_shadows` | 10 | 18 + 2/s | 3s |  | the Crocodile's bite of 7.5, wider and harder by a light; the other five shapes cost the same (held, 2 a second) |

### Overgrowth

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `overgrowth_burr` | 1 | 7 | 0.5s |  | a burr that pricks, then drags; picked ripe (8 s, or 4 on a foe) a pod of 9 within 3. Fixed: time pays for the pod |
| 2 | `overgrowth_tendril` | 1 | 8 | 0.8s |  | a leash up to 16 blocks that shortens over 8 s; picked ripe, 7 and a throw |
| 3 | `overgrowth_spring` | 3 | 6 | 0.7s |  | picks what was planted: each strikes for what it is worth. Fixed: planting it was paid for already |
| 4 | `overgrowth_hedge` | 6 | 16 | 3.5s |  | seven blocks of thorns that stop shots and hold foes; picked ripe, a volley of 6.5 |
| 5 | `overgrowth_tree` | 10 | 22 | 5s |  | a trunk, then a crown nine wide; picked ripe, 13 to whoever is beneath |

### Entropy

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `entropy_handprint` | 1 | 7 + 2/s | 0.6s |  | a print: one place old after 1.5 s, the rest after it. Also a streak; held, three times as fast (2 a second) |
| 2 | `entropy_bare_hand` | 1 | 7 + 5/s | 1.2s |  | half a second of catching one blow and breaking the blade; held, shots rot (5 a second) |
| 3 | `entropy_give_way` | 3 | 14 + 6/s | 1.3s |  | breaks everything old on one foe (its price is the prints); nothing old: 3; held, a lean (6 a second) |
| 4 | `entropy_hand_it_on` | 6 | 14 + 7/s | 3s |  | a print thrown 16 blocks, or a foe walked into its friends (7 a second). Also two streaks |
| 5 | `entropy_old_ground` | 10 | 18 + 7/s | 5s |  | a fan 10 blocks long that ages whoever stands on it; held, a ring out to 8 (7 a second). Also two streaks |

### Mirage

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `mirage_cry_wolf` | 1 | 10 + 2.4/s | 0.8s |  | a wolf foes give ground to; true, a bite of 4 a step of belief. Also a shimmer; held, driven (2.4 a second) |
| 2 | `mirage_come_true` | 1 | 6 + 3.2/s | 0.8s |  | one lie true for one blow; held, blow after blow at .35 (3.2 a second) |
| 3 | `mirage_false_front` | 3 | 12 + 2.4/s | 2s |  | a wall believers go round and can't see past, 20 s; held, a house (2.4 a second). Also a shimmer |
| 4 | `mirage_turncoat` | 6 | 16 + 2/s | 3s |  | a foe's friends set on it for 6 s; held, a brawl (2 a second). Also a shimmer |
| 5 | `mirage_tall_tale` | 10 | 20 + 2.8/s | 5s |  | a giant foes run from; true, a stamp of 6 a step, off their feet. Held, it walks (2.8 a second). Also a shimmer |

### Duplication

| Key | Move | Level | Stamina | Cooldown | Was | Pays for |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `duplication_step_out` | 1 | 8 | 0.5s |  | another body, for a share of their hearts; held, sent to a foe, a friend, a lever or a spot |
| 2 | `duplication_all_together` | 1 | 14 + 6/s | 1.5s |  | 7 from everyone in reach as one blow (priced as three: x2); held, the foe is up over their heads (6 a second) |
| 3 | `duplication_change_places` | 3 | 8 + 1/s | 1s |  | they are another of them, nothing moves; held, that one's eyes (1 a second) |
| 4 | `duplication_fold_in` | 6 | 12 | 1.5s |  | everyone home through what is between (5 each way), and what they took goes into the next blow |
| 5 | `duplication_scatter` | 10 | 24 | 6s |  | 7 to everyone within 5 (held, 9), knocked down; that one's hearts are spent, and each foe gives one back |

## Fighting styles

Strikes 2, finishers (kicks, claps, flourishes) 5 (Pressure Palm 6), dodges 8 and back dodges 11 (a speedster's
6 and 9, the Reckless Brawler's brace 6 and 9), and 0.9 s between dodges (0.7 s for a speedster). The lunge
(Movement + Forward) costs a dodge and has its own cooldown, 5 s at Level 1, 5% less a level, 1.5 s from Level 15
(`style_<power>_lunge`; `combat/FightingStyles.lungeCooldown`). Every one pauses recovery, so a long exchange of blows
is paid for.

## Power combos

Every combo costs each of its two players 20 stamina and starts one 60 s cooldown for both,
shared by every combo. Entries: `combo_thousand_thunders`, `combo_live_water`, `combo_thermal_shock`, `combo_comet`, `combo_ice_age`, `combo_ice_storm`, `combo_avalanche`, `combo_elsewhen`, `combo_stormgate`, `combo_shatter_note`, `combo_railgun`, `combo_synapse`, `combo_endless_fall`, `combo_many_doors`, `combo_firewhirl`, `combo_eruption`, `combo_jawbreaker`, `combo_drop_hammer`, `combo_earthfall`, `combo_echo_chamber`, `combo_containment`, `combo_war_horn`, `combo_ground_zero`, `combo_bottled_sun`, `combo_worst_fear`, `combo_overclock`.
True Blue (`combo_true_blue`, Aurora and Sunborn; [power-combos.md](power-combos.md#true-blue)) costs each 40 and starts
that same cooldown at 180 s: it needs no foe, burns everyone in its way for three seconds and breaks blocks.

## Coats and conjured armour

Gifts every holder of the power has, put on a key like a skill. Each is held for as long as its upkeep is paid; a
coat also pays 1.5 a blow that lands and 0.35 a block it digs (Flame, Charge, Stone) or 0.25 a point of wear kept
off the tool (Frost), and armour pays 5 to regrow a broken piece.

| Action | Power | Level | Stamina | Upkeep | Cooldown | What it does |
| --- | --- | --- | --- | --- | --- | --- |
| `cryo_imbue` | cryokinesis | 3 | 8 | 1/s | 1 s | Frost coat: +1 damage, chills, keeps the tool from wearing |
| `pyro_imbue` | pyrokinesis | 3 | 8 | 1/s | 1 s | Flame coat: +1 damage, sets alight, smelts what it digs |
| `electro_imbue` | electrokinesis | 3 | 8 | 1/s | 1 s | Charge coat: +1 damage, arcs to a second foe, digs faster |
| `phasing_imbue` | phasing | 3 | 8 | 1/s | 1 s | Stone coat: +2 damage, shoves, digs stone faster |
| `cryo_armor` | cryokinesis | 6 | 16 | 2/s | 5 s | Rime Mail: bare slots only; chills whoever strikes it |
| `phasing_armor` | phasing | 6 | 18 | 2.5/s | 5 s | Bedrock Mail: bare slots only; heavy, knockback-proof |

## Skill-tree and class abilities

Actives keep their designed order and are pulled 30% toward the middle of their band, then clamped: early actives
(row 2) 12-26, later actives 14-32, signatures 45-60. A skill's cooldown is held between 0.2 and 0.8 seconds per
stamina (25-45 s for a signature).

Every class ability is a Super: an Ultimate on the Super key that costs no stamina, has no cooldown and costs no
skill points to choose. A class is chosen when the power wakes, before any skill can be learned; its Super opens at
Power Level 15 and then waits on its class's Super meter ([classes.md](classes.md)). In the damage review
a full meter is worth Offense 88, Defense 74 and Support
79 stamina of effect, and an Offense Super's hold on its foe is its control.

The power ladder runs core abilities, then skills, then the Signature, then the Super: `balance.py` fails if any
power's Offense Super deals less than its Signature or any of its skills.

| Power | Skill | Kind | Stamina | Cooldown |
| --- | --- | --- | --- | --- |
| quake | Seismic Lance | skill | 23 (was 24) | 4.5s |
| quake | Fault Script | skill | 20 (was 18) | 4s |
| quake | Liquefaction | skill | 27 (was 28) | 13s |
| quake | Epicenter | skill | 52 | 35s |
| quake | Vibration Shell | skill | 26 (was 30) | 12s |
| quake | Counterforce | skill | 17 (was 14) | 3.5s (was 1s) |
| quake | Shake Loose | skill | 21 (was 20) | 10s |
| quake | Pressure Step | skill | 21 (was 22) | 5s |
| quake | Surgical Fracture | skill | 21 (was 20) | 6s |
| quake | Skipping Stone | skill | 16 (was 12) | 5s |
| quake | Heartquake | super:offense | free | a full Super meter |
| quake | Pressure Barrier | super:defense | free | a full Super meter |
| quake | Groundswell | super:support | free | a full Super meter |
| flight | Rescue Rush | skill | 20 | 6s |
| flight | Wind Sanctuary | skill | 27 (was 28) | 12s |
| flight | Windbreak | skill | 23 (was 22) | 12s |
| flight | Barrel Roll | skill | 4 (was 18) | 0s (was 5s) |
| flight | Cutback | skill | 24 | 10s |
| flight | Jetstream | skill | 24 | 10s |
| flight | Thermal Lance | skill | 23 (was 24) | 8s |
| flight | Wind Shear | skill | 23 (was 22) | 8s |
| flight | Vacuum Clap | skill | 28 (was 30) | 9s |
| flight | Microburst | skill | 52 | 35s |
| flight | Stratosphere | super:offense | free | a full Super meter |
| flight | Eye of the Storm | super:defense | free | a full Super meter |
| flight | Airlift | super:support | free | a full Super meter |
| cryokinesis | Crystal Lance | skill | 24 (was 26) | 5s |
| cryokinesis | Rime Loom | skill | 24 | 7s |
| cryokinesis | Frost Wheel | skill | 24 | 8s |
| cryokinesis | Frost Armor | skill | 26 (was 30) | 13s |
| cryokinesis | Stillheart Cocoon | skill | 25 (was 26) | 12s |
| cryokinesis | Floe Step | skill | 18 (was 16) | 8s |
| cryokinesis | Cold Snap | skill | 26 (was 32) | 9s |
| cryokinesis | Brittle Constellation | skill | 27 (was 28) | 9s |
| cryokinesis | Permafrost | skill | 25 (was 26) | 12s |
| cryokinesis | Absolute Zero | skill | 52 | 35s |
| cryokinesis | Glacier Fall | super:offense | free | a full Super meter |
| cryokinesis | Winter Citadel | super:defense | free | a full Super meter |
| cryokinesis | Hibernation | super:support | free | a full Super meter |
| electrokinesis | Opposites Attract | skill | 24 | 12s |
| electrokinesis | Circuit Breaker | skill | 23 (was 22) | 12s |
| electrokinesis | Lightning Rod | skill | 24 | 15s |
| electrokinesis | Blackout | skill | 47 (was 45) | 30s |
| electrokinesis | Kill Switch | skill | 17 (was 14) | 10s |
| electrokinesis | Jump Start | skill | 25 (was 26) | 20s (was 22s) |
| electrokinesis | Thunderhead | super:offense | free | a full Super meter |
| electrokinesis | Storm Shell | super:defense | free | a full Super meter |
| electrokinesis | Restart | super:support | free | a full Super meter |
| telekinesis | Pin | skill | 23 (was 24) | 5s |
| telekinesis | Flick | skill | 20 (was 18) | 6s |
| telekinesis | Beckon | skill | 14 (was 8) | 2.75s (was 2s) |
| telekinesis | Round Up | skill | 26 (was 35) | 12s |
| telekinesis | Juggle | skill | 24 | 6s |
| telekinesis | Knock Heads | skill | 25 (was 26) | 10s |
| telekinesis | Skyfall | skill | 52 | 35s |
| telekinesis | Vector Step | skill | 21 (was 22) | 8s |
| telekinesis | Levitate | skill | 18 (was 16) | 5s |
| telekinesis | Hand over Hand | skill | 21 (was 20) | 7s |
| telekinesis | Wrecking Hand | super:offense | free | a full Super meter |
| telekinesis | Stop Everything | super:defense | free | a full Super meter |
| telekinesis | Cradle | super:support | free | a full Super meter |
| telepathy | Drop It | skill | 21 (was 22) | 8s |
| telepathy | Persuasion | skill | 32 (was 40) | 20s |
| telepathy | Own Worst Enemy | skill | 24 | 10s |
| telepathy | Puppeteer | skill | 52 | 35s |
| telepathy | Far Hearing | skill | 19 (was 18) | 15.25s (was 20s) |
| telepathy | Memory Walk | skill | 20 (was 18) | 10s |
| telepathy | Saw It Coming | skill | 20 (was 18) | 14s |
| telepathy | Dream Double | skill | 26 (was 32) | 9s |
| telepathy | Hive Link | skill | 25 (was 26) | 20s (was 30s) |
| telepathy | Daydream | skill | 24 | 15s |
| telepathy | Mindbreak | super:offense | free | a full Super meter |
| telepathy | Not Here | super:defense | free | a full Super meter |
| telepathy | One Mind | super:support | free | a full Super meter |
| regeneration | Bloodletting | skill | 23 (was 24) | 8s |
| regeneration | Take the Wound | skill | 18 (was 16) | 8s |
| regeneration | In Harm's Way | skill | 21 (was 20) | 14s |
| regeneration | Adrenal Rush | skill | 26 (was 30) | 12s |
| regeneration | Adaptation | skill | 21 (was 20) | 16.75s (was 30s) |
| regeneration | No Holding Back | skill | 25 (was 26) | 12s |
| regeneration | Last One Standing | skill | 52 | 35s |
| regeneration | Play Dead | skill | 23 (was 24) | 15s |
| regeneration | Revive | skill | 28 (was 30) | 20s |
| regeneration | Pass It On | skill | 23 (was 22) | 12s |
| regeneration | Can't Stop Me | super:offense | free | a full Super meter |
| regeneration | Unkillable | super:defense | free | a full Super meter |
| regeneration | Lifeblood | super:support | free | a full Super meter |
| time_manipulation | Stasis Seal | skill | 24 | 10s |
| time_manipulation | Stopped Clock | skill | 23 (was 22) | 18s |
| time_manipulation | Spatial Anchor | skill | 16 (was 15) | 3.25s (was 3s) |
| time_manipulation | Shortcut | skill | 24 | 10s |
| time_manipulation | Singularity | skill | 51 (was 50) | 35s |
| time_manipulation | Fast Forward | skill | 21 (was 20) | 12s |
| time_manipulation | Hold That Thought | skill | 25 (was 26) | 20s |
| time_manipulation | Ten Past Ten | super:offense | free | a full Super meter |
| time_manipulation | Lifeline | super:defense | free | a full Super meter |
| time_manipulation | Borrowed Hours | super:support | free | a full Super meter |
| radiation | Gamma Lance | skill | 19 (was 18) | 5s |
| radiation | Blowback | skill | 24 | 8s |
| radiation | Heat Vent | skill | 14 (was 10) | 10s |
| radiation | Fission Star | skill | 52 | 35s |
| radiation | Lead Skin | skill | 23 (was 24) | 15s |
| radiation | Reactor Core | skill | 14 (was 6) | 11.25s (was 15s) |
| radiation | Fuel Rod | skill | 25 (was 26) | 12s |
| radiation | Decontaminate | skill | 20 | 12s |
| radiation | Quarantine | skill | 27 (was 28) | 16s |
| radiation | Glowing Path | skill | 27 (was 28) | 20s |
| radiation | Point of No Return | super:offense | free | a full Super meter |
| radiation | Lead Heart | super:defense | free | a full Super meter |
| radiation | Cherenkov Hearth | super:support | free | a full Super meter |
| sonic_resonance | Focused Shriek | skill | 24 (was 26) | 5s |
| sonic_resonance | Shatter Note | skill | 21 (was 20) | 6s |
| sonic_resonance | Supersonic | skill | 25 (was 26) | 12s |
| sonic_resonance | Standing Wave | skill | 52 | 35s |
| sonic_resonance | Dissonant Wave | skill | 26 (was 30) | 9s |
| sonic_resonance | Slapback | skill | 24 | 8s |
| sonic_resonance | Echo Map | skill | 18 (was 16) | 14.5s (was 20s) |
| sonic_resonance | Resonant Guard | skill | 26 (was 30) | 11s |
| sonic_resonance | Quiet Zone | skill | 25 (was 26) | 20s |
| sonic_resonance | Counterpoint | skill | 23 (was 22) | 12s |
| sonic_resonance | Final Movement | super:offense | free | a full Super meter |
| sonic_resonance | Dead Air | super:defense | free | a full Super meter |
| sonic_resonance | Anthem | super:support | free | a full Super meter |
| superspeed | Reflex Focus | skill | 20 | 8s |
| superspeed | Speed Mirage | skill | 21 (was 20) | 12s |
| superspeed | Special Delivery | skill | 24 | 12s |
| superspeed | Momentum Strike | skill | 26 (was 28) | 9s |
| superspeed | Lightning Throw | skill | 20 (was 18) | 5s |
| superspeed | Delayed Reaction | skill | 24 | 10s |
| superspeed | Lightning Round | skill | 52 | 35s |
| superspeed | Slipstream Rescue | skill | 23 (was 24) | 6s |
| superspeed | Perception | skill | 14 (was 22) | 3s (was 15s) |
| superspeed | Close Call | skill | 23 (was 22) | 16s |
| superspeed | Around the World | super:offense | free | a full Super meter |
| superspeed | Between Heartbeats | super:defense | free | a full Super meter |
| superspeed | Rescue Run | super:support | free | a full Super meter |
| pyrokinesis | Ember Lash | skill | 23 (was 22) | 6s |
| pyrokinesis | Ember Mine | skill | 21 (was 20) | 5s |
| pyrokinesis | Flashover | skill | 28 (was 30) | 14s |
| pyrokinesis | Heat Mantle | skill | 25 (was 26) | 15s |
| pyrokinesis | Cauterizing Flame | skill | 23 (was 24) | 15s |
| pyrokinesis | Fire Shepherd | skill | 14 (was 10) | 6s |
| pyrokinesis | Phoenix | skill | 54 (was 55) | 30s |
| pyrokinesis | Wingbeat | skill | 25 (was 26) | 11s |
| pyrokinesis | Rising Sun | super:offense | free | a full Super meter |
| pyrokinesis | Living Flame | super:defense | free | a full Super meter |
| pyrokinesis | Bonfire Vigil | super:support | free | a full Super meter |
| invisibility | Vanishing Touch | skill | 19 (was 18) | 10s |
| invisibility | Vanishing Squad | skill | 28 (was 30) | 22.5s (was 30s) |
| invisibility | Blindfold | skill | 21 (was 20) | 15s |
| invisibility | Force Barrier | skill | 23 (was 24) | 15s |
| invisibility | Force Disc | skill | 21 (was 20) | 15s |
| invisibility | Skipping Lens | skill | 24 | 12s |
| invisibility | Bastion | skill | 52 | 35s |
| invisibility | Pinpoint | skill | 16 (was 14) | 6s |
| invisibility | Pressure Mine | skill | 23 (was 22) | 12s |
| invisibility | Kinetic Shell | skill | 28 (was 30) | 20s |
| invisibility | Crush Box | super:offense | free | a full Super meter |
| invisibility | Mirror Skin | super:defense | free | a full Super meter |
| invisibility | Vanishing Act | super:support | free | a full Super meter |
| phasing | Earth Gauntlet | skill | 21 (was 22) | 8s |
| phasing | Avalanche | skill | 25 (was 26) | 10s |
| phasing | Rockfall | skill | 25 (was 26) | 10s |
| phasing | Stone Skin | skill | 20 | 15s |
| phasing | Quicksand | skill | 27 (was 28) | 15s |
| phasing | Landslip | skill | 24 | 12s |
| phasing | Mountain Armor | skill | 52 | 35s |
| phasing | Tunnel | skill | 19 (was 18) | 12s |
| phasing | Earth Surf | skill | 23 (was 22) | 10s |
| phasing | Burrowing Fang | skill | 24 | 9s |
| phasing | Earth's Embrace | super:offense | free | a full Super meter |
| phasing | Stone Fortress | super:defense | free | a full Super meter |
| phasing | Mountain Hall | super:support | free | a full Super meter |
| empathic_mimicry | Borrowed Strike | skill | 21 (was 22) | 5s |
| empathic_mimicry | Sense Powers | skill | 18 (was 16) | 14.5s (was 20s) |
| empathic_mimicry | Empathic Surge | skill | 24 (was 26) | 15s |
| empathic_mimicry | Overcharge | skill | 17 (was 14) | 10s |
| empathic_mimicry | Chorus | skill | 52 | 35s |
| empathic_mimicry | Calm | skill | 19 (was 18) | 12s |
| empathic_mimicry | Absorb Pain | skill | 21 (was 20) | 12s |
| empathic_mimicry | Everything at Once | super:offense | free | a full Super meter |
| empathic_mimicry | Mirror Soul | super:defense | free | a full Super meter |
| empathic_mimicry | Shared Gift | super:support | free | a full Super meter |
| matter_assembly | Switchback | skill | 20 | 6s |
| matter_assembly | Felled Span | skill | 24 | 10s |
| matter_assembly | Drawbridge | skill | 20 (was 18) | 4s (was 3s) |
| matter_assembly | Scattershot | skill | 21 (was 22) | 5s |
| matter_assembly | Round Trip | skill | 23 (was 22) | 7s |
| matter_assembly | Kaleidoscope | skill | 27 (was 28) | 9s |
| matter_assembly | Ballista | skill | 52 | 35s |
| matter_assembly | Folded Shelter | skill | 21 (was 22) | 8s |
| matter_assembly | Breakaway | skill | 23 (was 22) | 15s |
| matter_assembly | Rescue Cradle | skill | 20 (was 18) | 6s |
| matter_assembly | Grand Design | super:offense | free | a full Super meter |
| matter_assembly | Shell of Twelve | super:defense | free | a full Super meter |
| matter_assembly | Field Hospital | super:support | free | a full Super meter |
| vibe | Kickback | skill | 20 (was 18) | 8s |
| vibe | Prism Lock | skill | 31 (was 34) | 13s |
| vibe | Wrong Door | skill | 21 (was 20) | 12s |
| vibe | Rift Beast | skill | 52 | 45s |
| vibe | Glimpse | skill | 14 (was 8) | 2.75s (was 2.5s) |
| vibe | Same Wavelength | skill | 23 (was 22) | 15s |
| vibe | Dimension Drop | super:offense | free | a full Super meter |
| vibe | Between Worlds | super:defense | free | a full Super meter |
| vibe | Safe Harbor | super:support | free | a full Super meter |
| shapeshifting | Quick Change | skill | 13 (was 10) | 3s |
| shapeshifting | Empty Skin | skill | 20 (was 18) | 14s |
| shapeshifting | Shed | skill | 17 (was 14) | 8s |
| shapeshifting | Hybrid | skill | 17 (was 16) | 13.5s (was 20s) |
| shapeshifting | Feral Hand | skill | 24 | 10s |
| shapeshifting | Chimera | skill | 20 (was 18) | 16s (was 20s) |
| shapeshifting | Apex Form | skill | 51 (was 50) | 45s |
| shapeshifting | Borrowed Face | skill | 19 (was 18) | 15s |
| shapeshifting | Pecking Order | skill | 23 (was 22) | 16s |
| shapeshifting | Doppelganger | skill | 21 (was 20) | 15s |
| shapeshifting | Apex Predator | super:offense | free | a full Super meter |
| shapeshifting | Living Fortress | super:defense | free | a full Super meter |
| shapeshifting | Many Faces | super:support | free | a full Super meter |
| hydrokinesis | Geyser | skill | 21 (was 20) | 4.5s |
| hydrokinesis | Leviathan | skill | 52 | 35s |
| hydrokinesis | Water Spout | skill | 24 | 8s |
| hydrokinesis | Change Places | skill | 21 (was 20) | 15s |
| hydrokinesis | Healing Water | skill | 17 (was 16) | 5s |
| hydrokinesis | Rain Call | skill | 28 (was 30) | 20s |
| hydrokinesis | Riptide Barrel | super:offense | free | a full Super meter |
| hydrokinesis | Undertow Dome | super:defense | free | a full Super meter |
| hydrokinesis | Monsoon | super:support | free | a full Super meter |
| power_amplification | Partner | skill | 13 (was 10) | 5s |
| power_amplification | Hold Hands | skill | 23 (was 22) | 10s |
| power_amplification | Van Full | skill | 20 | 8s |
| power_amplification | Overcharge the Enemy | skill | 24 | 12s |
| power_amplification | Overdrive | skill | 52 | 35s |
| power_amplification | Burnout | skill | 19 (was 18) | 10s |
| power_amplification | Doorbuster | skill | 18 (was 16) | 8s |
| power_amplification | Feedback Loop | super:offense | free | a full Super meter |
| power_amplification | Red Armour | super:defense | free | a full Super meter |
| power_amplification | Everyone, Now | super:support | free | a full Super meter |
| power_absorption | Heart Grip | skill | 20 | 8s |
| power_absorption | Siphon | skill | 24 | 15s |
| power_absorption | Unleash | skill | 21 (was 22) | 7s |
| power_absorption | Cast Off | skill | 28 (was 30) | 12s |
| power_absorption | Stolen Breath | skill | 20 | 12s |
| power_absorption | Nullify | skill | 24 | 18s |
| power_absorption | Heartstrings | skill | 55 (was 56) | 35s |
| power_absorption | Hollow Out | super:offense | free | a full Super meter |
| power_absorption | Take Everything | super:defense | free | a full Super meter |
| power_absorption | Transfusion | super:support | free | a full Super meter |
| aurora | Rail Line | skill | 17 (was 16) | 6s |
| aurora | Anvil Call | skill | 27 (was 28) | 10s |
| aurora | Lodestone Mail | skill | 21 (was 20) | 10s |
| aurora | Curtain | skill | 19 (was 18) | 10s |
| aurora | Hang | skill | 17 (was 14) | 6s |
| aurora | Scrapstorm | skill | 52 | 45s |
| aurora | Anchor Friend | skill | 20 (was 18) | 10s |
| aurora | Lift | skill | 23 (was 22) | 15s |
| aurora | Field Lens | skill | 21 (was 20) | 12s |
| aurora | Flux Tap | skill | 24 | 15s |
| aurora | Pole Shift | skill | 58 (was 60) | 45s |
| aurora | Solar Wind | skill | 24 | 19s |
| aurora | Iron Tide | super:offense | free | a full Super meter |
| aurora | Magnetosphere | super:defense | free | a full Super meter |
| aurora | Northern Lights | super:support | free | a full Super meter |
| sunborn | Light Step | skill | 21 (was 20) | 6s |
| sunborn | Sun Dogs | skill | 25 (was 26) | 15s |
| sunborn | Sun Lamp | skill | 17 (was 16) | 13s |
| sunborn | Searing Point | skill | 25 (was 26) | 10s |
| sunborn | Sun Shield | skill | 20 (was 18) | 10s |
| sunborn | Share the Sun | skill | 8 | 5s |
| sunborn | Second Dawn | skill | 52 | 45s |
| sunborn | Dawn | skill | 25 (was 26) | 20s |
| sunborn | Prominence | skill | 27 (was 28) | 13s |
| sunborn | Sunburst | skill | 58 (was 60) | 45s |
| sunborn | Sun Walk | skill | 24 | 19s |
| sunborn | Sunspear | super:offense | free | a full Super meter |
| sunborn | Aureole | super:defense | free | a full Super meter |
| sunborn | Long Day | super:support | free | a full Super meter |
| worldwalking | Splinter | skill | 23 (was 22) | 12s |
| worldwalking | Take a Hand | skill | 18 (was 16) | 13s |
| worldwalking | Pocket | skill | 8 (was 12) | 3s |
| worldwalking | Closing Seams | skill | 52 | 45s |
| worldwalking | Old Self | skill | 55 (was 56) | 45s |
| worldwalking | Skip | skill | 21 (was 20) | 12s |
| worldwalking | Thousand Doors | super:offense | free | a full Super meter |
| worldwalking | Other Side | super:defense | free | a full Super meter |
| worldwalking | Crossroads | super:support | free | a full Super meter |
| redshift | Doppler | skill | 17 (was 14) | 12s |
| redshift | Long Exposure | skill | 51 (was 50) | 45s |
| redshift | There and Back | skill | 20 (was 18) | 12s |
| redshift | Take the Speed | skill | 17 (was 14) | 6s |
| redshift | Escape Velocity | skill | 20 (was 18) | 9s |
| redshift | Out of Sight | skill | 23 (was 22) | 15s |
| redshift | The Long Way Round | skill | 56 (was 58) | 45s (was 60s) |
| redshift | Dark Star | super:offense | free | a full Super meter |
| redshift | Too Late | super:defense | free | a full Super meter |
| redshift | Everybody Run | super:support | free | a full Super meter |
| heavyweight | Carry This | skill | 18 (was 16) | 10s |
| heavyweight | Pull the Rug | skill | 52 | 45s |
| heavyweight | Punt | skill | 18 (was 15) | 7s |
| heavyweight | Up You Get | skill | 21 (was 20) | 15s |
| heavyweight | The Whole House | skill | 40 | 60s |
| heavyweight | Is That All? | skill | 56 (was 58) | 45s |
| heavyweight | The Big Swing | super:offense | free | a full Super meter |
| heavyweight | Hold Up the Sky | super:defense | free | a full Super meter |
| heavyweight | Many Hands | super:support | free | a full Super meter |
| shade | Sleight of Hand | skill | 20 (was 19) | 10s |
| shade | Go On Ahead | skill | 18 (was 16) | 10s |
| shade | Under My Shadow | skill | 20 (was 18) | 13s |
| shade | Low Sun | skill | 52 | 45s |
| shade | Do As I Do | skill | 27 (was 28) | 20s |
| shade | Cut Loose | skill | 54 (was 55) | 45s |
| shade | Follow Me Down | skill | 22 (was 21) | 15s |
| shade | Falls First | super:offense | free | a full Super meter |
| shade | Cupped Hands | super:defense | free | a full Super meter |
| shade | Good Night | super:support | free | a full Super meter |
| overgrowth | Quills | skill | 18 (was 16) | 10s |
| overgrowth | Four Seasons | skill | 52 | 45s |
| overgrowth | Trellis | skill | 18 (was 16) | 14.5s (was 15s) |
| overgrowth | Knot | skill | 23 (was 22) | 14s |
| overgrowth | Poppies | skill | 23 (was 22) | 16s |
| overgrowth | Pocket Seed | skill | 20 (was 18) | 16s (was 20s) |
| overgrowth | Mast Year | skill | 24 | 19.25s (was 30s) |
| overgrowth | The Wood Walks | skill | 54 (was 55) | 45s (was 60s) |
| overgrowth | Flytrap | super:offense | free | a full Super meter |
| overgrowth | Old Oak | super:defense | free | a full Super meter |
| overgrowth | Harvest Home | super:support | free | a full Super meter |
| entropy | Thin Walls | skill | 19 (was 18) | 12s |
| entropy | Undercut | skill | 26 (was 27) | 15s |
| entropy | Scrap | skill | 21 (was 20) | 15s |
| entropy | Taken Apart | skill | 48 (was 46) | 45s |
| entropy | Good Soil | skill | 23 (was 22) | 18.5s (was 20s) |
| entropy | Carrier | skill | 22 (was 21) | 12s |
| entropy | Ashfall | skill | 28 (was 30) | 20s |
| entropy | Handful | skill | 56 (was 58) | 45s |
| entropy | Everything Goes | super:offense | free | a full Super meter |
| entropy | Nothing Lands | super:defense | free | a full Super meter |
| entropy | Good as New | super:support | free | a full Super meter |
| duplication | Errand | skill | 16 (was 12) | 10s |
| duplication | Shield Wall | skill | 24 | 16s |
| duplication | Chain Reaction | skill | 48 (was 46) | 45s |
| duplication | Even Shares | skill | 14 (was 10) | 8s |
| duplication | Take It for You | skill | 24 | 19.25s (was 20s) |
| duplication | Everybody Now | skill | 28 (was 30) | 22.5s (was 25s) |
| duplication | Doubling | skill | 56 (was 58) | 45s |
| duplication | Pile On | super:offense | free | a full Super meter |
| duplication | Arm in Arm | super:defense | free | a full Super meter |
| duplication | Plus One | super:support | free | a full Super meter |
| mirage | Further Than You Look | skill | 20 (was 18) | 14s |
| mirage | Straight Face | skill | 18 (was 16) | 12s |
| mirage | Take the Blame | skill | 21 (was 20) | 15s |
| mirage | The Floor Is Lava | skill | 48 (was 46) | 45s |
| mirage | Spitting Image | skill | 18 (was 16) | 10s |
| mirage | Vacant Lot | skill | 25 (was 26) | 20s (was 30s) |
| mirage | Go On, Touch It | skill | 20 (was 18) | 14s |
| mirage | Fata Morgana | skill | 58 (was 60) | 45s |
| mirage | Nothing Under Them | super:offense | free | a full Super meter |
| mirage | Safe as Houses | super:defense | free | a full Super meter |
| mirage | You're Fine | super:support | free | a full Super meter |

## Every damage review

Checked 357 tree actives, signatures and Ultimates, and 154 fighting-style moves across all 20 powers.
Each complete sequence is measured at its unlock tier, before optional upgrades, stored-resource bonuses, armor or resistance.
Supers are measured at Ultimate Level 1; Levels 2 to 5 multiply on top (SuperMeter.boost), outside the table.
Offense Ultimates include their compulsory 10% damage bonus. Typical targets are one for a single hit, two for a narrow
fan or small patch, and three for a broad area; a four-body Shell uses four. The per-move assumptions are below.
Damage is weighted before comparison: direct x1, repeated damage over time x0.6, flurries x0.85, telegraphed hits x0.75.
Burning is counted once across its refreshed duration. Simultaneous equal projectiles which respect ordinary damage immunity
are not counted as invulnerability-reset flurries. Multi-part paid actions include every paid activation in their stamina.
The damage budget is (stamina - utility - travel - 3 x control-seconds x spread) / (2 x spread), with spread = 1 + 0.4 x extra targets.
Only differences strictly greater than 30% are fixed. Pure information, movement, shielding and enhancements of separately paid
attacks are recorded as utility rather than assigned invented flat damage. A counter shares the paid dodge's budget and requires
a successful evasion; full holding time and an immediate shattering/releasing blow are alternative uses of the same control.

| Move | Tier | Stamina | Targets | Control (s) | Utility / travel | Weighted damage / budget | Result | Formula and code |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `quake_0_1` | 2 | 23 | 1 | 1 | 0 / 0 blocks | 9 / 10 | changed | 7+tier -> 10+tier; airborne x2 (`quake/QuakeSkills#land`) |
| `quake_fault_script` | 3 | 20 | 3 | 0.25 | 0 / 0 blocks | 4.5 / 5.18 | within 30% | 6, once per UUID along the entire fault (`expansion/ExpansionSkills#fault`) |
| `quake_counterforce` | 3 | 17 | 2 | 0 | 8 / 0 blocks | 3 / 3.21 | within 30% | min(16,stored+3); cap 24 with Stolen Thunder. Stored incoming damage is earned by bracing; it is not a flat 16 damage cast. (`expansion/ExpansionSkills#release`) |
| `quake_2_1` | 2 | 21 | 2 | 0 | 3 / 6 blocks | 5 / 4.96 | within 30% | 4+tier/2 (`quake/QuakeSkills#step`) |
| `quake_1_1` | 2 | 26 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Vibration Shell deflects shots (`quake/QuakeSkills; expansion/ExpansionSkills`) |
| `quake_seamfinder` | 3 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: fractures blocks, no creature damage (`quake/QuakeSkills; expansion/ExpansionSkills`) |
| `quake_liquefaction` | 4 | 27 | 3 | 1.5 | 0 / 0 blocks | 4.5 / 5.25 | changed | 2+tier to everyone in a 3.5-block zone as it sets, after 0.6 s of warning and up to 3 s of slurry. Slurry is heavy Slowness and no jumping for 3 s, then held 1 s; telegraphed and fixed at the cast, so walking out beats it. Bosses take the blow only. (`quake/Liquefaction#set`) |
| `quake_shake_loose` | 4 | 21 | 1 | 0.5 | 10 / 0 blocks | 4 / 4.75 | changed | 2+tier/2 as the weapon tears loose; 4 s disarmed, its blows and shots at half. A mob's weapon comes back after 4 s; players keep theirs and are only numbed; a boss keeps its weapon, numbed 2 s. (`quake/ShakeLoose#snap`) |
| `quake_skipping_stone` | 4 | 16 | 1 | 0 | 0 / 0 blocks | 7.5 / 8 | changed | 4+tier/2, half again per skip (two at most): 6 straight, 9 after one skip, 12 after two. The extra counts one skip half the time: a banked shot is the move's point, but it needs a wall at the right angle. (`quake/SkippingStone#strike`) |
| `flight_2_1` | 2 | 23 | 2 | 1 | 6 / 0 blocks | 4.5 / 4.57 | changed | 2 -> 6 on the single updraft; second pulse needs an upgrade (`flight/FlightSkillService#tickThermal`) |
| `flight_thunderclap` | 3 | 28 | 3 | 1 | 5 / 0 blocks | 5.25 / 4.89 | changed | 4+Momentum*.05 -> 7+Momentum*.05 (`flight/FlightSkillService#tickVacuum`) |
| `flight_0_1` | 2 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: rush to and rescue a friend (`flight/FlightSkillService`) |
| `flight_sky_catch` | 3 | 27 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Wind Sanctuary shields friends (`flight/FlightSkillService`) |
| `flight_1_1` | 1 | 4 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Barrel Roll evades and redirects shots (`flight/FlightSkillService`) |
| `flight_tailwind` | 3 | 24 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Jetstream carries friends and shoves foes, no damage (`flight/FlightSkillService`) |
| `flight_windbreak` | 4 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Windbreak: 1.5 s sheet across your front; shots go back at their shooter, front blows on you or a friend behind are cancelled and the striker thrown back (`flight/Windbreak`) |
| `flight_cutback` | 3 | 24 | 1 | 0.5 | 3 / 0 blocks | 10.5 / 9.75 | changed | three passes of 2+tier/2 within 3 s of each other; the third throws the foe up and away. Each pass after the first is a free press; it moves you 21 blocks a pass. A boss is cut but not thrown. (`flight/Cutback#cut`) |
| `flight_wind_shear` | 3 | 23 | 2 | 0.5 | 0 / 0 blocks | 8 / 7.46 | changed | 5+tier to each foe on a 22-block line, once; thrown aside. A travelling crescent fixed at the press; a wall stops it, stepping off its line beats it. A boss is cut but not thrown. (`flight/WindShear#cut`) |
| `cryokinesis_0_1` | 2 | 24 | 1 | 0 | 6 / 0 blocks | 7.5 / 9 | changed | 6+tier -> 8+tier; one forged lance (`cryo/CryoCombatSkills#tickForge`) |
| `cryokinesis_1_1` | 2 | 26 | 2 | 0 | 20 / 0 blocks | 2.25 / 2.14 | within 30% | six shards of 3+stored/8; equal simultaneous hits respect ordinary invulnerability. Unlike StyleOps and HydroService, coldHit does NOT reset invulnerability: a close fan cannot deal 6*3 to one body. Stored incoming damage is conditional. (`cryo/CryoCombatSkills#release,impact; cryo/CryoService#coldHit`) |
| `cryokinesis_2_1` | 2 | 26 | 3 | 0 | 12 / 0 blocks | 3.75 / 3.89 | changed | 2 -> 5 in Cold Snap's single wave. Cold buildup has a utility reserve; a 2/3-second solid freeze requires existing frost. (`cryo/CryoCombatSkills#tick`) |
| `cryokinesis_brittle_constellation` | 3 | 27 | 3 | 0 | 8 / 0 blocks | 5.1 / 5.28 | changed | 4 -> 6 per unique hop (strong: 7 -> 9) (`cryo/CryoTechniqueService#tickStars`) |
| `cryokinesis_rime_loom` | 3 | 24 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: lays rime and chills; no direct hit (`cryo/CryoTechniqueService`) |
| `cryokinesis_stillheart` | 3 | 25 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: heals and protects in a cocoon (`cryo/CryoTechniqueService`) |
| `cryokinesis_frost_wheel` | 4 | 24 | 3 | 0 | 4 / 0 blocks | 6 / 5.56 | changed | two cuts of 2+tier/2 (out and back) on each foe in its path, 30 Frost each. Each foe is cut once each way; a frozen foe shatters (conditional). A wall turns it back early. (`cryo/FrostWheel#strike`) |
| `cryokinesis_floe_step` | 4 | 18 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Floe Step: up to three floes to step off in the air, no fall damage; each floe chills foes below it (`cryo/FloeStep`) |
| `cryokinesis_permafrost` | 4 | 25 | 3 | 2.5 | 0 / 0 blocks | 3 / 3.19 | changed | 3 to each foe in a ring of radius 3 after a 14-tick telegraph; feet frozen 3 s (2 s players). The ring is fixed and shown on the press, so foes can step out; a boss is only chilled. (`cryo/Permafrost#close`) |
| `regeneration_last_one_standing` | 4 | 52 | 3 | 2 | 10 / 0 blocks | 8 / 8.67 | changed | 4+tier to everyone within 8 after a 6 s stand; + half of what she banked (cap 16). Six seconds of drawing every foe onto herself is soft control; the half-strength brace is the utility. Banked damage is earned by taking hits, so it is conditional. (`regeneration/LastOneStanding#release`) |
| `quake_epicenter` | 4 | 52 | 4 | 1 | 0 / 0 blocks | 10 / 10.3 | changed | 6+tier to everyone standing in a 10-block ring after a 24-tick telegraph; dragged in and slowed (`quake/Epicenter#heave`) |
| `flight_microburst` | 4 | 52 | 3 | 1 | 4 / 0 blocks | 10 / 11.8 | changed | 6+tier inside a 6-block ring after a 20-tick telegraph; 2 s pin; outflow shove beyond (`flight/Microburst#slam`) |
| `telepathy_puppeteer` | 4 | 52 | 3 | 3.5 | 0 / 0 blocks | 7 / 9.19 | changed | 3+tier to each of up to 4 puppets when the strings are cut, after 6 s of fighting each other. Foes turned on each other is soft control: their own blows are the payoff, and one with nobody to fight only hangs still. (`telepathy/Puppeteer#cut`) |
| `radiation_fission_star` | 4 | 52 | 3 | 0 | 6 / 0 blocks | 12 / 12.8 | changed | 8+tier within 5 with line of sight after a 30-tick charge; sickness and a 5 s zone (`radiation/FissionStar#detonate`) |
| `sonic_resonance_standing_wave` | 4 | 52 | 3 | 1 | 0 / 0 blocks | 13.5 / 12.9 | changed | four pulses of 1+tier/4, then 6+tier on the fifth beat, inside a 6-block column. Only a foe that stays in the column takes every pulse; the pull is soft control. (`sonic/StandingWave#pulse,shatter`) |
| `superspeed_lightning_round` | 4 | 52 | 4 | 0 | 6 / 0 blocks | 8 / 10.5 | changed | 4+tier to each of up to 6 foes, one every 3 ticks. Untouchable for the second it lasts, and back where it began. (`speed/LightningRound#strike`) |
| `invisibility_bastion` | 4 | 52 | 3 | 1 | 20 / 0 blocks | 7 / 7.39 | changed | 3+tier to every foe within 9 when the dome bursts. Six seconds of reflected shots and halved damage for friends under it is the utility; foes are shoved out. (`invisibility/Bastion#burst`) |
| `phasing_mountain_armor` | 4 | 52 | 3 | 0 | 16 / 0 blocks | 9 / 10 | changed | 5+tier within 5 when the plates blast off. Eight seconds of +10 armor, +4 toughness and no knockback is the utility; the punch bonus is conditional on landing blows. (`phasing/MountainArmor#blast`) |
| `empathic_mimicry_chorus` | 4 | 52 | 2 | 0 | 0 / 0 blocks | 20.3 / 18.6 | changed | five bolts of 2+tier/2 at the nearest foe, then one 2+tier/4 bolt per voice (3 at least). Each bolt picks the nearest foe in sight at that moment, so the total spreads; voices add small riders. (`mimicry/Chorus#sing`) |
| `matter_assembly_ballista` | 4 | 52 | 1 | 0 | 0 / 0 blocks | 24 / 26 | changed | six bolts of 2+tier/2, one a second, at the nearest foe within 18. Also spends 6 Matter, all returned when it folds. (`assembly/Ballista#tick`) |
| `hydrokinesis_leviathan` | 4 | 52 | 2 | 1 | 0 / 0 blocks | 16.2 / 17.1 | changed | three telegraphed bites of 5 at the nearest foe within 10 of wherever the water was (`hydro/Leviathan#bite`) |
| `power_amplification_overdrive` | 4 | 52 | 3 | 0 | 20 / 0 blocks | 8 / 8.89 | changed | 4+tier per fork, one fork per linked body (3 alone). Eight seconds of Surge and 4 stamina a second for every linked friend is the utility. (`amplify/Overdrive#discharge`) |
| `power_absorption_heartstrings` | 4 | 55 | 3 | 1.5 | 6 / 0 blocks | 13.5 / 11.4 | changed | five beads of 1+tier/4, then 4+tier when the strings tear, on up to 6 strung foes. Only a foe that stays strung takes every bead (16 blocks or a wall snaps it); slowed and quieted while strung is soft control, and up to 15 healing over the hold is the utility. (`absorption/Heartstrings#beads,tearAll`) |
| `cryokinesis_absolute_zero` | 4 | 52 | 4 | 3 | 0 / 0 blocks | 8 / 7.32 | changed | 4+tier cold hit on each drained foe (up to 16) after a 30-tick channel; 3 s solid freeze. Returns 4 stamina per foe drained (capped 24); a frozen foe shatters for more when struck, as Crystal Prison's do. (`cryo/AbsoluteZero#release`) |
| `electrokinesis_blackout` | 4 | 47 | 3 | 0 | 20 / 0 blocks | 6.75 / 7.5 | within 30% | 5+tier; one release after windup. Machines are shut down and every rung comes home; darkness/slow are utility, not hard control. (`electro/BlackoutService#release`) |
| `electrokinesis_kill_switch` | 3 | 17 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Kill Switch stops one machine for 5 s (`electro/ElectroNodes`) |
| `electrokinesis_lightning_rod` | 3 | 24 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Lightning Rod takes every shot and bolt within 16 blocks for 8 s (`electro/ElectroNodes`) |
| `electrokinesis_jump_start` | 4 | 25 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Jump Start raises a downed friend, a blown fuse or a dead machine (`electro/ElectroNodes`) |
| `electrokinesis_opposites_attract` | 3 | 24 | 2 | 1 | 3 / 0 blocks | 6 / 6 | changed | 3+tier to each of two charged foes when the pull brings them together; 1 s Slowness IV. The second charge is a free press; on a block, one foe is dragged and shocked. Both are on the line (the utility). A boss is shocked but never moved. (`electro/OppositesAttract#meet`) |
| `electrokinesis_circuit_breaker` | 3 | 23 | 1 | 0.5 | 8 / 0 blocks | 7 / 6.75 | changed | 4+tier back into the attacker when a blow on you or a friend within 4 trips it; 4 s Weakness II. Only if a blow comes within 1.5 s. Grounding that blow (any size) for you or a friend, and the rungs it brings home, are the utility. (`electro/CircuitBreaker#trip`) |
| `telekinesis_0_1` | 2 | 23 | 1 | 3 | 0 / 0 blocks | 6 / 7 | changed | Vector Lance 10 -> Pin: 6 (+.5 per tier over 2) against the wall, then 3 s held. A foe that meets no wall is held 1.5 s and takes nothing; at Rank III (Pinned Together) it carries two more foes along for the same blow. (`telekinesis/TelekinesisSkillService#land`) |
| `telekinesis_kinetic_volley` | 3 | 24 | 3 | 1.5 | 0 / 0 blocks | 5.1 / 4.42 | changed | Kinetic Volley 3 shards*4 -> Juggle: 3 pops*2 on each of up to 3 foes. Each foe spends about two seconds in the air. At Rank III (Five at Once) it takes two more foes and a pop; Spike is a separate free slam. (`telekinesis/TelekinesisSkillService#tickJuggle`) |
| `telekinesis_skyfall` | 4 | 52 | 1 | 2 | 0 / 0 blocks | 22.4 / 23 | changed | 12+tier to the hauled foe after a 40-tick haul and drop; 6+tier/2 within 5 blocks. Two bystanders count at +40% each; the hauled foe is held for two seconds. The ring telegraphs the area. (`telekinesis/TelekinesisSkillService#tickSkyfall`) |
| `telekinesis_remote_hand` | 3 | 14 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Beckon works controls and fetches items (`telekinesis/TelekinesisSkillService`) |
| `telekinesis_1_1` | 2 | 26 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Round Up gathers and tosses, no direct damage (`telekinesis/TelekinesisSkillService`) |
| `telekinesis_2_1` | 2 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Vector Step moves the caster (`telekinesis/TelekinesisSkillService`) |
| `telekinesis_force_bubble` | 3 | 18 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Levitate hovers the caster (and friends at Rank III, Raise the Party) (`telekinesis/TelekinesisSkillService`) |
| `telekinesis_flick` | 3 | 20 | 1 | 0.5 | 0 / 0 blocks | 8 / 9.25 | changed | 5+tier to one foe up to 32 blocks off; a head flick 1.5x and 1.5 s reeling. Lands when the ripple arrives (up to 6 ticks); the head flick needs the aim on the top quarter of the body. (`telekinesis/Flick#land`) |
| `telekinesis_knock_heads` | 4 | 25 | 2 | 1 | 0 / 0 blocks | 8 / 7.43 | changed | 4+tier to each of two foes dashed together; both slowed and weakened 2 s. Both are held about half a second on the way in; a wall between them saves them. A boss is the anvil, never moved. (`telekinesis/KnockHeads#clash`) |
| `telekinesis_hand_over_hand` | 4 | 21 | 1 | 0 | 0 / 24 blocks | 6 / 5.3 | changed | moves the caster up to 24 blocks; 2+tier to a foe hauled to. Mostly movement: a cling of 1 s on a wall and a free spring after it. The palm only lands when the haul ends at a foe. (`telekinesis/HandOverHand#strike`) |
| `telepathy_0_1` | 2 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Drop It disarms (`telepathy/TelepathySkills`) |
| `telepathy_persuasion` | 3 | 32 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: persuades or frightens one mind (`telepathy/TelepathySkills`) |
| `telepathy_1_1` | 2 | 19 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Far Hearing relays voices (`telepathy/TelepathySkills`) |
| `telepathy_memory_walk` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: replays a memory (`telepathy/TelepathySkills`) |
| `telepathy_2_1` | 2 | 26 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Dream Double draws attention and frightens on contact (`telepathy/TelepathySkills`) |
| `telepathy_hive_link` | 3 | 25 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: links willing voices (`telepathy/TelepathySkills`) |
| `telepathy_own_worst_enemy` | 4 | 24 | 1 | 0.5 | 0 / 0 blocks | 12 / 11.2 | changed | three self-blows of 2+tier/2 within 3 s, each 10 Focus deeper; the last leaves it slowed 2 s. Each blow is a free press after the first and lands as the drawn fist arrives; a boss takes the blows but never reels. (`telepathy/OwnWorstEnemy#land`) |
| `telepathy_saw_it_coming` | 4 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Saw It Coming: for 2 s the first enemy blow or shot goes wide; its thrower gets a 60-Focus thread and 1 s off balance (`telepathy/SawItComing`) |
| `telepathy_daydream` | 4 | 24 | 1 | 2 | 4 / 0 blocks | — | utility / conditional | 0: one foe dreams 4 s (can't move or fight), spreading to up to 4 within 3 blocks; any hurt wakes it, the waking blow +4. Any hurt ends a dream, so its 4 s are soft control; a player dreams 2 s, a boss 1 s and alone. (`telepathy/Daydream#cast,spread`) |
| `regeneration_0_1` | 2 | 23 | 2 | 0 | 6 / 0 blocks | 6 / 6.07 | within 30% | 4+tier to undead; same amount heals bonded friends (`regeneration/RegenSkills#bloodletting`) |
| `regeneration_2_1` | 2 | 23 | 1 | 0 | 10 / 0 blocks | 6 / 6.5 | within 30% | AMBUSH_DAMAGE=6 on the next blow after standing. Only the added 6 is bought by Play Dead; the normal blow has its own cost. (`regeneration/RegenSkills#damage`) |
| `regeneration_take_the_wound` | 3 | 18 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: takes a friend's wound (`regeneration/RegenSkills; expansion/AdvancedTechniques`) |
| `regeneration_1_1` | 2 | 26 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Adrenal Rush heals and buffs (`regeneration/RegenSkills; expansion/AdvancedTechniques`) |
| `regeneration_adaptation` | 3 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: learns damage types (`regeneration/RegenSkills; expansion/AdvancedTechniques`) |
| `regeneration_revive` | 3 | 28 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: revives a downed friend (`regeneration/RegenSkills; expansion/AdvancedTechniques`) |
| `regeneration_in_harms_way` | 4 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: In Harm's Way: a lunge to a friend, then 4 s of taking every blow meant for them (she is hurt, not the foe) (`regeneration/InHarmsWay; regeneration/PassItOn`) |
| `regeneration_pass_it_on` | 4 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Pass It On: heals up to four friends 3+tier each in a chain and brings 2 Regrowth home for each; costs 2 health (`regeneration/InHarmsWay; regeneration/PassItOn`) |
| `regeneration_no_holding_back` | 4 | 25 | 1 | 0.5 | 0 / 0 blocks | 12 / 11.8 | changed | 8+tier to one foe in front within 4; thrown back (a boss is not); her arm breaks for 2 s. Her own punch (playerAttack), so Reckless and the Play Dead ambush add to it when they are earned; the throw is a short knockback. The broken arm is its price: two seconds with no swing and nothing held in that hand. (`regeneration/NoHoldingBack#strike`) |
| `time_manipulation_singularity` | 4 | 51 | 3 | 1.5 | 5 / 0 blocks | 9.15 / 10.5 | changed | 9*(3+.5*tier) + (8+tier) collapse -> 9*(.6+.1*tier) + (3+.5*tier). Ticks 10..90: nine tears; tick 100 collapses. Pull is partial control (1.5 s equivalent), not a 5 s root; core falloff tops at 1. (`time/SingularityService#pull,collapse`) |
| `time_manipulation_stasis_seal` | 3 | 24 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Stasis Seal holds and throws stopped shots (`time/TimeNodes`) |
| `time_manipulation_spatial_anchor` | 2 | 16 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Spatial Anchor saves a return point (`time/TimeNodes`) |
| `time_manipulation_fast_forward` | 3 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Fast Forward brings burns and poison forward; those were paid by their source. It ends friends' and ages mobs (`time/TimeNodes`) |
| `time_manipulation_hold_that_thought` | 4 | 25 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Hold That Thought: a friend's next 6 s of blows wait, then land at half, never as the last (`time/TimeNodes`) |
| `time_manipulation_stopped_clock` | 4 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Stopped Clock: three seconds untouchable and unable to act; caught shots fly back, a striker is held 1 s (`time/StoppedClock`) |
| `time_manipulation_shortcut` | 3 | 24 | 1 | 0.5 | 0 / 0 blocks | 10.5 / 11.2 | changed | three strikes of 2+tier/2 within 3 s; the last folds the foe to your feet. Each strike is a free press after the first; a boss is struck but not moved. The first touch takes its second. (`time/Shortcut#strike`) |
| `radiation_0_1` | 2 | 19 | 2 | 0 | 0 / 0 blocks | 7.1 / 6.79 | changed | 8+tier -> 4+.5*tier; 7 s stage-I sickness adds 3.5. Venting 15 Core doubles the lance and adds another sickness stage; Core and existing sickness are conditional resources. (`radiation/RadiationSkills#lance`) |
| `radiation_heat_vent` | 3 | 14 | 2 | 0 | 3 / 0 blocks | 3.9 / 3.93 | changed | 3+vented/5 -> 1.5+vented/30; 4 s burning. Core vented is additional payment; Chain Vent detonates a previously dosed foe. (`radiation/RadiationSkills#heatVent`) |
| `radiation_reactor_core` | 3 | 14 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Reactor Core toggles heat gain (`radiation/RadiationSkills`) |
| `radiation_2_1` | 2 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Decontaminate cleans sickness/ground (`radiation/RadiationSkills`) |
| `radiation_blowback` | 3 | 24 | 2 | 0.25 | 1 / 9 blocks | 6.8 / 6 | changed | 2+tier to each foe within 6 in front; 3 s burning; the caster is thrown ~9 blocks back. Foes are thrown along the aim (a boss is not); the caster's fall is cushioned until they land. (`radiation/Blowback#activate`) |
| `radiation_fuel_rod` | 4 | 25 | 2 | 0 | 3 / 0 blocks | 7.8 / 7.86 | changed | 2+tier where it sticks, 1+tier/2 torn free; 8 s of stage-I doses within 3. Both blows land on the one foe it sticks in, counted here averaged over the two it reaches; every foe within 3 is dosed each second at stage I only (3 s tail). The 15 Core it carries out comes back only if it is recalled. (`radiation/FuelRod#land,recall,radiate`) |
| `radiation_quarantine` | 3 | 27 | 3 | 1 | 6 / 0 blocks | 4.7 / 4.33 | changed | 2+tier/2 once to each foe that tries to cross; 2 s burning; a 5 s contaminated patch. A 16-tick warning ring first. The fence holds foes in or out for 5 s without stopping them acting (soft control); a boss is burned but walks through. Its patch is priced like Fission Star's. (`radiation/Quarantine#hold`) |
| `sonic_resonance_0_1` | 2 | 24 | 1 | 0 | 2 / 0 blocks | 11 / 11 | within 30% | 9+tier, one target; leaves Ringing (`sonic/SonicSkills#focused`) |
| `sonic_resonance_1_1` | 2 | 26 | 3 | 0 | 12 / 0 blocks | 3 / 3.89 | within 30% | 3 (6 on a foe already drawn by a separately paid Note) (`sonic/SonicSkills#dissonant`) |
| `sonic_resonance_shatter_note` | 3 | 21 | 3 | 0 | 2 / 0 blocks | 4 / 5.28 | within 30% | 4; one burst (`sonic/SonicSkills#shatter`) |
| `sonic_resonance_echo_map` | 3 | 18 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Echo Map locates entities (`sonic/SonicSkills`) |
| `sonic_resonance_2_1` | 2 | 26 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Resonant Guard reflects shots (`sonic/SonicSkills`) |
| `sonic_resonance_quiet_zone` | 3 | 25 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Quiet Zone silences (`sonic/SonicSkills`) |
| `sonic_resonance_supersonic` | 4 | 25 | 2 | 0 | 2 / 10 blocks | 7 / 6.25 | changed | 3+tier to each foe on her planned path as the boom reaches it; thrown aside, left Ringing. A dash of up to 10 blocks with a cushioned landing; the boom follows from tick 8, so a foe that steps off the trail is spared. A boss is struck, not moved. (`sonic/Supersonic#boom`) |
| `sonic_resonance_slapback` | 3 | 24 | 2 | 0 | 2 / 0 blocks | 7.65 / 7.86 | changed | 4+tier, +2 for every bounce before the strike (up to 4); once per foe; glows 5 s. One bounce assumed; a strike after four bounces is 4+tier+8, but only after a 40-block path through a room. (`sonic/Slapback#cast`) |
| `sonic_resonance_counterpoint` | 4 | 23 | 1 | 0 | 10 / 0 blocks | 6 / 6.5 | changed | 0 until struck; then the blow is cancelled and its thrower takes 4+tier and is left Ringing. Conditional: only the first blow or shot in 2 s on her or a friend within 5 blocks; the cancelled blow is the utility. (`sonic/Counterpoint#answer`) |
| `superspeed_1_1` | 2 | 26 | 1 | 0 | 1 / 18.4 blocks | 8 / 8.28 | within 30% | 6+tier, plus a swept rush up to 18.4 blocks (`speed/SpeedService#skill`) |
| `superspeed_lightning_throw` | 3 | 20 | 1 | 0 | 0 / 0 blocks | 9 / 10 | within 30% | 6+Momentum/10; requires at least 30 Momentum. Spends ALL banked Momentum (30..100): 9..16 damage; Charged Throw's extra hops are its Rank III reward (75 throws). (`expansion/AdvancedTechniques#activate`) |
| `superspeed_0_1` | 2 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Reflex Focus evades projectiles, each evasion pays again (`speed/SpeedService; expansion/AdvancedTechniques`) |
| `superspeed_mirage` | 3 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Speed Mirage distracts; Time Remnant damage is a separate purchased upgrade (`speed/SpeedService; expansion/AdvancedTechniques`) |
| `superspeed_2_1` | 2 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Slipstream Rescue carries a friend (`speed/SpeedService; expansion/AdvancedTechniques`) |
| `superspeed_perception` | 3 | 14 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Perception slows the world; held, 3 a second (2 with Long Perception, its Rank III reward), recovery waits (`speed/SpeedService; expansion/AdvancedTechniques`) |
| `superspeed_special_delivery` | 4 | 24 | 1 | 1.5 | 0 / 16 blocks | 6 / 5.95 | changed | 4+tier/2 when dropped; 2+tier/2 more if a wall ends the carry. Carries a foe up to 16 blocks (both bodies swept) and dazes it 1.5 s; the wall slam is conditional; a boss only takes the blow. (`speed/SpecialDelivery#cast`) |
| `superspeed_delayed_reaction` | 4 | 24 | 1 | 0 | 0 / 0 blocks | 12 / 12 | changed | three strikes of 2+tier/2 (one foe or several), all landing together 1.5 s after the first. Each strike after the first is a free press; nothing lands until the run does; a boss keeps its feet. (`speed/DelayedReaction#land`) |
| `superspeed_close_call` | 4 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Close Call: for 8 s the first blow, shot or blast on one friend (or you) misses; they are pulled aside and a close attacker shoved back (`speed/CloseCall`) |
| `pyrokinesis_0_1` | 3 | 23 | 1 | 0.6 | 5 / 0 blocks | 7 / 8.1 | changed | 4 and alight; reeled in within 0.6 s and left dark, so what is left of the burning goes into the burst. The burst of a dark foe (5 + .6 a second put out) is paid for by whatever opens it. (`pyro/PyroNodes#lash`) |
| `pyrokinesis_ember_mine` | 4 | 21 | 2 | 0 | 0 / 0 blocks | 6.9 / 7.5 | changed | 6 to each foe within 2.5 when a foot or any fire opens it; it is dark, so a foe that is dark there opens too (`pyro/Mines#tick`) |
| `pyrokinesis_1_1` | 3 | 25 | 2 | 0 | 8 / 0 blocks | 4.5 / 6.07 | changed | no damage by itself; foes within 2.5 are kept alight, and each shot eaten flies out as a 1.5 spark (4 s burn) on the next breath out (`pyro/PyroNodes.Mantle`) |
| `pyrokinesis_phoenix` | 4 | 54 | 3 | 0 | 10 / 0 blocks | 11.8 / 12.2 | within 30% | 7+tier on up to 3 distinct hunted foes, 6 s burn; grazes are 3 + 3 s burn; one dive for every dark foe held, each opened. Hunts different UUIDs; cannot repeatedly strike one foe. The return heals the owner, twice as much if every dark foe was opened. (`pyro/PhoenixService#strike,graze`) |
| `pyrokinesis_2_1` | 2 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Cauterizing Flame heals/cleanses (`pyro/PyroNodes`) |
| `pyrokinesis_fire_shepherd` | 3 | 14 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Fire Shepherd calls in what is burning, and heals by it (`pyro/PyroNodes`) |
| `pyrokinesis_flashover` | 4 | 28 | 3 | 0 | 0 / 0 blocks | 9.18 / 7.78 | changed | every burning foe in sight within 16 (up to 8) goes dark, and 0.6 s later bursts: 5 + .6 a second put out, 60% to those by it. Needs foes already burning, and what they had left to burn is what the burst is made of. (`pyro/PyroNodes#flashover`) |
| `pyrokinesis_wingbeat` | 4 | 25 | 3 | 0.5 | 0 / 6 blocks | 4.8 / 5.06 | changed | 2+tier/2 in a 3.5-block ring marked where you stood, bursting 0.4 s later; 3 s burn; thrown out. Mostly movement: about five blocks up with a cushioned drift, and a free second beat in the air that carries you on. A boss is burned but never thrown. (`pyro/Wingbeat#burst`) |
| `invisibility_2_1` | 2 | 16 | 1 | 0.5 | 0 / 0 blocks | 8 / 7.25 | within 30% | 6+tier; launches a foe (`invisibility/ForceFieldService#pinpoint`) |
| `invisibility_cloak_field` | 3 | 28 | 4 | 3 | 0 / 0 blocks | 1.48 / 1.86 | changed | (6+2*tier+1.5*held) -> same*.12 for Shell bubbles only; hold up to 3 s. Representative crush after 3 s; core Bubble keeps its own damage. Tight Seal and Unseen Force are optional multipliers. (`invisibility/ForceFieldService#kineticShell,finishCrush`) |
| `invisibility_0_1` | 2 | 19 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Vanishing Touch hides another body (`invisibility/InvisibilitySkills; invisibility/ForceFieldService; invisibility/InvisibilityService`) |
| `invisibility_smoke_and_mirrors` | 3 | 28 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Vanishing Squad hides friends (`invisibility/InvisibilitySkills; invisibility/ForceFieldService; invisibility/InvisibilityService`) |
| `invisibility_1_1` | 2 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Force Barrier builds a shield (`invisibility/InvisibilitySkills; invisibility/ForceFieldService; invisibility/InvisibilityService`) |
| `invisibility_pickpocket` | 3 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Force Disc carries the caster (`invisibility/InvisibilitySkills; invisibility/ForceFieldService; invisibility/InvisibilityService`) |
| `invisibility_blindfold` | 4 | 21 | 1 | 3 | 0 / 0 blocks | — | utility / conditional | 0: one foe can't see the caster or friends for 6 s (a boss 2 s); a free step behind it. A blind foe still moves and fights anyone else, so its 6 s count as half that of control; the step behind is free. (`invisibility/Blindfold#cast,step`) |
| `invisibility_skipping_lens` | 4 | 24 | 3 | 0 | 0 / 0 blocks | 6 / 6.67 | changed | 4+tier/2 to each of up to 4 foes, each once, skipping up to 8 blocks; then home. One strike a foe, so a lone foe takes one; a boss is struck but not thrown. (`invisibility/SkippingLens#strike`) |
| `invisibility_pressure_mine` | 3 | 23 | 3 | 0.5 | 0 / 0 blocks | 4.95 / 5.64 | changed | (5+tier)*(1-.35*d/4) within 4 after a 10-tick telegraph; thrown up and out. Damage at half its reach; the fuse flares for everyone, even with Unseen Constructs. (`invisibility/PressureMine#burst`) |
| `phasing_0_1` | 2 | 21 | 1 | 2.5 | 0 / 0 blocks | 6 / 6.75 | within 30% | 4+tier; one gauntlet grabs or pins (`phasing/Stones#damage,gauntlet`) |
| `phasing_phase_carry` | 3 | 25 | 3 | 0 | 3 / 0 blocks | 5.95 / 6.11 | changed | five*(5+tier) -> five*(.8+.2*tier). Five boulders have independent hit sets: one body can be hit five times. Root/material are conditional multipliers. (`phasing/Stones#damage,avalanche`) |
| `phasing_1_1` | 2 | 20 | 2 | 0 | 8 / 0 blocks | 4 / 4.29 | within 30% | min(18,4+.6*stored); 4 before receiving blows. Stone Skin's stored damage is paid by receiving blows; its shield gets a utility reserve. (`phasing/DensitySkills#rebound`) |
| `phasing_phase_fall` | 3 | 23 | 2 | 0 | 4 / 12 blocks | 4.5 / 4.57 | within 30% | 3+.5*tier once per UUID over the entire surf (`phasing/Earthworks#tickSurf`) |
| `phasing_phase_lock` | 3 | 27 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Quicksand roots; no direct hit (`phasing/DensitySkills; phasing/DensityService`) |
| `phasing_rockfall` | 4 | 25 | 3 | 0.5 | 0 / 0 blocks | 6 / 6.19 | changed | 4+tier/2 to all within 3 of the marked spot; knocked back, 1.5 s Slowness II. Telegraphed for 1.3 s at a spot fixed at the press; moving off it beats it. Root and molten rock are conditional multipliers. (`phasing/Rockfall#land`) |
| `phasing_landslip` | 4 | 24 | 3 | 1 | 0 / 0 blocks | 5 / 5.17 | changed | slide into the bowl + 2 s Slowness II; free second press: 3+tier/2, thrown up. 0.6 s warning at a fixed spot; a boss never slides. The heave hits only who is in the bowl's middle (2.6 blocks). (`phasing/Landslip#heaveNow`) |
| `phasing_burrowing_fang` | 4 | 24 | 3 | 0.5 | 0 / 0 blocks | 5 / 5.92 | changed | 3+tier/2 per fang, one fang per felt foe (up to 3), thrown up. Each fang strikes one foe once; a foe off the ground when it arrives is missed. Root is a conditional multiplier. (`phasing/BurrowingFang#burst`) |
| `empathic_mimicry_0_1` | 2 | 21 | 1 | 0 | 2 / 0 blocks | 8 / 9.5 | within 30% | 6+tier; one Borrowed Strike, plus the channelled power's touch (Chorus.touch: burn, slow, sicken, shove, or half again on one foe nearby) as a conditional rider (`mimicry/MimicSkills#borrowedStrike`) |
| `empathic_mimicry_sense_powers` | 3 | 18 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: detects powers (`mimicry/MimicSkills`) |
| `empathic_mimicry_1_1` | 2 | 24 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Empathic Surge: Strength for friends within 8 (`mimicry/MimicSkills`) |
| `empathic_mimicry_overcharge` | 3 | 17 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: strengthens a copied move, which still pays its own stamina (`mimicry/MimicSkills`) |
| `empathic_mimicry_2_1` | 2 | 19 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Calm lifts harmful effects within 6 (`mimicry/MimicSkills`) |
| `empathic_mimicry_absorb_pain` | 3 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: takes an ally's pain (`mimicry/MimicSkills`) |
| `matter_assembly_scattershot` | 2 | 21 | 3 | 0 | 0 / 0 blocks | 4.5 / 5.83 | within 30% | five projectiles of 5+.5*tier; simultaneous equal hits respect invulnerability. tickShard does NOT reset invulnerability: ordinary close overlap deals 6, not 30, to one body. Five rays can hit different bodies. Ricochet and airborne bonuses are conditional rewards for setup. (`assembly/MatterAssemblyService#activate,firePaid,tickShard`) |
| `matter_assembly_faultline` | 3 | 27 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Kaleidoscope: a mirror ring that holds a foe; its damage is the Shards you fire in, each paid separately (a caught Shard rattles three bounces, x2.05 with Bank Shot) (`assembly/MatterAssemblyService`) |
| `matter_assembly_switchback` | 2 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: builds a route (`assembly/MatterAssemblyService`) |
| `matter_assembly_drawbridge` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: raises a bridge (`assembly/MatterAssemblyService`) |
| `matter_assembly_shelter` | 2 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: builds shelter (`assembly/MatterAssemblyService`) |
| `matter_assembly_cradle` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: rescues and supports a friend (`assembly/MatterAssemblyService`) |
| `matter_assembly_felled_span` | 3 | 24 | 3 | 0 | 4 / 0 blocks | 5.25 / 5.56 | changed | 4+tier to every body on the strip it lands on, fixed at the cast and lit for 26 ticks first; knocked along the fall. The fallen wall lies 10 s as a bridge; it spends a Matter a cell, and cells it can't lay fly home. (`assembly/FelledSpan#strike`) |
| `matter_assembly_round_trip` | 3 | 23 | 3 | 0 | 0 / 0 blocks | 6.75 / 6.39 | changed | 3+tier/2 a pass, out and back, each foe once a way; x1.5 on a foe a Launch Pad threw. Both passes need the foe to stay on the line; the airborne bonus is a conditional reward for setup. Its 2 Matter come home. (`assembly/RoundTrip#cut`) |
| `matter_assembly_breakaway` | 3 | 23 | 1 | 0 | 16 / 0 blocks | 3.5 / 3.5 | changed | 2+tier/2 at the striker within 6 as a plate bursts; up to four plates. Twelve seconds of four plates that each halve a blow is the utility; each burst needs a foe to strike first. (`assembly/Breakaway#struck`) |
| `vibe_prism_lock` | 4 | 31 | 3 | 1 | 0 / 0 blocks | 7.88 / 7.11 | changed | 4+tier -> three rings of 1.5+.5*tier, each in time; whoever stays for the third is opened. Three warned rings 20 ticks apart, so few foes stay for all of them; opening is the reward for holding them there. (`vibe/VibeService#ringLock`) |
| `vibe_rift_beast` | 4 | 52 | 1 | 0 | 10 / 0 blocks | 21.1 / 21 | changed | 45 s / 2 s attack interval; attack attribute 6+tier -> 1.8+.1*tier; random roll f/2+nextInt(int(f)). Unlock tier 4: 900 ticks, 22 complete 40-tick attack cycles; one continuously reachable foe, no baby bonus. Pet also tanks and commands. The 2.5 it lands beside a blow in time is paid by that blow. (`vibe/VibeBeast#summon; vanilla HoglinBase#hurtAndThrowTarget`) |
| `vibe_1_1` | 3 | 14 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Glimpse is a window onto a saved place; nothing crosses (`vibe/VibeBreaches`) |
| `vibe_kickback` | 3 | 20 | 2 | 0 | 0 / 12 blocks | 5.1 / 4.93 | changed | 3+tier in a 4-block heavy wave (one strike list); recoil throws the viber ~7 blocks, a free air kick ~5 more. The free second kick moves only; it deals nothing. Falls after either are cushioned. (`vibe/Kickback#release; vibe/VibeService#shortWave`) |
| `vibe_wrong_door` | 3 | 21 | 1 | 2 | 0 / 0 blocks | — | utility / conditional | 0: holds a foe up to 2 s, then drops it out where you look (or 10 blocks away); slowed 1.2 s. No damage of its own: a drop, water or friends at the exit are the payoff, paid for by what is there. Bosses are only slowed. (`vibe/WrongDoor#open,send,tick`) |
| `vibe_same_wavelength` | 4 | 23 | 2 | 0 | 6 / 0 blocks | 6 / 6.07 | changed | pluck 3+tier to both; meanwhile half of each blow on one (cap 4) rings into the other. The shared half is paid by the blows that cause it; the 8 s marks and the link are the utility reserve. (`vibe/SameWavelength#pluck,land`) |
| `shapeshifting_0_1` | 2 | 13 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Quick Change bypasses a form swap (`shapeshift/ShapeshiftSkills`) |
| `shapeshifting_shed` | 4 | 17 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Shed cleanses and drops a decoy (`shapeshift/ShapeshiftSkills`) |
| `shapeshifting_1_1` | 2 | 17 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Hybrid borrows form traits; Instinct's attacks pay their own cost (`shapeshift/ShapeshiftSkills`) |
| `shapeshifting_chimera` | 4 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Chimera borrows traits; Instinct pays separately (`shapeshift/ShapeshiftSkills`) |
| `shapeshifting_apex_form` | 4 | 51 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Apex doubles attack attributes for its duration; base damage comes from the separately paid form/Instinct or weapon (`shapeshift/ShapeshiftSkills`) |
| `shapeshifting_2_1` | 2 | 19 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Borrowed Face disguises the caster (`shapeshift/ShapeshiftSkills`) |
| `shapeshifting_doppelganger` | 4 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Doppelganger copies a body and hides the caster (`shapeshift/ShapeshiftSkills`) |
| `shapeshifting_empty_skin` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Empty Skin: for 1.5 s the next enemy blow or shot is cancelled; the attacker is confused 2 s, hunters lose you, you step out behind it (`shapeshift/EmptySkin`) |
| `shapeshifting_feral_hand` | 3 | 24 | 1 | 1 | 0 / 0 blocks | 10.5 / 10.5 | changed | three strikes of 2+tier/2 within 2 s each; the horn throws, the jaw holds 1 s. Each strike after the first is a free press; a boss is struck but never thrown or held. (`shapeshift/FeralHand#strike`) |
| `shapeshifting_pecking_order` | 3 | 23 | 1 | 2.5 | 0 / 0 blocks | — | utility / conditional | 0: one creature a chicken for 5 s: no target, no blows; any hurt ends it. A player is only confused 2 s and a boss 1 s; breaking on any hurt makes it soft control. (`shapeshift/PeckingOrder#land`) |
| `hydro_0_1` | 3 | 21 | 2 | 0.75 | 0 / 0 blocks | 4.5 / 6.38 | changed | 6 to each foe within 2.2 of the one it comes up under, 0.7 s after the ring; thrown up (`hydro/HydroNodes#geyser`) |
| `hydro_water_spout` | 3 | 24 | 2 | 0 | 2 / 8 blocks | 6 / 6.14 | changed | 8 on the landing; no damage from the rising pillar (`hydro/HydroNodes.Spout`) |
| `hydro_change_places` | 4 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Change Places: to where the water lies, and the next blow hits what is left (`hydro/HydroNodes`) |
| `hydro_2_1` | 2 | 17 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Healing Water heals/cleanses, then guards (`hydro/HydroNodes`) |
| `hydro_rain_call` | 4 | 28 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Rain Call makes the water a whale and wets the area (`hydro/HydroNodes`) |
| `amp_1_1` | 2 | 20 | 2 | 5 | 0 / 0 blocks | 0 / 0 | changed | 6+tier+spent/10 -> spent/30; enclosure and Second Coming x2 each. The five-second area stun already uses the 20-stamina budget. Extra damage now needs spent Charge; nonlethal health-1 cap remains. (`amplify/AmpSkills#vanFull`) |
| `amp_doorbuster` | 4 | 18 | 1 | 3 | 6 / 0 blocks | 1.5 / 1.5 | changed | 3 -> 1.5 around the broken door; three-second stun (`amplify/AmpSkills#doorbuster`) |
| `amp_0_1` | 2 | 13 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Partner bonds an ally (`amplify/AmpSkills`) |
| `amp_hold_hands` | 4 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: shares a separately paid Surge (`amplify/AmpSkills`) |
| `amp_overcharge_enemy` | 4 | 24 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: makes the next enemy power misfire; damage depends on that power (`amplify/AmpSkills`) |
| `amp_2_1` | 2 | 19 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Burnout disables a power or projector (`amplify/AmpSkills`) |
| `power_absorption_0_1` | 2 | 20 | 1 | 1 | 0 / 0 blocks | 8 / 8.5 | within 30% | 6+tier as the hand closes (AbsorbGeometry.GRIP_LAND); slowed hard for 2 s (`absorption/AbsorptionSkills#grip`) |
| `power_absorption_siphon` | 4 | 24 | 1 | 0 | 8 / 0 blocks | 7.2 / 8 | within 30% | six bites of 1.5 over 3 s to the nearest foe in sight, each healed back. The heal returns what is bitten; a foe out of sight or reach skips a bite. (`absorption/AbsorptionSkills#tickSiphon`) |
| `power_absorption_1_1` | 2 | 21 | 1 | 0.5 | 0 / 0 blocks | 9 / 9.75 | within 30% | 7+tier where the thrown power lands, with its own touch (fire, frost, a shove...). Needs a held power, which it keeps. (`absorption/AbsorptionSkills#unleash`) |
| `power_absorption_cast_off` | 4 | 28 | 3 | 0.5 | 0 / 0 blocks | 7.5 / 7.03 | within 30% | 6+tier within 5 after the ring fills (AbsorbGeometry.CAST_OFF_LAND); thrown back. Telegraphed by its ring; it spends the held power, which goes home. (`absorption/AbsorptionSkills#castOff`) |
| `power_absorption_nullify` | 4 | 24 | 1 | 2 | 3 / 0 blocks | 8 / 7.5 | within 30% | 4+tier as the palm lands; a powered foe quieted for 6 s (`absorption/AbsorptionSkills#nullify`) |
| `power_absorption_2_1` | 2 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Stolen Breath weakens and slows foes within 8 for 4 s and heals 2 each (8 at most) (`absorption/AbsorptionSkills`) |
| `aurora_rail_line` | 2 | 17 | 2 | 0 | 0 / 22 blocks | 3 / 2.61 | changed | 3 to each foe on the line, once, and dragged along. Travel is what it is for: up to 40 blocks to iron, 24 to anything else. (`aurora/AuroraNodes.Rail`) |
| `aurora_anvil_call` | 3 | 27 | 3 | 0 | 0 / 0 blocks | 7.15 / 7.5 | changed | (7+.8 a Lode, up to 5)*(1-.4*distance) within 3.2 of a spot fixed at the press, 26 ticks later. Telegraphed for 1.3 s; its Lodes are spent and fly home. (`aurora/AuroraNodes#anvil`) |
| `aurora_curtain` | 2 | 19 | 3 | 1.5 | 6 / 0 blocks | 1 / 1.36 | changed | 1 to each foe that crosses, Slowness III for 3 s (`aurora/AuroraNodes.Curtain`) |
| `aurora_hang` | 3 | 17 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Hang holds one bound foe in the air (4.4 a second, 8 s at most); it must be bound first (`aurora/AuroraNodes`) |
| `aurora_anchor_friend` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Anchor Friend: 6 s of nothing moving a friend (`aurora/AuroraNodes`) |
| `aurora_lift` | 4 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Lift: 12 s of Jump Boost and Slow Falling for friends (`aurora/AuroraNodes`) |
| `aurora_field_lens` | 4 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Field Lens bends shots already paid for (`aurora/AuroraNodes`) |
| `aurora_solar_wind` | 5 | 24 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Solar Wind: 5 s of triple speed on the board (`aurora/AuroraNodes`) |
| `aurora_lodestone_mail` | 4 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Lodestone Mail: conjured plates that a blow knocks off and that fly back; 2 a second (`aurora/AuroraNodes`) |
| `aurora_scrapstorm` | 4 | 52 | 3 | 4.5 | 0 / 0 blocks | 8.55 / 7.69 | changed | nine turns of .4+.05*tier, then 4+tier/2; 2.5 more on what they are thrown into. The storm holds everything it catches for 4.7 s, which is most of its price; the wall it throws them into is conditional. (`aurora/Scrapstorm#tick,let`) |
| `aurora_flux_tap` | 5 | 24 | 3 | 0 | 8 / 0 blocks | 4.4 / 4.44 | changed | 2+1.2 a piece of armour (two counted); as many Lodes back. Does nothing at all to a foe without iron. (`aurora/AuroraNodes#tap`) |
| `aurora_pole_shift` | 5 | 58 | 3 | 4.6 | 0 / 0 blocks | 9.9 / 9.21 | changed | 2 as they rise, 7+.4*tier as they are slammed down. Everyone within 20 blocks hangs for up to 4.6 s and is rooted 1.2 s more. (`aurora/PoleShift#tick`) |
| `sunborn_light_step` | 3 | 21 | 2 | 0.75 | 4 / 12 blocks | 3 / 2.73 | changed | 3 to each foe passed through, blinded 2.5 s (`sunborn/SunbornNodes#lightStep`) |
| `sunborn_sun_dogs` | 4 | 25 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Sun Dogs: two weak shots beside each Sunshot already paid for, 10 s (`sunborn/SunbornNodes`) |
| `sunborn_sun_lamp` | 2 | 17 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Sun Lamp: light and no spawning for 3 minutes; undead under it take 1.5 a second (`sunborn/SunbornNodes`) |
| `sunborn_sun_shield` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Sun Shield: 5 s that stops shots and drinks light, fire and lightning (`sunborn/SunbornNodes`) |
| `sunborn_share_the_sun` | 3 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Share the Sun: the giver's Daylight becomes a friend's stamina, one for one (`sunborn/SunbornNodes`) |
| `sunborn_dawn` | 4 | 25 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Dawn: 15 s of stamina and night vision for friends (`sunborn/SunbornNodes`) |
| `sunborn_searing_point` | 3 | 25 | 1 | 0 | 0 / 0 blocks | 12.2 / 12.5 | changed | 10 to the foe kept in sight for 2.5 s; 4 to anyone within 3. Lost if it is out of sight for 1.5 s. (`sunborn/SunbornNodes.Sear`) |
| `sunborn_prominence` | 5 | 27 | 3 | 0 | 0 / 0 blocks | 7.2 / 7.5 | changed | 8 to the first, 4 to those beside it; two more leaps at three quarters (`sunborn/SunbornNodes.Prominence`) |
| `sunborn_sun_walk` | 5 | 24 | 2 | 0 | 0 / 30 blocks | 3 / 4.11 | changed | 3 to each foe passed through, blinded 3 s (`sunborn/SunbornNodes#walk`) |
| `sunborn_second_dawn` | 4 | 52 | 2 | 0 | 6 / 0 blocks | 16.8 / 16.4 | changed | nine turns of (1.4+.2*tier) after a full 5 s of drinking; or a pillar of (8+tier) that fades over 30 blocks and blinds. Half as much let go at once; what it drinks adds up to 40% (conditional). (`sunborn/SecondDawn#tick`) |
| `sunborn_sunburst` | 5 | 58 | 3 | 0 | 0 / 0 blocks | 13.6 / 16.1 | changed | 8+.6*tier to each foe marked for 2 s, and 8% more for each lens past the first (three foes: four lenses each). One foe alone takes all twelve lenses: x1.88. Twelve foes take one each. (`sunborn/Sunburst#tick`) |
| `worldwalking_splinter` | 4 | 23 | 1 | 0.5 | 16 / 0 blocks | 3 / 2.75 | changed | 3 as the shard goes in; then a seam that goes wherever they go, for 12 s. The seam is what it is for: stepping to them, sheathing through them. (`worldwalking/WorldwalkingNodes#splinter`) |
| `worldwalking_take_a_hand` | 3 | 18 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Take a Hand: a friend comes apart with the bearer for 10 s (`worldwalking/WorldwalkingNodes`) |
| `worldwalking_pocket` | 3 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Pocket: nine things kept in the old land (`worldwalking/WorldwalkingNodes`) |
| `worldwalking_skip` | 5 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Skip: foes within 8 frozen for 1 s; cracks two shards (`worldwalking/WorldwalkingNodes`) |
| `heavyweight_carry_this` | 3 | 18 | 1 | 4 | 0 / 0 blocks | 3 / 3 | changed | 3, 25% more for each weight past the first, after 4 s of standing there holding it; a boss takes 6 at once. The 4 s are what it is for (2 s for a player). It costs the load too. (`heavyweight/HeavyweightNodes#carryThis`) |
| `heavyweight_punt` | 3 | 18 | 1 | 0.5 | 0 / 6 blocks | 6.75 / 6.2 | changed | 3.5 off the boot and 4 where it lands (`heavyweight/HeavyweightNodes#punt`) |
| `heavyweight_up_you_get` | 3 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Up You Get: a friend who is down is up at once, or 8 health back (`heavyweight/HeavyweightNodes`) |
| `heavyweight_the_whole_house` | 5 | 40 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: The Whole House: your own home moved, 10 s to lift (`heavyweight/HeavyweightNodes`) |
| `heavyweight_pull_the_rug` | 4 | 52 | 3 | 1 | 2 / 0 blocks | 12.6 / 12.4 | changed | 2.5 as the ground is pulled, then 7+.8*tier as the wave throws them and 3 as they land. Telegraphed for a second, and jumping the wave beats it. (`heavyweight/PullTheRug#tick`) |
| `heavyweight_is_that_all` | 5 | 56 | 3 | 1.5 | 0 / 0 blocks | 16.6 / 13.3 | changed | 4 in the bowl, then 7.5+.9*tier+1.2 for each thing in the heap (10 at most; four counted); those thrown take .55 of it and 5. Telegraphed for 2.2 s, and anyone can walk out of the bowl before it closes. A boss takes the heap thrown at it and is never in it. (`heavyweight/IsThatAll#tick`) |
| `worldwalking_closing_seams` | 4 | 52 | 3 | 0.5 | 4 / 0 blocks | 11 / 12.6 | changed | 9+.8*tier as the cage slams; 2 to whoever tries to walk out of it. Telegraphed for 1.1 s of cutting, then shut at 1.7 s; walking out of the cage costs the 2. (`worldwalking/ClosingSeams#tick`) |
| `worldwalking_old_self` | 5 | 55 | 1 | 1 | 4 / 0 blocks | 26.5 / 24 | changed | eleven strikes of 1.8+.2*tier, one every 18 ticks, each through an open seam. Only what stands where a seam looks can be struck, and only while seams stay open; the extra is the old power's own touch (a chain, a splash). (`worldwalking/OldSelf#tick`) |
| `shade_do_as_i_do` | 5 | 27 | 1 | 1 | 6 / 0 blocks | 9.36 / 9 | changed | your own blows again at 50%, from the far side, for 10 s: about eight of 2.6 land. Worth what the bearer's own hands are; the foe is also between two of you, so one of you is always behind it. (`shade/ShadeNodes#echo`) |
| `shade_sleight_of_hand` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Sleight of Hand: a foe's hands emptied; a player's can't close for 3 s (`shade/ShadeNodes`) |
| `shade_go_on_ahead` | 3 | 18 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Go On Ahead: the shadow scouts up to 48 blocks, and the bearer can follow it there (`shade/ShadeNodes`) |
| `shade_under_my_shadow` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Under My Shadow: a friend unseen for 10 s, and one blow at them wasted (`shade/ShadeNodes`) |
| `shade_follow_me_down` | 5 | 22 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Follow Me Down: friends within 8 travel under together, and each comes up with one free blow (`shade/ShadeNodes`) |
| `shade_low_sun` | 4 | 52 | 3 | 1.5 | 4 / 0 blocks | 11.3 / 11.1 | changed | 7+1.4*tier as everyone's shadow is pulled in under the hand; dragged into a heap, off their feet. Telegraphed for the 3 s the light takes to sink, kneeling and in plain sight; walls stop the pull. (`shade/LowSun#tick`) |
| `shade_cut_loose` | 5 | 54 | 1 | 1 | 4 / 0 blocks | 24.7 / 23.5 | changed | its own shadow, one strike of 1.2+.25*tier every 22 ticks for 15 s, and each blow the foe lands given back to it (20 at most). The shadow has to reach it, and the foe can strike back at it; the extra is what it gives back (conditional). (`shade/CutLoose#tick`) |
| `redshift_long_exposure` | 4 | 51 | 3 | 0 | 5 / 0 blocks | 12.4 / 12.8 | changed | 7+1.7*tier to every foe within 16 (twelve at most), all at once as the shutter closes. Nothing lands for 3 s, and a foe that has left the picture by then isn't in it. (`redshift/LongExposure#tick`) |
| `redshift_the_long_way_round` | 5 | 56 | 2 | 0 | 0 / 0 blocks | 21 / 20 | changed | 16+2.4*tier to whoever is on the line as they come through it. Telegraphed by rings bunching up behind the foe on a line fixed at the start; stepping off it beats it. (`redshift/LongWayRound#tick`) |
| `redshift_escape_velocity` | 3 | 20 | 2 | 0 | 5 / 20 blocks | 2 / 2.14 | changed | 2 to whoever stands close to the laps; 20 blocks up, out of anything that holds (`redshift/RedshiftNodes.Escape`) |
| `redshift_doppler` | 3 | 17 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Doppler: 10 s of seeing what moves within 32 through walls, by which way it is going (`redshift/RedshiftNodes`) |
| `redshift_there_and_back` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: There and Back: a friend, a villager or something dropped fetched from up to 48 blocks off (`redshift/RedshiftNodes`) |
| `redshift_take_the_speed` | 4 | 17 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Take the Speed: a moving thing stopped, and an image for it (`redshift/RedshiftNodes`) |
| `redshift_out_of_sight` | 5 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Out of Sight: 4 s unseen; striking ends it (`redshift/RedshiftNodes`) |
| `overgrowth_quills` | 3 | 18 | 2 | 0.4 | 0 / 0 blocks | 5.4 / 5.83 | changed | 6 to everyone within 3.6, thrown back; it also costs two rings of bark (`overgrowth/OvergrowthNodes#quills`) |
| `overgrowth_knot` | 4 | 23 | 2 | 3 | 3 / 0 blocks | 3 / 2.64 | changed | 3 to each foe on a leash as they meet, tied for 3 s. Only foes already on a leash: each Tendril was paid for. (`overgrowth/Tendril#knot`) |
| `overgrowth_trellis` | 3 | 18 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Trellis: a wall to climb for a minute, or a net over a gap (`overgrowth/OvergrowthNodes`) |
| `overgrowth_poppies` | 3 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Poppies: foes who stay in five blocks of them sleep 4 s, and wake to a doubled blow (`overgrowth/OvergrowthNodes`) |
| `overgrowth_pocket_seed` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Pocket Seed: 2 s of shelter for a friend at 4 hearts, once (`overgrowth/OvergrowthNodes`) |
| `overgrowth_mast_year` | 5 | 24 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Mast Year: 6 s of planting in threes; each plant is still paid for once (`overgrowth/OvergrowthNodes`) |
| `overgrowth_four_seasons` | 4 | 52 | 3 | 1.3 | 0 / 0 blocks | 15.2 / 12.5 | changed | 3.5 in spring, 1.7 five times in autumn, 7 in winter; hung up through summer. Shown on the ground for a second first, and it never moves; the hits are spread over four seconds. (`overgrowth/FourSeasons#tick`) |
| `overgrowth_wood_walks` | 5 | 54 | 2 | 0.5 | 0 / 0 blocks | 24 / 18.5 | changed | a bough of 5+2.5*size every 1.3 s from each tree that reaches somebody, for 12 s. Slow enough to walk away from: about four swings of its nine land. More trees need more plants, each paid for. (`overgrowth/WoodWalks#tick`) |
| `entropy_scrap` | 3 | 21 | 1 | 0 | 2 / 0 blocks | 9.78 / 9.5 | changed | 10 s of 1.5+.2*tier more on every open hand, reaching further, and each cut a print (about four land) (`entropy/EntropyNodes#scrap`) |
| `entropy_carrier` | 4 | 22 | 3 | 0 | 3 / 0 blocks | 4.8 / 5.28 | changed | a print on everyone within 5 of it, once, whenever it is next among friends (within a minute); a print is worth about 6 of the break it leads to. Nothing happens unless it goes back to them. (`entropy/EntropyNodes#carrier`) |
| `entropy_undercut` | 3 | 26 | 2 | 0.6 | 2 / 0 blocks | 7.2 / 7.67 | changed | 9 to everyone a felled tree or tower comes down on over 1.2 s, held 1.2 s, and a print. Telegraphed by its fall; needs something tall and people beside it. (`entropy/EntropyNodes#undercut`) |
| `entropy_ashfall` | 5 | 28 | 3 | 1.8 | 6 / 0 blocks | 2.4 / 3.41 | changed | 8 s of blindness within 6, and a print on whoever it settles on (`entropy/EntropyNodes#ashfall`) |
| `entropy_good_soil` | 3 | 23 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Good Soil: 10 s of 1 a second for friends within 5, and crops a step on every 2 s (`entropy/EntropyNodes`) |
| `entropy_thin_walls` | 2 | 19 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Thin Walls: 10 s of seeing and shooting through one wall (`entropy/EntropyNodes`) |
| `entropy_taken_apart` | 4 | 48 | 1 | 1.5 | 4 / 0 blocks | 21.4 / 19.8 | changed | 2 as the palm lands, then 0.8 of each place it uses in 6 s (4, 6, 10, 6), then 2+(1.5+.3*tier) for each that went. Only what the foe tries breaks: one that stands quite still loses nothing. (`entropy/TakenApart#tick`) |
| `entropy_handful` | 5 | 56 | 3 | 0 | 0 / 0 blocks | 14.2 / 15.6 | changed | 3+.4*tier as it sinks, then all four places (26) at .7+.04*tier as the fist closes, to whoever is under the hand and not between its fingers. Telegraphed for 1.7 s as it fills; between the fingers is safe. (`entropy/Handful#sink,close`) |
| `duplication_chain_reaction` | 4 | 48 | 3 | 0.6 | 0 / 0 blocks | 13.1 / 12.4 | changed | 2.7+.55*tier to whoever the line of seven meets, again 0.55 s later at the soonest: two and a half turns, faster as it goes. It starts slowly, turns one way only, and its reach never changes; the inside of it is as bad as the end. (`duplication/ChainReaction#sweep`) |
| `duplication_doubling` | 5 | 56 | 3 | 0.7 | 2 / 0 blocks | 14.3 / 13.9 | changed | 3.6+.55*tier every 0.35 s to whoever the tide runs over, 16 abreast at its widest (about three each). A walk for 1.8 s before it runs, dead straight: off to the side is out of it. (`duplication/Doubling#tramples`) |
| `duplication_shield_wall` | 3 | 24 | 1 | 2.7 | 16 / 0 blocks | — | utility / conditional | 6 s of nothing getting past from the front, at a walk (`duplication/DuplicationNodes#Wall`) |
| `duplication_errand` | 3 | 16 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Errand: a chest opened from up to 64 blocks off, once one of them has walked there (`duplication/DuplicationNodes`) |
| `duplication_even_shares` | 3 | 14 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Even Shares: their hearts shared out again; none are made (`duplication/DuplicationNodes`) |
| `duplication_take_it` | 4 | 24 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Take It for You: 10 s of what is meant for a friend landing on a body of theirs (`duplication/DuplicationNodes`) |
| `duplication_everybody_now` | 5 | 28 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Everybody Now: 10 s of friends' own blows landing with theirs (`duplication/DuplicationNodes`) |
| `mirage_take_the_blame` | 3 | 21 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Take the Blame: a foe's friends within 16 turn on it for 6 s (`mirage/MirageNodes`) |
| `mirage_spitting_image` | 3 | 18 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Spitting Image: a building's picture stood up somewhere else for ten minutes (`mirage/MirageNodes`) |
| `mirage_vacant_lot` | 4 | 25 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Vacant Lot: a building nobody can see for a minute, and monsters walk by (`mirage/MirageNodes`) |
| `mirage_further_than_you_look` | 3 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Further Than You Look: 6 s of blows from within reach falling short (`mirage/MirageNodes`) |
| `mirage_straight_face` | 4 | 18 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Straight Face: held up to 2 s, a blow goes through and whoever struck is off balance for 1 s (`mirage/MirageNodes`) |
| `mirage_go_on_touch_it` | 5 | 20 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Go On, Touch It: for 5 s a hand on a lie makes it true instead of finding it out (`mirage/MirageNodes`) |
| `mirage_the_floor_is_lava` | 4 | 48 | 3 | 2.5 | 2 / 0 blocks | 8.75 / 9.03 | changed | 5 a step of belief, and 4 s alight, to whoever is still standing on it. Foes hop for as long as they have nothing to climb (8 s at most); whoever is off the ground when it's clapped takes nothing. (`mirage/FloorIsLava#burns`) |
| `mirage_fata_morgana` | 5 | 58 | 3 | 1.5 | 2 / 0 blocks | 16.5 / 13.3 | changed | 8.5 a step of belief, to whoever is still under it, and off balance for 2 s. It has to be looked at first, its shadow is down for a second, and walking out from under it beats it. (`mirage/FataMorgana#falls`) |
| `amp_lightning_cannon` | 1 | 88 | 1 | 5 | 0 / 0 blocks | 27.7 / 36.5 | changed | five jolts of 1.5, then 14 as the ball is driven home; 5 to up to four near. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; AmpUltimates.FeedbackLoop`) |
| `matter_assembly_forge_cannon` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 26.8 / 35.8 | changed | 2 as the cage shuts, 18 from the hammer; shards 6 within 6. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; AssemblyUltimates.GrandDesign`) |
| `cryokinesis_hailstorm` | 1 | 88 | 1 | 5 | 0 / 0 blocks | 27.9 / 36.5 | changed | 3 as the prism seals, 18 as the glacier shatters it; 6 within the impact. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; CryoUltimates.GlacierFall`) |
| `electrokinesis_tesla_spire` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 27.4 / 35.8 | changed | five bolts of 2 in the cloud, 12 on the slam; 4 arcs into up to four near. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; ElectroUltimates.Thunderhead`) |
| `flight_tempest_drill` | 1 | 88 | 1 | 6.5 | 0 / 0 blocks | 27.9 / 34.2 | changed | 2 from the dash punch, 4 from the launching uppercut, two blows of 2 in the sky, 11 driven into the ground; 6 within 6 of the crater. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; FlightUltimates.Stratosphere`) |
| `hydro_tsunami` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 34.7 / 35.8 | changed | six tumbles of 1.5, 6 from the geyser, 10 from the slam; the closing barrel 6 and the whirlpool 3 to those near. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; HydroUltimates.RiptideBarrel`) |
| `invisibility_shadow_strike` | 1 | 88 | 1 | 5 | 0 / 0 blocks | 29 / 36.5 | changed | four slams of 2.5, 12 as the box bursts; shards 6 within 5. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; ForceUltimates.CrushBox`) |
| `empathic_mimicry_prismatic_overflow` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 26.9 / 35.8 | changed | one 2.5 strike per remembered power (three at least, five at most; three counted), 14 from the braided lance; 4 within 4. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; MimicUltimates.EverythingAtOnce`) |
| `phasing_phase_eruption` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 29 / 35.8 | changed | 8 as the walls clap, 2 from the pillar, 12 from the boulder; 6 within 4. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; DensityUltimates.EarthsEmbrace`) |
| `pyrokinesis_sunfall` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 30.1 / 35.8 | changed | 2 from the knee, six blows of 1.5, 4 from the wheel, 8 from the axe kick, dark at the fifth and opened at the sixth; 6 within 5. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; PyroUltimates.RisingSun`) |
| `quake_fissure_maw` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 30.1 / 35.8 | changed | seven shakes of 1, 12 from the blast, 4 as the fault erupts; 6 along the fault. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; QuakeUltimates.Heartquake`) |
| `radiation_ground_zero` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 29.5 / 35.8 | changed | five burns of 1, 16 from the blast and a stage-II dose; 8 and a stage-I dose within 8. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; RadiationUltimates.PointOfNoReturn`) |
| `regeneration_vital_burst` | 1 | 88 | 1 | 5 | 0 / 0 blocks | 28.5 / 36.5 | changed | six blows of 1.5, 14 over the knee; 4 within 4; costs her 4 health, healed back as she lands blows. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; RegenUltimates.CantStopMe`) |
| `shapeshifting_many_hands` | 1 | 88 | 1 | 5 | 0 / 0 blocks | 30.4 / 36.5 | changed | 2 on the pounce, four mauls of 2.5, 12 on the slam; 5 within 5. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; ShapeUltimates.ApexPredator`) |
| `sonic_resonance_resonance_cascade` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 32.3 / 35.8 | changed | five notes of 3, 10 from the scream; 6 in the cone. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; SonicUltimates.FinalMovement`) |
| `superspeed_lightning_flurry` | 1 | 88 | 1 | 6.5 | 0 / 0 blocks | 32.3 / 34.2 | changed | 3 from the jab, 10 from the uppercut, 2 on the way down, 10 on landing; 6 within 5. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; SpeedUltimates.AroundTheWorld`) |
| `telekinesis_implosion` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 29 / 35.8 | changed | four swings into rock of 2.5, 12 from the spike; 6 within 5 as the ball bursts. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; KineticUltimates.WreckingHand`) |
| `telepathy_psychic_storm` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 27.4 / 35.8 | changed | three fears of 2, 16 from the spike, then a stun; 4 to minds near, which turn on one another. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; TelepathyUltimates.Mindbreak`) |
| `time_manipulation_hour_hand` | 1 | 88 | 1 | 5 | 0 / 0 blocks | 29 / 36.5 | changed | eight cuts in stopped time, all landing at once for 22; 6 within 4. With Hiro's sword, on everyone in the circle. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; TimeUltimates.TenPastTen`) |
| `vibe_crosswave` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 31 / 35.8 | changed | five blasts of 2.5 between breaches, 12 from the fall; 5 within 4. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; VibeUltimates.DimensionDrop`) |
| `absorb_hollow` | 1 | 88 | 1 | 5.5 | 0 / 0 blocks | 29.6 / 35.8 | changed | five pulls of 2, 14 from the last tear; 4 within 4. An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%. (`combat/Ultimates; AbsorptionUltimates.HollowOut`) |
| `aurora_iron_tide` | 1 | 88 | 3 | 2 | 0 / 0 blocks | 23.9 / 21.4 | changed | 5+tier/2 as the wave takes them, 1.5 every 8 ticks while it carries them, 8+tier as it crashes. Only foes in iron ride it all the way; anyone else is bowled aside before the crash. (`aurora/AuroraUltimates.IronTide`) |
| `worldwalking_thousand_doors` | 1 | 88 | 1 | 3.8 | 0 / 0 blocks | 38.1 / 38.3 | changed | ten selves for 1.3+.1*tier each, then 8+tier as the bearer comes through; 5 to those near. Held in the ring of seams from the first cut to the last (3.8 s); the splash is two bystanders at 40%. (`worldwalking/WorldwalkingUltimates.ThousandDoors`) |
| `heavyweight_big_swing` | 1 | 88 | 3 | 1 | 0 / 0 blocks | 29.8 / 22.9 | changed | 11+tier to everything it meets going round, 9 blocks out, then 15+1.6*tier down a line. The two halves only both land on someone in front; the line is counted at .6. (`heavyweight/HeavyweightUltimates.BigSwing`) |
| `shade_falls_first` | 1 | 88 | 3 | 2 | 0 / 0 blocks | 25.2 / 21.4 | changed | 2 s in the dark, then 15+2.6*tier as each foe's shadow falls and it follows. Everyone within its reach who still has a shadow to cut; whoever is out of it when the lights go is spared. (`shade/ShadeUltimates.FallsFirst`) |
| `overgrowth_flytrap` | 1 | 88 | 1 | 3 | 0 / 0 blocks | 41.2 / 39.5 | changed | 4+.4*tier as it shuts and three times as it chews, 7+tier as it spits; 4, then 3 three times, to those near. Held from the snap to the spit (3 s); the splash is two bystanders at 40%, half of whom walk out of it. (`overgrowth/OvergrowthUltimates.Flytrap`) |
| `sunborn_sunspear` | 1 | 88 | 3 | 0 | 0 / 0 blocks | 24.5 / 24.4 | changed | 12+2*tier on the mark after a 2 s warning, then 3+.4*tier every 7 ticks to whoever its sweep stands on (`sunborn/SunbornUltimates.Sunspear`) |
| `redshift_dark_star` | 1 | 88 | 3 | 3 | 0 / 0 blocks | 22.9 / 19.9 | changed | .6+.1*tier a second for 5 s to whoever is inside the ring, then 12+1.6*tier as the light comes out. Everyone within 7 is held and drawn in for 4.3 s; bosses aren't held, only struck. (`redshift/RedshiftUltimates.DarkStar`) |
| `mirage_nothing_under_them` | 1 | 88 | 3 | 3 | 0 / 0 blocks | 24.6 / 19.9 | changed | 5 s of falling, then 16+2.6*tier as the ground comes true. It opens under a mark a second after it is pointed at; whoever is out of its 12 blocks by then never falls. Players and bosses are held for less. (`mirage/MirageUltimates.NothingUnderThem`) |
| `entropy_everything_goes` | 1 | 88 | 3 | 0 | 0 / 0 blocks | 24.2 / 24.4 | changed | all four places (26) at .5+.04*tier as the edge comes back, and 3+.6*tier. It runs out for 1.7 s and waits for 0.8 before anything falls; whoever is past 24 blocks by then loses nothing. (`entropy/EntropyUltimates.EverythingGoes`) |
| `duplication_pile_on` | 1 | 88 | 1 | 3 | 0 / 0 blocks | 40 / 39.5 | changed | 12 of them at .7+.06*tier as they land, then 10+2*tier as it folds; 5+.6*tier to those near. Held from the first landing to the fold. (`duplication/DuplicationUltimates.PileOn`) |
| `redshift_too_late` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Too Late: 8 s of blows and shots at friends within 12 landing on where they were (`combat/Ultimates (Defense and Support)`) |
| `redshift_everybody_run` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Everybody Run: 12 s of friends within 24 running, mending and leaving late light, which comes home together (`combat/Ultimates (Defense and Support)`) |
| `aurora_magnetosphere` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Magnetosphere: 12 s of shots turned, blasts and lightning at 15%, other blows a third lighter within 12 (`combat/Ultimates (Defense and Support)`) |
| `aurora_northern_lights` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Northern Lights: 15 s of leaping, floating, mending and stronger iron for friends within 40; iron-clad foes slowed, pulled down and hurt a little (`combat/Ultimates (Defense and Support)`) |
| `sunborn_aureole` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Aureole: 12 s of shots drunk, outside blows at 40% and inside ones at 75%, within 7 (`combat/Ultimates (Defense and Support)`) |
| `sunborn_long_day` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Long Day: 20 s of stamina, mending and sight for friends within 40; foes slowed, undead seared (`combat/Ultimates (Defense and Support)`) |
| `worldwalking_other_side` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Other Side: 8 s of shots and outside blows swallowed by a ring of seams (30 a blow at most) and given back, 12 a blow at most (conditional) (`combat/Ultimates (Defense and Support)`) |
| `worldwalking_crossroads` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Crossroads: a door for everyone, 15 s, to a place stood in today, home or a waymark; friends near it mend (`combat/Ultimates (Defense and Support)`) |
| `heavyweight_hold_up_the_sky` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Hold Up the Sky: 8 s under a roof of earth nine blocks wide that nothing gets through from above; then 9+tier+.7 a hit taken (9 more at most) where it is thrown (conditional) (`combat/Ultimates (Defense and Support)`) |
| `heavyweight_many_hands` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Many Hands: 12 s of lifting and throwing for friends within 24, 6+tier healed, and any who were down are up (`combat/Ultimates (Defense and Support)`) |
| `shade_cupped_hands` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Cupped Hands: 10 s shut inside two hands of shadow, nothing gets in; then they open and throw back half of what they caught, 16 at most (conditional) (`combat/Ultimates (Defense and Support)`) |
| `shade_good_night` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Good Night: 15 s; friends within 32 mended, rested and slept clean; foes asleep until something touches them (`combat/Ultimates (Defense and Support)`) |
| `overgrowth_old_oak` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Old Oak: 12 s of shots caught within 9 and foes swept off (5+tier/2, once in 1.6 s each) (`combat/Ultimates (Defense and Support)`) |
| `overgrowth_harvest_home` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Harvest Home: friends within 24 healed 10+tier, cleansed, all their stamina back, the downed raised (`combat/Ultimates (Defense and Support)`) |
| `entropy_nothing_lands` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Nothing Lands: 10 s, within 12, of shots rotting, bombs coughing and blows of up to 30 folding on a sleeve; the blade that struck breaks (conditional) (`combat/Ultimates (Defense and Support)`) |
| `entropy_good_as_new` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Good as New: friends within 16 healed by 40%+2%*tier, cleansed, 60 stamina, a quarter of their armour's wear mended, the downed got up; then 4+tier and at most 12 more, and four old places, to whoever is in front (conditional) (`combat/Ultimates (Defense and Support)`) |
| `duplication_arm_in_arm` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Arm in Arm: 8 s of a ring 4.6 across nothing walks into or shoots into; a blow that finds it is a twelfth (conditional) (`combat/Ultimates (Defense and Support)`) |
| `duplication_plus_one` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Plus One: 12 s of friends within 24 missed by one blow in two, their own worth half again, and 6+tier mended, 2 of it as the other steps out and the rest as it folds in (conditional) (`combat/Ultimates (Defense and Support)`) |
| `mirage_safe_as_houses` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Safe as Houses: 10 s in a house blows and shots stop at; 5+tier/2 to whoever stood where it went up, and friends inside mend .5+.2*tier a second (`combat/Ultimates (Defense and Support)`) |
| `mirage_youre_fine` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: You're Fine: 10 s of friends' blows sliding off within 16, up to 40 each; half of it is true at the end and can't kill (`combat/Ultimates (Defense and Support)`) |
| `absorb_drink` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Take Everything: 10 s of blows landing a third as hard; what was kept bursts into foes within 6, 10 at most each (conditional) (`combat/Ultimates (Defense and Support)`) |
| `absorb_transfusion` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Transfusion: friends within 14 cleansed, healed 6 + level, 12 s of Resistance and Regeneration (`combat/Ultimates (Defense and Support)`) |
| `amp_lights_back_on` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Red Armour: 12 s supercharged, blows 40% lighter; a fork of 2 back into each striker and 3 into the nearest as it burns out (conditional) (`combat/Ultimates (Defense and Support)`) |
| `amp_got_your_back` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Everyone, Now: 12 s Surge for every friend within 14 (`combat/Ultimates (Defense and Support)`) |
| `matter_assembly_bulwark_lattice` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Shell of Twelve: each panel stops shots from its side; halves blows once whole (`combat/Ultimates (Defense and Support)`) |
| `matter_assembly_mending_lattice` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Field Hospital: 14 s of mending, cleansing and a layer of hearts under a roof that stops shots (`combat/Ultimates (Defense and Support)`) |
| `cryokinesis_crystal_bastion` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Winter Citadel: walls stop shots, freeze and repel; blows a third lighter; shards as it ends (`combat/Ultimates (Defense and Support)`) |
| `cryokinesis_aurora_veil` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Hibernation: frost armour, a mending cocoon once, chill on foes (`combat/Ultimates (Defense and Support)`) |
| `electrokinesis_faraday_cage` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Storm Shell: shots struck down, strikers shocked, jammed and put on the line, banked charge poured into the nearest (conditional) (`combat/Ultimates (Defense and Support)`) |
| `electrokinesis_jumpstart` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Restart: three beats, then health, cleansing, stamina, full suits and a 12 s boost for friends within 16; the downed get up (`combat/Ultimates (Defense and Support)`) |
| `flight_gale_wall` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Eye of the Storm: shots flung away, foes thrown out, blows lighter; 4 to those near when it breaks (conditional) (`combat/Ultimates (Defense and Support)`) |
| `flight_formation_flight` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Airlift: friends lifted out of reach, mending, shots halved (`combat/Ultimates (Defense and Support)`) |
| `hydro_tidal_dome` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Undertow Dome: shots sink, foes swept out and soaked, a third less harm inside; 4 to those near as it falls (conditional) (`combat/Ultimates (Defense and Support)`) |
| `hydro_healing_spring` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Monsoon: 15 s of rain that mends and cleanses, two springs, soaks and slows foes (`combat/Ultimates (Defense and Support)`) |
| `invisibility_refraction_cloak` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Mirror Skin: shots turned back at the shooter, blows under half, strikers rippled back (`combat/Ultimates (Defense and Support)`) |
| `invisibility_prism_haze` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Vanishing Act: friends hidden in 10-point bubbles, foes dazzled (`combat/Ultimates (Defense and Support)`) |
| `empathic_mimicry_empathic_ward` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Mirror Soul: blows halved, the other half (up to 8) sent back at the striker (conditional) (`combat/Ultimates (Defense and Support)`) |
| `empathic_mimicry_kindred_light` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Shared Gift: heals and cleanses friends and lends each a remembered power for 15 s (`combat/Ultimates (Defense and Support)`) |
| `phasing_dense_bulwark` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Stone Fortress: half harm, slabs stop shots, close foes shackled; 5 from each flung slab (conditional) (`combat/Ultimates (Defense and Support)`) |
| `phasing_phase_field` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Mountain Hall: a dome that stops shots, pushes foes out, mends and halves harm (`combat/Ultimates (Defense and Support)`) |
| `pyrokinesis_ember_shroud` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Living Flame: fireproof, blows 40% lighter, shots burnt up, strikers put out and thrown; all of them opened as it ends (conditional) (`combat/Ultimates (Defense and Support)`) |
| `pyrokinesis_hearthfire` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Bonfire Vigil: 15 s of healing, warmth and a flame cocoon once; foes driven back burning, and dark if they burned already (`combat/Ultimates (Defense and Support)`) |
| `quake_stone_rampart` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Pressure Barrier: shots turned back, strikers blown away for 2, a third less harm; 3 as it pops (conditional) (`combat/Ultimates (Defense and Support)`) |
| `quake_bedrock_stance` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Groundswell: friends can't be knocked down, take less harm, and their blows carry a shockwave (`combat/Ultimates (Defense and Support)`) |
| `radiation_containment_dome` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Lead Heart: shots swallowed, blows 40% lighter and banked as heat; the blast is 2 + banked/3, at most 10 (conditional) (`combat/Ultimates (Defense and Support)`) |
| `radiation_reactor_hearth` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Cherenkov Hearth: 15 s of mending, a layer of hearts, faster stamina and cured sickness; foes close are dosed (`combat/Ultimates (Defense and Support)`) |
| `regeneration_undying` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Unkillable: the last heart can't be taken, blows halved and banked, a heart a second; the banked burst is conditional (`combat/Ultimates (Defense and Support)`) |
| `regeneration_lifebloom` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Lifeblood: half health back to friends within 16 and one caught killing blow each (`combat/Ultimates (Defense and Support)`) |
| `shapeshifting_plate_mail` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Living Fortress: blows under half, no knockback, 2 back to each striker, 4 as the plates burst (conditional) (`combat/Ultimates (Defense and Support)`) |
| `shapeshifting_masquerade` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Many Faces: four copies draw every hunter; friends mend and move quicker (`combat/Ultimates (Defense and Support)`) |
| `sonic_resonance_silence_dome` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Dead Air: shots drop, foes inside hushed, weakened and slowed; 4 to those inside as it breaks (conditional) (`combat/Ultimates (Defense and Support)`) |
| `sonic_resonance_battle_hymn` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Anthem: chords every 2 s that mend, strengthen and harden friends (`combat/Ultimates (Defense and Support)`) |
| `superspeed_phase_blur` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Between Heartbeats: three illusions fight enemies within 32 for 12 s, 2 a blow (about one a second each, three blows to break one); blows on you at half (conditional) (`combat/Ultimates (Defense and Support)`) |
| `superspeed_relay_run` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Rescue Run: every friend within 32 brought to your side, healed 6 + tier, cleansed and quickened (`combat/Ultimates (Defense and Support)`) |
| `telekinesis_debris_halo` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Stop Everything: shots stopped ten blocks out and thrown back, foes held at arm's length (`combat/Ultimates (Defense and Support)`) |
| `telekinesis_gathering_hand` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Cradle: friends gathered under two hands that stop shots, swat foes back for 2 and halve harm (`combat/Ultimates (Defense and Support)`) |
| `telepathy_blind_spot` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Not Here: hunters within 24 lose you and follow three copies (`combat/Ultimates (Defense and Support)`) |
| `telepathy_hive_mind` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: One Mind: up to eight friends share wounds, voices, sight of foes, haste, strength and mending (`combat/Ultimates (Defense and Support)`) |
| `time_manipulation_time_loop` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Lifeline: a killing blow sends you back to the marked moment, stops your attackers and fills your dial (`combat/Ultimates (Defense and Support)`) |
| `time_manipulation_borrowed_time` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Borrowed Hours: friends quickened, 20 stamina back, cooldowns halved, a second each; foes slowed (`combat/Ultimates (Defense and Support)`) |
| `vibe_mirror` | 1 | 74 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Between Worlds: blows pass through you, shots go back out beside the shooter (`combat/Ultimates (Defense and Support)`) |
| `vibe_sanctuary` | 1 | 79 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: Safe Harbor: friends brought through breaches to your side and hidden from hunters while they mend (`combat/Ultimates (Defense and Support)`) |
| `style_pyrokinesis_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | 2+.4*tier + 2 s ignition -> .8+.2*tier, jab lights them 3 s, cross takes the fire off again (dark) (`pyro/PyroCombat`) |
| `style_pyrokinesis_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | 2+.4*tier + 2 s ignition -> .8+.2*tier, jab lights them 3 s, cross takes the fire off again (dark) (`pyro/PyroCombat`) |
| `style_pyrokinesis_flourish` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.4 / 1.39 | changed | 3+tier + 4 s ignition -> .4+.2*tier + 2 s ignition, and opens whoever the cross left dark (a third of a burst: the three strikes pay for it) (`pyro/PyroCombat`) |
| `style_pyrokinesis_low` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.4 / 1.39 | changed | unlock-tier low strike 3.5 -> 0.8 (`pyro/PyroCombat`) |
| `style_pyrokinesis_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | side step 0; back flip 3+.6*tier + 1 s ignition (was 3 s); counter loads a 2.2x rear fist. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`pyro/PyroCombat`) |
| `style_electrokinesis_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained (`electro/ElectroCombat`) |
| `style_electrokinesis_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained (`electro/ElectroCombat`) |
| `style_electrokinesis_flourish` | 2 | 5 | 3 | 0 | 1 / 0 blocks | 1.2 / 1.11 | changed | unlock-tier finisher 5 -> 1.2 (`electro/ElectroCombat`) |
| `style_electrokinesis_low` | 2 | 5 | 3 | 0 | 1 / 0 blocks | 1.2 / 1.11 | changed | unlock-tier low strike 3.5 -> 1.2 (`electro/ElectroCombat`) |
| `style_electrokinesis_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | side step 0; Flashback 3+.6*tier; counter 1.6x spark + three .7x chain hops. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`electro/ElectroCombat`) |
| `style_hydrokinesis_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | 2+.4*tier -> 1.1 out, 1.2 round (times the Level's growth); nothing while the water is away and out of reach of them (`hydro/HydroCombat`) |
| `style_hydrokinesis_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | 2+.4*tier -> 1.1 out, 1.2 round (times the Level's growth); nothing while the water is away and out of reach of them (`hydro/HydroCombat`) |
| `style_hydrokinesis_flourish` | 2 | 5 | 1 | 0 | 0 / 0 blocks | 2.17 / 2.5 | changed | 5 daggers*(1.5+.3*tier) -> 2.4 to each it goes through on the way home, as it freezes (`hydro/HydroCombat`) |
| `style_hydrokinesis_low` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.2 / 1.39 | changed | unlock-tier low strike 3.5 -> 1.2 (`hydro/HydroCombat`) |
| `style_hydrokinesis_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | Flow Step 0; back Geyser 1.6; the counter brings home what was left standing. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`hydro/HydroCombat`) |
| `style_superspeed_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.994 / 1 | changed | 3*(1+.3*tier) -> 3*(.3+.09*tier); all three invulnerability-reset hits land (`speed/SpeedStyle`) |
| `style_superspeed_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.994 / 1 | changed | 3*(1+.3*tier) -> 3*(.3+.09*tier); all three invulnerability-reset hits land (`speed/SpeedStyle`) |
| `style_superspeed_flourish` | 2 | 5 | 1 | 0 | 2.5 / 0 blocks | 1.2 / 1.25 | changed | unlock-tier finisher 5 -> 1.2 (`speed/SpeedStyle`) |
| `style_superspeed_low` | 2 | 5 | 3 | 0 | 1 / 0 blocks | 1 / 1.11 | changed | unlock-tier low strike 3 -> 1 (`speed/SpeedStyle`) |
| `style_superspeed_dodge` | 2 | 6 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | skids deal 0; conditional Too Slow is 6*(.9+.3*tier). Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`speed/SpeedStyle`) |
| `style_superspeed_back_dodge` | 2 | 9 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | skids deal 0; conditional Too Slow is 6*(.9+.3*tier). Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`speed/SpeedStyle`) |
| `style_quake_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained (`quake/QuakeStyle`) |
| `style_quake_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained (`quake/QuakeStyle`) |
| `style_quake_flourish` | 2 | 6 | 3 | 0 | 0 / 0 blocks | 1.6 / 1.67 | changed | unlock-tier finisher 5 -> 1.6 (`quake/QuakeStyle`) |
| `style_quake_low` | 2 | 6 | 3 | 0 | 0 / 0 blocks | 1.6 / 1.67 | changed | unlock-tier low strike 3.5 -> 1.6 (`quake/QuakeStyle`) |
| `style_quake_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | dodges deal 0; Rebound (.8+.2*tier)*power plus a loaded 1.8x palm. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`quake/QuakeStyle`) |
| `style_quake_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | dodges deal 0; Rebound (.8+.2*tier)*power plus a loaded 1.8x palm. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`quake/QuakeStyle`) |
| `style_cryokinesis_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained (`cryo/CryoStyle`) |
| `style_cryokinesis_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained (`cryo/CryoStyle`) |
| `style_cryokinesis_flourish` | 2 | 5 | 1 | 0.5 | 0 / 0 blocks | 2 / 1.75 | changed | unlock-tier finisher 6 -> 2 (`cryo/CryoStyle`) |
| `style_cryokinesis_low` | 2 | 5 | 3 | 0 | 1 / 0 blocks | 1 / 1.11 | changed | unlock-tier low strike 2.8 -> 1 (`cryo/CryoStyle`) |
| `style_cryokinesis_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | dodges deal 0; counter freezes one attacker and loads a 2.4x shatter jab. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`cryo/CryoStyle`) |
| `style_cryokinesis_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | dodges deal 0; counter freezes one attacker and loads a 2.4x shatter jab. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`cryo/CryoStyle`) |
| `style_phasing_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.85 / 1 | changed | 2.4+.35*tier -> .7+.15*tier, times Root (`phasing/EarthStyle`) |
| `style_phasing_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1.19 / 1 | changed | (2.4+.35*tier)*1.4 -> (.7+.15*tier)*1.4; the rear hand always wears its gauntlet, times Root (`phasing/EarthStyle`) |
| `style_phasing_flourish` | 2 | 5 | 3 | 0 | 1 / 0 blocks | 1.2 / 1.11 | changed | unlock-tier finisher 6.5 -> 1.2 (`phasing/EarthStyle`) |
| `style_phasing_low` | 2 | 5 | 3 | 0 | 1 / 0 blocks | 1 / 1.11 | changed | unlock-tier low strike 2.8 -> 1 (`phasing/EarthStyle`) |
| `style_phasing_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | slides deal 0; Neutral Jing pillar (PILLAR_DAMAGE+tier)*Root, then a 1.5x claw. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`phasing/EarthStyle`) |
| `style_phasing_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | slides deal 0; Neutral Jing pillar (PILLAR_DAMAGE+tier)*Root, then a 1.5x claw. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`phasing/EarthStyle`) |
| `style_regeneration_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | unlock-tier hit 3.5 -> 1; optional resource/counter multipliers retained (`regeneration/RegenStyle`) |
| `style_regeneration_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | unlock-tier hit 3.5 -> 1; optional resource/counter multipliers retained (`regeneration/RegenStyle`) |
| `style_regeneration_flourish` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 2 / 2 | changed | unlock-tier finisher 6 -> 2 (`regeneration/RegenStyle`) |
| `style_regeneration_low` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.6 / 2 | changed | unlock-tier low strike 4 -> 1.6 (`regeneration/RegenStyle`) |
| `style_regeneration_dodge` | 2 | 6 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | braces deal 0; Payback adds .8*banked incoming damage. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`regeneration/RegenStyle`) |
| `style_regeneration_back_dodge` | 2 | 9 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | braces deal 0; Payback adds .8*banked incoming damage. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`regeneration/RegenStyle`) |
| `style_regeneration_counter` | 2 | 6 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | braces deal 0; Payback adds .8*banked incoming damage. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`regeneration/RegenStyle`) |
| `style_invisibility_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained (`invisibility/ForceStyle`) |
| `style_invisibility_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1 / 1 | changed | unlock-tier hit 2.4 -> 1; optional resource/counter multipliers retained (`invisibility/ForceStyle`) |
| `style_invisibility_flourish` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.2 / 1.39 | changed | unlock-tier finisher 5 -> 1.2 (`invisibility/ForceStyle`) |
| `style_invisibility_low` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.2 / 1.39 | changed | unlock-tier low strike 3.5 -> 1.2 (`invisibility/ForceStyle`) |
| `style_invisibility_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | dodges deal 0; counter fires five shards (.8+.2*tier each). Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`invisibility/ForceStyle`) |
| `style_invisibility_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | dodges deal 0; counter fires five shards (.8+.2*tier each). Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`invisibility/ForceStyle`) |
| `style_telekinesis_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1.09 / 1 | changed | 2+.3*tier -> .5+.1*tier; collision adds .5x to body and .8x to next foe (`telekinesis/KineticStyle`) |
| `style_telekinesis_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 1.09 / 1 | changed | 2+.3*tier -> .5+.1*tier; collision adds .5x to body and .8x to next foe (`telekinesis/KineticStyle`) |
| `style_telekinesis_flourish` | 2 | 5 | 1 | 0.45 | 0 / 0 blocks | 1.53 / 1.82 | changed | lift 1.5+.2*tier + slam 4+tier -> .4+.1*tier + .8+.2*tier; hangs 9 ticks (`telekinesis/KineticStyle`) |
| `style_telekinesis_low` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.2 / 1.39 | changed | unlock-tier low strike 2.3 -> 1.2 (`telekinesis/KineticStyle`) |
| `style_telekinesis_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | dodges deal 0; counter holds attacker 30 ticks and loads a 2x swat. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`telekinesis/KineticStyle`) |
| `style_telekinesis_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | dodges deal 0; counter holds attacker 30 ticks and loads a 2x swat. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`telekinesis/KineticStyle`) |
| `style_vibe_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.91 / 1 | changed | 2+.4*tier -> .6+.15*tier; secondary 1+.3*tier -> .3+.1*tier, counted at 40% (`vibe/VibeStyle`) |
| `style_vibe_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.91 / 1 | changed | 2+.4*tier -> .6+.15*tier; secondary 1+.3*tier -> .3+.1*tier, counted at 40% (`vibe/VibeStyle`) |
| `style_vibe_flourish` | 2 | 5 | 1 | 0 | 0 / 0 blocks | 2.5 / 2.5 | changed | unlock-tier finisher 5.5 -> 2.5 (`vibe/VibeStyle`) |
| `style_vibe_low` | 2 | 5 | 3 | 0 | 1 / 0 blocks | 1.2 / 1.11 | changed | unlock-tier low strike 3.5 -> 1.2 (`vibe/VibeStyle`) |
| `style_vibe_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | hop 0; Fold Back 3+.6*tier; counter from behind 1.5+.5*tier. Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack. (`vibe/VibeStyle`) |
| `radiation_glowing_path` | 3 | 27 | 2 | 0 | 0 / 0 blocks | 11.7 / 9.64 | within 30% | 8 s laying 5 s patches; sickness capped at amplifier 2 (1.5/s); overlapping patches do not deal separate direct hits. Upper bound 13 s including the last patch's sickness tail; first stages are weaker. Half-Life/Catastrophe are optional upgrades. (`radiation/RadiationSkills#tick; radiation/RadiationService#tick; radiation/RadiationSickness#applyEffectTick`) |
| `radiation_1_1` | 2 | 23 | 1 | 0 | 16 / 0 blocks | 3.9 / 3.5 | changed | repeated doses stacking to amplifier 5 -> stage-I dose only when not already sick; at most 13 s stage I including tail. Retaliation no longer refreshes its own pulse timer on every melee blow or climbs to stage VI. Lead Skin still protects its owner. (`radiation/RadiationSkills#onHurt`) |
| `phasing_2_1` | 2 | 19 | 2 | 0.5 | 4 / 0 blocks | 5 / 4.61 | changed | 6+tier -> 3+tier on surfacing; Uproot doubles a previously embedded target (`phasing/DensityService#surface`) |
| `style_pyrokinesis_counter` | 2 | 8 | 1 | 0 | 0 / 4.8 blocks | 2.8 / 2.16 | changed | loaded (.8+.2*tier)*2.2; ignition 5 -> 1 s (normal strike's old base 2+.4*tier). Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow. (`pyro/PyroCombat`) |
| `style_electrokinesis_counter` | 2 | 8 | 1 | 0 | 0 / 4.5 blocks | 2.76 / 2.21 | changed | loaded (2+.4*tier)*1.6 -> (.8+.2*tier)*1.5; three .7x hops add .84x at 40% spread. Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow. (`electro/ElectroCombat`) |
| `style_hydrokinesis_counter` | 2 | 8 | 1 | 0.25 | 0 / 4.6 blocks | 1.6 / 1.82 | changed | loaded (2+.4*tier)*1.6 -> one trip home through them, plus a short pull. Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow. (`hydro/HydroCombat`) |
| `style_superspeed_counter` | 2 | 6 | 1 | 0 | 0 / 5 blocks | 1.22 / 1.12 | changed | 6*(.9+.3*tier) -> 6*(.18+.06*tier). Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow. (`speed/SpeedStyle`) |
| `style_quake_counter` | 2 | 8 | 1 | 0 | 0 / 4 blocks | 2.8 / 2.3 | changed | Rebound 4+tier -> .8+.2*tier PLUS a loaded 1.8x palm. Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow. (`quake/QuakeStyle`) |
| `style_cryokinesis_counter` | 2 | 8 | 1 | 0.1 | 0 / 4 blocks | 2.4 / 2.15 | changed | loaded (2+.4*tier)*1.6*2 -> (.8+.2*tier)*1.2*2; hitting shatters and ENDS the 40-tick freeze. Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow. (`cryo/CryoStyle`) |
| `style_phasing_counter` | 2 | 8 | 1 | 0 | 0 / 3.5 blocks | 2.48 / 2.39 | changed | pillar 1.5+.5*tier -> .5+.2*tier PLUS (.7+.15*tier)*1.4 gauntlet*1.5 loaded; Root is conditional. Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow. (`phasing/EarthStyle`) |
| `style_invisibility_counter` | 2 | 8 | 1 | 0 | 0 / 4 blocks | 2.12 / 2.3 | changed | five shards*(2+.4*tier) -> five*(.4+.1*tier), StyleHits resets invulnerability for each. Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow. (`invisibility/ForceStyle`) |
| `style_telekinesis_counter` | 2 | 8 | 1 | 0.1 | 0 / 4 blocks | 2.18 / 2.15 | changed | loaded swat 2x base; body collision 1.5 -> .5x damage and a second foe .8x, weighted .4; swat ENDS the grip. Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow. (`telekinesis/KineticStyle`) |
| `style_vibe_counter` | 2 | 8 | 1 | 0 | 0 / 3.6 blocks | 2 / 2.37 | changed | 4+tier -> 1.5+.5*tier, from a tear behind the attacker. Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow. (`vibe/VibeStyle`) |
| `style_pyrokinesis_back_dodge` | 2 | 11 | 2 | 0 | 0 / 4.5 blocks | 2.2 / 2.65 | changed | flip 3+.6*tier -> 1+.3*tier; ignition 3 -> 1 s. The immediate special back-dodge attack; a successful evasion may additionally earn the counter reviewed separately. (`pyro/PyroCombat`) |
| `style_electrokinesis_back_dodge` | 2 | 11 | 2 | 0 | 0 / 4.5 blocks | 3.15 / 2.65 | within 30% | Flashback 3+.6*tier after a delayed public static burst. The immediate special back-dodge attack; a successful evasion may additionally earn the counter reviewed separately. (`electro/ElectroCombat`) |
| `style_hydrokinesis_back_dodge` | 2 | 11 | 2 | 0.5 | 0 / 4.5 blocks | 2 / 1.9 | changed | Geyser Vault 3+.6*tier -> 1.6 (times the Level's growth). The immediate special back-dodge attack; a successful evasion may additionally earn the counter reviewed separately. (`hydro/HydroCombat`) |
| `style_vibe_back_dodge` | 2 | 11 | 2 | 0 | 0 / 4 blocks | 3.15 / 2.71 | within 30% | Fold Back 3+.6*tier after its 12-tick warning. The immediate special back-dodge attack; a successful evasion may additionally earn the counter reviewed separately. (`vibe/VibeStyle`) |
| `style_aurora_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.8 / 1 | changed | jab .7+.1*tier, pulling the foe onto the next (`aurora/LodestoneStyle`) |
| `style_aurora_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.8 / 1 | changed | jab .7+.1*tier, pulling the foe onto the next (`aurora/LodestoneStyle`) |
| `style_aurora_flourish` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.5 / 2 | changed | kick 1.1+.2*tier; 1.5+.2*tier more on the wall it meets (conditional) (`aurora/LodestoneStyle`) |
| `style_aurora_low` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.1 / 1.39 | changed | sweep .8+.15*tier, off their feet (`aurora/LodestoneStyle`) |
| `style_aurora_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`aurora/LodestoneStyle`) |
| `style_aurora_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`aurora/LodestoneStyle`) |
| `style_aurora_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 2.6 / 2.12 | changed | ring 1, then a jab at 2x. Earned by a blow slipped; its price is the dodge's. (`aurora/LodestoneStyle`) |
| `style_sunborn_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.75 / 1 | changed | shot from the hip .65+.1*tier, 18 blocks (`sunborn/SunshotStyle`) |
| `style_sunborn_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.75 / 1 | changed | shot from the hip .65+.1*tier, 18 blocks (`sunborn/SunshotStyle`) |
| `style_sunborn_flourish` | 2 | 5 | 2 | 0 | 0 / 0 blocks | 1.6 / 1.79 | changed | both hands 1.2+.2*tier, through the first foe (`sunborn/SunshotStyle`) |
| `style_sunborn_low` | 2 | 5 | 2 | 0 | 0 / 0 blocks | 1.4 / 1.79 | changed | crescent kick 1+.2*tier, then a step out of reach (`sunborn/SunshotStyle`) |
| `style_sunborn_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`sunborn/SunshotStyle`) |
| `style_sunborn_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`sunborn/SunshotStyle`) |
| `style_sunborn_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 2.7 / 2.12 | changed | the afterimage's shot 1.2, then a shot at 2x. Earned by a blow slipped; its price is the dodge's. (`sunborn/SunshotStyle`) |
| `style_worldwalking_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.87 / 1 | changed | cut .75+.12*tier (`worldwalking/ShardStyle`) |
| `style_worldwalking_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.87 / 1 | changed | cut .75+.12*tier (`worldwalking/ShardStyle`) |
| `style_worldwalking_flourish` | 2 | 5 | 2 | 0 | 0 / 0 blocks | 1.5 / 1.79 | changed | the third cut 1.3+.2*tier, leaving a seam (`worldwalking/ShardStyle`) |
| `style_worldwalking_low` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.05 / 1.39 | changed | low turning cut .9+.15*tier (`worldwalking/ShardStyle`) |
| `style_worldwalking_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`worldwalking/ShardStyle`) |
| `style_worldwalking_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`worldwalking/ShardStyle`) |
| `style_worldwalking_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 2.64 / 2.12 | changed | the pieces cut on their way back .9, then a cut at 2x. Earned by a blow slipped; its price is the dodge's. (`worldwalking/ShardStyle`) |
| `style_redshift_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.87 / 1 | changed | palm or elbow in passing .75+.12*tier (`redshift/PassingStyle`) |
| `style_redshift_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.87 / 1 | changed | palm or elbow in passing .75+.12*tier (`redshift/PassingStyle`) |
| `style_redshift_flourish` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.5 / 2 | changed | shoulder 1.3+.2*tier, and two images after it at .6 (earned by running) (`redshift/PassingStyle`) |
| `style_redshift_low` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.05 / 1.39 | changed | low sweep .9+.15*tier, off their feet (`redshift/PassingStyle`) |
| `style_redshift_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`redshift/PassingStyle`) |
| `style_redshift_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`redshift/PassingStyle`) |
| `style_redshift_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 2.72 / 2.12 | changed | the image they hit runs through them for .98, then a palm at 2x. Earned by a blow slipped; its price is the dodge's. (`redshift/PassingStyle`) |
| `style_heavyweight_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.93 / 1 | changed | forearm .75+.12*tier, shoulder .85+.13*tier (15% more for each weight held) (`heavyweight/GrapplerStyle`) |
| `style_heavyweight_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.93 / 1 | changed | forearm .75+.12*tier, shoulder .85+.13*tier (15% more for each weight held) (`heavyweight/GrapplerStyle`) |
| `style_heavyweight_flourish` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.62 / 2 | changed | up, over and down 1.4+.22*tier, on their back (`heavyweight/GrapplerStyle`) |
| `style_heavyweight_low` | 2 | 5 | 2 | 0 | 0 / 0 blocks | 1.46 / 1.79 | changed | boot 1.3+.16*tier, shoved (`heavyweight/GrapplerStyle`) |
| `style_heavyweight_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`heavyweight/GrapplerStyle`) |
| `style_heavyweight_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`heavyweight/GrapplerStyle`) |
| `style_heavyweight_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 2.69 / 2.12 | changed | over backwards .8+.15*tier, then a strike at 2x. Earned by a blow slipped; its price is the dodge's. (`heavyweight/GrapplerStyle`) |
| `style_shade_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.87 / 1 | changed | blow .75+.12*tier (`shade/ShadowboxingStyle`) |
| `style_shade_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.87 / 1 | changed | blow .75+.12*tier (`shade/ShadowboxingStyle`) |
| `style_shade_flourish` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.62 / 2 | changed | their own shadow from behind, 1.4+.22*tier (`shade/ShadowboxingStyle`) |
| `style_shade_low` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.05 / 1.39 | changed | a cross at the shadow on the ground .9+.15*tier, off their feet (`shade/ShadowboxingStyle`) |
| `style_shade_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`shade/ShadowboxingStyle`) |
| `style_shade_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`shade/ShadowboxingStyle`) |
| `style_shade_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 2.74 / 2.12 | changed | a hand under the chin .95+.05 a Power Level, then a blow at 2x. Earned by a blow slipped; its price is the dodge's. (`shade/ShadowboxingStyle`) |
| `style_overgrowth_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.85 / 1 | changed | a cane .75+.1*tier, .6x to anyone beside (`overgrowth/WillowStyle`) |
| `style_overgrowth_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.85 / 1 | changed | a cane .75+.1*tier, .6x to anyone beside (`overgrowth/WillowStyle`) |
| `style_overgrowth_flourish` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 2.2 / 2 | changed | a root 1.2+.2*tier that throws them up, with a burr on (`overgrowth/WillowStyle`) |
| `style_overgrowth_low` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.55 / 1.39 | changed | a low turn .8+.15*tier, off their feet (`overgrowth/WillowStyle`) |
| `style_overgrowth_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`overgrowth/WillowStyle`) |
| `style_overgrowth_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`overgrowth/WillowStyle`) |
| `style_overgrowth_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 1.7 / 2.12 | changed | the bend comes out of the back: a cane at 2x that throws. Earned by a blow slipped; its price is the dodge's. (`overgrowth/WillowStyle`) |
| `style_entropy_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.83 / 1 | changed | open hand .7+.1*tier (heel) or .75+.12*tier (back of it) (`entropy/OpenHandStyle`) |
| `style_entropy_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.83 / 1 | changed | open hand .7+.1*tier (heel) or .75+.12*tier (back of it) (`entropy/OpenHandStyle`) |
| `style_entropy_flourish` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.4 / 2 | changed | both palms 1.2+.2*tier, and a free print (`entropy/OpenHandStyle`) |
| `style_entropy_low` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.4 / 2 | changed | palm to the knee 1.2+.2*tier, and old legs get older (`entropy/OpenHandStyle`) |
| `style_entropy_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`entropy/OpenHandStyle`) |
| `style_entropy_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`entropy/OpenHandStyle`) |
| `style_entropy_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 2.66 / 2.12 | changed | a hand down the arm that swung (what it holds breaks on its next blow), then a palm at 1.8x. Earned by a blow slipped; its price is the dodge's. (`entropy/OpenHandStyle`) |
| `style_duplication_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.86 / 1 | changed | jab .75+.11*tier, and the next one's hook .8+.13*tier (each of them in reach adds half again) (`duplication/TagStyle`) |
| `style_duplication_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.86 / 1 | changed | jab .75+.11*tier, and the next one's hook .8+.13*tier (each of them in reach adds half again) (`duplication/TagStyle`) |
| `style_duplication_flourish` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.6 / 2 | changed | over its bent back with a heel 1.35+.24*tier (`duplication/TagStyle`) |
| `style_duplication_low` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.4 / 2 | changed | both go low 1.2+.2*tier, off its feet (`duplication/TagStyle`) |
| `style_duplication_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`duplication/TagStyle`) |
| `style_duplication_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`duplication/TagStyle`) |
| `style_duplication_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 2.65 / 2.12 | changed | both sides of them shut with it in between .9+.05 a Power Level, then a jab at 1.8x. Earned by a blow slipped; its price is the dodge's. (`duplication/TagStyle`) |
| `style_mirage_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.87 / 1 | changed | a blow from the side they aren't watching .75+.12*tier (first) or .8+.13*tier (second) (`mirage/MisdirectionStyle`) |
| `style_mirage_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.87 / 1 | changed | a blow from the side they aren't watching .75+.12*tier (first) or .8+.13*tier (second) (`mirage/MisdirectionStyle`) |
| `style_mirage_flourish` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.62 / 2 | changed | a hammer that isn't there, 1.4+.22*tier to whoever is under it (`mirage/MisdirectionStyle`) |
| `style_mirage_low` | 2 | 5 | 3 | 0 | 0 / 0 blocks | 1.05 / 1.39 | changed | their feet from under them .9+.15*tier (`mirage/MisdirectionStyle`) |
| `style_mirage_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`mirage/MisdirectionStyle`) |
| `style_mirage_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`mirage/MisdirectionStyle`) |
| `style_mirage_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 2.74 / 2.12 | changed | just in reach .95+.05 a Power Level, then a blow at 2x. Earned by a blow slipped; its price is the dodge's. (`mirage/MisdirectionStyle`) |
| `style_time_manipulation_lead` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.85 / 1 | changed | two fingers or a palm .75+.1*tier; takes its second (`time/TimeCombat`) |
| `style_time_manipulation_rear` | 1 | 2 | 1 | 0 | 0 / 0 blocks | 0.85 / 1 | changed | two fingers or a palm .75+.1*tier; takes its second (`time/TimeCombat`) |
| `style_time_manipulation_flourish` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.45 / 2 | changed | a snap of the fingers 1.25+.2*tier, and every second held ends at once (`time/TimeCombat`) |
| `style_time_manipulation_low` | 2 | 5 | 1 | 0 | 1 / 0 blocks | 1.4 / 2 | changed | two fingers behind the knee 1.2+.2*tier, off its feet (`time/TimeCombat`) |
| `style_time_manipulation_dodge` | 2 | 8 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`time/TimeCombat`) |
| `style_time_manipulation_back_dodge` | 2 | 11 | 1 | 0 | 0 / 0 blocks | — | utility / conditional | 0: moves only (`time/TimeCombat`) |
| `style_time_manipulation_counter` | 2 | 8 | 1 | 0 | 0 / 5 blocks | 2.35 / 2.12 | changed | Not There: the blow it threw, turned round on the next strike: 1.5 at least, and its own damage, 8 at most, if it hits harder than that. Earned by a blow slipped; its price is the dodge's. (`time/TimeCombat`) |

## End portal offerings

Power Level 16 or higher; begin with at least 95% stamina. One offering drains the entire remaining bar over 8 seconds, without rank, cost-scale or Supercharge discounts.
It takes 4 offerings, each from a different player on a side of the frame of their own, and one of them has to have Space-Time; an admin can ask for fewer. A completed offering lasts 120 seconds, so they needn't all be given at once. Held recovery is stopped only while channeling.
See [the End portal](end-portal.md). These world-ritual values also generate `end_portal_ritual.json`.

## End battle grounding

An altar overload takes 3 seconds of one person's channeling at 8 stamina per second. Partners share the charge and pay for their own held time. Recovery pauses while channeling; release, movement, damage or suppression ends the channel. These values generate `end_battle_ritual.json`; see [The Living Seal](the-living-seal.md).

## The way back's hold

After the stab the Space-Time owner holds the moment still, and fights in Sylar's second fight like anyone else (powers cost stamina from the same bar). On their feet the hold drains a full bar in 36 seconds at any Power Level. Down on one knee, anywhere, it refills an empty bar in 30 seconds instead; they kneel by themselves after 1 second standing still on the ground. Ordinary recovery stops while time is held, and past an empty bar on their feet the body over-exerts as any held power does; when it gives out, time runs and everyone goes home.
Touching your own past self takes 20% of the bar at once. The grip slips each time the bar falls past another 20%, and on each touch; each slip brings the frozen dust 1 block nearer, 5 at most. These values generate `way_back_hold.json`; see [the plan](time-travel-plan.md), "The holder".

In Sylar's second fight every stagger and crash he suffers gives the holder back 8% of the bar; his Reach for the Holder, if nobody cuts it, takes 20% at once and slips the grip; and while he is on the avenue within 24 blocks of the holder, a standing holder's bar drains 1.5 times as fast. See [the fight](time-travel-plan.md), "The fight as designed for step 5".

