package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.endportal.ChapterGeometry;
import com.jayptucker.heroesevolved.endportal.PlungeGeometry;
import com.jayptucker.heroesevolved.network.PlungePayload;
import com.jayptucker.heroesevolved.network.PlungeSeenPayload;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.endportal.PlungeGeometry.*;

/**
 * Being dragged into the End on this client (docs/end-portal.md, "What takes you through"; endportal/Plunge): what you see
 * of it, part by part. In your own eyes, the portal, and what comes out of it for you, until it has you; in your own eyes,
 * the fall through space, behind which the End loads; then, from outside, the breach over the island and each of you thrown
 * out of it; and the Dragon, as it lands and speaks. Beats and paths are {@link PlungeGeometry}'s. The drawing is
 * {@code setpiece/PlungeArt}, your hands {@link FloatingArms}.
 *
 * <p>Where anyone is while it hauls them in, or throws them out, is worked out here from the same path the server follows,
 * so that nothing jerks: your own game tells the server where you are. Hold Sneak to skip the fall, and to have heard
 * enough of the Dragon (it stops once everyone has).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class PlungeFilm {
    /** The breach's light, which the fall ends in and the island comes out of. */
    public static final int LIGHT = 0xD9F4F2;
    /** After the Dragon leaves the ground, your eyes are your own again. */
    private static final int LOOK_UP = LEAVES + 26;

    private static @Nullable PlungePayload now;
    private static @Nullable ClientLevel where;
    /** Whether this client's own player is in it, and which place they have. */
    private static int slot = -1;
    /** Ticks of the fall played here, or -1; and whether the server has been told this part is seen. */
    private static int fell = -1;
    private static boolean told, skipped;
    private static int sneakHeld;
    /** Where each one was as it took them off their feet. */
    private static final Map<UUID, Vec3> SWEPT = new HashMap<>();
    private static @Nullable CameraType before;
    /** Where this client was looking as it began. */
    private static float yaw0, pitch0;
    private static final Set<SoundInstance> OWN = Collections.newSetFromMap(new IdentityHashMap<>());

    private PlungeFilm() {}

    // ------------------------------------------------------------------ what the server says

    public static void accept(PlungePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (payload.part() == PlungePayload.STOP) { stop(); return; }
        if (mc.level == null || mc.player == null) return;
        boolean was = playing();
        quiet();
        FilmBodies.let(PlungeFilm.class);
        now = payload;
        where = mc.level;
        slot = payload.people().indexOf(mc.player.getUUID());
        told = skipped = false;
        sneakHeld = 0;
        fell = -1;
        switch (payload.part()) {
            case PlungePayload.PULL -> {
                SWEPT.clear();
                yaw0 = mc.player.getYRot();
                pitch0 = mc.player.getXRot();
            }
            case PlungePayload.SPACE -> fell = 0;
            case PlungePayload.GREET -> ChapterTitle.begin(mc.level, payload.at(), payload.in(), payload.people().size());
            default -> { }
        }
        if (slot < 0) return;
        if (!was) mc.getMusicManager().stopPlaying();
        if (mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen)) mc.setScreen(null);
        switch (payload.part()) {
            case PlungePayload.PULL -> { play(new Loop(SoundEvents.WARDEN_HEARTBEAT, Loop.DREAD)); play(new Loop(SoundEvents.BEACON_AMBIENT, Loop.HAUL)); }
            case PlungePayload.SPACE -> { play(new Loop(SoundEvents.BEACON_AMBIENT, Loop.HUM)); play(new Loop(SoundEvents.ELYTRA_FLYING, Loop.WIND)); }
            // (Its music, from the portal's opening to the Dragon's first word, is client/sound/PlungeMusic.)
            case PlungePayload.GREET -> play(new Loop(SoundEvents.ELYTRA_FLYING, Loop.AIR));
            default -> { }
        }
        HeroesEvolved.LOGGER.info("The plunge: part {}", payload.part());
    }

    public static void stop() {
        quiet();
        now = null;
        where = null;
        FilmBodies.let(PlungeFilm.class);
        slot = fell = -1;
        told = skipped = false;
        sneakHeld = 0;
        SWEPT.clear();
        ChapterTitle.end();
        view(null);
    }

    private static void quiet() {
        for (SoundInstance s : OWN) Minecraft.getInstance().getSoundManager().stop(s);
        OWN.clear();
    }

    /** The camera's own kind for a part of it; null gives back whichever they had. */
    private static void view(@Nullable CameraType type) {
        var options = Minecraft.getInstance().options;
        if (type == null) {
            if (before != null) { options.setCameraType(before); before = null; }
            return;
        }
        if (before == null) before = options.getCameraType();
        if (options.getCameraType() != type) options.setCameraType(type);
    }

    // ------------------------------------------------------------------ what is on

    public static @Nullable PlungePayload now() { return now; }
    private static boolean part(byte part) { return now != null && now.part() == part; }
    /** Whether this client is in it (not just looking on). */
    public static boolean playing() { return now != null && slot >= 0 && (!part(PlungePayload.GREET) || t(0) < last() + LOOK_UP); }
    /** The Dragon speaks: its lines run along the foot of the film. */
    public static boolean greeting() { return playing() && part(PlungePayload.GREET); }
    /** Ticks since the Dragon's first word, for the music it speaks over ({@code endportal/GreetingScore}); below 0, it hasn't begun, or there is none of it on. */
    public static float spoken() { return greeting() ? t(0) - SPEAKS : -1; }
    /** Ticks into the part, by the level's own clock (the fall's is this client's: {@link #space}); below 0 before it begins. */
    public static float t(float partial) {
        Minecraft mc = Minecraft.getInstance();
        return now == null || mc.level == null ? -1 : com.jayptucker.heroesevolved.client.FilmClock.since(now.start(), partial);
    }
    /** Ticks into the fall through space, or -1. */
    public static float space(float partial) {
        return fell < 0 || slot < 0 ? -1 : Math.min(LENGTH, fell + (Minecraft.getInstance().isPaused() || fell >= LENGTH || loading() ? 0 : partial));
    }
    /** The hands before your eyes while it hauls you in ({@link FloatingArms}): ticks into the pull, or -1. */
    public static float pulled(float partial) { return slot >= 0 && part(PlungePayload.PULL) ? t(partial) : -1; }
    /** When this client's own player is taken off their feet. */
    public static int sweeps() { return now == null || slot < 0 ? 0 : swept(slot, now.people().size()); }
    private static int last() { return now == null || now.marks().isEmpty() ? 0 : now.marks().getLast(); }
    private static boolean loading() { return Minecraft.getInstance().screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen; }

    /** The {@code i}th of those in it, if this client has them; never the one watching. */
    public static @Nullable AbstractClientPlayer friend(int i) {
        Minecraft mc = Minecraft.getInstance();
        if (now == null || mc.level == null || i >= now.people().size()) return null;
        return mc.level.getPlayerByUUID(now.people().get(i)) instanceof AbstractClientPlayer p && p != mc.player ? p : null;
    }
    public static int friends() { return now == null ? 0 : now.people().size(); }
    /** The one of those in it whose place is {@code i}, whoever they are. */
    public static @Nullable Player rider(int i) {
        Minecraft mc = Minecraft.getInstance();
        return now == null || mc.level == null ? null : mc.level.getPlayerByUUID(now.people().get(i));
    }

    // ------------------------------------------------------------------ every tick

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (now == null || mc.isPaused()) return;
        if (mc.level == null || mc.player == null) { stop(); return; }
        if (mc.level != where) {
            // Gone through: the next word (the fall) comes with it. Anyone who only looked on has nothing more to see.
            if (slot < 0) { stop(); return; }
            where = mc.level;
        }
        float t = t(0);
        if (part(PlungePayload.PULL)) haul(mc, t);
        else if (part(PlungePayload.ARRIVE)) arrive(mc, t);
        else if (part(PlungePayload.GREET)) greet(mc, t);
        if (slot < 0) {
            if (part(PlungePayload.PULL) && t > pull(now.people().size()) + 20) stop();
            return;
        }
        if (part(PlungePayload.GREET) && t >= last() + LOOK_UP && before != null) {
            // It is on its way up: theirs to watch, until the fight.
            view(null);
            return;
        }
        if (!playing()) return;
        mc.getToasts().clear();
        view(part(PlungePayload.PULL) || part(PlungePayload.SPACE) ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
        if (part(PlungePayload.SPACE)) fall(mc);
        else if (part(PlungePayload.GREET)) {
            if (t < ChapterGeometry.CUT) ChapterTitle.tick(mc.level);
            if (!told && t < last() && skip(mc)) seen();
        }
    }

    /** Sneak held long enough. */
    private static boolean skip(Minecraft mc) {
        if (!mc.options.keyShift.isDown()) { sneakHeld = 0; return false; }
        return ++sneakHeld >= SKIP_HOLD;
    }
    private static void seen() {
        told = true;
        sneakHeld = 0;
        PacketDistributor.sendToServer(PlungeSeenPayload.INSTANCE);
    }

    /** Everyone it has taken off their feet goes along its path, whoever's game this is; and all of them are dragged round to look at it, as their own lens is. */
    private static void haul(Minecraft mc, float t) {
        int count = now.people().size();
        for (int i = 0; i < count; i++) {
            Player p = rider(i);
            int sweep = swept(i, count);
            if (p != null && t >= LOOSE && t <= taken(i, count) + 3 && p.isAlive()) FilmBodies.look(PlungeFilm.class, p, now.at().add(0, .4, 0), .25F);
            if (p == null || t < sweep || t > taken(i, count) + 3) continue;
            Vec3 from = SWEPT.computeIfAbsent(p.getUUID(), id -> p.position());
            int turn = (i & 1) == 0 ? 1 : -1;
            put(p, hauled(from, now.at(), along(t - sweep - 1), turn), hauled(from, now.at(), along(t - sweep), turn));
        }
    }
    private static float along(float into) { return Mth.clamp(into / SWEEP_TICKS, 0, 1); }

    private static void arrive(Minecraft mc, float t) {
        int count = now.people().size();
        for (int i = 0; i < count; i++) {
            Player p = rider(i);
            float into = t - out(i, count);
            if (p == null || into < -OUT_READY || into > FLIGHT + 1) continue;
            put(p, flying(i, count, into - 1), flying(i, count, into));
        }
    }
    /** They watch it come, and stand looking up at its head for as long as it speaks. */
    private static void greet(Minecraft mc, float t) {
        if (t < 0 || t >= last() + LOOK_UP || !(mc.level.getEntity(now.dragon()) instanceof EnderDragon dragon)) { FilmBodies.let(PlungeFilm.class); return; }
        Vec3 to = dragon.position().add(now.in().scale(-7.4).add(0, 3.1, 0).scale(smooth(LANDS - 16, LANDS, t)));
        for (int i = 0; i < now.people().size(); i++) {
            Player p = rider(i);
            if (p != null && p.isAlive() && !p.isSpectator()) FilmBodies.look(PlungeFilm.class, p, to, .2F);
        }
    }
    /** Where the {@code i}th is, {@code into} ticks after they are thrown out. */
    private static Vec3 flying(int i, int count, float into) {
        Vec3 land = lands(now.at(), now.in(), i, count);
        return flies(waits(now.at(), now.in(), i, count), new Vec3(land.x, now.ground(i), land.z), Mth.clamp(into / FLIGHT, 0, 1));
    }

    /** {@code e} goes from {@code was} to {@code at} through this tick's frames. */
    private static void put(Entity e, Vec3 was, Vec3 at) {
        e.setPos(at);
        e.xo = e.xOld = was.x;
        e.yo = e.yOld = was.y;
        e.zo = e.zOld = was.z;
        e.setDeltaMovement(Vec3.ZERO);
        e.fallDistance = 0;
    }

    private static void fall(Minecraft mc) {
        // The End is still loading behind the dark: it begins once there is something to draw it over.
        if (loading() || fell < 0 || fell >= LENGTH) return;
        if (++fell >= LENGTH || skip(mc)) {
            skipped = fell < LENGTH;
            fell = LENGTH;
            quiet();
            seen();
            return;
        }
        if (fell < TEAR && fell % 28 == HEART) one(SoundEvents.WARDEN_HEARTBEAT, .6F, .8F);
        switch (fell) {
            case 3 -> one(SoundEvents.PORTAL_TRAVEL, .35F, .55F);
            case TURN + 10 -> one(SoundEvents.TRIDENT_RIPTIDE_1.value(), .5F, .5F);
            case TEAR -> { one(SoundEvents.GLASS_BREAK, .8F, .5F); one(SoundEvents.AMETHYST_CLUSTER_BREAK, .9F, .5F); }
            case TEAR + 5 -> { one(SoundEvents.GLASS_BREAK, 1, .4F); one(SoundEvents.WARDEN_SONIC_BOOM, .9F, .6F); one(SoundEvents.TRIDENT_THUNDER.value(), .9F, .5F); }
            case PULL -> one(SoundEvents.TRIDENT_RIPTIDE_3.value(), 1, .5F);
            case LIGHT_AT -> one(SoundEvents.BEACON_POWER_SELECT, .8F, .6F);
            default -> { }
        }
    }
    /** The heart they hear as they fall is the music's second beat of every two (endportal/PlungeScore). */
    private static final int LIGHT_AT = PlungeGeometry.LIGHT - 6, HEART = 14;

    // ------------------------------------------------------------------ what is seen of it

    /** The lens for this frame, or null with none of it on. */
    public static @Nullable TempestCamera.Shot shot(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!playing() || mc.player == null) return null;
        float t = t(partial);
        return switch (now.part()) {
            case PlungePayload.PULL -> pulling(mc.player.getEyePosition(partial), t);
            case PlungePayload.SPACE -> {
                float s = Math.max(0, space(partial));
                float[] look = PlungeGeometry.look(s);
                float shake = shake(s);
                yield new TempestCamera.Shot(mc.player.getEyePosition(partial), look[0] + shake * Mth.sin(s * 2.7F), look[1] + shake * .8F * Mth.sin(s * 3.3F + 1));
            }
            case PlungePayload.ARRIVE -> arriving(t, partial);
            case PlungePayload.GREET -> greeted(t, partial);
            default -> null;
        };
    }

    /** Dragged round to look at it, shaken by every tug; then nothing but it, coming up. */
    private static TempestCamera.Shot pulling(Vec3 eye, float t) {
        int sweep = sweeps();
        TempestCamera.Shot at = look(eye, now.at().add(0, Mth.lerp(smooth(4, HELD, t), .2, .9) - .9 * smooth(sweep, sweep + 8, t), 0));
        float turn = smooth(3, 15, t), tug = t < HELD ? 0 : (float) Math.exp(-((t - HELD) % JOLT_EVERY) / 2.6) * (1 - smooth(sweep, sweep + 3, t));
        float shake = VisualComfort.shakeScale() * (.5F * smooth(6, HELD, t) + 1.4F * tug + 1.8F * smooth(sweep, sweep + 6, t));
        return new TempestCamera.Shot(eye, yaw0 + Mth.wrapDegrees(at.yaw() - yaw0) * turn + shake * Mth.sin(t * 2.9F), Mth.lerp(turn, pitch0, at.pitch()) + shake * .8F * Mth.sin(t * 3.7F + 1) + 2.4F * tug);
    }

    /** How hard they are shaken in space, in degrees: it tears open, then has them. */
    private static float shake(float t) {
        return VisualComfort.shakeScale() * (.5F * (1 - smooth(0, 30, t)) + (t < TEAR ? 0 : 1.3F * (float) Math.exp((TEAR - t) / 7)) + (t < TEAR + 5 ? 0 : 1.6F * (float) Math.exp((TEAR + 5 - t) / 9)) + 1.5F * smooth(PULL, PlungeGeometry.LIGHT, t));
    }

    /** From before where they come down, low: the sky tears open over them, and out they come, at whoever is watching. */
    private static TempestCamera.Shot arriving(float t, float partial) {
        Vec3 at = now.at(), in = now.in(), side = across(in), mouth = breachAt(at, in);
        int count = now.people().size();
        float down = smooth(out(0, count) + 3, out(count - 1, count) + FLIGHT + 4, t), slow = t / PlungeGeometry.arrive(count);
        Vec3 from = at.add(in.scale(9.6 - 1.5 * slow - 1.4 * down)).add(side.scale(5.2 - 1.2 * slow)).add(0, 1.25 + .5 * down, 0);
        Vec3 focus = mouth.add(0, -1.1, 0).lerp(at.add(0, 1.15, 0), .16 + .78 * down);
        return look(clear(at.add(0, 1.6, 0), from), focus);
    }

    /** The titles as it comes ({@link ChapterTitle}); then the Dragon, close, and lower than it. */
    private static TempestCamera.Shot greeted(float t, float partial) {
        Vec3 at = now.at(), in = now.in(), side = across(in), stand = stands(at, in), chest = at.add(0, 1.4, 0);
        EnderDragon dragon = Minecraft.getInstance().level.getEntity(now.dragon()) instanceof EnderDragon d ? d : null;
        Vec3 body = dragon == null ? stand : dragon.getPosition(partial);
        Vec3 head = head(body.subtract(in.scale(7.4)).add(0, 3.1, 0), t), own = Minecraft.getInstance().player.getPosition(partial);
        int last = last(), shot = 0;
        for (int i = 0; i < now.marks().size(); i++) if (t >= now.marks().get(i) - 3) shot = i + 1;
        float into = shot == 0 ? t : t - (now.marks().get(shot - 1) - 3);
        if (t >= last + REARS - 2) {
            // Up it goes, and roars at the sky; and leaves them.
            float up = smooth(last + REARS, last + ROARS + 4, t), shake = VisualComfort.shakeScale() * .1F * (t < last + ROARS ? 0 : (float) Math.exp((last + ROARS - t) / 16));
            Vec3 from = at.subtract(in.scale(4.2 + 1.1 * up)).add(side.scale(-3.1)).add(0, .75, 0).add(shake * Mth.sin(t * 2.3F), shake * Mth.sin(t * 3.1F), 0);
            return look(clear(chest, from), head.lerp(body, .25).lerp(body.add(0, 3, 0), smooth(last + LEAVES - 6, last + LEAVES + 14, t)));
        }
        // The volume's title, past them, and the chapter's as it lands before them.
        if (t < ChapterGeometry.CUT) return ChapterTitle.shot(t);
        if (shot == 0) {
            // From where they stand, as its head comes down.
            float down = smooth(ChapterGeometry.CUT, BOWED + 4, t);
            return look(clear(chest, at.add(in.scale(1.6 + .7 * down)).add(side.scale(-3.4)).add(0, 1.15, 0)), head.add(in.scale(.8)).add(0, -.7, 0));
        }
        // (Every one of them looks a little under what it is of: its words are over the foot of the screen.)
        return switch ((shot - 1) % 4) {
            // Up close, under its eye.
            case 0 -> look(clear(chest, head.subtract(in.scale(4.5 - .005 * into)).add(side.scale(2.3)).add(0, -1, 0)), head.add(in.scale(.5)).add(0, -.75, 0));
            // Down at them, past its brow.
            case 1 -> look(clear(head.add(0, 3, 0), head.add(in.scale(3.3 - .003 * into)).add(side.scale(1.45)).add(0, 1.15, 0)), chest.lerp(head, .2).add(0, -.75, 0));
            // Past your own shoulder, from the side the others are on.
            case 2 -> look(clear(own.add(0, 1.5, 0), own.subtract(in.scale(3.3 - .004 * into)).add(side.scale(own.subtract(at).dot(side) > 0 ? -1.05 : 1.05)).add(0, 1.55, 0)), head.add(0, -1, 0));
            // The two sizes of them, from the side.
            default -> look(clear(chest, at.add(in.scale(5.8)).add(side.scale(12.6 - .008 * into)).add(0, 1.2, 0)), at.add(in.scale(6)).add(0, 1.7, 0));
        };
    }

    private static @Nullable Vec3 eased;
    private static float easedAt;
    /** Where its head is drawn, without its every word: or {@code guess}, before it is. */
    private static Vec3 head(Vec3 guess, float t) {
        Vec3 now = com.jayptucker.heroesevolved.entity.client.SealBody.point(com.jayptucker.heroesevolved.entity.client.SealBody.Point.CROWN);
        if (now == null || now.distanceToSqr(guess) > 60 * 60) now = guess;
        float since = t - easedAt;
        // (Close behind it while it comes down to them, or the lens is left looking at the sky.)
        eased = eased == null || since < 0 || since > 20 ? now : eased.lerp(now, 1 - Math.exp(-since / (t < SPEAKS ? 2.5 : 7)));
        easedAt = t;
        return eased;
    }

    /** The lens the island is filmed with, whatever anyone's own field of view: longer, the closer it is to say something. */
    @SubscribeEvent public static void lens(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov() || !playing()) return;
        if (part(PlungePayload.ARRIVE)) event.setFOV(58);
        if (!part(PlungePayload.GREET)) return;
        float t = t((float) event.getPartialTick());
        int last = last(), shot = 0;
        for (int i = 0; i < now.marks().size(); i++) if (t >= now.marks().get(i) - 3) shot = i + 1;
        double own = Minecraft.getInstance().options.fov().get();
        event.setFOV(t >= last + REARS - 2 ? Mth.lerp(smooth(last + LEAVES, last + LOOK_UP, t), 48, own) : t < ChapterGeometry.CUT ? ChapterGeometry.LENS : shot == 0 ? 40 : switch ((shot - 1) % 4) { case 0 -> 44; case 1 -> 42; case 2 -> 40; default -> 50; });
    }

    /** {@code from}, or as near it as {@code anchor} can be seen from, and never under the ground. */
    private static Vec3 clear(Vec3 anchor, Vec3 from) {
        Minecraft mc = Minecraft.getInstance();
        int x = Mth.floor(from.x), z = Mth.floor(from.z);
        double floor = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + .45;
        if (from.y < floor && floor < from.y + 5) from = new Vec3(from.x, floor, from.z);
        HitResult hit = mc.level.clip(new ClipContext(anchor, from, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS ? from : hit.getLocation().lerp(anchor, .06);
    }

    private static TempestCamera.Shot look(Vec3 from, Vec3 at) {
        Vec3 look = at.subtract(from);
        return new TempestCamera.Shot(from, (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG), (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    @SubscribeEvent public static void roll(ViewportEvent.ComputeCameraAngles event) {
        if (!playing()) return;
        float partial = (float) event.getPartialTick();
        if (part(PlungePayload.SPACE)) { float s = Math.max(0, space(partial)); event.setRoll(PlungeGeometry.look(s)[2] + shake(s) * .7F * Mth.sin(s * 2.1F + 2)); }
        else if (part(PlungePayload.PULL)) {
            float into = t(partial) - sweeps();
            event.setRoll(into <= 0 ? 1.2F * Mth.sin(t(partial) * .3F) * smooth(6, HELD, t(partial)) : 4.6F * into * into / SWEEP_TICKS * ((slot & 1) == 0 ? 1 : -1));
        }
    }

    // ------------------------------------------------------------------ what covers the screen

    /** (Under what is said: see {@code DialogueScreen.drawPassing}.) */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void over(RenderGuiEvent.Post event) {
        if (!playing()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true), t = t(partial);
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        switch (now.part()) {
            case PlungePayload.PULL -> {
                int taken = sweeps() + SWEEP_TICKS;
                fill(g, 0, smooth(taken - 5, taken - 1, t));
            }
            case PlungePayload.SPACE -> {
                float s = space(partial);
                fill(g, 0, loading() ? 1 : 1 - Mth.clamp((s - 1) / FADE, 0, 1));
                float flash = s < TEAR + 5 ? 0 : .5F * (1 - Mth.clamp((s - TEAR - 5) / 6, 0, 1)) * VisualComfort.flashAlpha(255) / 255F;
                float light = smooth(PlungeGeometry.LIGHT - 12, PlungeGeometry.LIGHT, s);
                // Skipped, or the others still falling: it dims, so that nobody sits before a white screen.
                fill(g, skipped ? 0 : LIGHT, Math.max(flash, light));
                if (s < LENGTH) hint(g, w, 10, sneakHeld / (float) SKIP_HOLD, "hud.heroesevolved.flare.skip");
                else if (friends() > 1) hint(g, w, 10, 0, "hud.heroesevolved.plunge.others");
            }
            case PlungePayload.ARRIVE -> {
                bars(g, w, h, 1);
                fill(g, skipped ? 0 : LIGHT, 1 - smooth(0, 9, t));
                // To black before the titles.
                if (now.dragon() >= 0) fill(g, 0, ChapterGeometry.black(Math.min(-.01F, t - PlungeGeometry.arrive(friends()))));
            }
            case PlungePayload.GREET -> {
                float in = 1 - smooth(last() + LOOK_UP - 12, last() + LOOK_UP - 1, t);
                fill(g, 0, ChapterGeometry.black(Math.max(0, t)));
                bars(g, w, h, in);
                if (t < last()) hint(g, w, Math.round(h * .11F) / 2 - 4, sneakHeld / (float) SKIP_HOLD, told ? "hud.heroesevolved.plunge.others" : "hud.heroesevolved.flare.skip");
            }
            default -> { }
        }
    }
    private static void fill(GuiGraphics g, int rgb, float alpha) { if (alpha > .003F) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(255 * Math.min(1, alpha)) << 24 | rgb & 0xFFFFFF); }
    private static void bars(GuiGraphics g, int w, int h, float in) {
        int bar = Math.round(h * .11F * in);
        if (bar <= 0) return;
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
    }
    private static void hint(GuiGraphics g, int w, int y, float held, String key) {
        var font = Minecraft.getInstance().font;
        Component text = Component.translatable(key);
        int x = w - 12 - font.width(text);
        g.drawString(font, text, x, y, 0x99FFFFFF, false);
        if (held > 0) g.fill(x, y + 10, x + Math.round(font.width(text) * Math.min(1, held)), y + 11, 0xFFFFD27A);
    }

    /** And over the screen the End loads behind. */
    @SubscribeEvent public static void loading(ScreenEvent.Render.Post event) {
        if (playing() && event.getScreen() instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) event.getGuiGraphics().fill(0, 0, event.getScreen().width, event.getScreen().height, 0xFF000000);
    }

    // ------------------------------------------------------------------ held, and nothing else on the screen

    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (now == null || slot < 0) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }
    @SubscribeEvent public static void turn(CalculatePlayerTurnEvent event) { if (playing()) event.setMouseSensitivity(-1 / 3D); }
    @SubscribeEvent public static void hands(InputEvent.InteractionKeyMappingTriggered event) {
        if (now != null && slot >= 0) { event.setCanceled(true); event.setSwingHand(false); }
    }
    @SubscribeEvent public static void hand(RenderHandEvent event) { if (playing()) event.setCanceled(true); }
    @SubscribeEvent public static void nameTag(RenderNameTagEvent event) { if (playing()) event.setCanRender(net.neoforged.neoforge.common.util.TriState.FALSE); }
    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) { if (playing()) event.setCanceled(true); }

    /** Nobody is there until the breach throws them out. */
    @SubscribeEvent public static void unseen(RenderPlayerEvent.Pre event) {
        if (!playing() || !part(PlungePayload.ARRIVE)) return;
        int i = now.people().indexOf(event.getEntity().getUUID());
        if (i >= 0 && t(event.getPartialTick()) < out(i, now.people().size())) event.setCanceled(true);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { stop(); }

    // ------------------------------------------------------------------ what is heard

    private static void one(SoundEvent sound, float volume, float pitch) { play(SimpleSoundInstance.forUI(sound, pitch, volume)); }
    private static void play(SoundInstance s) {
        OWN.add(s);
        Minecraft.getInstance().getSoundManager().play(s);
    }

    /** What is under the portal, louder as it has hold; space's own hum; the wind of the fall; the thin air of the island, until it lands there. */
    private static final class Loop extends AbstractTickableSoundInstance {
        static final int DREAD = 0, HAUL = 1, HUM = 2, WIND = 3, AIR = 4;
        private final int kind;

        Loop(SoundEvent sound, int kind) {
            super(sound, SoundSource.MASTER, SoundInstance.createUnseededRandom());
            this.kind = kind;
            looping = relative = true;
            attenuation = Attenuation.NONE;
            volume = .01F;
            pitch = .5F;
        }

        @Override public void tick() {
            if (!playing() || !part(kind < HUM ? PlungePayload.PULL : kind == AIR ? PlungePayload.GREET : PlungePayload.SPACE)) { stop(); return; }
            float t = kind < HUM || kind == AIR ? t(0) : Math.max(0, space(0)), sweep = sweeps();
            volume = Math.max(.001F, switch (kind) {
                case DREAD -> .9F * smooth(4, HELD, t);
                case HAUL -> .7F * smooth(0, HELD, t) + .3F * smooth(sweep, sweep + 10, t);
                case HUM -> .35F * smooth(0, 20, t) * (1 - smooth(TEAR, OPEN, t));
                case AIR -> .1F * smooth(0, 50, t) * (1 - smooth(LANDS - 4, LANDS + 30, t));
                default -> .16F + .22F * smooth(TURN, TURNED, t) + .6F * smooth(OPEN, PlungeGeometry.LIGHT, t);
            });
            pitch = kind == DREAD ? 1.1F : kind == HAUL ? .5F + .9F * smooth(sweep - 10, sweep + SWEEP_TICKS, t) : kind == HUM || kind == AIR ? .5F : .5F + .6F * smooth(TEAR, PlungeGeometry.LIGHT, t);
        }

        @Override public boolean canStartSilent() { return true; }
    }

    /** Only its own sounds in the fall, and its music. */
    @SubscribeEvent public static void hush(PlaySoundEvent event) {
        if (event.getSound() != null && playing() && part(PlungePayload.SPACE) && !OWN.contains(event.getOriginalSound())
                && !com.jayptucker.heroesevolved.client.sound.PlungeMusic.is(event.getOriginalSound().getLocation())) event.setSound(null);
    }
}
