package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.CastOffPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.endgame.CastOffGeometry.*;

/**
 * Everyone out of lives against the Dragon (the user, December 24, 2026: "if everybody goes down during the dragon fight,
 * specifically, he will throw everybody off the side of the end and it will send them back to the overworld"). It drags them
 * to the rim on their knees, lands before them, has one thing to say, and beats its wings: they go off the End, down into the
 * dark, and come round at home ({@link EndBattle#returnHome}) with everything they carried and every life back. The fight is
 * lost, and the next one begins from the start.
 *
 * <p>The fight's stage is {@link EndBattle#GREETING} meanwhile, as when it speaks before the fight: nothing hits it, and
 * nothing touches them ({@code endportal/Plunge.watching}). Beats and places are {@link CastOffGeometry}'s, shared with the
 * film ({@code client/hole/CastOffFilm}); the console shows it on its own ({@link CastOffRehearsal}).</p>
 *
 * <p><b>Nothing here may give away who it is</b> ({@link Greeting}).</p>
 */
public final class CastOff {
    /** How low it speaks: as it did before the fight. */
    private static final int VOICE = 50;

    final ServerLevel level;
    final EnderDragon dragon;
    /** The middle of their line, the way in from it, and the ground the Dragon lands on. */
    final Vec3 at, in, stand;
    /** Everyone in it, as the players they are, and where each kneels. */
    private final Map<UUID, ServerPlayer> people = new LinkedHashMap<>();
    private final Map<UUID, Vec3> marks = new LinkedHashMap<>();
    /** Whether it plays at all: its film is off, and they are only sent home. */
    private final boolean film;
    /** The console's showing: nobody is sent home by it. */
    private final boolean show;
    private final int last, count;
    private int t = -1;
    private String was = "";

    CastOff(ServerLevel level, EnderDragon dragon, List<ServerPlayer> all, double floor, boolean show) {
        this.level = level;
        this.dragon = dragon;
        this.show = show;
        film = show || Cutscenes.on(Cutscene.CAST_OFF);
        count = all.size();
        Vec3[] rim = rim(level, floor, count);
        at = rim[0];
        in = rim[1];
        Vec3 before = stands(at, in);
        stand = new Vec3(before.x, EndGeometry.waveHeight(level, before.x, before.z, at.y + .1) - .1, before.z);
        last = SPEAKS + Speech.ticks(line());
        int slot = 0;
        for (ServerPlayer p : all) {
            people.put(p.getUUID(), p);
            Vec3 mark = mark(at, in, slot++, count);
            marks.put(p.getUUID(), new Vec3(mark.x, ground(level, mark, at.y), mark.z));
        }
        HeroesEvolved.LOGGER.info("Everyone is out of lives: the Dragon throws {} off the End at {}", count, BlockPos.containing(at).toShortString());
    }

    static Component line() { return Component.translatable("endgame.heroesevolved.castoff.line"); }

    // ------------------------------------------------------------------
    // Where
    // ------------------------------------------------------------------

    /**
     * Where on the rim, and the way in from there: ground they and the Dragon can stand on, the sheer edge behind them, and
     * nothing past it but the dark.
     */
    static Vec3[] rim(ServerLevel level, double floor, int count) {
        Vec3 centre = new Vec3(.5, floor, .5), best = null, way = null;
        double least = Double.MAX_VALUE;
        for (int turn = 0; turn < 32; turn++) {
            double a = turn * Math.PI / 16;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), in = out.reverse();
            // The last ground on the way out, with a good way of nothing after it.
            double edge = -1;
            int bare = 0;
            for (double d = 24; d < 150 && bare < 14; d++) {
                if (surface(level, centre.add(out.scale(d))) > floor - 14) { edge = d; bare = 0; } else bare++;
            }
            if (edge < 40 || bare < 14) continue;
            Vec3 at = centre.add(out.scale(edge - FROM_RIM));
            double y = surface(level, at), rough = 0;
            if (y < floor - 14) continue;
            at = new Vec3(at.x, y, at.z);
            for (int slot = 0; slot < count; slot++) rough += 3 * Math.min(12, Math.abs(surface(level, mark(at, in, slot, count)) - y));
            Vec3 lands = stands(at, in);
            for (int i = -2; i <= 2; i++) rough += Math.min(12, Math.abs(surface(level, lands.add(across(in).scale(i * 3))) - y));
            // (Not a cliff between it and them, nor a tower over them.)
            for (double d = 3; d < 15; d += 3) rough += Math.min(12, Math.abs(surface(level, at.add(in.scale(d))) - y));
            if (rough < least) { least = rough; best = at; way = in; }
        }
        // (An island blown to pieces, or a floor built for a test: out from the middle, wherever that is.)
        if (best == null) return new Vec3[]{new Vec3(.5, Math.max(surface(level, new Vec3(.5, 0, 20.5)), floor), 20.5), new Vec3(0, 0, -1)};
        return new Vec3[]{best, way};
    }

    private static double surface(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at.x, 64, at.z);
        level.getChunk(pos);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
    }
    private static double ground(ServerLevel level, Vec3 at, double fallback) {
        double y = surface(level, at);
        return Math.abs(y - fallback) > 6 ? fallback : y;
    }

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    int t() { return Math.max(0, t); }
    int length() { return CastOffGeometry.length(last); }
    /** Whether {@code p} is in it now: nothing hurts them, and they do nothing. */
    public static boolean watching(ServerPlayer p) {
        EndBattle.Encounter e = EndBattle.current();
        return e != null && e.castOff != null && e.castOff.has(p);
    }
    /** Whether {@code p} is in it, and still here. */
    boolean has(ServerPlayer p) { return people.containsKey(p.getUUID()); }
    boolean grounded() { return t >= LANDS; }

    /** Whether what clients should show of its body has changed since this was last asked. */
    boolean changed() {
        SealView now = view(SealView.EMPTY);
        String is = now.action() + "/" + now.flags();
        boolean out = !is.equals(was);
        was = is;
        return out;
    }

    /** What clients pose its body by, over {@code base} (the fight's own). */
    SealView view(SealView base) {
        int action = -1, age = 0, windup = 0, flags = grounded() ? 0 : SealView.AIRBORNE, after = t - last;
        if (t >= COMES && t < LANDS + 20) { action = Move.DESCENT.ordinal(); age = t - COMES; windup = LANDS - COMES - 1; }
        else if (after >= RAISES) { action = Move.GALE.ordinal(); age = after - RAISES; windup = Move.GALE.windup; }
        if (t >= BOWS - 6 && after < RAISES) flags |= SealView.BOWED;
        if (t >= SPEAKS && t < SPEAKS + DialogueTiming.ticks(line().getString())) flags |= SealView.TALKING;
        return new SealView(action, age, windup, flags, 0, 0, -1, 0, base.knots(), base.health(), base.at());
    }

    // ------------------------------------------------------------------
    // Its beats
    // ------------------------------------------------------------------

    /** One server tick; true once everyone has gone. */
    boolean tick() {
        people.values().removeIf(ServerPlayer::hasDisconnected);
        if (!film || people.isEmpty() || dragon.isRemoved()) {
            for (ServerPlayer p : List.copyOf(people.values())) home(p);
            return true;
        }
        t++;
        if (t == 0) {
            List<Integer> ids = new ArrayList<>();
            for (ServerPlayer p : people.values()) ids.add(p.getId());
            // (Everyone who can see it is told, and only those in it watch it as a film.)
            tell(new CastOffPayload(level.getGameTime(), at, in, dragon.getId(), last, ids, List.copyOf(marks.values())));
        }
        carry(t < LANDS ? comes(stand, in, t) : stand);
        int slot = 0;
        for (ServerPlayer p : List.copyOf(people.values())) kneeling(p, slot++);
        beats();
        if (t < length()) return false;
        for (ServerPlayer p : List.copyOf(people.values())) home(p);
        return true;
    }

    /** One of them: on their knee by the rim, then off it. */
    private void kneeling(ServerPlayer p, int slot) {
        LastCut.down(p);
        p.fallDistance = 0;
        Vec3 mark = marks.get(p.getUUID());
        if (t < SET || mark == null) return;
        float x = t - taken(last, slot, count);
        if (x < 0) {
            if (t == SET || p.position().distanceToSqr(mark) > .5) EndBattle.place(p, level, mark, SealGeometry.yaw(in), 6);
            else p.setDeltaMovement(Vec3.ZERO);
            if (t % 20 == SET) ArmPosePayload.show(p, ArmPose.END_SPENT, 45);
            return;
        }
        if (x < 1) {
            ArmPosePayload.show(p, ArmPose.END_SWEPT, HOME + 10);
            sound(p.position(), SoundEvents.WITHER_SHOOT, 1.2F, .6F);
        }
        // Their own game moves them, along the same path (client/hole/CastOffFilm): the server only follows. A test's has none.
        p.setDeltaMovement(Vec3.ZERO);
        if (p instanceof FakePlayer) { Vec3 to = thrown(mark, in, slot, count, x); p.absMoveTo(to.x, to.y, to.z, p.getYRot(), p.getXRot()); }
    }

    private void beats() {
        Vec3 head = dragon.head.position();
        int after = t - last;
        if (t == 2) sound(at, SoundEvents.ENDER_DRAGON_GROWL, 9, .55F);
        if (t >= COMES && t < LANDS && (t - COMES) % 12 == 5) sound(dragon.position(), SoundEvents.ENDER_DRAGON_FLAP, 6, .7F);
        if (t == LANDS) {
            CameraShakePayload.sendAround(level, stand, 90, .7F, 24);
            sound(stand, SoundEvents.GENERIC_EXPLODE.value(), 4, .45F);
            sound(stand, SoundEvents.WARDEN_STEP, 3, .5F);
            SetPiecePayload.sendSeeded(level, Piece.END_BATTLE_IMPACT, stand.add(0, .2, 0), stand, 6, null, 0, 0);
        }
        if (t == BOWS) sound(head, SoundEvents.ENDER_DRAGON_AMBIENT, 2.5F, .5F);
        if (t == SPEAKS) {
            sound(head, SoundEvents.ENDER_DRAGON_AMBIENT, 1.6F, .42F);
            for (ServerPlayer p : people.values()) Speech.voice(p, Greeting.NAME, VOICE, line(), false);
        }
        if (after == RAISES) {
            SetPiecePayload.sendSeeded(level, Piece.END_SEAL_WARNING, stand, stand.subtract(in.scale(SealGeometry.GALE_RADIUS)), 1, dragon, 0, SealFight.seed(Move.GALE, 0, Move.GALE.windup));
            sound(stand, SoundEvents.BREEZE_WHIRL, 6, .5F);
            sound(head, SoundEvents.ENDER_DRAGON_GROWL, 7, .7F);
        }
        for (int beat = 0; beat < 3; beat++) if (after == BEATS + beat * SealGeometry.GALE_BEAT) {
            sound(stand, SoundEvents.ENDER_DRAGON_FLAP, 9, .5F + .06F * beat);
            sound(stand, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 6, .5F);
            CameraShakePayload.sendAround(level, at, 60, beat == 0 ? .8F : .35F, beat == 0 ? 20 : 10);
        }
        if (after == BEATS + 1) sound(at, SoundEvents.WARDEN_SONIC_BOOM, 3, .55F);
        if (after == BEATS + OUTSIDE + 8) sound(head, SoundEvents.ENDER_DRAGON_GROWL, 9, .8F);
    }

    /** {@code p} has seen enough of it: they are home now. */
    public static boolean seen(ServerPlayer p) {
        if (CastOffRehearsal.seen(p)) return true;
        EndBattle.Encounter e = EndBattle.current();
        if (e == null || e.castOff == null || !e.castOff.has(p)) return false;
        e.castOff.home(p);
        return true;
    }

    /** {@code p} comes round at home, whole, with every life back and all they carried, and gets their breath. */
    private void home(ServerPlayer p) {
        people.remove(p.getUUID());
        ArmPosePayload.clearIf(p, ArmPose.END_SPENT);
        ArmPosePayload.clearIf(p, ArmPose.END_SWEPT);
        if (show || p.hasDisconnected() || p.isRemoved()) return;
        hush(p);
        BossLives.set(p, BossLives.Fight.FINALE, 0);
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.fallDistance = 0;
        EndBattle.returnHome(p);
        PacketDistributor.sendToPlayer(p, CastOffPayload.HOME);
        ArmPosePayload.show(p, ArmPose.END_SPENT, KNEELS);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_BIG_FALL, SoundSource.PLAYERS, 1, .7F);
        p.sendSystemMessage(Spent.says("lives.heroesevolved.castoff"));
    }
    /** How long they stay on their knee once they are home. */
    static final int KNEELS = 60;

    /** The fight was called off in the middle of it: everyone still in it is on level ground again. */
    void stop() {
        for (ServerPlayer p : List.copyOf(people.values())) {
            people.remove(p.getUUID());
            if (p.hasDisconnected()) continue;
            hush(p);
            ArmPosePayload.clearIf(p, ArmPose.END_SPENT);
            ArmPosePayload.clearIf(p, ArmPose.END_SWEPT);
            PacketDistributor.sendToPlayer(p, CastOffPayload.STOP);
            if (p.level() == level && t >= SET) EndBattle.place(p, level, marks.getOrDefault(p.getUUID(), at), SealGeometry.yaw(in), 0);
        }
    }

    /** What it was saying leaves their box. */
    private void hush(ServerPlayer p) {
        Dialogue.Talk talk = Dialogue.of(p);
        if (t >= SPEAKS && t < last && talk != null && talk.passing()) Dialogue.end(talk);
    }

    private void tell(CastOffPayload word) {
        for (ServerPlayer p : level.players()) if (has(p) || p.position().distanceToSqr(at) < 200 * 200) PacketDistributor.sendToPlayer(p, word);
    }

    /** The body goes to {@code to}, facing them, sent to every client this tick (as {@link Greeting} carries it). */
    private void carry(Vec3 to) {
        if (dragon.getPhaseManager().getCurrentPhase().getPhase() != EnderDragonPhase.HOVERING) dragon.getPhaseManager().setPhase(EnderDragonPhase.HOVERING);
        Vec3 by = to.subtract(dragon.position());
        dragon.setPos(to);
        dragon.setDeltaMovement(by.lengthSqr() > 400 ? Vec3.ZERO : by);
        dragon.hasImpulse = true;
        float yaw = SealGeometry.yaw(in.reverse());
        dragon.setYRot(yaw);
        dragon.setYHeadRot(yaw);
        dragon.yBodyRot = yaw;
    }

    private void sound(Vec3 from, SoundEvent sound, float volume, float pitch) { level.playSound(null, from.x, from.y, from.z, sound, SoundSource.HOSTILE, volume, pitch); }

    /** For the admin menu. */
    String status() { return "Everyone is out of lives: the Dragon is throwing them off the End (" + t() + " / " + length() + " ticks)"; }
}
