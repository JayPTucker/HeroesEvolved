package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.MindPicturePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * Telepathy's five keys, six presses each: look, take, give, link, and step in. Every mind has one thought in it ({@link Minds}); what's
 * taken goes round their head ({@link Thoughts}) until it's given to somebody else. The voices ({@link MindVoice}) aren't part of this.
 */
public final class TelepathyMoves {
    /** The keys keep the names they had: Take is Suggestion's, Give is Nightmare's. */
    public enum Move {
        READ("telepathy_read_mind"), TAKE("telepathy_suggestion"), GIVE("telepathy_nightmare"), LINK("telepathy_mind_link"), PUPPET("telepathy_puppet");
        public final String key;
        Move(String key) { this.key = key; }
    }
    private TelepathyMoves() {}

    /** The power is awake in them, or an empath is carrying it. */
    static boolean mine(ServerPlayer p) {
        return !p.isSpectator() && PowerRules.canAct(p) && (NewPowers.wields(p, ModAbilities.TELEPATHY_ID) || MimicryService.isBorrowing(p, ModAbilities.TELEPATHY_ID));
    }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.TELEPATHY_ID); }
    static int tier(ServerPlayer p) { return Math.max(1, MimicryService.workingTier(p, ModAbilities.TELEPATHY_ID)); }

    // ---- The keys
    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p)) return false;
        if (Thoughts.THOUGHTS.spent(p)) return refuse(p, "telepathy.heroesevolved.too_loud");
        if (PossessionService.occupied(p)) return false;
        if (Casts.running(p, Hands.class) != null) return false;
        Press how = Press.of(p);
        return switch (move) {
            case READ -> Looks.can(p, how);
            case TAKE -> Takes.can(p, how);
            case GIVE -> Gives.can(p, how);
            case LINK -> Links.can(p, how);
            case PUPPET -> Puppets.can(p, how);
        };
    }
    static boolean refuse(ServerPlayer p, String why, Object... with) { say(p, why, with); return false; }

    /** Free, before any cooldown: marks the key as down, and starts and ends Everyone at Once. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.READ && Press.held(p, Move.TAKE.key) || move == Move.TAKE && Press.held(p, Move.READ.key)) {
            if (Thoughts.THOUGHTS.surging(p)) {
                if (Minds.now(p) - Thoughts.THOUGHTS.pool(p).surgeAt >= 12) Thoughts.THOUGHTS.endSurge(p);
                return true;
            }
            if (Thoughts.THOUGHTS.ready(p) && mine(p)) { Casts.stop(p, Hands.class); return Thoughts.THOUGHTS.surge(p, false); }
        }
        return false;
    }
    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        boolean cast = switch (move) {
            case READ -> Looks.press(p, how);
            case TAKE -> Takes.press(p, how);
            case GIVE -> Gives.press(p, how);
            case LINK -> Links.press(p, how);
            case PUPPET -> Puppets.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.TELEPATHY_ID);
        return cast;
    }
    /** An awakening's surge, which nobody is steering: whoever they've been turned to face, whatever their feet are doing. */
    public static void unbidden(ServerPlayer p, boolean give) {
        Move move = give ? Move.GIVE : Move.TAKE;
        // Only one of them? Then it stays empty, and what it was thinking stays with them.
        if (give && Thoughts.next(p) != null && aimed(p, Gives.REACH) == Thoughts.next(p).about()) return;
        if (mine(p) && (give ? Gives.can(p, Press.TAP) : Takes.can(p, Press.TAP))) press(p, move, Press.TAP);
    }
    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves
    /** Something of theirs that goes on whatever else they do. */
    abstract static class Out extends Casts.Cast {
        Out(ServerPlayer p) { super(p, ModAbilities.TELEPATHY_ID); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return mine(p); }
        /** What it does the moment it begins. */
        protected void open() {}
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has both their hands, so only one at a time. It stops if they're stopped. */
    abstract static class Hands extends Out {
        Hands(ServerPlayer p) { super(p); }
        @Override protected boolean loose() { return false; }
    }
    static <T extends Out> T go(T cast) { Casts.start(cast); cast.open(); return cast; }
    private static final class Later extends Out {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { if (ticks <= 0) what.run(); else Casts.start(new Later(p, ticks, what)); }

    // ---- Who
    /** Whoever they're looking at: there's no aiming to learn. A mind behind the necklace isn't there at all. */
    static LivingEntity aimed(ServerPlayer p, double range) { return Targeting.livingEntityInSight(p, range, t -> t != p && TelepathySkills.mind(t)); }
    /** Every mind within {@code far} of a place, nearest first. */
    static List<LivingEntity> round(ServerPlayer p, Vec3 at, double far) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(far + 1), t -> t != p && TelepathySkills.mind(t) && middle(t).distanceTo(at) <= far + t.getBbWidth() / 2)
                .stream().sorted(Comparator.comparingDouble(t -> middle(t).distanceToSqr(at))).toList();
    }
    static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double far) { return round(p, at, far).stream().filter(t -> Casts.foe(p, t)).toList(); }
    /** Whoever swung at them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.isAlive() && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : foes(p, p.position().add(0, .9, 0), reach).stream().findFirst().orElse(null);
    }

    // ---- Small things
    /** What it's like to have it done to you: a thought, large, for two seconds. */
    static void shows(ServerPlayer other, Thought th) { MindPicturePayload.send(other, th.kind().ordinal(), th.aboutId(), 40); }
    static void loses(ServerPlayer other) { MindPicturePayload.send(other, 0, -1, 20); }
    /** From one head to the next. */
    static void passes(LivingEntity a, LivingEntity b, ThoughtKind kind) {
        if (a.level() instanceof ServerLevel level) SetPiecePayload.send(level, Piece.MIND_PASSES, Minds.head(a), Minds.head(b), 1 + kind.ordinal(), b);
    }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity on) { show(p.serverLevel(), piece, from, to, scale, on); }
    static void show(ServerLevel level, Piece piece, Vec3 from, Vec3 to, double scale, Entity on) { SetPiecePayload.send(level, piece, from, to, (float) scale, on); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static Vec3 middle(LivingEntity t) { return t.getBoundingBox().getCenter(); }
    static Vec3 forward(ServerPlayer p) { return Vec3.directionFromRotation(0, p.getYRot()); }
}
