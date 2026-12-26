package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.client.ClientMeteors;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.meteor.Impact;
import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.meteor.MeteorGrips;
import com.jayptucker.heroesevolved.meteor.MeteorStrikes;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.radiation.NuclearShields;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.village.Villagers;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.Villager;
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
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * What powers do about a meteor (December 2026), photographed from the side with the caster in frame: a telekinetic's
 * far hand holding a great meteor back and steering it (from the side and in first person), a sonic blow setting it
 * ringing, a firebender's leaving it white-hot and a cryokinetic's shattering it in steam, three Supers' meteor versions
 * (Rising Sun's climb, flip and axe kick; Glacier Fall's lance on a falling star; Wrecking Hand's two great hands, then
 * Ten Past Ten's clock breaking what is left), a Geokinetic bracing the ground as a falling star lands, and a force field
 * covering two villagers from its blast. Each scene checks its numbers. Run with
 * {@code ./gradlew runClient --init-script tools/meteor-answers-preview.init.gradle}; shots land in
 * {@code build/meteor-answers-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MeteorAnswersPreview {
    private static final String P = "METEOR_ANSWERS";
    private static final int PHOTOS = 25;
    /** Where the great meteor lands, and the side of the sky it comes from (+z). */
    private static final Vec3 LAND = new Vec3(700.5, -60, 40.5);
    private static final double AZIMUTH = Math.PI / 2;

    private static boolean started;
    /** Which meteor the player's view follows: the great one, a falling star, or none. */
    private static int aim; // 0 none, 1 great, 2 star
    private static int ticks, age, photos;
    private static String pending;
    private static Meteor great, star;
    private static final TreeMap<Integer, List<Runnable>> LATER = new TreeMap<>();
    private static volatile Vec3 gripLand;
    private static volatile float before;
    private static volatile Villager near, second;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.meteor_answers"); }

    private static void server(Minecraft mc, String scene, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard(scene, () -> action.accept(server.getPlayerList().getPlayer(id))));
    }

    private static void camera(Vec3 at, Vec3 look) { Minecraft.getInstance().execute(() -> TempestCamera.fix(at, look)); }

    private static void shot(String name) { pending = "meteor-answers-" + name + ".png"; }

    private static void later(int tick, Runnable r) { LATER.computeIfAbsent(tick, k -> new ArrayList<>()).add(r); }

    private static void move(ServerPlayer p, Vec3 at, float yaw, float pitch) {
        p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static void hold(ServerLevel level, int x, int z) {
        for (int cx = (x - 64) >> 4; cx <= (x + 112) >> 4; cx++)
            for (int cz = (z - 64) >> 4; cz <= (z + 96) >> 4; cz++) level.setChunkForced(cx, cz, true);
    }

    /**
     * Gives the player {@code power} with its intro already seen, as TrailerPreview does: an awakening would hold
     * {@code PowerRules.canAct} off (no Grip, no brace, no shield) and Space-Time's would carry them off to Odessa.
     */
    private static void power(ServerPlayer p, ResourceLocation power) {
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, 999);
        PlayerPowerSyncService.sync(p);
    }

    /** The great meteor's body's middle (or where it is in the sky). */
    private static Vec3 rock(Meteor m) {
        return m.body() != null && !m.body().isRemoved() ? m.body().getBoundingBox().getCenter() : m.sky();
    }

    /**
     * A camera out from {@code a} along {@code dir}, stepped back (6 to 14 blocks) until {@code a} and {@code b} lie
     * within {@code most} degrees of each other, and where it looks: between them, or, if they still don't fit, with
     * {@code a} held 20 degrees below the middle of the frame. Returns the camera and the point it looks at.
     */
    private static Vec3[] frame(Vec3 a, Vec3 b, Vec3 dir, double most) {
        dir = dir.normalize();
        Vec3 at = a;
        double apart = 0;
        for (double r = 6; r <= 14; r += 0.5) {
            at = a.add(dir.scale(r));
            apart = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, a.subtract(at).normalize().dot(b.subtract(at).normalize())))));
            if (apart <= most) break;
        }
        Vec3 da = a.subtract(at).normalize(), db = b.subtract(at).normalize();
        double t = apart < 1.0E-3 ? 0.5 : Math.min(0.5, 20 / apart);
        return new Vec3[] {at, at.add(da.scale(1 - t).add(db.scale(t)).normalize().scale(10))};
    }

    /** From the side, framing {@code a} and {@code b}: the camera stands off to the left of the line between them. */
    private static void side(Vec3 a, Vec3 b, double least) {
        Vec3 mid = a.lerp(b, 0.5), along = b.subtract(a).multiply(1, 0, 1);
        along = along.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : along.normalize();
        Vec3 left = new Vec3(along.z, 0, -along.x);
        double r = Math.max(least, a.distanceTo(b) * 0.95);
        camera(mid.add(left.scale(r)).add(0, -r * 0.08, 0), mid);
    }

    /** The left of the flat line from {@code a} to {@code b}. */
    private static Vec3 left(Vec3 a, Vec3 b) {
        Vec3 along = b.subtract(a).multiply(1, 0, 1);
        along = along.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : along.normalize();
        return new Vec3(along.z, 0, -along.x);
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
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("MeteorAnswers-" + System.currentTimeMillis(),
                    new LevelSettings("Meteor answers preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(87L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (aim != 0) aim(mc);
        if (age == 104) { server(mc, "skip", PrologueService::skip); return; }
        if (age == 110) {
            server(mc, "stage", p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                p.getAbilities().invulnerable = true; p.getAbilities().mayfly = true; p.getAbilities().flying = false; p.onUpdateAbilities();
                ServerLevel level = p.getServer().overworld();
                level.setDayTime(6_000);
                level.setWeatherParameters(24000, 0, false, false);
                hold(level, 700, 40);
                move(p, LAND.add(0, 0, 8), 0, -30);
            });
            return;
        }
        if (age < 160) return;
        int t = age - 160;
        var due = LATER.remove(t);
        if (due != null) due.forEach(Runnable::run);
        script(mc, t);
    }

    /** The player looks at the meteor the scene is about, as they would to use their power on it. */
    private static void aim(Minecraft mc) {
        for (ClientMeteors.View v : ClientMeteors.views()) {
            if (v.great != (aim == 1)) continue;
            Vec3 to = v.sky(0).subtract(mc.player.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
            mc.player.setYRot(yaw); mc.player.setXRot(pitch);
            mc.player.yRotO = yaw; mc.player.xRotO = pitch;
            return;
        }
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            // ---- Telekinesis: the far hand holds a great meteor back and steers it ----
            case 0 -> {
                mc.options.hideGui = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, "grip", p -> {
                    power(p, ModAbilities.TELEKINESIS_ID);
                    ServerLevel level = p.serverLevel();
                    great = Meteors.drop(level, LAND, true, 2400, AZIMUTH, BlockPos.containing(LAND));
                    Meteors.fallen(great, 0.8F);
                    move(p, LAND.add(0, 0, 8), 0, -30);
                });
                aim = 1;
            }
            case 12 -> server(mc, "grip", p -> {
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, rock(great));
                PreviewQuiet.check(P, MeteorGrips.take(p), "a telekinetic's Grip takes the great meteor in their sights");
                gripLand = great.land();
                side(p.getEyePosition(), rock(great), 22);
            });
            case 40 -> shot("01-grip-hold");
            // Close, beside the hand, looking up the tether to the rock.
            case 60 -> server(mc, "grip", p -> camera(p.getEyePosition().add(3.5, 0.2, -4.5), rock(great)));
            case 70 -> shot("02-grip-steer");
            case 72 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); camera(null, null); }
            case 80 -> shot("03-grip-first-person");
            case 82 -> server(mc, "grip", p -> {
                double moved = Math.hypot(great.land().x - gripLand.x, great.land().z - gripLand.z);
                PreviewQuiet.check(P, Math.abs(great.pace() - MeteorGeometry.GRIP_PACE) < 1e-4 && MeteorGrips.holding(p),
                        "held, it falls at " + great.pace() + " of its pace");
                PreviewQuiet.check(P, moved > 3 && moved < 10, "its landing slid " + String.format("%.1f", moved) + " blocks toward the aim in 3.5 s");
                MeteorGrips.release(p);
            });
            // ---- Sonic rings it, Pyro heats it, Cryo shatters it hot ----
            case 90 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, "marks", p -> {
                    Meteors.fallen(great, 0.8F);
                    power(p, ModAbilities.SONIC_RESONANCE_ID);
                    Vec3 mid = rock(great);
                    Meteors.struck(great, 4, p, mid.subtract(0, MeteorGeometry.rock(true, great.mass()), 0), false, true);
                    PreviewQuiet.check(P, great.ringing(), "a sonic blow sets it ringing");
                    double r = MeteorGeometry.rock(true, great.mass()) * 3 + 8;
                    camera(mid.add(-r, -r * 0.25, -r * 0.3), mid);
                });
            }
            case 96 -> shot("04-ringing");
            case 104 -> server(mc, "marks", p -> {
                power(p, ModAbilities.PYROKINESIS_ID);
                Meteors.struck(great, 4, p, rock(great).subtract(0, 3, 0), false, true);
                PreviewQuiet.check(P, great.hot(), "a firebender's blow leaves it white-hot");
            });
            case 112 -> shot("05-white-hot");
            case 118 -> server(mc, "marks", p -> {
                power(p, ModAbilities.CRYOKINESIS_ID);
                before = great.health();
                // Still ringing from the sonic blow, so the blow itself lands cracked; the thermal share does not.
                float blow = 4 * (great.ringing() ? MeteorGeometry.CRACKED : 1);
                Meteors.struck(great, 4, p, rock(great).subtract(0, 3, 0), false, true);
                float took = before - great.health(), share = MeteorGeometry.thermal(great.maxHealth());
                PreviewQuiet.check(P, !great.hot() && Math.abs(took - blow - share) < 0.5F,
                        "cold on white-hot rock shatters " + took + " off it (blow " + blow + ", share " + share + ")");
            });
            case 121 -> shot("06-quench-a");
            case 128 -> shot("06-quench-b");
            case 132 -> server(mc, "marks", p -> { for (Meteor m : Meteors.all()) if (!m.great()) Meteors.cancel(m); });
            // ---- Rising Sun: jet up over it, flip, axe-kick (on a fresh great meteor, not still ringing from the marks) ----
            case 140 -> server(mc, "sun", p -> {
                Meteors.cancelAll();
                mc.execute(SetPieceClient::clear);
                great = Meteors.drop(p.serverLevel(), LAND, true, 2400, AZIMUTH, BlockPos.containing(LAND));
                Meteors.fallen(great, 0.8F);
                move(p, LAND.add(0, 0, 8), 0, -30);
            });
            case 150 -> super_(mc, ModAbilities.PYROKINESIS_ID, "sunfall", true, t, "sun",
                    new int[][] {{-2, 0}, {-2, 1}, {-4, 2}, {0, 3}, {0, 4}, {-100, 5}}, new String[] {"07-sun-wind", "08-sun-climb", "09-sun-flip",
                            "10-sun-kick", "11-sun-after", "12-sun-home"});
            // ---- Glacier Fall on a falling star ----
            case 250 -> server(mc, "glacier", p -> {
                for (Meteor m : Meteors.all()) if (!m.great()) Meteors.cancel(m);
                Meteors.fallen(great, 0.5F);
                star = Meteors.drop(p.serverLevel(), new Vec3(730.5, -60, 20.5), false, 600, Math.PI * 0.5, null);
                Meteors.fallen(star, 0.8F);
                move(p, new Vec3(730.5, -60, 12.5), 0, -40);
            });
            case 256 -> { aim = 2; super_(mc, ModAbilities.CRYOKINESIS_ID, "hailstorm", false, t, "glacier",
                    new int[][] {{-10, 0}, {2, 1}, {1, 3}}, new String[] {"13-glacier-gather", "14-glacier-flight", "15-glacier-break"}); }
            // ---- Wrecking Hand, then Ten Past Ten breaks what is left ----
            case 330 -> server(mc, "hands", p -> {
                for (Meteor m : Meteors.all()) if (!m.great()) Meteors.cancel(m);
                Meteors.fallen(great, 0.8F);
                move(p, LAND.add(0, 0, 8), 0, -30);
            });
            case 336 -> { aim = 1; super_(mc, ModAbilities.TELEKINESIS_ID, "implosion", true, t, "hands",
                    new int[][] {{-6, 0}, {-9, 2}, {0, 3}}, new String[] {"16-hands-reach", "17-hands-close", "18-hands-crush"}); }
            case 410 -> server(mc, "clock", p -> {
                for (Meteor m : Meteors.all()) if (!m.great()) Meteors.cancel(m);
                if (Meteors.get(great.id()) != great) { PreviewQuiet.report(P + " FAIL the great meteor is gone before Ten Past Ten"); return; }
                Meteors.fallen(great, 0.8F);
                move(p, LAND.add(0, 0, 8), 0, -30);
            });
            case 416 -> super_(mc, ModAbilities.TIME_MANIPULATION_ID, "hour_hand", true, t, "clock",
                    new int[][] {{8, 0}, {1, 3}}, new String[] {"19-clock", "20-clock-break"});
            // ---- Geokinesis braces the ground ----
            case 490 -> {
                aim = 0;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, "brace", p -> {
                    Meteors.cancelAll();
                    mc.execute(SetPieceClient::clear);
                    power(p, ModAbilities.PHASING_ID);
                    Vec3 land = new Vec3(760.5, -60, 40.5);
                    star = Meteors.drop(p.serverLevel(), land, false, 40, Math.PI * 0.5, null);
                    move(p, land.add(-5, 0, 0), -90, 10);
                    camera(land.add(-2.5, 4, -15), land.add(-2.5, 0.5, 0));
                });
            }
            // Used in time, the ground locks in the star's last moments (BRACE_LEAD): the plates and their ring are laid
            // as it comes, then it lands on them.
            case 512 -> server(mc, "brace", BossLocks::markUsed);
            case 527 -> shot("21-brace-a");
            case 536 -> shot("21-brace-b");
            case 550 -> {
                Impact impact = Impact.last();
                PreviewQuiet.check(P, impact != null && impact.braced(), "the Geokinetic braced the landing: "
                        + (impact == null ? null : impact.describe()));
            }
            // ---- A force field covers two villagers ----
            case 560 -> server(mc, "cover", p -> {
                mc.execute(SetPieceClient::clear);
                power(p, ModAbilities.INVISIBILITY_ID);
                PlayerProgressionService.setLevel(p, NuclearShields.MIN_TIER);
                PlayerPowerSyncService.sync(p);
                ServerLevel level = p.serverLevel();
                Vec3 land = new Vec3(790.5, -60, 40.5);
                near = villager(level, land.add(-1.5, 0, 1.2));
                second = villager(level, land.add(-2.2, 0, -1.3));
                star = Meteors.drop(level, land, false, 40, Math.PI * 0.5, null);
                move(p, land.add(-4.5, 0, 0), -90, 0);
                camera(land.add(-3, 3.5, -12), land.add(-2.5, 0.8, 0));
            });
            case 602 -> shot("22-cover-a");
            case 608 -> shot("22-cover-b");
            case 616 -> server(mc, "cover", p -> PreviewQuiet.check(P, NuclearShields.shielded(near) && NuclearShields.shielded(second)
                    && near.isAlive() && second.isAlive(), "the force field covered both villagers: " + near.getHealth() + ", " + second.getHealth()));
            case 630 -> {
                PreviewQuiet.check(P, photos >= PHOTOS, photos + " photos");
                System.out.println("METEOR_ANSWERS_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    private static Villager villager(ServerLevel level, Vec3 at) {
        Villager v = Villagers.actor(level);
        v.moveTo(at.x, at.y, at.z, 90, 0);
        v.setNoAi(true);
        level.addFreshEntity(v);
        return v;
    }

    /**
     * Casts {@code mechanic}'s meteor version from where the player stands at the great meteor (or the falling star),
     * frames it from the side, and takes {@code names[i]} at each {@code shots[i]}: {@code {offset, mark}} ticks after the
     * mark (0 wind, 1 arrive, 2 strike - 1 (or the strike for a thrown one), 3 strike, 4 strike + 3, 5 home), or, with an
     * offset of -100, at the run's end.
     */
    private static void super_(Minecraft mc, ResourceLocation power, String mechanic, boolean onGreat, int t, String scene, int[][] shots, String[] names) {
        server(mc, scene, p -> {
            power(p, power);
            Meteor m = onGreat ? great : star;
            Vec3 mid = rock(m);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, mid);
            MeteorStrikes.Style style = MeteorStrikes.of(mechanic);
            MeteorGeometry.Strike time = MeteorGeometry.strike(style.approach().ordinal(), p.getEyePosition().distanceTo(mid));
            Vec3 home = p.position();
            before = m.health();
            boolean cast = Ultimates.cast(new AbilityUseContext(p, power, 5, false), mechanic);
            PreviewQuiet.check(P, cast && Ultimates.run(p) instanceof com.jayptucker.heroesevolved.meteor.MeteorStrike,
                    style.name() + " plays its meteor version");
            // Framed from the side: the caster and the rock. A kick from above is filmed close: beside the caster as the
            // jets light, beside the rock's top from the climb through the kick, then back by the caster to land.
            boolean kick = style.look() == MeteorStrikes.Look.FIRE_KICK;
            float size = MeteorGeometry.rock(m.great(), m.mass());
            Vec3 top = kick ? mid.add(0, size + 2.6, 0) : mid;
            Vec3 left = left(home, top), chest = home.add(0, 1.4, 0);
            Vec3 toward = mid.subtract(home).multiply(1, 0, 1);
            toward = toward.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : toward.normalize();
            // Behind and to the left of the caster, as far back as it takes (up to 14) to hold them and the rock: the
            // caster low in the frame, the rock above.
            Vec3[] behind = frame(home.add(0, 0.9, 0), mid, toward.scale(-0.75).add(left.scale(0.65)).add(0, 0.15, 0), 40);
            Vec3 near = behind[0], nearLook = behind[1];
            Vec3 high = top.add(left.scale(size * 2.4 + 7)).add(0, -1.5, 0), highLook = top.lerp(mid, 0.4);
            // Great hands and a clock face are drawn facing the caster: film them over the caster's shoulder, as they see them.
            boolean facing = style.look() == MeteorStrikes.Look.KINETIC_HANDS || style.look() == MeteorStrikes.Look.CLOCK;
            if (kick) camera(near, nearLook);
            else if (facing) camera(home.add(0, 2.4, 0).subtract(toward.scale(5)).add(left.scale(2.2)), mid);
            else side(home.add(0, 1, 0), top, onGreat ? 26 : 14);
            int[] marks = {time.wind(), time.arrive(), time.strike() - 1, time.strike(), time.strike() + 3, time.home()};
            mc.execute(() -> {
                for (int i = 0; i < shots.length; i++) {
                    String name = names[i];
                    int at = shots[i][0] == -100 ? time.length() + 2 : marks[shots[i][1]] + shots[i][0];
                    later(t + 1 + at, () -> shot(name));
                }
                if (kick) {
                    // A short climb is ten ticks: switch late enough that the wind's shot keeps the near camera.
                    later(t + 1 + Math.max(time.wind() + 2, time.arrive() - 6), () -> camera(high, highLook));
                    later(t + 1 + time.strike() + 8, () -> camera(near, nearLook));
                }
                later(t + 2 + time.strike() + 1, () -> server(mc, scene, q -> {
                    boolean gone = Meteors.get(m.id()) != m;
                    float took = before - (gone ? 0 : m.health());
                    PreviewQuiet.check(P, gone || took >= m.maxHealth() * MeteorGeometry.STRIKE_SHARE - 0.5F,
                            style.name() + "'s blow lands: " + (gone ? "broken" : took + " of " + m.maxHealth()));
                }));
                later(t + 2 + time.length() + 4, () -> server(mc, scene, q -> {
                    PreviewQuiet.check(P, !Ultimates.running(q), style.name() + " has ended");
                    // A real client flies a glide on its own velocity and drifts a little from the path; a fake player doesn't.
                    PreviewQuiet.check(P, q.position().distanceTo(home) < 4, style.name() + " brings the caster home: "
                            + String.format("%.1f", q.position().distanceTo(home)) + " off");
                }));
            });
        });
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("METEOR_ANSWERS_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report(P + " FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
