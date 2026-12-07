package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.story.sylar.SylarDuel;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarSightings;
import com.jayptucker.heroesevolved.story.sylar.SylarStalk;
import com.jayptucker.heroesevolved.story.sylar.SylarStory;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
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
 * Sylar the stalker, photographed from the side with a second player (Mara, in iron armour with a sword) in the world:
 * every kind of sighting (the watcher, the animal, the calling card, whispers, a friend's face, the haunting, stopped
 * time, the flyover, the held creeper) and the duel on open ground (the talk, the ring, a telegraphed move, phase two's
 * hovering and copies, a knockdown, and his yielding). Run with
 * {@code ./gradlew runClient --init-script tools/sylar-stalk-preview.init.gradle}; shots land in
 * {@code build/sylar-stalk-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SylarStalkPreview {
    private static final int PHOTOS = 24;
    /** Where it happens: a flat world, well away from spawn. */
    private static final Vec3 HERE = new Vec3(300.5, -60, 0.5);
    private static boolean started;
    private static int ticks, age, photos, failures;
    private static String pending;
    private static ServerPlayer mara;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.sylarstalk"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { fail("step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void fail(String why) { failures++; PreviewQuiet.report("SYLAR_STALK_PREVIEW FAIL " + why); }

    private static void camera(Minecraft mc, Vec3 at, Vec3 look) {
        // A fixed camera draws the player only in third person (previews.md).
        mc.execute(() -> { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); TempestCamera.fix(at, look); });
    }

    /** Over the player's shoulder, him beyond: the player near in frame, facing us, and him small behind them. */
    private static void over(Minecraft mc, ServerPlayer p, Vec3 him, double back, double side, double up) {
        Vec3 away = flat(p.position().subtract(him));
        Vec3 sideways = new Vec3(-away.z, 0, away.x);
        camera(mc, p.position().add(away.scale(back)).add(sideways.scale(side)).add(0, up, 0), him.add(0, 1.3, 0));
    }

    /** Puts the first {@code item} in their hotbar in their hand. */
    private static void hold(ServerPlayer p, net.minecraft.world.item.Item item) {
        for (int i = 0; i < 9; i++) if (p.getInventory().getItem(i).is(item)) {
            p.getInventory().selected = i;
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(i));
            return;
        }
        fail("no " + item + " in the hotbar");
    }

    private static void free(Minecraft mc, CameraType type) {
        mc.execute(() -> TempestCamera.fix(null, null));
        mc.options.setCameraType(type);
    }

    private static void shot(Minecraft mc, String name, boolean gui) { mc.options.hideGui = !gui; pending = "stalk-" + name + ".png"; }

    /** From the side of the line between {@code a} and {@code b}: both in frame, the camera at least {@code min} off it. */
    private static void side(Minecraft mc, Vec3 a, Vec3 b, double min, double up) {
        Vec3 d = new Vec3(b.x - a.x, 0, b.z - a.z);
        double length = d.length();
        Vec3 dir = length < 1e-3 ? new Vec3(1, 0, 0) : d.scale(1 / length);
        Vec3 sideways = new Vec3(-dir.z, 0, dir.x);
        Vec3 mid = a.add(b).scale(.5);
        camera(mc, mid.add(sideways.scale(Math.max(min, length * .75))).add(0, up, 0), mid.add(0, 1.1, 0));
    }

    /** Turns {@code p} to face away from (or toward) {@code at}. */
    private static void face(ServerPlayer p, Vec3 at, boolean away) {
        Vec3 d = away ? p.position().subtract(at) : at.subtract(p.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), yaw, 0);
    }

    private static void stand(ServerPlayer p, Vec3 at, float yaw) {
        // A FakePlayer's connection ignores teleportTo: move it by hand.
        if (p instanceof FakePlayer) p.moveTo(at.x, at.y, at.z, yaw, 0);
        else p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, yaw, 0);
        p.setDeltaMovement(Vec3.ZERO);
    }

    /** Starts {@code kind} for {@code p} and turns them away from him, so they don't catch him before the camera does. */
    private static void sighting(ServerPlayer p, SylarStalk.Kind kind) {
        String said = SylarStalk.show(p, kind);
        System.out.println("SYLAR_STALK_PREVIEW " + kind.key() + ": " + said);
        if (kind != SylarStalk.Kind.CARD && !SylarSightings.running()) { fail(kind.key() + " did not start: " + said); return; }
        SylarEntity him = SylarSightings.actor();
        if (him != null && kind != SylarStalk.Kind.WHISPER && kind != SylarStalk.Kind.STOPPED) face(p, him.position(), true);
    }

    /** Frames the running sighting from the side; {@code false} if none is running. */
    private static void frame(Minecraft mc, ServerPlayer p, double min, double up) {
        SylarEntity him = SylarSightings.actor();
        if (him == null) { fail("no sighting to frame at " + age); return; }
        side(mc, p.position(), him.position(), min, up);
    }

    private static Vec3 flat(Vec3 v) { Vec3 f = new Vec3(v.x, 0, v.z); return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize(); }

    private static void callOff(ServerPlayer p) { SylarStalk.cancel(p.getServer()); }

    /** What this client sees of Mara's body: flat while she is down, on her feet once he yields. */
    private static void flatSeen(Minecraft mc, boolean down) {
        if (mara == null || mc.level == null) return;
        var seen = mc.level.getEntity(mara.getId());
        boolean flat = seen != null && seen.getPose() == net.minecraft.world.entity.Pose.SLEEPING;
        if (flat != down) fail("Mara is seen " + (flat ? "lying down" : "standing") + " here while the server has her " + (down ? "down" : "up"));
    }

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
            rules.getRule(GameRules.RULE_DOFIRETICK).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("SylarStalk-" + System.currentTimeMillis(),
                    new LevelSettings("Sylar stalk preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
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
                // Awakened already: a granted power otherwise plays its awakening (Pyrokinesis rings the ground with
                // fire, Quake carves a crater) right where the sightings are shot (EveryPowerDrill does the same).
                p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                        p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.PYROKINESIS_ID));
                PlayerAbilityService.grantAbility(p, ModAbilities.PYROKINESIS_ID);
                PlayerProgressionService.setPowerLevel(p, 12);
                PlayerPowerSyncService.sync(p);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                ServerLevel world = p.getServer().overworld();
                world.setWeatherParameters(24000, 0, false, false);
                world.setDayTime(12_400);
                for (int cx = 16; cx <= 21; cx++) for (int cz = -3; cz <= 3; cz++) world.setChunkForced(cx, cz, true);
                SylarStory.wake(p);
                SylarStory.out(p.getServer());
                // The wake-up's own lines would hold the sightings' lines back in his queue.
                com.jayptucker.heroesevolved.story.sylar.SylarVoice.clear();
                stand(p, HERE, 0);
                // A few stones on the floor and a bow in hand, for the whispers and the haunting to work with.
                p.getInventory().add(new ItemStack(Items.BOW));
                mara = standIn(p, "Mara", HERE.add(70, 0, 0));
                // On one team, coloured as a new hero team is: when he wears her face, her name shows in that colour.
                var board = p.getServer().getScoreboard();
                var party = board.getPlayerTeam("preview_party") != null ? board.getPlayerTeam("preview_party") : board.addPlayerTeam("preview_party");
                board.addPlayerToTeam(p.getScoreboardName(), party);
                board.addPlayerToTeam(mara.getScoreboardName(), party);
                party.setColor(com.jayptucker.heroesevolved.team.HeroTeams.COLORS.getFirst());
            });
            return;
        }
        if (age < 170) return;
        if (age == 170) mc.gui.getChat().clearMessages(false);
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 170);
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            // ---- Act one: the watcher, far off at dusk ----
            case 0 -> server(mc, p -> sighting(p, SylarStalk.Kind.WATCHER));
            case 30 -> server(mc, p -> { SylarEntity him = SylarSightings.actor(); if (him == null) fail("watcher gone"); else over(mc, p, him.position(), 3.2, 1.4, 1.1); });
            case 40 -> shot(mc, "01-watcher-wide", false);
            case 44 -> server(mc, p -> {
                SylarEntity him = SylarSightings.actor();
                if (him == null) { fail("watcher gone"); return; }
                Vec3 toYou = flat(p.position().subtract(him.position()));
                Vec3 sideways = new Vec3(-toYou.z, 0, toYou.x);
                camera(mc, him.getEyePosition().add(sideways.scale(3.2)).add(toYou.scale(1.4)).add(0, .2, 0), him.getEyePosition().add(0, -.25, 0));
            });
            case 54 -> shot(mc, "02-watcher-close", false);
            case 60 -> server(mc, SylarStalkPreview::callOff);
            // ---- The animal ----
            case 80 -> server(mc, p -> { p.getServer().overworld().setDayTime(6000); sighting(p, SylarStalk.Kind.ANIMAL); });
            case 120 -> server(mc, p -> frame(mc, p, 8, 2.5));
            case 130 -> shot(mc, "03-animal", false);
            case 140 -> server(mc, SylarStalkPreview::callOff);
            // ---- The calling card, in their pocket ----
            case 160 -> { free(mc, CameraType.FIRST_PERSON); server(mc, p -> sighting(p, SylarStalk.Kind.CARD)); }
            case 166 -> server(mc, p -> hold(p, Items.CLOCK));
            case 210 -> shot(mc, "04-calling-card", true);
            // ---- Act two: whispers, then him behind you ----
            case 222 -> server(mc, p -> { hold(p, Items.BOW); sighting(p, SylarStalk.Kind.WHISPER); });
            case 262 -> server(mc, p -> frame(mc, p, 7, 2.2));
            case 272 -> shot(mc, "05-whisper-behind", false);
            case 280 -> free(mc, CameraType.FIRST_PERSON);
            case 350 -> shot(mc, "06-whispers-in-chat", true);
            case 360 -> server(mc, SylarStalkPreview::callOff);
            // ---- A friend's face (the real Mara is far off) ----
            case 380 -> server(mc, p -> sighting(p, SylarStalk.Kind.FRIEND));
            case 430 -> server(mc, p -> { SylarEntity him = SylarSightings.actor(); if (him == null) fail("friend gone"); else over(mc, p, him.position(), 3.2, -1.4, 1.1); });
            case 440 -> shot(mc, "07-friend-face", false);
            case 446 -> free(mc, CameraType.FIRST_PERSON);
            case 452 -> server(mc, p -> { SylarEntity him = SylarSightings.actor(); if (him != null) face(p, him.position(), false); });
            case 462 -> shot(mc, "08-friend-in-chat", true);
            case 470 -> server(mc, SylarStalkPreview::callOff);
            // ---- The haunting: by a bed, a chest, a door, things on the floor ----
            case 490 -> server(mc, p -> {
                ServerLevel w = p.serverLevel();
                BlockPos base = BlockPos.containing(HERE);
                w.setBlockAndUpdate(base.offset(3, 0, 2), Blocks.CHEST.defaultBlockState());
                w.setBlockAndUpdate(base.offset(-3, 0, 2), Blocks.OAK_DOOR.defaultBlockState());
                w.setBlockAndUpdate(base.offset(-3, 1, 2), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
                w.setBlockAndUpdate(base.offset(0, 0, 4), Blocks.RED_BED.defaultBlockState());
                p.setRespawnPosition(w.dimension(), base.offset(0, 0, 4), 0, true, false);
                for (int i = 0; i < 4; i++) {
                    ItemEntity item = new ItemEntity(w, HERE.x - 1 + i * .7, HERE.y + .2, HERE.z + 1.5, new ItemStack(i % 2 == 0 ? Items.APPLE : Items.TORCH));
                    item.setPickUpDelay(32767);
                    w.addFreshEntity(item);
                }
                stand(p, HERE, 0);
                sighting(p, SylarStalk.Kind.HAUNTING);
            });
            case 548 -> server(mc, p -> camera(mc, HERE.add(6.5, 2.4, -3.5), HERE.add(0, .8, 2)));
            case 556 -> shot(mc, "09-haunting-room", false);
            case 562 -> server(mc, p -> frame(mc, p, 9, 3));
            case 572 -> shot(mc, "10-haunting-him", false);
            case 680 -> server(mc, p -> camera(mc, HERE.add(6.5, 2.4, -3.5), HERE.add(0, .8, 2)));
            case 686 -> shot(mc, "11-haunting-second", false);
            case 700 -> server(mc, p -> {
                callOff(p);
                BlockPos base = BlockPos.containing(HERE);
                for (BlockPos at : BlockPos.betweenClosed(base.offset(-4, 0, -1), base.offset(4, 1, 5)))
                    p.serverLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
                for (ItemEntity item : p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(12))) item.discard();
            });
            // ---- Act three: stopped time ----
            case 720 -> server(mc, p -> sighting(p, SylarStalk.Kind.STOPPED));
            case 770 -> server(mc, p -> frame(mc, p, 7, 2));
            case 780 -> shot(mc, "12-stopped-time", false);
            case 830 -> server(mc, SylarStalkPreview::callOff);
            // ---- The flyover, at dusk ----
            case 850 -> server(mc, p -> { p.getServer().overworld().setDayTime(12_600); sighting(p, SylarStalk.Kind.FLYOVER); });
            case 960 -> server(mc, p -> {
                SylarEntity him = SylarSightings.actor();
                if (him == null) { fail("flyover gone"); return; }
                Vec3 away = flat(p.position().subtract(him.position()));
                camera(mc, p.position().add(away.scale(5)).add(new Vec3(-away.z, 0, away.x).scale(4)).add(0, 1.2, 0), him.position().add(p.position()).scale(.5).add(0, 3, 0));
            });
            case 970 -> shot(mc, "13-flyover", false);
            case 980 -> server(mc, SylarStalkPreview::callOff);
            // ---- The held creeper ----
            case 1000 -> server(mc, p -> { p.getServer().overworld().setDayTime(6000); sighting(p, SylarStalk.Kind.CREEPER); });
            case 1040 -> server(mc, p -> frame(mc, p, 8, 2.5));
            case 1050 -> shot(mc, "14-creeper-held", false);
            case 1080 -> shot(mc, "15-creeper-fuse", false);
            case 1090 -> server(mc, SylarStalkPreview::callOff);
            // ---- The duel: Mara comes along ----
            case 1110 -> server(mc, p -> {
                stand(mara, p.position().add(3, 0, 1), 0);
                String said = SylarStalk.duel(p);
                System.out.println("SYLAR_STALK_PREVIEW duel: " + said);
                if (!SylarDuel.running()) fail("the duel did not start: " + said);
                else if (!SylarDuel.party().contains(mara)) fail("Mara was not taken along");
                // Folded along with them; her connection ignores the fold, so she is set down by hand.
                else stand(mara, p.position().add(2.5, 0, 0), p.getYRot()); // beside them, as close to him
            });
            case 1140 -> server(mc, p -> duelSide(mc, p, 10, 3));
            case 1150 -> shot(mc, "16-duel-talk", true);
            case 1160 -> server(mc, p -> {
                SylarDuel.skipTalk();
                Vec3 m = SylarDuel.middle();
                if (m != null) camera(mc, m.add(0, 30, -34), m);
            });
            case 1175 -> shot(mc, "17-duel-ring", false);
            case 1185 -> server(mc, p -> duelSide(mc, p, 11, 3));
            case 1215 -> shot(mc, "18-duel-move-a", false);
            case 1245 -> shot(mc, "19-duel-move-b", false);
            case 1260 -> server(mc, p -> SylarDuel.woundTo(.74F));
            case 1300 -> server(mc, p -> duelSide(mc, p, 14, 4));
            case 1310 -> shot(mc, "20-phase-two-copies", false);
            case 1340 -> shot(mc, "21-phase-two-later", false);
            case 1350 -> server(mc, p -> {
                if (mara == null) return;
                mara.invulnerableTime = 0;
                mara.hurt(mara.damageSources().generic(), 1000);
                if (!SylarDuel.down(mara) || !mara.isAlive()) fail("Mara was not knocked down: alive " + mara.isAlive());
                SylarEntity him = SylarDuel.sylar();
                if (him != null) side(mc, mara.position(), him.position(), 6, 2);
            });
            // Mara is a stand-in with no player tick of her own: her body's pose is checked for her.
            case 1352, 1356, 1384, 1388 -> server(mc, p -> { if (mara != null) com.jayptucker.heroesevolved.motion.LaidFlat.check(mara); });
            case 1360 -> flatSeen(mc, true);
            case 1362 -> shot(mc, "22-knocked-down", false);
            case 1380 -> server(mc, p -> { SylarDuel.woundTo(SylarDuel.END_AT); duelSide(mc, p, 10, 2.5); });
            case 1390 -> flatSeen(mc, false);
            case 1392 -> shot(mc, "23-yields", true);
            case 1420 -> shot(mc, "24-folding-away", false);
            case 1480 -> {
                System.out.println("SYLAR_STALK_PREVIEW_RESULT " + (photos >= PHOTOS && failures == 0 ? "PASS" : "FAIL") + ": " + photos
                        + " photos, " + failures + " failures");
                if (photos < PHOTOS) PreviewQuiet.report("SYLAR_STALK_PREVIEW FAIL only " + photos + " photos");
                PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    /** The duel from the side: the player, the friend and him. */
    private static void duelSide(Minecraft mc, ServerPlayer p, double min, double up) {
        SylarEntity him = SylarDuel.sylar();
        if (him == null) { fail("no duel to frame at " + age); return; }
        side(mc, p.position(), him.position(), min, up);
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
        SylarStalkPreview.<List<ServerPlayer>>field(list, "players").add(friend);
        SylarStalkPreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(friend.getUUID(), friend);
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
            System.out.println("SYLAR_STALK_CAPTURE " + pending);
        } catch (Exception ex) { fail("capture " + pending + ": " + ex); }
        pending = null;
    }
}
