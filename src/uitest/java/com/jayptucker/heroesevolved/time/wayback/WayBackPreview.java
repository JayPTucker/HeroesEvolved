package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.time.intro.IntroBlast;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.admin.AdminService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.gui.screen.AdminScreen;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry;
import com.jayptucker.heroesevolved.time.intro.FractureCity;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.vibe.VibeVisions;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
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
import net.neoforged.neoforge.common.util.FakePlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Plays the way back as a player would and photographs it: the owner of Space-Time, Hiro's sword in hand, presses
 * Freeze; an ally is warned with the seam behind her, another crouches to stay; the owner folds to the two who come; they
 * stand in the held Last Day; powers rest; the owner holds Freeze and they come home together. Then the console's row,
 * its Vibe vision button, and the vision itself: the viber, the Space-Time owner and one more facing Sylar.
 * {@code -PwayBackOnly=sword} plays only Sylar's sword, his guard and the butterfly effect (two minutes, not ten), and
 * {@code -PwayBackOnly=throw} only him throwing Claire through buildings, {@code -PwayBackOnly=second} only the Stolen Second.
 * Flag {@code heroes.preview.timetrip}; shots in {@code build/way-back-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class WayBackPreview {
    private static final String TAG = "WAY_BACK_PREVIEW";
    private static final int LIMIT = 20 * 60 * 10;
    private static final Vec3 HOME = new Vec3(210.5, -60, 0.5);

    private static boolean started, staged, asked;
    private static int ticks, worldTicks, step, stepAt = -1, shotAt = -1, photos, waitFrom = -1;
    private static final int STEP_LIMIT = 20 * 40;
    private static String shot, pending;
    private static boolean failed;
    private static final Map<String, ServerPlayer> FAKES = new java.util.LinkedHashMap<>();

    private record Step(BooleanSupplier ready, int delay, Consumer<Minecraft> act, String shot) {}
    private static final BooleanSupplier NEXT = () -> true;
    private static Step at(BooleanSupplier ready, int delay, String shot) { return new Step(ready, delay, null, shot); }
    private static Step act(BooleanSupplier ready, int delay, Consumer<Minecraft> act, String shot) { return new Step(ready, delay, act, shot); }

    private static boolean on() { return Boolean.getBoolean("heroes.preview.timetrip"); }

    private static void check(boolean ok, String what) {
        if (!ok) failed = true;
        PreviewQuiet.check(TAG, ok, what);
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        UUID id = mc.player.getUUID();
        server.execute(() -> PreviewQuiet.guard(TAG, () -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) action.accept(p);
        }));
    }

    private static Consumer<Minecraft> onServer(Consumer<ServerPlayer> action) { return mc -> server(mc, action); }

    private static Consumer<Minecraft> camera(Vec3 at, Vec3 look) {
        return mc -> { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); mc.options.hideGui = true; TempestCamera.fix(at, look); };
    }

    private static Consumer<Minecraft> plain(CameraType type, boolean hud) {
        return mc -> { TempestCamera.fix(null, null); mc.options.setCameraType(type); mc.options.hideGui = !hud; };
    }

    private static String where(ServerPlayer p) {
        return p.getName().getString() + " in " + p.level().dimension().location().getPath() + " at "
                + String.format("%.1f %.1f %.1f", p.getX(), p.getY(), p.getZ());
    }

    /** Another player, as ContainmentPreview makes one: listed, announced, on an embedded channel. */
    private static ServerPlayer stranger(ServerPlayer host, String name, Vec3 at, float yaw) {
        var fake = new FakePlayer(host.serverLevel(), new GameProfile(UUID.randomUUID(), name));
        try {
            var channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            var connection = fake.connection.getConnection();
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            var list = host.getServer().getPlayerList();
            var players = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            var byId = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
            players.setAccessible(true);
            byId.setAccessible(true);
            @SuppressWarnings("unchecked") var listed = (List<ServerPlayer>) players.get(list);
            @SuppressWarnings("unchecked") var ids = (Map<UUID, ServerPlayer>) byId.get(list);
            listed.add(fake);
            ids.put(fake.getUUID(), fake);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        fake.moveTo(at.x, at.y, at.z, yaw, 0);
        fake.setYHeadRot(yaw);
        fake.setYBodyRot(yaw);
        host.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(fake)));
        host.serverLevel().addNewPlayer(fake);
        // Nothing ticks a fake player, so it never lands: stand it on the ground, or the rig plants no pose on its feet
        // (a kneel stays standing, BodyRig.standing).
        fake.setOnGround(true);
        fake.setGameMode(GameType.SURVIVAL);
        return fake;
    }

    private static void power(ServerPlayer p, ResourceLocation id) {
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(id));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(id).unlock(id));
        PlayerProgressionService.setPowerLevel(p, 15);
        PlayerPowerSyncService.sync(p);
    }

    private static void stage(ServerPlayer p) {
        CryoChamberService.release(p);
        p.removeAllEffects();
        var world = p.getServer().overworld();
        for (int cx = 192 >> 4; cx <= 240 >> 4; cx++)
            for (int cz = -2; cz <= 1; cz++) world.setChunkForced(cx, cz, true);
        world.setDayTime(6000);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
        // (The chapter's title has its own photographs: cutscene/ChapterTitlePreview.)
        com.jayptucker.heroesevolved.cutscene.ChapterTitles.mark(p, com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter.THREE);
        power(p, ModAbilities.TIME_MANIPULATION_ID);
        WayBack.seen(p);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
        p.teleportTo(world, HOME.x, HOME.y, HOME.z, 0, 4);
        PlayerEnergyService.restore(p, 999);
        var board = world.getScoreboard();
        var team = board.addPlayerTeam("heroes");
        board.addPlayerToTeam(p.getScoreboardName(), team);
        FAKES.put("Claire", stranger(p, "Claire", HOME.add(2.6, 0, 3.2), 200));
        FAKES.put("Matt", stranger(p, "Matt", HOME.add(-2.6, 0, 3.2), 160));
        FAKES.put("Mohinder", stranger(p, "Mohinder", HOME.add(0, 0, 5.5), 180));
        for (var fake : FAKES.values()) board.addPlayerToTeam(fake.getScoreboardName(), team);
        System.out.println(TAG + " staged " + where(p) + " on " + world.getBlockState(p.blockPosition().below()));
        staged = true;
    }

    private static boolean stage(WayBack.Stage stage) { return WayBack.stage() == stage; }

    /**
     * Clicks the console's button with this text. The console builds only the buttons in view, so a button scrolled off
     * is not there at all: scroll the detail panel up, then down, a notch at a time until it is.
     */
    private static void click(Minecraft mc, String text) {
        if (mc.screen instanceof AdminScreen screen) for (int notch = 0; notch <= 60; notch++) {
            for (var child : screen.children())
                if (child instanceof Button button && button.getMessage().getString().contains(text) && button.active) {
                    screen.mouseClicked(button.getX() + button.getWidth() / 2D, button.getY() + button.getHeight() / 2D, 0);
                    System.out.println(TAG + " clicked " + text);
                    return;
                }
            screen.mouseScrolled(screen.width * 0.75, screen.height * 0.6, 0, notch < 20 ? 1 : -1);
        }
        check(false, "a console button reading \"" + text + "\"");
    }

    private static ServerPlayer fake(String name) { return FAKES.get(name); }

    /** The key Between Seconds sits on (Shift with it is Freeze); a player's layout decides which. */
    private static int freezeKey(ServerPlayer p) {
        for (int key = 1; key <= 8; key++) {
            var action = com.jayptucker.heroesevolved.skills.Loadout.onKey(p, ModAbilities.TIME_MANIPULATION_ID, key);
            if (action != null && action.definition().id().getPath().equals("time_slow")) return key;
        }
        check(false, "a key holding Between Seconds");
        return 1;
    }

    private static int waited;

    /** What would stop the sword pulling now, or null: every check {@link WayBack#freeze} makes, named. */
    private static String blocker() {
        var mc = mc();
        var server = mc.getSingleplayerServer();
        ServerPlayer p = server == null || mc.player == null ? null : server.getPlayerList().getPlayer(mc.player.getUUID());
        if (p == null) return "no player";
        String why = !com.jayptucker.heroesevolved.time.SpaceTimeService.awakened(p) ? "not awakened to Space-Time"
                : !WayBack.holdsSword(p) ? "no sword in hand"
                : !p.onGround() ? "not on the ground"
                : p.hurtTime > 0 ? "just hurt"
                : PrologueService.isMember(p) ? "in the Last Day"
                : PrologueService.isWaiting(p) ? "waiting for the Last Day"
                : CryoChamberService.isInside(p) ? "in a stasis pod"
                : com.jayptucker.heroesevolved.intro.PowerIntroService.isActive(p) ? "power still awakening"
                : !com.jayptucker.heroesevolved.events.Afk.here(p) ? "away from the keys"
                : !com.jayptucker.heroesevolved.story.QuietMoment.now(p) ? "not a quiet moment (other)"
                : TimeIntroService.sceneRunning() ? "the awakening vision holds the city"
                : PrologueService.running() ? "the Last Day is running"
                : WayBackVision.staging() ? "the vision holds the city"
                : !WayBack.cityFree(server) ? "the city isn't free (other)"
                : com.jayptucker.heroesevolved.story.bunker.BunkerService.isAwakening(p) ? "still waking in the bunker"
                : !com.jayptucker.heroesevolved.time.intro.TimeGather.fetchable(p) ? "can't be fetched (other)"
                : null;
        if (why != null && waited++ % 20 == 0) System.out.println(TAG + " waiting to press Freeze: " + why);
        if (why != null && waited > 600) {
            PreviewQuiet.report(TAG + " FAIL the sword could never pull: " + why);
            PreviewQuiet.quit();
        }
        return why;
    }
    private static Vec3 sylar() { return VisionGeometry.sylar(); }

    /** Where the fighting Sylar stands now (the server's entity, read for a camera), or the film's place for him. */
    private static Vec3 sylarAt() {
        var s = FrozenCityFight.sylar();
        return s == null ? sylar() : s.position();
    }

    /** Along the avenue from Sylar toward where the party lands, and across it (the vision stands its figures this way). */
    private static Vec3 toward() {
        Vec3 way = VisionGeometry.swordArrival().subtract(sylar()).multiply(1, 0, 1);
        return way.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : way.normalize();
    }
    private static Vec3 across() { return new Vec3(-toward().z, 0, toward().x); }

    /**
     * Where the {@code i}th of the party stands once they have walked up from the corner to watch: on the avenue's east
     * sidewalk beside the breach, five along the kerb (where they used to land).
     */
    private static Vec3 beside(int i) {
        Vec3 entry = VisionGeometry.finale().entry();
        return new Vec3(9.6 - (i / 5 % 3) * 1.2, com.jayptucker.heroesevolved.time.intro.city.CityGrid.STREET_Y, entry.z + 2.6 + (i % 5) * 1.25);
    }

    /** From the road south of the breach, up the avenue: the party on the kerb, Peter and Sylar, and the dust beyond. */
    private static Consumer<Minecraft> upTheAvenue() {
        Vec3 land = beside(1);
        return camera(new Vec3(2.2, land.y + 2.6, land.z + 7.5), new Vec3(7.0, land.y + 2.4, sylar().z - 3));
    }

    /**
     * The holder in profile, so the kneel's long stance (one leg forward, one back) shows. It goes by the body's own
     * facing, not by where Sylar stands (the holder kneels wherever they caught it), and of the spots on either side it
     * takes the one out of any block whose view of the holder passes farthest from everyone else: the first try stood
     * behind the earlier visit's double of the owner, who filled the frame.
     */
    private static void besideTheHolder(Minecraft mc) {
        Vec3 me = mc.player.position(), aim = me.add(0, 0.7, 0);
        double yaw = Math.toRadians(mc.player.yBodyRot);
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), mainSide = new Vec3(-ahead.z, 0, ahead.x);
        Vec3 best = null;
        double clearest = -1;
        for (double away : new double[] {-3.4, 3.4, -2.6, 2.6}) {
            Vec3 spot = me.add(mainSide.scale(away)).add(ahead.scale(0.5)).add(0, 1.0, 0);
            if (!mc.level.getBlockState(net.minecraft.core.BlockPos.containing(spot)).getCollisionShape(mc.level,
                    net.minecraft.core.BlockPos.containing(spot)).isEmpty()) continue;
            double clear = 99;
            for (var other : mc.level.entitiesForRendering()) {
                if (other == mc.player || !(other instanceof net.minecraft.world.entity.LivingEntity)) continue;
                Vec3 at = other.position().add(0, 0.9, 0), line = aim.subtract(spot);
                double k = Math.clamp(at.subtract(spot).dot(line) / line.lengthSqr(), 0, 1);
                clear = Math.min(clear, at.distanceTo(spot.add(line.scale(k))));
            }
            if (clear > clearest + 0.3) { clearest = clear; best = spot; }
        }
        if (best == null) best = me.add(mainSide.scale(-3.4)).add(0, 1.0, 0);
        camera(best, aim).accept(mc);
    }
    /** A spot on the avenue: {@code along} blocks from Sylar toward the party, {@code side} across, {@code up} above the street. */
    private static Vec3 avenue(double along, double side, double up) {
        Vec3 p = sylar().add(toward().scale(along)).add(across().scale(side));
        return new Vec3(p.x, VisionGeometry.swordArrival().y + up, p.z);
    }

    /**
     * Looks at {@code look} from the first of {@code spots} that stands out of any block with a clear line to it. The
     * fight's first cameras were set round Sylar on every side, and those on his far side stood in the frozen dust or a
     * shopfront: from the party's side of him (spots built on {@link #toward()}) the street is open.
     */
    private static void clearView(Minecraft mc, Vec3 look, Vec3... spots) {
        Vec3 pick = spots[0];
        for (Vec3 spot : spots) {
            var pos = net.minecraft.core.BlockPos.containing(spot);
            if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) continue;
            var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(spot, look, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getLocation().distanceTo(look) < 1.0) { pick = spot; break; }
        }
        camera(pick, look).accept(mc);
    }

    /** A spot {@code along} blocks from {@code from} toward the party, {@code side} across and {@code up} above it. */
    private static Vec3 partySide(Vec3 from, double along, double side, double up) {
        return from.add(toward().scale(along)).add(across().scale(side)).add(0, up, 0);
    }

    private static final List<Step> FULL = new ArrayList<>(List.of(
            // ------------------------------------------------------------ Freeze with the sword: the pull and the warning
            act(() -> staged && blocker() == null, 40, mc -> {
                mc.gui.getChat().clearMessages(false);
                com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
                Vec3 claire = HOME.add(2.6, 0, 3.2);
                camera(claire.add(3.6, 1.6, -1.4), claire.add(-0.3, 1.1, 0.6)).accept(mc);
                mc.options.hideGui = true;
                server(mc, p -> {
                    var key1 = com.jayptucker.heroesevolved.skills.Loadout.onKey(p, ModAbilities.TIME_MANIPULATION_ID, freezeKey(p));
                    System.out.println(TAG + " before the press: key " + freezeKey(p) + " is " + (key1 == null ? "nothing" : key1.definition().id())
                            + ", tier " + PlayerProgressionService.getLevel(p) + ", awakened " + com.jayptucker.heroesevolved.time.SpaceTimeService.awakened(p)
                            + ", sword " + WayBack.holdsSword(p) + ", quiet " + com.jayptucker.heroesevolved.story.QuietMoment.now(p)
                            + ", city free " + WayBack.cityFree(p.getServer()) + ", fetchable " + com.jayptucker.heroesevolved.time.intro.TimeGather.fetchable(p)
                            + ", travelled " + WayBackData.get(p.getServer()).travelled() + ", slowed " + com.jayptucker.heroesevolved.time.TimeSlowService.hasActiveField(p));
                    var result = AbilityUseService.activateKey(p, freezeKey(p), true);
                    System.out.println(TAG + " after the press: stopped " + com.jayptucker.heroesevolved.time.TimeStopService.hasActiveField(p)
                            + ", slowed " + com.jayptucker.heroesevolved.time.TimeSlowService.hasActiveField(p));
                    System.out.println(TAG + " Freeze with the sword: " + result + ", stage " + WayBack.stage());
                    check(result == AbilityUseResult.SUCCESS && stage(WayBack.Stage.WARNING), "Freeze with the sword pulls instead (" + result + ")");
                    check(!com.jayptucker.heroesevolved.time.TimeStopService.hasActiveField(p), "time did not stop");
                    fake("Mohinder").setShiftKeyDown(true);
                });
            }, "01-warned-seam-behind-her"),
            act(NEXT, 2, plain(CameraType.FIRST_PERSON, true), "02-the-pull-in-chat"),
            // ------------------------------------------------------------ the gather: folding to each who comes
            act(() -> stage(WayBack.Stage.GATHERING), 10, plain(CameraType.THIRD_PERSON_BACK, false), "03-folding-to-them"),
            // ------------------------------------------------------------ the past
            act(() -> stage(WayBack.Stage.THERE), 24, mc -> {
                plain(CameraType.FIRST_PERSON, true).accept(mc);
                server(mc, p -> {
                    for (ServerPlayer member : List.of(p, fake("Claire"), fake("Matt"), fake("Mohinder")))
                        System.out.println(TAG + " " + where(member));
                    check(TimeIntroService.isCity(p.level()), "the owner is in the past");
                    check(TimeIntroService.isCity(fake("Claire").level()) && TimeIntroService.isCity(fake("Matt").level()),
                            "the two allies who didn't crouch came");
                    check(fake("Mohinder").level().dimension() == Level.OVERWORLD, "the one who crouched stayed");
                    check(p.getData(ModDataAttachments.WAY_BACK_VISIT).pending(), "the owner has a ticket home");
                    fake("Mohinder").setShiftKeyDown(false);
                });
            }, "04-arrived-the-held-moment"),
            act(NEXT, 4, mc -> {
                Vec3 land = WayBackMoment.LANDING, breach = VisionGeometry.finale().entry();
                System.out.println(TAG + " sylar at " + sylar() + ", the party lands at " + land
                        + " (" + String.format("%.1f", land.distanceTo(sylar())) + " blocks)");
                server(mc, p -> check(Math.hypot(p.getX() - land.x, p.getZ() - land.z) < 1 && WayBackDust.depth(p.position()) < -10,
                        "the owner lands at the corner, clear of the dust (" + where(p) + ")"));
                // Behind the party at the corner, raised: them, and up the cross street the breach, Sylar and the held blast.
                Vec3 back = land.subtract(breach).multiply(1, 0, 1).normalize();
                clearView(mc, breach.add(0, 2.0, 0), land.add(back.scale(6)).add(0, 3.4, 0), land.add(back.scale(5)).add(1.5, 3.0, 0),
                        land.add(back.scale(4)).add(0, 2.6, 0));
            }, "05-the-party-in-the-past"),
            act(NEXT, 4, camera(avenue(4.6, 1.6, 2.0), sylar().add(0, 1.1, 0)), "06-sylar-and-peter-held"),
            act(NEXT, 4, mc -> {
                plain(CameraType.FIRST_PERSON, true).accept(mc);
                // The trip's own lines are read in 04; clear them so the refusal reads on its own.
                mc.gui.getChat().clearMessages(false);
                server(mc, p -> {
                    var result = AbilityUseService.activateKey(p, freezeKey(p) == 2 ? 3 : 2, false);
                    // The key handler reports a refusal in chat; the press above skipped it.
                    com.jayptucker.heroesevolved.ability.service.PowerFeedback.report(p, result);
                    check(result != AbilityUseResult.SUCCESS, "other powers rest in the past (" + result + ")");
                });
            }, null),
            act(NEXT, 12, mc -> {}, "07-powers-rest"),
            // They walk up from the corner to watch, the owner to kneel by the breach when the stab comes.
            act(NEXT, 2, onServer(p -> {
                check(!WayBackHold.nearBreach(p.position()), "the corner is a walk from the breach");
                List<ServerPlayer> party = List.of(p, fake("Claire"), fake("Matt"));
                for (int i = 0; i < party.size(); i++) {
                    ServerPlayer member = party.get(i);
                    Vec3 at = beside(i);
                    double y = WayBackPast.stand(p.serverLevel(), at);
                    member.teleportTo(p.serverLevel(), at.x, y, at.z, 180, 0);
                    // A fake player's teleportTo goes through its network handler, which drops it: move it directly.
                    if (member != p) { member.moveTo(at.x, y, at.z, 180, 0); member.setOnGround(true); }
                }
            }), null),
            // ------------------------------------------------------------ the frozen moment: the earlier visit, the stab
            act(() -> WayBackPast.ticks() >= WayBackMoment.APPEAR + 4, 0, mc -> {
                mc.gui.getChat().clearMessages(false);
                Vec3 from = VisionGeometry.swordArrival();
                camera(new Vec3(8.6, from.y + 2.2, from.z - 11), new Vec3(from.x, from.y + 1.1, from.z)).accept(mc);
                server(mc, p -> check(WayBackPast.walkers().size() == 3, "the earlier visit is the owner and both allies ("
                        + WayBackPast.walkers().size() + ")"));
            }, "08-the-earlier-visit-appears"),
            act(() -> WayBackPast.ticks() >= WayBackMoment.APPEAR + 85, 0,
                    camera(new Vec3(9.2, VisionGeometry.swordArrival().y + 2.0, 67), new Vec3(2.4, VisionGeometry.swordArrival().y + 1.0, 62)),
                    "09-the-earlier-visit-walking-up"),
            act(() -> WayBackPast.ticks() >= WayBackMoment.REACH + 10, 0,
                    camera(sylar().add(-3.8, 1.2, 3.4), VisionGeometry.swordHand().add(0, -0.3, 0)), "10-reaching-for-the-sword"),
            act(() -> WayBackPast.ticks() >= WayBackMoment.TOUCH + 1, 0, mc -> {}, "11-the-touch"),
            act(() -> WayBackPast.ticks() >= WayBackMoment.LURCH + 22, 0,
                    camera(sylar().add(4.2, 1.0, 1.6), sylar().add(0, 1.0, 0.9)), "12-the-stab"),
            act(() -> WayBackPast.ticks() >= WayBackMoment.STABBED + 6, 0, plain(CameraType.FIRST_PERSON, true), "13-held-after-the-stab"),
            // ------------------------------------------------------------ the hold: on one knee, the grip slipping
            act(NEXT, 2, mc -> server(mc, p -> {
                check(WayBackHold.holding(p) && WayBackHold.kneeling(), "the owner caught the hold and kneels (" + WayBack.status(p.getServer()) + ")");
                check(com.jayptucker.heroesevolved.energy.StaminaDrain.active(p, WayBackHold.DRAIN), "holding it drains the bar");
                // Sylar's second fight began at the stab: he waits while the hold is photographed, then the console casts.
                check(FrozenCityFight.running() && FrozenCityFight.phase() == 1, "at the stab Sylar turns on everyone (" + FrozenCityFight.status() + ")");
                FrozenCityFight.pause(true);
                System.out.println(TAG + " " + WayBack.status(p.getServer()));
            }), null),
            act(NEXT, 4, WayBackPreview::besideTheHolder, "13b-the-holder-kneels"),
            act(NEXT, 4, upTheAvenue(), "13c-the-dust-held"),
            act(NEXT, 2, mc -> { besideTheHolder(mc); server(mc, p -> WayBack.slip(p.getServer())); }, null),
            act(NEXT, 0, mc -> {}, "13d-the-grip-slips"),
            act(NEXT, 24, onServer(p -> {
                for (int i = 0; i < 4; i++) WayBack.slip(p.getServer());
                check(WayBackHold.slips() == 5, "five slips (" + WayBackHold.slips() + ")");
            }), null),
            act(NEXT, 24, upTheAvenue(), "13e-the-dust-nearer"),
            // ------------------------------------------------------------ Sylar's second fight: each mark, cast by the console
            act(NEXT, 2, mc -> mc.gui.getChat().clearMessages(false), null),
            act(NEXT, 4, mc -> { Vec3 s = sylarAt(); clearView(mc, s.add(0, 1.0, 0), partySide(s, 5.0, 2.2, 1.8), partySide(s, 5.0, -2.2, 1.8), partySide(s, 4.0, 0, 1.8)); },
                    "13f-sylar-turns-peter-in-the-road"),
            act(NEXT, 2, onServer(p -> check(FrozenCityFight.castNow("blade").startsWith("Sylar winds up"), "the console casts Hiro's Blade")), null),
            act(NEXT, 6, mc -> { Vec3 s = sylarAt(); clearView(mc, s.add(toward().scale(1.8)).add(0, 0.3, 0), partySide(s, 6.0, -2.5, 3.4), partySide(s, 6.0, 2.5, 3.4), partySide(s, 5.0, 0, 3.0)); },
                    "13g-hiros-blade-wedge"),
            act(NEXT, 2, onServer(p -> {
                FrozenCityFight.pause(true);
                check(FrozenCityFight.castNow("icefall").startsWith("Sylar winds up"), "the console casts Icefall");
            }), null),
            act(NEXT, 14, mc -> { Vec3 land = beside(1); camera(land.add(across().scale(5.5)).add(toward().scale(-4)).add(0, 8.5, 0), land.add(toward().scale(3)).add(0, 0.2, 0)).accept(mc); },
                    "13h-icefall-rings-at-each-fighter"),
            act(NEXT, 2, onServer(p -> FrozenCityFight.pause(true)), null),
            act(NEXT, 22, mc -> {
                // The slab over the avenue just south of the crossroads; the other two hang over the cross street either side.
                Vec3 w = FrozenCityGeometry.wrecks(1)[0], street = new Vec3(w.x, FrozenCityGeometry.stab().y, w.z);
                clearView(mc, w.add(0, -0.6, 0), street.add(-2.0, 3.0, 8.0), street.add(1.5, 3.0, 8.0), street.add(0, 2.4, 6.0));
            }, "13i-the-hanging-wreckage"),
            act(NEXT, 2, onServer(p -> check(FrozenCityFight.castNow("torn").startsWith("Sylar winds up"), "the console casts Torn from the Air")), null),
            act(NEXT, 14, mc -> { Vec3 s = sylarAt(); clearView(mc, s.add(toward().scale(2.0)).add(0, 1.6, 0), partySide(s, 6.5, 3.0, 2.6), partySide(s, 6.5, -3.0, 2.6), partySide(s, 6.0, 0, 2.6)); },
                    "13j-torn-from-the-air"),
            act(NEXT, 26, mc -> { Vec3 s = sylarAt(); clearView(mc, s.add(0, 1.1, 0), partySide(s, 4.0, -1.8, 1.7), partySide(s, 4.0, 1.8, 1.7), partySide(s, 3.5, 0, 1.7)); },
                    "13k-the-debris-shell"),
            act(NEXT, 2, onServer(p -> check(FrozenCityFight.nextPhase().startsWith("Sylar goes to phase 2"), "the console takes him down the avenue")), null),
            act(NEXT, 18, mc -> { Vec3 s = sylarAt(); clearView(mc, s.add(0, 1.2, 0), partySide(s, 5.0, 2.0, 2.0), partySide(s, 5.0, -2.0, 2.0), partySide(s, 4.5, 0, 2.0)); },
                    "13l-black-smoke-the-fight-moves"),
            // Where phase 2 begins, down the avenue under the walk-ups' and the pre-war blocks' roofs: from south of him, the
            // avenue running up to the breach and the held blast behind it.
            act(() -> FrozenCityFight.phase() == 2, 10, mc -> {
                Vec3 s = sylarAt();
                clearView(mc, s.add(0, 1.4, -6), s.add(2.0, 3.2, 9.0), s.add(-2.0, 3.2, 9.0), s.add(0, 2.6, 7.0));
            }, "13lb-down-the-avenue"),
            act(NEXT, 2, onServer(p -> {
                FrozenCityFight.pause(true);
                // To where he presses toward the holder: his ground's edge nearest them, up the avenue from the fight.
                var sylar = FrozenCityFight.sylar();
                Vec3 to = FrozenCityGeometry.edgeToward(2, p.position());
                // Standing at the change, the holder came down the avenue too: then from up the avenue, not on top of them.
                if (Math.hypot(to.x - p.getX(), to.z - p.getZ()) < 8) to = FrozenCityGeometry.edgeToward(2, p.position().add(0, 0, p.getZ() > 84 ? -11 : 11));
                sylar.teleportTo(to.x, FrozenCityGeometry.stand(sylar.level(), to.x, p.getY() + 3, to.z), to.z);
            }), null),
            act(NEXT, 2, onServer(p -> check(FrozenCityFight.castNow("reach").startsWith("Sylar winds up"), "the console has him reach for the holder ("
                    + FrozenCityFight.status() + ")")), null),
            act(NEXT, 30, mc -> {
                // Off to the side of the line he draws from the avenue to the kneeling holder, a little toward him: the
                // holder and the closing ring at one edge, the line running down the street to him. (Behind the holder is
                // the breach and the held dust, where every camera went dark.)
                Vec3 a = sylarAt(), b = mc.player.position(), dir = b.subtract(a).multiply(1, 0, 1).normalize(), side = new Vec3(-dir.z, 0, dir.x);
                Vec3 look = b.add(a.subtract(b).scale(0.3)).add(0, 1.0, 0), near = b.add(a.subtract(b).scale(0.15));
                clearView(mc, look, near.add(side.scale(6.0)).add(0, 2.4, 0), near.add(side.scale(-6.0)).add(0, 2.4, 0),
                        near.add(side.scale(4.0)).add(0, 3.0, 0), near.add(side.scale(-4.0)).add(0, 3.0, 0));
            }, "13m-reach-for-the-holder"),
            act(NEXT, 2, mc -> {
                plain(CameraType.FIRST_PERSON, true).accept(mc);
                // Clear the fight's earlier lines, so the stagger's own reads over the chat.
                mc.gui.getChat().clearMessages(false);
                server(mc, p -> FrozenCityFight.staggerNow());
            }, null),
            act(NEXT, 4, mc -> {}, "13n-the-line-cut-the-bar-back"),
            act(NEXT, 50, onServer(p -> check(FrozenCityFight.castNow("second_hand").startsWith("Sylar winds up"), "the console casts the Second Hand")), null),
            act(NEXT, 22, mc -> {
                // From over the holder's shoulder, high: the hand's band (four to twelve blocks out from him) lies across
                // the street between them. (Behind the holder is the breach and the held dust.)
                Vec3 a = sylarAt(), b = mc.player.position(), dir = b.subtract(a).multiply(1, 0, 1).normalize(), side = new Vec3(-dir.z, 0, dir.x);
                Vec3 look = a.add(dir.scale(7.0)).add(0, 0.3, 0);
                clearView(mc, look, b.add(side.scale(2.5)).add(0, 5.5, 0), b.add(side.scale(-2.5)).add(0, 5.5, 0),
                        b.add(dir.scale(-2.0)).add(side.scale(3.5)).add(0, 4.5, 0), b.add(dir.scale(-2.0)).add(side.scale(-3.5)).add(0, 4.5, 0));
            }, "13o-the-second-hand"),
            act(NEXT, 2, onServer(p -> {
                FrozenCityFight.pause(true);
                check(FrozenCityFight.nextPhase().startsWith("Sylar goes to phase 3"), "the console takes him to Primatech");
            }), null),
            act(() -> FrozenCityFight.phase() == 3, 12, onServer(p -> {
                FrozenCityFight.pause(true);
                check(FrozenCityFight.castNow("light").startsWith("Sylar winds up"), "the console casts the Light (" + FrozenCityFight.status() + ")");
            }), null),
            // From up the avenue, looking south at him on the T with Primatech Paper's front behind him.
            act(NEXT, 40, mc -> { Vec3 s = sylarAt(); clearView(mc, s.add(0, 2.4, 0), s.add(-2.0, 3.0, -9.0), s.add(2.0, 3.0, -9.0), s.add(0, 2.4, -7.0), s.add(-2.8, 1.5, 3.0)); },
                    "13p-the-light-at-primatech"),
            act(NEXT, 2, onServer(p -> {
                FrozenCityFight.pause(true);
                ServerPlayer claire = fake("Claire"), matt = fake("Matt");
                check(FrozenCityFight.knockDown(claire), "Claire drops to one knee");
                Vec3 c = claire.position();
                // A fake player's teleportTo goes through its network handler, which drops it: move it directly.
                matt.moveTo(c.x + 1.3, c.y, c.z + 0.4, matt.getYRot(), 0);
                FrozenCityFight.help(claire, matt);
            }), null),
            act(NEXT, 4, onServer(p -> FrozenCityFight.help(fake("Claire"), fake("Matt"))), null),
            act(NEXT, 4, onServer(p -> FrozenCityFight.help(fake("Claire"), fake("Matt"))), null),
            act(NEXT, 4, onServer(p -> FrozenCityFight.help(fake("Claire"), fake("Matt"))), null),
            act(NEXT, 4, onServer(p -> FrozenCityFight.help(fake("Claire"), fake("Matt"))), null),
            act(NEXT, 4, mc -> {
                ServerPlayer claire = fake("Claire"), matt = fake("Matt");
                // Low and in front of Claire, a little to one side, as the holder's kneel is shot: the rig has no knees, so
                // from behind a kneel reads as a stride. Matt beside her with his hand on her.
                Vec3 c = claire.position(), m = matt.position(), mid = c.add(m).scale(0.5);
                double yaw = Math.toRadians(claire.yBodyRot);
                Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(-ahead.z, 0, ahead.x);
                clearView(mc, mid.add(0, 0.8, 0), c.add(ahead.scale(3.2)).add(side.scale(1.8)).add(0, 1.1, 0),
                        c.add(ahead.scale(3.2)).add(side.scale(-1.8)).add(0, 1.1, 0), c.add(ahead.scale(2.8)).add(0, 1.2, 0),
                        mid.add(m.subtract(c).multiply(1, 0, 1).normalize().scale(3.0)).add(0, 1.2, 0));
                server(mc, p -> {
                    FrozenCityFight.help(claire, matt);
                    System.out.println(TAG + " Claire kneels " + FrozenCityFight.kneeling(claire) + " (server pose " + com.jayptucker.heroesevolved.network.ArmPosePayload.gesture(claire)
                            + "), Matt " + String.format("%.1f", matt.distanceTo(claire)) + " away");
                });
                var seen = mc.level.getEntity(claire.getId());
                System.out.println(TAG + " the client draws Claire " + com.jayptucker.heroesevolved.network.ClientArmPoseState.get(claire.getId())
                        + (seen instanceof net.minecraft.world.entity.LivingEntity body ? " (on the ground " + body.onGround() + ", standing "
                        + com.jayptucker.heroesevolved.motion.BodyRig.standing(body) + ", server on the ground " + claire.onGround() + ")" : " (not seen)"));
            }, "13q-lifting-a-friend"),
            act(NEXT, 4, onServer(p -> {
                FrozenCityFight.liftAll();
                check(!FrozenCityFight.kneeling(fake("Claire")), "the console lifts her");
                PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
                System.out.println(TAG + " " + WayBack.status(p.getServer()));
            }), null),
            // ------------------------------------------------------------ the held blast burns; the breach turns you back
            act(NEXT, 2, onServer(p -> {
                // Claire walks up the west sidewalk into the dust, a block in: it sets her alight (a test player is never
                // hurt, and is never ticked, so she is moved by hand and keeps burning till she is put out).
                ServerPlayer claire = fake("Claire");
                double r = WayBackDust.edge() - 1, x = -2.0, z = IntroBlast.CENTER.z + Math.sqrt(r * r - Math.pow(x - IntroBlast.CENTER.x, 2));
                claire.moveTo(x, WayBackPast.stand(p.serverLevel(), new Vec3(x, p.getY(), z)), z, 0, 0);
                claire.setOnGround(true);
            }), null),
            act(NEXT, 12, onServer(p -> {
                // The flames drawn on a body come from a flag its own tick sets, and nothing ticks her: set it by hand.
                ServerPlayer claire = fake("Claire");
                claire.setSharedFlagOnFire(claire.isOnFire());
            }), null),
            act(NEXT, 6, mc -> {
                ServerPlayer claire = fake("Claire");
                server(mc, p -> check(claire.isOnFire() && WayBackDust.depth(claire.position()) > 0, "in the dust she catches fire ("
                        + String.format("%.2f", WayBackDust.depth(claire.position())) + " in)"));
                Vec3 c = claire.position();
                clearView(mc, c.add(0, 1.2, -2.0), c.add(-3.0, 2.0, 6.0), c.add(3.0, 2.0, 6.0), c.add(0, 1.8, 5.0));
            }, "13r-the-dust-burns"),
            act(NEXT, 2, onServer(p -> {
                ServerPlayer claire = fake("Claire");
                claire.clearFire();
                // The flames drawn on her were set by hand (nothing ticks her), so take them off by hand too.
                claire.setSharedFlagOnFire(false);
                Vec3 at = beside(1);
                claire.moveTo(at.x, WayBackPast.stand(p.serverLevel(), at), at.z, 180, 0);
                Vec3 entry = VisionGeometry.finale().entry();
                p.teleportTo(p.serverLevel(), entry.x, VisionGeometry.swordArrival().y, entry.z + 0.7, 180, 0);
            }), null),
            act(NEXT, 2, onServer(p -> {
                Vec3 entry = VisionGeometry.finale().entry();
                p.teleportTo(p.serverLevel(), entry.x, VisionGeometry.swordArrival().y, entry.z - 0.7, 180, 0);
            }), null),
            act(NEXT, 12, mc -> {
                plain(CameraType.FIRST_PERSON, false).accept(mc);
                server(mc, p -> check(!WayBackPast.inHall(p.position()) && p.getZ() > VisionGeometry.finale().entry().z,
                        "the breach shows the hall and turns them back onto the street (" + where(p) + ")"));
            }, "14-the-breach-turns-you-back"),
            // From the road a few steps south: the hall and their past selves through the breach, the dust behind it.
            act(NEXT, 4, mc -> {
                Vec3 mouth = WayBackMoment.streetMouth();
                clearView(mc, mouth.add(0, -0.4, -1.0), mouth.add(1.2, -0.6, 4.2), mouth.add(-1.2, -0.6, 4.2), mouth.add(0, -0.4, 3.4));
            }, "15-the-hall-through-the-breach"),
            act(NEXT, 2, mc -> {
                plain(CameraType.FIRST_PERSON, true).accept(mc);
                mc.gui.getChat().clearMessages(false);
                server(mc, p -> check(WayBackPast.touched(p, WayBackPast.pastSelf(p.getUUID())), "a hand on your past self is answered"));
            }, null),
            act(NEXT, 6, mc -> {}, "17-dont-touch-your-past-self"),
            // ------------------------------------------------------------ hold Freeze with the sword: home
            act(NEXT, 6, mc -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.options.hideGui = true;
                server(mc, p -> {
                    var result = AbilityUseService.activateKey(p, freezeKey(p), true);
                    check(result == AbilityUseResult.SUCCESS && WayBack.running(), "Freeze in the past starts the hold home (" + result + ")");
                });
            }, null),
            act(NEXT, 20, onServer(p -> check(WayBack.running(), "a hold short of two seconds is not home yet")), null),
            act(() -> !WayBack.running(), 8, mc -> {
                Vec3 me = mc.player.position();
                camera(me.add(4.5, 2.4, 4.5), me.add(0, 1.0, 0)).accept(mc);
                server(mc, p -> {
                    AbilityUseService.releaseKey(p, freezeKey(p));
                    for (ServerPlayer member : List.of(p, fake("Claire"), fake("Matt"))) System.out.println(TAG + " home: " + where(member));
                    check(p.level().dimension() == Level.OVERWORLD && p.position().distanceTo(HOME) < 1.5,
                            "the owner is home where they left (" + String.format("%.1f", p.position().distanceTo(HOME)) + " blocks)");
                    for (String name : List.of("Claire", "Matt")) {
                        ServerPlayer member = fake(name);
                        check(member.level().dimension() == Level.OVERWORLD && member.position().distanceTo(p.position()) < 3.5,
                                name + " came home beside the owner");
                    }
                    check(!p.getData(ModDataAttachments.WAY_BACK_VISIT).pending(), "the ticket is spent");
                    check(WayBackData.get(p.getServer()).travelled(), "the world remembers going back");
                });
            }, "18-home-together"),
            // ------------------------------------------------------------ the console, and the Vibe vision from it
            act(NEXT, 4, mc -> {
                TempestCamera.fix(null, null);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
                server(mc, p -> {
                    power(p, ModAbilities.VIBE_ID);
                    ServerPlayer claire = fake("Claire");
                    power(claire, ModAbilities.TIME_MANIPULATION_ID);
                    WayBackData.get(p.getServer()).owner(claire.getUUID(), "Claire");
                    p.teleportTo(p.getServer().overworld(), HOME.x, HOME.y, HOME.z, 0, 4);
                });
            }, null),
            act(NEXT, 10, mc -> {
                AdminScreen.showLine("wayback");
                server(mc, AdminService::open);
            }, null),
            act(NEXT, 20, mc -> {}, "19-console-row"),
            // The row's buttons run on below the fold at this size: scroll the detail panel, as a player would.
            act(NEXT, 2, mc -> {
                if (mc.screen instanceof AdminScreen screen)
                    for (int i = 0; i < 6; i++) screen.mouseScrolled(screen.width * 0.75, screen.height * 0.6, 0, -1);
            }, null),
            act(NEXT, 6, mc -> {}, "19b-console-buttons"),
            act(NEXT, 2, mc -> click(mc, "Vibe vision"), null),
            act(NEXT, 2, mc -> { mc.setScreen(null); mc.gui.getChat().clearMessages(false); }, null),
            at(WayBackVision::staging, 6, "20-vision-flicker"),
            act(() -> mc().player != null && TimeIntroService.isCity(mc().player.level()), 14, mc -> {}, "21-vision-the-three-before-him"),
            act(NEXT, 6, camera(avenue(1.8, 3.4, 1.9), avenue(2.2, 0, 1.1)), "22-vision-from-the-side"),
            act(NEXT, 4, camera(avenue(-1.9, 1.5, 2.1), avenue(4.0, -0.3, 1.2)), "23-vision-over-sylars-shoulder"),
            act(NEXT, 4, mc -> {
                plain(CameraType.FIRST_PERSON, true).accept(mc);
                server(mc, p -> check(VibeVisions.press(p, true), "Shift and a power key leaves the vision"));
            }, null),
            act(NEXT, 20, mc -> server(mc, p -> {
                check(!WayBackVision.staging(), "the vision's figures are gone");
                check(WayBackVision.seen(p), "the vision is marked seen");
                check(p.level().dimension() == Level.OVERWORLD, "the viber is back in their body (" + where(p) + ")");
                System.out.println(TAG + " status: " + WayBack.status(p.getServer()));
            }), "24-vision-over"),
            // ------------------------------------------------------------ a second trip, and the hold lost
            act(NEXT, 4, mc -> server(mc, p -> {
                for (String name : List.of("Claire", "Matt", "Mohinder")) fake(name).setShiftKeyDown(true);
                String refused = WayBack.begin(p, true);
                check(refused == null, "a second trip starts (" + refused + ")");
            }), null),
            act(() -> stage(WayBack.Stage.THERE), 30, mc -> server(mc, p -> {
                for (String name : List.of("Claire", "Matt", "Mohinder")) fake(name).setShiftKeyDown(false);
                while (!WayBack.next(p.getServer()).startsWith("The moment is already")) { }
            }), null),
            act(NEXT, 24, mc -> server(mc, p -> {
                check(WayBackHold.holding(p), "the second trip's holder holds it");
                PlayerEnergyService.spend(p, PlayerEnergyService.getStamina(p));
                check(WayBack.lose(p.getServer()).startsWith("The hold gave out") && WayBackHold.lost(), "the console loses the hold");
                mc.execute(() -> mc.gui.getChat().clearMessages(false));
            }), null),
            act(NEXT, 6, upTheAvenue(), "25-time-runs"),
            act(NEXT, 12, plain(CameraType.FIRST_PERSON, true), "26-inside-the-dust"),
            act(() -> !WayBack.running(), 10, mc -> server(mc, p -> check(p.level().dimension() == Level.OVERWORLD,
                    "the dust took them home (" + where(p) + ")")), "27-not-this-time"),
            // ------------------------------------------------------------ a third trip: Sylar beaten, and Peter
            act(NEXT, 30, mc -> server(mc, p -> {
                com.jayptucker.heroesevolved.story.companion.PeterHome.reset(p.getServer());
                for (String name : List.of("Matt", "Mohinder")) fake(name).setShiftKeyDown(true);
                String refused = WayBack.begin(p, true);
                check(refused == null, "a third trip starts (" + refused + ")");
            }), null),
            act(() -> stage(WayBack.Stage.THERE), 30, mc -> server(mc, p -> {
                for (String name : List.of("Matt", "Mohinder")) fake(name).setShiftKeyDown(false);
                while (!WayBack.next(p.getServer()).startsWith("The moment is already")) { }
            }), null),
            act(FrozenCityFight::running, 20, mc -> server(mc, p -> {
                PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
                check(FrozenCityFight.pinNow().startsWith("Sylar is down to one hit"), "the console pins Sylar");
                mc.execute(() -> mc.gui.getChat().clearMessages(false));
            }), null),
            // Sylar takes Claire (WayBackTheft): the film's own shots, letterboxed, over the held film's Claire and Noah.
            act(WayBackTheft::running, 2, mc -> {
                TempestCamera.fix(null, null);
                mc.options.hideGui = false;
                // (The figures named Dev and Claire in the hall are the party's past selves, held in the Last Day.)
                server(mc, p -> {
                    for (ServerPlayer t : WayBack.travellers(p.getServer()))
                        System.out.println(TAG + " theft starts with " + t.getName().getString() + " " + where(t));
                });
            }, null),
            at(() -> com.jayptucker.heroesevolved.client.effects.intro.TheftFilm.t(0) >= 30, 0, "28a-theft-at-the-breach"),
            at(() -> com.jayptucker.heroesevolved.client.effects.intro.TheftFilm.t(0) >= 72, 0, "28b-theft-in-the-hall"),
            at(() -> com.jayptucker.heroesevolved.client.effects.intro.TheftFilm.t(0) >= 117, 0, "28c-theft-his-hand"),
            act(() -> com.jayptucker.heroesevolved.client.effects.intro.TheftFilm.t(0) >= 170, 0, mc -> server(mc, p -> {
                check(com.jayptucker.heroesevolved.story.claire.ClaireStory.stolen(p.getServer()), "Sylar has taken Claire: the timeline is changed");
                check(WayBackTheft.sylar() == null, "both folded away");
            }), "28d-theft-noah-holds-nobody"),
            // Low across the road: Peter where the film had him, the breach behind, the thread of light leading to him.
            act(() -> WayBackPeter.running() && WayBackPeter.peter() != null, 40, mc -> {
                Vec3 at = WayBackPeter.peter().position();
                clearView(mc, at.add(0, 0.4, 0), at.add(3.4, 1.6, 2.2), at.add(-3.4, 1.6, 2.2), at.add(2.6, 1.4, -2.6), at.add(0, 2.4, 3.6));
                server(mc, p -> check(WayBackHold.calmed() && WayBack.status(p.getServer()).contains("going to Peter"),
                        "Sylar is gone, the hold is calm and everyone goes to Peter (" + WayBack.status(p.getServer()) + ")"));
            }, "28-peter-in-the-road"),
            act(NEXT, 2, mc -> {
                server(mc, p -> {
                    Vec3 at = WayBackPeter.peter().position();
                    // On the side away from the held blast, out of its dust.
                    Vec3 off = at.subtract(IntroBlast.CENTER).multiply(1, 0, 1).normalize().scale(2.4), to = at.add(off);
                    p.teleportTo(p.serverLevel(), to.x, WayBackPast.stand(p.serverLevel(), to), to.z, p.getYRot(), 20);
                    p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, WayBackPeter.peter().getEyePosition());
                    System.out.println(TAG + " touch: " + WayBack.touchPeter(p.getServer()));
                    for (ServerPlayer t : WayBack.travellers(p.getServer()))
                        System.out.println(TAG + " gathered " + t.getName().getString() + " " + String.format("%.2f", t.distanceTo(WayBackPeter.peter()))
                                + " from Peter, dust depth " + String.format("%.2f", WayBackDust.depth(t.position())) + ", on fire " + t.isOnFire());
                });
            }, null),
            // Over the holder's shoulder, the box open: he drags in a breath and comes up on one knee.
            act(() -> mc().screen instanceof com.jayptucker.heroesevolved.gui.screen.DialogueScreen, 10, mc -> server(mc, p -> {
                check(WayBackPeter.stage() == WayBackPeter.Stage.TALKING, "the holder's touch brings him in");
                Dialogue.advance(p);
            }), null),
            act(NEXT, 70, mc -> {
                Vec3 at = WayBackPeter.peter().position(), me = mc.player.position();
                Vec3 back = me.subtract(at).multiply(1, 0, 1).normalize();
                TempestCamera.fix(me.add(back.scale(2.2)).add(0, 2.0, 0), at.add(0, 0.9, 0));
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.options.hideGui = false;
            }, "29-he-comes-to"),
            act(NEXT, 2, mc -> server(mc, p -> {
                for (int guard = 0; guard < 20; guard++) {
                    Dialogue.Talk talk = Dialogue.of(p);
                    if (talk == null || talk.line().startsWith("You don't understand")) break;
                    if (talk.asking()) Dialogue.choose(p, 0); else Dialogue.advance(p);
                }
                Dialogue.Talk talk = Dialogue.of(p);
                check(talk != null && talk.asking() && talk.line().startsWith("You don't understand"), "the talk reaches the loophole");
            }), null),
            act(NEXT, 90, mc -> {}, "30-the-loophole"),
            act(NEXT, 2, mc -> server(mc, p -> {
                for (int guard = 0; guard < 20; guard++) {
                    Dialogue.Talk talk = Dialogue.of(p);
                    if (talk == null || talk.asking() && talk.line().startsWith("I still think")) break;
                    if (talk.asking()) Dialogue.choose(p, 0); else Dialogue.advance(p);
                }
                Dialogue.Talk talk = Dialogue.of(p);
                check(talk != null && talk.asking() && talk.line().startsWith("I still think"), "he asks to be left there");
            }), null),
            act(NEXT, 50, mc -> {}, "31-take-my-hand"),
            act(NEXT, 2, mc -> server(mc, p -> {
                Dialogue.Talk talk = Dialogue.of(p);
                check(talk != null && Dialogue.choose(p, 0) && WayBackPeter.stage() == WayBackPeter.Stage.TAKEN, "he takes the holder's hand");
                Dialogue.finish(p);
            }), null),
            act(() -> !WayBack.running() && mc().player.level().dimension() == Level.OVERWORLD, 20, mc -> {
                Vec3 me = mc.player.position();
                camera(me.add(3.6, 2.2, 3.6), me.add(0, 0.6, 0)).accept(mc);
                server(mc, p -> {
                    var c = com.jayptucker.heroesevolved.story.companion.PeterHome.find(p.getServer());
                    check(c != null && c.distanceTo(p) < 4 && p.getUUID().equals(c.leader()), "Peter came home beside the holder, following them");
                });
            }, "32-home-with-peter"),
            act(() -> {
                var server = mc().getSingleplayerServer();
                var c = server == null ? null : com.jayptucker.heroesevolved.story.companion.PeterHome.find(server);
                return c != null && c.landing() <= 0;
            }, 30, mc -> {
                plain(CameraType.FIRST_PERSON, true).accept(mc);
                mc.gui.getChat().clearMessages(false);
                server(mc, p -> {
                    var c = com.jayptucker.heroesevolved.story.companion.PeterHome.find(p.getServer());
                    p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, c.getEyePosition());
                    com.jayptucker.heroesevolved.story.companion.PeterTalks.open(p, c);
                });
            }, null),
            act(() -> mc().screen instanceof com.jayptucker.heroesevolved.gui.screen.DialogueScreen, 70, mc -> {}, "33-peter-at-home-talks"),
            act(NEXT, 2, mc -> server(mc, p -> {
                for (int guard = 0; guard < 6; guard++) {
                    Dialogue.Talk talk = Dialogue.of(p);
                    if (talk == null || talk.asking() && talk.line().startsWith("What do you need")) break;
                    if (talk.asking()) Dialogue.choose(p, Dialogue.replies(talk).indexOf("I need you to do something.")); else Dialogue.advance(p);
                }
                Dialogue.Talk talk = Dialogue.of(p);
                check(talk != null && talk.line().startsWith("What do you need"), "his orders (" + (talk == null ? "no talk" : talk.line()) + ")");
            }), null),
            act(NEXT, 40, mc -> {}, "34-peter-orders"),
            act(NEXT, 2, mc -> server(mc, p -> {
                Dialogue.finish(p);
                p.teleportTo(p.serverLevel(), p.getX() + 8, p.getY(), p.getZ() + 3, p.getYRot(), 0);
            }), null),
            // He walks after them.
            act(NEXT, 60, mc -> {
                mc.setScreen(null);
                Vec3 me = mc.player.position();
                camera(me.add(-2.5, 2.0, 5.5), me.add(-4, 0.8, -1.5)).accept(mc);
                server(mc, p -> {
                    var c = com.jayptucker.heroesevolved.story.companion.PeterHome.find(p.getServer());
                    check(c != null && c.distanceTo(p) < 6, "he follows (" + (c == null ? "gone" : String.format("%.1f", c.distanceTo(p))) + " away)");
                });
            }, "35-peter-follows"),
            act(NEXT, 4, mc -> {
                TempestCamera.fix(null, null);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
                AdminScreen.showLine("peter");
                server(mc, AdminService::open);
            }, null),
            act(NEXT, 20, mc -> {}, "36-console-peter")));

    // ------------------------------------------------------------------
    // The short run (-PwayBackOnly=sword): Sylar's sword, his guard, and the butterfly effect
    // ------------------------------------------------------------------

    /** Stands Sylar in the middle of his ground and Claire {@code away} blocks from him on open road, everyone else out of it. */
    private static void square(ServerPlayer p, double away) {
        var s = FrozenCityFight.sylar();
        var city = p.serverLevel();
        Vec3 at = FrozenCityGeometry.anchor(FrozenCityFight.phase());
        at = new Vec3(at.x, FrozenCityGeometry.stand(city, at.x, at.y + 1, at.z), at.z);
        s.teleportTo(at.x, at.y, at.z);
        s.setDeltaMovement(Vec3.ZERO);
        ServerPlayer claire = fake("Claire"), matt = fake("Matt");
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * i / 8;
            Vec3 to = at.add(Math.cos(a) * away, 0, Math.sin(a) * away);
            to = new Vec3(to.x, FrozenCityGeometry.stand(city, to.x, at.y + 0.5, to.z), to.z);
            Vec3 past = at.add(Math.cos(a) * (away + 4), 0, Math.sin(a) * (away + 4));
            if (Math.abs(to.y - at.y) > 0.6 || com.jayptucker.heroesevolved.speed.SpeedService.swept(s, past.subtract(at)).distanceTo(past) > 1.5) continue;
            claire.moveTo(to.x, to.y, to.z, (float) Math.toDegrees(Math.atan2(to.x - at.x, at.z - to.z)), 0);
            claire.setYHeadRot(claire.getYRot());
            claire.setYBodyRot(claire.getYRot());
            claire.setOnGround(true);
            s.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, claire.getEyePosition());
            matt.moveTo(at.x + Math.cos(a + 2.6) * 16, at.y, at.z + Math.sin(a + 2.6) * 16, 0, 0);
            matt.setOnGround(true);
            ring = to;
            return;
        }
        check(false, "no open road round him for the sword's shots");
    }
    private static Vec3 ring = Vec3.ZERO;

    /** Side on to him and Claire, {@code back} blocks off and {@code up} above the road, from whichever side is open. */
    private static Consumer<Minecraft> sideOn(double back, double up) {
        return mc -> {
            Vec3 a = sylarAt(), to = ring.subtract(a).multiply(1, 0, 1), dir = to.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : to.normalize(), side = new Vec3(-dir.z, 0, dir.x);
            Vec3 mid = a.add(dir.scale(Math.min(2.5, to.length() / 2)));
            clearView(mc, mid.add(0, 1.0, 0), mid.add(side.scale(back)).add(0, up, 0), mid.add(side.scale(-back)).add(0, up, 0),
                    mid.add(side.scale(back * 0.7)).add(0, up + 1.2, 0), mid.add(side.scale(-back * 0.7)).add(0, up + 1.2, 0));
        };
    }

    /** One move of his at Claire, {@code away} blocks off, shot side on at each tick of {@code at} after it starts. */
    private static List<Step> swing(String move, double away, double back, double up, int... at) {
        List<Step> out = new ArrayList<>();
        out.add(act(NEXT, 12, onServer(p -> { FrozenCityFight.pause(true); square(p, away); }), null));
        out.add(act(NEXT, 8, sideOn(back, up), null));
        out.add(act(NEXT, 2, onServer(p -> check(FrozenCityFight.castNow(move).startsWith("Sylar winds up"), "the console casts " + move
                + " (" + FrozenCityFight.status() + ")")), null));
        int last = 0;
        for (int t : at) {
            // Each photograph takes four ticks of its own (three before the frame, one after).
            out.add(at(NEXT, Math.max(0, t - last - 4), "s-" + move + "-" + String.format("%02d", t)));
            last = t;
        }
        return out;
    }

    private static Step butterfly(int t, String name) {
        return at(() -> com.jayptucker.heroesevolved.client.effects.intro.ButterflyFilm.t(0) >= t - 3, 0, "b-" + String.format("%03d", t) + "-" + name);
    }

    /** The trip begun and him found, his guard up: what every run of one part of the fight starts with. */
    private static List<Step> found() {
        return new ArrayList<>(List.of(
                act(() -> staged && blocker() == null, 40, mc -> server(mc, p -> {
                    fake("Mohinder").setShiftKeyDown(true);
                    String refused = WayBack.begin(p, true);
                    check(refused == null, "the console starts the trip (" + refused + ")");
                }), null),
                act(() -> stage(WayBack.Stage.THERE), 30, mc -> server(mc, p -> {
                    fake("Mohinder").setShiftKeyDown(false);
                    while (!WayBack.next(p.getServer()).startsWith("The moment is already")) { }
                }), null),
                act(FrozenCityFight::running, 20, onServer(p -> { FrozenCityFight.pause(true); square(p, 5); }), null),
                act(NEXT, 14, sideOn(5, 1.5), "s-guard")));
    }

    /** Only his three cuts left standing in stopped time, from in front as each hangs and lands. */
    private static List<Step> second() {
        List<Step> out = found();
        out.addAll(swing("second", 5, -7.5, 4.5, 8, 20, 28, 36));
        return out;
    }

    private static List<Step> sword() {
        List<Step> out = found();
        out.addAll(swing("movement", 3.2, 5.0, 1.7, 11, 16, 24, 28, 42, 52, 64));
        out.addAll(swing("cadence", 3.2, 5.0, 1.7, 14, 24, 34));
        out.addAll(swing("drawn", 5.5, -6.0, 1.8, 13, 19, 25));
        out.addAll(swing("above", 7, -7.5, 2.4, 11, 21, 29));
        out.addAll(swing("circle", 3, 5.5, 2.6, 11, 16));
        out.addAll(swing("backstep", 3, 6.5, 1.7, 6));
        out.addAll(swing("second", 5, -7.5, 4.5, 11, 20, 28));
        out.addAll(List.of(
                // His guard, over the shoulder of someone fighting him: the strip under his bar, then broken.
                act(NEXT, 30, onServer(p -> {
                    square(p, 3);
                    var s = FrozenCityFight.sylar();
                    for (int i = 0; i < 3; i++) s.hurt(s.damageSources().playerAttack(fake("Claire")), 60);
                }), null),
                act(NEXT, 4, mc -> { sideOn(4.5, 1.6).accept(mc); mc.options.hideGui = false; mc.gui.getChat().clearMessages(false); }, "s-guard-worn"),
                act(NEXT, 2, onServer(p -> check(FrozenCityFight.breakGuardNow().startsWith("Sylar's guard breaks"), "the console breaks his guard")), null),
                act(NEXT, 0, mc -> {}, "s-guard-breaks"),
                act(NEXT, 20, mc -> mc.options.hideGui = true, "s-guard-broken-kneeling"),
                // Beaten, and the butterfly effect's own six shots.
                act(NEXT, 60, mc -> server(mc, p -> {
                    square(p, 4);
                    check(FrozenCityFight.pinNow().startsWith("Sylar is down to one hit"), "the console pins Sylar");
                    mc.execute(() -> mc.gui.getChat().clearMessages(false));
                }), null),
                act(NEXT, 16, sideOn(4.5, 1.4), "s-beaten"),
                act(WayBackButterfly::running, 2, mc -> { TempestCamera.fix(null, null); mc.options.hideGui = false; }, null),
                butterfly(26, "the-last-blow"), butterfly(50, "over-him"), butterfly(58, "no"), butterfly(70, "in-the-way"), butterfly(78, "their-own-face"), butterfly(98, "their-hands"), butterfly(124, "fading"),
                butterfly(144, "he-sees"), butterfly(166, "assembling"), butterfly(194, "the-piece"), butterfly(212, "gets-up"), butterfly(234, "laughs"), butterfly(256, "you-idiot"),
                butterfly(280, "wide"), butterfly(302, "alone"), butterfly(314, "folds-away"),
                act(WayBackTheft::running, 6, mc -> server(mc, p -> check(!WayBackButterfly.running() && WayBackPast.walkers() != null, "the theft follows")), null)));
        return out;
    }

    /** The short run (-PwayBackOnly=throw): Claire thrown through the front of a building, twice, from across the road and down it. */
    private static List<Step> thrown() {
        List<Step> out = new ArrayList<>(List.of(
                act(() -> staged && blocker() == null, 40, mc -> server(mc, p -> {
                    fake("Mohinder").setShiftKeyDown(true);
                    String refused = WayBack.begin(p, true);
                    check(refused == null, "the console starts the trip (" + refused + ")");
                }), null),
                act(() -> stage(WayBack.Stage.THERE), 30, mc -> server(mc, p -> {
                    fake("Mohinder").setShiftKeyDown(false);
                    while (!WayBack.next(p.getServer()).startsWith("The moment is already")) { }
                }), null),
                act(FrozenCityFight::running, 20, onServer(p -> FrozenCityFight.pause(true)), null)));
        for (int take = 0; take < 2; take++) {
            int side = take == 0 ? 1 : -1;
            String name = "t" + (take + 1) + "-";
            out.add(act(NEXT, 14, onServer(p -> {
                FrozenCityFight.pause(true);
                fake("Matt").moveTo(FrozenCityGeometry.anchor(1).x, FrozenCityGeometry.anchor(1).y, FrozenCityGeometry.anchor(1).z + 22);
                check(com.jayptucker.heroesevolved.story.sylar.ThrowStage.beside(fake("Claire"), side), "Claire stands near a building");
            }), null));
            out.add(act(NEXT, 2, onServer(p -> check(FrozenCityFight.castNow("throw").startsWith("Sylar winds up"), "the console casts the throw")), null));
            out.add(act(NEXT, 0, mc -> { var c = com.jayptucker.heroesevolved.story.sylar.ThrowStage.camera(side); camera(c[0], c[1]).accept(mc); }, null));
            for (int t : new int[] {12, 21, 25, 29, 34, 40, 48, 60, 95}) {
                out.add(at(() -> com.jayptucker.heroesevolved.story.sylar.ThrowStage.since() >= t - 3, 0, name + String.format("%02d", t)));
            }
            out.add(act(NEXT, 30, mc -> {}, null));
        }
        return out;
    }

    private static long leapt;

    /** The short run (-PwayBackOnly=roof): Sylar goes up onto the roofs as lightning, twice, from across the avenue. */
    private static List<Step> roofs() {
        List<Step> out = new ArrayList<>(List.of(
                act(() -> staged && blocker() == null, 40, mc -> server(mc, p -> {
                    fake("Mohinder").setShiftKeyDown(true);
                    String refused = WayBack.begin(p, true);
                    check(refused == null, "the console starts the trip (" + refused + ")");
                }), null),
                act(() -> stage(WayBack.Stage.THERE), 30, mc -> server(mc, p -> {
                    fake("Mohinder").setShiftKeyDown(false);
                    while (!WayBack.next(p.getServer()).startsWith("The moment is already")) { }
                }), null),
                act(FrozenCityFight::running, 20, onServer(p -> check(FrozenCityFight.nextPhase().startsWith("Sylar goes to phase 2"), "the console takes him down the avenue")), null),
                act(() -> FrozenCityFight.phase() == 2, 30, onServer(p -> FrozenCityFight.pause(true)), null)));
        for (int take = 0; take < 2; take++) {
            int side = take == 0 ? 1 : -1;
            out.add(act(NEXT, 10, mc -> { Vec3 s = sylarAt(); clearView(mc, s.add(0, 7, 0), s.add(side * 5, 2.4, 19), s.add(side * -5, 2.4, 19), s.add(side * 5, 2.4, -19), s.add(side * -5, 2.4, -19)); }, null));
            out.add(act(NEXT, 0, mc -> { leapt = Long.MAX_VALUE; server(mc, p -> { check(FrozenCityFight.castNow("roof").startsWith("Sylar winds up"), "the console casts the leap"); leapt = p.level().getGameTime(); }); }, null));
            for (int t : new int[] {8, 16, 20, 23, 26, 29, 32, 36, 44}) out.add(at(() -> mc().level.getGameTime() >= leapt + t, 0, "r" + (take + 1) + "-" + String.format("%02d", t)));
            out.add(act(NEXT, 30, onServer(p -> { FrozenCityFight.staggerNow(); FrozenCityFight.pause(true); }), null));
        }
        return out;
    }

    private static final List<Step> STEPS = switch (System.getProperty("heroes.preview.timetrip.only", "")) {
        case "sword" -> sword();
        case "throw" -> thrown();
        case "roof" -> roofs();
        case "second" -> second();
        default -> FULL;
    };
    private static final int PHOTOS = (int) STEPS.stream().filter(s -> s.shot() != null).count();

    private static Minecraft mc() { return Minecraft.getInstance(); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(10);
            mc.options.fov().set(78);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("WayBack-" + System.currentTimeMillis(),
                    new LevelSettings("Way Back preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(11L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        var server = mc.getSingleplayerServer();
        worldTicks++;
        if (worldTicks == 5) server(mc, PrologueService::skip);
        var city = server.getLevel(TimeIntroService.DIMENSION);
        if (!asked && worldTicks > 240 && city != null && FractureCity.get(city).ready()) {
            asked = true;
            System.out.println(TAG + " the city stands at " + worldTicks);
            server(mc, WayBackPreview::stage);
        }
        if (worldTicks > LIMIT) {
            PreviewQuiet.report(TAG + " FAIL stalled at step " + step + " (stage " + WayBack.stage() + ")");
            PreviewQuiet.quit();
            return;
        }
        if (!staged) return;
        if (shot != null) {
            if (worldTicks >= shotAt) { pending = shot; shot = null; }
            return;
        }
        if (step >= STEPS.size()) {
            if (pending == null && ++step > STEPS.size() + 10) finish();
            return;
        }
        Step s = STEPS.get(step);
        if (stepAt < 0) {
            if (!s.ready().getAsBoolean()) {
                if (waitFrom < 0) waitFrom = worldTicks;
                int waited = worldTicks - waitFrom;
                if (waited > 0 && waited % 40 == 0) System.out.println(TAG + " waiting at step " + step + ": " + state(mc));
                // The first step waits out the bunker's wake-up on its own clock (blocker()); the rest should come quickly.
                if (step > 0 && waited > STEP_LIMIT) {
                    PreviewQuiet.report(TAG + " FAIL step " + step + " never became ready in " + STEP_LIMIT / 20 + " s: " + state(mc));
                    failed = true;
                    finish();
                }
                return;
            }
            waitFrom = -1;
            stepAt = worldTicks;
        }
        if (worldTicks - stepAt < s.delay()) return;
        if (s.act() != null) s.act().accept(mc);
        if (s.shot() != null) { shotAt = worldTicks + 3; shot = s.shot() + ".png"; }
        step++;
        stepAt = -1;
        System.out.println(TAG + " step " + step + " stage " + WayBack.stage());
    }

    /** Where everyone is, for a step that waits too long. */
    private static String state(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        ServerPlayer p = server == null || mc.player == null ? null : server.getPlayerList().getPlayer(mc.player.getUUID());
        return "client in " + (mc.level == null ? "nothing" : mc.level.dimension().location().getPath())
                + (mc.screen == null ? "" : " behind " + mc.screen.getClass().getSimpleName())
                + "; server " + (p == null ? "has no player" : where(p) + " as " + p.gameMode.getGameModeForPlayer().getName()
                + (VibeVisions.watching(p) ? ", in a vision" : ", not in a vision"))
                + "; staging " + WayBackVision.staging() + ", trip " + WayBack.stage();
    }

    private static void finish() {
        boolean pass = !failed && photos >= PHOTOS;
        if (photos < PHOTOS) PreviewQuiet.report(TAG + " FAIL only " + photos + " of " + PHOTOS + " photos");
        System.out.println(TAG + "_RESULT " + (pass ? "PASS" : "FAIL") + ": " + photos + " photos");
        PreviewQuiet.quit();
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println(TAG + " capture " + pending);
        } catch (Exception ex) {
            PreviewQuiet.report(TAG + " FAIL capture " + pending + ": " + ex);
        }
        pending = null;
    }

}
