package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.gifted.Beheading;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The one finisher, photographed (gifted/Beheading): a Rare renegade with Regeneration worn down, its neck's cut line
 * from the side and close, then the beheading frame by frame by the piece's own age (the server slowed to 4 ticks a
 * second): the blade's arc, the cut, the head thrown and rolling, the body falling. A second take at dusk from behind
 * the swinger. Run with {@code tools/behead-preview.init.gradle}; shots go to {@code build/behead-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class BeheadPreview {
    private static final int STAGE = 150;
    private static final float[] AGES = {1, 2.2F, 4, 7, 12, 20, 32, 46};
    private static boolean started;
    private static int startup, age, clock, waited, frame = -1;
    private static String pending, take;
    private static Vec3 anchor = Vec3.ZERO;
    private static final List<Mob> ACTORS = new ArrayList<>();
    private static Mob lead;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.behead"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("behead", () -> action.accept(server.getPlayerList().getPlayer(id))));
    }

    private static ServerLevel world(ServerPlayer p) { return p.getServer().overworld(); }

    private static void log(String what) { System.out.println("BEHEAD_PREVIEW " + what); }

    private static void shot(String name) { pending = "behead-" + name + ".png"; }

    private static void stage(ServerPlayer p) {
        ServerLevel world = world(p);
        for (int cx = (STAGE - 32) >> 4; cx <= (STAGE + 32) >> 4; cx++)
            for (int cz = (STAGE - 32) >> 4; cz <= (STAGE + 32) >> 4; cz++) world.setChunkForced(cx, cz, true);
        anchor = new Vec3(STAGE + .5, -60, STAGE + .5);
        p.teleportTo(world, anchor.x, anchor.y, anchor.z, 0, 0);
        log("staged in " + p.level().dimension().location() + " at " + p.blockPosition() + " on " + world.getBlockState(p.blockPosition().below()));
    }

    /** A worn-down Mythic renegade with Regeneration 3 blocks north of the swinger, with a husk behind it, and the swinger armed. */
    private static void scene(ServerPlayer p, long time) {
        ACTORS.forEach(m -> { Renegades.cancel(m); if (GiftedMobs.isGifted(m)) GiftedMobs.cleanse(m); m.discard(); });
        ACTORS.clear();
        ServerLevel world = world(p);
        world.setDayTime(time);
        p.setGameMode(GameType.CREATIVE);
        p.removeAllEffects();
        p.teleportTo(world, anchor.x, anchor.y, anchor.z, 180, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        lead = EntityType.VINDICATOR.create(world);
        lead.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        lead.setNoAi(true);
        lead.moveTo(anchor.x, anchor.y, anchor.z - 2.2, 0, 0);
        lead.setYHeadRot(0);
        lead.yBodyRot = 0;
        world.addFreshEntity(lead);
        // Rare: no followers answer its phase change (a Mythic's shot the camera's player dead in the first run).
        GiftedMobs.bestow(lead, ModAbilities.REGENERATION_ID, Rarity.RARE, true, Gift.Origin.RENEGADE, BlockPos.containing(anchor), "Bram the Cooper");
        Renegades.disarm(lead);
        lead.setHealth(lead.getMaxHealth() * .25F);
        ACTORS.add(lead);
        Husk husk = EntityType.HUSK.create(world);
        husk.setNoAi(true);
        husk.moveTo(anchor.x + 3, anchor.y, anchor.z - 5, 200, 0);
        world.addFreshEntity(husk);
        ACTORS.add(husk);
        GiftedMob g = GiftedMobs.of(lead);
        PreviewQuiet.check("BEHEAD_PREVIEW", g != null && Beheading.open(g), "the worn-down renegade's neck is open");
    }

    /** A still camera {@code dx, dy, dz} from the anchor, looking at {@code lx, ly, lz} from it (queued behind the scene). */
    private static void side(double dx, double dy, double dz, double lx, double ly, double lz) {
        Minecraft mc = Minecraft.getInstance();
        mc.getSingleplayerServer().execute(() -> {
            Vec3 at = anchor.add(dx, dy, dz), target = anchor.add(lx, ly, lz);
            mc.execute(() -> TempestCamera.fix(at, target));
        });
    }

    private static void behead(Minecraft mc, String name) {
        server(mc, p -> {
            p.getServer().tickRateManager().setTickRate(4);
            GiftedMob g = GiftedMobs.of(lead);
            if (g == null) { PreviewQuiet.report("BEHEAD_PREVIEW FAIL: no renegade to behead"); return; }
            Beheading.behead(g, p);
            PreviewQuiet.check("BEHEAD_PREVIEW", lead.isDeadOrDying() && lead.getHealth() == 0, "the beheading killed it (health " + lead.getHealth() + ")");
        });
        take = name;
        frame = 0;
        waited = 0;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.fov().set(70);
            mc.options.renderDistance().set(8);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Behead-" + System.currentTimeMillis(),
                    new LevelSettings("Behead preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip); return; }
        if (age == 110) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
            server(mc, p -> { CryoChamberService.release(p); stage(p); });
            return;
        }
        if (age < 170) return;
        // The script's clock stands still while a beheading is captured frame by frame.
        if (frame >= 0) {
            if (++waited > 600) { PreviewQuiet.report("BEHEAD_PREVIEW FAIL: " + take + " got " + frame + " of " + AGES.length + " frames"); frame = -1; }
            return;
        }
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, clock++);
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            // ---- Take one, noon, from the side: the cut line, then the beheading frame by frame ----
            case 0 -> server(mc, p -> scene(p, 6000));
            case 4 -> side(3.4, 1.9, -1.0, 0, 1.45, -2.2);
            case 30 -> shot("1-open-side");
            case 32 -> side(1.3, 1.65, -1.5, 0, 1.5, -2.2);
            case 50 -> shot("1-open-close");
            case 52 -> side(4.2, 1.8, -0.4, 0, 1.2, -2.2);
            case 70 -> behead(mc, "2-side");
            // ---- Take two, dusk, from behind and above the swinger: what the player sees ----
            case 80 -> server(mc, p -> { p.getServer().tickRateManager().setTickRate(20); scene(p, 12600); });
            case 84 -> side(0.9, 2.3, 2.6, 0, 1.4, -2.2);
            case 110 -> shot("3-dusk-open");
            case 112 -> behead(mc, "4-behind");
            case 122 -> server(mc, p -> {
                p.getServer().tickRateManager().setTickRate(20);
                ACTORS.forEach(Mob::discard);
                log("done");
            });
            case 130 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        // A beheading is captured by its piece's own age (the server runs slow meanwhile), not by client ticks.
        if (frame >= 0 && pending == null) {
            for (var a : SetPieceClient.running(Piece.GIFT_BEHEAD)) {
                float now = a.age(e.getPartialTick().getGameTimeDeltaPartialTick(false));
                if (frame < AGES.length && now >= AGES[frame]) {
                    shot(take + "-" + (frame + 1) + String.format("-age%.1f", now));
                    frame++;
                }
            }
            if (frame >= AGES.length) { frame = -1; take = null; }
        }
        if (pending == null) return;
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            log("capture " + pending);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}
