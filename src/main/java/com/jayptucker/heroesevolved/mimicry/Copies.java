package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilityActionDefinition;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Copy That: the last thing they saw anybody do, done by them, the way it was done. A power's move is that power's own, on a loan that lasts
 * as long as the move does ({@link MimicryService#lend}); a creature's is {@link Seen}'s. It costs what a borrowed move costs, and waits
 * as long as one, but only that move waits: the next thing they see is another one.
 */
public final class Copies {
    /** A palm held out, for when there's nothing to copy: what it costs, how far, and how hard. */
    static final int PUSH_COST = 8;
    static final double PUSH_REACH = 5;
    /** How long a power's lent for one move: this long after it was let go, and longer while it's still going on. */
    static final int LOAN = 120, LOAN_MOST = 300;
    /** The longest a held move's held for them when they've only tapped, and at all. */
    static final int HOLDS = 60, HOLDS_MOST = 200;
    /** Copied sooner than this after they saw it, it costs half with While It's Fresh. */
    static final int FRESH = 20;
    /** When Double Take's second comes. */
    static final int AGAIN = 14;

    private static final Map<UUID, Map<String, Long>> WAIT = new HashMap<>();
    private static final Map<UUID, Glimpse> JUST = new HashMap<>();
    private static final Map<UUID, Long> JUST_AT = new HashMap<>();
    private Copies() {}

    // ---- What it'd be
    /** What Copy That would do now, pressed {@code how}. */
    static Glimpse next(ServerPlayer p, Press how) {
        LivingEntity foe = how == Press.DODGE ? Press.evaded(p) : null;
        if (foe != null) {
            Glimpse g = Glimpses.last(foe, 60);
            return g != null && wait(p, g) <= 0 ? g : new Glimpse(foe, Seen.BLOW, Casts.boss(foe) ? 1 / 3.0 : 1);
        }
        return Glimpses.bright(p);
    }
    /** What the key shows: the bright one's name and picture, or its own when there's nothing to copy. */
    static AbilityActionDefinition showing(ServerPlayer p) {
        Glimpse g = Glimpses.bright(p);
        return g == null ? null : g.seen != null ? g.seen.shown() : g.action.definition();
    }
    /** How long till they can do that one again. */
    static int wait(ServerPlayer p, Glimpse g) {
        Map<String, Long> waits = WAIT.get(p.getUUID());
        return waits == null ? 0 : (int) Math.max(0, waits.getOrDefault(g.key(), 0L) - Glimpses.now(p));
    }
    /** What it costs them: what a borrowed move does, half that while it's fresh, and only what it costs its owner in step with them. */
    static int cost(ServerPlayer p) { return cost(p, next(p, Press.of(p))); }
    static int cost(ServerPlayer p, Glimpse g) {
        if (g == null) return PUSH_COST;
        double tax = InStep.due(p, g.key()) ? 1 : MimicryService.copyTax(p, MimicryService.ECHO_TAX);
        double base = g.seen != null ? g.seen.cost : MimicryService.price(context(p, g), g.action);
        if (g.age() <= FRESH && SkillTreeService.has(p, MimicSkills.FRESH)) base *= .5;
        return (int) Math.ceil(base * tax - 1e-9);
    }
    private static AbilityUseContext context(ServerPlayer p, Glimpse g) { return new AbilityUseContext(p, g.power, tier(p, g, 1), false); }
    /** One step under their own, and a boss's is a third of that. */
    private static int tier(ServerPlayer p, Glimpse g, double strength) {
        int tier = MimicryService.fullStrength(p) ? MimicMoves.tier(p) : Math.max(1, MimicMoves.tier(p) - 1);
        return Math.max(1, (int) Math.round(tier * g.strength * strength));
    }

    // ---- The key
    static boolean can(ServerPlayer p, Press how) {
        if (how == Press.SNEAK && Press.dodged(p)) return true;
        Glimpse g = next(p, how);
        if (g == null) return how != Press.SNEAK || MimicMoves.refuse(p, "mimicry.heroesevolved.nothing_seen");
        if (how == Press.SNEAK) return true;
        int wait = wait(p, g);
        return wait <= 0 || MimicMoves.refuse(p, "mimicry.heroesevolved.just_did_that", g.name(), String.format(java.util.Locale.ROOT, "%.1f", wait / 20.0));
    }
    /** A press on something of theirs that's still going: the move they copied answers for itself (a second shot, the end of a ride). */
    static boolean again(ServerPlayer p) {
        Doing d = Casts.running(p, Doing.class);
        if (d == null || d.cast == null || Press.of(p) == Press.SNEAK) return false;
        Glimpse next = Glimpses.bright(p);
        // Something new to do comes first.
        if (next != null && !Glimpses.kept(p, next)) return false;
        return Press.as(p, how(p, d.what, Press.of(p)), () -> MimicryService.invoke(d.cast, () -> d.cast.action().followUp(d.cast.context())));
    }
    static boolean press(ServerPlayer p, Press how) {
        Glimpse g = next(p, how);
        if (g == null) { push(p); return true; }
        if (how == Press.SNEAK) {
            if (!Glimpses.keep(p)) return MimicMoves.refuse(p, "mimicry.heroesevolved.nothing_seen");
            MimicMoves.pose(p, ArmPose.MIMIC_KEEP, 16);
            MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, .9F);
            MimicMoves.tell(p, "mimicry.heroesevolved.yours", g.name());
            return true;
        }
        LivingEntity foe = how == Press.DODGE ? Press.evaded(p) : null;
        boolean back = g.who instanceof LivingEntity doer && doer.isAlive() && Casts.foe(p, doer) && g.age() <= 40;
        int cooldown = g.seen != null ? g.seen.cooldown : MimicryService.recovery(context(p, g), g.action);
        // Better Than You: given straight back to whoever did it, and better.
        if (back && SkillTreeService.has(p, MimicSkills.BETTER)) InStep.bigger(p, .5, 40, (LivingEntity) g.who, 20);
        if (!play(p, g, how, foe, 1, Press.held(p, MimicMoves.Move.COPY.key) ? 0 : Math.min(HOLDS, g.heldFor()))) { InStep.forgetBack(p); return false; }
        WAIT.computeIfAbsent(p.getUUID(), id -> new HashMap<>()).put(g.key(), Glimpses.now(p) + cooldown);
        MimicHidden.copied(p, g);
        if (SkillTreeService.has(p, MimicSkills.DOUBLE_TAKE)) Casts.start(new Later(p, AGAIN, () -> play(p, g, how == Press.DODGE ? Press.TAP : how, null, .5, 0)));
        return true;
    }
    static void release(ServerPlayer p) {
        Doing d = Casts.running(p, Doing.class);
        if (d != null && d.untilLetGo) d.letGo();
    }
    /** How they'd do it: the way it was done, unless they're plainly in the air or running. */
    private static Press how(ServerPlayer p, Glimpse g, Press pressed) {
        if (pressed == Press.AIR || pressed == Press.SPRINT) return pressed;
        return g.press == Press.DODGE && !Press.dodged(p) ? Press.TAP : g.press;
    }

    // ---- Doing it
    /** Something of theirs that comes a moment later. */
    static final class Later extends Casts.Cast {
        private final int at;
        private final Runnable then;
        Later(ServerPlayer p, int at, Runnable then) { super(p, ModAbilities.MIMICRY_ID); this.at = at; this.then = then; }
        @Override protected boolean tick() { if (age < at) return true; then.run(); return false; }
    }

    /** A move of somebody else's power, for as long as it goes on: when its key's let go of, and when the loan's called in. */
    static final class Doing extends Casts.Cast {
        final Glimpse what;
        final MimicryService.EchoCast cast;
        final MimicryService.Loan loan;
        final ResourceLocation key;
        private final int holds;
        final boolean untilLetGo;
        private int let = -1;
        Doing(ServerPlayer p, Glimpse what, MimicryService.EchoCast cast, MimicryService.Loan loan, ResourceLocation key, int holds, boolean untilLetGo) {
            super(p, ModAbilities.MIMICRY_ID);
            this.what = what; this.cast = cast; this.loan = loan; this.key = key; this.holds = holds; this.untilLetGo = untilLetGo;
        }
        @Override protected boolean tick() {
            long now = Glimpses.now(p);
            if (let < 0 && (untilLetGo ? age >= HOLDS_MOST : age >= holds)) letGo();
            if (let < 0) { loan.until = Math.max(loan.until, now + 40); return true; }
            if (age - let > LOAN_MOST || now >= loan.until) return false;
            if (Casts.busy(p, what.power)) loan.until = Math.max(loan.until, now + 10);
            return true;
        }
        void letGo() {
            if (let >= 0) return;
            let = age;
            Glimpse g = Glimpses.last(p, 200);
            if (g != null && g.holding) { g.held = g.age(); g.holding = false; }
            Press.as(p, Press.TAP, () -> { MimicryService.lift(p, key); return true; });
        }
        @Override protected void end() { letGo(); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return true; }
    }

    /**
     * {@code p} does it. {@code at}: whoever it's meant for, if that isn't wherever they're looking; {@code strength}: a share of a copy's
     * own; {@code holds}: how long to hold it for them (0: until they let go of Copy That).
     */
    static boolean play(ServerPlayer p, Glimpse g, Press pressed, LivingEntity at, double strength, int holds) {
        Press how = how(p, g, pressed);
        boolean done;
        if (g.seen != null) done = aimed(p, at, () -> g.seen.act(p, g, at, strength * g.strength));
        else {
            boolean had = MimicryService.loan(p, g.power) != null;
            MimicryService.Loan loan = MimicryService.lend(p, g.power, g.ways, LOAN, false);
            AbilityUseContext c = new AbilityUseContext(p, g.power, tier(p, g, strength), false);
            MimicryService.EchoCast cast = MimicryService.copy(c, g.action);
            ResourceLocation key = Glimpses.id("copied/" + g.key());
            done = Press.as(p, how, () -> aimed(p, at, () -> {
                if (MimicryService.down(p, key)) MimicryService.lift(p, key);
                return MimicryService.invoke(cast, () -> cast.action().followUp(cast.context())) || MimicryService.perform(p, key, cast);
            }));
            if (!done) { if (!had) MimicryService.giveBack(loan); return false; }
            boolean holding = holds == 0 && Press.held(p, MimicMoves.Move.COPY.key);
            Casts.start(new Doing(p, g, cast, loan, key, holds, holding));
            Glimpse mine = Glimpses.did(p, g.power, g.action, how, true);
            if (mine != null && !holding && holds == 0) { mine.holding = false; }
        }
        if (!done) return false;
        if (g.seen != null) InStep.did(p, g.key());
        JUST.put(p.getUUID(), g);
        JUST_AT.put(p.getUUID(), Glimpses.now(p));
        Glimpses.used(p, g);
        MimicMoves.show(p, Piece.MIMIC_STEPS_IN, g.at, p.position(), 1, p, g.id);
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_STEP, .7F, 1.8F);
        // Whoever it came from sees it done.
        if (g.pose != null && com.jayptucker.heroesevolved.network.ArmPosePayload.playing(p) == null) MimicMoves.pose(p, g.pose, 16);
        MetEveryone.did(p, .12);
        return true;
    }
    /** Turned to face {@code at} while {@code doing} asks where they're looking, and back again. */
    static boolean aimed(ServerPlayer p, LivingEntity at, java.util.function.BooleanSupplier doing) {
        if (at == null) return doing.getAsBoolean();
        float yaw = p.getYRot(), pitch = p.getXRot(), head = p.getYHeadRot();
        Vec3 d = Casts.centre(at).subtract(p.getEyePosition());
        p.setYRot((float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG));
        p.setXRot((float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG));
        p.setYHeadRot(p.getYRot());
        try { return doing.getAsBoolean(); } finally { p.setYRot(yaw); p.setXRot(pitch); p.setYHeadRot(head); }
    }

    /** Nothing to copy: a plain push, with their own hand. */
    static void push(ServerPlayer p) {
        MimicMoves.pose(p, ArmPose.MIMIC_PUSH, 12);
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity t = StyleHits.firstInTube(p, eye, look, PUSH_REACH, .9, false);
        if (t != null) {
            StyleHits.hurt(p, t, 3 + MimicMoves.tier(p) * .6F);
            Casts.move(t, MimicMoves.forward(p).scale(.9).add(0, .25, 0));
        }
        MimicMoves.show(p, Piece.MIMIC_PALM, p.getEyePosition().add(0, -.3, 0), t == null ? eye.add(look.scale(2)) : Casts.centre(t), t == null ? 0 : 1, p, t == null ? 0 : t.getId());
        MimicMoves.sound(p, p.position(), t == null ? SoundEvents.PLAYER_ATTACK_WEAK : SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .9F);
    }

    /** What they copied last, if it was within {@code ticks}. */
    static Glimpse just(ServerPlayer p, int ticks) { Glimpse g = JUST.get(p.getUUID()); return g != null && Glimpses.now(p) - JUST_AT.getOrDefault(p.getUUID(), -1000L) <= ticks ? g : null; }
    /** Everything they've copied is theirs to do again (rested, or the console). */
    static void rest(ServerPlayer p) { WAIT.remove(p.getUUID()); }
    static void forget(ServerPlayer p) { WAIT.remove(p.getUUID()); JUST.remove(p.getUUID()); }
    static void clear() { WAIT.clear(); JUST.clear(); JUST_AT.clear(); }
}
