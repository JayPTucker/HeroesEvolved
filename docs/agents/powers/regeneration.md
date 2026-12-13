# Regeneration: notes for agents

Tap or hold, Play Dead, Blood Bond and the tree (`regeneration/`, `RegenArt`, `RegenSkills`). What the player sees: [regeneration.md](../../regeneration.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How her body moves (December 3, 2026, on the shared rig)

- **`regeneration/RegenMotion`** bends all 22 of her gestures: reckless, led by the wound. Four families: the wound
  (mend, harden, draw, rise, compress: fold over it, then straighten through it), the giving hand (offer, stream,
  inject, fling, embrace: she steps in to give), daring it (brace, defy, pump, payback: chest open, chin up) and the
  brawler (her fighting style, the leap and the crash). Beat constants (`CLOSING`/`CLOSED`, `PULLED`/`FLUNG`,
  `DRAWN_FROM`/`DRAWN`, `ARRIVED`) time both the body and the arms.
- **Her fighting style's blows are her own now.** The shared style poses only she used became `REGEN_HAYMAKER`,
  `REGEN_HEADBUTT`, `REGEN_TACKLE` and `REGEN_GUARD` (the brace she takes blows in); `STYLE_HOOK` is shared with
  Space-Time, so her hook is `REGEN_HOOK`, which draws the shared hook's arms and adds her body. No Pain's haymaker is
  shown two ticks before the blow lands (it used to be shown on the swing, three ticks early). Payback, her counter,
  now throws her open (`REGEN_PAYBACK`) instead of showing nothing.
- **Her awakening is `REGEN_AWAKEN`:** doubled over the wound and shaking as she dies, then on `RegenMotion.AWAKENED`
  (the intro's charge) it closes and she straightens, arms flung wide.
- **Payback's arms are raised to the front, so they open with `yRot`;** the old pose spread them with `zRot` and they
  never opened (the trap the animation skill warns about).

## Reusable patterns from the Regeneration rework

Regeneration (`regeneration/`, new art in `client/effects/setpiece/RegenArt`) was reworked in November 2026: follow-ups on
three keys, a held Blood Gift, Play Dead, an eighteen-node interaction tree (`regeneration/RegenSkills`) and 18 poses.
What the player sees is in [docs/regeneration.md](../../../docs/regeneration.md).

- **Tap or hold on a plain action.** Blood Gift became tap/hold the same way Canary Cry is: `activate` records the press,
  the server tick turns a press held `STREAM_HOLD` ticks into the held effect, and `release` either gives the tap's effect
  or ends the held one. Move the "is there a target" check into `canUse` (with its own message), so a press with no one
  in reach still costs nothing.
- **Reuse a body state the client already draws.** Play Dead lies the player down by setting the "downed" flag in
  `BodyStatePayload` (`BodyService.state`); `BodyVisuals` forces the sleeping pose on every client. A server-side
  `setForcedPose` alone doesn't reach the player's own client. Check what else the flag drives (here, only the give-up
  key, which the server ignores unless she is really down).
- **Branch skills can have a second press.** `SkillCatalog`'s generic builder takes a `followUp`; Regeneration's Play
  Dead uses it to get up for free, as Cryokinesis's skills do.
- **A follow-up that spends what the first part collected.** Blood Bond keeps a running `taken` total of the wounds
  Claire draws onto herself; Pay It Back turns it into healing for her friends and Regrowth for her. Any held or
  absorbing move can bank a number this way and cash it out on the second press.
- **Watch which damage type a new hit uses.** Freefall's landing first used `playerAttack`, so it also counted as one of
  Indestructible's Reckless punches (which cost her health and gave Regrowth). It now uses an explosion source. Check
  the power's own `LivingIncomingDamageEvent` hooks before picking a source.
- **"Hostile" is not "not a friend".** `ExpansionSkills.hostile` is true for every creature that isn't an ally, cows
  included. A heal that should reach animals and villagers needs a friend rule (`RegenerationService.bonded`), not
  `!hostile`.
- **Blood should be drawn as blood.** `RegenArt` draws blood in the soft (normal-blended) pass so it is red, not light, and
  keeps only a thin wet highlight in the glow pass. `Canvas.bolt` adds a bright core, so dark cracks use plain jagged
  lines (`RegenArt.gash`).
- **Photographs:** `tools/regen-kit-preview.init.gradle` (`uitest/RegenKitPreview`) shoots every action, follow-up, skill and
  style into `build/regen-kit-preview/screenshots/`. A leap needs its landing shots timed to the fall; a front camera with
  someone standing in front of the player only shows their back.

## Patterns from the one-look pass (November 2026)

- **Old effect kinds map onto one new piece.** `RegenerationEffects` no longer draws anything itself: each old
  `AbilityEffectPayload.Kind` is turned into a `Piece.REGEN_FX` played locally with `SetPieceClient.play`, the kind's
  ordinal in the seed's high bits (`kind << 16 | hash`). `RegenArt.fx` switches on it. Cryokinesis does the same with
  `CRYO_FX`; copy it when a power's old kinds must keep working but should look new.
- **A resource you can see on the body.** Regrowth is drawn as veins by `client/RegrowthLayer.veins`, in each model
  part's own space (pixels), so the lines follow every pose. Other players learn the number from `RegrowthPayload`
  (sent by `RegenerationService.broadcastRegrowth` from `syncHud`, and to new watchers by `RegrowthTracking`);
  `ClientRegrowth` eases it so veins grow and drain instead of popping.
- **One render type at a time from a `MultiBufferSource`.** Asking it for a second render type ends the first one's
  batch, so writing to the first again throws "Not building!". `RegrowthLayer` draws every solid strip, then fetches
  the additive buffer and draws every halo (`veinPass` twice). Lift a line drawn over another by a hair along the face
  normal, or the two fight for depth.
- **A stand that banks blows needs a testable entry point.** `LastOneStanding.braced(player, amount)` is what the
  `LivingIncomingDamageEvent` hook calls; FakePlayers in game tests don't reliably go through the event, so tests call
  it directly. Its release uses an explosion damage source, not `playerAttack`, so it never counts as a reckless punch.
- **Photographs:** `tools/regenart-preview.init.gradle` (`uitest/RegenArtPreview`) shoots the veins, Mending, Blood Gift
  and a Bond, Second Life, revive, reckless and eject, and Last One Standing into `build/regenart-preview/screenshots/`.

## Three actives in place of three passives (December 2026)

Martyr's Grace, Thick Skin and Field Medic are the Rank III rewards of Take the Wound, Adaptation and Revive (the recipe
is [kit-design.md](../kit-design.md), "More actives"; the `has(...)` checks in `AdvancedTechniques` still read the ids).
Their slots hold three actives, each its own class in `regeneration/`, routed by `RegenSkills.technique` (from
`AdvancedTechniques`) and `RegenSkills.canTechnique` (from `ExpansionSkills.canUse`), with no second press:

- **`InHarmsWay`** (Martyr): a `StyleMotion.dash` lunge to land `STAND` in front of the aimed friend, toward the nearest
  threat, then a cover for `TICKS` held by her `ServerPlayer` and the friend's body. Blows are redirected in a
  `LivingIncomingDamageEvent` hook at **LOW** priority, on purpose: after a dodge (`FightingStyles`, HIGH), Stopped Clock
  (HIGHEST) and `MobScaling` (NORMAL), so she takes what would really have landed; Blood Bond's share (NORMAL) runs
  first. Only harm with an attacker or a direct entity counts (a fall stays theirs), a blow the friend's own hurt
  cooldown would stop is left alone, and a `taking` counter stops a redirected wound being redirected again (two
  Claires covering each other). She takes it as `magic()`, like Take the Wound, then `scar` and `awardRescue`.
- **`NoHoldingBack`** (Adaptation): its damage type is `playerAttack` with her as the direct entity, chosen because it
  *is* her punch: Reckless (`recklessBlow`) and Play Dead's ambush add to it. Her arm breaks through
  `BodyService.shatter(player, limb, stump, grow)`, a fixed-clock break that spends no Regrowth and shares `torn` (the
  stump's blood, sounds and the hand let go) with `sever`. It lands on the press, as `RegenStyle`'s swings do;
  `RegenArt.shatter` starts the impact at `RegenMotion.ARRIVED`, when the haymaker's fist arrives.
- **`PassItOn`** (Recovery): the server keeps the drawing's schedule. Each run of blood is one `REGEN_PASS` piece whose
  scale is `PassItOn.travel(distance)` in ticks (clamped `SHORTEST`..`LONGEST`, so the piece's fixed 44-tick life
  covers the longest run and its arrival), and the friend heals on exactly that tick; the next friend is chosen on
  arrival (most health missing, within `HOP`, in the last one's sight). The seed packs her id × 8 + the run's number,
  so the first run leaves her visible hand (`ConjureArt.hand`) and the art knows the run home.
- **A friend is `RegenerationService.bonded`** for all three (as Blood Bond), not `ExpansionSkills.friendly`: villagers
  and animals count, hostile players don't.
- **Tests:** `RegenActivesGameTests` (players in the player list, so `BodyService.tick` regrows the arm). The FakePlayer
  never moves on its own, so the cover test checks the lunge with `StyleMotion.dashing` and moves her into reach itself.
