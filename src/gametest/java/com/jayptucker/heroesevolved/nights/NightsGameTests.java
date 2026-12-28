package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.aurora.Lodes;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneSettings;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.events.WorldEvent;
import com.jayptucker.heroesevolved.events.WorldEventSettings;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.mission.Missions;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.WokenTestSupport;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldTestHelp;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.reborn.RebornTestSupport;
import com.jayptucker.heroesevolved.reborn.Worn;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** The new world's nights: which ones they come on, what a shut door is worth, Tomas, one that only looks, and the light that fell. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class NightsGameTests {
    /** A stone field high over the new world: over there, or, in a world with a town under that (they come into no town), further along ({@link Out#clear}). */
    private static BlockPos FIELD = new BlockPos(6_008, 210, 6_008);
    private static final int WIDE = 54;

    /** About one night in three once they have been here, never two in a row; none before the first. */
    @GameTest(template = "rewind_empty", batch = "nights.which", timeoutTicks = 60)
    public static void aboutOneNightInThreeAndNeverTwoRunning(GameTestHelper h) {
        try (Out o = new Out(h, 0)) {
            NightsData d = o.data;
            d.first = d.day = -1;  // (A night another test had settled, of the same day, would stay as it was.)
            for (int i = 0; i < 12; i++) { o.night(i, Nights.DUSK + 200); Nights.look(o.world); h.assertTrue(d.tonight == Nights.Tonight.NOTHING, "Nothing before the first visit"); }
            d.first = d.lastHunt = 30;
            int came = 0, looked = 0, nights = 400;
            boolean last = false;
            for (int i = 0; i < nights; i++) {
                o.night(i, Nights.DUSK + 200);
                Nights.look(o.world);
                boolean now = d.tonight == Nights.Tonight.HUNT;
                h.assertTrue(!(now && last), "Two nights running, night " + i);
                h.assertTrue(d.hour >= Nights.SOONEST && d.hour < Nights.LATEST, "An hour of the night: " + d.hour);
                Nights.Tonight before = d.tonight;
                Nights.look(o.world);
                h.assertTrue(d.tonight == before, "One decision a night");
                if (now) { d.lastHunt = Days.today(o.world); came++; }
                if (d.tonight == Nights.Tonight.WATCHER) looked++;
                last = now;
            }
            h.assertTrue(came > nights * .25 && came < nights * .42, "About one in three: " + came + " of " + nights);
            h.assertTrue(looked > nights * .2, "On others one only looks: " + looked);
            // It is all kept with the save.
            d.came.add("somebody"); d.woken.add("heroesevolved:flight"); d.warned = 7; d.felt = 6;
            HolderLookup.Provider r = o.server.registryAccess();
            CompoundTag one = d.save(new CompoundTag(), r);
            h.assertTrue(one.equals(Out.load(one, r).save(new CompoundTag(), r)), "Saved and read back whole");
            one.remove("felt");
            h.assertTrue(Out.load(one, r).felt == -1, "In a world from before there was such a scene, nothing has been felt yet");
        }
        h.succeed();
    }

    /** They come out of the dark and know who you are; a shut house keeps them out, an open one doesn't; at dawn they go, and something is left. */
    @GameTest(template = "rewind_empty", batch = "nights.hunt", timeoutTicks = 2_400)
    public static void aShutDoorKeepsThemOutUntilItIsOpened(GameTestHelper h) {
        Out o = new Out(h, 2);
        ServerPlayer p = o.players.get(0), q = o.players.get(1);
        BlockPos home = FIELD.above();
        o.house(home);
        for (ServerPlayer each : o.players) each.moveTo(home.getX() + .5, home.getY(), home.getZ() + .5);
        o.night(0, Nights.SOONEST + 500);
        o.data.first = -1;
        int[] at = {0};
        String[] held = {""};
        o.play(h, 2_300, () -> "pack " + Nights.HUNTS.stream().map(NightHunt::describe).toList() + ", " + p.getHealth() + " " + q.getHealth() + ", " + p.position() + ", "
                + o.endborn().stream().map(e -> e.kind() + " " + e.act() + " at " + e.position() + " for " + e.getTarget() + " post " + e.postAt() + " sees " + e.hasLineOfSight(p) + " may " + e.canAttack(p)).toList(), List.of(
                () -> { o.data.day = -1; h.assertTrue(Missions.at(p) == null && Nights.begin(o.world, List.of(p, q), true), "Somewhere to come from"); return true; },
                () -> { h.assertTrue("first_night".equals(Missions.at(p)) && "first_night".equals(Missions.at(q)), "The first visit is the story's: " + Missions.at(p)); if (o.endborn().isEmpty()) { at[0]++; return false; } h.assertTrue(at[0] > NightHunt.QUIET, "It is quiet first: " + at[0]); return true; },
                () -> o.endborn().size() == 3,
                () -> { at[0] = 0; h.assertTrue(o.endborn().stream().allMatch(e -> e.position().distanceTo(p.position()) > 14), "They come out some way off"); return true; },
                // (Or, with everybody gone home, they were let go of with the ground, and the first visit was over with no button left.)
                () -> { held[0] = Nights.HUNTS.getFirst().held; h.assertTrue(VillageTickets.held(held[0]), "The ground they came out on is held"); return true; },
                () -> {
                    // Four walls, a roof and no way in: for twenty-five seconds not one of them is through it, however they fold.
                    h.assertTrue(o.endborn().stream().noneMatch(e -> new AABB(home).inflate(3, 4, 3).contains(e.position())), "One of them is in the house");
                    h.assertTrue(p.getHealth() == 20 && q.getHealth() == 20, "Nobody inside is touched");
                    return ++at[0] > 500;
                },
                () -> { h.assertTrue(o.endborn().size() == 3 && o.endborn().stream().allMatch(e -> e.position().distanceTo(p.position()) < 22), "They stand round it and wait"); return true; },
                () -> { o.world.removeBlock(home.offset(0, 0, 4), false); o.world.removeBlock(home.offset(0, 1, 4), false); at[0] = 0; return true; },
                () -> {
                    // (About ten seconds. They once walked in too close to see under the top of the doorway, and took thirty, or never came.)
                    h.assertTrue(++at[0] < 400, "An open door lets them in: " + o.endborn().stream().map(e -> e.act() + " at " + e.position() + " for " + e.getTarget() + " sees " + e.hasLineOfSight(p)).toList());
                    return p.getHealth() < 20 || q.getHealth() < 20;
                },
                () -> { for (ServerPlayer each : o.players) each.setHealth(20); o.night(0, Nights.DAWN + 100); return true; },
                () -> { for (ServerPlayer each : o.players) each.setHealth(20); return Nights.HUNTS.isEmpty(); },
                () -> {
                    h.assertTrue(o.endborn().isEmpty() && Missions.at(p) == null, "All of them are gone at dawn");
                    h.assertTrue(!VillageTickets.held(held[0]), "and the ground is let go of");
                    h.assertTrue(o.lying(ModItems.DRIFT_BUTTON.get()) == 1, "One button, and only one: " + o.lying(ModItems.DRIFT_BUTTON.get()));
                    h.assertTrue(o.data.first == Days.today(o.world) && o.data.came.size() == 2 && Nights.behind(o.world), "It is remembered");
                    return true;
                }));
    }

    /** The first night: he comes before they do, says it once, and folds away. Struck, he is gone, and nobody sleeps while he waits. */
    @GameTest(template = "rewind_empty", batch = "nights.tomas", timeoutTicks = 900)
    public static void tomasSaysItOnceAndIsGone(GameTestHelper h) {
        Out o = new Out(h, 1);
        ServerPlayer p = o.players.getFirst();
        List<String> said = DialogueTestSupport.lines(Tomas.script());
        h.assertTrue(said.size() == 3 && said.get(1).contains("shut the door") && said.get(2).contains("needles"), "What he has to say: " + said);
        o.night(0, Nights.TOMAS + 100);
        o.data.first = o.data.warned = -1;
        o.data.hour = Nights.LATEST;
        o.play(h, 800, () -> "Tomas " + Tomas.he() + ", " + Dialogue.of(p), List.of(
                () -> Tomas.here() || Tomas.begin(o.world, List.of(p)),
                () -> {
                    EndbornEntity he = Tomas.he();
                    h.assertTrue(he.kind() == EndbornEntity.Kind.TOMAS && he.harmless(), "It is him, and he fights nobody");
                    he.setTarget(p);
                    h.assertTrue(he.getTarget() == null, "nor ever will");
                    h.assertTrue("somebody".equals(Nights.awake(o.world, p, p.blockPosition())), "Nobody sleeps with him out there");
                    h.assertTrue(Dialogue.of(p) == null, "He waits to be come near");
                    Vec3 near = he.position().add(p.position().subtract(he.position()).normalize().scale(5));
                    p.moveTo(near.x, FIELD.getY() + 1, near.z);
                    return true;
                },
                () -> Dialogue.of(p) != null,
                () -> !Tomas.here(),
                () -> {
                    h.assertTrue(o.data.warned == Days.today(o.world), "They have been warned");
                    h.assertTrue(o.endborn().isEmpty() || o.endborn().stream().allMatch(EndbornEntity::leaving), "He has folded away");
                    // Again (the console), and this time somebody hits him.
                    return Tomas.begin(o.world, List.of(p));
                },
                () -> { EndbornEntity he = Tomas.he(); float health = he.getHealth(); he.hurt(o.world.damageSources().playerAttack(p), 6); h.assertTrue(he.getHealth() == health && he.leaving(), "Struck, he only goes"); return true; },
                () -> !Tomas.here() && o.endborn().isEmpty()));
    }

    /**
     * The first power that wakes in anybody gives them all away: once in a world, before Tomas and once nobody is in the middle of
     * something, the First says so to everybody at once, and nothing hurts them meanwhile. Skipping it is having seen it.
     */
    @GameTest(template = "rewind_empty", batch = "nights.felt", timeoutTicks = 900)
    public static void theFirstAwakeningIsFeltOnceAndTomasComesAfter(GameTestHelper h) {
        Out o = new Out(h, 2);
        ServerPlayer p = o.players.get(0), q = o.players.get(1);
        o.woken = new WokenTestSupport(o.server);
        o.night(0, Nights.TOMAS + 100);
        o.fresh();
        long[] over = {0};
        int[] at = {0};
        o.play(h, 800, () -> "felt " + o.data.felt + " at " + Felt.ticks() + ", Tomas " + Tomas.he() + ", " + p.position() + " " + q.position(), List.of(
                () -> {
                    h.assertTrue(Felt.told(o.world, o.data) && !Felt.playing() && o.data.felt < 0, "Nothing has woken in anybody: there is nothing to feel");
                    // (In the same tick. Late in a full run the first landfall is long ago, so they are due without anything waking, and
                    // one look at the night in between would bring Tomas: then its moment has gone by.)
                    o.woken.wake();
                    h.assertTrue(Nights.due(o.world), "and now something has: tonight");
                    CutsceneSettings.set(Cutscene.FELT, false);
                    try { h.assertTrue(Felt.told(o.world, o.data) && !Felt.playing(), "Switched off, they come all the same"); }
                    finally { CutsceneSettings.set(Cutscene.FELT, true); }
                    // One of them is in the middle of something: it waits for them.
                    Dialogue.start(q, q, net.minecraft.network.chat.Component.literal("Somebody"), 0, Tomas.script(), () -> {});
                    h.assertTrue(!Felt.told(o.world, o.data) && !Felt.playing(), "It waits for whoever is talking");
                    Dialogue.quit(q);
                    h.assertTrue(!Felt.told(o.world, o.data) && Felt.watching(p) && Felt.watching(q), "Both of them see it, whoever woke");
                    return true;
                },
                () -> {
                    if (Felt.ticks() < 20) return false;
                    float health = p.getHealth();
                    p.hurt(p.damageSources().generic(), 5);
                    h.assertTrue(p.getHealth() == health && com.jayptucker.heroesevolved.cutscene.CutsceneGuard.watching(p), "Nothing hurts them in it");
                    h.assertTrue(!Tomas.here() && o.data.felt < 0, "and nobody comes yet");
                    Felt.skipped(p);
                    h.assertTrue(!Felt.watching(p) && Felt.watching(q), "One of them skips it, and the other sees the rest");
                    return true;
                },
                () -> { if (Felt.playing()) { h.assertTrue(!Tomas.here(), "Tomas waits for the one who is watching"); return false; } over[0] = o.world.getGameTime(); return true; },
                () -> { h.assertTrue(o.data.felt == Days.today(o.world), "It is behind them: " + o.data.felt); return Tomas.here(); },
                () -> {
                    h.assertTrue(o.world.getGameTime() - over[0] >= Felt.AFTER, "Tomas comes a little after: " + (o.world.getGameTime() - over[0]));
                    Tomas.forget();
                    // The first night comes to nothing, and it is the next one: they don't see it twice.
                    o.night(1, Nights.TOMAS + 100);
                    o.fresh(Days.today(o.world) - 1);
                    h.assertTrue(Felt.told(o.world, o.data) && !Felt.playing(), "Once in a world");
                    // And left in the middle of it, it is still to come.
                    o.fresh();
                    Felt.told(o.world, o.data);
                    h.assertTrue(Felt.playing() && Felt.stop() && !Felt.playing() && o.data.felt < 0, "Stopped, nobody has seen it");
                    return true;
                }));
    }

    /** The first visit has time for all that comes before it, or it is the next night's; and nobody is kept from their bed for one that isn't coming. */
    @GameTest(template = "rewind_empty", batch = "nights.late", timeoutTicks = 100)
    public static void wokenTooLateInTheNightTheyComeOnTheNext(GameTestHelper h) {
        try (Out o = new Out(h, 1); var woken = new WokenTestSupport(o.server)) {
            ServerPlayer p = o.players.getFirst();
            woken.wake();
            o.night(0, Nights.TOO_LATE + 50);
            o.fresh();
            o.data.hour = Nights.SOONEST;
            Nights.look(o.world);
            h.assertTrue(!Felt.playing() && !Tomas.here() && Nights.HUNTS.isEmpty(), "Too late for all of it tonight");
            h.assertTrue(Nights.due(o.world) && Nights.awake(o.world, p, p.blockPosition()) == null, "so they may sleep");
            o.night(0, Nights.TOO_LATE - 50);
            h.assertTrue(Nights.awake(o.world, p, p.blockPosition()) != null, "and a little sooner they couldn't");
            // One that has begun is seen through, however late.
            o.data.warned = Days.today(o.world);
            h.assertTrue(Nights.time(o.data, Days.today(o.world), Nights.LAST - 1), "Tomas has been: they come");
        }
        h.succeed();
    }

    /** Nobody goes out to him: he says all of it to everybody from where he stands, and nobody drops out of it for being indoors. */
    @GameTest(template = "rewind_empty", batch = "nights.tomas_door", timeoutTicks = 500)
    public static void heSaysItThroughTheDoorToWhoeverStaysIn(GameTestHelper h) {
        Out o = new Out(h, 2);
        ServerPlayer p = o.players.get(0), q = o.players.get(1);
        o.night(0, Nights.TOMAS + 100);
        o.data.first = o.data.warned = -1;
        o.data.hour = Nights.LATEST;
        o.play(h, 400, () -> "Tomas " + Tomas.he() + ", " + Dialogue.of(p) + ", " + Dialogue.of(q), List.of(
                () -> Tomas.here() || Tomas.begin(o.world, List.of(p, q)),
                () -> {
                    Vec3 he = Tomas.he().position(), off = p.position().subtract(he).multiply(1, 0, 1).normalize();
                    for (int i = 0; i < 2; i++) { Vec3 to = he.add(off.yRot(i * .1F).scale(15 + i * 2)); o.players.get(i).moveTo(to.x, FIELD.getY() + 1, to.z); }
                    Tomas.age = Tomas.WAITS;
                    return true;
                },
                () -> Dialogue.of(p) != null,
                () -> {
                    // (To the last of his three lines: the first of them was all that anybody further off than ten blocks heard.)
                    h.assertTrue(Dialogue.of(p) != null && Dialogue.of(p) == Dialogue.of(q), "Both of them hear all of it: " + Dialogue.of(p) + ", " + Dialogue.of(q));
                    return Dialogue.of(p).line().contains("needles");
                }));
    }

    /** One that only looks: it stands still, goes for nobody, and is gone when it is walked up to. */
    @GameTest(template = "rewind_empty", batch = "nights.watcher", timeoutTicks = 500)
    public static void oneFarOffOnlyLooks(GameTestHelper h) {
        Out o = new Out(h, 1);
        ServerPlayer p = o.players.getFirst();
        o.night(0, Nights.SOONEST);
        // (Nobody else is due: late in a long run the world has been lived in, and Tomas would come to warn them of a first night.)
        o.past();
        Vec3[] stood = {null};
        int[] at = {0};
        o.play(h, 400, () -> o.endborn().toString(), List.of(
                () -> { h.assertTrue(Watcher.begin(o.world, List.of(p)), "Somewhere to stand"); return true; },
                () -> { if (o.endborn().size() != 1) return false; stood[0] = o.endborn().getFirst().position(); return true; },
                () -> {
                    EndbornEntity e = o.endborn().getFirst();
                    e.setTarget(p);
                    h.assertTrue(e.getTarget() == null && e.position().distanceTo(stood[0]) < .6 && e.position().distanceTo(p.position()) > Watcher.NEAR - 2, "It stands and looks");
                    return ++at[0] > 80;
                },
                () -> { p.moveTo(stood[0].x + 12, FIELD.getY() + 1, stood[0].z); return true; },
                () -> o.endborn().isEmpty() && Nights.WATCHERS.isEmpty()));
    }

    /** Whoever held the shield up and has nothing left ({@code reborn/Worn}): they come every night for as long as it lasts, and for nobody else first, unless somebody else hits them. */
    @GameTest(template = "rewind_empty", batch = "nights.worn", timeoutTicks = 100)
    public static void theyComeForWhoeverIsWornOut(GameTestHelper h) {
        try (Out o = new Out(h, 2)) {
            ServerPlayer p = o.players.getFirst(), q = o.players.getLast();
            NightsData data = o.past();
            data.tonight = Nights.Tonight.NOTHING;
            h.assertTrue(!Nights.coming(o.world, data, List.of(p, q)), "Not tonight");
            Worn.out(q, Worn.LASTS);
            try {
                h.assertTrue(Nights.coming(o.world, data, List.of(p, q)) && !Nights.coming(o.world, data, List.of(p)), "But they do for whoever is worn out, and whoever is with them");
                Vec3 at = Vec3.atBottomCenterOf(FIELD.above().east(9));
                p.setPos(at.add(-3, 0, 0));
                q.setPos(at.add(-8, 0, 0));
                EndbornEntity e = NightHunt.one(o.world, at, EndbornEntity.Kind.STRIDER);
                o.world.addFreshEntity(e);
                e.setTarget(p);
                NightHunt.weakest(e, List.of(p, q));
                h.assertTrue(e.getTarget() == q, "It is them it goes for, whoever stands nearer: " + e.getTarget());
                e.setLastHurtByMob(p);
                e.setTarget(p);
                NightHunt.weakest(e, List.of(p, q));
                h.assertTrue(e.getTarget() == p, "until somebody else gives it something to think about");
                e.discard();
            } finally { Worn.out(q, 0); }
            h.assertTrue(!Nights.coming(o.world, data, List.of(p, q)), "Rested, they are left alone again");
        }
        h.succeed();
    }

    /** An old power in a monster: the lost ones first, once each; a piece of it for whoever brings it down, and none for the sun. */
    @GameTest(template = "rewind_empty", batch = "nights.light", timeoutTicks = 100)
    public static void fallenLightDropsAPieceAndAPieceFillsAPower(GameTestHelper h) {
        try (Out o = new Out(h, 1)) {
            ServerPlayer p = o.players.getFirst();
            var random = o.world.random;
            List<net.minecraft.resources.ResourceLocation> lost = List.of(ModAbilities.PYROKINESIS_ID, ModAbilities.FLIGHT_ID);
            o.data.woken.clear();
            o.data.woken.add(ModAbilities.PYROKINESIS_ID.toString());
            for (int i = 0; i < 20; i++) h.assertTrue(FallenLight.next(lost, o.data, random).equals(ModAbilities.FLIGHT_ID), "Those that haven't been back come first");
            o.data.woken.add(ModAbilities.FLIGHT_ID.toString());
            for (int i = 0; i < 20; i++) h.assertTrue(lost.contains(FallenLight.next(lost, o.data, random)), "then any that was lost");
            for (int i = 0; i < 300; i++) h.assertTrue(!FallenLight.rarity(random, FallenLight.HARDER - 1).boss(), "No mini-boss for players this new");

            Vec3 at = Vec3.atBottomCenterOf(FIELD.above().east(6));
            Mob mob = FallenLight.wake(o.world, at, List.of(p), ModAbilities.PYROKINESIS_ID);
            h.assertTrue(mob != null && FallenLight.is(mob) && Gift.read(mob).origin() == Gift.Origin.FALLEN && Gift.read(mob).power().equals(ModAbilities.PYROKINESIS_ID), "It carries what it was given");
            h.assertTrue(Gift.read(mob).evil(), "and it means it");
            mob.hurt(o.world.damageSources().playerAttack(p), 1);
            mob.kill();
            h.assertTrue(o.lying(ModItems.FALLEN_LIGHT.get()) == 1, "Brought down by somebody, it leaves a piece: " + o.lying(ModItems.FALLEN_LIGHT.get()));
            Mob other = FallenLight.wake(o.world, at, List.of(p), null);
            other.kill();
            h.assertTrue(o.lying(ModItems.FALLEN_LIGHT.get()) == 1, "Nobody's kill leaves none");

            // The piece: nothing to fill, then a new power to fill, and nothing wasted on a full one.
            ItemStack stack = new ItemStack(ModItems.FALLEN_LIGHT.get(), 3);
            p.setItemInHand(InteractionHand.MAIN_HAND, stack);
            h.assertTrue(Nights.pieces(List.of(p)) == Nights.PIECES && Nights.coming(o.world, o.past(), List.of(p)), "Three between them bring them, whatever night it is");
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            stack.use(o.world, p, InteractionHand.MAIN_HAND);
            h.assertTrue(stack.getCount() == 3, "With no new power awake it is kept");
            // (An earlier test's player may still have the claim to it.)
            com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(o.server).release(NewPowers.AURORA);
            PlayerAbilityService.replaceWithAbility(p, NewPowers.AURORA);
            h.assertTrue(FallenLightItem.reserve(p) == Lodes.LODES, "Aurora's Lodes");
            Lodes.LODES.pool(p).amount = 1;
            stack.use(o.world, p, InteractionHand.MAIN_HAND);
            h.assertTrue(stack.getCount() == 2 && Lodes.LODES.of(p) == Lodes.LODES.capacity(p), "Full at once, for one piece: " + stack.getCount() + ", " + Lodes.LODES.of(p));
            p.getCooldowns().removeCooldown(ModItems.FALLEN_LIGHT.get());
            stack.use(o.world, p, InteractionHand.MAIN_HAND);
            h.assertTrue(stack.getCount() == 2 && !Nights.coming(o.world, o.past(), List.of(p)), "A full one takes nothing; and two don't bring them");
        }
        h.succeed();
    }

    /** Every button of the console's row says what it did, and its switches stop the nights. */
    @GameTest(template = "rewind_empty", batch = "nights.console", timeoutTicks = 200)
    public static void theConsoleHasThemAll(GameTestHelper h) {
        Out o = new Out(h, 1);
        ServerPlayer p = o.players.getFirst();
        o.night(0, Nights.SOONEST);
        o.play(h, 150, () -> NightsAdmin.status(o.server), List.of(
                () -> {
                    h.assertTrue(AdminEvents.describe(o.server, p).stream().anyMatch(e -> e.id().equals(NightsAdmin.ROW) && e.starts().size() == NightsAdmin.STARTS.length), "A row with every button");
                    h.assertTrue(AdminEvents.start(o.server, null, NightsAdmin.ROW, 0).contains("Select"), "Whose");
                    h.assertTrue(AdminEvents.start(o.server, p, NightsAdmin.ROW, 1).contains("goes quiet") && Nights.of(p) != null, "They come");
                    h.assertTrue(AdminEvents.start(o.server, p, NightsAdmin.ROW, 2).contains("waiting") && Tomas.here(), "He comes");
                    h.assertTrue(AdminEvents.start(o.server, p, NightsAdmin.ROW, 3).contains("looking"), "One looks");
                    h.assertTrue(AdminEvents.start(o.server, p, NightsAdmin.ROW, 4).contains(" is at "), "One has an old power");
                    AdminEvents.start(o.server, p, NightsAdmin.ROW, 5);
                    AdminEvents.start(o.server, p, NightsAdmin.ROW, 6);
                    h.assertTrue(p.getInventory().countItem(ModItems.FALLEN_LIGHT.get()) == 1 && p.getInventory().countItem(ModItems.DRIFT_BUTTON.get()) == 1, "The two things");
                    boolean behind = o.data.first >= 0;
                    AdminEvents.start(o.server, null, NightsAdmin.ROW, 7);
                    h.assertTrue(o.data.first >= 0 != behind, "The first visit, to come or behind them");
                    h.assertTrue(NightsAdmin.out() && AdminEvents.cancel(o.server, null, NightsAdmin.ROW).contains("gone"), "and all of it goes");
                    return true;
                },
                () -> !NightsAdmin.out() && o.endborn().isEmpty(),
                () -> {
                    WorldEventSettings.set(WorldEvent.NIGHTS, true, false);
                    try {
                        o.data.first = 1; o.data.tonight = Nights.Tonight.HUNT; o.data.day = Days.today(o.world); o.data.hour = Nights.DUSK;
                        Nights.look(o.world);
                        h.assertTrue(Nights.HUNTS.isEmpty() && NightsAdmin.status(o.server).contains("switched off") && Nights.awake(o.world, p, p.blockPosition()) == null, "Switched off, nobody comes and everybody sleeps");
                    } finally { WorldEventSettings.set(WorldEvent.NIGHTS, true, true); }
                    CanPlayerSleepEvent bed = new CanPlayerSleepEvent(p, p.blockPosition(), null);
                    Nights.sleep(bed);
                    h.assertTrue(bed.getProblem() != null, "On again, tonight's visit keeps them up");
                    Nights.look(o.world);
                    h.assertTrue(Nights.HUNTS.size() == 1, "and they come");
                    return true;
                }));
    }

    /** Some players out in a stone field at night in the new world, and everything put back as it was. */
    private static final class Out implements AutoCloseable {
        final MinecraftServer server;
        final ServerLevel world;
        final NightsData data;
        final List<ServerPlayer> players = new ArrayList<>();
        private final CompoundTag before;
        private final long clock;
        private final GameTestHelper h;
        private final List<ChunkPos> held = new ArrayList<>();
        private boolean closed;
        /** Whether anything has woken in anybody, if a test decides it; put back with the rest. */
        WokenTestSupport woken;
        /** Whether the town's story was off before (these nights are a world's without it). */
        private final boolean off;

        Out(GameTestHelper h, int people) {
            this.h = h;
            server = h.getLevel().getServer();
            world = NewWorld.world(server);
            data = NightsData.get(server);
            before = data.save(new CompoundTag(), server.registryAccess());
            clock = server.overworld().getDayTime();
            off = RebornTestSupport.off(server, true);
            Nights.stopped(null);
            if (people == 0) return;
            while (!clear(world)) FIELD = FIELD.east(512);
            ChunkPos.rangeClosed(new ChunkPos(FIELD), 4).forEach(c -> {
                held.add(c);
                world.getChunkSource().addRegionTicket(TicketType.FORCED, c, 2, c);
                world.getChunk(c.x, c.z);
            });
            for (BlockPos b : BlockPos.betweenClosed(FIELD.offset(-WIDE, 0, -WIDE), FIELD.offset(WIDE, 0, WIDE))) world.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            for (int i = 0; i < people; i++) {
                ServerPlayer p = EndBattleGameTests.player(h, 5);
                NewWorldTestHelp.land(p, FIELD.above());
                if (!world.players().contains(p)) world.addNewPlayer(p);
                p.moveTo(FIELD.getX() + .5 + i, FIELD.getY() + 1, FIELD.getZ() + .5);
                p.getInventory().clearContent();
                players.add(p);
            }
        }
        /** No town reaches any of the field: every world here has its own, and one that reaches only as far as the open door would keep them from it. */
        private static boolean clear(ServerLevel world) {
            var towns = world.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getTag(net.minecraft.tags.StructureTags.VILLAGE).orElseThrow();
            return ChunkPos.rangeClosed(new ChunkPos(FIELD), 4).allMatch(c -> world.structureManager().startsForStructure(c, s -> towns.stream().anyMatch(t -> t.value() == s)).isEmpty());
        }
        /** The {@code n}th night of its own, at {@code hour}. */
        void night(int n, int hour) { server.overworld().setDayTime((60L + n) * Days.DAY + hour); world.setWeatherParameters(20_000, 0, false, false); }
        /** The same, but nobody is due tonight. */
        NightsData past() { data.first = 0; data.day = Days.today(world); data.tonight = Nights.Tonight.NOTHING; return data; }
        /** The first visit is still to come, tonight, and nobody has said anything of it; or the First felt it on the night {@code felt}. */
        void fresh() { fresh(-1); }
        void fresh(long felt) {
            data.first = data.lastHunt = data.warned = -1;
            data.felt = felt;
            data.came.clear();
            data.day = Days.today(world);
            data.tonight = Nights.Tonight.NOTHING;
            data.hour = Nights.LATEST;
        }
        List<EndbornEntity> endborn() { return world.getEntitiesOfClass(EndbornEntity.class, new AABB(FIELD).inflate(90, 30, 90), LivingEntity::isAlive); }
        int lying(Item item) { return world.getEntitiesOfClass(ItemEntity.class, new AABB(FIELD).inflate(90, 30, 90), e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum(); }

        /** Stone all round a room of seven by seven, four high: room enough for one of them, if it could get in. */
        void house(BlockPos in) {
            for (BlockPos b : BlockPos.betweenClosed(in.offset(-4, 0, -4), in.offset(4, 4, 4)))
                if (Math.abs(b.getX() - in.getX()) == 4 || Math.abs(b.getZ() - in.getZ()) == 4 || b.getY() == in.getY() + 4) world.setBlock(b, Blocks.STONE_BRICKS.defaultBlockState(), 3);
        }

        static NightsData load(CompoundTag tag, HolderLookup.Provider r) {
            try {
                var m = NightsData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
                m.setAccessible(true);
                return (NightsData) m.invoke(null, tag, r);
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        }

        /** Each of {@code steps} until it says yes; then all of it is put back. */
        void play(GameTestHelper h, int within, java.util.function.Supplier<String> state, List<BooleanSupplier> steps) {
            int[] at = {0, 0};
            h.onEachTick(() -> {
                if (closed) return;
                try {
                    for (ServerPlayer p : players) if (h.getTick() % 2 == 0 && Dialogue.of(p) != null) Dialogue.advance(p);
                    if (++at[1] > within) throw new net.minecraft.gametest.framework.GameTestAssertException("Step " + at[0] + " never came: " + state.get());
                    if (steps.get(at[0]).getAsBoolean()) at[0]++;
                    if (at[0] == steps.size()) { close(); h.succeed(); }
                } catch (RuntimeException | Error broken) { close(); throw broken; }
            });
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            if (woken != null) woken.close();
            RebornTestSupport.off(server, off);
            Nights.stopped(null);
            for (Entity e : world.getEntitiesOfClass(Entity.class, new AABB(FIELD).inflate(120, 60, 120), e -> !(e instanceof ServerPlayer))) e.discard();
            for (BlockPos b : BlockPos.betweenClosed(FIELD.offset(-5, 1, -5), FIELD.offset(5, 6, 5))) world.removeBlock(b, false);
            held.forEach(c -> world.getChunkSource().removeRegionTicket(TicketType.FORCED, c, 2, c));
            NightsData old = load(before, server.registryAccess());
            data.day = old.day; data.tonight = old.tonight; data.hour = old.hour; data.first = old.first; data.lastHunt = old.lastHunt; data.warned = old.warned; data.felt = old.felt;
            data.came.clear(); data.came.addAll(old.came); data.woken.clear(); data.woken.addAll(old.woken); data.light.clear(); data.light.putAll(old.light);
            server.overworld().setDayTime(clock);
            for (ServerPlayer p : players) { Dialogue.quit(p); NewWorldTestSupport.forget(server, p.getUUID()); }
            if (!players.isEmpty()) EndBattleGameTests.clean(h);
        }
    }
}
