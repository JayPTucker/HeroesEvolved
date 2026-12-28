package com.jayptucker.heroesevolved.endportal;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.hole.PlungeFilm;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.PlungePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.FilmRoll;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The End portal opened by four players' powers in a stronghold's room, one on each side, and everything after
 * (endportal/Plunge): dragged in, the fall through space, the breach over the real End's island, the Dragon speaking, and
 * its fight beginning. Photographs every few ticks of each part, by that part's own clock, in
 * {@code build/plunge-preview/screenshots/}. {@code -Palone=true}: one player, the offerings already made. {@code -Pfilm=true}: filmed
 * instead, from the last offering to the Dragon's first word, or played for its sound ({@link FilmRoll}: {@code -Plive -Psound -Pwave}).
 * With {@code -Pgreet=true} the film is only from the Dragon's coming down to the first seconds of its fight.
 * Run: {@code ./gradlew runClient --init-script tools/plunge-preview.init.gradle}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class PlungePreview {
    private static final BlockPos CENTER = new BlockPos(150, -58, 150);
    private static final String[] PARTS = {"", "1-pull", "2-space", "3-arrive", "4-greet"};
    /** Ticks between photographs of each part. */
    private static final int[] EVERY = {0, 5, 6, 4, 14};
    private static final int[] STILL = {0, 40, 60, 50, 330};
    private static final List<ServerPlayer> FRIENDS = new ArrayList<>();
    private static boolean started, done;
    private static int startup, age, shotPart, shotAt, waited, fighting;
    private static float from = -1;
    private static String capture;

    /** Filmed; and only what the Dragon says, and the first of the fight. */
    /** {@code -Pstrays=true}, with {@code -Pgreet=true}: {@link #strays}. */
    private static final boolean STRAYS = Boolean.getBoolean("heroes.preview.strays");
    private static int strays;
    private static final boolean FILM = Boolean.getBoolean("heroes.preview.film"), GREET = FILM && Boolean.getBoolean("heroes.preview.greet");

    private static boolean on() { return Boolean.getBoolean("heroes.preview.plunge"); }

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("plunge", () -> task.accept(server.getPlayerList().getPlayer(id))));
    }

    private static void power(ServerPlayer p, ResourceLocation power) {
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(power));
        p.setData(ModDataAttachments.PLAYER_UNLIMITED_ENERGY, false);
        PlayerProgressionService.setPowerLevel(p, 16);
        PlayerEnergyService.restore(p, 999);
        PlayerPowerSyncService.sync(p);
        PlayerEnergyService.sendNow(p);
    }

    private static void stand(ServerPlayer p, double x, double y, double z) {
        Vec3 at = Vec3.atBottomCenterOf(CENTER).add(x, y, z), look = PortalGeometry.surface(CENTER).subtract(at.add(0, p.getEyeHeight(), 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z)), pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
        p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, yaw, pitch);
        p.setPos(at);
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.setYHeadRot(yaw);
        p.yBodyRot = yaw;
        p.yBodyRotO = yaw;
        p.setDeltaMovement(Vec3.ZERO);
        p.setOnGround(true);
    }

    private static ServerPlayer friend(ServerPlayer p, String name, ResourceLocation power, double x, double y, double z, Item... worn) {
        var q = new FakePlayer(p.serverLevel(), new GameProfile(UUID.randomUUID(), name));
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        q.connection = new ServerGamePacketListenerImpl(p.getServer(), connection, q, CommonListenerCookie.createInitial(q.getGameProfile(), false)) {
            @Override public boolean hasChannel(ResourceLocation id) { return true; }
            @Override public void send(Packet<?> packet) {}
        };
        power(q, power);
        stand(q, x, y, z);
        for (Item item : worn) q.setItemSlot(item instanceof net.minecraft.world.item.ArmorItem armor ? armor.getEquipmentSlot() : EquipmentSlot.MAINHAND, new ItemStack(item));
        p.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(q)));
        p.serverLevel().addNewPlayer(q);
        FRIENDS.add(q);
        return q;
    }

    /** As a stronghold's: a long stone room, lit by torches, the frame on its step over the floor. */
    private static void room(ServerPlayer p) {
        var world = p.getServer().overworld();
        for (int x = 8; x <= 10; x++) for (int z = 8; z <= 10; z++) world.setChunkForced(x, z, true);
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) for (int y = -2; y <= 7; y++) {
            boolean wall = Math.abs(x) == 9 || Math.abs(z) == 9 || y == -2 || y == 7;
            boolean step = y == -1 && Math.max(Math.abs(x), Math.abs(z)) <= 3;
            int n = Math.floorMod(x * 31 + z * 17 + y * 7, 11);
            world.setBlock(CENTER.offset(x, y, z), (wall || step ? n < 2 ? Blocks.CRACKED_STONE_BRICKS : n < 5 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS : Blocks.AIR).defaultBlockState(), 2);
        }
        for (int side = 0; side < 4; side++) for (int i = -5; i <= 5; i += 5) {
            BlockPos at = switch (side) { case 0 -> CENTER.offset(8, 1, i); case 1 -> CENTER.offset(-8, 1, i); case 2 -> CENTER.offset(i, 1, 8); default -> CENTER.offset(i, 1, -8); };
            world.setBlock(at.below(2), Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
            world.setBlock(at.below(), Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
            world.setBlock(at, Blocks.LANTERN.defaultBlockState(), 2);
        }
        for (BlockPos at : PortalGeometry.frames(CENTER)) world.setBlock(at, Blocks.END_PORTAL_FRAME.defaultBlockState()
                .setValue(EndPortalFrameBlock.HAS_EYE, true).setValue(EndPortalFrameBlock.FACING, PortalGeometry.facing(at.subtract(CENTER))), 3);
        world.setDayTime(6000);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(12);
            mc.options.guiScale().set(FILM ? 0 : 3);
            if (FILM) mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
            mc.options.fov().set(70);
            mc.resizeDisplay();
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Plunge-" + System.currentTimeMillis(),
                    new LevelSettings("Plunge Preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age < 400 && age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        boolean alone = Boolean.getBoolean("heroes.preview.alone");
        switch (age) {
            case 104 -> server(PrologueService::skip);
            case 120 -> server(p -> {
                CryoChamberService.release(p);
                ClaireStory.storyDone(p.getServer());
                room(p);
                p.setGameMode(GameType.SURVIVAL);
                p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                power(p, ModAbilities.PYROKINESIS_ID);
                stand(p, 0, 1, -2);
            });
            case 160 -> server(p -> {
                if (alone) return;
                friend(p, "Morgan", ModAbilities.ELECTROKINESIS_ID, 2, 1, 0, Items.LEATHER_CHESTPLATE);
                friend(p, "Ash", ModAbilities.TIME_MANIPULATION_ID, 0, 1, 2, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_SWORD);
                friend(p, "Robin", ModAbilities.CRYOKINESIS_ID, -2, 1, 0, Items.GOLDEN_HELMET, Items.IRON_LEGGINGS);
            });
            // (The server is let off the ticks it fell behind by, and from here the film's clock is the game's.)
            case 180 -> { if (FILM) server(p -> FilmRoll.level(p.getServer())); }
            case 190 -> { if (FILM) { FilmRoll.clock(); if (!GREET) { FilmRoll.roll("PLUNGE"); FilmRoll.mark("room"); } } }
            case 200 -> {
                if (!alone) { com.jayptucker.heroesevolved.input.ModKeyMappings.ABILITY_1.setDown(true); server(p -> { for (ServerPlayer q : FRIENDS) AbilityUseService.activateKey(q, 1, false); }); }
            }
            // Once the pod's waking is over: the portal takes nobody out of another scene.
            case 360 -> { if (alone) server(p -> { EndPortalRitual.eyeInserted(p.serverLevel(), CENTER.offset(0, 0, -2), p); Plunge.open(p.serverLevel(), CENTER); }); }
            default -> { }
        }
        var now = PlungeFilm.now();
        if (age > 1200 && now == null && shotPart == 0) { PreviewQuiet.report("PLUNGE FAIL the portal never took anyone"); PreviewQuiet.quit(); return; }
        if (now != null && PlungeFilm.playing()) {
            com.jayptucker.heroesevolved.input.ModKeyMappings.ABILITY_1.setDown(false);
            int part = now.part();
            if (FILM) { film(part, part == PlungePayload.SPACE ? PlungeFilm.space(0) : PlungeFilm.t(0)); return; }
            if (part != shotPart) { shotPart = part; shotAt = 0; }
            float t = part == PlungePayload.SPACE ? PlungeFilm.space(0) : PlungeFilm.t(0);
            if (t >= shotAt) {
                capture = String.format(Locale.ROOT, "%s-%04d.png", PARTS[part], (int) t);
                shotAt = (int) t + EVERY[part];
            }
            waited = 0;
            // From across the room too, once it has them: what it looks like to be beside it.
            if (part == PlungePayload.PULL) outside(t);
        } else if (shotPart == PlungePayload.GREET && !done) {
            if (GREET && waited == 0) FilmRoll.mark("fight");
            if (++waited == 1) server(p -> PreviewQuiet.check("PLUNGE_LANDED", p.level().dimension().equals(Level.END) && EndBattle.current() != null, "they are in the End, and the fight there: " + EndBattle.status(p.getServer())));
            if (waited == 20) capture = "5-after-0020.png";
            if (waited == 70) capture = "5-after-0070.png";
            if (waited == 110) {
                server(p -> PreviewQuiet.check("PLUNGE_FIGHTS", EndBattle.current() != null && EndBattle.current().stage == EndBattle.DRAGON && !Plunge.running(), "the Dragon's fight is on: " + EndBattle.status(p.getServer())));
                capture = "5-after-0110.png";
            }
            if (waited == (GREET ? 190 : 130)) { done = true; if (FILM) FilmRoll.cut(); PreviewQuiet.quit(); }
        } else if (shotPart > 0 && ++waited > 900) { PreviewQuiet.report("PLUNGE FAIL stuck after part " + shotPart); PreviewQuiet.quit(); }
    }

    /** Each part is a mark, and so are the waits between them: the End loading, and the others still on their way. */
    private static void film(int part, float t) {
        if (GREET) {
            if (part != PlungePayload.GREET || t < PlungeGeometry.COMES) return;
            if (!FilmRoll.rolling()) FilmRoll.roll("PLUNGE");
            FilmRoll.mark(t < PlungeGeometry.SPEAKS ? "comes" : "speaks");
            if (STRAYS && (int) t / 40 > strays) { strays = (int) t / 40; server(PlungePreview::strays); }
            if (part > shotPart && t >= STILL[part]) { shotPart = part; capture = PARTS[part] + ".png"; }
            return;
        }
        FilmRoll.mark(part == PlungePayload.SPACE ? t <= 0 ? "under" : t >= PlungeGeometry.LENGTH ? "light" : "space" : part == PlungePayload.ARRIVE && t < 0 ? "light" : PARTS[part].substring(2));
        // (One still of each, for the run's own audit: well into it, since most of them begin black or white.)
        if (part > shotPart && t >= STILL[part]) { shotPart = part; capture = PARTS[part] + ".png"; }
        if (part != PlungePayload.GREET || t < PlungeGeometry.SPEAKS + 40 || done) return;
        done = true;
        for (String must : List.of("pull", "space", "arrive", "greet")) PreviewQuiet.check("PLUNGE_" + must.toUpperCase(Locale.ROOT), FilmRoll.seen(must), "they saw it");
        FilmRoll.cut();
        PreviewQuiet.quit();
    }

    /** Endermen turn up beside the Dragon every two seconds, one of them somebody's own: none may be seen in the scene. */
    private static void strays(ServerPlayer p) {
        var end = p.getServer().getLevel(Level.END);
        var there = end.getEntities(EntityType.ENDERMAN, e -> true);
        PreviewQuiet.report("PLUNGE_STRAYS " + there.size() + " endermen are on the island, " + there.stream().filter(Entity::hasCustomName).count() + " of them named");
        Vec3 at = EndBattle.greeting() ? EndBattle.current().dragon.position() : p.position();
        for (int i = 0; i < 6; i++) {
            var stray = EntityType.ENDERMAN.create(end);
            Vec3 spot = at.add(8 * Math.cos(i), 0, 8 * Math.sin(i));
            stray.moveTo(spot.x, EndGeometry.waveHeight(end, spot.x, spot.z, spot.y), spot.z, 60 * i, 0);
            if (i == 0) { if (there.stream().anyMatch(Entity::hasCustomName)) continue; stray.setCustomName(Component.literal("Theirs")); }
            end.addFreshEntity(stray);
        }
    }

    private static void outside(float t) {
        int in = (int) t % 10;
        boolean aside = Boolean.getBoolean("heroes.preview.aside") && in < 6;
        Vec3 c = Vec3.atCenterOf(CENTER);
        TempestCamera.fix(aside ? c.add(-6.5, 3.4, -6.5) : null, aside ? c.add(0, .8, 0) : null);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (FILM && on() && !done) FilmRoll.frame();
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var file = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(file.getParent());
            shot.writeToFile(file);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        capture = null;
    }
}
