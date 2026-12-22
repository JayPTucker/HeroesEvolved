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
            boolean peter = false, claire = false, swept = false;
            while (Cutscenes.showing(p) && ticks++ < 4000) {
                Cutscenes.tick(server);
                for (var a : p.serverLevel().getEntitiesOfClass(com.jayptucker.heroesevolved.story.actor.StoryActorEntity.class, p.getBoundingBox().inflate(60))) {
                    peter |= a.role() == com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.PETER_BANDAGED;
                    claire |= a.role() == com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.CLAIRE;
                }
                swept |= com.jayptucker.heroesevolved.endgame.hole.Inrush.in(p.getUUID());
                h.assertTrue(!Reckoning.holds(com.jayptucker.heroesevolved.story.companion.CompanionEntity.Role.PETER), "The real Peter isn't in it");
            }
            h.assertTrue(ticks > 600 && ticks < 4000 && peter && claire && swept, "All of it, from the last cut to the hole taking them: " + ticks + " ticks, Peter " + peter + ", Claire " + claire + ", the inrush " + swept);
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

    /** Stopped, or gone from the server in the middle of one, they are always back where they stood. */
    @GameTest(template = "rewind_empty", batch = "cutscene_stop", timeoutTicks = 200)
    public static void stoppedOrLoggedOutTheyAreBackWhereTheyStood(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer p = watcher(h, "cs-stop");
        try {
            Vec3 home = p.position();
            for (Cutscene c : new Cutscene[]{Cutscene.DEATH, Cutscene.SPACE, Cutscene.FALL}) for (int in : new int[]{0, 40}) {
                h.assertTrue(AdminEvents.start(server, p, AdminEvents.SHOW, c.ordinal()).startsWith("Showing"), "It begins: " + c);
                // Through the dark (as long as each needs) and that far into it.
                for (int t = 0; in > 0 && t < Cutscenes.DARK_MOST + in + 5 && Cutscenes.ticks(p) < in; t++) Cutscenes.tick(server);
                h.assertTrue(Cutscenes.now(p) == c && (in == 0 || Cutscenes.ticks(p) == in), c + " is playing: " + Cutscenes.status());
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
        for (Cutscene c : List.of(Cutscene.BUTTERFLY, Cutscene.THEFT, Cutscene.LAST_DAY)) steps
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
