package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.story.sylar.SylarDuel;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarStalk;
import com.jayptucker.heroesevolved.story.sylar.SylarStory;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.story.sylar.Unbound;
import com.jayptucker.heroesevolved.story.sylar.UnboundAdmin;
import com.jayptucker.heroesevolved.time.OwnClock;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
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
import net.neoforged.neoforge.common.util.FakePlayer;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * What holds Sylar and what doesn't, photographed in the duel with a second player (Mara) there: shut in a glass cage
 * and stepping out of it, beside her; the ring under whoever built it, and the throw; stopped time closing on him, cracking,
 * and him walking in it while Mara stands still; and an Offense Super stopping him. Run with
 * {@code ./gradlew runClient --init-script tools/sylar-unbound-preview.init.gradle}; shots land in
 * {@code build/sylar-unbound-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SylarUnboundPreview {
    private static final int PHOTOS = 28;
    private static final Vec3 HERE = new Vec3(300.5, -60, 0.5);
    private static boolean started;
    private static int ticks, age, photos, failures;
    /** When he stepped out of the cage. */
    private static int out = -1;
    private static String pending;
    private static ServerPlayer mara;
    private static Vec3 cage;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.sylarunbound"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { fail("step at " + age + ": " + error); error.printStackTrace(); }
        });
    }
    private static void fail(String why) { failures++; PreviewQuiet.report("SYLAR_UNBOUND_PREVIEW FAIL " + why); }

    private static void camera(Minecraft mc, Vec3 at, Vec3 look) {
        // A fixed camera draws the player only in third person (previews.md).
        mc.execute(() -> { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); TempestCamera.fix(at, look); });
    }
    private static void shot(Minecraft mc, String name) { mc.options.hideGui = true; pending = "unbound-" + name + ".png"; }
    private static void screen(Minecraft mc, String name) { mc.options.hideGui = false; pending = "unbound-" + name + ".png"; }

    /** From the side of the line between {@code a} and {@code b}, both in frame. */
    private static void side(Minecraft mc, Vec3 a, Vec3 b, double min, double up) {
        Vec3 d = new Vec3(b.x - a.x, 0, b.z - a.z);
        Vec3 dir = d.length() < 1e-3 ? new Vec3(1, 0, 0) : d.normalize(), sideways = new Vec3(-dir.z, 0, dir.x), mid = a.add(b).scale(.5);
        camera(mc, mid.add(sideways.scale(Math.max(min, d.length() * .75))).add(0, up, 0), mid.add(0, 1.1, 0));
    }
    private static void stand(ServerPlayer p, Vec3 at, Vec3 look) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(look.x - at.x), look.z - at.z));
        // A FakePlayer's connection ignores teleportTo: move it by hand.
        if (p instanceof FakePlayer) { p.moveTo(at.x, at.y, at.z, yaw, 0); p.setYHeadRot(yaw); p.yBodyRot = yaw; }
        else p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, yaw, 0);
        p.setDeltaMovement(Vec3.ZERO);
    }
    /** Puts him at {@code at}, looking at {@code look}, with no move of his own coming. */
    private static SylarEntity him(Vec3 at, Vec3 look) {
        SylarEntity s = SylarDuel.sylar();
        s.setPos(at);
        float yaw = (float) Math.toDegrees(Math.atan2(-(look.x - at.x), look.z - at.z));
        s.setYRot(yaw); s.setYHeadRot(yaw); s.yBodyRot = yaw;
        return s;
    }
    private static Vec3 m() { return SylarDuel.middle(); }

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
            mc.createWorldOpenFlows().createFreshLevel("SylarUnbound-" + System.currentTimeMillis(),
                    new LevelSettings("Sylar unbound preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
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
                // Awakened already, or a granted power plays its awakening right here.
                p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TIME_MANIPULATION_ID));
                PlayerAbilityService.grantAbility(p, ModAbilities.TIME_MANIPULATION_ID);
                PlayerProgressionService.setPowerLevel(p, 12);
                PlayerPowerSyncService.sync(p);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                ServerLevel world = p.getServer().overworld();
                world.setWeatherParameters(24000, 0, false, false);
                world.setDayTime(12_800);
                for (int cx = 12; cx <= 26; cx++) for (int cz = -9; cz <= 9; cz++) world.setChunkForced(cx, cz, true);
                SylarStory.wake(p);
                SylarStory.out(p.getServer());
                SylarVoice.clear();
                stand(p, HERE, HERE.add(0, 0, 5));
                mara = standIn(p, "Mara", HERE.add(4, 0, 0));
                var board = p.getServer().getScoreboard();
                var party = board.getPlayerTeam("preview_party") != null ? board.getPlayerTeam("preview_party") : board.addPlayerTeam("preview_party");
                board.addPlayerToTeam(p.getScoreboardName(), party);
                board.addPlayerToTeam(mara.getScoreboardName(), party);
            });
            return;
        }
        if (age < 170) return;
        if (age == 170) mc.gui.getChat().clearMessages(false);
        script(mc, age - 170);
    }

    private static void script(Minecraft mc, int t) {
        SylarEntity now = SylarDuel.sylar();
        if (cage != null && out < 0 && now != null && now.unbound().outs() > 0) out = t;
        if (out >= 0) switch (t - out) {
            case 2 -> shot(mc, "03-out-a");
            case 6 -> shot(mc, "04-out-b");
            case 10 -> shot(mc, "05-out-c");
            case 15 -> shot(mc, "06-out-d");
            case 21 -> shot(mc, "07-out-e");
            case 27 -> server(mc, p -> side(mc, mara.position(), SylarDuel.sylar().position(), 6, 2));
            case 31 -> shot(mc, "08-beside-mara");
            // Again, from beside him as he comes out of it: his arms.
            case 60 -> server(mc, p -> { stand(p, cage.add(-7, 0, 0), cage); System.out.println("SYLAR_UNBOUND_PREVIEW " + UnboundAdmin.start(p, 0)); SylarEntity s = SylarDuel.sylar(); Vec3 f = s.getForward(); camera(mc, s.position().add(f.x * 3.4 - f.z * 1.6, 1.7, f.z * 3.4 + f.x * 1.6), s.position().add(0, 1.2, 0)); });
            case 62 -> shot(mc, "08b-arms-a");
            case 64 -> shot(mc, "08c-arms-b");
            case 67 -> shot(mc, "08d-arms-c");
            case 73 -> shot(mc, "08e-arms-d");
            default -> {}
        }
        if (t == 210 + Unbound.FLING + 3) shot(mc, "12-thrown-a");
        if (t == 210 + Unbound.FLING + 6) shot(mc, "13-thrown-b");
        if (t == 210 + Unbound.FLING + 11) shot(mc, "14-thrown-c");
        switch (t) {
            case 0 -> server(mc, p -> {
                String said = SylarStalk.duel(p);
                if (!SylarDuel.running()) { fail("the duel did not start: " + said); return; }
                if (!SylarDuel.party().contains(mara)) fail("Mara was not taken along");
                SylarDuel.skipTalk();
                SylarDuel.holdOff(100_000);
            });
            // ---- A glass cage ----
            case 30 -> server(mc, p -> {
                cage = Vec3.atBottomCenterOf(BlockPos.containing(m()));
                stand(p, cage.add(4.5, 0, 0), cage);
                stand(mara, cage.add(-15, 0, 5), cage);
                him(cage, p.position());
                BlockPos feet = BlockPos.containing(cage);
                for (BlockPos at : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 2, 1)))
                    if (at.getX() != feet.getX() || at.getZ() != feet.getZ() || at.getY() == feet.getY() + 2) p.serverLevel().setBlockAndUpdate(at, Blocks.GLASS.defaultBlockState());
                // Built by this player's own hand, as far as he can tell.
                net.neoforged.neoforge.event.EventHooks.onBlockPlace(p, net.neoforged.neoforge.common.util.BlockSnapshot.create(p.level().dimension(), p.level(), feet.east()), net.minecraft.core.Direction.UP);
                camera(mc, cage.add(2.6, 2.2, 5.4), cage.add(.6, 1.2, 0));
            });
            case 38 -> shot(mc, "01-caged");
            case 190 -> {
                if (out < 0) fail("He never stepped out of the cage");
                server(mc, p -> {
                    BlockPos feet = BlockPos.containing(cage);
                    for (BlockPos at : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 2, 1))) p.serverLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
                    UnboundAdmin.letGo();
                    // ---- The throw ----
                    stand(p, cage.add(4, 0, 0), cage);
                    stand(mara, cage.add(-9, 0, 3), cage);
                    him(cage.add(-2, 0, 0), p.position());
                    side(mc, cage.add(-2, 0, 0), p.position(), 5, 2.2);
                });
            }
            case 210 -> server(mc, p -> {
                stand(p, cage.add(4, 0, 0), cage);
                him(cage.add(-2, 0, 0), p.position());
                System.out.println("SYLAR_UNBOUND_PREVIEW " + UnboundAdmin.start(p, 1));
            });
            case 214 -> shot(mc, "09-ring-a");
            case 221 -> shot(mc, "10-ring-b");
            case 226 -> shot(mc, "11-ring-c");
            // ---- Stopped time ----
            case 290 -> server(mc, p -> {
                UnboundAdmin.letGo();
                SylarVoice.clear();
                stand(p, cage.add(7, 0, 0), cage);
                stand(mara, cage.add(1.5, 0, -4), cage);
                him(cage.add(-5, 0, 0), p.position());
                camera(mc, cage.add(0, 2.4, 7.5), cage.add(-.5, 1.1, -1));
            });
            case 300 -> server(mc, p -> TimeStopService.start(p, 5));
            case 312 -> shot(mc, "15-stopped");
            case 300 + OwnClock.CATCH + 2 -> shot(mc, "16-steps-in-a");
            case 300 + OwnClock.CATCH + 6 -> shot(mc, "17-steps-in-b");
            case 300 + OwnClock.CATCH + 14 -> shot(mc, "18-walks-in-it");
            case 300 + OwnClock.CATCH + 26 -> screen(mc, "19-walks-in-it-words");
            case 350 -> server(mc, p -> TimeStopService.stop(p));
            // ---- A Super ----
            case 380 -> server(mc, p -> {
                UnboundAdmin.letGo();
                stand(p, cage.add(4, 0, 0), cage);
                him(cage.add(-1, 0, 0), p.position());
                camera(mc, cage.add(1.5, 2.2, 6.5), cage.add(.5, 1.1, 0));
            });
            case 386 -> server(mc, p -> System.out.println("SYLAR_UNBOUND_PREVIEW " + UnboundAdmin.start(p, 2)));
            case 394 -> shot(mc, "20-super-a");
            case 410 -> shot(mc, "21-super-b");
            case 430 -> shot(mc, "22-super-after");
            // ---- The duel's own words ----
            case 450 -> server(mc, p -> {
                UnboundAdmin.letGo();
                SylarVoice.clear();
                mc.execute(() -> { TempestCamera.fix(null, null); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                stand(p, cage.add(4, 0, 0), cage);
                him(cage, p.position());
            });
            case 460 -> server(mc, p -> System.out.println("SYLAR_UNBOUND_PREVIEW " + UnboundAdmin.start(p, 0)));
            case 465 -> screen(mc, "23-first-person-a");
            case 474 -> screen(mc, "24-first-person-b");
            case 490 -> {
                if (photos < PHOTOS - 1) fail("only " + photos + " photographs");
                System.out.println("SYLAR_UNBOUND_PREVIEW " + photos + " photos, " + failures + " failures");
                PreviewQuiet.quit();
            }
            default -> {}
        }
    }

    /** A second real-looking player, in iron with a sword, who can be hurt (see previews.md, "Previews with two players"). */
    private static ServerPlayer standIn(ServerPlayer you, String name, Vec3 at) {
        ServerPlayer friend = new FakePlayer(you.serverLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource damage) { return false; }
        };
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(friend, 0);
            var connection = friend.connection.getConnection();
            Field channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        friend.moveTo(at.x, at.y, at.z, 180, 0);
        friend.setGameMode(GameType.SURVIVAL);
        friend.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        friend.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        friend.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        friend.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        friend.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        PlayerList list = you.getServer().getPlayerList();
        SylarUnboundPreview.<List<ServerPlayer>>field(list, "players").add(friend);
        SylarUnboundPreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(friend.getUUID(), friend);
        you.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(friend)));
        you.serverLevel().addNewPlayer(friend);
        return friend;
    }

    @SuppressWarnings("unchecked") private static <T> T field(PlayerList list, String name) {
        try { Field f = PlayerList.class.getDeclaredField(name); f.setAccessible(true); return (T) f.get(list); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("SYLAR_UNBOUND_CAPTURE " + pending);
        } catch (Exception ex) { fail("capture " + pending + ": " + ex); }
        pending = null;
    }
}
