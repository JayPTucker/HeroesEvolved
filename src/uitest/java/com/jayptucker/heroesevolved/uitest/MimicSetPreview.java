package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gui.screen.MemoryWheelScreen;
import com.jayptucker.heroesevolved.gui.screen.PowersScreen;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.mimicry.MimicSets;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ClientMimicMemory;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

import java.nio.file.*;
import java.util.function.Consumer;

/**
 * An empath's copied sets on the Build page ({@code mimicry/MimicSets}): the arrows on their own tree, a copied
 * Pyrokinesis at Set Level 1 (one point, no class, its higher Echoes locked) and at Set Level 15 (a class, skills and
 * its Super), the Loadout page for each, and the memory wheel offering a pick and a recall. Every step runs through the
 * real server code. Run with {@code tools/mimicry-sets-preview.init.gradle}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MimicSetPreview {
    private static final ResourceLocation PYRO = ModAbilities.PYROKINESIS_ID;
    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.mimicsets"); }

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("sets", () -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID()))));
    }

    private static Villager villager(ServerPlayer p, double x, double z, ResourceLocation gift) {
        Villager v = EntityType.VILLAGER.create(p.getServer().overworld());
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setPersistenceRequired();
        v.moveTo(x + .5, -60, z + .5, 180, 0);
        p.getServer().overworld().addFreshEntity(v);
        GiftedVillagers.give(v, gift);
        return v;
    }

    /** The Build page turned to the copied Pyrokinesis (own tree first, then each carried set). */
    private static void showPyro(Minecraft mc) {
        var slots = ClientMimicMemory.get().slots();
        int at = -1;
        for (int i = 0; i < slots.size(); i++) if (slots.get(i).power().equals(PYRO.getPath())) at = i;
        PreviewQuiet.check("SETS", at >= 0, "the copied Pyrokinesis reached the client");
        PowersScreen screen = new PowersScreen().page(com.jayptucker.heroesevolved.gui.screen.HeroScreen.Tab.BUILD);
        mc.setScreen(screen);
        screen.step(at + 1);
    }

    /** Learns what the set's points allow: its class first, then the cheapest skills whose parents it has. */
    private static void learn(ServerPlayer p) {
        var offense = SkillCatalog.styles("pyrokinesis").stream().filter(n -> n.role().equals("offense")).findFirst().orElseThrow();
        PreviewQuiet.check("SETS", SkillTreeService.purchase(p, "pyrokinesis", offense.id()), "the set chose its own class");
        boolean bought = true;
        while (bought && MimicSets.available(p, PYRO) > 0) {
            bought = false;
            for (var node : SkillCatalog.nodes("pyrokinesis").stream()
                    .filter(n -> !n.capstone() && !n.innate() && !n.style())
                    .sorted(java.util.Comparator.comparingInt(SkillCatalog.Node::tier).thenComparingInt(SkillCatalog.Node::cost)).toList())
                if (!MimicSets.build(p, PYRO).learned().contains(node.id()) && SkillTreeService.purchase(p, "pyrokinesis", node.id())) {
                    bought = true;
                    break;
                }
        }
        System.out.println("SETS learned " + MimicSets.build(p, PYRO).learned() + " points left " + MimicSets.available(p, PYRO));
        PreviewQuiet.check("SETS", MimicSets.available(p, PYRO) == 0 || MimicSets.build(p, PYRO).learned().size() > 3, "the set spent its points");
        SkillTreeService.sync(p);
        MimicryService.sync(p);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.hideGui = false;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("MimicSets-" + System.currentTimeMillis(),
                    new LevelSettings("Mimicry sets preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        switch (++worldTicks) {
            case 190 -> onServer(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
            // A Level 15 empath carrying a copied Cryokinesis (Set Level 6) and Pyrokinesis (Set Level 1, channeled).
            case 200 -> onServer(mc, p -> {
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                p.serverLevel().setDayTime(6000);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.MIMICRY_ID).unlock(ModAbilities.MIMICRY_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY,
                        p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.MIMICRY_ID));
                PlayerProgressionService.setPowerLevel(p, 15);
                var world = p.getServer().overworld();
                world.setChunkForced(1500 >> 4, 0, true);
                p.teleportTo(world, 1500.5, -60, .5, 0, 10);
                p.removeAllEffects();
                // Geokinesis was carried to Set Level 8, then let go: from Level 15 the wheel can recall it.
                MimicryService.remember(p, ModAbilities.PHASING_ID, 5);
                MimicSets.setLevel(p, ModAbilities.PHASING_ID, 8);
                MimicryService.forgetSlot(p, 0);
                MimicryService.remember(p, ModAbilities.CRYOKINESIS_ID, 5);
                MimicSets.setLevel(p, ModAbilities.CRYOKINESIS_ID, 6);
                MimicryService.remember(p, PYRO, 1);
                MimicSets.reset(p, PYRO);
                SkillTreeService.sync(p);
                MimicryService.sync(p);
                System.out.println("SETS staged " + MimicryService.memory(p).slots() + " current " + MimicryService.memory(p).current()
                        + " levels " + MimicSets.view(p).keySet());
                PreviewQuiet.check("SETS", PYRO.equals(MimicryService.memory(p).current()) && MimicSets.level(p, PYRO) == 1,
                        "Pyrokinesis channeled at Set Level 1");
            });
            // The Build page on the empath's own tree: the arrows are in its title strip.
            case 220 -> mc.setScreen(new PowersScreen().page(com.jayptucker.heroesevolved.gui.screen.HeroScreen.Tab.BUILD));
            case 230 -> pending = "s1-build-own.png";
            // The copied Pyrokinesis at Set Level 1: one point, no class yet.
            case 236 -> showPyro(mc);
            case 246 -> pending = "s2-set-level1.png";
            // The Loadout page at Set Level 1: the higher Echoes locked until the set grows.
            case 250 -> { if (mc.screen instanceof PowersScreen s) s.page(com.jayptucker.heroesevolved.gui.screen.HeroScreen.Tab.LOADOUT); }
            case 258 -> pending = "s3-loadout-level1.png";
            // The same set at Set Level 15, with its class and skills learned.
            case 262 -> { mc.setScreen(null); onServer(mc, p -> { MimicSets.setLevel(p, PYRO, 15); learn(p); }); }
            case 280 -> showPyro(mc);
            case 290 -> pending = "s4-set-level15.png";
            case 294 -> { if (mc.screen instanceof PowersScreen s) s.page(com.jayptucker.heroesevolved.gui.screen.HeroScreen.Tab.LOADOUT); }
            case 302 -> pending = "s5-loadout-level15.png";
            // The wheel at Level 15: a gifted villager 14 blocks off to pick, and the let-go Geokinesis to recall.
            case 306 -> {
                mc.setScreen(null);
                onServer(mc, p -> { villager(p, 1500, 14, ModAbilities.FLIGHT_ID); });
            }
            case 312 -> onServer(mc, p -> {
                MimicryService.sync(p);
                var others = MimicryService.others(p);
                System.out.println("SETS others " + others);
                PreviewQuiet.check("SETS", others.stream().anyMatch(o -> !o.recall()) && others.stream().anyMatch(o -> o.recall()),
                        "the wheel offers a pick and a recall");
            });
            case 320 -> {
                var wheel = new MemoryWheelScreen();
                int others = ClientMimicMemory.get().others().size();
                try {
                    var field = MemoryWheelScreen.class.getDeclaredField("places");
                    field.setAccessible(true);
                    wheel.pin(((java.util.List<?>) field.get(wheel)).size() - others);
                } catch (ReflectiveOperationException ex) { throw new RuntimeException(ex); }
                mc.setScreen(wheel);
            }
            case 328 -> pending = "s6-wheel-pick.png";
            case 332 -> {
                var wheel = new MemoryWheelScreen();
                try {
                    var field = MemoryWheelScreen.class.getDeclaredField("places");
                    field.setAccessible(true);
                    wheel.pin(((java.util.List<?>) field.get(wheel)).size() - 1);
                } catch (ReflectiveOperationException ex) { throw new RuntimeException(ex); }
                mc.setScreen(wheel);
            }
            case 340 -> pending = "s7-wheel-recall.png";
            case 346 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null || !on()) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("SETS_CAPTURE " + pending);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}
