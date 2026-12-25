package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.FilmClock;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.gui.screen.DialogueScreen;
import com.jayptucker.heroesevolved.network.DialoguePayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.newworld.ThroneGeometry.*;

/**
 * What the Endborn make of it, after the volume's title and before whoever fell comes round ({@link LandfallClient} plays it;
 * the user, December 2026): one of them runs the length of the throne room to the First with the news, and the First answers.
 * On {@code newworld/ThroneGeometry}'s beats, in the Halcyon Drift's own room ({@link ThroneSet}), with Endborn that are this
 * client's alone: the real ones' bodies, moved here by the film's clock, never the server's.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ThroneFilm {
    /** This client's own Endborn have ids no server gives out; and their lines a conversation it never starts. */
    private static final int ID = -7_340, TALK = -7_340;
    private static final int RUNNER = 0, KING_IS = 1;

    private static @Nullable ThroneSet set;
    private static final List<EndbornEntity> CAST = new ArrayList<>();
    /** Whether the room stands: until it does the picture stays black. */
    private static boolean stands;
    private static int stood;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) {
            if (set == null) return null;
            double[] l = lens(t);
            return new Vec3[] {set.at(new Vec3(l[0], l[1], l[2])), set.at(new Vec3(l[3], l[4], l[5]))};
        }
        @Override public boolean there() { return set != null && Minecraft.getInstance().level == set.level; }
        @Override public float black(float t) {
            // (It needs a moment to be lit and drawn once it is up.)
            if (!stands || t < stood + 4) return 1;
            return t >= CUT ? 1 : 1 - Mth.clamp((t - Math.max(BLACK, stood + 4)) / IN, 0, 1);
        }
        @Override public void skipped() { LandfallClient.throneSkipped(); }
        @Override public void sound(int at) { ThroneFilm.sound(at); }
    };

    private ThroneFilm() {}

    /** It begins, over the crater at {@code struck}: the screen is black. */
    static void begin(ClientLevel level, Vec3 struck) {
        end();
        set = new ThroneSet(level, struck);
        stands = set.stand();
        stood = 0;
        cast(level);
        move(0);
        MomentFilm.start(REEL, FilmClock.tick());
    }

    /** Over, skipped or left: nothing of it is anywhere. */
    static void end() {
        if (set == null) return;
        MomentFilm.stop(REEL);
        DialogueScreen.receive(DialoguePayload.close(TALK));
        for (EndbornEntity e : CAST) { DialogueScreen.STAND_INS.remove(e.getId()); e.discard(); }
        CAST.clear();
        if (Minecraft.getInstance().level == set.level) set.strike();
        set = null;
    }

    public static float t(float partial) { return set == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }

    // ------------------------------------------------------------------ who is in it

    private static void cast(ClientLevel level) {
        // (Which clothes a Strider wears goes by its id: the runner is somebody who was out on the hills when they came down.)
        add(level, Kind.STRIDER, 3);
        add(level, Kind.FIRST, 0);
        for (int i = 0; i < GUARDS.length; i++) add(level, i < HAULERS ? Kind.HAULER : Kind.STRIDER, new int[] {0, 1, 2, 1, 0}[i]);
    }
    private static void add(ClientLevel level, Kind kind, int clothes) {
        EndbornEntity e = new EndbornEntity(ModEntities.ENDBORN.get(), level);
        e.setId(ID - CAST.size());
        e.setUUID(new UUID((CAST.size() + 1) * 1024L, clothes));
        e.kind(kind);
        e.setSilent(true);
        e.noPhysics = true;
        e.setNoGravity(true);
        CAST.add(e);
        DialogueScreen.STAND_INS.put(e.getId(), () -> e);
    }

    /** Everyone where they are at tick {@code t}. */
    private static void move(int t) {
        if (set == null) return;
        EndbornEntity runner = CAST.get(RUNNER), king = CAST.get(KING_IS);
        Vec3 comes = runner(t), face = comes.add(0, t < STOPS ? 2.6 : 1.9, 0), head = KING.add(-.1, 2.35, 0);
        put(runner, comes, heads(t), t < BRAKES ? 4 : (float) Math.toDegrees(-Math.atan2(head.y - face.y, head.x - face.x)), heads(t + 4) - heads(t), 1, Act.RUNS_IN, t);
        put(king, KING, 90, Mth.clamp((float) Math.toDegrees(Math.atan2(head.y - face.y, head.x - face.x)), -10, 30), 0, .3F, Act.ENTHRONED, t);
        for (int i = 0; i < GUARDS.length; i++) {
            Vec3 at = new Vec3(GUARDS[i][0], FLOOR, GUARDS[i][1]);
            float yaw = at.z < MIDDLE ? 0 : 180;
            // They stand as they stand; only their heads come round after whoever is running.
            float to = (float) (Mth.atan2(-(face.x - at.x), face.z - at.z) * Mth.RAD_TO_DEG);
            put(CAST.get(2 + i), at, yaw, 6, Mth.clamp(Mth.wrapDegrees(to - yaw), -62, 62), .3F, Act.WATCH, 40 + t);
        }
    }
    /** {@code e} at {@code cell}, facing {@code yaw}, its head {@code turned} from that, and coming round to it by {@code quick} of the way a tick. */
    private static void put(EndbornEntity e, Vec3 cell, float yaw, float pitch, float turned, float quick, Act act, int ticks) {
        Vec3 at = set.at(cell);
        boolean first = !e.isAddedToLevel();
        float head = first ? yaw + turned : e.getYHeadRot() + Mth.wrapDegrees(yaw + turned - e.getYHeadRot()) * quick, look = first ? pitch : Mth.lerp(.35F, e.getXRot(), pitch);
        float was = e.getYRot();
        e.setOldPosAndRot();
        e.setPos(at);
        e.setYRot(yaw);
        e.setXRot(look);
        // (Its own tick turns the body after the head: it stands as it is put, and turns from where it was put before.)
        e.yBodyRotO = first ? yaw : was;
        e.yBodyRot = yaw;
        e.yHeadRotO = e.yHeadRot;
        e.setYHeadRot(head);
        e.setOnGround(true);
        e.act(act, ticks);
        if (!first) return;
        e.yHeadRotO = head;
        e.setOldPosAndRot();
        set.level.addEntity(e);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (set == null || Minecraft.getInstance().isPaused()) return;
        if (Minecraft.getInstance().level != set.level) { end(); return; }
        float t = t(0);
        if (t < 0) return;
        boolean up = set.stand();
        if (up && !stands) stood = (int) t;
        stands |= up;
        move((int) t);
    }

    /** Whoever else is up there (somebody falling past, a bird) is not in it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void others(RenderLivingEvent.Pre<?, ?> event) {
        if (set == null || !playing() || event.getEntity() instanceof EndbornEntity e && CAST.contains(e)) return;
        if (set.box().contains(event.getEntity().position())) event.setCanceled(true);
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        float t = t((float) event.getPartialTick());
        if (t >= 0 && event.usedConfiguredFov()) event.setFOV(lens(t)[6]);
    }

    // ------------------------------------------------------------------ what is heard

    private static void sound(int at) {
        // MUSIC HOOK (the user's own cue): under the whole scene, from the black before it to the cut after "find out".
        if (at == 0) here(SoundEvents.RESPAWN_ANCHOR_AMBIENT, new Vec3(68, 12, MIDDLE), 1.6F, .5F);
        // Its feet, every one of them where it lands: iron grating outside, then plate, then stone. Before there is anything to see.
        double went = strides(at), was = strides(at - 1);
        if (at > 0 && at <= STOPS && Math.floor(went) != Math.floor(was)) {
            Vec3 foot = runner(at);
            boolean iron = foot.x < 47;
            here(iron ? SoundEvents.COPPER_GRATE_STEP : SoundEvents.DEEPSLATE_TILES_STEP, foot, iron ? 1.6F : 1.3F, (Math.floor(went) % 2 == 0 ? .74F : .82F));
        }
        if (at == BRAKES + 1) here(SoundEvents.DEEPSLATE_BREAK, runner(at), .9F, .6F);
        if (at == KNEELS - 2) here(SoundEvents.PLAYER_SMALL_FALL, runner(at), 1.2F, .6F);
        if (at == SAYS) say(RUNNER, Component.translatable("entity.heroesevolved.endborn"), RUNNER_LINE, RUNNER_VOICE);
        if (at == SHOT_C) DialogueScreen.receive(DialoguePayload.close(TALK));
        if (at == SHOT_C + 2) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, .8F, .6F);
        if (at == ANSWERS) say(KING_IS, Component.translatable("entity.heroesevolved.the_first").withStyle(s -> s.withColor(0xB56CFF)), KING_LINE, KING_VOICE);
        if (at == ANSWERS + 26) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, 1, .55F);
        if (at == CUT) {
            DialogueScreen.receive(DialoguePayload.close(TALK));
            MomentFilm.play(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), .9F, .5F);
        }
    }
    /** Steps taken by {@code t}, counting the ones out of sight. */
    private static double strides(int t) { return run(t) / STRIDE * 2 + 20; }
    private static void here(SoundEvent sound, Vec3 cell, float volume, float pitch) {
        if (set == null) return;
        Vec3 at = set.at(cell);
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.HOSTILE, volume, pitch, SoundInstance.createUnseededRandom(), at.x, at.y, at.z));
    }
    private static void say(int who, Component name, String line, int voice) {
        DialogueScreen.receive(new DialoguePayload(TALK, who, CAST.get(who).getId(), name, Component.literal(line), List.of(), DialoguePayload.PASSING | DialoguePayload.HELD, voice));
    }
}
