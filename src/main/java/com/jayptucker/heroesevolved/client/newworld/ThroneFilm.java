package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.FilmClock;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.newworld.ThroneGeometry.*;

/**
 * What the Endborn make of it, after the volume's title and before whoever fell comes round ({@link LandfallClient} plays it;
 * the user, December 2026): one of them runs the length of the throne room to the First with the news, and the First answers.
 * On {@code newworld/ThroneGeometry}'s beats, in the Halcyon Drift's own room, with Endborn that are this client's alone
 * ({@link ThroneStage}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ThroneFilm {
    private static final int RUNNER = 0, KING_IS = 1;

    private static @Nullable ThroneStage stage;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) {
            if (stage == null) return null;
            double[] l = lens(t);
            ThroneSet set = stage.set;
            return new Vec3[] {set.at(new Vec3(l[0], l[1], l[2])), set.at(new Vec3(l[3], l[4], l[5]))};
        }
        @Override public boolean there() { return ThroneStage.there(stage); }
        @Override public float black(float t) { return stage == null || t >= CUT ? 1 : stage.black(t, BLACK, IN); }
        @Override public void skipped() { LandfallClient.throneSkipped(); }
        @Override public void sound(int at) { ThroneFilm.sound(at); }
    };

    private ThroneFilm() {}

    /** It begins, over the crater at {@code struck}: the screen is black. */
    static void begin(ClientLevel level, Vec3 struck) {
        end();
        stage = new ThroneStage(level, struck);
        // (The runner is somebody who was out on the hills when they came down.)
        stage.add(Kind.STRIDER, 3);
        stage.add(Kind.FIRST, 0);
        for (int i = 0; i < GUARDS.length; i++) stage.add(i < HAULERS ? Kind.HAULER : Kind.STRIDER, new int[] {0, 1, 2, 1, 0}[i]);
        move(0);
        MomentFilm.start(REEL, FilmClock.tick());
    }

    /** Over, skipped or left: nothing of it is anywhere. */
    static void end() {
        if (stage == null) return;
        MomentFilm.stop(REEL);
        stage.strike();
        stage = null;
    }

    public static float t(float partial) { return stage == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }

    // ------------------------------------------------------------------ who is in it

    /** Everyone where they are at tick {@code t}. */
    private static void move(int t) {
        if (stage == null) return;
        Vec3 comes = runner(t), face = comes.add(0, t < STOPS ? 2.6 : 1.9, 0), head = KING.add(-.1, 2.35, 0);
        stage.put(RUNNER, comes, heads(t), t < BRAKES ? 4 : (float) Math.toDegrees(-Math.atan2(head.y - face.y, head.x - face.x)), heads(t + 4) - heads(t), 1, Act.RUNS_IN, t);
        stage.put(KING_IS, KING, 90, Mth.clamp((float) Math.toDegrees(Math.atan2(head.y - face.y, head.x - face.x)), -10, 30), 0, .3F, Act.ENTHRONED, t);
        for (int i = 0; i < GUARDS.length; i++) {
            Vec3 at = new Vec3(GUARDS[i][0], FLOOR, GUARDS[i][1]);
            float yaw = at.z < MIDDLE ? 0 : 180;
            // They stand as they stand; only their heads come round after whoever is running.
            float to = (float) (Mth.atan2(-(face.x - at.x), face.z - at.z) * Mth.RAD_TO_DEG);
            stage.put(2 + i, at, yaw, 6, Mth.clamp(Mth.wrapDegrees(to - yaw), -62, 62), .3F, Act.WATCH, 40 + t);
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (stage == null || Minecraft.getInstance().isPaused()) return;
        if (!ThroneStage.there(stage)) { end(); return; }
        float t = t(0);
        if (t < 0) return;
        stage.tick((int) t);
        move((int) t);
    }

    /** Whoever else is up there (somebody falling past, a bird) is not in it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void others(RenderLivingEvent.Pre<?, ?> event) {
        if (playing() && stage.strays(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        float t = t((float) event.getPartialTick());
        if (t >= 0 && event.usedConfiguredFov()) event.setFOV(lens(t)[6]);
    }

    // ------------------------------------------------------------------ what is heard

    private static void sound(int at) {
        if (stage == null) return;
        // (Its music is the whole ending's, client/sound/EndingMusic: his order falls on EndingScore.THRONE's bars, and nothing sounds after the cut.)
        if (at == 0) stage.here(SoundEvents.RESPAWN_ANCHOR_AMBIENT, new Vec3(68, 12, MIDDLE), 1.6F, .5F);
        // Its feet, every one of them where it lands: iron grating outside, then plate, then stone. Before there is anything to see.
        double went = strides(at), was = strides(at - 1);
        if (at > 0 && at <= STOPS && Math.floor(went) != Math.floor(was)) {
            Vec3 foot = runner(at);
            boolean iron = foot.x < 47;
            stage.here(iron ? SoundEvents.COPPER_GRATE_STEP : SoundEvents.DEEPSLATE_TILES_STEP, foot, iron ? 1.6F : 1.3F, (Math.floor(went) % 2 == 0 ? .74F : .82F));
        }
        if (at == BRAKES + 1) stage.here(SoundEvents.DEEPSLATE_BREAK, runner(at), .9F, .6F);
        if (at == KNEELS - 2) stage.here(SoundEvents.PLAYER_SMALL_FALL, runner(at), 1.2F, .6F);
        if (at == SAYS) stage.say(RUNNER, Component.translatable("entity.heroesevolved.endborn"), RUNNER_LINE, RUNNER_VOICE);
        if (at == SHOT_C) stage.hush();
        if (at == SHOT_C + 2) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, .8F, .6F);
        if (at == ANSWERS) stage.first(KING_IS, KING_LINE);
        if (at == ANSWERS + 26) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, 1, .55F);
        if (at == CUT) {
            stage.hush();
            MomentFilm.play(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), .9F, .5F);
        }
    }
    /** Steps taken by {@code t}, counting the ones out of sight. */
    private static double strides(int t) { return run(t) / STRIDE * 2 + 20; }
}
