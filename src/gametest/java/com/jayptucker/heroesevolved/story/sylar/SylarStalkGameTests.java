package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.story.sylar.SylarCollectionGameTests.*;

/**
 * Sylar the stalker: the ladder's numbers (acts, Power Levels, days between), a sighting caught and one he gets away
 * with, one at a time server-wide, the duel on open ground (a blow that would kill knocks down instead and sends you home
 * with everything; half his health and he yields), the off switch calling off whatever runs, old worlds moved onto the
 * stalker, the End's head start, and the rules for borrowing a voice.
 *
 * <p>Uses {@link SylarCollectionGameTests}' players and reset. Each test runs alone in its batch: there is one sighting
 * and one duel at a time.</p>
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SylarStalkGameTests {
    private SylarStalkGameTests() {}

    /** Their name on his list and his cell open, at {@code level}. */
    private static SylarData out(GameTestHelper helper, ServerPlayer player, int level) {
        helper.assertTrue(helper.getLevel().dimension() == Level.OVERWORLD, "The stalker only walks the Overworld: tests must run there");
        SylarData data = wake(helper, player);
        SylarStory.out(player.getServer());
        PlayerProgressionService.setPowerLevel(player, level);
        return data;
    }

    private static void quietReset(GameTestHelper helper) {
        SylarSightings.reset();
        SylarDuel.reset();
        reset(helper);
    }

    @GameTest(template = "rewind_empty", batch = "sylar.stalk_numbers")
    public static void theLadderClimbsByActAndPowerLevelAndVoicesNeedBothYeses(GameTestHelper helper) {
        // Eight sightings: three in act one, three in act two, two in act three, then the duel.
        int[] acts = new int[10];
        for (int n = 1; n <= 9; n++) acts[n] = SylarStalk.act(n, 8);
        helper.assertTrue(acts[1] == 1 && acts[3] == 1 && acts[4] == 2 && acts[6] == 2 && acts[7] == 3 && acts[8] == 3 && acts[9] == 4,
                "Acts by sighting: " + java.util.Arrays.toString(acts));
        // Any count still climbs in order and ends in the duel.
        for (int before = 1; before <= 20; before++) {
            int last = 1;
            for (int n = 1; n <= before; n++) {
                int act = SylarStalk.act(n, before);
                helper.assertTrue(act >= last && act <= 3, "Acts never go back: " + before + " / " + n);
                last = act;
            }
            helper.assertTrue(SylarStalk.act(before + 1, before) == 4, "After " + before + " sightings, the duel");
        }
        int notice = HeroesEvolvedConfig.COMMON.sylarNoticePowerLevel.get(), duel = HeroesEvolvedConfig.COMMON.sylarDuelPowerLevel.get();
        helper.assertTrue(notice == 4 && SylarStalk.gate(1) == notice && SylarStalk.gate(4) == duel
                        && SylarStalk.gate(2) >= SylarStalk.gate(1) && SylarStalk.gate(3) >= SylarStalk.gate(2) && SylarStalk.gate(3) <= duel,
                "Power Level gates climb from " + notice + " to " + duel + ": " + SylarStalk.gate(2) + ", " + SylarStalk.gate(3));
        RandomSource random = RandomSource.create(7);
        long min = HeroesEvolvedConfig.COMMON.sylarMinDaysBetweenSightings.get() * SylarStalk.DAY;
        long max = HeroesEvolvedConfig.COMMON.sylarMaxDaysBetweenSightings.get() * SylarStalk.DAY;
        for (int i = 0; i < 200; i++) {
            long gap = SylarStalk.gap(random);
            helper.assertTrue(gap >= min && gap <= max, "Days between sightings stay in the configured band: " + gap);
        }
        helper.assertTrue(min >= 3 * SylarStalk.DAY, "Not so often he's a nuisance: at least three days apart by default");
        // The End's head start: three percent a catch (five at most), ten for a won duel, never past the end of his first phase.
        helper.assertTrue(Math.min(5, 9) * SylarStalk.SPOT_HEAD_START + SylarStalk.DUEL_HEAD_START < 1 - (2 / 3F + .06F),
                "The finale still opens well inside its first phase");

        // A borrowed voice: off by default, and both the server and its owner must say yes. Nothing is kept otherwise.
        helper.assertTrue(!HeroesEvolvedConfig.COMMON.sylarVoiceMimicry.get(), "The server's switch is off by default");
        var config = HeroesEvolvedConfig.COMMON.sylarVoiceMimicry;
        UUID someone = UUID.randomUUID();
        try {
            SylarMimicry.publish();
            helper.assertTrue(!SylarMimicry.keeps(someone), "Off: nobody's voice is kept");
            config.set(true);
            SylarMimicry.publish();
            helper.assertTrue(SylarMimicry.allowed() && !SylarMimicry.keeps(someone), "Allowed, but without its owner's yes, still nothing");
        } finally { config.set(false); SylarMimicry.publish(); }
        helper.assertTrue(!SylarMimicry.allowed(), "Switched off again: everything kept is dropped");
        // The clip is the latest phrase: frames under the gap apart, long enough, cut to the most allowed.
        long frame = 20_000_000L;
        long[] times = new long[300];
        for (int i = 0; i < 40; i++) times[i] = i * frame;                       // an old phrase
        for (int i = 40; i < 300; i++) times[i] = 5_000_000_000L + i * frame;    // the latest, 260 frames
        int[] clip = SylarMimicry.phrase(times);
        helper.assertTrue(clip != null && clip[1] == 300 && clip[1] - clip[0] == SylarMimicry.CLIP_MAX, "The latest phrase, its last frames: "
                + java.util.Arrays.toString(clip));
        long[] blip = new long[10];
        for (int i = 0; i < 10; i++) blip[i] = i * frame;
        helper.assertTrue(SylarMimicry.phrase(blip) == null, "A blip is too short to use");
        short[] loud = new short[4800];
        for (int i = 0; i < loud.length; i++) loud[i] = (short) (i % 2 == 0 ? 32_000 : -32_000);
        short[] rung = SylarMimicry.ring(loud);
        int peak = 0;
        for (short v : rung) peak = Math.max(peak, Math.abs(v));
        helper.assertTrue(peak <= 30_000 && peak > 10_000, "The tell rings without clipping: peak " + peak);
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "sylar.stalk_sightings", timeoutTicks = 400)
    public static void heWaitsForPowerLevelFourAndASightingCaughtCountsAgainstHim(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer player = player(helper, ModAbilities.PYROKINESIS_ID, 4, "stalk-watched");
        ServerPlayer other = player(helper, ModAbilities.PHASING_ID, 7, "stalk-other");
        SylarData data;
        try {
            data = out(helper, player, 3);
            data.list(other.getUUID(), "stalk-other");
            helper.assertTrue(SylarStalk.begin(player, false) == null && !SylarSightings.running(), "Below Power Level 4 he doesn't show himself");
            helper.assertTrue(data.stalk(player.getUUID()).next > SylarStalk.now(player.getServer()), "and looks again later");
            PlayerProgressionService.setPowerLevel(player, 4);
            // A calling card: something in their pocket, and it counts as a sighting.
            helper.assertTrue(SylarSightings.start(player, SylarStalk.Kind.CARD) && !SylarSightings.running(), "A calling card is over at once");
            SylarData.Stalk s = data.stalk(player.getUUID());
            helper.assertTrue(s.sightings == 1 && player.getInventory().countItem(Items.CLOCK) == 1, "A watch in their pocket, and one sighting");
            helper.assertTrue(data.owed() == 1 || data.list().stream().allMatch(e -> e.crossed), "A sighting owes a name at the next nightfall");
            // A voice behind them: he stands there, and only one of him at a time server-wide.
            helper.assertTrue(SylarSightings.start(player, SylarStalk.Kind.WHISPER), "A whisper starts");
            helper.assertTrue(SylarSightings.running() && SylarSightings.actor() != null && SylarSightings.actor().stalking(), "He is there");
            helper.assertTrue(!SylarSightings.start(other, SylarStalk.Kind.WHISPER) && SylarStalk.begin(other, true) == null,
                    "One sighting at a time, server-wide");
            // A blow doesn't hurt him; it catches him, as turning and holding your eyes on him would.
            helper.assertTrue(!SylarSightings.actor().hurt(player.damageSources().playerAttack(player), 50) && SylarSightings.actor().isAlive(),
                    "A blow doesn't hurt him...");
        } catch (RuntimeException | AssertionError error) { quietReset(helper); remove(player, other); throw error; }
        SylarData d = data;
        helper.startSequence()
                .thenExecuteAfter(SylarSightings.BEAT + 5, guard(() -> {
                    SylarData.Stalk s = d.stalk(player.getUUID());
                    helper.assertTrue(!SylarSightings.running() && s.sightings == 2 && s.spotted == 1 && s.studied == 0,
                            "...but it catches him: caught once, and gone (" + s.sightings + " seen, " + s.spotted + " caught)");
                    helper.assertTrue(s.lastSpot != null && !s.witnessed && !s.went.isEmpty(), "Somebody nearby may have seen which way he went");
                    helper.assertTrue(s.next > SylarStalk.now(player.getServer()) + 2 * SylarStalk.DAY, "and days pass before the next");
                    // Let one run its course unseen: he studies them, and keeps a page of their power.
                    helper.assertTrue(SylarSightings.start(player, SylarStalk.Kind.WHISPER), "Another whisper");
                    SylarSightings.hurry(false);
                }))
                .thenExecuteAfter(SylarSightings.BEAT + 10, guard(() -> {
                    try {
                        SylarData.Stalk s = d.stalk(player.getUUID());
                        helper.assertTrue(!SylarSightings.running() && s.sightings == 3 && s.studied == 1
                                && ModAbilities.PYROKINESIS_ID.equals(s.page), "Unseen, he studies them and keeps a page: " + s.page);
                        helper.assertTrue(ModAbilities.PYROKINESIS_ID.equals(SylarStalk.studiedPage(player.getServer(), List.of(player))),
                                "The page he opens the End with");
                        helper.assertTrue(Math.abs(SylarStalk.headStart(player.getServer(), List.of(player)) - SylarStalk.SPOT_HEAD_START) < 1e-4,
                                "One catch: the End starts him three percent down");
                        helper.succeed();
                    } finally { quietReset(helper); remove(player, other); }
                }));
    }

    @GameTest(template = "rewind_empty", batch = "sylar.stalk_duel_lost", timeoutTicks = 400)
    public static void inTheDuelAKillingBlowKnocksDownAndHomeTheyGoWithEverything(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer player = player(helper, ModAbilities.ELECTROKINESIS_ID, 4, "stalk-duelist");
        player.getInventory().add(new ItemStack(Items.DIAMOND, 7));
        Vec3 home = player.position();
        try {
            SylarData data = out(helper, player, HeroesEvolvedConfig.COMMON.sylarDuelPowerLevel.get());
            data.stalk(player.getUUID()).sightings = SylarStalk.before();
            helper.assertTrue(SylarDuel.begin(player, Vec3.atBottomCenterOf(helper.absolutePos(new net.minecraft.core.BlockPos(4, 2, 12)))),
                    "The duel starts on open ground");
            helper.assertTrue(SylarDuel.running() && SylarDuel.party().contains(player) && SylarDuel.talking(), "He talks first");
            helper.assertTrue(data.home(player.getUUID()) != null, "and remembers where he took them from");
        } catch (RuntimeException | AssertionError error) { quietReset(helper); remove(player); throw error; }
        helper.startSequence()
                .thenExecuteAfter(5, guard(() -> {
                    // The box measures who is near him every tick: they stand close enough to hear him out.
                    helper.assertTrue(SylarDuel.talking() && com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(player) != null,
                            "Still talking, face to face, a few ticks in: talking " + SylarDuel.talking() + ", "
                                    + (SylarDuel.sylar() == null ? "no Sylar" : String.format("%.1f blocks from him", player.distanceTo(SylarDuel.sylar()))));
                    SylarDuel.skipTalk();
                    helper.assertTrue(!SylarDuel.talking(), "Then the ring");
                }))
                .thenExecuteAfter(1, guard(() -> {
                    player.invulnerableTime = 0;
                    player.hurt(player.damageSources().generic(), 1000);
                    helper.assertTrue(player.isAlive() && player.getHealth() >= 1 && SylarDuel.down(player), "Down, not dead: " + player.getHealth());
                    helper.assertTrue(player.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING, "flat on their back");
                    player.invulnerableTime = 0;
                    float health = player.getHealth();
                    player.hurt(player.damageSources().generic(), 5);
                    helper.assertTrue(player.getHealth() == health, "Nothing touches them while they are down");
                }))
                .thenExecuteAfter(SylarDuel.KNOCKDOWN + 10, guard(() -> {
                    try {
                        SylarData.Stalk s = SylarData.get(player.getServer()).stalk(player.getUUID());
                        helper.assertTrue(!SylarDuel.running() && player.position().distanceToSqr(home) < 0.01, "Everyone down: home, where he took them from: "
                                + player.position());
                        helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 7, "with everything they carried");
                        helper.assertTrue(player.hasEffect(MobEffects.WEAKNESS), "aching for a minute");
                        helper.assertTrue(player.getForcedPose() == null && !player.hasEffect(MobEffects.BLINDNESS), "on their feet, and seeing");
                        helper.assertTrue(s.losses == 1 && !s.duelWon && s.rematch > SylarStalk.now(player.getServer()) && s.next == s.rematch,
                                "A loss, and he comes back for another look in some days");
                        helper.assertTrue(SylarStalk.begin(player, false) == null, "Not before the rematch day");
                        helper.succeed();
                    } finally { quietReset(helper); remove(player); }
                }));
    }

    @GameTest(template = "rewind_empty", batch = "sylar.stalk_duel_won", timeoutTicks = 300)
    public static void halfHisHealthAndHeYieldsLeavingHisWatchButNoCollectionWin(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer player = player(helper, ModAbilities.PHASING_ID, 4, "stalk-winner");
        try {
            SylarData data = out(helper, player, HeroesEvolvedConfig.COMMON.sylarDuelPowerLevel.get());
            data.stalk(player.getUUID()).sightings = SylarStalk.before();
            data.stalk(player.getUUID()).spotted = 2;
            helper.assertTrue(SylarDuel.begin(player, Vec3.atBottomCenterOf(helper.absolutePos(new net.minecraft.core.BlockPos(4, 2, 12)))), "The duel starts");
            SylarDuel.skipTalk();
            SylarDuel.woundTo(SylarDuel.END_AT);
        } catch (RuntimeException | AssertionError error) { quietReset(helper); remove(player); throw error; }
        helper.startSequence()
                .thenExecuteAfter(5, guard(() -> {
                    SylarData data = SylarData.get(player.getServer());
                    SylarData.Stalk s = data.stalk(player.getUUID());
                    helper.assertTrue(s.duelWon && s.next < 0, "Half his health: he yields, and stops coming");
                    helper.assertTrue(has(player, ModItems.SYLARS_WATCH.get()) && has(player, ModItems.BRASS_MOVEMENT.get()), "His watch and a brass movement");
                    helper.assertTrue(data.wins(player.getUUID()) == 0, "A win on open ground isn't a Collection win");
                    helper.assertTrue(data.home(player.getUUID()) == null, "and nobody is owed a way home");
                    float head = SylarStalk.headStart(player.getServer(), List.of(player));
                    helper.assertTrue(Math.abs(head - (2 * SylarStalk.SPOT_HEAD_START + SylarStalk.DUEL_HEAD_START)) < 1e-4,
                            "The End remembers: two catches and a won duel: " + head);
                    helper.assertTrue(SylarStalk.begin(player, false) == null, "Won: no more sightings or duels");
                }))
                .thenExecuteAfter(20, guard(() -> {
                    // Yielding at half health must not set off the boss gift's own half-health phase.
                    var gift = com.jayptucker.heroesevolved.gifted.GiftedMobs.of(SylarDuel.sylar());
                    helper.assertTrue(gift == null || !gift.unbound(), "He yields; he doesn't turn unbound");
                    helper.assertTrue(player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.raid.Raider.class,
                            player.getBoundingBox().inflate(48)).isEmpty(), "and no raiders answer a call");
                }))
                .thenExecuteAfter(40, guard(() -> {
                    try {
                        helper.assertTrue(!SylarDuel.running(), "He folds away");
                        helper.succeed();
                    } finally { quietReset(helper); remove(player); }
                }));
    }

    @GameTest(template = "rewind_empty", batch = "sylar.stalk_creeper", timeoutTicks = 200)
    public static void theHeldCreeperIsHeldAtTheirShoulder(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer player = player(helper, ModAbilities.PHASING_ID, 4, "stalk-creeper");
        try {
            out(helper, player, 10);
            // Its creeper is known before it joins the world, or the sightings' own join hook turns it away.
            helper.assertTrue(SylarSightings.start(player, SylarStalk.Kind.CREEPER), "The creeper sighting finds somewhere for him to stand");
            helper.assertTrue(SylarSightings.running(), "and runs: its creeper isn't turned away as it joins");
        } catch (RuntimeException | AssertionError error) { quietReset(helper); remove(player); throw error; }
        helper.startSequence()
                .thenExecuteAfter(3, guard(() -> {
                    try {
                        var held = player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Creeper.class,
                                player.getBoundingBox().inflate(8), c -> c.getTags().contains(SylarSightings.HELD_TAG));
                        helper.assertTrue(held.size() == 1 && held.get(0).distanceTo(player) < 3, "One creeper, held at their shoulder: " + held.size());
                        helper.succeed();
                    } finally { quietReset(helper); remove(player); }
                }));
    }

    @GameTest(template = "rewind_empty", batch = "sylar.stalk_off", timeoutTicks = 300)
    public static void theOffSwitchCallsOffASightingAndTheDuelAndNothingCounts(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer player = player(helper, ModAbilities.PYROKINESIS_ID, 4, "stalk-off");
        var enabled = HeroesEvolvedConfig.COMMON.sylarEnabled;
        boolean was = enabled.get();
        Vec3 home = player.position();
        try {
            out(helper, player, 4);
            helper.assertTrue(SylarSightings.start(player, SylarStalk.Kind.WHISPER), "A whisper starts");
            enabled.set(false);
        } catch (RuntimeException | AssertionError error) { enabled.set(was); quietReset(helper); remove(player); throw error; }
        helper.startSequence()
                .thenExecuteAfter(25, () -> {
                    try {
                        SylarData.Stalk s = SylarData.get(player.getServer()).stalk(player.getUUID());
                        helper.assertTrue(!SylarSightings.running() && s.sightings == 0, "Switched off: the sighting is called off and doesn't count");
                        helper.assertTrue(SylarStalk.next(player).contains("switched off"), "and an operator is told why");
                        enabled.set(true);
                        helper.assertTrue(SylarDuel.begin(player, Vec3.atBottomCenterOf(helper.absolutePos(new net.minecraft.core.BlockPos(4, 2, 12)))), "A duel starts");
                        enabled.set(false);
                    } catch (RuntimeException | AssertionError error) { enabled.set(was); quietReset(helper); remove(player); throw error; }
                })
                .thenExecuteAfter(25, () -> {
                    try {
                        SylarData.Stalk s = SylarData.get(player.getServer()).stalk(player.getUUID());
                        helper.assertTrue(!SylarDuel.running() && player.position().distanceToSqr(home) < 0.01,
                                "Switched off mid-duel: everyone is home: " + player.position());
                        helper.assertTrue(s.losses == 0 && !s.duelWon, "and nothing counted");
                        helper.succeed();
                    } finally { enabled.set(was); quietReset(helper); remove(player); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.stalk_migrate")
    public static void oldWorldsMoveOntoTheStalker(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer listed = player(helper, ModAbilities.PYROKINESIS_ID, 4, "stalk-old-listed");
        ServerPlayer winner = player(helper, ModAbilities.PHASING_ID, 7, "stalk-old-winner");
        var server = listed.getServer();
        var end = com.jayptucker.heroesevolved.endgame.EndData.get(server);
        boolean ended = end.completed;
        try {
            end.completed = false;
            // A world where he was coming for them (the old story): out of his cell, and he starts with them part-way.
            SylarData data = wake(helper, listed);
            data.stage(SylarData.OUT);
            data.version(0);
            SylarStalk.migrate(server, data);
            SylarData.Stalk s = data.stalk(listed.getUUID());
            int start = Math.min(3, SylarStalk.before() - 1);
            helper.assertTrue(data.version() == SylarData.VERSION && s.sightings == start && s.next > SylarStalk.now(server),
                    "Out of his cell: the stalking picks up part-way, a day on (" + s.sightings + ")");
            SylarStalk.migrate(server, data);
            helper.assertTrue(data.stalk(listed.getUUID()).sightings == start, "Only once");
            // A world where he was beaten in his Collection before the End: winners have stood him off, the story goes on.
            server.overworld().getDataStorage().set(SylarData.NAME, new SylarData());
            data = SylarData.get(server);
            data.list(listed.getUUID(), "stalk-old-listed");
            data.list(winner.getUUID(), "stalk-old-winner");
            data.stage(SylarData.BEATEN);
            data.won(winner.getUUID());
            data.version(0);
            SylarStalk.migrate(server, data);
            helper.assertTrue(data.stage() == SylarData.OUT && data.giftsBack() && data.owed() == 0,
                    "Beaten before the End: he is out again, and nobody he emptied loses their gift twice");
            helper.assertTrue(data.stalk(winner.getUUID()).duelWon && data.stalk(winner.getUUID()).sightings >= SylarStalk.before(),
                    "Old winners count as having stood him off");
            helper.assertTrue(!data.stalk(listed.getUUID()).duelWon && data.stalk(listed.getUUID()).sightings == start,
                    "Everyone else picks up part-way");
            helper.assertTrue(CollectionArena.refusal(winner) == null, "and Gray & Sons stays open for re-fights");
            helper.succeed();
        } finally { end.completed = ended; quietReset(helper); remove(listed, winner); }
    }
}
