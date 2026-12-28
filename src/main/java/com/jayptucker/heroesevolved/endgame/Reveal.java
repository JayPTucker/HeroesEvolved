package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.RevealPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarStalk;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.endgame.RevealGeometry.*;

/**
 * The Dragon's fall and Sylar's reveal as one cutscene for everybody there (docs/the-living-seal.md, "The reveal"; the user,
 * December 28, 2026: "sylar revealing himself from being the dragon should be a cutscene so peter and claire stop attacking him
 * during him speaking"). It has them all stand in a line before where the Dragon comes down, Peter at one end of it and Claire at
 * the other, and moves the Dragon and then him along {@link RevealGeometry}'s path; what he says and when is the fight's own
 * ({@link EndBattle.Encounter}, FALL and CHANGE), which plays without this where the film is switched off.
 *
 * <p>Nobody fights until his last word is out ({@link Words}), with or without the film: his last lines were once said into a
 * fight already on.</p>
 */
public final class Reveal {
    final ServerLevel level;
    /** Where the Dragon comes down and he stands up, and the flat way from there to them. */
    final Vec3 lay, to;
    /** Whether it was on the ground when it was beaten; and the tick this was begun on. */
    private final boolean grounded;
    private final int from, count;
    /** Everyone in it, as the players they are, and where each stands. Then Peter and Claire. */
    private final Map<UUID, ServerPlayer> people = new LinkedHashMap<>();
    private final Map<UUID, Vec3> marks = new LinkedHashMap<>();
    private final List<CompanionEntity> friends = new ArrayList<>();
    private final Set<UUID> seen = new HashSet<>();
    private int t;
    /** What was last told, and to begin when. */
    private @Nullable RevealPayload told;
    private long toldStart;

    Reveal(ServerLevel level, List<ServerPlayer> all, List<CompanionEntity> with, Vec3 near, double floor, boolean grounded, int from) {
        this.level = level;
        this.grounded = grounded;
        this.from = from;
        friends.addAll(with);
        count = all.size() + with.size();
        Vec3[] stage = stage(level, near, floor, count);
        lay = stage[0];
        to = stage[1];
        // Peter at one end of the line, Claire at the other, with everyone else between them.
        int slot = 0;
        for (CompanionEntity c : with) marks.put(c.getUUID(), stands(c.role() == CompanionEntity.Role.PETER ? slot++ : count - 1));
        for (ServerPlayer p : all) {
            people.put(p.getUUID(), p);
            marks.put(p.getUUID(), stands(slot++));
        }
        t = from;
        HeroesEvolved.LOGGER.info("The Dragon falls at {}, before {} of them", BlockPos.containing(lay).toShortString(), count);
    }

    private Vec3 stands(int slot) {
        Vec3 mark = mark(lay, to, slot, count);
        return new Vec3(mark.x, ground(level, mark, lay.y), mark.z);
    }

    // ------------------------------------------------------------------
    // Where
    // ------------------------------------------------------------------

    /** Level ground near {@code near} with room for the Dragon, for all of them before it and for all of him behind; and the way they stand from it. */
    static Vec3[] stage(ServerLevel level, Vec3 near, double floor, int count) {
        Vec3 centre = EndGeometry.center(floor), best = null, way = null;
        double least = Double.MAX_VALUE;
        for (int gx = -6; gx <= 6; gx++) for (int gz = -6; gz <= 6; gz++) {
            Vec3 at = new Vec3(near.x + gx * 7, 0, near.z + gz * 7);
            double out = Math.hypot(at.x - centre.x, at.z - centre.z);
            // (Clear of the portal's pillar, and never near the edge.)
            if (out < 12 || out > 66) continue;
            double y = surface(level, at);
            if (Math.abs(y - floor) > 8) continue;
            at = new Vec3(at.x, y, at.z);
            double off = .22 * Math.hypot(gx * 7, gz * 7);
            if (off >= least) continue;
            for (int turn = 0; turn < 16; turn++) {
                double a = turn * Math.PI / 8, rough = off;
                Vec3 to = new Vec3(Math.cos(a), 0, Math.sin(a));
                for (int slot = 0; slot < count && rough < least; slot++) rough += 3 * step(level, mark(at, to, slot, count), y);
                // Under the Dragon, between it and them, and round them.
                for (int along = -6; along <= 20 && rough < least; along += 2) for (int side = -8; side <= 8; side += 4)
                    rough += (along > 0 && Math.abs(side) < 8 ? 1 : .5) * step(level, at.add(to.scale(along)).add(across(to).scale(side)), y);
                // And behind it, where there will be so many of him.
                for (int back = 8; back <= 22 && rough < least; back += 4) for (int side = -12; side <= 12; side += 6)
                    rough += .25 * step(level, at.subtract(to.scale(back)).add(across(to).scale(side)), y);
                if (rough < least) { least = rough; best = at; way = to; }
            }
        }
        // (An island blown to pieces, or a floor built for a test: where it is, whatever is there.)
        if (best == null) {
            Vec3 at = new Vec3(near.x, EndGeometry.waveHeight(level, near.x, near.z, floor), near.z), in = centre.subtract(at).multiply(1, 0, 1);
            return new Vec3[]{at, in.lengthSqr() < 1 ? new Vec3(0, 0, 1) : in.normalize()};
        }
        return new Vec3[]{best, way};
    }
    /** How far the ground at {@code at} is off {@code y}: a wall and a hole are both as bad as can be. */
    private static double step(ServerLevel level, Vec3 at, double y) { return Math.min(10, Math.abs(surface(level, at) - y)); }
    private static double surface(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at.x, 64, at.z);
        return level.hasChunkAt(pos) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) : level.getMinBuildHeight();
    }
    private static double ground(ServerLevel level, Vec3 at, double fallback) {
        double y = surface(level, at);
        return Math.abs(y - fallback) > 6 ? fallback : y;
    }
    /** A player's or a man's turn to look along {@code way}. (The Dragon's own is the other way round: {@link EndGeometry#yaw}.) */
    static float turned(Vec3 way) { return (float) Math.toDegrees(Math.atan2(-way.x, way.z)); }

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    int t() { return t; }
    boolean has(ServerPlayer p) { return people.containsKey(p.getUUID()); }
    /** Whether everybody still in it has seen enough. */
    boolean enough() {
        boolean any = false;
        for (ServerPlayer p : people.values()) if (!(p instanceof FakePlayer)) {
            if (!seen.contains(p.getUUID())) return false;
            any = true;
        }
        return any;
    }
    /** {@code p} has seen enough of it: over for all of them once everybody has. False if they are in no such film. */
    public static boolean seen(ServerPlayer p) {
        if (RevealRehearsal.seen(p)) return true;
        EndBattle.Encounter e = EndBattle.current();
        return e != null && e.scene != null && e.scene.enough(p);
    }
    boolean enough(ServerPlayer p) {
        if (!has(p)) return false;
        seen.add(p.getUUID());
        return true;
    }
    /** Where he is at the end of it, and begins his fight. */
    Vec3 stood() { return on(him(lay, to, count, Float.MAX_VALUE)); }

    // ------------------------------------------------------------------
    // Its beats
    // ------------------------------------------------------------------

    /**
     * One server tick of it, {@code at} ticks in, as {@code plan} has the rest of it: everybody where they stand, the Dragon on its way
     * down or lying there, or him on his way about.
     */
    void tick(int at, @Nullable EnderDragon dragon, @Nullable SylarEntity sylar, Plan plan) {
        t = at;
        people.values().removeIf(p -> p.hasDisconnected() || p.isRemoved() || !p.isAlive() || p.level() != level);
        friends.removeIf(c -> c.isRemoved() || !c.isAlive() || c.level() != level);
        tell(dragon, plan);
        for (ServerPlayer p : people.values()) {
            LastCut.down(p);
            p.fallDistance = 0;
            Vec3 mark = marks.get(p.getUUID());
            if (t <= from + 2 || p.position().distanceToSqr(mark) > .5) EndBattle.place(p, level, mark, turned(lay.subtract(mark)), 0);
            else p.setDeltaMovement(Vec3.ZERO);
        }
        for (CompanionEntity c : friends) {
            Vec3 mark = marks.get(c.getUUID());
            if (c.position().distanceToSqr(mark) > .3) c.moveTo(mark.x, mark.y, mark.z, turned(lay.subtract(mark)), 0);
            c.setDeltaMovement(Vec3.ZERO);
        }
        if (dragon != null && t < SWAP) falls(dragon);
        if (sylar != null && t >= SWAP) stalks(sylar);
        // It comes down right in front of them; and there he is, all round them.
        if (t == LANDS) flinch(24);
        if (t == ROUND) flinch(30);
    }

    private void flinch(int ticks) {
        for (ServerPlayer p : people.values()) ArmPosePayload.show(p, ArmPose.END_FLINCH, ticks);
        for (CompanionEntity c : friends) PacketDistributor.sendToPlayersTrackingEntity(c, new ArmPosePayload(c.getId(), ArmPose.END_FLINCH, ticks));
    }

    /** It comes down out of the sky at them, hits the ground, and lies there. */
    private void falls(EnderDragon dragon) {
        if (dragon.getPhaseManager().getCurrentPhase().getPhase() != EnderDragonPhase.HOVERING) dragon.getPhaseManager().setPhase(EnderDragonPhase.HOVERING);
        Vec3 at = t < LANDS ? RevealGeometry.falls(lay, to, t, grounded) : lay, by = at.subtract(dragon.position());
        dragon.setPos(at);
        dragon.setDeltaMovement(t >= LANDS || by.lengthSqr() > 400 ? Vec3.ZERO : by);
        dragon.hasImpulse = true;
        float yaw = EndGeometry.yaw(to);
        dragon.setYRot(yaw);
        dragon.setYHeadRot(yaw);
        dragon.yBodyRot = yaw;
        if (t != LANDS) return;
        CameraShakePayload.sendAround(level, lay, 160, .7F, 24);
        sound(lay, SoundEvents.GENERIC_EXPLODE.value(), 5, .45F);
        sound(lay, SoundEvents.WARDEN_STEP, 3, .5F);
        SetPiecePayload.sendSeeded(level, Piece.END_BATTLE_IMPACT, lay.add(0, .2, 0), lay, 6.5F, null, 0, 0);
    }

    /** He goes where the path has him, looking where it has him look, and does with his hands what goes with it. */
    private void stalks(SylarEntity sylar) {
        Vec3 at = on(him(lay, to, count, t)), way = sees(lay, to, count, t).subtract(at);
        float yaw = turned(way);
        sylar.setPos(at);
        sylar.setDeltaMovement(Vec3.ZERO);
        sylar.setYRot(yaw);
        sylar.setYHeadRot(yaw);
        sylar.yBodyRot = yaw;
        Vec3 chest = at.add(0, 1.3, 0);
        if (t == SWAP + 1 || t == from && t > SWAP) sylar.swing(Swing.CALM, 12);
        if (t == REACHES) sylar.swing(Swing.UNMASK, OFF - REACHES);
        if (t == OFF) { sound(chest, SoundEvents.TURTLE_EGG_CRACK, 1.6F, .5F); sound(chest, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.4F, .6F); }
        if (t == LETS_GO) { sound(chest, SoundEvents.SAND_FALL, 2, .6F); sound(chest, SoundEvents.SOUL_ESCAPE.value(), 2, .6F); }
        if (t == LIGHT) sylar.swing(Swing.FED, 34);
        if (t == LIGHT + 60) sound(chest, SoundEvents.BEACON_POWER_SELECT, 1.6F, .5F);
        if (t == WATCHED) sylar.swing(Swing.CALM, 12);
        if (t == CENTURIES + 14) sylar.swing(Swing.MANY, MORE - CENTURIES);
        if (t == SECOND || t >= MORE && t < MORE + 54 && (t - MORE) % 9 == 0) sound(at, SoundEvents.AMETHYST_BLOCK_RESONATE, 3, .5F + .07F * (t - SECOND) / 9);
        if (t == TURN) { sylar.swing(Swing.PROWL, 1); sound(at, SoundEvents.WARDEN_HEARTBEAT, 4, .6F); }
        if (t == ROUND) sound(marks.values().stream().findFirst().orElse(at), SoundEvents.ENDERMAN_TELEPORT, 2, .4F);
        if (t == ONE) { sylar.swing(Swing.CALM, 8); sound(at, SoundEvents.WARDEN_SONIC_BOOM, 1.6F, 1.6F); }
    }
    /** {@code at} on the ground there. */
    private Vec3 on(Vec3 at) { return new Vec3(at.x, ground(level, at, lay.y), at.z); }

    /** Tells everyone in it what they are watching, and again if the rest of it is to go otherwise, or the clock has jumped. */
    private void tell(@Nullable EnderDragon dragon, Plan plan) {
        long start = level.getGameTime() - t;
        List<Integer> ids = new ArrayList<>(), with = new ArrayList<>();
        for (ServerPlayer p : people.values()) ids.add(p.getId());
        for (CompanionEntity c : friends) with.add(c.getId());
        List<Vec3> where = new ArrayList<>(), beside = new ArrayList<>();
        for (UUID id : people.keySet()) where.add(marks.get(id));
        for (CompanionEntity c : friends) beside.add(marks.get(c.getUUID()));
        RevealPayload word = new RevealPayload(start, from, lay, to, grounded, count, ids, where, with, beside, plan.free, plan.words, plan.peter, plan.last, plan.end);
        if (told != null && Math.abs(start - toldStart) <= 1 && word.at(toldStart).equals(told.at(toldStart))) return;
        told = word;
        toldStart = start;
        for (ServerPlayer p : people.values()) if (!seen.contains(p.getUUID())) PacketDistributor.sendToPlayer(p, word);
    }

    /** It is over, or called off: everyone has their own eyes and hands back. */
    void stop() {
        for (ServerPlayer p : people.values()) if (!p.hasDisconnected()) {
            PacketDistributor.sendToPlayer(p, RevealPayload.STOP);
            ArmPosePayload.clearIf(p, ArmPose.END_FLINCH);
        }
        people.clear();
    }

    private void sound(Vec3 at, SoundEvent sound, float volume, float pitch) { level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch); }

    // ------------------------------------------------------------------
    // What is said, film or no film
    // ------------------------------------------------------------------

    /** It laughs, {@code since} ticks after {@link EndGeometry#LAUGH_AT}: the one line of narration that goes in the dialogue box, in italics, and the sound of it. */
    static void laughs(EnderDragon dragon, Collection<ServerPlayer> audience, int since) {
        if (since == 0) for (ServerPlayer p : audience)
            Dialogue.start(p, p, Speech.NO_FACE, Component.empty(), 0, new Dialogue.Script().seen(Component.translatable("endgame.heroesevolved.laugh"), EndGeometry.LAUGH_LINE_TICKS), null);
        if (!EndGeometry.laughs(since)) return;
        Vec3 head = dragon.head.position();
        int n = EndGeometry.laughIndex(since);
        dragon.level().playSound(null, head.x, head.y, head.z, SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 6, .4F + .03F * (n % 3));
        if (n == 0) dragon.level().playSound(null, head.x, head.y, head.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3, 1.45F);
    }

    /** What he says {@code age} ticks into the change: his own lines, and one of them about each of {@code party}. */
    static void says(SylarEntity him, Collection<ServerPlayer> audience, Collection<ServerPlayer> party, int age) {
        int line = EndGeometry.reveal(age);
        if (line >= 0) say(him, audience, Component.translatable("endgame.heroesevolved.reveal." + line));
        if (age == EndGeometry.ARRIVAL_AT) for (ServerPlayer p : party) SylarStalk.arrival(p, him);
    }
    private static void say(@Nullable SylarEntity him, Collection<ServerPlayer> audience, Component line) {
        for (ServerPlayer p : audience) Speech.say(p, him, SylarVoice.NAME, SylarVoice.VOICE, line, false, EndGeometry.ARENA_RADIUS * 2);
    }

    /** The end of his reveal: the lines he once said with his claws already out. */
    static final class Words {
        /** The power he studied last, which its first blow shows him he doesn't know; or null. */
        final @Nullable ResourceLocation page;
        private final List<Component> lines = new ArrayList<>();
        private final List<Integer> at = new ArrayList<>();
        /** When he speaks of Peter (or -1), when the last of it is said, and when the fight begins, from the first tick of this. */
        final int peter, last, length;
        int age = -1;

        /** {@code again}: they have been beaten by him before, and know all but what he makes of them now. */
        Words(@Nullable ResourceLocation page, @Nullable String peter, boolean again) {
            this.page = page;
            if (page != null) lines.add(Component.translatable("endgame.heroesevolved.read." + page.getPath()));
            int about = -1;
            if (peter != null && !again) { about = lines.size(); lines.add(Component.translatable(peter)); }
            if (!again) lines.add(Component.translatable("endgame.heroesevolved.inheritance"));
            int when = BREATH;
            for (Component line : lines) { at.add(when); when += Speech.ticks(line) + GAP; }
            this.peter = about < 0 ? -1 : at.get(about);
            last = lines.isEmpty() ? 0 : at.getLast();
            length = lines.isEmpty() ? 0 : when;
        }

        /** One tick of it; true once it has all been said, and heard. */
        boolean tick(@Nullable SylarEntity him, Collection<ServerPlayer> audience) {
            age++;
            int i = at.indexOf(age);
            if (i >= 0) say(him, audience, lines.get(i));
            if (i >= 0 && i == lines.size() - 1 && him != null) him.swing(Swing.PROWL, 1);
            return age >= length;
        }
    }

    /** How the rest of it goes, in ticks of the film: when he goes for their suits (or -1), when his last words begin, and those of them the film has shots for. */
    record Plan(int free, int words, int peter, int last, int end) {
        static Plan of(boolean suits, Words w) {
            int words = REST + (suits ? EndGeometry.FREE_TICKS : 0);
            return new Plan(suits ? REST : -1, words, w.peter < 0 ? -1 : words + w.peter, words + w.last, words + w.length);
        }
    }
}
