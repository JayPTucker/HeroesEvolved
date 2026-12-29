package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.mimicry.MimicMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.mimicry.MimicGeometry.*;

/**
 * All Together: one move from everybody they remember. Each steps out of them as a shape of light in that somebody's colour, does it, and
 * is gone: one after another at whoever they're looking at, or the lot at once, straight down, straight ahead, or at whoever has just hurt a friend.
 * Crouched, everybody they're threaded to does the same move as them.
 */
public final class Everybody {
    private Everybody() {}

    /** Whose move each is: everybody they carry, and one of their own at the end. */
    static List<String> who(ServerPlayer p) {
        List<String> out = new ArrayList<>();
        for (MimicryService.Imprint i : MimicryService.memory(p).slots()) if (!MimicryService.out(p, i.power()) && !out.contains(i.power().getPath())) out.add(i.power().getPath());
        out.add(ModAbilities.MIMICRY_ID.getPath());
        return out;
    }
    /** What each hits for: the whole of it's worth the same however many they carry, less a third for each they're short of three. */
    static float each(ServerPlayer p, int many) { return (float) ((ALL_DAMAGE + MimicMoves.tier(p) * ALL_TIER) * Math.min(1, (many + 1) / 4.0) / many); }

    static LivingEntity at(ServerPlayer p) {
        LivingEntity t = MimicMoves.lookedAt(p, ALL_REACH, x -> Casts.foe(p, x));
        return t != null ? t : MimicMoves.nearestFoe(p, p.position(), 8);
    }
    /** Whoever hurt a friend of theirs last. */
    private static LivingEntity hurter(ServerPlayer p) {
        LivingEntity best = null;
        int when = 100;
        for (LivingEntity friend : Casts.friends(p, p.position(), ALL_REACH, false)) {
            LivingEntity by = friend.getLastHurtByMob();
            int ago = friend.tickCount - friend.getLastHurtByMobTimestamp();
            if (by != null && by.isAlive() && by.level() == p.level() && Casts.foe(p, by) && ago < when) { when = ago; best = by; }
        }
        return best != null ? best : p.getLastHurtByMob() != null && Casts.foe(p, p.getLastHurtByMob()) && p.getLastHurtByMob().isAlive() ? p.getLastHurtByMob() : null;
    }
    /** What everybody would do with them: the last thing they copied, or what they've just seen. */
    private static Glimpse same(ServerPlayer p) { Glimpse g = Glimpses.bright(p); return g != null ? g : Copies.just(p, 400); }

    static boolean can(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> at(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.nobody_there");
            case AIR, SPRINT -> true;
            case SNEAK -> {
                if (Threads.friends(p).isEmpty()) yield MimicMoves.refuse(p, "mimicry.heroesevolved.no_friend");
                yield same(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.nothing_seen");
            }
            case DODGE -> hurter(p) != null || at(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.nobody_there");
        };
    }
    static boolean press(ServerPlayer p, Press how) {
        if (how == Press.SNEAK) return together(p);
        LivingEntity t = how == Press.DODGE ? hurter(p) : null;
        if (t == null && (how == Press.TAP || how == Press.DODGE)) t = at(p);
        if (t == null && (how == Press.TAP || how == Press.DODGE)) return false;
        Casts.start(new Go(p, p, how, t, 1));
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 1.1F);
        MimicMoves.pose(p, how == Press.AIR ? ArmPose.MIMIC_DOWN : how == Press.SPRINT ? ArmPose.MIMIC_AHEAD : how == Press.DODGE ? ArmPose.MIMIC_AT_ONCE : ArmPose.MIMIC_EACH, 16);
        return true;
    }
    /** The same move, from them and from everybody they're threaded to. */
    private static boolean together(ServerPlayer p) {
        Glimpse g = same(p);
        List<ServerPlayer> friends = Threads.friends(p);
        if (g == null || friends.isEmpty()) return false;
        LivingEntity foe = at(p);
        if (!Copies.play(p, g, Press.TAP, foe, 1, Math.min(20, g.heldFor()))) return false;
        for (ServerPlayer friend : friends) {
            Casts.start(new Copies.Later(p, 3, () -> { if (friend.isAlive() && friend.level() == p.level() && Copies.play(friend, g, Press.TAP, foe, 1, Math.min(20, g.heldFor()))) InStep.step(friend, p); }));
        }
        MimicMoves.pose(p, ArmPose.MIMIC_AT_ONCE, 16);
        return true;
    }

    /** They come out of one of them, and go. */
    static final class Go extends Casts.Cast {
        private final Press how;
        private final List<String> who;
        private final double share;
        private final Vec3 way;
        /** Whoever they come out of: whoever cast it, or a friend doing it all again. */
        private final ServerPlayer by;
        private LivingEntity at;
        /** Where the last one was when it had done it: with Medley the next begins there. */
        private Vec3 last;
        private int done;
        private boolean rest, landed;
        Go(ServerPlayer p, ServerPlayer by, Press how, LivingEntity at, double share) {
            super(p, ModAbilities.MIMICRY_ID);
            this.by = by; this.how = how; this.at = at; this.share = share;
            who = who(p);
            way = MimicMoves.forward(p);
            last = by.position();
        }
        private boolean medley() { return SkillTreeService.has(p, MimicSkills.MEDLEY); }
        @Override protected boolean tick() {
            switch (how) {
                case TAP -> {
                    // Still held: everybody who hasn't gone yet goes now.
                    if (!rest && age >= Press.HOLD && share == 1 && Press.held(p, Move.ALL.key)) { rest = true; MimicMoves.pose(p, ArmPose.MIMIC_AT_ONCE, 16); }
                    if (rest) while (done < who.size()) one(done * 2 % 3);
                    else if (age >= ALL_FIRST + done * ALL_APART) { if (done > 0) MimicMoves.pose(p, ArmPose.MIMIC_EACH, 14); one(0); }
                }
                case DODGE -> { if (age >= ALL_FIRST) while (done < who.size()) one(done % 2); }
                case AIR -> { if (age == ALL_FIRST) down(); }
                case SPRINT -> { if (age == ALL_FIRST) ahead(); }
                default -> { return false; }
            }
            if (done < who.size()) return true;
            if (landed) return false;
            landed = true;
            if (share < 1) return false;
            if (medley() && how != Press.AIR && how != Press.SPRINT) {
                Glimpse g = Glimpses.bright(p);
                if (g != null) Casts.start(new Copies.Later(p, ALL_APART, () -> Copies.play(p, g, Press.TAP, at != null && at.isAlive() ? at : MimicMoves.nearestFoe(p, last, 10), .8, 0)));
            }
            // Two seconds on, everybody they're threaded to does the lot again.
            if (SkillTreeService.has(p, MimicSkills.ENCORE)) for (ServerPlayer friend : Threads.friends(p))
                Casts.start(new Copies.Later(p, ENCORE, () -> {
                    if (!friend.isAlive() || friend.level() != p.level()) return;
                    LivingEntity t = MimicMoves.nearestFoe(friend, friend.position(), 12);
                    if (t == null) return;
                    MimicMoves.pose(friend, ArmPose.MIMIC_AT_ONCE, 16);
                    Casts.start(new Go(p, friend, Press.DODGE, t, .5));
                }));
            return false;
        }
        /** The next of them, {@code late} ticks from now, at whoever it's for (or, if that one's gone, whoever's nearest it). */
        private void one(int late) {
            if (at == null || !at.isAlive() || medley() && done > 0) {
                LivingEntity next = medley() ? other(at) : null;
                if (next == null && (at == null || !at.isAlive())) next = MimicMoves.nearestFoe(p, last, 10);
                if (next != null) at = next;
            }
            int i = done++;
            if (at == null || !at.isAlive()) return;
            LivingEntity t = at;
            Vec3 start = medley() && i > 0 ? last : by.position(), to = beside(t, i);
            show(i, start, to, t);
            last = t.position();
            Casts.start(new Copies.Later(p, late + ALL_GETS_THERE, () -> { if (t.isAlive() && t.level() == p.level()) lands(i, t); }));
        }
        private LivingEntity other(LivingEntity not) {
            return StyleHits.foes(p, last, 7).stream().filter(t -> t != not && StyleHits.exposed(p, p.getEyePosition(), Casts.centre(t))).findFirst().orElse(not);
        }
        private void lands(int i, LivingEntity t) {
            float hard = each(p, who.size()) * (float) share;
            t.invulnerableTime = 0;
            StyleHits.hurt(p, t, hard);
            if (t.isAlive()) Chorus.touch(p, who.get(i), t, hard, i);
            MimicMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, .9F, .9F + i * .12F);
            MimicMoves.sound(p, t.position(), SoundEvents.AMETHYST_CLUSTER_HIT, 1, .8F + i * .15F);
        }
        private void show(int i, Vec3 start, Vec3 to, LivingEntity t) {
            MimicMoves.show(p, Piece.MIMIC_ONE, start, to, 1 + MimicColors.index(who.get(i)), by, i | (t == null ? 0 : t.getId()) << 4);
            MimicMoves.sound(p, start, SoundEvents.PLAYER_ATTACK_SWEEP, .5F, 1.2F + i * .1F);
        }
        /** Round whoever it is, so they're not all standing in the same place. */
        private Vec3 beside(LivingEntity t, int i) {
            Vec3 out = by.position().subtract(t.position()).multiply(1, 0, 1);
            Vec3 way = out.lengthSqr() < 1e-4 ? MimicMoves.forward(p).scale(-1) : out.normalize();
            return t.position().add(way.yRot((i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * 1.1F).scale(t.getBbWidth() / 2 + .9));
        }
        /** Straight down, each of them somewhere under them. */
        private void down() {
            Vec3 ground = p.level().clip(new ClipContext(p.position(), p.position().add(0, -24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)) instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getType() != HitResult.Type.MISS ? hit.getLocation() : p.position().add(0, -24, 0);
            int n = who.size();
            for (; done < n; done++) {
                double a = Math.PI * 2 * done / n;
                Vec3 to = ground.add(Math.cos(a) * DOWN_ROUND, 0, Math.sin(a) * DOWN_ROUND);
                show(done, p.position(), to, null);
            }
            Casts.start(new Copies.Later(p, ALL_GETS_THERE, () -> {
                List<LivingEntity> all = StyleHits.foes(p, ground.add(0, .5, 0), DOWN_REACH);
                for (LivingEntity t : all) for (int i = 0; i < n; i++) if (t.isAlive()) { t.invulnerableTime = 0; lands(i, t); if (i == 0) { Vec3 away = t.position().subtract(ground).multiply(1, 0, 1); StyleHits.shove(t, (away.lengthSqr() < .01 ? way : away.normalize()).scale(.4).add(0, .35, 0)); } }
                MimicMoves.show(p, Piece.MIMIC_LANDED, ground, ground, DOWN_REACH, null, 0);
                MimicMoves.sound(p, ground, SoundEvents.MACE_SMASH_GROUND, 1.1F, .9F);
            }));
            // They've been let down gently.
            StyleMotion.push(p, new Vec3(p.getDeltaMovement().x, .35, p.getDeltaMovement().z));
            StyleMotion.cushion(p, 60);
        }
        /** Straight ahead, side by side, through everything. */
        private void ahead() {
            int n = who.size();
            Vec3 across = StyleHits.right(way), here = p.position();
            for (; done < n; done++) {
                Vec3 lane = across.scale((done - (n - 1) / 2.0) * AHEAD_APART), to = here.add(lane).add(way.scale(AHEAD));
                show(done, here.add(lane.scale(.4)), to, null);
            }
            for (int tick = 1; tick <= 4; tick++) {
                double a = AHEAD * (tick - 1) / 4, b = AHEAD * tick / 4;
                Casts.start(new Copies.Later(p, tick * 2, () -> {
                    for (LivingEntity t : StyleHits.foes(p, here.add(way.scale((a + b) / 2)).add(0, 1, 0), AHEAD / 2)) {
                        Vec3 d = t.position().subtract(here);
                        double along = d.dot(way), off = d.dot(across), wide = n * AHEAD_APART / 2 + t.getBbWidth() / 2;
                        if (along <= a || along > b || Math.abs(off) > wide || !StyleHits.exposed(p, here.add(0, 1, 0), Casts.centre(t))) continue;
                        // Whichever two of them went by it.
                        int lane = net.minecraft.util.Mth.clamp((int) Math.round(off / AHEAD_APART + (n - 1) / 2.0), 0, n - 1);
                        for (int i = Math.max(0, lane - 1); i <= Math.min(n - 1, lane + 1); i++) if (t.isAlive()) lands(i, t);
                        if (t.isAlive()) Casts.move(t, way.scale(.8).add(0, .25, 0));
                    }
                }));
            }
        }
        @Override protected boolean loose() { return true; }
    }
}
