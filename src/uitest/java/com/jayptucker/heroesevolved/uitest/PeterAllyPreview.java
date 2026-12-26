package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.MobMoves;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
import net.neoforged.neoforge.common.util.FakePlayer;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Peter as an ally among players (story/companion/PeterPick, PeterMoves), photographed from the side with two other
 * players beside you (Ana with Pyrokinesis, Ben with Geokinesis, both allied to you): he takes Ben's power against a crowd
 * (the imprint's thread), throws its ground pound with the players' own gesture, holds the faint thread and Ben's ring,
 * stands off to the side of you round the foe, Jade names whose power he holds (you beside him mid-fight), he goes to
 * Ana hurt and mends her with Claire's healing, and steps out of a renegade's marked firestorm before it lands.
 * Run with {@code ./gradlew runClient --init-script tools/peter-ally-preview.init.gradle}; shots land in
 * {@code build/peter-ally-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class PeterAllyPreview {
    /** Where you stand, away from the bunker the prologue leaves at the world's origin. */
    private static final BlockPos O = new BlockPos(160, -60, 120);
    private static final List<ServerPlayer> STANDINS = new ArrayList<>();
    private static volatile ServerPlayer ana, ben;
    private static boolean started, took, threw, mended, dodged;
    private static int ticks, age, photos, tookAt = -1, threwAt = -1, mendAt = -1, healedAt = -1, markAt = -1, jadeAt = -1;
    private static volatile boolean tookSeen, threwSeen, mendSeen, healedSeen, outSeen, outChecked;
    private static volatile long landsAt = -1;
    private static int outAt = -1;
    private static volatile String status = "";
    private static String jadeSaid = "";
    private static String pending;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.peterally"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void shot(String name) { pending = "peter-ally-" + name + ".png"; }

    private static void quiet() { Minecraft.getInstance().gui.getChat().clearMessages(false); }

    private static void look(Vec3 eye, Vec3 at) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(eye, at);
    }

    private static Vec3 at(double x, double y, double z) { return Vec3.atBottomCenterOf(O).add(x, y, z); }

    /** Peter as this client draws him, for framing a shot on where he is now. */
    private static CompanionEntity clientPeter(Minecraft mc) {
        return mc.level.getEntitiesOfClass(CompanionEntity.class, new net.minecraft.world.phys.AABB(O).inflate(48)).stream().findFirst().orElse(null);
    }

    private static Entity clientPlayer(Minecraft mc, String name) {
        return mc.level.players().stream().filter(q -> q.getGameProfile().getName().equals(name)).findFirst().orElse(null);
    }

    @SuppressWarnings("unchecked") private static <T> T field(PlayerList list, String name) {
        try { Field f = PlayerList.class.getDeclaredField(name); f.setAccessible(true); return (T) f.get(list); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** Another player holding {@code power}, who can be hurt, seen by the client as an ordinary player (uitest/ContainmentPreview). */
    private static ServerPlayer standIn(ServerPlayer you, net.minecraft.resources.ResourceLocation power, Vec3 at, String name) {
        ServerPlayer p = new FakePlayer(you.serverLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource damage) { return false; }
        };
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
            var connection = p.connection.getConnection();
            Field channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.moveTo(at.x, at.y, at.z, 180, 0);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerList list = you.getServer().getPlayerList();
        PeterAllyPreview.<List<ServerPlayer>>field(list, "players").add(p);
        PeterAllyPreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(p.getUUID(), p);
        you.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(p)));
        you.serverLevel().addNewPlayer(p);
        STANDINS.add(p);
        return p;
    }

    private static void dropAll(MinecraftServer server) {
        for (ServerPlayer p : STANDINS) {
            PlayerList list = server.getPlayerList();
            PeterAllyPreview.<List<ServerPlayer>>field(list, "players").remove(p);
            PeterAllyPreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(p.getUUID());
            if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
        STANDINS.clear();
    }

    /** A foe that stands still and takes his blows all scene long. */
    private static <T extends Mob> T foe(ServerLevel level, EntityType<T> type, Vec3 at) {
        T mob = type.create(level);
        mob.moveTo(at.x, at.y, at.z, 180, 0);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(1000);
        mob.setHealth(1000);
        level.addFreshEntity(mob);
        return mob;
    }

    private static void clearFoes(ServerLevel level) {
        for (Mob m : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(O).inflate(40),
                m -> !(m instanceof CompanionEntity))) m.discard();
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
            mc.createWorldOpenFlows().createFreshLevel("PeterAlly-" + System.currentTimeMillis(),
                    new LevelSettings("Peter ally preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(78L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        switch (age) {
            case 104 -> server(mc, PrologueService::skip);
            case 110 -> server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                ServerLevel world = p.getServer().overworld();
                world.setWeatherParameters(24000, 0, false, false);
                world.setDayTime(6000);
                p.teleportTo(world, O.getX() + .5, O.getY(), O.getZ() + .5, 0, 0);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100000, 4, false, false));
                WayBackData.get(p.getServer()).win();
                PeterHome.reset(p.getServer());
                ClaireStory.reset(p.getServer());
            });
            case 116 -> server(mc, p -> {
                ana = standIn(p, ModAbilities.PYROKINESIS_ID, at(-4, 0, 1), "Ana");
                ben = standIn(p, ModAbilities.PHASING_ID, at(4, 0, 1), "Ben");
                var board = p.getScoreboard();
                var team = board.addPlayerTeam("peter-preview");
                for (ServerPlayer q : List.of(p, ana, ben)) board.addPlayerToTeam(q.getScoreboardName(), team);
                System.out.println("PETER_ALLY_PREVIEW " + PeterHome.summon(p));
            });
            case 170 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); mc.setScreen(null); }
            // A crowd: four of them together, ten blocks off.
            case 180 -> {
                quiet();
                look(at(-13, 4.5, 6), at(0, 1, 6));
                server(mc, p -> {
                    ServerLevel level = p.serverLevel();
                    // Husks: zombies that don't burn in the sun, so no fire in the shots that isn't a power's.
                    var first = foe(level, EntityType.HUSK, at(0, 0, 10));
                    for (Vec3 v : List.of(at(2, 0, 11), at(-2, 0, 11), at(0, 0, 12.5))) foe(level, EntityType.HUSK, v);
                    PeterHome.find(p.getServer()).setTarget(first);
                });
            }
            default -> {}
        }
        // He takes Ben's Geokinesis against the crowd: its thread flies from Ben to him.
        if (age > 180 && !took && age < 400) {
            server(mc, p -> {
                CompanionEntity peter = PeterHome.find(p.getServer());
                GiftedMob g = peter == null ? null : GiftedMobs.of(peter);
                if (g != null && g.power().equals(ModAbilities.PHASING_ID) && peter.copiedFrom() == ben) tookSeen = true;
            });
            if (tookSeen) { took = true; tookAt = age; System.out.println("PETER_ALLY_PREVIEW took Ben's Geokinesis at " + age); }
        }
        if (took && age == tookAt + 4) shot("01-takes-bens-earth");
        if (age == 400 && !took) PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL he never took Ben's Geokinesis against the crowd");
        // He throws its ground pound, with a Geokinetic's own gesture.
        if (took && !threw && age < tookAt + 300) {
            server(mc, p -> {
                GiftedMob g = GiftedMobs.of(PeterHome.find(p.getServer()));
                if (g != null && g.castingId().equals("ground_pound")) threwSeen = true;
            });
            if (threwSeen) {
                threw = true;
                threwAt = age;
                server(mc, p -> {
                    CompanionEntity peter = PeterHome.find(p.getServer());
                    status = String.format("%.1f %.1f", peter.getX() - O.getX(), peter.getZ() - O.getZ());
                });
            }
        }
        if (threw && age == threwAt + 2) {
            // From his own side of the crowd, a little off his line to it, so he stands in front of them.
            server(mc, p -> System.out.println("PETER_ALLY_PREVIEW ground pound from " + status + ": " + PeterHome.status(p.getServer())));
            CompanionEntity peter = clientPeter(mc);
            if (peter != null) {
                Vec3 him = peter.position(), crowd = at(0, 0, 11.2);
                Vec3 out = him.subtract(crowd).multiply(1, 0, 1).normalize();
                Vec3 side = new Vec3(-out.z, 0, out.x);
                look(him.add(out.scale(7)).add(side.scale(3.5)).add(0, 2.4, 0), him.lerp(crowd, .35).add(0, 1, 0));
            }
        }
        if (threw && age == threwAt + 12) shot("02-ground-pound-gesture");
        if (took && !threw && age == tookAt + 300) PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL he never threw the ground pound");
        // The faint thread to Ben and the ring round his chest, while Peter fights.
        if (threw && age == threwAt + 40) {
            CompanionEntity peter = clientPeter(mc);
            Entity b = clientPlayer(mc, "Ben");
            if (peter != null && b != null) {
                Vec3 mid = peter.position().lerp(b.position(), .5);
                Vec3 along = peter.position().subtract(b.position()).multiply(1, 0, 1).normalize();
                Vec3 side = new Vec3(-along.z, 0, along.x);
                if (side.dot(mid.subtract(at(0, 0, 11.2))) < 0) side = side.scale(-1);
                look(mid.add(side.scale(8)).add(0, 2.2, 0), mid.add(0, 1.1, 0));
            }
        }
        if (threw && age == threwAt + 46) shot("03-thread-to-ben");
        // From above: Peter off to the side of you, round the crowd.
        if (threw && age == threwAt + 60) look(at(0.5, 20, 4.5), at(0.5, 0, 5.5));
        if (threw && age == threwAt + 66) shot("04-from-above-flanking");
        // Jade names whose power he holds: you stand by him and look at him, first person, mid-fight.
        if (threw && age == threwAt + 70) {
            TempestCamera.fix(null, null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            jadeAt = age;
        }
        if (jadeAt > 0 && age >= jadeAt && age < jadeAt + 16) server(mc, p -> {
            CompanionEntity peter = PeterHome.find(p.getServer());
            LivingEntity foe = peter.getTarget();
            Vec3 away = foe == null ? new Vec3(0, 0, -1) : peter.position().subtract(foe.position()).multiply(1, 0, 1).normalize();
            Vec3 stand = peter.position().add(away.scale(2.2)).add(new Vec3(-away.z, 0, away.x).scale(.6));
            Vec3 to = peter.getEyePosition().subtract(stand.add(0, p.getEyeHeight(), 0));
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
            p.connection.teleport(stand.x, stand.y, stand.z, yaw, pitch);
            status = peter.copyingFrom();
        });
        if (jadeAt > 0 && age == jadeAt + 16) {
            shot("05-jade-whose-power");
            jadeSaid = status;
            if (!"Ben".equals(jadeSaid)) PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL Jade's line names '" + jadeSaid + "', not Ben");
        }
        if (jadeAt > 0 && age == jadeAt + 18) mc.options.hideGui = true;
        // Ana is hurt: he goes to her and mends her with Claire's healing.
        if (threw && age == threwAt + 80 + 20) {
            quiet();
            server(mc, p -> {
                clearFoes(p.serverLevel());
                ana.setHealth(8);
            });
            look(at(-12, 3, -3), at(-3, 1, 2));
        }
        if (threw && !mended && age > threwAt + 100 && age < threwAt + 420) {
            server(mc, p -> {
                GiftedMob g = GiftedMobs.of(PeterHome.find(p.getServer()));
                if (g != null && g.castingId().equals("blood_mend")) mendSeen = true;
                if (ana.getHealth() > 8.5F) healedSeen = true;
            });
            if (mendSeen && mendAt < 0) mendAt = age;
            if (healedSeen) { mended = true; healedAt = age; shot("07-blood-thread-to-ana"); }
        }
        if (mendAt > 0 && age == mendAt + 8) shot("06-mend-gesture");
        if (threw && !mended && age == threwAt + 420) PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL he never mended Ana");
        // A renegade marks a firestorm on him: he steps out of the ring before it lands.
        if (mended && age == healedAt + 30) server(mc, p -> {
            for (ServerPlayer q : List.of(p, ana, ben)) q.setHealth(q.getMaxHealth());
            ana.moveTo(at(-5, 0, -4)); ben.moveTo(at(5, 0, -4));
            p.teleportTo(p.serverLevel(), O.getX() + .5, O.getY(), O.getZ() - 4.5, 0, 0);
            // Only villagers and illagers carry a gift (GiftedMobs.mayCarry): a renegade is an illager.
            var renegade = foe(p.serverLevel(), EntityType.VINDICATOR, at(0, 0, 11));
            GiftedMobs.bestow(renegade, ModAbilities.PYROKINESIS_ID, Rarity.RARE, true, Gift.Origin.RAID, null, "Firestarter");
            renegade.setHealth(renegade.getMaxHealth());
            PeterHome.find(p.getServer()).setTarget(renegade);
        });
        if (mended && age == healedAt + 75) {
            // Centred on the renegade, near enough that its firestorm's ring fills the middle of the frame.
            look(at(-8.5, 4.5, 4.5), at(0, .3, 10.5));
            server(mc, p -> {
                CompanionEntity peter = PeterHome.find(p.getServer());
                Mob renegade = p.serverLevel().getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(O).inflate(30),
                        m -> GiftedMobs.of(m) != null && GiftedMobs.of(m).evil()).stream().findFirst().orElse(null);
                if (renegade == null) { PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL no renegade"); return; }
                GiftedMobs.of(renegade).start(MobMoves.byId("firestorm"), peter);
                Telegraphs.Warning mark = Telegraphs.over(peter);
                landsAt = mark == null ? -1 : mark.lands();
                System.out.println("PETER_ALLY_PREVIEW firestorm marked on him: " + Telegraphs.active(p.serverLevel())
                        + " warnings, lands in " + (landsAt - p.serverLevel().getGameTime()) + " ticks");
                if (mark == null) PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL the firestorm's mark doesn't cover him");
            });
            markAt = age;
        }
        if (markAt > 0 && age == markAt + 3) shot("08-firestorm-marked-on-him");
        // The tick before it lands (the warning's own clock): is he out of it, margin and all?
        if (markAt > 0 && !outChecked && age > markAt && age < markAt + 60) server(mc, p -> {
            if (outChecked || landsAt < 0 || p.serverLevel().getGameTime() < landsAt - 1) return;
            CompanionEntity peter = PeterHome.find(p.getServer());
            outSeen = Telegraphs.active(p.serverLevel()) > 0 && Telegraphs.over(peter) == null;
            outChecked = true;
        });
        if (outChecked && outAt < 0) {
            outAt = age;
            dodged = outSeen;
            if (!dodged) PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL he was still in the firestorm's ring the tick before it landed");
            shot("09-out-of-the-ring");
        }
        if (outAt > 0 && age == outAt + 8) shot("10-firestorm-lands");
        if (markAt > 0 && age == markAt + 60 && !outChecked) PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL the firestorm never landed");
        if (markAt > 0 && age == markAt + 60) {
            boolean pass = took && threw && mended && dodged && "Ben".equals(jadeSaid) && photos >= 10;
            if (photos < 10) PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL only " + photos + " photos");
            System.out.println("PETER_ALLY_PREVIEW Jade names: '" + jadeSaid + "'");
            System.out.println("PETER_ALLY_PREVIEW_RESULT " + (pass ? "PASS" : "FAIL") + ": " + photos + " photos");
            server(mc, p -> { PeterHome.reset(p.getServer()); ClaireStory.reset(p.getServer()); dropAll(p.getServer()); });
            PreviewQuiet.quit();
        }
        if (age == 2400) { PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL timed out at step " + (markAt > 0 ? "mark" : mended ? "mended" : jadeAt > 0 ? "jade" : threw ? "threw" : took ? "took" : "start")); PreviewQuiet.quit(); }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("PETER_ALLY_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("PETER_ALLY_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
