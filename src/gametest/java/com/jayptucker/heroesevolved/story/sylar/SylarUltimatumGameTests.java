package com.jayptucker.heroesevolved.story.sylar;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.radio.RadioVoice;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.Rebuild;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.story.sylar.SylarCollectionGameTests.*;

/**
 * Trello #241, "make Sylar even better": his friend's casual names, the note for a gift, mining only what nature
 * placed, the radio a voice comes over, every line he can say written down, and the Ultimatum (the clock always leaves
 * time to walk there; undone by hand; set off by fire in the village, breaking only what nobody built; carried clear;
 * seized in water; jolted by blows and stopped by a shock; a hostage taken or freed; the lie found out; the off switch;
 * no village, no Ultimatum).
 *
 * <p>Each test runs alone in its batch: one Ultimatum, one sighting at a time. Uses {@link SylarCollectionGameTests}'
 * players and reset.</p>
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SylarUltimatumGameTests {
    private SylarUltimatumGameTests() {}

    private static void quiet(GameTestHelper helper) {
        SylarUltimatum.reset();
        SylarSightings.reset();
        SylarDuel.reset();
        reset(helper);
    }

    private static Vec3 at(GameTestHelper helper, int x, int z) { return Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(x, 2, z))); }

    private static Villager villager(GameTestHelper helper, int x, int z) {
        Villager v = helper.spawn(EntityType.VILLAGER, new BlockPos(x, 2, z));
        v.setPersistenceRequired();
        return v;
    }

    /** The Rebuild sites the test left round {@code bell}, dropped so nothing is put back in a later test's space. */
    private static int dropSites(GameTestHelper helper, BlockPos bell) {
        int n = 0;
        for (Rebuild.Site s : Rebuild.all(helper.getLevel())) if (s.bell().equals(bell)) { Rebuild.drop(helper.getLevel(), s); n++; }
        return n;
    }

    // ------------------------------------------------------------------
    // Numbers, names and words
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_numbers")
    public static void theClockAlwaysLeavesTimeToWalkThereAndEveryLineHeSaysIsWritten(GameTestHelper helper) {
        for (int d = SylarUltimatum.NEAR; d <= SylarUltimatum.FAR; d += 10) {
            int t = SylarUltimatum.deadline(d), walk = (int) Math.ceil(d / SylarUltimatum.PACE * 20);
            helper.assertTrue(t >= walk + 20 * 20 && t >= SylarUltimatum.LEAST && t <= SylarUltimatum.MOST,
                    "A village " + d + " blocks off gets " + t + " ticks: the walk (" + walk + ") and twenty seconds more at least");
        }
        helper.assertTrue(key(SylarUltimatum.spoken(2400)).endsWith("many") && key(SylarUltimatum.spoken(1800)).endsWith("one_half")
                && key(SylarUltimatum.spoken(1200)).endsWith("one") && key(SylarUltimatum.spoken(600)).endsWith("half"), "Minutes as he'd say them");
        // Names as a friend would type them: never the whole username.
        Map<String, String> names = Map.of("888noah888", "noah", "EgglessEggsalad", "egg", "EgglessEggSalad", "egg",
                "Christopher_99", "chris", "xXSlayerXx", "slayer", "TheRealJohn", "john", "MrBeast6000", "beast", "Alexander", "alex");
        names.forEach((user, nick) -> helper.assertTrue(Nicknames.of(user).equals(nick), user + " is \"" + nick + "\", not \"" + Nicknames.of(user) + "\""));
        // Every line he can say is in the language file: his study of every power, the friend's chatter, the Ultimatum.
        JsonObject lang;
        try (var in = SylarUltimatum.class.getResourceAsStream("/assets/heroesevolved/lang/en_us.json")) {
            lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) { throw new AssertionError(e); }
        List<String> keys = new ArrayList<>();
        for (ResourceLocation power : powers()) for (int i = 0; i < 2; i++) keys.add(SylarSightings.studyKey(power, i));
        keys.add(SylarSightings.studyKey(null, 0));
        keys.add(SylarSightings.studyKey(null, 5));
        SylarFriend.VARIANTS.forEach((kind, n) -> { for (int i = 0; i < n; i++) keys.add("story.heroesevolved.sylar.friend." + kind + "." + i); });
        String u = "story.heroesevolved.sylar.ultimatum.";
        for (String k : List.of("arrive.0", "arrive.1", "arrive.2", "claim.bomb.0", "claim.bomb.1", "claim.hostage.0", "claim.hostage.1",
                "time.0", "time.1", "go.0", "go.1", "struck", "another", "mind.true", "mind.lie", "bar.bomb", "bar.hostage", "bar.undoing",
                "call.bomb", "call.hostage", "jolt", "fire", "thanks", "freed", "clear", "blast", "taken", "lie", "lie.name", "their", "someone",
                "saved.undone", "saved.dampened", "saved.water", "saved.shock", "saved.stopped", "whisper.saved.0", "whisper.saved.1",
                "whisper.saved.2", "whisper.clear.0", "whisper.clear.1", "whisper.blast.0", "whisper.blast.1", "whisper.taken.0",
                "whisper.taken.1", "whisper.lie.0", "whisper.lie.1", "minutes.half", "minutes.one", "minutes.one_half", "minutes.many",
                "minutes.many_half")) keys.add(u + k);
        for (int i = 0; i < 3; i++) keys.add("story.heroesevolved.sylar.prisoner.goal." + i);
        keys.add("story.heroesevolved.sylar.stalk.spotted.ultimatum");
        keys.add("entity.heroesevolved.clockwork_charge");
        for (String k : keys) helper.assertTrue(lang.has(k), "Written down: " + k);
        helper.succeed();
    }

    private static String key(net.minecraft.network.chat.Component c) { return ((TranslatableContents) c.getContents()).getKey(); }

    /** Every power the mod has, from {@code ModAbilities}' ids. */
    private static List<ResourceLocation> powers() {
        List<ResourceLocation> out = new ArrayList<>();
        for (var f : ModAbilities.class.getFields())
            if (f.getType() == ResourceLocation.class && f.getName().endsWith("_ID")) {
                try { out.add((ResourceLocation) f.get(null)); } catch (IllegalAccessException e) { throw new AssertionError(e); }
            }
        return out;
    }

    // ------------------------------------------------------------------
    // The friend
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "sylar.friend_gift")
    public static void aGiftIsGoneAndHisNoteTurnsUpWhenYouWakeAndHeMinesOnlyWhatNatureLaid(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 4, "friend-gift");
        try {
            SylarData data = SylarData.get(p.getServer());
            SylarData.Stalk s = data.stalk(p.getUUID());
            s.gift = "minecraft:gold_ingot";
            s.giftCount = 3;
            NeoForge.EVENT_BUS.post(new PlayerWakeUpEvent(p, false, false));
            ItemStack note = ItemStack.EMPTY;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(Items.PAPER)) note = p.getInventory().getItem(i);
            helper.assertTrue(!note.isEmpty() && note.get(net.minecraft.core.component.DataComponents.LORE) != null && s.gift == null,
                    "A note in a careful hand, once, when they wake");
            // He mines stone and ore that nobody placed, and nothing with water beside it.
            var level = helper.getLevel();
            BlockPos stone = helper.absolutePos(new BlockPos(3, 2, 3)), built = helper.absolutePos(new BlockPos(5, 2, 3)),
                    wet = helper.absolutePos(new BlockPos(7, 2, 3)), chest = helper.absolutePos(new BlockPos(9, 2, 3));
            helper.setBlock(new BlockPos(3, 2, 3), Blocks.STONE);
            helper.setBlock(new BlockPos(5, 2, 3), Blocks.STONE);
            PlayerBuilt.mark(level, built);
            helper.setBlock(new BlockPos(7, 2, 3), Blocks.IRON_ORE);
            helper.setBlock(new BlockPos(7, 2, 4), Blocks.WATER);
            helper.setBlock(new BlockPos(9, 2, 3), Blocks.CHEST);
            helper.assertTrue(SylarFriend.minable(level, stone), "Natural stone: yes");
            helper.assertTrue(!SylarFriend.minable(level, built), "Stone a player placed: never");
            helper.assertTrue(!SylarFriend.minable(level, wet), "Ore with water beside it: no (he'd let it loose)");
            helper.assertTrue(!SylarFriend.minable(level, chest), "A chest: never");
            int t = SylarFriend.breakTicks(level, stone, new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(t >= 5 && t <= 12, "Stone takes an iron pickaxe as long as it takes a player: " + t);
            // A radio tuned to a frequency is what a voice comes over.
            helper.assertTrue(RadioVoice.tunedTo(p) == null, "No radio, no voice over one");
            ItemStack radio = EmergencyBand.radio();
            if (!radio.isEmpty()) {
                p.getInventory().add(radio);
                helper.assertTrue(RadioVoice.tunedTo(p) != null && RadioVoice.tunedTo(p).endsWith("FM"), "A tuned walkie-talkie: " + RadioVoice.tunedTo(p));
            }
            helper.succeed();
        } finally { quiet(helper); remove(p); }
    }

    // ------------------------------------------------------------------
    // The Ultimatum
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_undone", timeoutTicks = 200)
    public static void hisClockworkIsUndoneByHoldingUseOnItAndTheVillageIsSaved(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 4, "ult-undo");
        Villager v = villager(helper, 10, 10);
        Vec3 spot = at(helper, 5, 8);
        BlockPos bell = helper.absolutePos(new BlockPos(8, 2, 8));
        try {
            helper.assertTrue(SylarUltimatum.startAt(p, SylarUltimatum.Threat.BOMB, bell, spot, null, List.of(v), 2000), "The clock starts");
            p.teleportTo(spot.x + 1.5, spot.y, spot.z);
        } catch (RuntimeException | AssertionError error) { quiet(helper); remove(p); throw error; }
        helper.startSequence()
                .thenExecuteAfter(3, guard(() -> {
                    ClockworkCharge c = SylarUltimatum.charge();
                    helper.assertTrue(c != null && c.distanceToSqr(spot) < 1 && !c.collar() && c.fuse() > 1900, "Ticking where he left it");
                    helper.assertTrue(!c.hurt(p.damageSources().playerAttack(p), 100) && c.isAlive(), "Blows don't break it...");
                    helper.assertTrue(SylarUltimatum.left() <= 2000 - SylarUltimatum.JOLT, "...they bring it sooner: " + SylarUltimatum.left());
                }))
                .thenExecuteFor(SylarUltimatum.UNDO / SylarUltimatum.TINKER + 2, () -> SylarUltimatum.tinker(p))
                .thenExecuteAfter(2, () -> {
                    try {
                        SylarData.Stalk s = SylarData.get(p.getServer()).stalk(p.getUUID());
                        helper.assertTrue(!SylarUltimatum.running() && SylarUltimatum.charge() == null, "Undone: it's over");
                        helper.assertTrue(s.ultimatums == 1 && s.saved == 1 && s.spotted == 1 && s.sightings == 1, "and it counts as beating him at it");
                        helper.assertTrue(dropSites(helper, bell) == 0, "Nothing in the village broke");
                        helper.succeed();
                    } finally { quiet(helper); remove(p); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_blast", timeoutTicks = 200)
    public static void fireSetsItOffInTheVillageBreakingOnlyWhatNobodyBuilt(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 15, "ult-blast");
        Villager v = villager(helper, 8, 5);
        Vec3 spot = at(helper, 5, 5);
        BlockPos bell = helper.absolutePos(new BlockPos(5, 2, 10));
        BlockPos stone = helper.absolutePos(new BlockPos(5, 2, 6)), built = helper.absolutePos(new BlockPos(6, 2, 5));
        try {
            helper.setBlock(new BlockPos(5, 2, 6), Blocks.STONE);
            helper.setBlock(new BlockPos(6, 2, 5), Blocks.COBBLESTONE);
            PlayerBuilt.mark(helper.getLevel(), built);
            helper.assertTrue(SylarUltimatum.startAt(p, SylarUltimatum.Threat.BOMB, bell, spot, null, List.of(v), 2000), "The clock starts");
        } catch (RuntimeException | AssertionError error) { quiet(helper); remove(p); throw error; }
        helper.startSequence()
                .thenExecuteAfter(3, guard(() -> {
                    ClockworkCharge c = SylarUltimatum.charge();
                    helper.assertTrue(c != null, "Ticking");
                    c.hurt(p.damageSources().onFire(), 1);
                }))
                .thenExecuteAfter(3, () -> {
                    try {
                        SylarData.Stalk s = SylarData.get(p.getServer()).stalk(p.getUUID());
                        helper.assertTrue(!SylarUltimatum.running(), "Fire set it off at once");
                        helper.assertTrue(helper.getLevel().getBlockState(stone).isAir(), "It broke the stone beside it");
                        helper.assertTrue(helper.getLevel().getBlockState(built).is(Blocks.COBBLESTONE), "but never what a player built");
                        helper.assertTrue(v.getHealth() < v.getMaxHealth(), "Their villager, three blocks off, was hurt");
                        helper.assertTrue(dropSites(helper, bell) == 1, "and the village will rebuild what broke");
                        helper.assertTrue(s.studied == 1 && s.saved == 0, "Late: it counts as his");
                        helper.succeed();
                    } finally { quiet(helper); remove(p); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_clear", timeoutTicks = 200)
    public static void goneOffClearOfTheBellItSparesTheVillage(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 15, "ult-clear");
        Vec3 spot = at(helper, 5, 5);
        // The bell is well over twenty blocks off: someone carried his clockwork out here.
        BlockPos bell = helper.absolutePos(new BlockPos(5, 2, 5)).offset(40, 0, 0);
        try {
            helper.assertTrue(SylarUltimatum.startAt(p, SylarUltimatum.Threat.BOMB, bell, spot, null, List.of(), 20), "A short clock");
        } catch (RuntimeException | AssertionError error) { quiet(helper); remove(p); throw error; }
        helper.startSequence()
                .thenExecuteAfter(30, () -> {
                    try {
                        SylarData.Stalk s = SylarData.get(p.getServer()).stalk(p.getUUID());
                        helper.assertTrue(!SylarUltimatum.running(), "It went off");
                        helper.assertTrue(s.saved == 1 && s.spotted == 1 && dropSites(helper, bell) == 0, "clear of the village: saved, nothing to rebuild");
                        helper.succeed();
                    } finally { quiet(helper); remove(p); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_water", timeoutTicks = 200)
    public static void waterSeizesItsWorksAndAShockStopsIt(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 4, "ult-water");
        Vec3 spot = at(helper, 5, 5);
        BlockPos bell = helper.absolutePos(new BlockPos(8, 2, 8));
        try {
            helper.setBlock(new BlockPos(5, 2, 5), Blocks.WATER);
            helper.assertTrue(SylarUltimatum.startAt(p, SylarUltimatum.Threat.BOMB, bell, spot, null, List.of(), 2000), "The clock starts");
        } catch (RuntimeException | AssertionError error) { quiet(helper); remove(p); throw error; }
        helper.startSequence()
                .thenExecuteAfter(5, guard(() -> {
                    SylarData.Stalk s = SylarData.get(p.getServer()).stalk(p.getUUID());
                    helper.assertTrue(!SylarUltimatum.running() && s.saved == 1, "Set down in water, its works seize");
                    helper.setBlock(new BlockPos(5, 2, 5), Blocks.AIR);
                    helper.assertTrue(SylarUltimatum.startAt(p, SylarUltimatum.Threat.BOMB, bell, spot, null, List.of(), 2000), "Another");
                }))
                .thenExecuteAfter(3, guard(() -> {
                    ClockworkCharge c = SylarUltimatum.charge();
                    helper.assertTrue(c != null, "Ticking");
                    c.hurt(p.damageSources().lightningBolt(), 5);
                }))
                .thenExecuteAfter(2, () -> {
                    try {
                        SylarData.Stalk s = SylarData.get(p.getServer()).stalk(p.getUUID());
                        helper.assertTrue(!SylarUltimatum.running() && s.saved == 2 && s.ultimatums == 2, "A shock through its works stops it for good");
                        helper.succeed();
                    } finally { quiet(helper); remove(p); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_hostage", timeoutTicks = 200)
    public static void theHostageWearsHisCollarAndIsTakenWhenTheClockRunsOut(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 4, "ult-hostage");
        Villager held = villager(helper, 5, 8), other = villager(helper, 10, 10);
        BlockPos bell = helper.absolutePos(new BlockPos(8, 2, 8));
        try {
            helper.assertTrue(SylarUltimatum.startAt(p, SylarUltimatum.Threat.HOSTAGE, bell, held.position(), held, List.of(held, other), 30),
                    "He holds one of them");
        } catch (RuntimeException | AssertionError error) { quiet(helper); remove(p); throw error; }
        helper.startSequence()
                .thenExecuteAfter(5, guard(() -> {
                    ClockworkCharge c = SylarUltimatum.charge();
                    helper.assertTrue(c != null && c.collar() && c.distanceTo(held) < 1.5, "His works round their neck");
                    helper.assertTrue(held.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and they can't move");
                }))
                .thenExecuteAfter(35, () -> {
                    try {
                        SylarData.Stalk s = SylarData.get(p.getServer()).stalk(p.getUUID());
                        helper.assertTrue(!SylarUltimatum.running() && held.isRemoved() && other.isAlive(), "Time's up: he took them, and only them");
                        helper.assertTrue(s.studied == 1, "and it counts as his");
                        helper.succeed();
                    } finally { quiet(helper); remove(p); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_freed", timeoutTicks = 200)
    public static void undoingTheCollarFreesTheHostage(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 4, "ult-freed");
        Villager held = villager(helper, 5, 8);
        BlockPos bell = helper.absolutePos(new BlockPos(8, 2, 8));
        try {
            helper.assertTrue(SylarUltimatum.startAt(p, SylarUltimatum.Threat.HOSTAGE, bell, held.position(), held, List.of(held), 2000), "Held");
            p.teleportTo(held.getX() + 1.5, held.getY(), held.getZ());
        } catch (RuntimeException | AssertionError error) { quiet(helper); remove(p); throw error; }
        helper.startSequence()
                .thenExecuteAfter(3, guard(() -> helper.assertTrue(SylarUltimatum.charge() != null, "Collared")))
                .thenExecuteFor(SylarUltimatum.UNDO / SylarUltimatum.TINKER + 2, () -> SylarUltimatum.tinker(p))
                .thenExecuteAfter(2, () -> {
                    try {
                        SylarData.Stalk s = SylarData.get(p.getServer()).stalk(p.getUUID());
                        helper.assertTrue(!SylarUltimatum.running() && held.isAlive() && !held.isRemoved()
                                && !held.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Free, and able to move");
                        helper.assertTrue(s.saved == 1, "and it counts as beating him");
                        helper.succeed();
                    } finally { quiet(helper); remove(p); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_nobody", timeoutTicks = 200)
    public static void aHostageHeCantFindBecomesHisClockwork(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 4, "ult-nobody");
        BlockPos bell = helper.absolutePos(new BlockPos(8, 2, 8));
        SylarUltimatum.Plan plan;
        try {
            helper.setBlock(new BlockPos(8, 2, 8), Blocks.BELL);
            // Nobody lives here: earlier tests' villagers are cleared out of the village's reach.
            for (Villager v : helper.getLevel().getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(bell).inflate(130, 64, 130))) v.discard();
            plan = new SylarUltimatum.Plan(p, SylarUltimatum.Threat.HOSTAGE, bell);
            plan.claimsHostage = true;
        } catch (RuntimeException | AssertionError error) { quiet(helper); remove(p); throw error; }
        SylarUltimatum.Plan pl = plan;
        helper.startSequence()
                .thenExecuteFor(60, () -> SylarUltimatum.load(pl))
                .thenExecute(() -> {
                    try {
                        helper.assertTrue(pl.ready && pl.threat == SylarUltimatum.Threat.BOMB && !pl.claimsHostage && pl.spot != null,
                                "Nobody to hold: he says he left his clockwork instead, and it is ready to go (" + pl.threat + ", ready " + pl.ready + ")");
                        helper.succeed();
                    } finally { quiet(helper); remove(p); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_lie", timeoutTicks = 200)
    public static void theLieIsFoundOutWhenYouGetThereAndANameComesOffHisList(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 4, "ult-lie");
        SylarData data = wake(helper, p);
        int owed = data.owed();
        boolean names = !data.giftsBack() && data.list().stream().anyMatch(e -> !e.crossed);
        try {
            // The "village" is right where they stand: they're there already.
            helper.assertTrue(SylarUltimatum.startAt(p, SylarUltimatum.Threat.LIE, p.blockPosition(), p.position(), null, List.of(), 2000), "He lies");
            helper.assertTrue(SylarUltimatum.charge() == null, "Nothing is put anywhere");
        } catch (RuntimeException | AssertionError error) { quiet(helper); remove(p); throw error; }
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    try {
                        SylarData.Stalk s = data.stalk(p.getUUID());
                        helper.assertTrue(!SylarUltimatum.running() && s.studied == 1, "Found out on arrival: he got what he wanted");
                        helper.assertTrue(data.owed() == (names ? owed + 2 : owed), "a name came off his list while they ran: " + owed + " -> " + data.owed());
                        helper.succeed();
                    } finally { quiet(helper); remove(p); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_respawn", timeoutTicks = 200)
    public static void theClockFollowsTheOneHeToldThroughADeath(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 4, "ult-respawn");
        SylarData data = wake(helper, p);
        // The "village" is out past where arriving counts and where its bar reaches: they aren't there yet.
        BlockPos bell = p.blockPosition().offset(com.jayptucker.heroesevolved.village.Villages.RADIUS + 64, 0, 0);
        try {
            helper.assertTrue(SylarUltimatum.startAt(p, SylarUltimatum.Threat.LIE, bell, Vec3.atCenterOf(bell), null, List.of(), 2000), "He lies");
            helper.assertTrue(SylarUltimatum.seeing().contains(p), "The one he told sees the clock");
            // They die and come back: a new ServerPlayer for the same person, standing at the bell.
            ServerPlayer back = new net.neoforged.neoforge.common.util.FakePlayer(helper.getLevel(), p.getGameProfile());
            back.setPos(Vec3.atBottomCenterOf(bell));
            SylarUltimatum.respawn(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent(back, false));
            helper.assertTrue(!SylarUltimatum.seeing().contains(p) && SylarUltimatum.seeing().contains(back),
                    "The old body leaves the bar (or its updates would reach a client that removed it) and the new one sees it");
            helper.assertTrue(SylarUltimatum.running(), "The clock runs on");
        } catch (RuntimeException | AssertionError error) { quiet(helper); remove(p); throw error; }
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    try {
                        helper.assertTrue(!SylarUltimatum.running() && data.stalk(p.getUUID()).studied == 1, "Arriving in the new body finds the lie out");
                        helper.succeed();
                    } finally { quiet(helper); remove(p); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_off", timeoutTicks = 200)
    public static void theOffSwitchCallsOffTheUltimatumAndNothingHappensToTheVillage(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 4, "ult-off");
        var enabled = HeroesEvolvedConfig.COMMON.sylarEnabled;
        boolean was = enabled.get();
        Vec3 spot = at(helper, 5, 5);
        BlockPos bell = helper.absolutePos(new BlockPos(8, 2, 8));
        try {
            helper.setBlock(new BlockPos(5, 2, 6), Blocks.STONE);
            helper.assertTrue(SylarUltimatum.startAt(p, SylarUltimatum.Threat.BOMB, bell, spot, null, List.of(), 30), "The clock starts");
            enabled.set(false);
        } catch (RuntimeException | AssertionError error) { enabled.set(was); quiet(helper); remove(p); throw error; }
        helper.startSequence()
                .thenExecuteAfter(25, () -> {
                    try {
                        SylarData.Stalk s = SylarData.get(p.getServer()).stalk(p.getUUID());
                        helper.assertTrue(!SylarUltimatum.running() && SylarUltimatum.charge() == null, "Switched off: called off");
                        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(5, 2, 6))).is(Blocks.STONE)
                                && dropSites(helper, bell) == 0, "and nothing in the village was touched");
                        helper.assertTrue(s.sightings == 0 && s.saved == 0 && s.studied == 0, "and nothing counted");
                        helper.succeed();
                    } finally { enabled.set(was); quiet(helper); remove(p); }
                });
    }

    @GameTest(template = "rewind_empty", batch = "sylar.ultimatum_novillage")
    public static void withNoVillageInReachThereIsNoUltimatum(GameTestHelper helper) {
        quiet(helper);
        ServerPlayer p = player(helper, ModAbilities.PHASING_ID, 4, "ult-none");
        try {
            SylarData data = wake(helper, p);
            SylarStory.out(p.getServer());
            PlayerProgressionService.setPowerLevel(p, 30);
            // The test world is flat, with no villages anywhere.
            helper.assertTrue(!SylarSightings.start(p, SylarStalk.Kind.ULTIMATUM), "No village to name: it doesn't start");
            helper.assertTrue(!SylarUltimatum.running() && !SylarSightings.running()
                            && !com.jayptucker.heroesevolved.village.VillageTickets.held(SylarUltimatum.TICKET), "and nothing is left held");
            helper.assertTrue(SylarStalk.show(p, SylarStalk.Kind.ULTIMATUM).contains("no village"), "An operator is told why");
            helper.assertTrue(data.stalk(p.getUUID()).sightings == 0, "Nothing counted");
            helper.succeed();
        } finally { quiet(helper); remove(p); }
    }
}
