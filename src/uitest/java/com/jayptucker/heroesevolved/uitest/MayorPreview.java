package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.ClientMayors;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.village.HeroStatue;
import com.jayptucker.heroesevolved.village.Mayors;
import com.jayptucker.heroesevolved.village.Statues;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The village mayor and the golden statues (Trello #269, #273), photographed: the mayor's sash front and back, the
 * villager sending the hero to them while they glow, the thanks in the dialogue box, the unveiling (cloth on, lifting,
 * gone), the statue from the side and its plaque, and every power's statue in a row and one by one. Run with
 * {@code ./gradlew runClient --init-script tools/mayor-preview.init.gradle}; shots land in
 * {@code build/mayor-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MayorPreview {
    private static final List<String> POWERS = Statues.powers();
    private static final int PHOTOS = 12 + POWERS.size();
    private static final int GALLERY_X = 870, GALLERY_Z = 12, SPACING = 3;
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;
    private static boolean failed;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.mayor"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { fail("step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void fail(String why) {
        failed = true;
        PreviewQuiet.report("MAYOR_PREVIEW FAIL " + why);
    }

    private static void check(boolean ok, String what) {
        System.out.println("MAYOR_PREVIEW " + (ok ? "PASS " : "FAIL ") + what);
        if (!ok) fail(what);
    }

    private static void camera(Minecraft mc, Vec3 at, Vec3 look) { mc.execute(() -> TempestCamera.fix(at, look)); }

    private static void shot(String name) { pending = "mayor-" + name + ".png"; }

    private static void move(ServerPlayer p, Vec3 at, float yaw, float pitch) {
        p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static void hold(ServerLevel level, int x, int z) {
        for (int cx = (x - 48) >> 4; cx <= (x + 48) >> 4; cx++)
            for (int cz = (z - 48) >> 4; cz <= (z + 48) >> 4; cz++) level.setChunkForced(cx, cz, true);
    }

    /** A village square round {@code x, z}: cobbles, a bell on a post and five villagers. */
    private static BlockPos village(ServerLevel level, int x, int z) {
        hold(level, x, z);
        for (int dx = -11; dx <= 11; dx++) for (int dz = -11; dz <= 11; dz++)
            level.setBlockAndUpdate(new BlockPos(x + dx, -61, z + dz),
                    ((Math.abs(dx) + Math.abs(dz)) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(x, -60, z), Blocks.COBBLESTONE_WALL.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(x, -59, z), Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 2 / 5;
            var v = EntityType.VILLAGER.create(level);
            v.moveTo(x + 0.5 + Math.cos(a) * 3, -60, z + 0.5 + Math.sin(a) * 3, i * 70F, 0);
            v.setVillagerData(v.getVillagerData().setProfession(i == 0 ? net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN
                    : net.minecraft.world.entity.npc.VillagerProfession.FARMER).setLevel(i == 0 ? 3 : 1));
            // With -Pmca, one of MCA's people. Rooted to the spot (not NoAI, which would make them actors nobody appoints),
            // so nobody wanders between the camera and the mayor.
            com.jayptucker.heroesevolved.village.Villagers.enter(level, v).addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, -1, 9, false, false));
        }
        return new BlockPos(x, -59, z);
    }

    private static VillageMemory.Village here(ServerPlayer p) { return VillageMemory.near(p.serverLevel(), new BlockPos(700, -59, 0)); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Mayor-" + System.currentTimeMillis(),
                    new LevelSettings("Mayor preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                p.getAbilities().invulnerable = true; p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                ServerLevel level = p.serverLevel();
                level.setDayTime(6_000);
                level.setWeatherParameters(24000, 0, false, false);
                move(p, new Vec3(700.5, -50, -20.5), 0, 20);
                hold(level, GALLERY_X + 30, GALLERY_Z);
            });
            return;
        }
        if (age < 160) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 160);
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            // ---- The mayor and their sash ----
            case 0 -> server(mc, p -> {
                mc.options.hideGui = true;
                ServerLevel level = p.serverLevel();
                BlockPos bell = village(level, 700, 0);
                VillageMemory.of(level, bell);
                System.out.println("MAYOR_PREVIEW " + Mayors.appointNear(level, bell));
                Villager mayor = Mayors.mayor(level, here(p));
                check(mayor != null, "a mayor is chosen");
                if (mayor == null) return;
                mayor.setNoAi(true);
                mayor.moveTo(703.5, -60, -3.5, 180, 0);
                mayor.setYHeadRot(180);
                mayor.yBodyRot = 180;
                move(p, new Vec3(696.5, -60, -9.5), 0, 0);
                camera(mc, new Vec3(703.5, -58.3, -6.6), new Vec3(703.5, -58.7, -3.5));
            });
            case 30 -> {
                var mayor = mc.level.getEntitiesOfClass(Villager.class, new AABB(703, -61, -5, 705, -57, -2)).stream().findFirst().orElse(null);
                check(mayor != null && ClientMayors.is(mayor), "the client knows who wears the sash");
                shot("01-sash-front");
            }
            // Bystanders step out of the back view (rooted where they were made, one stands in its line).
            case 31 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                Villager mayor = Mayors.mayor(level, here(p));
                for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(698, -61, -6, 707, -57, 2)))
                    if (v != mayor) v.teleportTo(v.getX() + 7, v.getY(), v.getZ() - 4);
            });
            case 32 -> camera(mc, new Vec3(701.3, -58.2, -0.9), new Vec3(703.5, -58.7, -3.5));
            case 50 -> shot("02-sash-back");
            // ---- Saved twice: a villager sends the hero to the mayor, who glows ----
            case 52 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                p.getAbilities().flying = false; p.onUpdateAbilities();
                move(p, new Vec3(699.5, -60, -7.5), -30, 10);
                BlockPos bell = new BlockPos(700, -59, 0);
                VillageMemory.record(level, bell, "the wildfire", VillageMemory.Outcome.SAVED, p, List.of(p), 5, 5);
                VillageMemory.record(level, bell, "a great meteor", VillageMemory.Outcome.SAVED, p, List.of(p), 5, 5);
                var v = here(p);
                check(Statues.of(v, p.getUUID()) != null && !Statues.of(v, p.getUUID()).raised(), "the second save casts a statue for the mayor to unveil");
                check(Mayors.owed(v, p.getUUID()) != null, "the mayor owes the hero their thanks");
                camera(mc, new Vec3(693.5, -56.5, -14.5), new Vec3(702, -59.2, -2.5));
                mc.options.hideGui = false;
            });
            case 80 -> shot("03-see-the-mayor");
            // ---- Face to face: the dialogue box ----
            case 82 -> server(mc, p -> move(p, new Vec3(703.5, -60, -5.1), 0, 8));
            case 84 -> camera(mc, new Vec3(701.6, -58.1, -8.6), new Vec3(703.5, -58.6, -3.5));
            case 110 -> server(mc, p -> check(Dialogue.of(p) != null, "within two blocks the mayor's talk opens"));
            case 112 -> shot("04-dialogue");
            // ---- The unveiling ----
            case 114 -> server(mc, p -> {
                Dialogue.advance(p);
                Dialogue.advance(p);
                var s = Statues.of(here(p), p.getUUID());
                check(s != null && s.raised(), "the mayor unveils the statue in the talk");
                if (s == null || !s.raised()) return;
                Vec3 foot = Vec3.atBottomCenterOf(s.foot());
                Vec3 out = Vec3.atBottomCenterOf(s.foot().relative(front(s), 1)).subtract(foot);
                camera(mc, foot.add(out.scale(7.5)).add(0, 1.7, 0).add(rightOf(out).scale(3.2)), foot.add(out.scale(2.2)).add(0, 0.9, 0));
            });
            case 116 -> mc.options.hideGui = true;
            case 120 -> shot("05-unveil-cloth");
            case 140 -> shot("06-unveil-lifting");
            case 175 -> shot("07-unveiled");
            case 177 -> server(mc, p -> {
                if (Dialogue.of(p) != null && Dialogue.of(p).asking()) Dialogue.choose(p, 0);
                Dialogue.finish(p);
                move(p, new Vec3(690.5, -60, -12.5), 0, 0);   // the next save's thanks wait until they come back
                var s = Statues.of(here(p), p.getUUID());
                if (s == null || !s.raised()) return;
                Vec3 foot = Vec3.atBottomCenterOf(s.foot());
                Vec3 out = Vec3.atBottomCenterOf(s.foot().relative(front(s), 1)).subtract(foot);
                camera(mc, foot.add(rightOf(out).scale(5.2)).add(0, 2.5, 0).add(out.scale(2.6)), foot.add(0, 2.4, 0));
            });
            case 195 -> shot("08-statue-side");
            case 197 -> server(mc, p -> {
                var s = Statues.of(here(p), p.getUUID());
                if (s == null || !s.raised()) return;
                Vec3 plaque = Vec3.atBottomCenterOf(s.foot().relative(front(s), 2));
                Vec3 out = Vec3.atBottomCenterOf(s.foot().relative(front(s), 1)).subtract(Vec3.atBottomCenterOf(s.foot()));
                camera(mc, plaque.add(out.scale(2.4)).add(rightOf(out).scale(0.6)).add(0, 1.0, 0), plaque.add(0, 0.6, 0));
            });
            case 212 -> shot("09-plaque");
            // ---- Every power's statue ----
            case 214 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                BlockPos bell = new BlockPos(GALLERY_X + 30, -59, GALLERY_Z + 12);
                level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
                var v = VillageMemory.rememberApart(level, bell);
                for (int i = 0; i < POWERS.size(); i++) {
                    String power = "heroesevolved:" + POWERS.get(i);
                    Statues.place(level, v, UUID.nameUUIDFromBytes(power.getBytes()), POWERS.get(i), power,
                            new BlockPos(GALLERY_X + i * SPACING, -60, GALLERY_Z), Direction.NORTH);
                }
                move(p, new Vec3(GALLERY_X + 30, -50, GALLERY_Z - 30), 0, 20);
                check(level.getEntitiesOfClass(HeroStatue.class, new AABB(bell).inflate(80)).size() == POWERS.size(), "every power's statue stands");
            });
            case 216 -> camera(mc, gallery(0).add(0, 2.8, -11.5), gallery(0).add(0, 1.8, 0));
            case 240 -> shot("10-gallery-1");
            case 242 -> camera(mc, gallery(1).add(0, 2.8, -11.5), gallery(1).add(0, 1.8, 0));
            case 255 -> shot("11-gallery-2");
            case 257 -> camera(mc, gallery(2).add(0, 2.8, -11.5), gallery(2).add(0, 1.8, 0));
            case 270 -> shot("12-gallery-3");
            default -> {
                int k = t - 272;
                if (k >= 0 && k < POWERS.size() * 6) {
                    int i = k / 6;
                    Vec3 foot = new Vec3(GALLERY_X + i * SPACING + .5, -60, GALLERY_Z + .5);
                    if (k % 6 == 0) camera(mc, foot.add(2.2, 3.1, -4.6), foot.add(0, 2.4, 0));
                    if (k % 6 == 4) shot(String.format("%02d-pose-%s", 13 + i, POWERS.get(i)));
                } else if (k == POWERS.size() * 6 + 4) {
                    boolean pass = photos >= PHOTOS && !failed;
                    System.out.println("MAYOR_PREVIEW_RESULT " + (pass ? "PASS" : "FAIL") + ": " + photos + " photos");
                    if (photos < PHOTOS) PreviewQuiet.report("MAYOR_PREVIEW FAIL only " + photos + " photos");
                    PreviewQuiet.quit();
                }
            }
        }
    }

    /** The middle of the {@code k}th seven statues of the row. */
    private static Vec3 gallery(int k) { return new Vec3(GALLERY_X + (7 * k + 3) * SPACING + .5, -60, GALLERY_Z + .5); }

    private static Direction front(Statues.Statue s) { return s.front(); }

    private static Vec3 rightOf(Vec3 out) { return new Vec3(-out.z, 0, out.x); }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("MAYOR_CAPTURE " + pending);
        } catch (Exception ex) { fail("capture " + pending + ": " + ex); }
        pending = null;
    }
}
