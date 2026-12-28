package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.combat.duel.Duel;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Photographs Sylar's Inheritance: every move he has, from the side, with a real player in front of him, at its coil, its
 * blow and what it leaves; his guard breaking, his second taken back and his earlier second; and both changes of phase.
 * {@code -PinheritOnly=talons,flay} takes only those. Test driver, never ships.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class InheritancePreview {
    private static final String TAG = "INHERIT";
    /** Where he stands for his photographs: open ground off the axes the altars stand on, and the way the player is from him. */
    private static final Vec3 STAGE = new Vec3(13.5, 0, 13.5), OUT = new Vec3(1, 0, -1).normalize(), IN = new Vec3(-1, 0, -1).normalize();
    private static boolean started;
    private static int startup, age;
    private static String capture;

    /** From where a shot is taken: how far to the side, how high, how far along from him to the player, and how high it looks. */
    private record Cam(double side, double up, double along, double lift) {}
    private interface Act { void run(EndBattle.Encounter e, Inheritance f, ServerPlayer p); }
    /** One scene: its name, its phase, how far off the player stands, its camera, how it starts, and when it is photographed. */
    private record Shot(String id, int phase, double off, Cam cam, Act start, int... at) {}
    private static final Cam NEAR = new Cam(6.4, 2.1, 1.7, 1.1), MID = new Cam(9.5, 3.2, 3.2, 1.5), WIDE = new Cam(16, 6.5, 4, 2.2), FAR = new Cam(34, 15, 2, 5);

    private static Shot move(String id, int phase, double off, Cam cam, int... at) {
        return new Shot(id, phase, off, cam, (e, f, p) -> InheritanceMoves.begin(f, p, InheritanceMoves.byId(id)), at);
    }
    private static final List<Shot> SHOTS = new ArrayList<>(List.of(
            new Shot("stance", 1, 5, NEAR, (e, f, p) -> {}, 20),
            new Shot("front", 1, 9, new Cam(2.2, 1.5, 4.6, 1.3), (e, f, p) -> {}, 20),
            move("talons", 1, 3.6, NEAR, 8, 13, 15, 26, 29, 44, 54, 57, 64),
            move("flay", 1, 3.6, NEAR, 9, 13, 22, 33, 48, 57, 60),
            move("pounce", 1, 9, MID, 10, 20, 26, 29, 33, 42, 45),
            move("tail", 1, 4, NEAR, 9, 15, 17, 30, 38, 40),
            move("rend", 1, 9, MID, 12, 22, 27, 32, 44),
            move("throat", 1, 5.5, new Cam(9, 3, 6.5, 1.5), 12, 19, 23, 40, 60, 80, 87),
            move("second", 1, 14, MID, 5, 12, 18, 26),
            new Shot("haul", 1, 8, WIDE, (e, f, p) -> { p.getAbilities().mayfly = p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo(p.serverLevel(), p.getX(), p.getY() + 11, p.getZ(), p.getYRot(), 20); InheritanceMoves.begin(f, p, InheritanceMoves.byId("haul")); }, 12, 22, 28, 34, 38),
            new Shot("echo", 1, 3.6, MID, (e, f, p) -> { e.still(false); f.echoAt = 0; InheritanceMoves.begin(f, p, InheritanceMoves.TALONS); }, 96, 106, 114, 122, 150, 158),
            new Shot("guard", 1, 3.6, NEAR, (e, f, p) -> { e.still(false); f.wear(1); }, 3, 8, 40, 76, 82),
            new Shot("catch", 1, 9, MID, (e, f, p) -> { e.still(false); InheritanceGifts.volley(f, p, 6); }, 5, 9, 16, 24, 34, 37, 39, 42, 46),
            new Shot("bullets", 1, 9, NEAR, (e, f, p) -> { e.still(false); bullets(f, p); }, 8, 16, 28, 35, 37),
            move("hurl", 1, 11, MID, 5, 12, 20, 25, 28, 32, 36, 45, 63, 70),
            new Shot("hurled", 1, 11, MID, (e, f, p) -> InheritanceMoves.begin(f, p, InheritanceMoves.byId("hurl")), 24, 27, 31, 34, 38),
            new Shot("siphon", 1, 6, MID, (e, f, p) -> { charge = 100_000; InheritanceMoves.begin(f, p, InheritanceMoves.byId("siphon")); }, 8, 18, 28, 31, 33, 38, 46, 52, 58, 66, 90),
            // Three friends in the fight with the player: he flickers between three places, all of him mock them, they fight, one is broken, and the rest go home.
            new Shot("copies", 1, 7, new Cam(12.5, 4.6, 2.4, 1.2), (e, f, p) -> { friends(e, p); e.still(false); f.ticks = Math.max(f.ticks, InheritanceGeometry.COPIES_FROM); InheritanceMoves.begin(f, p, InheritanceMoves.byId("copies")); },
                    4, 8, 13, 17, 21, 24, 27, 30, 33, 36, 40, 45, 48, 54, 60, 66, 72, 78, 83, 85, 88, 93, 99, 104, 112, 124, 140, 150, 171, 174, 180, 201, 204, 208),
            // From in front of him, a little above: the clocks on the ground, and what every one of them does.
            new Shot("mock", 1, 7, new Cam(7.2, 2.9, 2.2, .9), (e, f, p) -> { friends(e, p); f.told.remove("say.copies"); p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(20); p.setHealth(20); f.otherHandAt = f.ticks + 400; e.still(false); f.ticks = Math.max(f.ticks, InheritanceGeometry.COPIES_FROM); InheritanceMoves.begin(f, p, InheritanceMoves.byId("copies")); },
                    7, 12, 16, 20, 25, 28, 31, 34, 37, 41, 46, 50, 55, 58, 62, 68, 74, 80, 84, 86, 90, 97, 103, 108),
            new Shot("hand", 1, 5, new Cam(12.5, 4.6, 2.4, 1.2), (e, f, p) -> { friends(e, p); e.still(false); f.otherHandAt = 0; f.ready.put("copies", f.ticks + 9999); InheritanceMoves.begin(f, p, InheritanceMoves.TALONS); }, 8, 20, 30, 34, 38, 44, 60, 80),
            // What he does about a crowd: a line through each of them at once, and the power drawn out of one of them (from the side, and as they see it).
            new Shot("finger", 1, 7, new Cam(13.5, 6.4, 2, .8), (e, f, p) -> { friends(e, p); e.still(false); f.otherHandAt = f.ticks + 400; InheritanceMoves.begin(f, p, InheritanceMoves.byId("finger")); }, 4, 10, 17, 22, 24, 26, 30, 38, 41, 43),
            new Shot("finger_near", 1, 7, new Cam(4.6, 1.9, 1.2, 1.3), (e, f, p) -> { friends(e, p); e.still(false); f.otherHandAt = f.ticks + 400; InheritanceMoves.begin(f, p, InheritanceMoves.byId("finger")); }, 6, 14, 22, 24, 25, 40, 42),
            new Shot("hunger", 1, 7, new Cam(10.5, 3.6, 3, 1.3), (e, f, p) -> hunger(e, f, p), 6, 14, 22, 28, 44, 62, 84, 102, 106, 109, 114, 124),
            new Shot("hunger_eyes", 1, 7, new Cam(0, 0, 0, 0), (e, f, p) -> hunger(e, f, p), 14, 28, 62, 102, 107, 112, 130),
            new Shot("hunger_cut", 1, 7, new Cam(10.5, 3.6, 3, 1.3), (e, f, p) -> hunger(e, f, p), 58, 62, 64, 68, 76),
            // The end of his reveal: two of the three friends and the player wear a charge, and Cam doesn't.
            new Shot("free", 1, 7, new Cam(12.5, 4.6, 2.4, 1.2), InheritancePreview::free, 6, 12, 18, 40, 47, 50, 53, 56, 66, 80, 96, 103, 107, 111, 114, 116, 119, 126, 150, 182, 192, 204),
            // All he says when he shows himself, line by line, and then what he does about their suits: real MekaSuits, with Mekanism's jar in the run.
            new Shot("reveal", 1, 7, new Cam(6.4, 2.7, 3.2, 1.35), InheritancePreview::reveal, spoken()),
            new Shot("free_near", 1, 7, new Cam(4.2, 1.9, 1.4, 1.2), InheritancePreview::free, 30, 42, 50, 54, 60, 84, 104, 109, 113, 115, 117, 122, 135, 165),
            new Shot("free_eyes", 1, 7, new Cam(0, 0, 0, 0), InheritancePreview::free, 6, 12, 47, 53, 58, 80, 103, 115, 126),
            new Shot("grounded", 1, 5, NEAR, (e, f, p) -> { e.still(true); f.supercharge(InheritanceGeometry.supercharged(4)); }, 6, 20, 32, 34, 36, 40, 46, 56),
            new Shot("altar", 1, 5, WIDE, (e, f, p) -> e.overloaded(0, p), 6, 16, 40),
            new Shot("change2", 2, 7, NEAR, null, 14, 26, 31, 35, 44, 60),
            new Shot("wings", 2, 5, MID, (e, f, p) -> {}, 20),
            new Shot("copies2", 2, 7, new Cam(13.5, 5.2, 2.4, 1.2), (e, f, p) -> { friends(e, p); e.still(false); f.ticks = Math.max(f.ticks, InheritanceGeometry.COPIES_FROM); InheritanceMoves.begin(f, p, InheritanceMoves.byId("copies")); }, 12, 20, 28, 36, 40, 47, 60, 75, 84, 98, 115, 130),
            move("scissors", 2, 5.5, MID, 12, 22, 25, 28, 38, 42),
            move("stoop", 2, 9, WIDE, 8, 20, 34, 48, 61, 64, 68, 74),
            move("breath", 2, 8, MID, 14, 26, 34, 48, 62, 76, 110),
            move("cocoon", 2, 6, MID, 10, 20, 90, 150, 163, 167),
            move("towerfall", 2, 10, FAR, 12, 26, 36, 42, 58, 70, 100),
            new Shot("returned", 2, 10, WIDE, (e, f, p) -> InheritanceMoves.begin(f, p, InheritanceMoves.TOWERFALL), 24, 29, 33, 36, 44),
            new Shot("undo", 2, 5, MID, (e, f, p) -> f.wear(1), 6, 18, 30, 37),
            new Shot("change3", 3, 8, FAR, null, 12, 30, 46, 62, 80, 100, 119, 130),
            new Shot("ribs", 3, 8, new Cam(26, 5, 0, 8), (e, f, p) -> {}, 20),
            move("talons", 3, 3.6, WIDE, 45, 78, 92, 102, 106, 112),
            move("tail", 3, 4, WIDE, 62, 78, 86, 90),
            move("flay", 3, 4, WIDE, 92, 106, 116, 121, 126),
            move("endings", 3, 9, new Cam(24, 10, 0, 8), 12, 40, 80, 118, 131, 136, 146),
            new Shot("cover", 3, 9, new Cam(0, 0, 0, 0), (e, f, p) -> {
                var pile = f.piles.isEmpty() ? null : f.piles.getFirst();
                if (pile != null) { Vec3 out = Duel.flat(pile.at().subtract(f.anchor())), at = pile.at().add(out.scale(2.4)); p.teleportTo(p.serverLevel(), at.x, f.stand(at.x, at.y + 3, at.z), at.z, 0, 0); }
                InheritanceMoves.begin(f, p, InheritanceMoves.byId("endings"));
            }, 60, 125, 131)
    ));
    private static int shot = -1, clock, last;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("age " + age + " shot " + shot, () -> task.accept(server.getPlayerList().getPlayer(id))));
    }
    private static void look(Cam c, Vec3 him) {
        Vec3 mid = him.add(OUT.scale(c.along)), from = mid.add(IN.scale(c.side)).add(0, c.up, 0);
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(from, mid.add(0, c.lift, 0));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.inherit")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.options.fov().set(70);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Inherit-" + System.currentTimeMillis(),
                    new LevelSettings("Inheritance Preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false), a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 104) server(PrologueService::skip);
        if (age == 110) {
            mc.options.hideGui = false;
            mc.options.guiScale().set(2);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            String only = System.getProperty("heroes.preview.inherit.only", "");
            if (!only.isBlank()) {
                var wanted = List.of(only.split(","));
                int needs = SHOTS.stream().filter(s -> wanted.contains(s.id)).mapToInt(Shot::phase).max().orElse(1);
                // A change of phase is taken on the way to anything after it.
                SHOTS.removeIf(s -> !wanted.contains(s.id) && !(s.start == null && s.phase <= needs));
            }
            server(InheritancePreview::stage);
        }
        if (age < 230) { if (age > 130) look(MID, at(13.5, 13.5)); return; }
        run();
    }
    private static Vec3 at(double x, double z) {
        double y = Minecraft.getInstance().level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
        return new Vec3(x, y, z);
    }

    private static void run() {
        if (shot < 0 || clock > last + 14) {
            shot++;
            clock = 0;
            if (shot >= SHOTS.size()) { PreviewQuiet.quit(); return; }
            Shot s = SHOTS.get(shot);
            last = 0;
            for (int at : s.at) last = Math.max(last, at);
            Vec3 him = at(STAGE.x, STAGE.z);
            if (s.id.equals("cover")) him = him.add(0, 0, 0);
            if (s.id.endsWith("_eyes")) { TempestCamera.fix(null, null); Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); }
            else look(s.cam.side == 0 ? new Cam(17, 6, 0, 2) : s.cam, s.phase == 3 && (s.id.equals("endings") || s.id.equals("ribs") || s.id.equals("cover")) ? at(.5, 6.5) : him);
            server(p -> { var e = EndBattle.current(); prepare(e, p, s); });
            return;
        }
        clock++;
        Shot s = SHOTS.get(shot);
        if (clock == 6) server(p -> {
            var e = EndBattle.current();
            if (s.start != null) s.start.run(e, e.duel, p);
            else { e.sylar.setHealth(e.sylar.getMaxHealth() * (s.phase == 2 ? .6F : .3F)); e.phaseChange(); }
        });
        if (s.id.equals("copies") && clock == 6 + 170) server(p -> { var e = EndBattle.current(); if (!e.duel.copies.isEmpty()) InheritanceCopies.shatter(e.duel.copies.getFirst(), true); });
        if (s.id.equals("copies") && clock == 6 + 200) server(p -> { for (var c : List.copyOf(EndBattle.current().duel.copies)) c.home(); });
        if (s.id.equals("reveal") && clock == last + 5) server(p -> { for (ServerPlayer q : EndBattle.current().fighters()) PreviewQuiet.report("INHERIT_reveal after: " + left(q)); });
        if (s.id.equals("hunger_cut") && clock == 6 + 60) server(p -> { var e = EndBattle.current(); for (var q : List.copyOf(FRIENDS)) { e.sylar.invulnerableTime = 0; e.sylar.hurt(q.damageSources().playerAttack(q), 20); } });
        if (s.id.equals("grounded") && clock == 6 + 30) server(p -> EndBattle.current().duel.wear(1));
        if (s.id.startsWith("free") && clock == last + 5) server(p -> PreviewQuiet.report("INHERIT_" + s.id + " " + CELLS.values() + " " + EndBattle.status(p.getServer())));
        if ((s.id.startsWith("copies") || s.id.equals("mock") || s.id.startsWith("free") || s.id.equals("reveal") || s.id.equals("hand") || crowd(s)) && clock > 6) server(p -> keep(EndBattle.current()));
        if (s.id.equals("returned") && clock == 6 + 26) server(p -> { var f = EndBattle.current().duel; for (var stone : List.copyOf(f.stones)) f.turnStone(stone, p, 1); });
        if (s.id.equals("hurled") && clock == 6 + 26) server(p -> { var f = EndBattle.current().duel; for (var rock : List.copyOf(f.rocks)) InheritanceGifts.turn(f, rock, p, 1); });
        if ((s.id.equals("catch") || s.id.equals("bullets") || s.id.equals("siphon")) && clock == last + 5) server(p -> PreviewQuiet.report("INHERIT_" + s.id + " health " + p.getHealth() + " charge " + charge + " " + EndBattle.sylarStatus()));
        if (s.id.equals("stance") && clock == 6) server(p -> EndBattle.current().duel.wear(.5F));
        for (int at : s.at) if (clock == 6 + at) capture = String.format("%02d-%s-p%d-%03d.png", shot, s.id, s.phase, at);
        if (clock % 5 == 0) server(p -> { if (clock < 8 || !s.id.equals("catch") && !s.id.equals("bullets")) p.setHealth(p.getMaxHealth()); p.clearFire(); aside(p); });
    }

    private static boolean crowd(Shot s) { return s.id.startsWith("finger") || s.id.startsWith("hunger"); }
    private static void hunger(EndBattle.Encounter e, Inheritance f, ServerPlayer p) {
        friends(e, p);
        e.still(false);
        e.suppressed.clear();
        f.otherHandAt = f.ticks + 400;
        InheritanceMoves.begin(f, p, InheritanceMoves.byId("hunger"));
    }

    /** Three others in the fight, wherever a photograph wants a party; they stand where they are put. */
    private static final List<ServerPlayer> FRIENDS = new ArrayList<>();
    private static final double[][] PLACES = {{-5, 4}, {5.5, 5}, {1, -6.5}};
    private static Vec3 place(EndBattle.Encounter e, int i) {
        Vec3 at = STAGE.add(OUT.scale(PLACES[i][1])).add(IN.scale(PLACES[i][0]));
        return new Vec3(at.x, EndGeometry.waveHeight(e.level, at.x, at.z, e.data.floor), at.z);
    }
    private static void friends(EndBattle.Encounter e, ServerPlayer p) {
        friends(e, p, List.of(place(e, 0), place(e, 1), place(e, 2)));
        keep(e);
    }
    /** The same three at {@code places}, all in charged suits (the Dragon's photographs use them too). */
    static List<ServerPlayer> friends(EndBattle.Encounter e, ServerPlayer p, List<Vec3> places) {
        for (int i = FRIENDS.size(); i < 3; i++) {
            var q = new net.neoforged.neoforge.common.util.FakePlayer(e.level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(("friend" + i).getBytes()), List.of("Ada", "Ben", "Cam").get(i)));
            q.setGameMode(GameType.SURVIVAL);
            q.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
            PlayerProgressionService.setPowerLevel(q, 20);
            q.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
            q.setHealth(400);
            q.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            q.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            q.setPos(places.get(i));
            p.connection.send(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(q)));
            e.level.addNewPlayer(q);
            FRIENDS.add(q);
        }
        for (int i = 0; i < 3; i++) { FRIENDS.get(i).setPos(places.get(i)); e.join(FRIENDS.get(i)); }
        charge = 100_000;
        return FRIENDS;
    }
    /** From just after he steps out of the shell: when each line has been said, and then through the bolts, the charge and the last line. */
    private static int[] spoken() {
        List<Integer> at = new ArrayList<>();
        int from = EndGeometry.SYLAR_AT + 1;
        for (int i = 0; i < EndGeometry.REVEAL_AT.length; i++) at.add((i + 1 < EndGeometry.REVEAL_AT.length ? i == 3 ? EndGeometry.ARRIVAL_AT : EndGeometry.REVEAL_AT[i + 1] : EndGeometry.CHANGE_TICKS) - 6 - from);
        at.add(EndGeometry.REVEAL_AT[4] - 6 - from);
        int free = EndGeometry.CHANGE_TICKS - from;
        for (int t : new int[]{EndGeometry.FREE_REACH - 4, EndGeometry.FREE_BOLT + 4, 85, EndGeometry.FREE_DRY - 3, EndGeometry.FREE_BURST + 3, EndGeometry.FREE_LINE + 50}) at.add(free + t);
        return at.stream().sorted().mapToInt(i -> i).toArray();
    }
    /** A whole MekaSuit, full, as its own charger would fill it; false where Mekanism isn't in the run. */
    private static boolean mekasuit(ServerPlayer p) {
        for (var piece : java.util.Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD, "helmet", net.minecraft.world.entity.EquipmentSlot.CHEST, "bodyarmor",
                net.minecraft.world.entity.EquipmentSlot.LEGS, "pants", net.minecraft.world.entity.EquipmentSlot.FEET, "boots").entrySet()) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse("mekanism:mekasuit_" + piece.getValue())).orElse(null);
            if (item == null) return false;
            var stack = new ItemStack(item);
            var cell = stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM);
            for (int i = 0; i < 20_000 && cell.receiveEnergy(Integer.MAX_VALUE, false) > 0; i++) ;
            p.setItemSlot(piece.getKey(), stack);
        }
        return true;
    }
    /** What is left in everything {@code p} wears, of what it holds. */
    private static String left(ServerPlayer p) {
        StringBuilder out = new StringBuilder(p.getScoreboardName());
        for (ItemStack worn : p.getArmorSlots()) {
            var cell = worn.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM);
            if (cell != null) out.append(' ').append(worn.getItem()).append(' ').append(cell.getEnergyStored()).append('/').append(cell.getMaxEnergyStored());
        }
        return out.toString();
    }
    private static void reveal(EndBattle.Encounter e, Inheritance f, ServerPlayer p) {
        change(e, p);
        for (ServerPlayer q : List.of(p, FRIENDS.get(0), FRIENDS.get(1))) if (!mekasuit(q)) PreviewQuiet.report("INHERIT_reveal: no Mekanism in this run (-Pterralith=<a folder with its jar>)");
        for (ServerPlayer q : e.fighters()) PreviewQuiet.report("INHERIT_reveal before: " + left(q));
    }
    /** Back to the last moment of what he says when he shows himself, with charged suits in front of him. */
    private static void free(EndBattle.Encounter e, Inheritance f, ServerPlayer p) {
        change(e, p);
        if (!e.toFreeEnergy()) PreviewQuiet.report("INHERIT_free: nobody is wearing a charge");
    }
    /** He has just stepped out of the shell, and hasn't said a word. */
    private static void change(EndBattle.Encounter e, ServerPlayer p) {
        friends(e, p);
        CELLS.clear();
        e.suits.clear();
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(20);
        p.displayClientMessage(net.minecraft.network.chat.Component.empty(), true);
        FRIENDS.get(2).setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        e.duel.end();
        e.duel = null;
        e.still(false);
        e.sylar.supercharged(false);
        e.sylar.swing(com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing.NONE, 0);
        e.stage = EndBattle.CHANGE;
        e.returning = false;
        e.lay = e.sylar.position();
        e.stageAge = EndGeometry.SYLAR_AT + 1;
        e.updateBar();
    }
    private static void keep(EndBattle.Encounter e) {
        for (int i = 0; i < FRIENDS.size(); i++) {
            ServerPlayer q = FRIENDS.get(i);
            Vec3 at = place(e, i), way = e.sylar.position().subtract(at);
            if (q.position().distanceTo(at) > 1.5) q.teleportTo(at.x, at.y, at.z);
            q.setPos(at);
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            q.setYRot(yaw); q.setYHeadRot(yaw); q.yBodyRot = yaw;
            q.setHealth(q.getMaxHealth());
        }
    }

    /** What a suit in a mod like Mekanism would answer with: the iron chestplate worn here holds this much. */
    private static int charge;
    /** One of them, full. */
    static ItemStack charged() { charge = 100_000; return new ItemStack(Items.IRON_CHESTPLATE); }
    /** What each of them has left, once anything has been taken out of it. */
    private static final java.util.Map<ItemStack, Integer> CELLS = java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<>());
    @SubscribeEvent public static void suit(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        if (!Boolean.getBoolean("heroes.preview.inherit") && !Boolean.getBoolean("heroes.preview.seal") && !Boolean.getBoolean("heroes.preview.charged")) return;
        event.registerItem(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM, (stack, none) -> new net.neoforged.neoforge.energy.EnergyStorage(100_000, 100_000, 100_000, CELLS.getOrDefault(stack, charge)) {
            @Override public int extractEnergy(int most, boolean pretend) { int took = super.extractEnergy(most, pretend); if (!pretend) CELLS.put(stack, energy); return took; }
        }, Items.IRON_CHESTPLATE);
    }
    /** A burst from a rifle: eight of TaCZ's own bullets, on their way to him. */
    private static void bullets(Inheritance f, ServerPlayer p) {
        Vec3 from = p.getEyePosition().add(0, -.2, 0), at = f.body.getBoundingBox().getCenter();
        for (int i = 0; i < 8; i++) {
            if (!(com.jayptucker.heroesevolved.weapons.PowerWeapons.testBullet(f.level, 0) instanceof net.minecraft.world.entity.projectile.Projectile b)) return;
            Vec3 way = at.subtract(from).normalize();
            b.setPos(from.subtract(way.scale(i * 2)));
            b.setOwner(p);
            b.setDeltaMovement(way.scale(6));
            f.level.addFreshEntity(b);
        }
    }

    /** Everything of the last scene put away; he and the player where this one wants them. */
    private static void prepare(EndBattle.Encounter e, ServerPlayer p, Shot s) {
        if (e.duel == null) e.beginSylar();
        Inheritance f = e.duel;
        f.supercharge = 1;
        e.sylar.supercharged(false);
        f.cancel();
        f.endEcho();
        f.aloft = f.diveAge = f.cocoon = f.ending = f.undoing = f.falling = -1;
        f.broken = f.reeling = f.recover = 0;
        f.stance = 0;
        f.showStance(0);
        f.rocks.clear(); f.chargedUntil = 0;
        f.stones.clear(); f.burns.clear(); f.furrows.clear();
        if (s.phase < 3) f.clearPiles();
        f.ghost = null;
        f.rest = 1_000_000;
        f.echoAt = 1_000_000;
        f.tornUntil = 0;
        f.undone = !s.id.equals("undo");
        f.ready.clear();
        f.body.setNoGravity(false);
        f.place(new Vec3(STAGE.x, f.stand(STAGE.x, e.data.floor + 14, STAGE.z), STAGE.z));
        f.face(OUT);
        Vec3 at = STAGE.add(OUT.scale(s.off));
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        float yaw = (float) Math.toDegrees(Math.atan2(OUT.x, -OUT.z));
        p.teleportTo(p.serverLevel(), at.x, f.stand(at.x, e.data.floor + 14, at.z), at.z, yaw, 0);
        p.setDeltaMovement(Vec3.ZERO);
        e.still(true);
        e.broadcast();
    }

    private static void stage(ServerPlayer p) {
        CryoChamberService.release(p);
        // The story comes first: until Claire is home the End sends anyone who isn't in creative back out of it.
        com.jayptucker.heroesevolved.story.claire.ClaireData.get(p.getServer()).freedOffstage();
        EndBattle.reset(p.getServer(), false);
        p.removeAllEffects();
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TELEKINESIS_ID));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TELEKINESIS_ID));
        PlayerProgressionService.setPowerLevel(p, 20);
        PlayerPowerSyncService.sync(p);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
        p.setHealth(400);
        p.getInventory().setItem(0, new ItemStack(Items.NETHERITE_SWORD));
        p.getInventory().selected = 0;
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        var level = p.getServer().getLevel(Level.END);
        EndScenery.hold(level);
        p.teleportTo(level, 17, 72, 21, 0, 0);
        p.setGameMode(GameType.SURVIVAL);
        var fight = level.getDragonFight();
        var access = (EndFightAccess) fight;
        access.heroes$needsScan(false);
        access.heroes$dragonKilled(false);
        for (Entity entity : java.util.stream.StreamSupport.stream(level.getAllEntities().spliterator(), false).toList()) if (entity instanceof EnderDragon) entity.discard();
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        dragon.setPos(.5, 89, .5);
        dragon.setDragonFight(fight);
        access.heroes$dragonUUID(dragon.getUUID());
        level.addFreshEntity(dragon);
        var e = EndBattle.begin(dragon, List.of(p));
        e.unmasked(new Vec3(0, 64, 0));
        e.beginSylar();
        e.still(true);
        e.duel.rest = 1_000_000;
        e.duel.echoAt = 1_000_000;
        p.teleportTo(level, 17, e.duel.stand(17, e.data.floor + 14, 17), 17, 0, 0);
        level(level, e.duel);
        p.teleportTo(level, 17, e.duel.stand(17, e.data.floor + 14, 17), 17, 0, 0);
        PreviewQuiet.report("INHERIT_STAGE " + p.position() + " altars " + e.data.anchors + " " + EndBattle.sylarStatus());
    }

    /** The island steps down a block across the stage, which hides everyone's feet from the camera: made flat, for the photographs only. */
    private static void level(net.minecraft.server.level.ServerLevel level, Inheritance f) {
        int y = (int) Math.round(f.stand(STAGE.x, f.anchor().y + 14, STAGE.z)) - 1;
        for (int x = -17; x <= 17; x++) for (int z = -17; z <= 17; z++) {
            if (x * x + z * z > 289) continue;
            int bx = (int) Math.floor(STAGE.x) + x, bz = (int) Math.floor(STAGE.z) + z;
            for (int by = y - 3; by <= y + 5; by++) {
                var at = new net.minecraft.core.BlockPos(bx, by, bz);
                var was = level.getBlockState(at);
                if (by <= y && (was.isAir() || !was.is(net.minecraft.world.level.block.Blocks.END_STONE) && by < y)) level.setBlock(at, net.minecraft.world.level.block.Blocks.END_STONE.defaultBlockState(), 3);
                else if (by > y && was.is(net.minecraft.world.level.block.Blocks.END_STONE)) level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }
    /** Peter and Claire fight on, but behind the camera. */
    private static void aside(ServerPlayer p) {
        Vec3 off = STAGE.add(IN.scale(26));
        for (var c : p.serverLevel().getEntitiesOfClass(com.jayptucker.heroesevolved.story.companion.CompanionEntity.class, p.getBoundingBox().inflate(80)))
            if (c.position().subtract(STAGE).dot(IN) < 18) c.teleportTo(off.x, EndGeometry.waveHeight(p.serverLevel(), off.x, off.z, 64), off.z);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var file = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(file.getParent());
            shot.writeToFile(file);
        } catch (Exception e) { throw new RuntimeException(e); }
        capture = null;
    }
}
