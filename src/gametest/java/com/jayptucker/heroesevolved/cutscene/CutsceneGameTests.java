package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.Reckoning;
import com.jayptucker.heroesevolved.endgame.hole.HoleData;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGameTests;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.wayback.WayBack;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Cutscenes by hand (cutscene/Cutscenes, docs/admin-menu.md): the console shows any of the story's cutscenes to a player,
 * nothing in it happens, and they are always put back where they stood; and each can be switched off for the server.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CutsceneGameTests {
    private CutsceneGameTests() {}

    /** Whether switching a cutscene off is written to the server's settings (not in a test). */
    public static void writes(boolean on) { CutsceneSettings.writes = on; }

    /** A player with armor on and things in their pack, in the server's list, standing in the test's own world. */
    private static FakePlayer watcher(GameTestHelper h, String name) {
        FakePlayer p = FrozenCityGameTests.crosser(h, name, new BlockPos(3, 2, 3), false);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().replaceWithUnlockedPower(com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID));
        p.getInventory().clearContent();
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        p.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        p.getInventory().setItem(5, new ItemStack(Items.BREAD, 12));
        return p;
    }

    /** They are where they stood, with what they had, and nothing of any scene is in the world's saves. */
    private static void untouched(GameTestHelper h, ServerPlayer p, Vec3 home, String what) {
        MinecraftServer server = h.getLevel().getServer();
        h.assertTrue(!Cutscenes.showing(p) && p.level() == h.getLevel() && p.position().distanceTo(home) < .6, what + ": they are back where they stood: " + p.position() + " for " + home);
        h.assertTrue(!p.getData(ModDataAttachments.CUTSCENE_VISIT).pending(), what + ": and need no way home any more");
        h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE) && p.getInventory().getItem(0).is(Items.IRON_SWORD)
                && p.getInventory().countItem(Items.BREAD) == 12 && p.getInventory().countItem(ModItems.ASH.get()) == 0 && p.getInventory().countItem(ModItems.HIRO_SWORD.get()) == 0,
                what + ": with everything they had, and nothing more");
        h.assertTrue(p.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().isPresent(), what + ": and their power");
        h.assertTrue(!HoleData.get(server).open() && HoleData.get(server).held().isEmpty(), what + ": no black hole is open");
        h.assertTrue(NewWorldData.get(server).crossed(p.getUUID()) == null && !NewWorld.crossed(p), what + ": they never crossed");
        h.assertTrue(!WayBack.running() && !PrologueService.running(), what + ": Odessa is free");
        h.assertTrue(!LastCut.watching(p), what + ": they aren't in his death");
        h.assertTrue(!com.jayptucker.heroesevolved.endgame.BladeWounds.on(p) && NewWorldData.get(server).wounded() == null, what + ": nothing is left in them, or was ever saved");
        h.assertTrue(p.getMaxHealth() == 20, what + ": and all ten of their hearts");
    }

    /** Each one's switch, what the console says of it, and the settings row that isn't an event to cancel. */
    @GameTest(template = "rewind_empty", batch = "cutscene_switches", timeoutTicks = 40)
    public static void eachCutsceneHasItsSwitch(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        CutsceneSettings.writes = false;
        try {
            h.assertTrue(!CutsceneSettings.changed() && CutsceneSettings.buttons().size() == Cutscene.values().length, "All on to begin with");
            h.assertTrue(AdminEvents.setting(AdminEvents.CUTSCENES) && !AdminEvents.setting(AdminEvents.SHOW), "The switches are settings; playing one is not");
            for (Cutscene c : Cutscene.values()) {
                String said = AdminEvents.start(server, null, AdminEvents.CUTSCENES, c.ordinal());
                h.assertTrue(!Cutscenes.on(c) && said.contains(c.title) && said.contains(c.off), "Its button switches it off and says what happens instead: " + said);
                h.assertTrue(CutsceneSettings.buttons().get(c.ordinal()).endsWith("off") && CutsceneSettings.describe().contains(c.title), "And the row shows it");
                h.assertTrue(Cutscene.find(c.id) == c, "The command knows it by " + c.id);
            }
            AdminEvents.cancel(server, null, AdminEvents.CUTSCENES);
            h.assertTrue(!CutsceneSettings.changed(), "Reset puts them all on");
        } finally {
            CutsceneSettings.defaults();
            CutsceneSettings.writes = true;
        }
        h.succeed();
    }

    /**
     * Sylar's death from the console, every tick of it: he, Peter and Claire are stand-ins, the sword isn't there, nobody
     * is held, and the End, the real two and the player are as they were.
     */
    @GameTest(template = "rewind_empty", batch = "cutscene_death", timeoutTicks = 200)
    public static void hisDeathIsShownAndNothingOfItHappens(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer p = watcher(h, "cs-death");
        boolean won = EndData.get(server).completed;
        try {
            Vec3 home = p.position();
            String said = AdminEvents.start(server, p, AdminEvents.SHOW, Cutscene.DEATH.ordinal());
            h.assertTrue(Cutscenes.showing(p) && Cutscenes.now(p) == Cutscene.DEATH, "It begins: " + said);
            h.assertTrue(p.level().dimension() == NewWorld.END, "On the new End's island: " + p.level().dimension().location());
            h.assertTrue(p.getData(ModDataAttachments.CUTSCENE_VISIT).pending(), "Their way home is saved before they go");
            h.assertTrue(AdminEvents.start(server, p, AdminEvents.SHOW, 0).contains("cannot start"), "One at a time");
            int ticks = 0;
            boolean peter = false, claire = false, swept = false, wounded = false;
            while (Cutscenes.showing(p) && ticks++ < 4000) {
                Cutscenes.tick(server);
                for (var a : p.serverLevel().getEntitiesOfClass(com.jayptucker.heroesevolved.story.actor.StoryActorEntity.class, p.getBoundingBox().inflate(60))) {
                    peter |= a.role() == com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.PETER_MENDING;
                    claire |= a.role() == com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.CLAIRE_REFUGE;
                }
                swept |= com.jayptucker.heroesevolved.endgame.hole.Inrush.in(p.getUUID());
                wounded |= com.jayptucker.heroesevolved.endgame.BladeWounds.on(p);
                h.assertTrue(!Reckoning.holds(com.jayptucker.heroesevolved.story.companion.CompanionEntity.Role.PETER), "The real Peter isn't in it");
            }
            h.assertTrue(ticks > 600 && ticks < 4000 && peter && claire && swept, "All of it, from the last cut to the hole taking them: " + ticks + " ticks, Peter " + peter + ", Claire " + claire + ", the inrush " + swept);
            h.assertTrue(wounded, "The blade bursts into them");
            untouched(h, p, home, "His death");
            h.assertTrue(EndData.get(server).completed == won, "The End is as won as it was");
            var end = server.getLevel(NewWorld.END);
            h.assertTrue(end.getEntities(com.jayptucker.heroesevolved.registry.ModEntities.SYLAR.get(), e -> !e.isRemoved()).isEmpty(), "Nobody of it is left there");
        } finally {
            Cutscenes.stop(p);
            FrozenCityGameTests.cleanUp(server, p);
        }
        h.succeed();
    }

    /**
     * The portal's pull and the Dragon's words from the console, all of each: a stand-in Dragon on the new End's island,
     * gone when it is over, and no fight, no portal and no way home left of it.
     */
    @GameTest(template = "rewind_empty", batch = "cutscene_plunge", timeoutTicks = 200)
    public static void thePlungeAndTheDragonsWordsAreShownAndNothingOfThemHappens(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer p = watcher(h, "cs-plunge");
        try {
            Vec3 home = p.position();
            for (Cutscene c : new Cutscene[]{Cutscene.PLUNGE, Cutscene.GREETING, Cutscene.CAST_OFF, Cutscene.REVEAL}) {
                String said = AdminEvents.start(server, p, AdminEvents.SHOW, c.ordinal());
                h.assertTrue(said.startsWith("Showing") && Cutscenes.now(p) == c, "It begins: " + said);
                boolean stood = false;
                int ticks = 0;
                while (Cutscenes.showing(p) && ticks++ < 3000) {
                    Cutscenes.tick(server);
                    if (Cutscenes.ticks(p) >= 0) h.assertTrue(p.level().dimension() == (c == Cutscene.PLUNGE ? h.getLevel().dimension() : NewWorld.END), c + " plays where it should");
                    for (var d : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.boss.enderdragon.EnderDragon.class, p.getBoundingBox().inflate(60)))
                        stood |= d.getY() < p.getY() + 6;
                }
                h.assertTrue(ticks > (c == Cutscene.GREETING ? 600 : 200) && ticks < 3000, "All of it: " + ticks + " ticks");
                h.assertTrue(stood == (c != Cutscene.PLUNGE), "The Dragon comes down before them in its own scenes");
                untouched(h, p, home, c.title);
                h.assertTrue(com.jayptucker.heroesevolved.endgame.EndBattle.current() == null && !com.jayptucker.heroesevolved.endportal.Plunge.running(), "No fight, and nobody taken");
                h.assertTrue(EndData.get(server).home(p.getUUID()) == null, "Nor a way home from the End");
            }
            h.assertTrue(server.getLevel(NewWorld.END).getEntities(net.minecraft.world.entity.EntityType.ENDER_DRAGON, d -> !d.isRemoved()).isEmpty(), "Its stand-in is gone");
        } finally {
            Cutscenes.stop(p);
            FrozenCityGameTests.cleanUp(server, p);
        }
        h.succeed();
    }

    /** Every scene after the last cut is shown to a Space-Time owner with the blade's pieces in them; to anyone else, without. */
    @GameTest(template = "rewind_empty", batch = "cutscene_wounds", timeoutTicks = 200)
    public static void aSpaceTimeOwnerIsShownThemWithTheBladesPiecesInThem(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        data.wounded(null, -1);
        FakePlayer p = watcher(h, "cs-wounds");
        try {
            Vec3 home = p.position();
            for (boolean owner : new boolean[]{false, true}) {
                if (owner) p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()
                        .replaceWithUnlockedPower(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID));
                for (Cutscene c : new Cutscene[]{Cutscene.SPACE, Cutscene.FALL, Cutscene.VOLUME}) {
                    h.assertTrue(AdminEvents.start(server, p, AdminEvents.SHOW, c.ordinal()).startsWith("Showing"), "It begins: " + c);
                    h.assertTrue(com.jayptucker.heroesevolved.endgame.BladeWounds.on(p) == owner, c + (owner ? ": in them" : ": not in someone who never held it"));
                    AdminEvents.cancel(server, p, AdminEvents.SHOW);
                    untouched(h, p, home, c + " to " + (owner ? "a Space-Time owner" : "someone else"));
                }
            }
        } finally {
            Cutscenes.stop(p);
            FrozenCityGameTests.cleanUp(server, p);
        }
        h.succeed();
    }

    /** Stopped, or gone from the server in the middle of one, they are always back where they stood. */
    @GameTest(template = "rewind_empty", batch = "cutscene_stop", timeoutTicks = 200)
    public static void stoppedOrLoggedOutTheyAreBackWhereTheyStood(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer p = watcher(h, "cs-stop");
        try {
            Vec3 home = p.position();
            for (Cutscene c : new Cutscene[]{Cutscene.DEATH, Cutscene.UNDONE, Cutscene.SPACE, Cutscene.FALL, Cutscene.VOLUME, Cutscene.THRONE, Cutscene.FELT, Cutscene.PLUNGE, Cutscene.GREETING, Cutscene.CAST_OFF, Cutscene.REVEAL}) for (int in : new int[]{0, 60}) {
                h.assertTrue(AdminEvents.start(server, p, AdminEvents.SHOW, c.ordinal()).startsWith("Showing"), "It begins: " + c);
                // Through the dark (as long as each place takes to load) and that far into it.
                for (int t = 0; in > 0 && t < Cutscenes.DARK_MOST + in + 5 && Cutscenes.ticks(p) < in; t++) Cutscenes.tick(server);
                h.assertTrue(Cutscenes.now(p) == c && (in == 0 || Cutscenes.ticks(p) == in), c + " is playing: " + Cutscenes.status());
                // Clearing the flare meanwhile is no reason to cut short what the console is showing them.
                if (c == Cutscene.SPACE) com.jayptucker.heroesevolved.flare.SolarFlare.clear(server);
                h.assertTrue(!p.hurt(p.damageSources().generic(), 5), "Nothing hurts them in it");
                h.assertTrue(AdminEvents.cancel(server, p, AdminEvents.SHOW).startsWith("Stopped"), "And it stops");
                untouched(h, p, home, c + " stopped after " + in);
            }
            h.assertTrue(Cutscenes.play(p, Cutscenes.ENDING).startsWith("Showing"), "The whole ending begins");
            Cutscenes.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
            h.assertTrue(!Cutscenes.showing(p) && p.level().dimension() == NewWorld.END, "They leave in the middle of it");
            Cutscenes.login(new PlayerEvent.PlayerLoggedInEvent(p));
            untouched(h, p, home, "Back on the server");
        } finally {
            Cutscenes.stop(p);
            FrozenCityGameTests.cleanUp(server, p);
        }
        h.succeed();
    }

    /**
     * The volume's title from the console, all of it: they lie in a crater dug for the showing, which is put back block for
     * block, and nobody has crossed, landed or lost a thing.
     */
    @GameTest(template = "rewind_empty", batch = "cutscene_volume", timeoutTicks = 200)
    public static void theVolumesTitleIsShownAndItsCraterFilledIn(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer p = watcher(h, "cs-volume");
        try {
            Vec3 home = p.position();
            String said = AdminEvents.start(server, p, AdminEvents.SHOW, Cutscene.VOLUME.ordinal());
            h.assertTrue(Cutscenes.now(p) == Cutscene.VOLUME, "It begins: " + said);
            // The land where they will lie, as it was: they are set down in it and the crater dug within one tick.
            java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.HashMap<>();
            for (int t = 0; t < Cutscenes.DARK_MOST + 5 && Cutscenes.ticks(p) < 1; t++) {
                BlockPos spot = com.jayptucker.heroesevolved.newworld.LandingAhead.spot(p.getUUID());
                if (was.isEmpty() && spot != null) land(NewWorld.world(server), BlockPos.containing(NewWorld.ground(NewWorld.world(server), spot)), was);
                Cutscenes.tick(server);
            }
            h.assertTrue(NewWorld.is(p.level()) && !was.isEmpty(), "In the new world: " + p.level().dimension().location());
            h.assertTrue(com.jayptucker.heroesevolved.newworld.Landfall.down(p) && p.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING, "Lying where they struck");
            var world = p.serverLevel();
            long dug = was.entrySet().stream().filter(e -> world.getBlockState(e.getKey()) != e.getValue()).count();
            h.assertTrue(dug > 12, "In a crater: " + dug + " blocks changed");
            h.assertTrue(!p.hurt(p.damageSources().generic(), 5), "Nothing hurts them in it");
            h.assertTrue(AdminEvents.cancel(server, p, AdminEvents.SHOW).startsWith("Stopped"), "And it stops");
            var left = was.entrySet().stream().filter(e -> world.getBlockState(e.getKey()) != e.getValue()).map(e -> e.getKey() + " " + e.getValue() + " is " + world.getBlockState(e.getKey())).toList();
            h.assertTrue(left.isEmpty(), "The ground is as it was, block for block: " + left);
            h.assertTrue(p.getForcedPose() == null, "And they are on their feet");
            untouched(h, p, home, "The volume's title");
        } finally {
            Cutscenes.stop(p);
            FrozenCityGameTests.cleanUp(server, p);
        }
        h.succeed();
    }

    /** Every block round {@code at}. */
    private static void land(net.minecraft.server.level.ServerLevel level, BlockPos at, java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> into) {
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-9, -8, -9), at.offset(9, 14, 9))) into.put(b.immutable(), level.getBlockState(b));
    }

    /** The scenes in Odessa, played through: nobody has travelled, Claire isn't taken, and the city is free after each. */
    @GameTest(template = "rewind_empty", batch = "cutscene_odessa", timeoutTicks = 4000)
    public static void odessasCutscenesAreShownAndNothingOfThemHappens(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] p = new FakePlayer[1];
        Vec3[] home = new Vec3[1];
        boolean[] was = new boolean[2];
        h.runAtTickTime(3998, () -> { if (p[0] != null) { Cutscenes.stop(p[0]); FrozenCityGameTests.cleanUp(server, p[0]); } });
        var steps = h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running() && !PrologueService.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    p[0] = watcher(h, "cs-odessa");
                    home[0] = p[0].position();
                    was[0] = ClaireStory.stolen(server);
                    was[1] = WayBackData.get(server).travelled();
                });
        for (Cutscene c : List.of(Cutscene.WAKE, Cutscene.BUTTERFLY, Cutscene.THEFT, Cutscene.LAST_DAY)) steps
                .thenExecute(() -> {
                    String said = Cutscenes.play(p[0], List.of(c));
                    h.assertTrue(Cutscenes.now(p[0]) == c && TimeIntroService.isCity(p[0].level()), "It begins in Odessa: " + said);
                })
                .thenWaitUntil(() -> h.assertTrue(Cutscenes.ticks(p[0]) > 40 || !Cutscenes.showing(p[0]), "Waiting for " + c + " to play"))
                .thenExecute(() -> h.assertTrue(Cutscenes.showing(p[0]), c + " plays"))
                .thenWaitUntil(() -> h.assertTrue(!Cutscenes.showing(p[0]), "Waiting for " + c + " to end: " + Cutscenes.status()))
                .thenExecute(() -> {
                    untouched(h, p[0], home[0], c.title);
                    h.assertTrue(ClaireStory.stolen(server) == was[0] && WayBackData.get(server).travelled() == was[1], c + ": the world's story is where it was");
                });
        steps.thenExecute(() -> FrozenCityGameTests.cleanUp(server, p[0])).thenSucceed();
    }
}
