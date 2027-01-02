package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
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
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Peter and Claire told to follow a real player through every way of changing worlds (story/companion/CompanionTravel),
 * in a real game: into the Nether from two hundred blocks ahead of them, a death there and the respawn at home, a place
 * they never enter and back out, the End and its credits, and leaving the game in the Nether and loading the world again.
 * After each, both must be beside the player ({@code FOLLOW_PREVIEW ... PASS}), or at home while they can't be.
 * Run with {@code ./gradlew runClient --init-script tools/follow-preview.init.gradle}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FollowPreview {
    /** Home, well away from the bunker the prologue leaves at the world's origin. */
    private static final BlockPos O = new BlockPos(160, -60, 120);
    private static final BlockPos NETHER = new BlockPos(8, 72, 8), END = new BlockPos(0, 70, 40), OUT = new BlockPos(8, 100, 8);
    /** How long a step may take, in client ticks. */
    private static final int LIMIT = 600;

    /** One thing that happens, and what must be true of the server's player after it (checked every half second). */
    private record Step(String name, Runnable begin, int least, Predicate<ServerPlayer> until, String shot) {}

    private static boolean started, busy;
    private static volatile boolean done;
    private static volatile String seen = "";
    private static int ticks, step = -1, age, shotAt = -1;
    private static String pending, world;

    private static final Step[] STEPS = {
            new Step("told to follow", () -> server(p -> {
                CryoChamberService.release(p);
                MinecraftServer s = p.getServer();
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100000, 4, false, false));
                s.overworld().setDayTime(1000);
                p.setRespawnPosition(Level.OVERWORLD, O.east(3), 0, true, false);
                p.teleportTo(s.overworld(), O.getX() + .5, O.getY(), O.getZ() + .5, 180, 10);
                WayBackData.get(s).win();
                PeterHome.reset(s);
                ClaireStory.reset(s);
                PeterHome.summon(p);
                ClaireStory.freeNow(p);
                for (BlockPos at : new BlockPos[] {NETHER, END, OUT})
                    floor(s.getLevel(at == NETHER ? Level.NETHER : at == END ? Level.END : TimeIntroService.DIMENSION), at);
            }), 60, p -> beside(p), null),
            // Two hundred blocks ahead of them one tick, in the Nether the next.
            new Step("the Nether, from 200 blocks ahead", () -> server(p -> {
                p.teleportTo(p.serverLevel(), O.getX() + 200.5, O.getY(), O.getZ() + .5, 180, 10);
                go(p, Level.NETHER, NETHER);
            }), 20, p -> p.level().dimension() == Level.NETHER && beside(p), "01-nether-from-200-blocks"),
            new Step("dead in the Nether: they wait at home", () -> server(p -> p.kill()), 160,
                    p -> !p.isAlive() && waitingAtHome(p), null),
            new Step("respawned at home", () -> Minecraft.getInstance().player.respawn(), 20,
                    p -> p.isAlive() && p.level().dimension() == Level.OVERWORLD && beside(p), "02-after-a-death"),
            new Step("a place they never enter: they wait at home", () -> server(p -> go(p, TimeIntroService.DIMENSION, OUT)), 160,
                    p -> p.level().dimension() == TimeIntroService.DIMENSION && waitingAtHome(p), "03-told-where-they-wait"),
            new Step("into the End from there", () -> server(p -> {
                // The End turns away anyone under its level, or with no power: a creative player goes where they like.
                p.setGameMode(GameType.CREATIVE);
                go(p, Level.END, END);
            }), 20,
                    p -> p.level().dimension() == Level.END && beside(p), "04-the-end"),
            new Step("the End's credits", () -> server(ServerPlayer::showEndCredits), 60, p -> true, null),
            new Step("home after the credits", () -> {
                if (Minecraft.getInstance().screen instanceof WinScreen credits) credits.onClose();
                else PreviewQuiet.report("FOLLOW_PREVIEW FAIL the credits never opened: " + Minecraft.getInstance().screen);
            }, 20, p -> p.level().dimension() == Level.OVERWORLD && beside(p), "05-after-the-credits"),
            new Step("the Nether again", () -> server(p -> go(p, Level.NETHER, NETHER)), 20,
                    p -> p.level().dimension() == Level.NETHER && beside(p), null),
            new Step("left the game there, and loaded it again", FollowPreview::reload, 60,
                    p -> p.level().dimension() == Level.NETHER && beside(p), "06-after-a-restart"),
            new Step("home by command", () -> server(p -> go(p, Level.OVERWORLD, O)), 20,
                    p -> p.level().dimension() == Level.OVERWORLD && beside(p), null)};

    private FollowPreview() {}

    private static boolean on() { return Boolean.getBoolean("heroes.preview.follow"); }

    private static void server(Consumer<ServerPlayer> action) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.getSingleplayerServer() == null) return;
        var id = mc.player.getUUID();
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) return;
            try { action.accept(p); }
            catch (RuntimeException error) { PreviewQuiet.report("FOLLOW_PREVIEW FAIL step " + step + ": " + error); error.printStackTrace(); }
        });
    }

    private static void go(ServerPlayer p, net.minecraft.resources.ResourceKey<Level> to, BlockPos at) {
        p.teleportTo(p.getServer().getLevel(to), at.getX() + .5, at.getY(), at.getZ() + .5, 0, 10);
    }

    /** A lit floor to arrive on, with air over it. */
    private static void floor(ServerLevel level, BlockPos at) {
        level.getChunk(at.getX() >> 4, at.getZ() >> 4);
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-7, -1, -7), at.offset(7, 6, 7)))
            level.setBlock(b, b.getY() == at.getY() - 1 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
    }

    private static boolean beside(ServerPlayer p) {
        CompanionEntity peter = PeterHome.find(p.getServer()), claire = ClaireHome.find(p.getServer());
        return with(peter, p) && with(claire, p) && peter.distanceTo(claire) > .5;
    }

    private static boolean with(CompanionEntity c, ServerPlayer p) {
        return c != null && c.level() == p.level() && c.distanceTo(p) < 6 && c.order() == CompanionEntity.Order.FOLLOW && p.getUUID().equals(c.leader());
    }

    /** At home, still following (with nobody near, their ground there may have unloaded: the world's data says where they are). */
    private static boolean waitingAtHome(ServerPlayer p) {
        MinecraftServer s = p.getServer();
        return PeterHome.status(s).contains("waiting at home for") && ClaireHome.status(s).contains("waiting at home for")
                && PeterHome.status(s).contains("in overworld") && ClaireHome.status(s).contains("in overworld");
    }

    /** Leaves the world as Save and Quit does, and opens it again. */
    private static void reload() {
        var mc = Minecraft.getInstance();
        world = mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString();
        mc.level.disconnect();
        mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
        mc.setScreen(new TitleScreen());
        System.out.println("FOLLOW_PREVIEW left; opening " + world);
        mc.createWorldOpenFlows().openWorld(world, () -> PreviewQuiet.report("FOLLOW_PREVIEW FAIL the world didn't open again"));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on() || busy) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Follow-" + System.currentTimeMillis(),
                    new LevelSettings("Follow preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        // Loading a world with its own dimensions asks first: go on.
        if (world != null && mc.level == null && mc.screen != null)
            for (var child : mc.screen.children())
                if (child instanceof AbstractWidget w && (w.getMessage().getString().contains("Proceed") || w.getMessage().getString().contains("I know what")))
                    w.onClick(w.getX() + 1, w.getY() + 1);
        if (mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (step < 0 && (mc.player == null || ++age < 110)) return;
        mc.getToasts().clear();
        if (shotAt > 0) { if (--shotAt == 6) frame(); else if (shotAt == 0) { pending = "follow-" + STEPS[step].shot() + ".png"; next(); } return; }
        if (step < 0) { next(); return; }
        age++;
        Step now = STEPS[step];
        if (age <= now.least() || age % 10 != 0) return;
        if (done) {
            PreviewQuiet.report("FOLLOW_PREVIEW PASS " + now.name() + " (" + age + " ticks): " + seen);
            if (now.shot() != null) shotAt = 40;
            else next();
            return;
        }
        if (age > LIMIT) { PreviewQuiet.report("FOLLOW_PREVIEW FAIL " + now.name() + ": " + seen); next(); return; }
        int asked = step;
        server(p -> {
            boolean yes = now.until().test(p);
            seen = "Peter " + PeterHome.status(p.getServer()) + " | Claire " + ClaireHome.status(p.getServer());
            if (yes && asked == step) done = true;
        });
    }

    private static void next() {
        TempestCamera.fix(null, null);
        step++;
        age = 0;
        done = false;
        seen = "";
        shotAt = -1;
        if (step >= STEPS.length) { busy = true; PreviewQuiet.quit(); return; }
        System.out.println("FOLLOW_PREVIEW step " + STEPS[step].name());
        STEPS[step].begin().run();
    }

    /** From the side, with the player and whoever is beside them in frame. */
    private static void frame() {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.options.hideGui = false;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        Vec3 at = mc.player.position();
        TempestCamera.fix(at.add(-4.5, 2.4, 4.5), at.add(0, .9, 0));
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("FOLLOW_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("FOLLOW_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
