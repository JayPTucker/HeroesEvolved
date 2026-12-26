"""
The stamina balance model for every power.

    py -3 tools/balance.py              # write power_balance.json, skill_trees.json and docs/stamina-balance.md
    py -3 tools/balance.py --check      # only report; exit 1 if the files are out of date

It reads every action's own cost and cooldown, as the code computes them, from the dump the game test
BalanceDumpGameTests writes (build/rewind-gametest-world/build/balance/actions.json; run the game tests once to make
it). The table stores both the balanced value and that base, and PowerBalance scales anything else the code computes
(another tier, another mode, a server's config) in proportion.

THE RULES (docs/stamina-balance.md has the reasoning)

Stamina pays for effect:
    2 per point of damage to one target, at the tier the move unlocks
      (a damage-over-time point counts 0.6, a multi-hit flurry 0.85, a telegraphed or dodgeable hit 0.75)
    +40% of that for each extra target the move usually catches (up to four)
    3 per second of hard control (a hold, a root, a lift, a fear), with the same +40% per target
    0.35 per block a move carries you, plus 2
    utility (information, building, portals, shields) priced by judgement, in the same units
    +15 for a tier-5 ultimate
and each key has a band, so a key never costs more or less than its place in the kit:
    slot 1 (basic)   6-16      slot 2   10-26      slot 3   14-34      slot 4   16-40      slot 5   55-95
When the formula leaves the band, the cost is clamped and the move's damage is the thing that changes
(DAMAGE_CHANGES below lists every one).

Cooldown follows cost by role, in seconds per point of stamina:
    basic 0.08 (min 0.5 s)   quick 0.15   skill 0.3   heavy 0.45   ultimate 0.75
Held powers (toggles, flights, beams, a stopped world) have a per-second drain instead of a long cooldown.

Unlock tiers: one new key at each stage, Power Level 1, 3, 6, 10, 15 (tiers 1-5). A kit whose first key is a toggle
(Flight, Superspeed, Fade, Shift...) opens its second key at Level 1 too, so the first level has something to use.

Skill-tree actives keep their designed order and are pulled into the same bands (normalize_skills below). Every class
ability is a Super (an Ultimate on its own key): no stamina, no cooldown and no skill points. It waits on its class's
meter instead (combat/SuperMeter), and the damage review prices it by what a full meter is worth (SUPER_WORTH).

The power ladder: core abilities < skills < the Signature < the Super. ladder() fails the run if any power's Offense
Super deals less than its Signature or any of its skills.
"""

import json
import math
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
# BalanceDumpGameTests writes this in whichever game-test world ran it: the full suite's, or tools/test.py's. The newer wins.
DUMPS = [ROOT / "build/rewind-gametest-world/build/balance/actions.json",
         ROOT / "build/test-run-world/build/balance/actions.json"]
DUMP = max(DUMPS, key=lambda p: p.stat().st_mtime if p.exists() else 0)
TABLE = ROOT / "src/main/resources/data/heroesevolved/power_balance.json"
TREES = ROOT / "src/main/resources/data/heroesevolved/skill_trees.json"
LANG = ROOT / "src/main/resources/assets/heroesevolved/lang/en_us.json"
DOC = ROOT / "docs/stamina-balance.md"
PORTAL_TUNING = ROOT / "src/main/resources/data/heroesevolved/end_portal_ritual.json"
END_BATTLE_TUNING = ROOT / "src/main/resources/data/heroesevolved/end_battle_ritual.json"
END_BATTLE = dict(channel_ticks=60, drain_per_second=8)
WAY_BACK_HOLD_TUNING = ROOT / "src/main/resources/data/heroesevolved/way_back_hold.json"
# The way back's hold (docs/time-travel-plan.md, "The holder"): a share of the holder's own bar, so a full bar holds the
# same time at any Power Level. Recovery stops while time is held. The grip slips each time the bar falls past another
# share, and on each touch of a past self; each slip brings the frozen blast's dust that many blocks nearer.
# In Sylar's second fight (step 5): every stagger and crash gives back stagger_refund of the bar; his line landing on
# the holder takes wrench_share at once; on the avenue within pressed_reach blocks of them, the hold drains
# pressed_multiplier times as fast.
# December 2026 (the user): the holder fights too. On their feet the hold drains a full bar in standing_seconds; down
# on one knee, anywhere, it refills an empty bar in recover_seconds instead (it used to drain kneeling too, so the bar
# only ever fell and the holder ended over-exerted: weak, and unable to heal or eat it back).
WAY_BACK_HOLD = dict(standing_seconds=36, recover_seconds=30, kneel_after_ticks=20, kneel_reach=10,
                     touch_share=0.2, slip_every=0.2, creep_per_slip=1.0, creep_max=5.0, lost_ticks=40,
                     stagger_refund=0.08, wrench_share=0.2, pressed_multiplier=1.5, pressed_reach=24)
# A world ritual pays an exact bar, rather than an action discounted by rank or Supercharge.
# One offering from each of four players, each on a side of the frame of their own; the first is remembered while the rest come.
END_PORTAL = dict(minimum_power_level=16, offerings=4, channel_ticks=160, memory_ticks=2400,
                  opening_ticks=40, starting_stamina_fraction=0.95)
# What each core action cost before this model (November 2026), for the doc's "Was" column. Frozen: never regenerated.
BEFORE = json.loads((ROOT / "tools/balance-before.json").read_text(encoding="utf-8"))

BANDS = {1: (6, 16), 2: (10, 26), 3: (14, 34), 4: (16, 40), 5: (55, 95)}
ROLE_CD = {"basic": 0.08, "quick": 0.15, "skill": 0.3, "heavy": 0.45, "ultimate": 0.75}
SLOT = {"PRIMARY": 1, "SECONDARY": 2, "TERTIARY": 3, "QUATERNARY": 4, "QUINARY": 5}


def value(dmg=0.0, n=1, ctrl=0.0, blocks=0.0, util=0.0, ult=False):
    spread = 1 + 0.4 * min(max(n, 1) - 1, 4)
    v = 2.0 * dmg * spread + 3.0 * ctrl * spread + util
    if blocks:
        v += 0.35 * blocks + 2
    if ult:
        v += 15
    return v


# Each core action: unlock tier, role, the effect it pays for (at its unlock tier) and what it does.
# "fixed" sets the stamina outright (a toggle, a resource-spending move, a once-in-a-while power); "cd" sets the
# cooldown in seconds outright; "drain" is stamina per second while held; "per_block" is stamina per block moved.
A = {}


def act(action, power, tier, role, note, fixed=None, cd=None, drain=None, per_block=None, passthrough=False, copy=None,
        **effect):
    """{@code copy}: a passthrough row's (energy, cooldown) factors on the borrowed move; Mimicry's copy tax by default."""
    A[action] = dict(power=power, tier=tier, role=role, note=note, fixed=fixed, cd=cd, drain=drain,
                     per_block=per_block, passthrough=passthrough, copy=copy, effect=effect)


# --- Telepathy
act("telepathy_read_mind", "telepathy", 1, "basic", "held read; builds Focus; 2 a second while held (up to 6 s)", util=8, drain=2)
act("telepathy_suggestion", "telepathy", 2, "heavy", "a 5 s command on one mind", ctrl=5, util=6)
act("telepathy_mind_link", "telepathy", 3, "skill", "links willing minds (no damage)", util=18)
act("telepathy_puppet", "telepathy", 4, "ultimate", "a short windup, then held for as long as it is paid for: 6 a second at Level 10, "
    "falling evenly to 3 at Level 20 (recovery stops; no Strain); a mob's tricks are its own small blows, and your own body "
    "stands defenceless meanwhile (Trello, December 2026: was 40 for a fixed hold under Strain)", ctrl=2, util=10, drain=6)
act("telepathy_nightmare", "telepathy", 5, "ultimate", "5 s of fear on everyone linked", ctrl=5, n=4, util=15, ult=True)
# --- Superspeed
act("speed_accelerate", "superspeed", 1, "basic", "toggle; 3 a second while running (6 in Redline)", fixed=0, cd=0)
act("speed_blitz", "superspeed", 1, "quick", "four blows of 2.5 after a 22-block rush (a gap-closer: half its distance counts)",
    dmg=10 * .85, blocks=11, cd=2.5)
act("speed_snatch", "superspeed", 2, "skill", "takes items, shots and a weapon", util=16)
act("speed_cyclone", "superspeed", 3, "heavy", "3 s of wind: 1.2 + 0.3/tier every half second, lift, no air; "
    "4/s throughout the owned vortex, including its first ticks and anchored storm; Wind Arms on the same key also drains 4/s",
    dmg=(1.2 + .3 * 3) * 6 * .6, n=3, ctrl=2, drain=4)
act("speed_lightspeed", "superspeed", 5, "ultimate", "8 + tier + Momentum/5 to everything on a 48-block line",
    dmg=15, n=3, blocks=48, ult=True)
# --- Regeneration
act("regeneration_rapid_mending", "regeneration", 1, "heavy", "spends Regrowth on an instant heal (Regrowth limits it)", util=22, cd=15)
act("regeneration_blood_gift", "regeneration", 2, "skill", "heals a friend; held, a stream", util=16)
act("regeneration_indestructible", "regeneration", 3, "heavy", "10 s: no knockback, dulled pain, hard punches", util=32)
act("regeneration_healing_aura", "regeneration", 4, "heavy", "10 s: friends heal with you; you share their wounds", util=34)
act("regeneration_second_life", "regeneration", 5, "ultimate", "a friend heals fully and cheats death once (also 50 Regrowth)",
    fixed=55, cd=90)
# --- Flight
act("flight_toggle", "flight", 1, "basic", "toggle; 4 a second flying forward, 1.5 hovering (Trello, November 2026: was 9 and 4); cruise's own strikes (the boom's shockwave, ram, dive strike, wingtip vortices; December 2026) are paid in speed and Momentum, not stamina", fixed=0, cd=0, drain=4)
act("flight_launch", "flight", 1, "quick", "Skyburst: a dash of up to 20 blocks; driven into the ground, a 1-5 blast (unpriced: it ends the dash); "
    "its wait counts from the dash's end", blocks=20, util=3, cd=2)
act("flight_dive_bomb", "flight", 2, "skill", "6 + tier + Momentum on landing, a pressure wave of 4.9 to 9.5 blocks", dmg=8, n=3)
act("flight_skyward_grab", "flight", 3, "skill", "a foe is carried 48 blocks up, spun and thrown (a fall most mobs die of; priced at 10, since water, slow fallers and big mobs live and it takes 2 s); a friend is carried", ctrl=3, dmg=10, util=2)
act("flight_cyclone", "flight", 5, "ultimate", "Tempest: lifts and bursts everything round its eye; 12/s while the storm runs", dmg=8, n=4, ctrl=3, ult=True, drain=12)
# --- Electrokinesis
# Made again on the new powers' kit in December 2026 (docs/electrokinesis.md): a strike is about two thirds of what it was and
# joins its foe to one line; Dead Short then strikes everything on it, 1.2 x (2 + the turns on the line) each. The strikes
# are paid for here and with a rung, so the closing itself is cheap.
act("electro_chain_lightning", "electrokinesis", 1, "basic", "a bolt of 3.6 and a turn on the line. Also a rung; held, Live Current (15 a second)", dmg=4, cd=.7, drain=15)
act("electro_ball_lightning", "electrokinesis", 1, "quick", "a drifting knot: 2.4 to each foe it passes, and each is on the line. Also a rung for each", fixed=12, cd=3)
act("electro_storm_surge", "electrokinesis", 2, "quick", "Dead Short: the line closes, 1.2 x (2 + its turns) to everyone on it (its price is the strikes that laid it); held, 6 a second", fixed=12, cd=3, drain=6)
act("electro_ride_the_lightning", "electrokinesis", 3, "skill", "along the line, 2.5 to what is passed; held, nothing can touch you (10 a second)", fixed=18, cd=5, drain=10)
act("electro_thunderstrike", "electrokinesis", 4, "heavy", "7.2 where it was called, and the line closes half as hard again; held, one strike a second (5 a second)", fixed=30, cd=8, drain=5)
# --- Vibe
# Made again on the new powers' kit in December 2026 (docs/vibe.md): every blow asks the foe's beat. In time it lands a quarter
# harder and counts; three open it, and an open foe takes half as much again. The prices are for blows out of time.
act("vibe_blast", "vibe", 1, "basic", "one ring, 4 + tier; held, 1.2 + 0.35/tier every 6 ticks while it drains", dmg=5, cd=.6, drain=9)
act("vibe_breach", "vibe", 1, "skill", "two-way portals; quick ones under your feet, ahead of you or under a blow", util=20, cd=6)
act("vibe_read", "vibe", 2, "skill", "replays a scene's fights; held, every beat within 32 blocks (5 a second)", util=12, drain=5)
act("vibe_breach_guard", "vibe", 3, "skill", "a round door that swallows shots and gives them back; held, as wide as a doorway (6 a second)", util=22, drain=6)
act("vibe_frequency_lock", "vibe", 4, "heavy", "Rift Fall: everyone in the ring drops out of a sky breach, 6 + 2/tier. Warned for a second, so they can walk out of it", fixed=42, cd=17)
# --- Matter Assembly
act("matter_assembly_barricade", "matter_assembly", 1, "basic", "a 3x2 crystal panel, floor or mirror (6 Matter)", util=8, cd=1.5)
act("matter_assembly_shard_lance", "matter_assembly", 1, "basic", "a shard up to 64 blocks; ricochets twice off your own matter", dmg=6)
act("matter_assembly_causeway", "matter_assembly", 2, "skill", "8 s of walking on air", util=20)
act("matter_assembly_cage", "matter_assembly", 3, "skill", "a Launch Pad for 20 s: throws friends, launches foes (4 Matter)", ctrl=3, util=10)
act("matter_assembly_cathedral", "matter_assembly", 5, "ultimate", "three turrets for 20 s", util=55, ult=True)
# --- Invisibility
act("invisibility_fade", "invisibility", 1, "basic", "toggle; 2 a second walking, 1 crouched or still, 4 sprinting, +1 per friend", fixed=6, cd=.5, drain=2)
act("invisibility_silent_step", "invisibility", 1, "quick", "Lens Shield: 3 s, 70% off frontal harm, stops shots", util=14)
act("invisibility_unseen_strike", "invisibility", 2, "quick", "Force Bridge: a 12-block span", util=14)
act("invisibility_shroud", "invisibility", 3, "heavy", "Bubble: 5 s hold, then a crush (6 + 2/tier)", ctrl=5, dmg=6, util=2)
act("invisibility_ghost_protocol", "invisibility", 5, "ultimate", "Force Nova: heavy damage and a throw in 12 blocks", dmg=14, n=4, ult=True)
# --- Telekinesis
act("telekinesis_push", "telekinesis", 1, "basic", "Shove: a palm along the cone (2 + tier/4)", dmg=2.25, ctrl=1)
act("telekinesis_grip", "telekinesis", 2, "skill",
    "hold (swing it through foes), then a throw; a meteor held pays this table drain times MeteorGeometry.gripCost: a falling star 3 a second, "
    "a great meteor 2.4 to 6 by the rock left (December 2026)", ctrl=4, dmg=6, drain=6)
act("telekinesis_bullet_stop", "telekinesis", 3, "heavy", "catches every shot, then turns them", util=22)
act("telekinesis_disarm", "telekinesis", 4, "skill", "plucks a weapon away; a free second press flings it back", util=16)
act("telekinesis_storm", "telekinesis", 5, "ultimate", "lifts and slams everyone round you", dmg=10, n=4, ctrl=3, ult=True)
# --- Hydrokinesis
# Made again on the new powers' kit in December 2026 (docs/hydrokinesis.md): one body of water that is always somewhere. A send costs
# what it does; the call home is where most of the hits are, so it costs as a skill that goes through two. A dog of it hits a third softer.
act("hydro_water_whip", "hydrokinesis", 1, "basic", "5 where it cracks, and there it lies; held, it drags them back", dmg=5)
act("hydro_wave_rider", "hydrokinesis", 1, "skill", "Call the Tide: 5.5 to everyone between it and you, once each; sprinting, it is ridden (pays as it goes)", dmg=5.5, n=2)
act("hydro_crashing_wave", "hydrokinesis", 2, "skill", "6 to what it carries, 16 blocks; held, up to 10.2; sneaking, a wall that eats shots", dmg=6, n=3)
act("hydro_octopus_form", "hydrokinesis", 3, "heavy", "5 s of eight arms wherever it lies, or 10 s worn: shots eaten, a third off blows", util=30)
act("hydro_maelstrom", "hydrokinesis", 4, "ultimate", "a whirl that pulls in and ends (9), or a waterspout that drags and drowns; 12/s while the spout runs", dmg=10, n=4, ctrl=3, ult=True, drain=12)
# --- Power Amplification
act("amp_supercharge", "power_amplification", 1, "skill", "15 s Surge on an ally (+25% harm, -25% cost and cooldowns); held, an Overcharge (50 Charge)",
    util=14)
act("amp_red_lightning", "power_amplification", 1, "basic", "a bolt of 4 + tier (more with Charge), or a beam through a line",
    dmg=5.5)
act("amp_shock_therapy", "power_amplification", 2, "quick", "clears mind control, stuns and slows; stands a downed friend up", util=12)
act("amp_jumpstart", "power_amplification", 3, "quick", "doors, levers, furnaces x4 for 30 s, batteries, a mount x2", util=14)
act("amp_thousand_times", "power_amplification", 5, "ultimate", "every ally within 10 blocks overcharged, no backlash",
    util=45, ult=True)
# --- Shapeshifting
act("shapeshift_morph", "shapeshifting", 1, "basic", "a form pays its own size cost and drain", fixed=0, cd=1)
act("shapeshift_instinct", "shapeshifting", 2, "basic", "each form's move pays its own cost", fixed=0, cd=.3)
act("shapeshift_decoy", "shapeshifting", 3, "skill", "a shell that draws the hunt for 6 s", util=16)
act("shapeshift_reflection", "shapeshifting", 4, "skill", "become your attacker; its kind forget you", util=18, ctrl=1)
act("shapeshift_nightmare", "shapeshifting", 5, "ultimate", "5 s of fear in 12 blocks", ctrl=5, n=4, ult=True)
# --- Pyrokinesis
# Made again on the new powers' kit in December 2026 (docs/pyrokinesis.md): fire is lit, starved (it goes dark, and stops
# burning) and opened. A burst is 5 + .6 for each second that was put out (half as much again once it is blue) and 60% of it to
# whoever is by. The spear and the puff that light and open are where it is paid for, so breathing in costs as they do.
act("pyro_flare", "pyrokinesis", 1, "basic", "a spear of 4 that sets one foe alight; drawn out, up to 8 through three. Sneaking, a fire snatched and thrown back", dmg=4 + 4 * .6 + 1.6)
act("pyro_flame_palm", "pyrokinesis", 1, "quick", "a puff that opens what is dark (its price is most of a burst); held, the cone, 1.4 four times a second (12 a second); sneaking, the long breath in", fixed=9, cd=2, drain=12)
act("pyro_ring_of_fire", "pyrokinesis", 2, "heavy", "a ring that lights whoever it lands round (3) and stands 5.5 s; sneaking, all in it go dark", dmg=3 + 5 * .6, n=3, ctrl=1)
act("pyro_backdraft", "pyrokinesis", 3, "quick", "Flame Flight toggle; 6-10 a second", fixed=12, cd=4)
act("pyro_inferno", "pyrokinesis", 4, "ultimate", "Sunfall: 11 where it is dropped, up to 18 once it has drunk what burns; sneaking, the black sun", dmg=14 * .75, n=4, ult=True)
# --- Cryokinesis
act("cryo_frost_bolt", "cryokinesis", 1, "basic", "held stream; pulses pay as they go", fixed=8, cd=1)
act("cryo_flash_freeze", "cryokinesis", 2, "skill", "an ice wall or ramp", util=18)
act("cryo_ice_wall", "cryokinesis", 3, "quick", "Glacier Ride: held; 4-8 a second, 6 a leap, 2 a point of ram damage (2-5)", fixed=12, cd=4)
act("cryo_glacial_spikes", "cryokinesis", 4, "heavy", "Crystal Prison: a hold, then a shatter (5 + tier)", ctrl=3, dmg=9)
act("cryo_blizzard", "cryokinesis", 5, "ultimate", "Whiteout", dmg=10, n=4, ctrl=3, ult=True)
# --- Empathic Mimicry: an Echo pays the copied move's balanced cost (MimicryService), so the table passes it through,
# times the copy tax. December 2026: with the tree's old blanket nodes a full Echo build paid about 0.6 of what the
# power's owner pays, hit harder and, overcharged, recovered in about half the time. Now an Echo costs COPY_ENERGY times
# the owner's price (Peter's Burden, or Kindred Echo near whoever it came from, lifts the tax, so never less than the
# owner pays) and waits COPY_COOLDOWN times the owner's cooldown (an overcharged Echo with Twin Echo waits the owner's).
COPY_ENERGY, COPY_COOLDOWN = 1.2, 1.5
# Switching sets on the memory wheel (or a tap of B): a little stamina, half with Light Heart. Not a move, so it never
# pauses recovery (MimicryService.choose drains it).
MIMIC_SWITCH = 5
ECHO_NOTE = (f"the copied move's own cost x{COPY_ENERGY:g} (x1 with Peter's Burden, or within reach of whoever it came "
             f"from with Kindred Echo), and its cooldown x{COPY_COOLDOWN:g} (x1 overcharged with Twin Echo)")
for i in range(1, 6):
    act(f"mimicry_echo_{i}", "empathic_mimicry", i, "basic", ECHO_NOTE, passthrough=True)
# --- Power Absorption (December 2026). Absorb: a tap with nobody in reach senses every power near (the
# press's cost); held on someone, a 3 s draw paid by the second takes their power; Shift lets it go (free). A taken move
# is the whole power, not a copy: it pays exactly what its owner pays and waits as long.
act("power_absorption_absorb", "power_absorption", 1, "skill",
    "a tap senses every power within 48 blocks; held on someone with a power, a 3 s draw (6 a second) takes it; "
    "Shift lets it go (free); 30 s before another can be taken", fixed=10, cd=2, drain=6)
for i in range(1, 5):
    act(f"power_absorption_taken_{i}", "power_absorption", 1, "basic",
        "the held power's own move: its owner's cost and cooldown, at your own level", passthrough=True, copy=(1, 1))
# --- Induced Radioactivity
act("radiation_radiant_touch", "radiation", 1, "basic", "a cone of 3 + tier to up to six", dmg=4, n=3)
act("radiation_pulse", "radiation", 2, "skill", "Fission Leap: a blast and a launch; the slam is free", dmg=6, n=2, blocks=8)
act("radiation_emp", "radiation", 3, "heavy", "kills machines for 10 s, shoves, reveals, vents Core", util=20)
act("radiation_meltdown_beam", "radiation", 4, "skill", "a held beam that spends Core; 12 a second while held (up to 5 s)", fixed=18, cd=6, drain=12)
act("radiation_exploding_man", "radiation", 5, "ultimate", "Critical Mass: a 24-block nuclear blast after 25 s", fixed=120, cd=300)
# --- Geokinesis (earthbending)
act("phasing_shift", "phasing", 1, "basic", "Earth Stamp: 2 x Root to foes within 3.5 blocks, a shove and a second's slow, and Root "
    "filled at once; every 4 s (Trello, December 2026: Horse Stance, a held toggle, was removed). Shift: Seismic Stomp",
    dmg=2, n=2, ctrl=1, cd=4)
act("phasing_reach", "phasing", 1, "quick", "Rock Strike: lift a stone (6 + tier) or hold for a boulder; the punch is free",
    dmg=7 * .85, util=2)
act("phasing_embed", "phasing", 2, "skill", "Earth Shackle: a 3 + tier s hold, 50% more taken; Crush (4 + tier) is free",
    ctrl=5, util=4)
act("phasing_sink", "phasing", 3, "quick", "Pillar (4 + tier and a throw, or a lift for you) or a wall that stops shots and "
    "shoves (5 + tier)", dmg=7 * .75, util=10)
act("phasing_hollow", "phasing", 5, "ultimate", "Rising Mountain: a telegraphed lift and slam, 8 + 2/tier to all on it",
    dmg=18 * .75, n=3, ctrl=3, ult=True)
# --- Space-Time Manipulation
# Made again on the new powers' kit in December 2026 (docs/space-time-manipulation.md): touching a foe takes the next second of its
# life, and a second pays for one of stopped time, or makes up 10 stamina. Each key has six presses, all at its own price unless the row says so.
act("time_blink", "time_manipulation", 1, "quick", "Fold Space: 4 to start, 0.3 for every block folded; 3 s cooldown at Levels 1-2, 2 s, 1 s, 0.5 s, then 0.25 s from Level 15. Behind a foe, it takes its second", fixed=4, cd=3, per_block=0.3)
act("time_slow", "time_manipulation", 1, "skill", "Between Seconds: held at Slow, Slower or Slowest for 3, 4 or 5 a second "
    "(the drain here is the Slowest's; recovery stops); Shift + press from Level 6 is Freeze, the time_stop row (Trello #271)",
    fixed=10, cd=2, drain=5)
act("time_stop", "time_manipulation", 3, "heavy", "Freeze, Shift + Between Seconds: held, 12/10/8 a second by "
    "tier (recovery stops); always takes one companion touching you", fixed=20, cd=10, drain=12)
act("time_trade_places", "time_manipulation", 3, "quick", "Trade Places: swap places with a creature or player you see within "
    "32 blocks; a foe arrives without its second and has to find you again", fixed=14, cd=6)
act("time_rewind", "time_manipulation", 2, "ultimate", "Rewrite the Moment: most of a tank and a long recovery for the tap's 15 s; "
    "held, the dial winds 5 to 30 s and both scale by 0.6 + 0.4 x seconds/15 (73% at 5 s, 140% at 30 s; Trello #200)",
    fixed=120, cd=240)
act("time_rewind_self", "time_manipulation", 2, "heavy", "Rewrite the Moment, only a part of it: the fall, the road, you (5 s), or them (4 s)",
    fixed=26, cd=20)
act("time_second_self", "time_manipulation", 4, "ultimate", "The Other You: a second body for half a minute (a minute from Level 15) that "
    "fights, mines and takes your place (swaps and orders are free; Trello #200, replacing Walk the Past)", fixed=70, cd=120)
# --- Sonic Resonance
act("sonic_cry", "sonic_resonance", 1, "basic", "tap: 4 + 1.2/tier in a narrow cone; held: 12 a second", dmg=5.2, n=1.5)
act("sonic_note", "sonic_resonance", 2, "skill", "a lure that plays 8 s", util=14)
act("sonic_wall", "sonic_resonance", 3, "heavy", "5 s that turns shots back", util=22)
act("sonic_vault", "sonic_resonance", 4, "quick", "a leap and a safe landing", blocks=12, util=8)
act("sonic_crescendo", "sonic_resonance", 5, "ultimate", "a charged cone, 6 + 10 x charge + tier, after up to 3 s of build", dmg=16 * .75, n=4, ult=True)
# --- Quake
act("quake_shockwave", "quake", 1, "basic", "3 + 1.5/tier, a throw, shots shaken to dust", dmg=4.5, ctrl=.7, util=2)
act("quake_resonate", "quake", 2, "skill", "3 s of shaking (1.5 + tier/2 a pulse), a stagger", dmg=15 * .6, ctrl=2)
act("quake_fault_line", "quake", 3, "skill", "a racing crack: (4 + tier) and a launch", dmg=7, n=3, ctrl=.5)
act("quake_blast", "quake", 4, "basic", "held beam; it drains per second", fixed=10, cd=0)
act("quake_earthquake", "quake", 5, "ultimate", "seconds of shaking, then an aftershock", dmg=12, n=4, ctrl=2, ult=True)
# --- Aurora (2.0, December 2026). The new-world powers grow by newpower/NewPowers.grown (x1 at Level 1 to x2 at 30)
# instead of a "+ tier" in each move, so every number here and in the reviews is the base, before that growth; and most
# moves also spend the power's own reserve (Lodes, Daylight), which is why none is priced at the top of its band.
act("aurora_pull", "aurora", 1, "quick", "yanks a foe about 10 blocks: 1.6, or 3 in iron; held, a reel (4 a second)", dmg=2.2, blocks=12, cd=1.2, drain=4)
act("aurora_ribbons", "aurora", 1, "skill", "a whip of 2 that binds the legs about 2 s; held, hung up (5 a second)", dmg=2, ctrl=2, drain=5)
act("aurora_volley", "aurora", 2, "quick", "three Lodes that go out and come home; held, a grinding ring (5 a second)", dmg=6 * .85, cd=1.25, drain=5)
act("aurora_repulse", "aurora", 3, "quick", "a ring that throws foes and turns shots; held, a bigger one", dmg=2.2, n=3, ctrl=.5, util=4, cd=3.5)
act("aurora_field", "aurora", 4, "quick", "a quick field in front; held, a dome over friends (5 a second)", fixed=12, cd=2.5, drain=5)
# --- Sunborn (2.0, December 2026)
act("sunborn_sunshot", "sunborn", 1, "basic", "a shot of 4 a foe can step out of; also spends Daylight", dmg=4 * .75, cd=.5)
act("sunborn_burning_glass", "sunborn", 1, "quick", "a short beam of about 4; held, it burns on (4 a second and Daylight)", dmg=4, cd=1.25, drain=4)
act("sunborn_flash", "sunborn", 2, "heavy", "blinds a cone: foes can still move and swing, so it counts as a third of its 3 s", ctrl=1, n=3, util=7, cd=5)
act("sunborn_sunspot", "sunborn", 3, "heavy", "a telegraphed column on a fixed spot; held, steered (4 a second and Daylight)", dmg=6, n=3, cd=4.5, drain=4, fixed=18)
act("sunborn_prism", "sunborn", 4, "quick", "splits the next three shots; each shot is paid for by itself", fixed=12, cd=4)
# --- Worldwalking (2.0, December 2026). It has no reserve to spend: a shard sent out is missing from the blade until it
# comes home, and one sent out again too soon cracks. That is the other half of every price here.
act("worldwalking_drawing_cut", "worldwalking", 1, "basic", "a cut of 5 that leaves a seam; held, a shard thrown up to 24 blocks", dmg=5 * .9, cd=.6)
act("worldwalking_step_aside", "worldwalking", 1, "quick", "up to 4 blocks in pieces, or out of a seam up to 48 off; held, 5 s in the old land", fixed=8, cd=.8)
act("worldwalking_sheathe", "worldwalking", 2, "quick", "3.8 through whoever a shard passes or a seam shuts on; mends cracks. Fixed: calling the shards home is half of every other move", fixed=11, cd=1.2)
act("worldwalking_exile", "worldwalking", 3, "heavy", "a foe out of the fight for 4 s, then 2.5 as it is thrown out; held, up to 8 s (4.4 a second)", dmg=2.5, ctrl=3, cd=3.5, drain=4.4)
act("worldwalking_borrowed_ground", "worldwalking", 4, "quick", "a wall, bridge, platform or ramp for 20 s; a boulder of 9 where it lands", fixed=16, cd=4.5)
# --- Redshift (2.0, December 2026). The run is what pays for its blows: 3 a second flat out (HELD, below), and an image of late
# light every few blocks. An arrival is 1.5 for each image that goes through somebody, so a stop's price is only the stop.
act("redshift_flyby", "redshift", 1, "basic", "past a foe up to 10 blocks off, and a palm of 2.4 that turns it round; held, on to the next (4 a second)", fixed=8, cd=.7, drain=4)
act("redshift_orbit", "redshift", 1, "quick", "round whatever they look at and off faster, 2 to a foe in the middle; held, lap after lap (2 a second)", fixed=8, cd=.8, drain=2)
act("redshift_dead_stop", "redshift", 2, "quick", "the late light brought home, 1.5 for each image that goes through somebody (three at Level 3); held, Slow Light, 3 a second and an image a second", fixed=10, cd=1, drain=3)
act("redshift_wake", "redshift", 3, "heavy", "foes, shots and TNT towed along the road, 1.8 as they are thrown off it; held, a road for friends for 10 s", fixed=14, cd=3)
act("redshift_bow_shock", "redshift", 4, "quick", "a front of 4.6 up to 16 blocks out, turning shots; held, carried ahead as they run (4 a second)", fixed=16, cd=4, drain=4)
# --- Heavyweight (2.0, December 2026). Every weight held adds 15% to a blow and slows whoever holds it, and each past the
# first costs 1 stamina a second for as long as it is held: that is the other half of every price here.
act("heavyweight_take_hold", "heavyweight", 1, "basic", "a foe or a thing up on the shoulder (2.5 as its feet leave the ground), 1 a second for each weight past the first", fixed=8, cd=.7)
act("heavyweight_hurl", "heavyweight", 1, "basic", "a throw of 6, 25% more for each weight past the first; held, a whirl of 3.2 a turn (2 a second)", fixed=10, cd=.6, drain=2)
act("heavyweight_come_down", "heavyweight", 2, "heavy", "a leap of up to 12 blocks (40 held) and a dent of 5.5 round where it ends", dmg=5.5, n=2, cd=2.5, fixed=14)
act("heavyweight_barge", "heavyweight", 3, "heavy", "8 blocks through whatever stands there, 5 and 2 more for the wall; held, up to 5 s (3 a second)", dmg=7, blocks=8, cd=3, drain=3, fixed=16)
act("heavyweight_got_it", "heavyweight", 4, "quick", "one blow or shot caught in a second; held, the load is a shield (3 a second)", fixed=12, cd=2, drain=3)
# --- Shade (2.0, December 2026). Its reserve is the shadows it casts: each thing a shadow does takes one away until it
# slides home, quickly over dark ground and slowly over light. How far a move reaches is the light's to say, not the price's.
act("shade_underhand", "shade", 1, "basic", "a blow of 5 from behind, wherever the two shadows meet; held, it waits unseen and lands up to x2.2 (2 a second)", dmg=5 * .9, util=1, cd=.7, drain=2)
act("shade_go_under", "shade", 1, "quick", "out of another shadow up to 24 blocks off; held, flat on the ground (4 a second on lit ground, 2.2 in the dark)", fixed=9, cd=1.2, drain=4)
act("shade_stay_put", "shade", 2, "skill", "legs held 3 s, though it can still turn and swing (half control); held, pulled under (3.2 a second)", dmg=1, ctrl=1.5, util=6, cd=2.5, drain=3.2)
act("shade_lights_out", "shade", 3, "quick", "one light covered for 30 s; held, every light within 12 (3.6 a second)", fixed=12, cd=2, drain=3.6)
act("shade_hand_shadows", "shade", 4, "skill", "the Crocodile's bite of 7.5, wider and harder by a light; the other five shapes cost the same (held, 2 a second)", fixed=18, cd=3, drain=2)
# --- Overgrowth (2.0, December 2026). What is planted costs nothing more and goes on growing, so half of what it does is
# paid for by waiting for it (and by Spring, which picks it); hurrying it costs a ring of bark an age on top.
act("overgrowth_burr", "overgrowth", 1, "basic", "a burr that pricks, then drags; picked ripe (8 s, or 4 on a foe) a pod of 9 within 3. Fixed: time pays for the pod", fixed=7, cd=.5)
act("overgrowth_tendril", "overgrowth", 1, "quick", "a leash up to 16 blocks that shortens over 8 s; picked ripe, 7 and a throw", fixed=8, cd=.8)
act("overgrowth_spring", "overgrowth", 2, "quick", "picks what was planted: each strikes for what it is worth. Fixed: planting it was paid for already", fixed=6, cd=.7)
act("overgrowth_hedge", "overgrowth", 3, "heavy", "seven blocks of thorns that stop shots and hold foes; picked ripe, a volley of 6.5", fixed=16, cd=3.5)
act("overgrowth_tree", "overgrowth", 4, "quick", "a trunk, then a crown nine wide; picked ripe, 13 to whoever is beneath", fixed=22, cd=5)
# --- Entropy (2.0, December 2026). A print does nothing by itself: the four places it ages are worth 4, 6, 10 and 6 when they
# are broken, seconds later, by a knock that is paid for too. Every print also costs a grey streak off the arms, and only
# what breaks sends one home, so neither key is priced as if the whole of it landed.
act("entropy_handprint", "entropy", 1, "basic", "a print: one place old after 1.5 s, the rest after it. Also a streak; held, three times as fast (2 a second)", dmg=3.5, cd=.6, drain=2)
act("entropy_bare_hand", "entropy", 1, "quick", "half a second of catching one blow and breaking the blade; held, shots rot (5 a second)", fixed=7, cd=1.2, drain=5)
act("entropy_give_way", "entropy", 2, "quick", "breaks everything old on one foe (its price is the prints); nothing old: 3; held, a lean (6 a second)", dmg=5, cd=1.3, drain=6)
act("entropy_hand_it_on", "entropy", 3, "quick", "a print thrown 16 blocks, or a foe walked into its friends (7 a second). Also two streaks", fixed=14, cd=3, drain=7)
act("entropy_old_ground", "entropy", 4, "heavy", "a fan 10 blocks long that ages whoever stands on it; held, a ring out to 8 (7 a second). Also two streaks", fixed=18, cd=5, drain=7)
# --- Mirage (2.0, December 2026). A lie is worth nothing until it is believed and clapped: each review counts it at two of its
# three steps, and only the share of times nobody lays a hand on it first. It also costs a shimmer, and eight seconds of one when
# it is found out. Come True is the clap itself, priced as the key press that lands the blow another key set up.
act("mirage_cry_wolf", "mirage", 1, "basic", "a wolf foes give ground to; true, a bite of 4 a step of belief. Also a shimmer; held, driven (2.4 a second)", dmg=4 * 2 * .5, ctrl=.5, cd=.8, drain=2.4)
act("mirage_come_true", "mirage", 1, "basic", "one lie true for one blow; held, blow after blow at .35 (3.2 a second)", fixed=6, cd=.8, drain=3.2)
act("mirage_false_front", "mirage", 2, "quick", "a wall believers go round and can't see past, 20 s; held, a house (2.4 a second). Also a shimmer", fixed=12, cd=2, drain=2.4)
act("mirage_turncoat", "mirage", 3, "quick", "a foe's friends set on it for 6 s; held, a brawl (2 a second). Also a shimmer", fixed=16, cd=3, drain=2)
act("mirage_tall_tale", "mirage", 4, "heavy", "a giant foes run from; true, a stamp of 6 a step, off their feet. Held, it walks (2.8 a second). Also a shimmer", dmg=6 * 2 * .6, n=3, cd=5, drain=2.8, fixed=20)

# --- Duplication (2.0, December 2026). A body costs hearts, not stamina, and stays until it is struck out or folded home, so
# Step Out is cheap. All Together is worth more with more of them, and every one of them is a body that can be hit; it is
# priced as three landing it together (1 + .5 + .5 of a blow).
act("duplication_step_out", "duplication", 1, "basic", "another body, for a share of their hearts; held, sent to a foe, a friend, a lever or a spot", fixed=8, cd=.5)
act("duplication_all_together", "duplication", 1, "basic", "7 from everyone in reach as one blow (priced as three: x2); held, the foe is up over their heads (6 a second)", dmg=7, cd=1.5, drain=6)
act("duplication_change_places", "duplication", 2, "quick", "they are another of them, nothing moves; held, that one's eyes (1 a second)", fixed=8, cd=1, drain=1)
act("duplication_fold_in", "duplication", 3, "quick", "everyone home through what is between (5 each way), and what they took goes into the next blow", fixed=12, cd=1.5)
act("duplication_scatter", "duplication", 4, "heavy", "7 to everyone within 5 (held, 9), knocked down; that one's hearts are spent, and each foe gives one back", fixed=24, cd=6)

# Fighting styles (empty-handed clicks and Movement + a direction): strike, finisher/kick/clap, dodge, back dodge, dodge cooldown.
STYLE_POWERS = ["pyrokinesis", "electrokinesis", "hydrokinesis", "superspeed", "quake", "cryokinesis", "phasing",
                "regeneration", "invisibility", "telekinesis", "vibe", "aurora", "sunborn", "worldwalking",
                "redshift",
                "heavyweight",
                "shade",
                "overgrowth",
                "entropy", "duplication", "mirage", "time_manipulation"]
STYLE = {"strike": (2, 2), "finisher": (5, 5), "dodge": (8, 8), "back_dodge": (11, 11), "lunge": (8, 8)}
STYLE_OVERRIDES = {
    # A speedster's dodge is a step, not a leap; a brawler pays with his body and braces.
    ("superspeed", "dodge"): 6, ("superspeed", "back_dodge"): 9,
    ("quake", "finisher"): 6,
    ("regeneration", "dodge"): 6, ("regeneration", "back_dodge"): 9,
}
STYLE_DODGE_COOLDOWN = 18  # ticks
STYLE_DODGE_COOLDOWN_OVERRIDES = {"superspeed": 14}
# Movement + Forward (Trello #252): the dodge's own move thrown forward, a gap-closer, so it has a long cooldown of its
# own. This is Level 1's; combat/FightingStyles.lungeCooldown takes a twentieth off per level, down to 30% at Level 15.
STYLE_LUNGE_COOLDOWN = 100  # ticks

# Power combos (combat/PowerCombos, one class each in combo/): two players, two powers, one big hit. Each player pays
# the stamina; the cooldown is each player's, shared by every combo. The hit is far above the 2-per-point rule because
# it needs a partner in reach, a shared window and a minute between combos.
COMBOS = {"thousand_thunders": ("time_manipulation", "electrokinesis"), "live_water": ("hydrokinesis", "electrokinesis"),
          "thermal_shock": ("cryokinesis", "pyrokinesis"), "comet": ("telekinesis", "pyrokinesis"),
          "ice_age": ("time_manipulation", "cryokinesis"), "ice_storm": ("cryokinesis", "electrokinesis"),
          "avalanche": ("vibe", "cryokinesis"), "elsewhen": ("vibe", "time_manipulation"),
          "stormgate": ("vibe", "electrokinesis"), "shatter_note": ("cryokinesis", "sonic_resonance"),
          "railgun": ("matter_assembly", "electrokinesis"), "synapse": ("telepathy", "electrokinesis"),
          "endless_fall": ("vibe", "flight"), "many_doors": ("vibe", "superspeed"),
          "firewhirl": ("superspeed", "pyrokinesis"),
          "eruption": ("phasing", "pyrokinesis"),
          "jawbreaker": ("phasing", "quake"),
          "drop_hammer": ("matter_assembly", "quake"),
          "earthfall": ("flight", "quake"),
          "echo_chamber": ("invisibility", "sonic_resonance"),
          "containment": ("invisibility", "radiation"),
          "war_horn": ("power_amplification", "sonic_resonance"),
          "ground_zero": ("regeneration", "radiation"),
          "bottled_sun": ("superspeed", "radiation"),
          "worst_fear": ("telepathy", "shapeshifting"),
          "overclock": ("power_amplification", "superspeed")}
COMBO = (20, 1200)  # stamina (each player), cooldown in ticks
# True Blue (combo/TrueBlue): Aurora and Sunborn's, three seconds of a beam that breaks blocks.
TRUE_BLUE = (40, 3600)
LEVELS = {1: 1, 2: 3, 3: 6, 4: 10, 5: 15}  # Power Level each unlock tier opens at

# Gifts (conjure/ConjureActions): a coat on a held tool and conjured armour, put on a key like a skill. Each entry is
# (stamina to start, cooldown in ticks, stamina a second while it lasts, unlock tier, note). On top of the upkeep a coat
# pays 1.5 a blow that lands, 0.35 a block a Flame, Charge or Stone coat digs, and Frost 0.25 a point of wear it keeps off
# the tool; armour pays 5 to regrow a broken piece (conjure/Imbue and conjure/ConjuredArmor hold those).
KIT = {
    "cryo_imbue": ("cryokinesis", 8, 20, 1.0, 2, "Frost coat: +1 damage, chills, keeps the tool from wearing"),
    "pyro_imbue": ("pyrokinesis", 8, 20, 1.0, 2, "Flame coat: +1 damage, sets alight, smelts what it digs"),
    "electro_imbue": ("electrokinesis", 8, 20, 1.0, 2, "Charge coat: +1 damage, arcs to a second foe, digs faster"),
    "phasing_imbue": ("phasing", 8, 20, 1.0, 2, "Stone coat: +2 damage, shoves, digs stone faster"),
    "cryo_armor": ("cryokinesis", 16, 100, 2.0, 3, "Rime Mail: bare slots only; chills whoever strikes it"),
    "phasing_armor": ("phasing", 18, 100, 2.5, 3, "Bedrock Mail: bare slots only; heavy, knockback-proof"),
}

# Drains that belong to no key: (power, stamina a second, what it pays for).
HELD = {"redshift_run": ("redshift", 3.0, "running flat out; anything slower is free"),
        "time_grip": ("time_manipulation", 6.0, "Between Seconds, held on one foe: only that one stops, 5 s at most")}

# Damage that moved to match its stamina (the code carries each change; this list documents them).
DAMAGE_CHANGES = [
    ("speed_cyclone", "Cyclone's wind: 2 + 0.5/tier every half second -> 1.2 + 0.3/tier (SpeedKit). It hit ultimate numbers "
                      "(about 21 per target at Level 6) from a slot-4 key."),
]

# November 2026 damage audit. These are measurements of the Java implementations, NOT desired damage inferred
# from their names. Damage is the full sequence on one representative target at the unlock tier. `extra` is
# separately weighted damage (burns, sickness, unequal chain hops). Utility has an explicit reserve; pure utility
# never gets damage invented for it. Temporary buffs, prepared statuses, banked incoming damage, spent secondary
# resources and optional upgrades remain conditional rewards, recorded in `note`, rather than assumed free damage.
# Class offense's compulsory 10% is included. Armour/resistance is not: this compares outgoing damage.
DAMAGE_AUDIT = {}


def reviewed(action, source, formula, before=0, after=None, *, n=1, factor=1, extra=0, old_extra=None,
             ctrl=0, util=0, blocks=0, cost=None, note=""):
    if action in DAMAGE_AUDIT:
        raise ValueError(f"Duplicate damage review: {action}")
    DAMAGE_AUDIT[action] = dict(source=source, formula=formula, before=before, after=before if after is None else after,
                                n=n, factor=factor, extra=extra, old_extra=extra if old_extra is None else old_extra,
                                ctrl=ctrl, util=util, blocks=blocks, cost=cost, note=note)


def utility_reviews(source, entries):
    for action, effect in entries:
        reviewed(action, source, "0: " + effect)


# Tree actives and signatures. Tiers below come from each node's `level`, not its row or its current user's level.
reviewed("quake_0_1", "quake/QuakeSkills#land", "7+tier -> 10+tier; airborne x2", 9, 12, factor=.75, ctrl=1)
reviewed("quake_fault_script", "expansion/ExpansionSkills#fault", "6, once per UUID along the entire fault", 6, n=3, factor=.75, ctrl=.25)
reviewed("quake_counterforce", "expansion/ExpansionSkills#release", "min(16,stored+3); cap 24 with Stolen Thunder", 3, n=2, util=8,
         note="Stored incoming damage is earned by bracing; it is not a flat 16 damage cast.")
reviewed("quake_2_1", "quake/QuakeSkills#step", "4+tier/2", 5, n=2, blocks=6, util=3)
utility_reviews("quake/QuakeSkills; expansion/ExpansionSkills", [("quake_1_1", "Vibration Shell deflects shots"), ("quake_seamfinder", "fractures blocks, no creature damage")])
# December 2026: the three actives that took the places of Short Fuse, Counter Balance and Wider Incision (now Rank III rewards).
reviewed("quake_liquefaction", "quake/Liquefaction#set", "2+tier to everyone in a 3.5-block zone as it sets, after 0.6 s of warning and up to 3 s of slurry",
         0, 6, n=3, factor=.75, ctrl=1.5,
         note="Slurry is heavy Slowness and no jumping for 3 s, then held 1 s; telegraphed and fixed at the cast, so walking out beats it. Bosses take the blow only.")
reviewed("quake_shake_loose", "quake/ShakeLoose#snap", "2+tier/2 as the weapon tears loose; 4 s disarmed, its blows and shots at half",
         0, 4, ctrl=.5, util=10, note="A mob's weapon comes back after 4 s; players keep theirs and are only numbed; a boss keeps its weapon, numbed 2 s.")
reviewed("quake_skipping_stone", "quake/SkippingStone#strike", "4+tier/2, half again per skip (two at most): 6 straight, 9 after one skip, 12 after two",
         0, 6, extra=1.5, note="The extra counts one skip half the time: a banked shot is the move's point, but it needs a wall at the right angle.")
reviewed("flight_2_1", "flight/FlightSkillService#tickThermal", "2 -> 6 on the single updraft; second pulse needs an upgrade", 2, 6, n=2, factor=.75, ctrl=1, util=6)
reviewed("flight_thunderclap", "flight/FlightSkillService#tickVacuum", "4+Momentum*.05 -> 7+Momentum*.05", 4, 7, n=3, factor=.75, ctrl=1, util=5)
utility_reviews("flight/FlightSkillService", [("flight_0_1", "rush to and rescue a friend"), ("flight_sky_catch", "Wind Sanctuary shields friends"),
    ("flight_1_1", "Barrel Roll evades and redirects shots"), ("flight_tailwind", "Jetstream carries friends and shoves foes, no damage")])
# December 2026: the three actives that took the places of Safe Harbor, Vector Control and Rising Pressure (now Rank III rewards).
utility_reviews("flight/Windbreak", [("flight_windbreak",
    "Windbreak: 1.5 s sheet across your front; shots go back at their shooter, front blows on you or a friend behind are cancelled and the striker thrown back")])
reviewed("flight_cutback", "flight/Cutback#cut", "three passes of 2+tier/2 within 3 s of each other; the third throws the foe up and away",
         0, 3 * (2 + .5 * 3), ctrl=.5, util=3, note="Each pass after the first is a free press; it moves you 21 blocks a pass. A boss is cut but not thrown.")
reviewed("flight_wind_shear", "flight/WindShear#cut", "5+tier to each foe on a 22-block line, once; thrown aside", 0, 5 + 3, n=2, ctrl=.5,
         note="A travelling crescent fixed at the press; a wall stops it, stepping off its line beats it. A boss is cut but not thrown.")
reviewed("cryokinesis_0_1", "cryo/CryoCombatSkills#tickForge", "6+tier -> 8+tier; one forged lance", 8, 10, factor=.75, util=6)
reviewed("cryokinesis_1_1", "cryo/CryoCombatSkills#release,impact; cryo/CryoService#coldHit", "six shards of 3+stored/8; equal simultaneous hits respect ordinary invulnerability", 3, n=2, factor=.75, util=20,
         note="Unlike StyleOps and HydroService, coldHit does NOT reset invulnerability: a close fan cannot deal 6*3 to one body. Stored incoming damage is conditional.")
reviewed("cryokinesis_2_1", "cryo/CryoCombatSkills#tick", "2 -> 5 in Cold Snap's single wave", 2, 5, n=3, factor=.75, util=12,
         note="Cold buildup has a utility reserve; a 2/3-second solid freeze requires existing frost.")
reviewed("cryokinesis_brittle_constellation", "cryo/CryoTechniqueService#tickStars", "4 -> 6 per unique hop (strong: 7 -> 9)", 4, 6, n=3, factor=.85, util=8)
utility_reviews("cryo/CryoTechniqueService", [("cryokinesis_rime_loom", "lays rime and chills; no direct hit"), ("cryokinesis_stillheart", "heals and protects in a cocoon")])
# December 2026: the three actives that took the places of Double Weave, Sterile Ice and Long Winter (now Rank III rewards).
reviewed("cryokinesis_frost_wheel", "cryo/FrostWheel#strike", "two cuts of 2+tier/2 (out and back) on each foe in its path, 30 Frost each",
         0, 2 * (2 + .5 * 4), n=3, factor=.75, util=4,
         note="Each foe is cut once each way; a frozen foe shatters (conditional). A wall turns it back early.")
utility_reviews("cryo/FloeStep", [("cryokinesis_floe_step",
    "Floe Step: up to three floes to step off in the air, no fall damage; each floe chills foes below it")])
reviewed("cryokinesis_permafrost", "cryo/Permafrost#close", "3 to each foe in a ring of radius 3 after a 14-tick telegraph; feet frozen 3 s (2 s players)",
         0, 3, n=3, ctrl=2.5, note="The ring is fixed and shown on the press, so foes can step out; a boss is only chilled.")
reviewed("regeneration_last_one_standing", "regeneration/LastOneStanding#release", "4+tier to everyone within 8 after a 6 s stand; + half of what she banked (cap 16)", 0, 8,
         n=3, ctrl=2, util=10, note="Six seconds of drawing every foe onto herself is soft control; the half-strength brace is the utility. Banked damage is earned by taking hits, so it is conditional.")
reviewed("quake_epicenter", "quake/Epicenter#heave", "6+tier to everyone standing in a 10-block ring after a 24-tick telegraph; dragged in and slowed", 0, 10, n=4, ctrl=1)
reviewed("flight_microburst", "flight/Microburst#slam", "6+tier inside a 6-block ring after a 20-tick telegraph; 2 s pin; outflow shove beyond", 0, 10, n=3, ctrl=1, util=4)
reviewed("telepathy_puppeteer", "telepathy/Puppeteer#cut", "3+tier to each of up to 4 puppets when the strings are cut, after 6 s of fighting each other", 0, 7, n=3, ctrl=3.5,
         note="Foes turned on each other is soft control: their own blows are the payoff, and one with nobody to fight only hangs still.")
reviewed("radiation_fission_star", "radiation/FissionStar#detonate", "8+tier within 5 with line of sight after a 30-tick charge; sickness and a 5 s zone", 0, 12, n=3, util=6)
reviewed("sonic_resonance_standing_wave", "sonic/StandingWave#pulse,shatter", "four pulses of 1+tier/4, then 6+tier on the fifth beat, inside a 6-block column", 0, 18, n=3, ctrl=1, factor=.75,
         note="Only a foe that stays in the column takes every pulse; the pull is soft control.")
reviewed("superspeed_lightning_round", "speed/LightningRound#strike", "4+tier to each of up to 6 foes, one every 3 ticks", 0, 8, n=4, util=6,
         note="Untouchable for the second it lasts, and back where it began.")
reviewed("invisibility_bastion", "invisibility/Bastion#burst", "3+tier to every foe within 9 when the dome bursts", 0, 7, n=3, ctrl=1, util=20,
         note="Six seconds of reflected shots and halved damage for friends under it is the utility; foes are shoved out.")
reviewed("phasing_mountain_armor", "phasing/MountainArmor#blast", "5+tier within 5 when the plates blast off", 0, 9, n=3, util=16,
         note="Eight seconds of +10 armor, +4 toughness and no knockback is the utility; the punch bonus is conditional on landing blows.")
reviewed("empathic_mimicry_chorus", "mimicry/Chorus#sing", "five bolts of 2+tier/2 at the nearest foe, then one 2+tier/4 bolt per voice (3 at least)", 0, 29, n=2, factor=.7,
         note="Each bolt picks the nearest foe in sight at that moment, so the total spreads; voices add small riders.")
reviewed("matter_assembly_ballista", "assembly/Ballista#tick", "six bolts of 2+tier/2, one a second, at the nearest foe within 18", 0, 24, n=1,
         note="Also spends 6 Matter, all returned when it folds.")
reviewed("hydrokinesis_leviathan", "hydro/Leviathan#bite", "three telegraphed bites of 5 at the nearest foe within 10 of wherever the water was", 0, 18, n=2, ctrl=1, factor=.9)
reviewed("power_amplification_overdrive", "amplify/Overdrive#discharge", "4+tier per fork, one fork per linked body (3 alone)", 0, 8, n=3, util=20,
         note="Eight seconds of Surge and 4 stamina a second for every linked friend is the utility.")
reviewed("power_absorption_heartstrings", "absorption/Heartstrings#beads,tearAll", "five beads of 1+tier/4, then 4+tier when the strings tear, on up to 6 strung foes", 0, 18,
         n=3, factor=.75, ctrl=1.5, util=6, note="Only a foe that stays strung takes every bead (16 blocks or a wall snaps it); slowed and quieted while strung is soft control, and up to 15 healing over the hold is the utility.")
reviewed("cryokinesis_absolute_zero", "cryo/AbsoluteZero#release", "4+tier cold hit on each drained foe (up to 16) after a 30-tick channel; 3 s solid freeze", 0, 8,
         n=4, ctrl=3, note="Returns 4 stamina per foe drained (capped 24); a frozen foe shatters for more when struck, as Crystal Prison's do.")
reviewed("electrokinesis_blackout", "electro/BlackoutService#release", "5+tier; one release after windup", 9, n=3, factor=.75, util=20,
         note="Machines are shut down and every rung comes home; darkness/slow are utility, not hard control.")
utility_reviews("electro/ElectroNodes", [("electrokinesis_kill_switch", "Kill Switch stops one machine for 5 s"),
    ("electrokinesis_lightning_rod", "Lightning Rod takes every shot and bolt within 16 blocks for 8 s"),
    ("electrokinesis_jump_start", "Jump Start raises a downed friend, a blown fuse or a dead machine")])
reviewed("electrokinesis_opposites_attract", "electro/OppositesAttract#meet", "3+tier to each of two charged foes when the pull brings them together; 1 s Slowness IV",
         0, 3 + 3, n=2, ctrl=1, util=3, note="The second charge is a free press; on a block, one foe is dragged and shocked. Both are on the line (the utility). A boss is shocked but never moved.")
reviewed("electrokinesis_circuit_breaker", "electro/CircuitBreaker#trip", "4+tier back into the attacker when a blow on you or a friend within 4 trips it; 4 s Weakness II",
         0, 4 + 3, ctrl=.5, util=8, note="Only if a blow comes within 1.5 s. Grounding that blow (any size) for you or a friend, and the rungs it brings home, are the utility.")
reviewed("telekinesis_0_1", "telekinesis/TelekinesisSkillService#land", "Vector Lance 10 -> Pin: 6 (+.5 per tier over 2) against the wall, then 3 s held", 10, 6, ctrl=3,
         note="A foe that meets no wall is held 1.5 s and takes nothing; at Rank III (Pinned Together) it carries two more foes along for the same blow.")
reviewed("telekinesis_kinetic_volley", "telekinesis/TelekinesisSkillService#tickJuggle", "Kinetic Volley 3 shards*4 -> Juggle: 3 pops*2 on each of up to 3 foes", 12, 6,
         factor=.85, n=3, ctrl=1.5, note="Each foe spends about two seconds in the air. At Rank III (Five at Once) it takes two more foes and a pop; Spike is a separate free slam.")
reviewed("telekinesis_skyfall", "telekinesis/TelekinesisSkillService#tickSkyfall", "12+tier to the hauled foe after a 40-tick haul and drop; 6+tier/2 within 5 blocks",
         0, 16, extra=2*8*.4, ctrl=2, note="Two bystanders count at +40% each; the hauled foe is held for two seconds. The ring telegraphs the area.")
utility_reviews("telekinesis/TelekinesisSkillService", [("telekinesis_remote_hand", "Beckon works controls and fetches items"), ("telekinesis_1_1", "Round Up gathers and tosses, no direct damage"),
    ("telekinesis_2_1", "Vector Step moves the caster"), ("telekinesis_force_bubble", "Levitate hovers the caster (and friends at Rank III, Raise the Party)")])
# December 2026: the three actives that took the places of Pinned Together, Five at Once and Raise the Party (now Rank III rewards).
reviewed("telekinesis_flick", "telekinesis/Flick#land", "5+tier to one foe up to 32 blocks off; a head flick 1.5x and 1.5 s reeling",
         0, 5 + 3, ctrl=.5, note="Lands when the ripple arrives (up to 6 ticks); the head flick needs the aim on the top quarter of the body.")
reviewed("telekinesis_knock_heads", "telekinesis/KnockHeads#clash", "4+tier to each of two foes dashed together; both slowed and weakened 2 s",
         0, 4 + 4, n=2, ctrl=1, note="Both are held about half a second on the way in; a wall between them saves them. A boss is the anvil, never moved.")
reviewed("telekinesis_hand_over_hand", "telekinesis/HandOverHand#strike", "moves the caster up to 24 blocks; 2+tier to a foe hauled to",
         0, 2 + 4, blocks=24, note="Mostly movement: a cling of 1 s on a wall and a free spring after it. The palm only lands when the haul ends at a foe.")
utility_reviews("telepathy/TelepathySkills", [("telepathy_0_1", "Drop It disarms"), ("telepathy_persuasion", "persuades or frightens one mind"),
    ("telepathy_1_1", "Far Hearing relays voices"), ("telepathy_memory_walk", "replays a memory"), ("telepathy_2_1", "Dream Double draws attention and frightens on contact"), ("telepathy_hive_link", "links willing voices")])
# December 2026: the three actives that took the places of Silver Tongue, Deep Read and Shared Senses (now Rank III rewards).
reviewed("telepathy_own_worst_enemy", "telepathy/OwnWorstEnemy#land", "three self-blows of 2+tier/2 within 3 s, each 10 Focus deeper; the last leaves it slowed 2 s",
         0, 3 * (2 + .5 * 4), ctrl=.5, note="Each blow is a free press after the first and lands as the drawn fist arrives; a boss takes the blows but never reels.")
utility_reviews("telepathy/SawItComing", [("telepathy_saw_it_coming",
    "Saw It Coming: for 2 s the first enemy blow or shot goes wide; its thrower gets a 60-Focus thread and 1 s off balance")])
reviewed("telepathy_daydream", "telepathy/Daydream#cast,spread", "0: one foe dreams 4 s (can't move or fight), spreading to up to 4 within 3 blocks; any hurt wakes it, the waking blow +4",
         0, 0, ctrl=2, util=4, note="Any hurt ends a dream, so its 4 s are soft control; a player dreams 2 s, a boss 1 s and alone.")
reviewed("regeneration_0_1", "regeneration/RegenSkills#bloodletting", "4+tier to undead; same amount heals bonded friends", 6, n=2, util=6)
reviewed("regeneration_2_1", "regeneration/RegenSkills#damage", "AMBUSH_DAMAGE=6 on the next blow after standing", 6, util=10,
         note="Only the added 6 is bought by Play Dead; the normal blow has its own cost.")
utility_reviews("regeneration/RegenSkills; expansion/AdvancedTechniques", [("regeneration_take_the_wound", "takes a friend's wound"), ("regeneration_1_1", "Adrenal Rush heals and buffs"),
    ("regeneration_adaptation", "learns damage types"), ("regeneration_revive", "revives a downed friend")])
# December 2026: the three actives that took the places of Martyr's Grace, Thick Skin and Field Medic (now Rank III rewards).
utility_reviews("regeneration/InHarmsWay; regeneration/PassItOn", [
    ("regeneration_in_harms_way", "In Harm's Way: a lunge to a friend, then 4 s of taking every blow meant for them (she is hurt, not the foe)"),
    ("regeneration_pass_it_on", "Pass It On: heals up to four friends 3+tier each in a chain and brings 2 Regrowth home for each; costs 2 health")])
reviewed("regeneration_no_holding_back", "regeneration/NoHoldingBack#strike", "8+tier to one foe in front within 4; thrown back (a boss is not); her arm breaks for 2 s",
         0, 8 + 4, ctrl=.5, note="Her own punch (playerAttack), so Reckless and the Play Dead ambush add to it when they are earned; "
         "the throw is a short knockback. The broken arm is its price: two seconds with no swing and nothing held in that hand.")
reviewed("time_manipulation_singularity", "time/SingularityService#pull,collapse", "9*(3+.5*tier) + (8+tier) collapse -> 9*(.6+.1*tier) + (3+.5*tier)",
         45, 9, n=3, factor=.6, extra=5*.75, old_extra=12*.75, ctrl=1.5, util=5,
         note="Ticks 10..90: nine tears; tick 100 collapses. Pull is partial control (1.5 s equivalent), not a 5 s root; core falloff tops at 1.")
utility_reviews("time/TimeNodes", [("time_manipulation_stasis_seal", "Stasis Seal holds and throws stopped shots"),
    ("time_manipulation_spatial_anchor", "Spatial Anchor saves a return point"),
    ("time_manipulation_fast_forward", "Fast Forward brings burns and poison forward; those were paid by their source. It ends friends' and ages mobs"),
    ("time_manipulation_hold_that_thought", "Hold That Thought: a friend's next 6 s of blows wait, then land at half, never as the last")])
utility_reviews("time/StoppedClock", [("time_manipulation_stopped_clock",
    "Stopped Clock: three seconds untouchable and unable to act; caught shots fly back, a striker is held 1 s")])
reviewed("time_manipulation_shortcut", "time/Shortcut#strike", "three strikes of 2+tier/2 within 3 s; the last folds the foe to your feet",
         0, 3 * (2 + .5 * 3), ctrl=.5, note="Each strike is a free press after the first; a boss is struck but not moved. The first touch takes its second.")
reviewed("radiation_0_1", "radiation/RadiationSkills#lance", "8+tier -> 4+.5*tier; 7 s stage-I sickness adds 3.5", 10, 5, n=2, extra=3.5*.6,
         note="Venting 15 Core doubles the lance and adds another sickness stage; Core and existing sickness are conditional resources.")
reviewed("radiation_heat_vent", "radiation/RadiationSkills#heatVent", "3+vented/5 -> 1.5+vented/30; 4 s burning", 3, 1.5, n=2, extra=4*.6, util=3,
         note="Core vented is additional payment; Chain Vent detonates a previously dosed foe.")
utility_reviews("radiation/RadiationSkills", [("radiation_1_1", "Lead Skin reduces harm"), ("radiation_reactor_core", "Reactor Core toggles heat gain"),
    ("radiation_2_1", "Decontaminate cleans sickness/ground"), ("radiation_glowing_path", "Glowing Path lays fallout; see its ground tick in NuclearFallout (separate audit below)")])
# December 2026: the three actives that took the places of Focused Beam, Power Transfer and Second Leap (now Rank III rewards).
reviewed("radiation_blowback", "radiation/Blowback#activate", "2+tier to each foe within 6 in front; 3 s burning; the caster is thrown ~9 blocks back",
         0, 2 + 3, n=2, extra=3*.6, ctrl=.25, util=1, blocks=9,
         note="Foes are thrown along the aim (a boss is not); the caster's fall is cushioned until they land.")
reviewed("radiation_fuel_rod", "radiation/FuelRod#land,recall,radiate", "2+tier where it sticks, 1+tier/2 torn free; 8 s of stage-I doses within 3",
         0, (2 + 4 + 1 + 4 / 2) / 2, n=2, extra=(8 + 3) * .5 * .6, util=3,
         note="Both blows land on the one foe it sticks in, counted here averaged over the two it reaches; every foe within 3 is "
              "dosed each second at stage I only (3 s tail). The 15 Core it carries out comes back only if it is recalled.")
reviewed("radiation_quarantine", "radiation/Quarantine#hold", "2+tier/2 once to each foe that tries to cross; 2 s burning; a 5 s contaminated patch",
         0, 2 + 3 / 2, n=3, extra=2*.6, ctrl=1, util=6,
         note="A 16-tick warning ring first. The fence holds foes in or out for 5 s without stopping them acting (soft control); "
              "a boss is burned but walks through. Its patch is priced like Fission Star's.")
reviewed("sonic_resonance_0_1", "sonic/SonicSkills#focused", "9+tier, one target; leaves Ringing", 11, util=2)
reviewed("sonic_resonance_1_1", "sonic/SonicSkills#dissonant", "3 (6 on a foe already drawn by a separately paid Note)", 3, n=3, util=12)
reviewed("sonic_resonance_shatter_note", "sonic/SonicSkills#shatter", "4; one burst", 4, n=3, util=2)
utility_reviews("sonic/SonicSkills", [("sonic_resonance_echo_map", "Echo Map locates entities"), ("sonic_resonance_2_1", "Resonant Guard reflects shots"), ("sonic_resonance_quiet_zone", "Quiet Zone silences")])
# December 2026: the three actives that took the places of Wider Shatter, Siren Song and Long Silence (now Rank III rewards).
reviewed("sonic_resonance_supersonic", "sonic/Supersonic#boom", "3+tier to each foe on her planned path as the boom reaches it; thrown aside, left Ringing",
         0, 3 + 4, n=2, blocks=10, util=2,
         note="A dash of up to 10 blocks with a cushioned landing; the boom follows from tick 8, so a foe that steps off the trail is spared. A boss is struck, not moved.")
reviewed("sonic_resonance_slapback", "sonic/Slapback#cast", "4+tier, +2 for every bounce before the strike (up to 4); once per foe; glows 5 s",
         0, 4 + 3 + 2, n=2, factor=.85, util=2,
         note="One bounce assumed; a strike after four bounces is 4+tier+8, but only after a 40-block path through a room.")
reviewed("sonic_resonance_counterpoint", "sonic/Counterpoint#answer", "0 until struck; then the blow is cancelled and its thrower takes 4+tier and is left Ringing",
         0, 4 + 4, factor=.75, util=10,
         note="Conditional: only the first blow or shot in 2 s on her or a friend within 5 blocks; the cancelled blow is the utility.")
reviewed("superspeed_1_1", "speed/SpeedService#skill", "6+tier, plus a swept rush up to 18.4 blocks", 8, blocks=18.4, util=1)
reviewed("superspeed_lightning_throw", "expansion/AdvancedTechniques#activate", "6+Momentum/10; requires at least 30 Momentum", 9,
         note="Spends ALL banked Momentum (30..100): 9..16 damage; Charged Throw's extra hops are its Rank III reward (75 throws).")
utility_reviews("speed/SpeedService; expansion/AdvancedTechniques", [("superspeed_0_1", "Reflex Focus evades projectiles, each evasion pays again"), ("superspeed_mirage", "Speed Mirage distracts; Time Remnant damage is a separate purchased upgrade"),
    ("superspeed_2_1", "Slipstream Rescue carries a friend"), ("superspeed_perception", "Perception slows the world; held, 3 a second (2 with Long Perception, its Rank III reward), recovery waits")])
# December 2026: the three actives that took the places of Lingering Mirage, Charged Throw and Long Perception (now
# Rank III rewards of Speed Mirage, Lightning Throw and Perception).
reviewed("superspeed_special_delivery", "speed/SpecialDelivery#cast", "4+tier/2 when dropped; 2+tier/2 more if a wall ends the carry",
         0, 4 + .5 * 4, ctrl=1.5, blocks=16,
         note="Carries a foe up to 16 blocks (both bodies swept) and dazes it 1.5 s; the wall slam is conditional; a boss only takes the blow.")
reviewed("superspeed_delayed_reaction", "speed/DelayedReaction#land", "three strikes of 2+tier/2 (one foe or several), all landing together 1.5 s after the first",
         0, 3 * (2 + .5 * 4), note="Each strike after the first is a free press; nothing lands until the run does; a boss keeps its feet.")
utility_reviews("speed/CloseCall", [("superspeed_close_call",
    "Close Call: for 8 s the first blow, shot or blast on one friend (or you) misses; they are pulled aside and a close attacker shoved back")])
reviewed("pyrokinesis_0_1", "pyro/PyroNodes#lash", "4 and alight; reeled in within 0.6 s and left dark, so what is left of the burning goes into the burst", 0, 4, extra=5*.6, ctrl=.6, util=5,
         note="The burst of a dark foe (5 + .6 a second put out) is paid for by whatever opens it.")
reviewed("pyrokinesis_ember_mine", "pyro/Mines#tick", "6 to each foe within 2.5 when a foot or any fire opens it; it is dark, so a foe that is dark there opens too", 0, 6, n=2, factor=.75, extra=4*.6)
reviewed("pyrokinesis_1_1", "pyro/PyroNodes.Mantle", "no damage by itself; foes within 2.5 are kept alight, and each shot eaten flies out as a 1.5 spark (4 s burn) on the next breath out", 0, 1.5, n=2, extra=5*.6, util=8)
reviewed("pyrokinesis_phoenix", "pyro/PhoenixService#strike,graze", "7+tier on up to 3 distinct hunted foes, 6 s burn; grazes are 3 + 3 s burn; one dive for every dark foe held, each opened", 11, n=3, factor=.75, extra=6*.6, util=10,
         note="Hunts different UUIDs; cannot repeatedly strike one foe. The return heals the owner, twice as much if every dark foe was opened.")
utility_reviews("pyro/PyroNodes", [("pyrokinesis_2_1", "Cauterizing Flame heals/cleanses"), ("pyrokinesis_fire_shepherd", "Fire Shepherd calls in what is burning, and heals by it")])
reviewed("pyrokinesis_flashover", "pyro/PyroNodes#flashover", "every burning foe in sight within 16 (up to 8) goes dark, and 0.6 s later bursts: 5 + .6 a second put out, 60% to those by it",
         0, 6.8, n=3, factor=.75, extra=6.8 * .6,
         note="Needs foes already burning, and what they had left to burn is what the burst is made of.")
reviewed("pyrokinesis_wingbeat", "pyro/Wingbeat#burst", "2+tier/2 in a 3.5-block ring marked where you stood, bursting 0.4 s later; 3 s burn; thrown out",
         0, 2 + .5 * 4, n=3, factor=.75, extra=3*.6, ctrl=.5, blocks=6,
         note="Mostly movement: about five blocks up with a cushioned drift, and a free second beat in the air that carries you on. A boss is burned but never thrown.")
reviewed("invisibility_2_1", "invisibility/ForceFieldService#pinpoint", "6+tier; launches a foe", 8, ctrl=.5)
reviewed("invisibility_cloak_field", "invisibility/ForceFieldService#kineticShell,finishCrush", "(6+2*tier+1.5*held) -> same*.12 for Shell bubbles only; hold up to 3 s", 16.5, 1.98, n=4, factor=.75, ctrl=3,
         note="Representative crush after 3 s; core Bubble keeps its own damage. Tight Seal and Unseen Force are optional multipliers.")
utility_reviews("invisibility/InvisibilitySkills; invisibility/ForceFieldService; invisibility/InvisibilityService", [("invisibility_0_1", "Vanishing Touch hides another body"), ("invisibility_smoke_and_mirrors", "Vanishing Squad hides friends"),
    ("invisibility_1_1", "Force Barrier builds a shield"), ("invisibility_pickpocket", "Force Disc carries the caster")])
# December 2026: the three actives that took the places of Long Vanish, Steady Disc and Tight Seal (now Rank III rewards).
reviewed("invisibility_blindfold", "invisibility/Blindfold#cast,step", "0: one foe can't see the caster or friends for 6 s (a boss 2 s); a free step behind it",
         0, 0, ctrl=3, note="A blind foe still moves and fights anyone else, so its 6 s count as half that of control; the step behind is free.")
reviewed("invisibility_skipping_lens", "invisibility/SkippingLens#strike", "4+tier/2 to each of up to 4 foes, each once, skipping up to 8 blocks; then home",
         0, 4 + .5 * 4, n=3, note="One strike a foe, so a lone foe takes one; a boss is struck but not thrown.")
reviewed("invisibility_pressure_mine", "invisibility/PressureMine#burst", "(5+tier)*(1-.35*d/4) within 4 after a 10-tick telegraph; thrown up and out",
         0, (5 + 3) * (1 - .35 * .5), n=3, factor=.75, ctrl=.5, note="Damage at half its reach; the fuse flares for everyone, even with Unseen Constructs.")
reviewed("phasing_0_1", "phasing/Stones#damage,gauntlet", "4+tier; one gauntlet grabs or pins", 6, ctrl=3)
reviewed("phasing_phase_carry", "phasing/Stones#damage,avalanche", "five*(5+tier) -> five*(.8+.2*tier)", 40, 7, n=3, factor=.85, util=3,
         note="Five boulders have independent hit sets: one body can be hit five times. Root/material are conditional multipliers.")
reviewed("phasing_1_1", "phasing/DensitySkills#rebound", "min(18,4+.6*stored); 4 before receiving blows", 4, n=2, util=8,
         note="Stone Skin's stored damage is paid by receiving blows; its shield gets a utility reserve.")
reviewed("phasing_phase_fall", "phasing/Earthworks#tickSurf", "3+.5*tier once per UUID over the entire surf", 4.5, n=2, blocks=12, util=4)
utility_reviews("phasing/DensitySkills; phasing/DensityService", [("phasing_phase_lock", "Quicksand roots; no direct hit"), ("phasing_2_1", "Tunnel moves underground; surface punch belongs to the same move")])
# December 2026: the three actives that took the places of Shatterpoint, Set in Stone and Uproot (now Rank III rewards).
reviewed("phasing_rockfall", "phasing/Rockfall#land", "4+tier/2 to all within 3 of the marked spot; knocked back, 1.5 s Slowness II", 0, 4 + .5 * 4, n=3, ctrl=.5,
         note="Telegraphed for 1.3 s at a spot fixed at the press; moving off it beats it. Root and molten rock are conditional multipliers.")
reviewed("phasing_landslip", "phasing/Landslip#heaveNow", "slide into the bowl + 2 s Slowness II; free second press: 3+tier/2, thrown up", 0, 3 + .5 * 4, n=3, ctrl=1,
         note="0.6 s warning at a fixed spot; a boss never slides. The heave hits only who is in the bowl's middle (2.6 blocks).")
reviewed("phasing_burrowing_fang", "phasing/BurrowingFang#burst", "3+tier/2 per fang, one fang per felt foe (up to 3), thrown up", 0, 3 + .5 * 4, n=3, ctrl=.5,
         note="Each fang strikes one foe once; a foe off the ground when it arrives is missed. Root is a conditional multiplier.")
reviewed("empathic_mimicry_0_1", "mimicry/MimicSkills#borrowedStrike", "6+tier; one Borrowed Strike, plus the channelled power's touch (Chorus.touch: burn, slow, sicken, shove, or half again on one foe nearby) as a conditional rider", 8, util=2)
utility_reviews("mimicry/MimicSkills", [("empathic_mimicry_sense_powers", "detects powers"), ("empathic_mimicry_1_1", "Empathic Surge: Strength for friends within 8"),
    ("empathic_mimicry_overcharge", "strengthens a copied move, which still pays its own stamina"), ("empathic_mimicry_2_1", "Calm lifts harmful effects within 6"), ("empathic_mimicry_absorb_pain", "takes an ally's pain")])
reviewed("matter_assembly_scattershot", "assembly/MatterAssemblyService#activate,firePaid,tickShard", "five projectiles of 5+.5*tier; simultaneous equal hits respect invulnerability", 6, n=3, factor=.75,
         note="tickShard does NOT reset invulnerability: ordinary close overlap deals 6, not 30, to one body. Five rays can hit different bodies. Ricochet and airborne bonuses are conditional rewards for setup.")
utility_reviews("assembly/MatterAssemblyService", [("matter_assembly_faultline", "Kaleidoscope: a mirror ring that holds a foe; its damage is the Shards you fire in, each paid separately (a caught Shard rattles three bounces, x2.05 with Bank Shot)"),
    ("matter_assembly_switchback", "builds a route"), ("matter_assembly_drawbridge", "raises a bridge"),
    ("matter_assembly_shelter", "builds shelter"), ("matter_assembly_cradle", "rescues and supports a friend")])
# Matter Assembly's actives of December 2026 (in the slots of Buttressed Corners, Recall Angle and Clean Exit).
reviewed("matter_assembly_felled_span", "assembly/FelledSpan#strike", "4+tier to every body on the strip it lands on, fixed at the cast and lit for 26 ticks first; knocked along the fall",
         0, 7, n=3, factor=.75, util=4, note="The fallen wall lies 10 s as a bridge; it spends a Matter a cell, and cells it can't lay fly home.")
reviewed("matter_assembly_round_trip", "assembly/RoundTrip#cut", "3+tier/2 a pass, out and back, each foe once a way; x1.5 on a foe a Launch Pad threw",
         0, 9, n=3, factor=.75, note="Both passes need the foe to stay on the line; the airborne bonus is a conditional reward for setup. Its 2 Matter come home.")
reviewed("matter_assembly_breakaway", "assembly/Breakaway#struck", "2+tier/2 at the striker within 6 as a plate bursts; up to four plates",
         0, 3.5, util=16, note="Twelve seconds of four plates that each halve a blow is the utility; each burst needs a foe to strike first.")
reviewed("vibe_prism_lock", "vibe/VibeService#ringLock", "4+tier -> three rings of 1.5+.5*tier, each in time; whoever stays for the third is opened", 8, 3*3.5*1.25, n=3, factor=.6, ctrl=1,
         note="Three warned rings 20 ticks apart, so few foes stay for all of them; opening is the reward for holding them there.")
reviewed("vibe_rift_beast", "vibe/VibeBeast#summon; vanilla HoglinBase#hurtAndThrowTarget", "45 s / 2 s attack interval; attack attribute 6+tier -> 1.8+.1*tier; random roll f/2+nextInt(int(f))", 22*9.5, 22*1.6, factor=.6, util=10,
         note="Unlock tier 4: 900 ticks, 22 complete 40-tick attack cycles; one continuously reachable foe, no baby bonus. Pet also tanks and commands. The 2.5 it lands beside a blow in time is paid by that blow.")
utility_reviews("vibe/VibeBreaches", [("vibe_1_1", "Glimpse is a window onto a saved place; nothing crosses")])
reviewed("vibe_kickback", "vibe/Kickback#release; vibe/VibeService#shortWave", "3+tier in a 4-block heavy wave (one strike list); recoil throws the viber ~7 blocks, a free air kick ~5 more", 0, 6,
         n=2, factor=.85, blocks=12, note="The free second kick moves only; it deals nothing. Falls after either are cushioned.")
reviewed("vibe_wrong_door", "vibe/WrongDoor#open,send,tick", "0: holds a foe up to 2 s, then drops it out where you look (or 10 blocks away); slowed 1.2 s", 0, 0, ctrl=2,
         note="No damage of its own: a drop, water or friends at the exit are the payoff, paid for by what is there. Bosses are only slowed.")
reviewed("vibe_same_wavelength", "vibe/SameWavelength#pluck,land", "pluck 3+tier to both; meanwhile half of each blow on one (cap 4) rings into the other", 0, 6,
         n=2, util=6, note="The shared half is paid by the blows that cause it; the 8 s marks and the link are the utility reserve.")
utility_reviews("shapeshift/ShapeshiftSkills", [("shapeshifting_0_1", "Quick Change bypasses a form swap"), ("shapeshifting_shed", "Shed cleanses and drops a decoy"),
    ("shapeshifting_1_1", "Hybrid borrows form traits; Instinct's attacks pay their own cost"), ("shapeshifting_chimera", "Chimera borrows traits; Instinct pays separately"),
    ("shapeshifting_apex_form", "Apex doubles attack attributes for its duration; base damage comes from the separately paid form/Instinct or weapon"),
    ("shapeshifting_2_1", "Borrowed Face disguises the caster"), ("shapeshifting_doppelganger", "Doppelganger copies a body and hides the caster")])
# December 2026: the three actives that took the places of Hollow Crowd, Apex and Long Con (now Rank III rewards).
utility_reviews("shapeshift/EmptySkin", [("shapeshifting_empty_skin",
    "Empty Skin: for 1.5 s the next enemy blow or shot is cancelled; the attacker is confused 2 s, hunters lose you, you step out behind it")])
reviewed("shapeshifting_feral_hand", "shapeshift/FeralHand#strike", "three strikes of 2+tier/2 within 2 s each; the horn throws, the jaw holds 1 s",
         0, 3 * (2 + .5 * 3), ctrl=1, note="Each strike after the first is a free press; a boss is struck but never thrown or held.")
reviewed("shapeshifting_pecking_order", "shapeshift/PeckingOrder#land", "0: one creature a chicken for 5 s: no target, no blows; any hurt ends it",
         0, 0, ctrl=2.5, note="A player is only confused 2 s and a boss 1 s; breaking on any hurt makes it soft control.")
reviewed("hydro_0_1", "hydro/HydroNodes#geyser", "6 to each foe within 2.2 of the one it comes up under, 0.7 s after the ring; thrown up", 0, 6, n=2, factor=.75, ctrl=.75)
reviewed("hydro_water_spout", "hydro/HydroNodes.Spout", "8 on the landing; no damage from the rising pillar", 0, 8, n=2, factor=.75, blocks=8, util=2)
utility_reviews("hydro/HydroNodes", [("hydro_change_places", "Change Places: to where the water lies, and the next blow hits what is left"), ("hydro_2_1", "Healing Water heals/cleanses, then guards"), ("hydro_rain_call", "Rain Call makes the water a whale and wets the area")])
reviewed("amp_1_1", "amplify/AmpSkills#vanFull", "6+tier+spent/10 -> spent/30; enclosure and Second Coming x2 each", 8, 0, n=2, ctrl=5,
         note="The five-second area stun already uses the 20-stamina budget. Extra damage now needs spent Charge; nonlethal health-1 cap remains.")
reviewed("amp_doorbuster", "amplify/AmpSkills#doorbuster", "3 -> 1.5 around the broken door; three-second stun", 3, 1.5, n=1, ctrl=3, util=6)
utility_reviews("amplify/AmpSkills", [("amp_0_1", "Partner bonds an ally"), ("amp_hold_hands", "shares a separately paid Surge"),
    ("amp_overcharge_enemy", "makes the next enemy power misfire; damage depends on that power"), ("amp_2_1", "Burnout disables a power or projector")])
reviewed("power_absorption_0_1", "absorption/AbsorptionSkills#grip", "6+tier as the hand closes (AbsorbGeometry.GRIP_LAND); slowed hard for 2 s", 8, ctrl=1)
reviewed("power_absorption_siphon", "absorption/AbsorptionSkills#tickSiphon", "six bites of 1.5 over 3 s to the nearest foe in sight, each healed back", 9,
         factor=.8, util=8, note="The heal returns what is bitten; a foe out of sight or reach skips a bite.")
reviewed("power_absorption_1_1", "absorption/AbsorptionSkills#unleash", "7+tier where the thrown power lands, with its own touch (fire, frost, a shove...)", 9,
         ctrl=.5, note="Needs a held power, which it keeps.")
reviewed("power_absorption_cast_off", "absorption/AbsorptionSkills#castOff", "6+tier within 5 after the ring fills (AbsorbGeometry.CAST_OFF_LAND); thrown back", 10,
         n=3, factor=.75, ctrl=.5, note="Telegraphed by its ring; it spends the held power, which goes home.")
reviewed("power_absorption_nullify", "absorption/AbsorptionSkills#nullify", "4+tier as the palm lands; a powered foe quieted for 6 s", 8,
         ctrl=2, util=3)
utility_reviews("absorption/AbsorptionSkills", [("power_absorption_2_1", "Stolen Breath weakens and slows foes within 8 for 4 s and heals 2 each (8 at most)")])

# Aurora (2.0). Base damage, before NewPowers.grown, as said beside its core moves.
reviewed("aurora_rail_line", "aurora/AuroraNodes.Rail", "3 to each foe on the line, once, and dragged along", 0, 3, n=2, blocks=22, note="Travel is what it is for: up to 40 blocks to iron, 24 to anything else.")
reviewed("aurora_anvil_call", "aurora/AuroraNodes#anvil", "(7+.8 a Lode, up to 5)*(1-.4*distance) within 3.2 of a spot fixed at the press, 26 ticks later", 0, 11, n=3, factor=.65,
         note="Telegraphed for 1.3 s; its Lodes are spent and fly home.")
reviewed("aurora_curtain", "aurora/AuroraNodes.Curtain", "1 to each foe that crosses, Slowness III for 3 s", 0, 1, n=3, ctrl=1.5, util=6)
utility_reviews("aurora/AuroraNodes", [("aurora_hang", "Hang holds one bound foe in the air (4.4 a second, 8 s at most); it must be bound first"),
    ("aurora_anchor_friend", "Anchor Friend: 6 s of nothing moving a friend"), ("aurora_lift", "Lift: 12 s of Jump Boost and Slow Falling for friends"),
    ("aurora_field_lens", "Field Lens bends shots already paid for"), ("aurora_solar_wind", "Solar Wind: 5 s of triple speed on the board"),
    ("aurora_lodestone_mail", "Lodestone Mail: conjured plates that a blow knocks off and that fly back; 2 a second")])
reviewed("aurora_scrapstorm", "aurora/Scrapstorm#tick,let", "nine turns of .4+.05*tier, then 4+tier/2; 2.5 more on what they are thrown into", 0, 9 * .6 + 6, n=3, factor=.75, ctrl=4.5,
         note="The storm holds everything it catches for 4.7 s, which is most of its price; the wall it throws them into is conditional.")
reviewed("aurora_flux_tap", "aurora/AuroraNodes#tap", "2+1.2 a piece of armour (two counted); as many Lodes back", 0, 4.4, n=3, util=8, note="Does nothing at all to a foe without iron.")
reviewed("aurora_pole_shift", "aurora/PoleShift#tick", "2 as they rise, 7+.4*tier as they are slammed down", 0, 2 + 7 + .4 * 5, n=3, factor=.9, ctrl=4.6,
         note="Everyone within 20 blocks hangs for up to 4.6 s and is rooted 1.2 s more.")
# Sunborn (2.0). Base damage, before NewPowers.grown.
reviewed("sunborn_light_step", "sunborn/SunbornNodes#lightStep", "3 to each foe passed through, blinded 2.5 s", 0, 3, n=2, blocks=12, ctrl=.75, util=4)
utility_reviews("sunborn/SunbornNodes", [("sunborn_sun_dogs", "Sun Dogs: two weak shots beside each Sunshot already paid for, 10 s"),
    ("sunborn_sun_lamp", "Sun Lamp: light and no spawning for 3 minutes; undead under it take 1.5 a second"),
    ("sunborn_sun_shield", "Sun Shield: 5 s that stops shots and drinks light, fire and lightning"),
    ("sunborn_share_the_sun", "Share the Sun: the giver's Daylight becomes a friend's stamina, one for one"),
    ("sunborn_dawn", "Dawn: 15 s of stamina and night vision for friends")])
reviewed("sunborn_searing_point", "sunborn/SunbornNodes.Sear", "10 to the foe kept in sight for 2.5 s; 4 to anyone within 3", 0, 10, factor=.9, extra=4 * .8, note="Lost if it is out of sight for 1.5 s.")
reviewed("sunborn_prominence", "sunborn/SunbornNodes.Prominence", "8 to the first, 4 to those beside it; two more leaps at three quarters", 0, 8, n=3, factor=.9)
reviewed("sunborn_sun_walk", "sunborn/SunbornNodes#walk", "3 to each foe passed through, blinded 3 s", 0, 3, n=2, blocks=30)
reviewed("sunborn_second_dawn", "sunborn/SecondDawn#tick", "nine turns of (1.4+.2*tier) after a full 5 s of drinking; or a pillar of (8+tier) that fades over 30 blocks and blinds", 0, 9 * 2.2, n=2, factor=.85, util=6,
         note="Half as much let go at once; what it drinks adds up to 40% (conditional).")
reviewed("sunborn_sunburst", "sunborn/Sunburst#tick", "8+.6*tier to each foe marked for 2 s, and 8% more for each lens past the first (three foes: four lenses each)", 0, (8 + 3) * 1.24, n=3,
         note="One foe alone takes all twelve lenses: x1.88. Twelve foes take one each.")
# Worldwalking (2.0). Base damage, before NewPowers.grown.
reviewed("worldwalking_splinter", "worldwalking/WorldwalkingNodes#splinter", "3 as the shard goes in; then a seam that goes wherever they go, for 12 s", 0, 3, ctrl=.5, util=16,
         note="The seam is what it is for: stepping to them, sheathing through them.")
utility_reviews("worldwalking/WorldwalkingNodes", [("worldwalking_take_a_hand", "Take a Hand: a friend comes apart with the bearer for 10 s"),
    ("worldwalking_pocket", "Pocket: nine things kept in the old land"),
    ("worldwalking_skip", "Skip: foes within 8 frozen for 1 s; cracks two shards")])
# Heavyweight (2.0). Base damage, before NewPowers.grown and the 15% a weight adds.
reviewed("heavyweight_carry_this", "heavyweight/HeavyweightNodes#carryThis", "3, 25% more for each weight past the first, after 4 s of standing there holding it; a boss takes 6 at once", 0, 3, ctrl=4,
         note="The 4 s are what it is for (2 s for a player). It costs the load too.")
reviewed("heavyweight_punt", "heavyweight/HeavyweightNodes#punt", "3.5 off the boot and 4 where it lands", 0, 7.5, factor=.9, ctrl=.5, blocks=6)
utility_reviews("heavyweight/HeavyweightNodes", [("heavyweight_up_you_get", "Up You Get: a friend who is down is up at once, or 8 health back"),
    ("heavyweight_the_whole_house", "The Whole House: your own home moved, 10 s to lift")])
reviewed("heavyweight_pull_the_rug", "heavyweight/PullTheRug#tick", "2.5 as the ground is pulled, then 7+.8*tier as the wave throws them and 3 as they land", 0, 2.5 + 10.2 + 3, n=3, factor=.8, ctrl=1, util=2,
         note="Telegraphed for a second, and jumping the wave beats it.")
reviewed("heavyweight_is_that_all", "heavyweight/IsThatAll#tick", "4 in the bowl, then 7.5+.9*tier+1.2 for each thing in the heap (10 at most; four counted); those thrown take .55 of it and 5", 0, 4 + 7.5 + 4.5 + 4.8, n=3, factor=.8, ctrl=1.5,
         note="Telegraphed for 2.2 s, and anyone can walk out of the bowl before it closes. A boss takes the heap thrown at it and is never in it.")
reviewed("worldwalking_closing_seams", "worldwalking/ClosingSeams#tick", "9+.8*tier as the cage slams; 2 to whoever tries to walk out of it", 0, 12.2, n=3, factor=.9, ctrl=.5, util=4,
         note="Telegraphed for 1.1 s of cutting, then shut at 1.7 s; walking out of the cage costs the 2.")
reviewed("worldwalking_old_self", "worldwalking/OldSelf#tick", "eleven strikes of 1.8+.2*tier, one every 18 ticks, each through an open seam", 0, 11 * 2.8, factor=.7, extra=11 * .45, old_extra=0, ctrl=1, util=4,
         note="Only what stands where a seam looks can be struck, and only while seams stay open; the extra is the old power's own touch (a chain, a splash).")
# Shade (2.0). Base damage, before NewPowers.grown.
reviewed("shade_do_as_i_do", "shade/ShadeNodes#echo", "your own blows again at 50%, from the far side, for 10 s: about eight of 2.6 land", 0, 8 * 2.6 * .5, factor=.9, ctrl=1, util=6,
         note="Worth what the bearer's own hands are; the foe is also between two of you, so one of you is always behind it.")
utility_reviews("shade/ShadeNodes", [("shade_sleight_of_hand", "Sleight of Hand: a foe's hands emptied; a player's can't close for 3 s"),
    ("shade_go_on_ahead", "Go On Ahead: the shadow scouts up to 48 blocks, and the bearer can follow it there"),
    ("shade_under_my_shadow", "Under My Shadow: a friend unseen for 10 s, and one blow at them wasted"),
    ("shade_follow_me_down", "Follow Me Down: friends within 8 travel under together, and each comes up with one free blow")])
reviewed("shade_low_sun", "shade/LowSun#tick", "7+1.4*tier as everyone's shadow is pulled in under the hand; dragged into a heap, off their feet", 0, 12.6, n=3, factor=.9, ctrl=1.5, util=4,
         note="Telegraphed for the 3 s the light takes to sink, kneeling and in plain sight; walls stop the pull.")
reviewed("shade_cut_loose", "shade/CutLoose#tick", "its own shadow, one strike of 1.2+.25*tier every 22 ticks for 15 s, and each blow the foe lands given back to it (20 at most)", 0, 13 * 2.45, factor=.62, extra=5, old_extra=0, ctrl=1, util=4,
         note="The shadow has to reach it, and the foe can strike back at it; the extra is what it gives back (conditional).")

# Redshift (2.0). Base damage, before NewPowers.grown.
reviewed("redshift_long_exposure", "redshift/LongExposure#tick", "7+1.7*tier to every foe within 16 (twelve at most), all at once as the shutter closes", 0, 13.8, n=3, factor=.9, util=5,
         note="Nothing lands for 3 s, and a foe that has left the picture by then isn't in it.")
reviewed("redshift_the_long_way_round", "redshift/LongWayRound#tick", "16+2.4*tier to whoever is on the line as they come through it", 0, 28, n=2, factor=.75,
         note="Telegraphed by rings bunching up behind the foe on a line fixed at the start; stepping off it beats it.")
reviewed("redshift_escape_velocity", "redshift/RedshiftNodes.Escape", "2 to whoever stands close to the laps; 20 blocks up, out of anything that holds", 0, 2, n=2, blocks=20, util=5)
utility_reviews("redshift/RedshiftNodes", [("redshift_doppler", "Doppler: 10 s of seeing what moves within 32 through walls, by which way it is going"),
    ("redshift_there_and_back", "There and Back: a friend, a villager or something dropped fetched from up to 48 blocks off"),
    ("redshift_take_the_speed", "Take the Speed: a moving thing stopped, and an image for it"),
    ("redshift_out_of_sight", "Out of Sight: 4 s unseen; striking ends it")])
# Overgrowth (2.0). Base damage, before NewPowers.grown.
reviewed("overgrowth_quills", "overgrowth/OvergrowthNodes#quills", "6 to everyone within 3.6, thrown back; it also costs two rings of bark", 0, 6, n=2, factor=.9, ctrl=.4)
reviewed("overgrowth_knot", "overgrowth/Tendril#knot", "3 to each foe on a leash as they meet, tied for 3 s", 0, 3, n=2, ctrl=3, util=3,
         note="Only foes already on a leash: each Tendril was paid for.")
utility_reviews("overgrowth/OvergrowthNodes", [("overgrowth_trellis", "Trellis: a wall to climb for a minute, or a net over a gap"),
    ("overgrowth_poppies", "Poppies: foes who stay in five blocks of them sleep 4 s, and wake to a doubled blow"),
    ("overgrowth_pocket_seed", "Pocket Seed: 2 s of shelter for a friend at 4 hearts, once"),
    ("overgrowth_mast_year", "Mast Year: 6 s of planting in threes; each plant is still paid for once")])
reviewed("overgrowth_four_seasons", "overgrowth/FourSeasons#tick", "3.5 in spring, 1.7 five times in autumn, 7 in winter; hung up through summer", 0, 3.5 + 5 * 1.7 + 7, n=3, factor=.8, ctrl=1.3,
         note="Shown on the ground for a second first, and it never moves; the hits are spread over four seconds.")
reviewed("overgrowth_wood_walks", "overgrowth/WoodWalks#tick", "a bough of 5+2.5*size every 1.3 s from each tree that reaches somebody, for 12 s", 0, 4 * 7.5, n=2, factor=.8, ctrl=.5,
         note="Slow enough to walk away from: about four swings of its nine land. More trees need more plants, each paid for.")
# Entropy (2.0). Base damage, before NewPowers.grown. What breaks is worth 4 (what it holds), 6 (head), 10 (chest), 6 (legs).
reviewed("entropy_scrap", "entropy/EntropyNodes#scrap", "10 s of 1.5+.2*tier more on every open hand, reaching further, and each cut a print (about four land)", 0, 2.3 * 5, factor=.85, util=2)
reviewed("entropy_carrier", "entropy/EntropyNodes#carrier", "a print on everyone within 5 of it, once, whenever it is next among friends (within a minute); a print is worth about 6 of the break it leads to", 0, 6, n=3, factor=.8, util=3,
         note="Nothing happens unless it goes back to them.")
reviewed("entropy_undercut", "entropy/EntropyNodes#undercut", "9 to everyone a felled tree or tower comes down on over 1.2 s, held 1.2 s, and a print", 0, 9, n=2, factor=.8, ctrl=.6, util=2,
         note="Telegraphed by its fall; needs something tall and people beside it.")
reviewed("entropy_ashfall", "entropy/EntropyNodes#ashfall", "8 s of blindness within 6, and a print on whoever it settles on", 0, 3, n=3, factor=.8, ctrl=1.8, util=6)
utility_reviews("entropy/EntropyNodes", [("entropy_good_soil", "Good Soil: 10 s of 1 a second for friends within 5, and crops a step on every 2 s"),
    ("entropy_thin_walls", "Thin Walls: 10 s of seeing and shooting through one wall")])
reviewed("entropy_taken_apart", "entropy/TakenApart#tick", "2 as the palm lands, then 0.8 of each place it uses in 6 s (4, 6, 10, 6), then 2+(1.5+.3*tier) for each that went", 0, 2 + 26 * .8 + 2 + 4 * 2.7, factor=.6, ctrl=1.5, util=4,
         note="Only what the foe tries breaks: one that stands quite still loses nothing.")
reviewed("entropy_handful", "entropy/Handful#sink,close", "3+.4*tier as it sinks, then all four places (26) at .7+.04*tier as the fist closes, to whoever is under the hand and not between its fingers", 0, 5 + 26 * .9, n=3, factor=.5,
         note="Telegraphed for 1.7 s as it fills; between the fingers is safe.")
# Duplication (2.0). Base damage, before NewPowers.grown.
reviewed("duplication_chain_reaction", "duplication/ChainReaction#sweep", "2.7+.55*tier to whoever the line of seven meets, again 0.55 s later at the soonest: two and a half turns, faster as it goes", 0, 3 * 5.45, n=3, factor=.8, ctrl=.6,
         note="It starts slowly, turns one way only, and its reach never changes; the inside of it is as bad as the end.")
reviewed("duplication_doubling", "duplication/Doubling#tramples", "3.6+.55*tier every 0.35 s to whoever the tide runs over, 16 abreast at its widest (about three each)", 0, 3 * 6.35, n=3, factor=.75, ctrl=.7, util=2,
         note="A walk for 1.8 s before it runs, dead straight: off to the side is out of it.")
reviewed("duplication_shield_wall", "duplication/DuplicationNodes#Wall", "6 s of nothing getting past from the front, at a walk", 0, 0, util=16, ctrl=2.7)
utility_reviews("duplication/DuplicationNodes", [("duplication_errand", "Errand: a chest opened from up to 64 blocks off, once one of them has walked there"),
    ("duplication_even_shares", "Even Shares: their hearts shared out again; none are made"),
    ("duplication_take_it", "Take It for You: 10 s of what is meant for a friend landing on a body of theirs"),
    ("duplication_everybody_now", "Everybody Now: 10 s of friends' own blows landing with theirs")])
# Mirage (2.0). Base damage, before NewPowers.grown; what a lie does when it is true is Shape.blow a step of belief (three steps at most).
utility_reviews("mirage/MirageNodes", [("mirage_take_the_blame", "Take the Blame: a foe's friends within 16 turn on it for 6 s"),
    ("mirage_spitting_image", "Spitting Image: a building's picture stood up somewhere else for ten minutes"),
    ("mirage_vacant_lot", "Vacant Lot: a building nobody can see for a minute, and monsters walk by"),
    ("mirage_further_than_you_look", "Further Than You Look: 6 s of blows from within reach falling short"),
    ("mirage_straight_face", "Straight Face: held up to 2 s, a blow goes through and whoever struck is off balance for 1 s"),
    ("mirage_go_on_touch_it", "Go On, Touch It: for 5 s a hand on a lie makes it true instead of finding it out")])
reviewed("mirage_the_floor_is_lava", "mirage/FloorIsLava#burns", "5 a step of belief, and 4 s alight, to whoever is still standing on it", 0, 12.5, n=3, factor=.7, ctrl=2.5, util=2,
         note="Foes hop for as long as they have nothing to climb (8 s at most); whoever is off the ground when it's clapped takes nothing.")
reviewed("mirage_fata_morgana", "mirage/FataMorgana#falls", "8.5 a step of belief, to whoever is still under it, and off balance for 2 s", 0, 22, n=3, factor=.75, ctrl=1.5, util=2,
         note="It has to be looked at first, its shadow is down for a second, and walking out from under it beats it.")


# Every class is an Ultimate (combat/Ultimates). An Offense Ultimate holds its foe for the whole cinematic (hard
# control for that long) and lands its damage on it; anyone near the finish takes a splash, counted as two bystanders at
# the usual 40%. Offense's compulsory 10% is included. Defense and Support Ultimates are shields, heals and buffs: their
# retaliation and end bursts only land on foes who strike or stay close, so they are recorded as conditional riders.
for action, held, splash, ctrl, formula in [
    ("amp_lightning_cannon", 21.5, 5, 5, "five jolts of 1.5, then 14 as the ball is driven home; 5 to up to four near (AmpUltimates.FeedbackLoop)"),
    ("matter_assembly_forge_cannon", 20, 6, 5.5, "2 as the cage shuts, 18 from the hammer; shards 6 within 6 (AssemblyUltimates.GrandDesign)"),
    ("cryokinesis_hailstorm", 21, 6, 5, "3 as the prism seals, 18 as the glacier shatters it; 6 within the impact (CryoUltimates.GlacierFall)"),
    ("electrokinesis_tesla_spire", 22, 4, 5.5, "five bolts of 2 in the cloud, 12 on the slam; 4 arcs into up to four near (ElectroUltimates.Thunderhead)"),
    ("flight_tempest_drill", 21, 6, 6.5, "2 from the dash punch, 4 from the launching uppercut, two blows of 2 in the sky, 11 driven into the ground; 6 within 6 of the crater (FlightUltimates.Stratosphere)"),
    ("hydro_tsunami", 25, 9, 5.5, "six tumbles of 1.5, 6 from the geyser, 10 from the slam; the closing barrel 6 and the whirlpool 3 to those near (HydroUltimates.RiptideBarrel)"),
    ("invisibility_shadow_strike", 22, 6, 5, "four slams of 2.5, 12 as the box bursts; shards 6 within 5 (ForceUltimates.CrushBox)"),
    ("empathic_mimicry_prismatic_overflow", 21.5, 4, 5.5, "one 2.5 strike per remembered power (three at least, five at most; three counted), 14 from the braided lance; 4 within 4 (MimicUltimates.EverythingAtOnce)"),
    ("phasing_phase_eruption", 22, 6, 5.5, "8 as the walls clap, 2 from the pillar, 12 from the boulder; 6 within 4 (DensityUltimates.EarthsEmbrace)"),
    ("pyrokinesis_sunfall", 23, 6, 5.5, "2 from the knee, six blows of 1.5, 4 from the wheel, 8 from the axe kick, dark at the fifth and opened at the sixth; 6 within 5 (PyroUltimates.RisingSun)"),
    ("quake_fissure_maw", 23, 6, 5.5, "seven shakes of 1, 12 from the blast, 4 as the fault erupts; 6 along the fault (QuakeUltimates.Heartquake)"),
    ("radiation_ground_zero", 21, 8, 5.5, "five burns of 1, 16 from the blast and a stage-II dose; 8 and a stage-I dose within 8 (RadiationUltimates.PointOfNoReturn)"),
    ("regeneration_vital_burst", 23, 4, 5, "six blows of 1.5, 14 over the knee; 4 within 4; costs her 4 health, healed back as she lands blows (RegenUltimates.CantStopMe)"),
    ("shapeshifting_many_hands", 24, 5, 5, "2 on the pounce, four mauls of 2.5, 12 on the slam; 5 within 5 (ShapeUltimates.ApexPredator)"),
    ("sonic_resonance_resonance_cascade", 25, 6, 5.5, "five notes of 3, 10 from the scream; 6 in the cone (SonicUltimates.FinalMovement)"),
    ("superspeed_lightning_flurry", 25, 6, 6.5, "3 from the jab, 10 from the uppercut, 2 on the way down, 10 on landing; 6 within 5 (SpeedUltimates.AroundTheWorld)"),
    ("telekinesis_implosion", 22, 6, 5.5, "four swings into rock of 2.5, 12 from the spike; 6 within 5 as the ball bursts (KineticUltimates.WreckingHand)"),
    ("telepathy_psychic_storm", 22, 4, 5.5, "three fears of 2, 16 from the spike, then a stun; 4 to minds near, which turn on one another (TelepathyUltimates.Mindbreak)"),
    ("time_manipulation_hour_hand", 22, 6, 5, "eight cuts in stopped time, all landing at once for 22; 6 within 4. With Hiro's sword, on everyone in the circle (TimeUltimates.TenPastTen)"),
    ("vibe_crosswave", 24.5, 5, 5.5, "five blasts of 2.5 between breaches, 12 from the fall; 5 within 4 (VibeUltimates.DimensionDrop)"),
    ("absorb_hollow", 24, 4, 5.5, "five pulls of 2, 14 from the last tear; 4 within 4 (AbsorptionUltimates.HollowOut)"),
]:
    reviewed(action, "combat/Ultimates; " + formula[formula.rindex("(") + 1:-1], formula[:formula.rindex(" (")], 0, held,
             factor=1.1, extra=splash * .8, old_extra=0, ctrl=ctrl,
             note="An Offense Ultimate: the foe is held for the whole cinematic, so the hold is its control; the splash is two bystanders at 40%.")
# The new world's Offense Ultimates sweep a stretch of ground instead of holding one foe, so three foes are counted in full.
reviewed("aurora_iron_tide", "aurora/AuroraUltimates.IronTide", "5+tier/2 as the wave takes them, 1.5 every 8 ticks while it carries them, 8+tier as it crashes", 0, 7.5 + 6 + 13, n=3, factor=.9, ctrl=2,
         note="Only foes in iron ride it all the way; anyone else is bowled aside before the crash.")
reviewed("worldwalking_thousand_doors", "worldwalking/WorldwalkingUltimates.ThousandDoors", "ten selves for 1.3+.1*tier each, then 8+tier as the bearer comes through; 5 to those near", 0, 10 * 1.8 + 13,
         factor=1.1, extra=5 * .8, old_extra=0, ctrl=3.8, note="Held in the ring of seams from the first cut to the last (3.8 s); the splash is two bystanders at 40%.")
reviewed("heavyweight_big_swing", "heavyweight/HeavyweightUltimates.BigSwing", "11+tier to everything it meets going round, 9 blocks out, then 15+1.6*tier down a line", 0, 16 + 23 * .6, n=3, ctrl=1,
         note="The two halves only both land on someone in front; the line is counted at .6.")
reviewed("shade_falls_first", "shade/ShadeUltimates.FallsFirst", "2 s in the dark, then 15+2.6*tier as each foe's shadow falls and it follows", 0, 28, n=3, factor=.9, ctrl=2,
         note="Everyone within its reach who still has a shadow to cut; whoever is out of it when the lights go is spared.")
reviewed("overgrowth_flytrap", "overgrowth/OvergrowthUltimates.Flytrap", "4+.4*tier as it shuts and three times as it chews, 7+tier as it spits; 4, then 3 three times, to those near", 0, 4 * 6 + 12,
         factor=1, extra=13 * .4 * 2 * .5, old_extra=0, ctrl=3, note="Held from the snap to the spit (3 s); the splash is two bystanders at 40%, half of whom walk out of it.")
reviewed("sunborn_sunspear", "sunborn/SunbornUltimates.Sunspear", "12+2*tier on the mark after a 2 s warning, then 3+.4*tier every 7 ticks to whoever its sweep stands on", 0, 22, n=3, extra=2.5)
reviewed("redshift_dark_star", "redshift/RedshiftUltimates.DarkStar", ".6+.1*tier a second for 5 s to whoever is inside the ring, then 12+1.6*tier as the light comes out", 0, 5 * 1.1 + 20, n=3, factor=.9, ctrl=3,
         note="Everyone within 7 is held and drawn in for 4.3 s; bosses aren't held, only struck.")
reviewed("mirage_nothing_under_them", "mirage/MirageUltimates.NothingUnderThem", "5 s of falling, then 16+2.6*tier as the ground comes true", 0, 29, n=3, factor=.85, ctrl=3,
         note="It opens under a mark a second after it is pointed at; whoever is out of its 12 blocks by then never falls. Players and bosses are held for less.")
reviewed("entropy_everything_goes", "entropy/EntropyUltimates.EverythingGoes", "all four places (26) at .5+.04*tier as the edge comes back, and 3+.6*tier", 0, 26 * .7 + 6, n=3,
         note="It runs out for 1.7 s and waits for 0.8 before anything falls; whoever is past 24 blocks by then loses nothing.")
reviewed("duplication_pile_on", "duplication/DuplicationUltimates.PileOn", "12 of them at .7+.06*tier as they land, then 10+2*tier as it folds; 5+.6*tier to those near", 0, 12 * 1 + 20, factor=1, extra=8 * 2 * .5, old_extra=0, ctrl=3,
         note="Held from the first landing to the fold.")
utility_reviews("combat/Ultimates (Defense and Support)", [
    ("redshift_too_late", "Too Late: 8 s of blows and shots at friends within 12 landing on where they were"),
    ("redshift_everybody_run", "Everybody Run: 12 s of friends within 24 running, mending and leaving late light, which comes home together"),
    ("aurora_magnetosphere", "Magnetosphere: 12 s of shots turned, blasts and lightning at 15%, other blows a third lighter within 12"),
    ("aurora_northern_lights", "Northern Lights: 15 s of leaping, floating, mending and stronger iron for friends within 40; iron-clad foes slowed, pulled down and hurt a little"),
    ("sunborn_aureole", "Aureole: 12 s of shots drunk, outside blows at 40% and inside ones at 75%, within 7"),
    ("sunborn_long_day", "Long Day: 20 s of stamina, mending and sight for friends within 40; foes slowed, undead seared"),
    ("worldwalking_other_side", "Other Side: 8 s of shots and outside blows swallowed by a ring of seams (30 a blow at most) and given back, 12 a blow at most (conditional)"),
    ("worldwalking_crossroads", "Crossroads: a door for everyone, 15 s, to a place stood in today, home or a waymark; friends near it mend"),
    ("heavyweight_hold_up_the_sky", "Hold Up the Sky: 8 s under a roof of earth nine blocks wide that nothing gets through from above; then 9+tier+.7 a hit taken (9 more at most) where it is thrown (conditional)"),
    ("heavyweight_many_hands", "Many Hands: 12 s of lifting and throwing for friends within 24, 6+tier healed, and any who were down are up"),
    ("shade_cupped_hands", "Cupped Hands: 10 s shut inside two hands of shadow, nothing gets in; then they open and throw back half of what they caught, 16 at most (conditional)"),
    ("shade_good_night", "Good Night: 15 s; friends within 32 mended, rested and slept clean; foes asleep until something touches them"),
    ("overgrowth_old_oak", "Old Oak: 12 s of shots caught within 9 and foes swept off (5+tier/2, once in 1.6 s each)"),
    ("overgrowth_harvest_home", "Harvest Home: friends within 24 healed 10+tier, cleansed, all their stamina back, the downed raised"),
    ("entropy_nothing_lands", "Nothing Lands: 10 s, within 12, of shots rotting, bombs coughing and blows of up to 30 folding on a sleeve; the blade that struck breaks (conditional)"),
    ("entropy_good_as_new", "Good as New: friends within 16 healed by 40%+2%*tier, cleansed, 60 stamina, a quarter of their armour's wear mended, the downed got up; then 4+tier and at most 12 more, and four old places, to whoever is in front (conditional)"),
    ("duplication_arm_in_arm", "Arm in Arm: 8 s of a ring 4.6 across nothing walks into or shoots into; a blow that finds it is a twelfth (conditional)"),
    ("duplication_plus_one", "Plus One: 12 s of friends within 24 missed by one blow in two, their own worth half again, and 6+tier mended, 2 of it as the other steps out and the rest as it folds in (conditional)"),
    ("mirage_safe_as_houses", "Safe as Houses: 10 s in a house blows and shots stop at; 5+tier/2 to whoever stood where it went up, and friends inside mend .5+.2*tier a second"),
    ("mirage_youre_fine", "You're Fine: 10 s of friends' blows sliding off within 16, up to 40 each; half of it is true at the end and can't kill"),
    ("absorb_drink", "Take Everything: 10 s of blows landing a third as hard; what was kept bursts into foes within 6, 10 at most each (conditional)"),
    ("absorb_transfusion", "Transfusion: friends within 14 cleansed, healed 6 + level, 12 s of Resistance and Regeneration"),
    ("amp_lights_back_on", "Red Armour: 12 s supercharged, blows 40% lighter; a fork of 2 back into each striker and 3 into the nearest as it burns out (conditional)"),
    ("amp_got_your_back", "Everyone, Now: 12 s Surge for every friend within 14"),
    ("matter_assembly_bulwark_lattice", "Shell of Twelve: each panel stops shots from its side; halves blows once whole"),
    ("matter_assembly_mending_lattice", "Field Hospital: 14 s of mending, cleansing and a layer of hearts under a roof that stops shots"),
    ("cryokinesis_crystal_bastion", "Winter Citadel: walls stop shots, freeze and repel; blows a third lighter; shards as it ends"),
    ("cryokinesis_aurora_veil", "Hibernation: frost armour, a mending cocoon once, chill on foes"),
    ("electrokinesis_faraday_cage", "Storm Shell: shots struck down, strikers shocked, jammed and put on the line, banked charge poured into the nearest (conditional)"),
    ("electrokinesis_jumpstart", "Restart: three beats, then health, cleansing, stamina, full suits and a 12 s boost for friends within 16; the downed get up"),
    ("flight_gale_wall", "Eye of the Storm: shots flung away, foes thrown out, blows lighter; 4 to those near when it breaks (conditional)"),
    ("flight_formation_flight", "Airlift: friends lifted out of reach, mending, shots halved"),
    ("hydro_tidal_dome", "Undertow Dome: shots sink, foes swept out and soaked, a third less harm inside; 4 to those near as it falls (conditional)"),
    ("hydro_healing_spring", "Monsoon: 15 s of rain that mends and cleanses, two springs, soaks and slows foes"),
    ("invisibility_refraction_cloak", "Mirror Skin: shots turned back at the shooter, blows under half, strikers rippled back"),
    ("invisibility_prism_haze", "Vanishing Act: friends hidden in 10-point bubbles, foes dazzled"),
    ("empathic_mimicry_empathic_ward", "Mirror Soul: blows halved, the other half (up to 8) sent back at the striker (conditional)"),
    ("empathic_mimicry_kindred_light", "Shared Gift: heals and cleanses friends and lends each a remembered power for 15 s"),
    ("phasing_dense_bulwark", "Stone Fortress: half harm, slabs stop shots, close foes shackled; 5 from each flung slab (conditional)"),
    ("phasing_phase_field", "Mountain Hall: a dome that stops shots, pushes foes out, mends and halves harm"),
    ("pyrokinesis_ember_shroud", "Living Flame: fireproof, blows 40% lighter, shots burnt up, strikers put out and thrown; all of them opened as it ends (conditional)"),
    ("pyrokinesis_hearthfire", "Bonfire Vigil: 15 s of healing, warmth and a flame cocoon once; foes driven back burning, and dark if they burned already"),
    ("quake_stone_rampart", "Pressure Barrier: shots turned back, strikers blown away for 2, a third less harm; 3 as it pops (conditional)"),
    ("quake_bedrock_stance", "Groundswell: friends can't be knocked down, take less harm, and their blows carry a shockwave"),
    ("radiation_containment_dome", "Lead Heart: shots swallowed, blows 40% lighter and banked as heat; the blast is 2 + banked/3, at most 10 (conditional)"),
    ("radiation_reactor_hearth", "Cherenkov Hearth: 15 s of mending, a layer of hearts, faster stamina and cured sickness; foes close are dosed"),
    ("regeneration_undying", "Unkillable: the last heart can't be taken, blows halved and banked, a heart a second; the banked burst is conditional"),
    ("regeneration_lifebloom", "Lifeblood: half health back to friends within 16 and one caught killing blow each"),
    ("shapeshifting_plate_mail", "Living Fortress: blows under half, no knockback, 2 back to each striker, 4 as the plates burst (conditional)"),
    ("shapeshifting_masquerade", "Many Faces: four copies draw every hunter; friends mend and move quicker"),
    ("sonic_resonance_silence_dome", "Dead Air: shots drop, foes inside hushed, weakened and slowed; 4 to those inside as it breaks (conditional)"),
    ("sonic_resonance_battle_hymn", "Anthem: chords every 2 s that mend, strengthen and harden friends"),
    ("superspeed_phase_blur", "Between Heartbeats: three illusions fight enemies within 32 for 12 s, 2 a blow (about one a second each, three blows to break one); blows on you at half (conditional)"),
    ("superspeed_relay_run", "Rescue Run: every friend within 32 brought to your side, healed 6 + tier, cleansed and quickened"),
    ("telekinesis_debris_halo", "Stop Everything: shots stopped ten blocks out and thrown back, foes held at arm's length"),
    ("telekinesis_gathering_hand", "Cradle: friends gathered under two hands that stop shots, swat foes back for 2 and halve harm"),
    ("telepathy_blind_spot", "Not Here: hunters within 24 lose you and follow three copies"),
    ("telepathy_hive_mind", "One Mind: up to eight friends share wounds, voices, sight of foes, haste, strength and mending"),
    ("time_manipulation_time_loop", "Lifeline: a killing blow sends you back to the marked moment, stops your attackers and fills your dial"),
    ("time_manipulation_borrowed_time", "Borrowed Hours: friends quickened, 20 stamina back, cooldowns halved, a second each; foes slowed"),
    ("vibe_mirror", "Between Worlds: blows pass through you, shots go back out beside the shooter"),
    ("vibe_sanctuary", "Safe Harbor: friends brought through breaches to your side and hidden from hunters while they mend"),
])

# Every fighting move is reviewed separately, even when two hands share a formula or two moves share a price.
# Knockback impulses are not a multi-second root; only sustained lifts/holds get the hard-control rate.
# A dodge's price covers motion/evasion plus its conditional counter; a free loaded strike belongs to that dodge.
STYLE_FILES = {"pyrokinesis":"pyro/PyroCombat", "electrokinesis":"electro/ElectroCombat", "hydrokinesis":"hydro/HydroCombat",
               "superspeed":"speed/SpeedStyle", "quake":"quake/QuakeStyle", "cryokinesis":"cryo/CryoStyle",
               "phasing":"phasing/EarthStyle", "regeneration":"regeneration/RegenStyle", "invisibility":"invisibility/ForceStyle",
               "telekinesis":"telekinesis/KineticStyle", "vibe":"vibe/VibeStyle",
               "aurora":"aurora/LodestoneStyle", "sunborn":"sunborn/SunshotStyle", "worldwalking":"worldwalking/ShardStyle", "redshift":"redshift/PassingStyle",
               "heavyweight":"heavyweight/GrapplerStyle",
               "shade":"shade/ShadowboxingStyle",
               "overgrowth":"overgrowth/WillowStyle",
               "entropy":"entropy/OpenHandStyle",
               "duplication":"duplication/TagStyle",
               "mirage":"mirage/MisdirectionStyle",
               "time_manipulation":"time/TimeCombat"}
for power, strike_old, strike_new, fin_old, fin_new, low_old, low_new in [
    ("pyrokinesis",2.4,1,5,.8,3.5,.8), ("electrokinesis",2.4,1,5,1.2,3.5,1.2),
    ("hydrokinesis",2.4,1,10.5,2.55,3.5,1.2), ("superspeed",3.9,1.17,5,1.2,3,1),
    ("quake",2.4,1,5,1.6,3.5,1.6), ("cryokinesis",2.4,1,6,2,2.8,1),
    ("phasing",2.75,.85,6.5,1.2,2.8,1), ("regeneration",3.5,1,6,2,4,1.6),
    ("invisibility",2.4,1,5,1.2,3.5,1.2), ("telekinesis",2.3,.6,7.9,1.8,2.3,1.2),
    ("vibe",2.4,.75,5.5,2.5,3.5,1.2),
]:
    source = STYLE_FILES[power]
    factor = .85 if power == "superspeed" else 1
    # Puppeteer also inflicts .5x on the thrown body and .8x on a second body in a collision.
    extra, old_extra = ((.6*.5 + .4*.6*.8), (1.5 + .4*2.3*.8)) if power == "telekinesis" else \
                       ((.4*.4), (.4*1.3)) if power == "vibe" else (0, 0)
    for hand in ("lead", "rear"):
        reviewed(f"style_{power}_{hand}", source, {
            "pyrokinesis":"2+.4*tier + 2 s ignition -> .8+.2*tier, jab lights them 3 s, cross takes the fire off again (dark)",
            "hydrokinesis":"2+.4*tier -> 1.1 out, 1.2 round (times the Level's growth); nothing while the water is away and out of reach of them",
            "superspeed":"3*(1+.3*tier) -> 3*(.3+.09*tier); all three invulnerability-reset hits land",
            "telekinesis":"2+.3*tier -> .5+.1*tier; collision adds .5x to body and .8x to next foe",
            "vibe":"2+.4*tier -> .6+.15*tier; secondary 1+.3*tier -> .3+.1*tier, counted at 40%",
        }.get(power, f"unlock-tier hit {strike_old:g} -> {strike_new:g}; optional resource/counter multipliers retained"),
                 strike_old, strike_new, factor=factor, extra=extra,
                 old_extra=old_extra + (2*.6 if power == "pyrokinesis" else 0), cost=2)
    fin_cost = STYLE_OVERRIDES.get((power,"finisher"), 5)
    fin_n = 1 if power in ("superspeed","cryokinesis","regeneration","telekinesis","vibe","hydrokinesis") else 3
    low_n = 1 if power == "regeneration" else 3
    reviewed(f"style_{power}_flourish", source, {
        "pyrokinesis":"3+tier + 4 s ignition -> .4+.2*tier + 2 s ignition, and opens whoever the cross left dark (a third of a burst: the three strikes pay for it)",
        "hydrokinesis":"5 daggers*(1.5+.3*tier) -> 2.4 to each it goes through on the way home, as it freezes",
        "telekinesis":"lift 1.5+.2*tier + slam 4+tier -> .4+.1*tier + .8+.2*tier; hangs 9 ticks",
    }.get(power, f"unlock-tier finisher {fin_old:g} -> {fin_new:g}"), fin_old, fin_new,
             n=fin_n, factor=.85 if power in ("hydrokinesis","telekinesis") else 1,
             ctrl=.45 if power == "telekinesis" else .5 if power == "cryokinesis" else 0,
             util=2.5 if power == "superspeed" else 1 if power in ("electrokinesis","phasing","regeneration") else 0,
             extra=.6 if power == "pyrokinesis" else 0, old_extra=4*.6 if power == "pyrokinesis" else 0, cost=fin_cost)
    reviewed(f"style_{power}_low", source, f"unlock-tier low strike {low_old:g} -> {low_new:g}", low_old, low_new,
             n=low_n, util=1 if power in ("electrokinesis","cryokinesis","phasing","regeneration","vibe","superspeed") else 0,
             extra=.6 if power == "pyrokinesis" else 0, old_extra=3*.6 if power == "pyrokinesis" else 0, cost=fin_cost)
    for move in ("dodge", "back_dodge", "counter"):
        # Counters are contingent on a successful paid evasion/brace. Their loaded strike is not a new free cast.
        reviewed(f"style_{power}_{move}", source, {
            "pyrokinesis":"side step 0; back flip 3+.6*tier + 1 s ignition (was 3 s); counter loads a 2.2x rear fist",
            "electrokinesis":"side step 0; Flashback 3+.6*tier; counter 1.6x spark + three .7x chain hops",
            "hydrokinesis":"Flow Step 0; back Geyser 1.6; the counter brings home what was left standing",
            "superspeed":"skids deal 0; conditional Too Slow is 6*(.9+.3*tier)",
            "quake":"dodges deal 0; Rebound (.8+.2*tier)*power plus a loaded 1.8x palm",
            "cryokinesis":"dodges deal 0; counter freezes one attacker and loads a 2.4x shatter jab",
            "phasing":"slides deal 0; Neutral Jing pillar (PILLAR_DAMAGE+tier)*Root, then a 1.5x claw",
            "regeneration":"braces deal 0; Payback adds .8*banked incoming damage",
            "invisibility":"dodges deal 0; counter fires five shards (.8+.2*tier each)",
            "telekinesis":"dodges deal 0; counter holds attacker 30 ticks and loads a 2x swat",
            "vibe":"hop 0; Fold Back 3+.6*tier; counter from behind 1.5+.5*tier",
        }[power], cost=STYLE_OVERRIDES.get((power, "back_dodge" if move == "back_dodge" else "dodge"), 11 if move == "back_dodge" else 8),
                 note="Motion/evasion/brace and a successful counter share this paid budget; counter damage is conditional, not a zero-cost standalone attack.")


def amended_review(action, *args, **kwargs):
    """Replace an opening classification after following its delegated/retaliatory damage path."""
    if action not in DAMAGE_AUDIT:
        raise ValueError(f"Not previously reviewed: {action}")
    del DAMAGE_AUDIT[action]
    reviewed(action, *args, **kwargs)


amended_review("radiation_glowing_path", "radiation/RadiationSkills#tick; radiation/RadiationService#tick; radiation/RadiationSickness#applyEffectTick",
               "8 s laying 5 s patches; sickness capped at amplifier 2 (1.5/s); overlapping patches do not deal separate direct hits", 13*1.5, n=2, factor=.6,
               note="Upper bound 13 s including the last patch's sickness tail; first stages are weaker. Half-Life/Catastrophe are optional upgrades.")
amended_review("radiation_1_1", "radiation/RadiationSkills#onHurt", "repeated doses stacking to amplifier 5 -> stage-I dose only when not already sick; at most 13 s stage I including tail", 36, 6.5,
               factor=.6, util=16, note="Retaliation no longer refreshes its own pulse timer on every melee blow or climbs to stage VI. Lead Skin still protects its owner.")
amended_review("phasing_2_1", "phasing/DensityService#surface", "6+tier -> 3+tier on surfacing; Uproot doubles a previously embedded target", 8, 5, n=2, ctrl=.5, util=4)
DAMAGE_AUDIT["phasing_0_1"]["ctrl"] = 2.5  # A wall pin is 50 ticks; an unobstructed drag is only 14.

for power, old, new, factor, extra, old_extra, ctrl, blocks in [
    ("pyrokinesis", 2.4*2.2, 1*2.2, 1, .6, 5*.6, 0, 4.8),
    ("electrokinesis", 2.4*1.6*1.84, 1*1.5*1.84, 1, 0, 0, 0, 4.5),
    ("hydrokinesis", 2.4*1.6, 1*1.6, 1, 0, 0, .25, 4.6),
    ("superspeed", 6*1.2, 6*.24, .85, 0, 0, 0, 5),
    ("quake", 5+2.4*1.8, 1+1*1.8, 1, 0, 0, 0, 4),
    ("cryokinesis", 2.4*1.6*2, 1*1.2*2, 1, 0, 0, .1, 4),
    ("phasing", 2+2.75*1.4*1.5, .7+.85*1.4*1.5, 1, 0, 0, 0, 3.5),
    ("invisibility", 5*2.4, 5*.5, .85, 0, 0, 0, 4),
    ("telekinesis", 4.6+1.5+.4*4.6*.8, 1.2+.6+.4*1.2*.8, 1, 0, 0, .1, 4),
    ("vibe", 5, 2, 1, 0, 0, 0, 3.6),
]:
    amended_review(f"style_{power}_counter", STYLE_FILES[power], {
        "pyrokinesis":"loaded (.8+.2*tier)*2.2; ignition 5 -> 1 s (normal strike's old base 2+.4*tier)",
        "electrokinesis":"loaded (2+.4*tier)*1.6 -> (.8+.2*tier)*1.5; three .7x hops add .84x at 40% spread",
        "hydrokinesis":"loaded (2+.4*tier)*1.6 -> one trip home through them, plus a short pull",
        "superspeed":"6*(.9+.3*tier) -> 6*(.18+.06*tier)",
        "quake":"Rebound 4+tier -> .8+.2*tier PLUS a loaded 1.8x palm",
        "cryokinesis":"loaded (2+.4*tier)*1.6*2 -> (.8+.2*tier)*1.2*2; hitting shatters and ENDS the 40-tick freeze",
        "phasing":"pillar 1.5+.5*tier -> .5+.2*tier PLUS (.7+.15*tier)*1.4 gauntlet*1.5 loaded; Root is conditional",
        "invisibility":"five shards*(2+.4*tier) -> five*(.4+.1*tier), StyleHits resets invulnerability for each",
        "telekinesis":"loaded swat 2x base; body collision 1.5 -> .5x damage and a second foe .8x, weighted .4; swat ENDS the grip",
        "vibe":"4+tier -> 1.5+.5*tier, from a tear behind the attacker",
    }[power], old, new, factor=factor, extra=extra, old_extra=old_extra, ctrl=ctrl, blocks=blocks,
         cost=STYLE_OVERRIDES.get((power,"dodge"),8),
         note="Includes the paid dodge's travel. Full freeze/grip duration and immediate loaded release are alternatives, not additive control. Counter requires a successfully evaded blow.")
for power, old, new, factor, extra, old_extra, ctrl, blocks in [
    ("pyrokinesis",4.2,1.6,1,.6,1.8,0,4.5), ("electrokinesis",4.2,4.2,.75,0,0,0,4.5),
    ("hydrokinesis",4.2,2,1,0,0,.5,4.5), ("vibe",4.2,4.2,.75,0,0,0,4),
]:
    amended_review(f"style_{power}_back_dodge", STYLE_FILES[power], {
        "pyrokinesis":"flip 3+.6*tier -> 1+.3*tier; ignition 3 -> 1 s",
        "electrokinesis":"Flashback 3+.6*tier after a delayed public static burst",
        "hydrokinesis":"Geyser Vault 3+.6*tier -> 1.6 (times the Level's growth)",
        "vibe":"Fold Back 3+.6*tier after its 12-tick warning",
    }[power], old, new, n=2, factor=factor, extra=extra, old_extra=old_extra, ctrl=ctrl, blocks=blocks, cost=11,
         note="The immediate special back-dodge attack; a successful evasion may additionally earn the counter reviewed separately.")

DAMAGE_AUDIT["style_phasing_lead"]["formula"] = "2.4+.35*tier -> .7+.15*tier, times Root"
DAMAGE_AUDIT["style_phasing_rear"].update(before=2.75*1.4, after=.85*1.4,
    formula="(2.4+.35*tier)*1.4 -> (.7+.15*tier)*1.4; the rear hand always wears its gauntlet, times Root")


# The new world's two styles (2.0): written to the 2-per-point rule from the start, so there is no "before".
for power, strike, fin, fin_n, low, low_n, counter, words in [
    ("aurora", .8, 1.5, 1, 1.1, 3, 1 + .8 * 2, ("jab .7+.1*tier, pulling the foe onto the next", "kick 1.1+.2*tier; 1.5+.2*tier more on the wall it meets (conditional)",
        "sweep .8+.15*tier, off their feet", "ring 1, then a jab at 2x")),
    ("sunborn", .75, 1.6, 2, 1.4, 2, 1.2 + .75 * 2, ("shot from the hip .65+.1*tier, 18 blocks", "both hands 1.2+.2*tier, through the first foe",
        "crescent kick 1+.2*tier, then a step out of reach", "the afterimage's shot 1.2, then a shot at 2x")),
    ("worldwalking", .87, 1.5, 2, 1.05, 3, .9 + .87 * 2, ("cut .75+.12*tier", "the third cut 1.3+.2*tier, leaving a seam", "low turning cut .9+.15*tier",
        "the pieces cut on their way back .9, then a cut at 2x")),
    ("redshift", .87, 1.5, 1, 1.05, 3, .98 + .87 * 2, ("palm or elbow in passing .75+.12*tier", "shoulder 1.3+.2*tier, and two images after it at .6 (earned by running)", "low sweep .9+.15*tier, off their feet",
        "the image they hit runs through them for .98, then a palm at 2x")),
    ("heavyweight", .93, 1.62, 1, 1.46, 2, .95 + .87 * 2, ("forearm .75+.12*tier, shoulder .85+.13*tier (15% more for each weight held)", "up, over and down 1.4+.22*tier, on their back",
        "boot 1.3+.16*tier, shoved", "over backwards .8+.15*tier, then a strike at 2x")),
    ("shade", .87, 1.62, 1, 1.05, 3, 1 + .87 * 2, ("blow .75+.12*tier", "their own shadow from behind, 1.4+.22*tier", "a cross at the shadow on the ground .9+.15*tier, off their feet",
        "a hand under the chin .95+.05 a Power Level, then a blow at 2x")),
    ("overgrowth", .85, 2.2, 1, 1.55, 3, .85 * 2, ("a cane .75+.1*tier, .6x to anyone beside", "a root 1.2+.2*tier that throws them up, with a burr on", "a low turn .8+.15*tier, off their feet",
        "the bend comes out of the back: a cane at 2x that throws")),
    ("entropy", .83, 1.4, 1, 1.4, 1, 1 + .83 * 2, ("open hand .7+.1*tier (heel) or .75+.12*tier (back of it)", "both palms 1.2+.2*tier, and a free print",
        "palm to the knee 1.2+.2*tier, and old legs get older", "a hand down the arm that swung (what it holds breaks on its next blow), then a palm at 1.8x")),
    ("duplication", .86, 1.6, 1, 1.4, 1, 1.1 + .86 * 1.8, ("jab .75+.11*tier, and the next one's hook .8+.13*tier (each of them in reach adds half again)", "over its bent back with a heel 1.35+.24*tier",
        "both go low 1.2+.2*tier, off its feet", "both sides of them shut with it in between .9+.05 a Power Level, then a jab at 1.8x")),
    ("mirage", .87, 1.62, 1, 1.05, 3, 1 + .87 * 2, ("a blow from the side they aren't watching .75+.12*tier (first) or .8+.13*tier (second)", "a hammer that isn't there, 1.4+.22*tier to whoever is under it",
        "their feet from under them .9+.15*tier", "just in reach .95+.05 a Power Level, then a blow at 2x")),
    # Space-Time's, remade with the rest of it. Each touch also takes a second (one a foe every 4 s), which is its own reward.
    ("time_manipulation", .85, 1.45, 1, 1.4, 1, .85 + 1.5, ("two fingers or a palm .75+.1*tier; takes its second", "a snap of the fingers 1.25+.2*tier, and every second held ends at once",
        "two fingers behind the knee 1.2+.2*tier, off its feet", "Not There: the blow it threw, turned round on the next strike: 1.5 at least, and its own damage, 8 at most, if it hits harder than that")),
]:
    source = STYLE_FILES[power]
    for hand in ("lead", "rear"):
        reviewed(f"style_{power}_{hand}", source, words[0], 0, strike, cost=2)
    reviewed(f"style_{power}_flourish", source, words[1], 0, fin, n=fin_n, util=1 if fin_n == 1 else 0, cost=5)
    reviewed(f"style_{power}_low", source, words[2], 0, low, n=low_n, util=1 if low_n == 1 else 0, cost=5)
    reviewed(f"style_{power}_dodge", source, "0: moves only", cost=8)
    reviewed(f"style_{power}_back_dodge", source, "0: moves only", cost=11)
    reviewed(f"style_{power}_counter", source, words[3], 0, counter, blocks=5, cost=8, note="Earned by a blow slipped; its price is the dodge's.")


def damage_reviews(trees):
    """Fail closed on missing/obsolete reviews; render all measurements, not just the fixes."""
    nodes = {}
    for tree in trees:
        power = tree["power"]
        for branch, lane in enumerate(tree["branches"]):
            for row, node in enumerate(lane):
                if node.get("active", row == 1):
                    nodes[node.get("id", f"{power}_{branch}_{row}")] = node
        nodes.update({node["id"]: node for node in tree.get("styles", [])})
    expected = set(nodes) | {f"style_{p}_{m}" for p in STYLE_POWERS for m in ("lead","rear","flourish","low","dodge","back_dodge","counter")}
    missing, obsolete = expected - DAMAGE_AUDIT.keys(), DAMAGE_AUDIT.keys() - expected
    if missing or obsolete:
        raise ValueError(f"Damage review coverage: missing {sorted(missing)}, obsolete {sorted(obsolete)}")
    rows = []
    for action, a in DAMAGE_AUDIT.items():
        node = nodes.get(action, {})
        cost = a["cost"] if a["cost"] is not None else node["energy"]
        if a["cost"] is None and node.get("role") and not node.get("design_energy"):
            # A Super: priced by what a full meter is worth, not by stamina it doesn't cost.
            cost = SUPER_WORTH[node["role"]]
        spread = 1 + .4 * min(max(a["n"], 1) - 1, 4)
        reserve = value(n=a["n"], ctrl=a["ctrl"], util=a["util"], blocks=a["blocks"])
        budget = max(0, (cost - reserve) / (2 * spread))
        old = a["before"] * a["factor"] + a["old_extra"]
        new = a["after"] * a["factor"] + a["extra"]
        error = abs(new / budget - 1) if budget > 1e-6 else (0 if new == 0 else math.inf)
        changed = old != new
        if (old or new) and error > .300001:
            raise ValueError(f"{action}: damage {new:g}, implied {budget:g}, error {error:.1%}")
        rows.append(a | dict(action=action, cost=cost, tier=nodes.get(action, {}).get("level", 1 if action.endswith(("_lead","_rear")) else 2),
                             budget=budget, old=old, new=new, reserve=reserve, changed=changed))
    return rows


def cost_of(a, slot):
    if a["fixed"] is not None:
        return a["fixed"]
    lo, hi = BANDS[slot]
    return int(max(lo, min(hi, round(value(**a["effect"])))))


def cooldown_of(a, cost):
    if a["cd"] is not None:
        return a["cd"]
    seconds = max(.5 if a["role"] == "basic" else 1.0, cost * ROLE_CD[a["role"]])
    # Quarter seconds for quick moves, whole seconds for long ones.
    return round(seconds * 4) / 4 if seconds < 10 else float(round(seconds))


def load_dump():
    if not DUMP.exists():
        sys.exit(f"{DUMP} is missing: run the game tests once (BalanceDumpGameTests writes it).")
    return {a["id"]: a for a in json.loads(DUMP.read_text(encoding="utf-8")) if "error" not in a}


def core_table(dump):
    rows = []
    for action, a in A.items():
        d = dump.get(action)
        if d is None:
            sys.exit(f"{action} isn't in the dump")
        tier = a["tier"]
        slot = SLOT[d["kind"].split(":")[1]]
        if a["effect"].get("ult") and slot != 5:
            sys.exit(f"{action}: only a slot-5 key gets the ultimate premium")
        raw = d["raw"][tier - 1]
        row = dict(power=a["power"], action=action, unlock=tier)
        if a["passthrough"]:
            # An Echo: the copied move's own balanced cost and cooldown, times the copy tax.
            copy_energy, copy_cooldown = a["copy"] or (COPY_ENERGY, COPY_COOLDOWN)
            row.update(energy=-1, cooldown=-1, copy_energy=copy_energy, copy_cooldown=copy_cooldown)
        else:
            cost = cost_of(a, slot)
            cd = cooldown_of(a, cost)
            row.update(energy=cost, cooldown=int(round(cd * 20)), base_energy=raw["energy"], base_cooldown=raw["cooldown"])
        if a["drain"]:
            row["drain"] = a["drain"]
        if a["per_block"]:
            row["per_block"] = a["per_block"]
        row["role"] = a["role"]
        row["note"] = a["note"]
        rows.append(row)
    for power in STYLE_POWERS:
        for move, (base, cost) in STYLE.items():
            cost = STYLE_OVERRIDES.get((power, "dodge" if move == "lunge" else move), cost)
            row = dict(power=power, action=f"style_{power}_{move}", energy=cost, base_energy=base)
            if move == "dodge":
                row.update(cooldown=STYLE_DODGE_COOLDOWN_OVERRIDES.get(power, STYLE_DODGE_COOLDOWN), base_cooldown=18)
            if move == "lunge":
                row.update(cooldown=STYLE_LUNGE_COOLDOWN, base_cooldown=STYLE_LUNGE_COOLDOWN,
                           note="Movement + Forward; cooldown is Level 1's, shortening 5% a level to 30% at Level 15")
            row["role"] = "style"
            rows.append(row)
    for action, (power, energy, cooldown, drain, unlock, note) in KIT.items():
        d = dump.get(action)
        if d is None or d["kind"] != "kit":
            sys.exit(f"{action} isn't a kit action in the dump")
        raw = d["raw"][unlock - 1]
        rows.append(dict(power=power, action=action, unlock=unlock, energy=energy, cooldown=cooldown,
                         base_energy=raw["energy"], base_cooldown=raw["cooldown"], drain=drain, role="kit", note=note))
    for action, (power, drain, note) in HELD.items():
        rows.append(dict(power=power, action=action, energy=0, base_energy=0, drain=drain, role="held", note=note))
    for combo, (first, second) in COMBOS.items():
        energy, cooldown = COMBO
        rows.append(dict(power=first, action=f"combo_{combo}", energy=energy, base_energy=20, cooldown=cooldown,
                         base_cooldown=1200, role="combo", note=f"with {second}"))
    # The one with no foe in it, and the only one that breaks blocks (combo/TrueBlue): dearer, and a longer wait.
    rows.append(dict(power="aurora", action="combo_true_blue", energy=TRUE_BLUE[0], base_energy=20, cooldown=TRUE_BLUE[1],
                     base_cooldown=1200, role="combo", note="with sunborn"))
    rows.append(dict(power="empathic_mimicry", action="mimicry_switch", energy=MIMIC_SWITCH, base_energy=MIMIC_SWITCH,
                     role="switch", note="switching sets on the memory wheel; half with Light Heart; never pauses recovery"))
    return rows


# Skill-tree actives: keep each node's place relative to its neighbours, pull it into its band.
SKILL_BANDS = {"early": (12, 26, 20), "late": (14, 32, 24), "signature": (45, 60, 52)}
# Every class ability is a Super: free to cast and with no cooldown, because it waits on a full Super meter. In the
# damage review a full meter is worth this much stamina of effect, by role. These are exactly what the old price and wait
# came to (58 stamina + 0.2 a second of 150 s for Offense; 50 + 0.2 x 120 Defense; 52 + 0.2 x 135 Support), so every
# Ultimate's reviewed damage stands as it was.
SUPER_WORTH = {"offense": 88, "defense": 74, "support": 79}
LANE_LEVELS = [1, 2, 3, 3, 4, 5]
# Tiers stop at 5 (Power Level 15), so a node that opens later carries its own Power Level ("power_level"); its tier
# stays 5 for damage formulas and for the action it casts. 1.2 (December 2026): every tree stopped at 15, so the climb to
# 20 earned nothing; capstones now wait for Level 18, and Evolving (20) lets a build take a second one
# (SkillTreeService.capstones). The Super opens at 15 too (SuperMeter.UNLOCK) and grows through five Ultimate Levels.
CAPSTONE_POWER_LEVEL = 18
POWER_LEVEL_MAX = 20  # PowerLevels.MAX
# The new world's powers (2.0): four branches, every node at the Level its page gives it (the tree's own "power_level"),
# up to 30, and no lines between nodes (SkillCatalog.reached): "requires" is only a skill a node does nothing without.
NEW_POWERS = ("aurora", "sunborn", "worldwalking", "redshift",
              "heavyweight",
              "shade",
              "overgrowth", "entropy", "duplication", "mirage")
NEW_LEVEL_MAX = 30  # PowerLevels.NEW_MAX
# Old powers made again on the same kit (newpower/Remade): their nodes keep their own Levels too, in three branches up to 20.
REMADE = ("electrokinesis", "vibe", "time_manipulation", "pyrokinesis", "hydrokinesis")
OWN_LEVELS = NEW_POWERS + REMADE


def opening(power, n, level):
    """The Power Level a node opens at before anything it needs is asked: a new power's node keeps its own."""
    if power in OWN_LEVELS:
        return n.get("power_level", LEVELS[level])
    return CAPSTONE_POWER_LEVEL if n.get("capstone") else LEVELS[level]


# Nodes priced outside the bands, as (stamina, cooldown ticks). Barrel Roll is a dodge: a little stamina each time and
# no cooldown (Trello, November 2026); it can't be repeated while one is still under way. Perception is held: 14 to
# start, then 3 a second (2 with Long Perception, Perception's Rank III reward, in AdvancedTechniques) while recovery waits, like Between Seconds'
# 10 + 5/s; its 3 seconds of cooldown only stop a restart straight after ending it (Trello, December 2026).
# Share the Sun gives away the wielder's own Daylight one for one, so the stamina is only the effort of passing it on.
# Pocket is a bag: opening it costs a cut's effort.
SKILL_FIXED = {"flight_1_1": (4, 0), "superspeed_perception": (14, 60), "sunborn_share_the_sun": (8, 100), "worldwalking_pocket": (8, 60),
               "heavyweight_the_whole_house": (40, 1200)}

# Player-facing formulas belong beside the reviewed damage, so regeneration cannot restore old numbers.
DESCRIPTION_EDITS = {
    "quake_0_1": [("7 + level damage", "10 + level damage")],
    "radiation_0_1": [("8 + level damage", "4 + 0.5 per level damage")],
    "radiation_1_1": [("anything that hits you in melee meanwhile is dosed", "melee attackers without Radiation Sickness receive a first-stage dose; further hits do not stack or refresh it")],
    "invisibility_cloak_field": [("One press of Crush closes them all.", "One press of Crush closes them all, each dealing 12% of a single Bubble's crush damage.")],
    "phasing_phase_carry": [("for 5 + level", "for 0.8 + 0.2 per level")],
    "amp_1_1": [("everyone within five blocks takes 6 + level (more with Charge), double where you're closed in", "everyone within five blocks is stunned for five seconds. It spends up to 30 Charge for damage equal to Charge spent / 30, doubled where you're closed in"), ("foes left at half a heart are stunned for five seconds", "damage leaves at least half a heart")],
}
DESCRIPTION_DETAILS = {
    "flight_2_1": "The updraft deals 6 damage.",
    "flight_thunderclap": "The burst deals 7 + 0.05 per Momentum spent.",
    "cryokinesis_0_1": "The lance deals 8 + tier damage.",
    "cryokinesis_2_1": "The front deals 5 damage before shattering bonuses.",
    "cryokinesis_brittle_constellation": "Each fracture deals 6 damage, or 9 with the stronger chain upgrade.",
    "time_manipulation_singularity": "Core tears deal 0.6 + 0.1 per tier each half-second; collapse deals 3 + 0.5 per tier before falloff.",
    "radiation_heat_vent": "The hit deals 1.5 + Core vented / 30, plus four seconds of burning.",
    "phasing_2_1": "The uppercut deals 3 + tier damage.",
    "amp_doorbuster": "The blast deals 1.5 damage.",
}
CORE_DESCRIPTION_DETAILS = {
    "speed_cyclone": "Cyclone and Wind Arms drain %s stamina per second from the start; an anchored tornado keeps charging until it ends. Past an empty bar it over-exerts until your body gives out.",
    "flight_cyclone": "Tempest drains %s stamina per second, including its windup; past an empty bar it over-exerts until your body gives out.",
    "hydro_maelstrom": "The waterspout drains %s stamina per second; past an empty bar it over-exerts until your body gives out.",
}


def normalize_descriptions(trees, language):
    nodes = {}
    for tree in trees:
        for b, lane in enumerate(tree["branches"]):
            for row, node in enumerate(lane):
                nodes[node.get("id", f"{tree['power']}_{b}_{row}")] = node
        nodes.update({node["id"]: node for node in tree.get("styles", [])})
    for action, edits in DESCRIPTION_EDITS.items():
        text = nodes[action]["description"]
        for old, new in edits:
            if old in text:
                text = text.replace(old, new)
            elif new not in text:
                raise ValueError(f"Description changed underneath the damage review: {action}: {old}")
        nodes[action]["description"] = text
        language[f"action.heroesevolved.{action}.desc"] = text
    for action, detail in DESCRIPTION_DETAILS.items():
        text = nodes[action]["description"]
        if detail not in text:
            text += " " + detail
        nodes[action]["description"] = text
        language[f"action.heroesevolved.{action}.desc"] = text
    for action, detail in CORE_DESCRIPTION_DETAILS.items():
        key = f"action.heroesevolved.{action}.desc"
        if detail not in language[key]:
            language[key] += " " + detail


def pull(old, lo, hi, centre):
    return int(max(lo, min(hi, round(.7 * old + .3 * centre))))


def normalize_skills(trees):
    changes = []
    for tree in trees:
        power = tree["power"]
        for b, lane in enumerate(tree["branches"]):
            for tier, n in enumerate(lane):
                nid = n.get("id", f"{power}_{b}_{tier}")
                if power in OWN_LEVELS:
                    at = opening(power, n, n["level"])
                    level = max(t for t, first in LEVELS.items() if first <= at)
                else:
                    level = 1 if n.get("innate") else 4 if n.get("signature") else LANE_LEVELS[min(tier, 5)]
                n["level"] = level
                # A Power Level only where it is past the tier's own start (SkillCatalog.Node.opensAt reads it).
                opens = opening(power, n, level)
                if opens != LEVELS[level]:
                    n["power_level"] = opens
                else:
                    n.pop("power_level", None)
                active = n.get("active", tier == 1)
                if not active:
                    continue
                early = level <= 2 if power in OWN_LEVELS else tier <= 1
                band = "signature" if n.get("signature") else "early" if early else "late"
                lo, hi, centre = SKILL_BANDS[band]
                # The designed numbers are kept beside the balanced ones, so a re-run starts from them again.
                n.setdefault("design_energy", n["energy"])
                n.setdefault("design_cooldown", n["cooldown"])
                old_e, old_cd = n["design_energy"], n["design_cooldown"]
                energy = pull(old_e, lo, hi, centre)
                cd_s = old_cd / 20
                cd_s = max(.2 * energy, min(.8 * energy, cd_s)) if band != "signature" else max(25, min(45, cd_s))
                cooldown = int(round(cd_s * 4) / 4 * 20)
                if nid in SKILL_FIXED:
                    energy, cooldown = SKILL_FIXED[nid]
                n["energy"], n["cooldown"] = energy, cooldown
                changes.append((power, nid, n["name"], "skill", old_e, energy, old_cd, cooldown, level))
        for s in tree.get("styles", []):
            # A Super costs nothing to cast, has no cooldown and no point price: its meter is the whole price.
            s["design_energy"], s["design_cooldown"] = 0, 0
            s["energy"], s["cooldown"], s["cost"] = 0, 0, 0
            # Classes open when the power wakes (no skill can be learned before one is chosen); the Super itself waits
            # for Power Level 15 (SuperMeter.UNLOCK) and then grows through five Ultimate Levels.
            s["level"] = 1
            changes.append((power, s["id"], s["name"], "super:" + s["role"], 0, 0, 0, 0, s["level"]))
    return changes


# ---- Unlock order (1.3, December 2026) ----
# A skill must never open before the move it changes or needs can be used: the user found nodes (Counterweight,
# Live Fault, Through the Seam...) learnable at Level 1 that did nothing until a move opened at 3, 6 or 10.
# unlock_order() reads every tree node's description, finds the moves it names, and works out when the node can
# first do something; a node then opens at that Power Level ("power_level"), and so does everything under it.
#
# A named move counts as needed. What a description names but doesn't need, or needs only one of, is said here:
#   "~id"         named, not needed (a second clause, an optional combo, a comparison)
#   "a|b|c"       any one of these is enough
#   "id"          needed although the description doesn't name it in so many words (or names only a descendant)
# A node can rely on a tree node only if that node is above it (its "requires" chain) or under it (then both open
# together). A node that names a skill in another path is an error: it could be learned without it.
USES = {
    "quake_0_2": ["quake_fault_line|quake_earthquake"],
    "quake_1_0": ["quake_1_1|quake_counterforce|quake_blast"],
    "telekinesis_2_0": ["telekinesis_2_1"],
    "telepathy_2_0": ["telepathy_suggestion|telepathy_2_1", "~telepathy_mind_link", "~telepathy_hive_link"],
    "regeneration_0_0": ["regeneration_blood_gift|regeneration_0_1|regeneration_second_life", "~regeneration_healing_aura"],
    "regeneration_0_2": ["~regeneration_take_the_wound", "~regeneration_healing_aura", "~regeneration_martyr", "~regeneration_in_harms_way"],
    "radiation_1_2": ["radiation_emp|radiation_meltdown_beam"],
    "sonic_resonance_0_2": ["~sonic_crescendo"],
    "invisibility_assassin": ["~invisibility_cloak_field", "~invisibility_2_1", "~invisibility_skipping_lens", "~invisibility_pressure_mine"],
    "invisibility_phantom": ["~invisibility_1_1"],
    "matter_assembly_rails": ["~matter_assembly_switchback"],
    "shapeshifting_0_2": ["~shapeshift_reflection"],
    "empathic_mimicry_2_0": ["empathic_mimicry_2_1"],
    # The openers redesigned in 1.3 so every branch opens by Level 3: each now works from an early move as well.
    "time_manipulation_still_point": ["time_slow|time_stop"],
    "time_manipulation_return_to_sender": ["~time_manipulation_stopped_clock"],
    "quake_0_0": ["~quake_fault_line", "~quake_resonate"],
    "cryokinesis_1_0": ["~cryo_ice_wall"],
    "regeneration_1_0": ["regeneration_rapid_mending|regeneration_indestructible"],
    "sonic_resonance_2_0": ["sonic_wall|sonic_resonance_2_1"],
    # The new world's powers: a skill in the same branch isn't above another (no lines), so what one names is optional here.
    "aurora_true_north": ["~aurora_rail_line"],
    "aurora_polar_glow": ["~aurora_curtain"],
    "aurora_induction": ["~aurora_curtain", "~aurora_field_lens"],
    "aurora_grounding": ["aurora_field"],
    "aurora_short_circuit": ["aurora_ribbons"],
    "sunborn_coronal_rain": [],
}
# Words that name a move without its name, by power. Gates are things a kit has from a Power Level without a key.
ALIASES = {
    "quake": {"Resonating": "quake_resonate"},
    "cryokinesis": {"prison shatter": "cryo_glacial_spikes"},
    "telepathy": {"possessed": "telepathy_puppet"},
    "regeneration": {"Reckless": "regeneration_indestructible"},
    "empathic_mimicry": {"Switching sets": "gate:second_set"},
    "shapeshifting": {"Lunge": "shapeshift_instinct", "reflect": "shapeshift_reflection"},
    "hydrokinesis": {"Ice Daggers": "gate:style_finisher", "Flow Step": "gate:style_dodge"},
    "invisibility": {"Force Push": "invisibility_silent_step"},
    "phasing": {"tunnel": "phasing_2_1"},
}
# (Power Level, where the code says so). The fighting-style finisher, low strike and back-dodge special open at tier 2
# (ComboStyle.FINISHER_LEVEL and each style's KICK/CLAP/DAGGER_LEVEL); an empath keeps a second set at Level 6.
GATES = {"gate:style_finisher": (3, "ComboStyle.FINISHER_LEVEL (tier 2)"),
         "gate:style_dodge": (1, "FightingStyles: dodges from the start"),
         "gate:second_set": (6, "MimicryService.KEEP_LEVEL")}
SUPER_LEVEL = 15  # SuperMeter.UNLOCK
# Every node that opens later than its row because of what it needs, and the Level it opens at. unlock_order() works
# this out and fails if it differs, so a description that starts naming a later move can't move a node unnoticed:
# change the node, or add it here, with the move it waits for (nodes under a raised one follow it). The generated
# doc lists them.
OPENS_LATE = {
    "quake_1_0": (3, "Vibration Shell (3), Counterforce or Quake Blast"),
    "quake_2_0": (3, "Resonate (3)"),
    "cryokinesis_0_0": (3, "Glacial Sculpt (3)"),
    "cryokinesis_1_0": (3, "Glacial Sculpt (3)"),
    "cryokinesis_2_2": (10, "Crystal Prison's shatter (10)"),
    "telekinesis_2_0": (3, "Vector Step (3)"),
    "telepathy_0_0": (3, "Suggestion (3)"),
    "telepathy_0_2": (10, "Puppet's release (10)"),
    "telepathy_2_0": (3, "Suggestion (3), where Strain starts"),
    "regeneration_0_0": (3, "Blood Gift (3) or Bloodletting"),
    "radiation_2_0": (3, "Fission Leap (3)"),
    "sonic_resonance_1_0": (3, "Resonant Note (3)"),
    "sonic_resonance_2_0": (3, "Resonant Guard (3, under it) or Wall of Sound"),
    "empathic_mimicry_2_0": (3, "Calm (3)"),
    "shapeshifting_1_0": (3, "Instinct (3)"),
    "amp_2_0": (3, "Shock Therapy (3)"),
}


def unlock_order(trees, language):
    """Open every node when what it needs can be used, write that as "power_level", and fail on anything unclear."""
    errors, late = [], {}
    for tree in trees:
        power = tree["power"]
        moves = {a: LEVELS[d["tier"]] for a, d in A.items() if d["power"] == power}
        moves.update({a: LEVELS[v[4]] for a, v in KIT.items() if v[0] == power})
        moves.update({s["id"]: SUPER_LEVEL for s in tree.get("styles", [])})
        nodes, parent_of, base, row_level = {}, {}, {}, {}
        for b, lane in enumerate(tree["branches"]):
            parent = ""
            for row, n in enumerate(lane):
                nid = n.get("id", f"{power}_{b}_{row}")
                nodes[nid] = n
                parent_of[nid] = n.get("requires", parent)
                row_level[nid] = LEVELS[n["level"]]
                base[nid] = opening(power, n, n["level"])
                parent = nid

        def above(nid):
            out, p = [], parent_of[nid]
            while p:
                out.append(p)
                p = parent_of.get(p, "")
            return out

        # Names to look for, longest first: Supers, then core moves, then tree nodes (a node wins a shared name).
        names = {s["name"]: s["id"] for s in tree.get("styles", [])}
        names.update({language[f"action.heroesevolved.{a}"]: a for a in moves if f"action.heroesevolved.{a}" in language})
        names.update({n["name"]: nid for nid, n in nodes.items()})
        names.update(ALIASES.get(power, {}))
        order = sorted(names, key=len, reverse=True)

        def named(text, own):
            found = []
            for name in order:
                pattern = r"(?<![A-Za-z])" + re.escape(name) + r"(?:s|es)?(?![A-Za-z])"
                for m in re.finditer(pattern, text):
                    found.append(names[name])
                    text = text[:m.start()] + "#" * (m.end() - m.start()) + text[m.end():]
            return [f for f in dict.fromkeys(found) if f != own]

        needs = {}
        for nid, n in nodes.items():
            declared = USES.get(nid, [])
            mentioned = {d.lstrip("~") for entry in declared for d in entry.split("|")}
            groups = [entry.split("|") for entry in declared if not entry.startswith("~")]
            for ref in named(n["description"], nid):
                if ref in mentioned or ref in above(nid):
                    continue
                if ref in nodes:
                    errors.append(f"{nid} ({n['name']}) names {nodes[ref]['name']}, a skill on another path: "
                                  "say in USES whether it is needed (then move the node under it) or not (~)")
                    continue
                groups.append([ref])
            for group in groups:
                for ref in group:
                    if ref not in nodes and ref not in moves and ref not in GATES:
                        errors.append(f"{nid}: unknown move {ref} in USES or ALIASES")
            needs[nid] = groups

        # Open each node when its parent has opened and one of each group of what it needs can be used. A node under
        # it counts from its own opening (they are learned together); one on another path never counts.
        opens = dict(base)
        for _ in range(len(nodes)):
            changed = False
            for nid, n in nodes.items():
                level = max(base[nid], opens.get(parent_of[nid], 0))
                for group in needs[nid]:
                    when = []
                    for ref in group:
                        if ref in moves:
                            when.append(moves[ref])
                        elif ref in GATES:
                            when.append(GATES[ref][0])
                        elif ref in nodes and (ref in above(nid) or nid in above(ref)):
                            when.append(opens[ref] if nid in above(ref) else 0)
                    if not when:
                        errors.append(f"{nid} ({n['name']}) needs {' or '.join(group)}, which it can be learned "
                                      "without: put it under that skill")
                        continue
                    level = max(level, min(when))
                if level != opens[nid]:
                    opens[nid], changed = level, True
            if not changed:
                break
        for nid, n in nodes.items():
            top = NEW_LEVEL_MAX if power in NEW_POWERS else POWER_LEVEL_MAX
            if opens[nid] > top:
                errors.append(f"{nid} would open at {opens[nid]}, past Level {top}")
            if opens[nid] != base[nid]:
                late[nid] = opens[nid]
            if opens[nid] != row_level[nid]:
                n["power_level"] = opens[nid]
            else:
                n.pop("power_level", None)
    for nid in sorted(set(late) | set(OPENS_LATE)):
        if late.get(nid) != OPENS_LATE.get(nid, (None,))[0]:
            errors.append(f"{nid} opens at Level {late.get(nid, 'its row')}, but OPENS_LATE says "
                          f"{OPENS_LATE.get(nid, ('its row',))[0]}: change the node, or OPENS_LATE if that is meant")
    if errors:
        raise ValueError("Unlock order:\n  " + "\n  ".join(dict.fromkeys(errors)))
    return late



def ladder(trees, reviews):
    """The power ladder: each power's Offense Super deals at least as much as its Signature and every skill."""
    dealt = {r["action"]: r["new"] for r in reviews}
    failures = []
    for tree in trees:
        power = tree["power"]
        offense = next((s["id"] for s in tree.get("styles", []) if s["role"] == "offense"), None)
        if offense is None:
            continue
        for b, lane in enumerate(tree["branches"]):
            for row, node in enumerate(lane):
                nid = node.get("id", f"{power}_{b}_{row}")
                if nid in dealt and dealt[nid] > dealt[offense] + 1e-6:
                    kind = "Signature" if node.get("signature") else "skill"
                    failures.append(f"{power}: {kind} {nid} deals {dealt[nid]:g}, more than the Super {offense} ({dealt[offense]:g})")
    if failures:
        raise ValueError("Power ladder broken: " + "; ".join(failures))


def doc(rows, dump, skill_changes, reviews, trees, late):
    lines = []
    w = lines.append
    w("# Stamina and balance")
    w("")
    w("Every power spends one stamina bar. This page is the rulebook and the table; `tools/balance.py` holds the same")
    w("rules as code and writes `data/heroesevolved/power_balance.json` and the skill numbers in `skill_trees.json`.")
    w("Change a number there and re-run it, not here.")
    w("")
    w("## The bar")
    w("")
    w("- **Size:** 100 at Power Level 1, 4 more each level: 136 at Level 10, 156 at 15, 176 at 20.")
    w("  Leveling is the permanent max-stamina upgrade path for every power; it does not require a particular item or build.")
    w("- **Practice:** a move costs 4% less for every Power Level since it unlocked, up to 30% off (eight levels")
    w("  later). A Level 1 move is at the cap by Level 9; an ultimate that opened at Level 15 is 16% off at Level 19.")
    w("  The table's numbers below are full price; the HUD and menus show what you actually pay. Rank III's 10% stacks")
    w("  on top. Held drains (Freeze's per-second cost, flying) aren't discounted.")
    w("- **Recovery:** 3 a second at Level 1, 0.12 more each level (5.3 at Level 20), and **double** after five seconds")
    w("  without dealing or taking damage. It runs every tick, so the bar fills smoothly.")
    w("- **The pause:** spending stamina on a move stops recovery for 1.5 seconds. A fight is paid for out of the bar; the")
    w("  quiet afterwards refills it.")
    w("- **Held powers** drain a little every tick while they last. They don't restart the pause, so recovery works against")
    w("  a light drain (flying, Fade, Accelerate). Freeze and Between Seconds hold recovery while they run: nothing")
    w("  comes back until time moves again. Past an empty bar they don't stop: they over-exert (below).")
    w("- **Overexertion** with a move: hold Shift to use a move you can't afford, and pay in health, Weakness and Nausea.")
    w("- **Server config** (`energy` section): `baseEnergy`, `staminaPerPowerLevel`, `staminaRegenerationPerSecond`,")
    w("  `staminaRegenerationPerPowerLevel`, `staminaCalmRegenerationMultiplier`, `staminaRecoveryDelayTicks`, and")
    w("  `staminaCostScale` / `cooldownScale`, which multiply every cost and cooldown after the table.")
    w("")
    w("## Over-exertion")
    w("")
    w("Pushing a power past an empty stamina bar costs your body instead (December 2026).")
    w("")
    w("- **Held powers keep going.** Anything you switch on and keep up (Flight and Tempest, Flame Flight, Between Seconds,")
    w("  Freeze, Superspeed's run, Cyclone, Wind Arms and Perception, Levitate and a held meteor, Maelstrom, the")
    w("  Meltdown Beam, the lightning stream, the palm flame, Quake's blast, the sonic channel, the cold stream, the ice ride,")
    w("  Fade and a reactor bubble, Read Mind and Puppet, the Vibe stream, a large or boss form, and an absorber's draw)")
    w("  keeps running when the bar is empty. Your body pays instead.")
    w("- **A heart and a half at a time, faster and faster.** The first goes a second and a half after the bar empties,")
    w("  then the gaps shrink each time (1.3 s, 1.1 s, 0.9 s and so on, never under 0.4 s). A power that pays once a second,")
    w("  like Flight, costs at most a heart and a half a second. From full health that is about six strains, a few seconds")
    w("  of pushing. Each strain also leaves Weakness II for 30 seconds. Armour, Resistance and absorption hearts don't help.")
    w("- **Nothing heals you while you strain.** Natural regeneration, Regeneration potions, a healer's touch, the")
    w("  Regeneration power and other mods' healing all wait until you let go, so pushing too long always ends low.")
    w("- **Stamina doesn't recover while you strain.** Let go of the power, or press its key again, and the strain stops at")
    w("  once; recovery starts again a second later.")
    w("- **What you see.** Your nose bleeds (everyone near sees it), and a red edge pulses at the edges of your sight. The")
    w("  lower your health, the further it closes in and the faster it beats.")
    w("- **It never kills.** Over-exertion never takes you below one heart. At one heart your body gives out: every held")
    w("  power ends, you drop to the ground (the fall doesn't hurt you), blind and unable to move, lie there about four")
    w("  seconds, then blink awake with Weakness II. Anything else can still hurt you while you are down.")
    w("- **A move you can't afford** (hold Shift) costs health, Weakness and Nausea as before. It never takes you below one")
    w("  heart either: a price that would knocks you out the same way.")
    w("- **Upkeep that isn't a power being pushed** still simply ends at an empty bar: a conjured coat or armour, the End")
    w("  portal offering and the Living Seal's altars.")
    w("- **Admins:** `/heroesevolved stamina collapse <players>` knocks someone out as over-exertion would, and")
    w("  `/heroesevolved stamina wake <players>` brings them round at once.")
    w("")
    w("## The HUD")
    w("")
    w("The bar sits over the hunger bar in your power's colour, with a notch every 20 stamina so costs can be read off it.")
    w("What a move just took stays as a pale chunk that shrinks away. While stamina recovers a glint runs along the fill")
    w("and the right-hand number shows the rate (`+4.2/s`, green when calm); right after a move a thin line under the bar")
    w("counts down the pause. A held power draws moving stripes at the end of the fill and shows what it takes and how")
    w("long that leaves (`-12/s  9s`). Under a fifth the frame pulses red, and a move refused for lack of stamina flashes")
    w("and shakes the bar. Full and idle, the numbers fade away.")
    w("")
    w("The bar always takes the first row above the hunger bar. Anything else that stacks there (air bubbles, a horse's")
    w("hearts, the action bar text, and other mods' bars such as Iron's Spells' mana bar) moves up above it instead of")
    w("covering it. The ability keys stay in the top-left corner; Simple Voice Chat's group heads and FTB Ultimine's panel")
    w("move down below them. If another mod draws in that corner, **Effects Settings → Ability keys** moves the keys and")
    w("rings down (or set `hudKeysX` and `hudKeysY` in `heroesevolved-client.toml`).")
    w("")
    w("![The stamina bar: full, just spent, recovering, Freeze held, low, refused](artwork/stamina-bar.png)")
    w("")
    w("Photographed by `tools/stamina-preview.init.gradle` (`uitest/StaminaHudPreview`, flag `heroes.preview.stamina`).")
    w("")
    w("## Held and distance costs")
    w("")
    w("| Move | Cost |")
    w("| --- | --- |")
    w("| Freeze | 20 to start (21 at Level 15 after its practice discount), then 12 a second at Level 6, 10 at")
    w("  Level 10, 8 at Level 15. It lasts until you press the key again or your body gives out from over-exertion")
    w("  (recovery stops meanwhile); a full bar alone lasts about 8 s at Level 6, 11 at Level 10, 17 at Level 15 and 19")
    w("  at Level 20. |")
    w("| Between Seconds | 10 to start, then 5 a second (4 at Level 15), recovery stopped; press again to end. |")
    w("| Fold Space | 4 to start plus 0.3 for every block folded, at full price: 9 for a 16-block fold, 28 for 80, 49")
    w("  for 150. Practice takes up to 30% off (35 for a 150-block fold at Level 15). |")
    w("| Breach to a frequency | The breach's own cost plus 1 for every 40 blocks to the frequency (up to 30 more), or 15")
    w("  more to another world. A breach where you look costs nothing extra. |")
    w("| Free Flight | 4 a second cruising, 9 boosting (recovery still runs). |")
    w("| Accelerate | 3 a second running, 6 in Redline. |")
    w("| Fade | 2 a second, +1 for each friend faded with you. |")
    w("| Glacier Ride | 8 a second moving, 4 standing; 6 for each leap; a ram at speed costs 2 for each point of damage")
    w("  it deals (2 to 5, more with momentum), so 4 to 10. |")
    w("| Flame Flight | 10 a second moving, 6 hovering (4 with Pillar of Flame). |")
    w("| Live Current, Dragon's Breath, the held Canary Cry | 12-15 a second. |")
    w("")
    w("## How a cost is worked out")
    w("")
    w("Stamina pays for effect, measured at the tier the move unlocks:")
    w("")
    w("- **2** per point of damage to one target. Damage over time counts 0.6 a point, a flurry 0.85, and a telegraphed or")
    w("  slow, dodgeable hit 0.75.")
    w("- **+40%** of that for each extra target a move usually catches, up to four.")
    w("- **3** per second of hard control (a hold, a root, a lift, a fear), with the same +40% per target.")
    w("- **0.35** per block a move carries you, plus 2.")
    w("- Utility (information, building, portals, shields) priced by judgement in the same units.")
    w("- **+15** for a tier-5 ultimate.")
    w("")
    w("Each key has a band, so no key costs more or less than its place in the kit: slot 1 6-16, slot 2 10-26, slot 3")
    w("14-34, slot 4 16-40, slot 5 55-95. When the formula leaves the band, the cost is clamped and the move's **damage**")
    w("changes instead, so damage always follows stamina.")
    w("")
    w("Cooldown follows cost by role, in seconds per point of stamina: basic 0.08 (at least half a second), quick 0.15,")
    w("skill 0.3, heavy 0.45, ultimate 0.75. Toggles and held powers get a short cooldown and pay by the second.")
    w("")
    w("Damage scales with tier inside the code (4 + tier, 5 + 1.5 x tier...), a move gets cheaper with practice, and")
    w("the bar grows by 76%, so a move gets more for its stamina as you level, while the newest and biggest moves")
    w("stay at full price until you have had them a while.")
    w("")
    w("## Unlock levels")
    w("")
    w("One new key at each stage: Power Level 1, 3, 6, 10 and 15 (tiers 1 to 5). A kit whose first key is a toggle")
    w("(Free Flight, Accelerate, Fade, Shift) opens its second key at Level 1 too. Superspeed's Cyclone moved from")
    w("Level 10 to 6, and Flight's Meteor Drop and Skyhook from 6 and 10 to 3 and 6, so neither kit skips a stage.")
    w("Skill trees open by row: row 1 at Level 1, row 2 at Level 3, rows 3 and 4 at Level 6, row 5 at Level 10 and the")
    w(f"capstones at Level {CAPSTONE_POWER_LEVEL}; signature skills at Level 10. Evolving (Level 20) lets a build take a second")
    w("capstone. Skill points: 3 at Level 1, then one every level (17 at Level 15, 21 at 19) and 2 for Evolving (23),")
    w("plus up to 2 from training, 3 from story notes and 4 from bosses (32 at most), against 33 to 36 for a whole tree. Classes open at")
    w("Level 1; their Supers at Level 15.")
    w("")
    w("The new world's powers (Aurora, Sunborn, Worldwalking, Redshift, Heavyweight, Shade, Overgrowth, Entropy, Duplication, Mirage) climb to Level 30: a fourth branch opens at Level 20, a point a level makes")
    w("33 from Levels alone against about 54 for a whole tree, and Level 30 allows a third capstone. Their skills open at")
    w("the Level each one names, and any earlier skill in the branch is enough to go on.")
    w("")
    w("A skill never opens before the move it changes or needs (1.3): `unlock_order` reads each description, and a node")
    w("that would do nothing yet opens when its move does, with everything under it. These open later than their row:")
    w("")
    w("| Skill | Power | Opens at | Waits for |")
    w("| --- | --- | --- | --- |")
    names = {}
    for tree in trees:
        for b, lane in enumerate(tree["branches"]):
            for row, n in enumerate(lane):
                names[n.get("id", f"{tree['power']}_{b}_{row}")] = (n["name"], tree["power"])
    for nid, level in sorted(late.items(), key=lambda kv: (names[kv[0]][1], kv[1], kv[0])):
        w(f"| {names[nid][0]} (`{nid}`) | {names[nid][1]} | {level} | {OPENS_LATE[nid][1]} |")
    w("")
    w("## Damage that changed")
    w("")
    for action, why in DAMAGE_CHANGES:
        w(f"- **{action}**: {why}")
    for r in reviews:
        if r["changed"]:
            w(f"- **{r['action']}**: {r['formula']}. Weighted damage at unlock: {r['old']:.3g} -> {r['new']:.3g}; "
              f"budget {r['budget']:.3g} from {r['cost']:g} stamina. Code: `{r['source']}`.")
    w("")
    w("## Core moves")
    w("")
    by_power = {}
    for r in rows:
        if r.get("role") in ("style", "combo", "kit", "switch", "held"):
            continue
        by_power.setdefault(r["power"], []).append(r)
    for power, items in by_power.items():
        w(f"### {power.replace('_', ' ').title()}")
        w("")
        w("| Key | Move | Level | Stamina | Cooldown | Was | Pays for |")
        w("| --- | --- | --- | --- | --- | --- | --- |")
        for r in items:
            d = dump[r["action"]]
            key = SLOT.get(d["kind"].split(":")[1], "?")
            old = BEFORE.get(r["action"])
            was = "" if old is None else f"{old['energy']} / {old['cooldown'] / 20:g}s, Level {[1, 3, 6, 10, 15][old['unlock'] - 1]}"
            level = [1, 3, 6, 10, 15][r["unlock"] - 1]
            if r["energy"] < 0:
                stamina, cd = f"copied x{r['copy_energy']:g}", f"copied x{r['copy_cooldown']:g}"
            else:
                stamina = str(r["energy"]) + (f" + {r['drain']:g}/s" if r.get("drain") else "") \
                          + (f" + {r['per_block']:g}/block" if r.get("per_block") else "")
                cd = f"{r['cooldown'] / 20:g}s"
            w(f"| {key} | `{r['action']}` | {level} | {stamina} | {cd} | {was} | {r['note']} |")
        w("")
        if power == "empathic_mimicry":
            w(f"Switching sets on the memory wheel (or a tap of B) costs {MIMIC_SWITCH} stamina ({MIMIC_SWITCH / 2:g} with "
              "Light Heart), `mimicry_switch`; it never pauses recovery.")
            w("")
    w("## Fighting styles")
    w("")
    w("Strikes 2, finishers (kicks, claps, flourishes) 5 (Pressure Palm 6), dodges 8 and back dodges 11 (a speedster's")
    w("6 and 9, the Reckless Brawler's brace 6 and 9), and 0.9 s between dodges (0.7 s for a speedster). The lunge")
    w(f"(Movement + Forward) costs a dodge and has its own cooldown, {STYLE_LUNGE_COOLDOWN / 20:g} s at Level 1, 5% less a level, "
      f"{STYLE_LUNGE_COOLDOWN * .3 / 20:g} s from Level 15")
    w("(`style_<power>_lunge`; `combat/FightingStyles.lungeCooldown`). Every one pauses recovery, so a long exchange of blows")
    w("is paid for.")
    w("")
    w("## Power combos")
    w("")
    w(f"Every combo costs each of its two players {COMBO[0]} stamina and starts one {COMBO[1] / 20:g} s cooldown for both,")
    w("shared by every combo. Entries: " + ", ".join(f"`combo_{c}`" for c in COMBOS) + ".")
    w(f"True Blue (`combo_true_blue`, Aurora and Sunborn; [power-combos.md](power-combos.md#true-blue)) costs each {TRUE_BLUE[0]} and starts")
    w(f"that same cooldown at {TRUE_BLUE[1] / 20:g} s: it needs no foe, burns everyone in its way for three seconds and breaks blocks.")
    w("")
    w("## Coats and conjured armour")
    w("")
    w("Gifts every holder of the power has, put on a key like a skill. Each is held for as long as its upkeep is paid; a")
    w("coat also pays 1.5 a blow that lands and 0.35 a block it digs (Flame, Charge, Stone) or 0.25 a point of wear kept")
    w("off the tool (Frost), and armour pays 5 to regrow a broken piece.")
    w("")
    w("| Action | Power | Level | Stamina | Upkeep | Cooldown | What it does |")
    w("| --- | --- | --- | --- | --- | --- | --- |")
    for action, (power, energy, cooldown, drain, unlock, note) in KIT.items():
        w(f"| `{action}` | {power} | {LEVELS[unlock]} | {energy} | {drain:g}/s | {cooldown / 20:g} s | {note} |")
    w("")
    w("## Skill-tree and class abilities")
    w("")
    w("Actives keep their designed order and are pulled 30% toward the middle of their band, then clamped: early actives")
    w("(row 2) 12-26, later actives 14-32, signatures 45-60. A skill's cooldown is held between 0.2 and 0.8 seconds per")
    w("stamina (25-45 s for a signature).")
    w("")
    w("Every class ability is a Super: an Ultimate on the Super key that costs no stamina, has no cooldown and costs no")
    w("skill points to choose. A class is chosen when the power wakes, before any skill can be learned; its Super opens at")
    w("Power Level 15 and then waits on its class's Super meter ([classes.md](classes.md)). In the damage review")
    w(f"a full meter is worth Offense {SUPER_WORTH['offense']}, Defense {SUPER_WORTH['defense']} and Support")
    w(f"{SUPER_WORTH['support']} stamina of effect, and an Offense Super's hold on its foe is its control.")
    w("")
    w("The power ladder runs core abilities, then skills, then the Signature, then the Super: `balance.py` fails if any")
    w("power's Offense Super deals less than its Signature or any of its skills.")
    w("")
    w("| Power | Skill | Kind | Stamina | Cooldown |")
    w("| --- | --- | --- | --- | --- |")
    for power, nid, name, kind, oe, ne, ocd, ncd, level in skill_changes:
        if kind.startswith("super:"):
            w(f"| {power} | {name} | {kind} | free | a full Super meter |")
            continue
        e = f"{ne}" if oe == ne else f"{ne} (was {oe})"
        c = f"{ncd / 20:g}s" if ocd == ncd else f"{ncd / 20:g}s (was {ocd / 20:g}s)"
        w(f"| {power} | {name} | {kind} | {e} | {c} |")
    w("")
    w("## Every damage review")
    w("")
    w(f"Checked {sum(not r['action'].startswith('style_') for r in reviews)} tree actives, signatures and Ultimates, "
      f"and {sum(r['action'].startswith('style_') for r in reviews)} fighting-style moves across all 20 powers.")
    w("Each complete sequence is measured at its unlock tier, before optional upgrades, stored-resource bonuses, armor or resistance.")
    w("Supers are measured at Ultimate Level 1; Levels 2 to 5 multiply on top (SuperMeter.boost), outside the table.")
    w("Offense Ultimates include their compulsory 10% damage bonus. Typical targets are one for a single hit, two for a narrow")
    w("fan or small patch, and three for a broad area; a four-body Shell uses four. The per-move assumptions are below.")
    w("Damage is weighted before comparison: direct x1, repeated damage over time x0.6, flurries x0.85, telegraphed hits x0.75.")
    w("Burning is counted once across its refreshed duration. Simultaneous equal projectiles which respect ordinary damage immunity")
    w("are not counted as invulnerability-reset flurries. Multi-part paid actions include every paid activation in their stamina.")
    w("The damage budget is (stamina - utility - travel - 3 x control-seconds x spread) / (2 x spread), with spread = 1 + 0.4 x extra targets.")
    w("Only differences strictly greater than 30% are fixed. Pure information, movement, shielding and enhancements of separately paid")
    w("attacks are recorded as utility rather than assigned invented flat damage. A counter shares the paid dodge's budget and requires")
    w("a successful evasion; full holding time and an immediate shattering/releasing blow are alternative uses of the same control.")
    w("")
    w("| Move | Tier | Stamina | Targets | Control (s) | Utility / travel | Weighted damage / budget | Result | Formula and code |")
    w("| --- | --- | --- | --- | --- | --- | --- | --- | --- |")
    for r in reviews:
        damaging = bool(r["old"] or r["new"])
        result = "changed" if r["changed"] else "within 30%" if damaging else "utility / conditional"
        damage = f"{r['new']:.3g} / {r['budget']:.3g}" if damaging else "—"
        travel = f"{r['util']:g} / {r['blocks']:g} blocks"
        detail = (r["formula"] + (". " + r["note"] if r["note"] else "")).replace("|", "/")
        w(f"| `{r['action']}` | {r['tier']} | {r['cost']:g} | {r['n']:g} | {r['ctrl']:g} | {travel} | {damage} | {result} | {detail} (`{r['source']}`) |")
    w("")
    w("## End portal offerings")
    w("")
    w(f"Power Level {END_PORTAL['minimum_power_level']} or higher; begin with at least "
      f"{END_PORTAL['starting_stamina_fraction']:.0%} stamina. One offering drains the entire remaining bar "
      f"over {END_PORTAL['channel_ticks'] / 20:g} seconds, without rank, cost-scale or Supercharge discounts.")
    w(f"It takes {END_PORTAL['offerings']} offerings, each from a different player on a side of the frame of their own, and one of them has "
      f"to have Space-Time; an admin can ask for fewer. A completed offering lasts {END_PORTAL['memory_ticks'] / 20:g} seconds, so "
      "they needn't all be given at once. Held recovery is stopped only while channeling.")
    w("See [the End portal](end-portal.md). These world-ritual values also generate `end_portal_ritual.json`.")
    w("")
    w("## End battle grounding")
    w("")
    w(f"An altar overload takes {END_BATTLE['channel_ticks'] / 20:g} seconds of one person's channeling at "
      f"{END_BATTLE['drain_per_second']:g} stamina per second. Partners share the charge and pay for their own held time. "
      "Recovery pauses while channeling; release, movement, damage or suppression ends the channel. "
      "These values generate `end_battle_ritual.json`; see [The Living Seal](the-living-seal.md).")
    w("")
    w("## The way back's hold")
    w("")
    h = WAY_BACK_HOLD
    w(f"After the stab the Space-Time owner holds the moment still, and fights in Sylar's second fight like anyone else "
      f"(powers cost stamina from the same bar). On their feet the hold drains a full bar in {h['standing_seconds']:g} "
      f"seconds at any Power Level. Down on one knee, anywhere, it refills an empty bar in {h['recover_seconds']:g} "
      f"seconds instead; they kneel by themselves after {h['kneel_after_ticks'] / 20:g} second standing still on the "
      "ground. Ordinary recovery stops while time is held, and past an empty bar on their feet the body over-exerts as "
      "any held power does; when it gives out, time runs and everyone goes home.")
    w(f"Touching your own past self takes {h['touch_share']:.0%} of the bar at once. The grip slips each time the bar "
      f"falls past another {h['slip_every']:.0%}, and on each touch; each slip brings the frozen dust "
      f"{h['creep_per_slip']:g} block nearer, {h['creep_max']:g} at most. These values generate `way_back_hold.json`; "
      "see [the plan](time-travel-plan.md), \"The holder\".")
    w("")
    w(f"In Sylar's second fight every stagger and crash he suffers gives the holder back {h['stagger_refund']:.0%} of the bar; "
      f"his Reach for the Holder, if nobody cuts it, takes {h['wrench_share']:.0%} at once and slips the grip; and while he "
      f"is on the avenue within {h['pressed_reach']:g} blocks of the holder, a standing holder's bar drains {h['pressed_multiplier']:g} "
      "times as fast. See [the fight](time-travel-plan.md), \"The fight as designed for step 5\".")
    w("")
    return "\n".join(lines)


def main():
    check = "--check" in sys.argv
    dump = load_dump()
    rows = core_table(dump)
    table = json.dumps(rows, indent=2) + "\n"
    trees = json.loads(TREES.read_text(encoding="utf-8"))
    language = json.loads(LANG.read_text(encoding="utf-8"))
    skill_changes = normalize_skills(trees)
    normalize_descriptions(trees, language)
    late = unlock_order(trees, language)
    reviews = damage_reviews(trees)
    ladder(trees, reviews)
    trees_text = json.dumps(trees, indent=2, ensure_ascii=False) + "\n"
    language_text = json.dumps(language, indent=2, ensure_ascii=False) + "\n"
    doc_text = doc(rows, dump, skill_changes, reviews, trees, late) + "\n"
    portal_text = json.dumps(END_PORTAL, indent=2) + "\n"
    end_battle_text = json.dumps(END_BATTLE, indent=2) + "\n"
    hold_text = json.dumps(WAY_BACK_HOLD, indent=2) + "\n"
    stale = [p for p, t in ((TABLE, table), (TREES, trees_text), (LANG, language_text), (DOC, doc_text), (PORTAL_TUNING, portal_text), (END_BATTLE_TUNING, end_battle_text),
                            (WAY_BACK_HOLD_TUNING, hold_text))
             if not p.exists() or p.read_text(encoding="utf-8") != t]
    if check:
        for p in stale:
            print("out of date:", p.relative_to(ROOT))
        sys.exit(1 if stale else 0)
    TABLE.write_text(table, encoding="utf-8")
    TREES.write_text(trees_text, encoding="utf-8")
    LANG.write_text(language_text, encoding="utf-8")
    DOC.write_text(doc_text, encoding="utf-8")
    PORTAL_TUNING.write_text(portal_text, encoding="utf-8")
    END_BATTLE_TUNING.write_text(end_battle_text, encoding="utf-8")
    WAY_BACK_HOLD_TUNING.write_text(hold_text, encoding="utf-8")
    for r in rows:
        if r.get("role") not in ("style", "combo", "kit", "switch", "held"):
            print(f"{r['action']:34} T{r['unlock']}  {r['energy']:>4}  {r.get('cooldown', 0) / 20:>6g}s")
    print(len(rows), "table rows;", len(skill_changes), "skills and class abilities")


if __name__ == "__main__":
    main()
