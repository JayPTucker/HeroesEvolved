package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.mimicry.MimicMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Feel: a thread to somebody, and whatever they've got; and, held, what everybody near is just about to do. */
public final class Feels {
    /** How far a look finds somebody, how far down, how near a runner has to brush, how far ahead of a blow they feel it, and how far off. */
    public static final double REACH = 20, BELOW = 12, BRUSH = 2.4, AROUND = 16;
    /** How long a brush past lasts, a power's lent for, and a blow's known about. */
    public static final int BRUSHES = 26, LENT = 200, KNOWS = 60;
    /** What each second of feeling costs, and how much less a blow they felt coming does. */
    static final double FEELING = 3;
    static final float BRACED = .7F;
    private Feels() {}

    static boolean can(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP, SPRINT -> true;
            case AIR -> !below(p).isEmpty() || MimicMoves.refuse(p, "mimicry.heroesevolved.nobody_below");
            case SNEAK -> {
                ServerPlayer friend = lendable(p);
                if (friend == null) yield MimicMoves.refuse(p, "mimicry.heroesevolved.no_friend");
                yield what(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.nothing_to_lend");
            }
            case DODGE -> true;
        };
    }
    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> {
                LivingEntity t = MimicMoves.lookedAt(p, REACH, x -> true);
                MimicMoves.pose(p, ArmPose.MIMIC_THREAD, 14);
                if (t != null) feel(p, t);
                Casts.start(new Listening(p, t != null));
            }
            case AIR -> { for (LivingEntity t : below(p)) feel(p, t); MimicMoves.pose(p, ArmPose.MIMIC_BELOW, 16); }
            case SPRINT -> { MimicMoves.pose(p, ArmPose.MIMIC_BRUSH, BRUSHES); Casts.start(new Brushing(p)); }
            case SNEAK -> { return lend(p, lendable(p)); }
            case DODGE -> {
                MimicMoves.pose(p, ArmPose.MIMIC_KNEW, 14);
                knows(p, KNOWS);
                for (ServerPlayer friend : Threads.friends(p)) knows(friend, KNOWS);
            }
        }
        return true;
    }
    /** A thread to them, and if they've a power, that's one they've got now. */
    static void feel(ServerPlayer p, LivingEntity t) {
        Threads.tie(p, t);
        MimicryService.meet(p, t);
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.2F);
        MimicMoves.sound(p, t.position(), SoundEvents.WARDEN_HEARTBEAT, .5F, 1.5F);
    }
    private static List<LivingEntity> below(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(BELOW, 0, BELOW).expandTowards(0, -32, 0),
                t -> t != p && t.isAlive() && t.getY() < p.getY() && !t.isSpectator() && t.position().subtract(p.position()).horizontalDistance() <= BELOW && MimicMoves.sees(p, t)).stream().limit(Threads.MOST).toList();
    }

    // ---- One of their four, for a friend
    private static ServerPlayer lendable(ServerPlayer p) { return MimicMoves.lookedAt(p, REACH, t -> t instanceof ServerPlayer && MimicMoves.friend(p, t)) instanceof ServerPlayer q ? q : null; }
    /** Which: whoever they were last, or the last one they kept. */
    private static MimicryService.Imprint what(ServerPlayer p) { return MimicryService.lendable(p); }
    static boolean lend(ServerPlayer p, ServerPlayer friend) {
        MimicryService.Imprint what = friend == null ? null : what(p);
        if (what == null) return false;
        ResourceLocation power = what.power();
        // Give and Take: they've the friend's for as long, and it isn't one of the four.
        ResourceLocation theirs = MimicryService.power(friend);
        MimicryService.lend(friend, power, what.ways(), LENT, true);
        MimicryService.lentOut(p, power, LENT);
        if (SkillTreeService.has(p, MimicSkills.GIVE_AND_TAKE) && theirs != null && !theirs.equals(ModAbilities.MIMICRY_ID)) MimicryService.lend(p, theirs, MimicryService.ways(friend, theirs), LENT, true);
        MimicMoves.pose(p, ArmPose.MIMIC_LEND, 16);
        MimicMoves.show(p, Piece.MIMIC_LENT, MimicMoves.chest(p), MimicMoves.chest(friend), MimicColors.index(power.getPath()), p, friend.getId());
        MimicMoves.sound(p, friend.position(), SoundEvents.BEACON_POWER_SELECT, .8F, 1.7F);
        MimicMoves.tell(p, "mimicry.heroesevolved.lent", friend.getDisplayName(), MimicryService.name(power));
        MimicMoves.tell(friend, "mimicry.heroesevolved.lent_you", p.getDisplayName(), MimicryService.name(power), LENT / 20);
        return true;
    }

    // ---- What they know is coming
    private static final Map<UUID, Long> KNOW = new HashMap<>();
    static void knows(ServerPlayer p, int ticks) { KNOW.put(p.getUUID(), Glimpses.now(p) + ticks); MimicMoves.show(p, Piece.MIMIC_KNOWS, p.position(), p.position(), ticks / 20.0, p, 0); }
    /** Whether they knew about this one: they've stepped out of its way, once. */
    static boolean knew(ServerPlayer p, DamageSource source) {
        Long until = KNOW.get(p.getUUID());
        if (until == null || source.getEntity() == null || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        KNOW.remove(p.getUUID());
        if (Glimpses.now(p) > until) return false;
        Vec3 from = source.getSourcePosition() == null ? source.getEntity().position() : source.getSourcePosition();
        Vec3 away = p.position().subtract(from).multiply(1, 0, 1);
        Vec3 side = (away.lengthSqr() < 1e-4 ? MimicMoves.forward(p) : away.normalize()).yRot((float) (p.getId() % 2 == 0 ? Math.PI / 2 : -Math.PI / 2));
        StyleMotion.push(p, side.scale(.7).add(0, .1, 0));
        MimicMoves.pose(p, ArmPose.MIMIC_KNEW, 12);
        MimicMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.5F);
        return true;
    }

    /** Whoever {@code foe} is just about to hit, or null if it isn't about to do anything. */
    static LivingEntity about(LivingEntity foe, double ahead) {
        if (foe instanceof Mob mob) {
            LivingEntity t = mob.getTarget();
            if (t == null || !t.isAlive()) return null;
            GiftedMob gifted = GiftedMobs.of(mob);
            if (gifted != null && gifted.casting()) return t;
            if (mob instanceof Creeper creeper && creeper.getSwellDir() > 0) return t;
            if (mob.isUsingItem()) return t;
            // It hits whatever it reaches, and it'll be there in a moment.
            double reach = mob.getBbWidth() * 1.2 + t.getBbWidth() / 2 + .8 + ahead * Math.max(.1, mob.getDeltaMovement().horizontalDistance());
            return mob.isAggressive() && mob.distanceToSqr(t) <= reach * reach ? t : null;
        }
        if (foe instanceof ServerPlayer other) return other.isUsingItem() || other.getAttackStrengthScale(0) > .9 && other.swinging ? other : null;
        return null;
    }
    /** Whether {@code foe}'s blow is one {@code p} has felt coming. */
    static boolean felt(ServerPlayer p, LivingEntity foe) {
        for (Listening l : Casts.all(Listening.class)) if (l.open && l.p.level() == p.level() && l.known.contains(foe.getUUID()) && (l.p == p || SkillTreeService.has(l.p, MimicSkills.OPEN_BOOK) && MimicMoves.friend(l.p, p) && l.p.distanceToSqr(p) < AROUND * AROUND)) return true;
        return false;
    }

    /** Held: they stand and listen, and everybody near them's drawn in gold just before they move. */
    static final class Listening extends Casts.Cast {
        private final boolean found;
        boolean open;
        final Set<UUID> known = new HashSet<>();
        Listening(ServerPlayer p, boolean found) { super(p, ModAbilities.MIMICRY_ID); this.found = found; }
        @Override protected boolean tick() {
            if (!Press.held(p, Move.FEEL.key)) {
                if (!open && !found && age <= Press.HOLD) MimicMoves.say(p, "mimicry.heroesevolved.nobody_there");
                return false;
            }
            if (age < Press.HOLD) return true;
            if (!open) { open = true; MimicMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, .8F, 1.2F); }
            if (!OverexertionService.drain(p, com.jayptucker.heroesevolved.ability.PowerBalance.drain("mimicry_feel", FEELING) / 20)) return false;
            if (age % 10 == 0) MimicMoves.pose(p, ArmPose.MIMIC_LISTEN, 16);
            boolean book = SkillTreeService.has(p, MimicSkills.OPEN_BOOK);
            if (age % 4 == 0) {
                known.clear();
                for (LivingEntity foe : StyleHits.foes(p, p.position(), AROUND)) {
                    LivingEntity at = about(foe, book ? 20 : 10);
                    if (at == null) continue;
                    known.add(foe.getUUID());
                    Vec3 to = at == foe ? foe.getEyePosition().add(foe.getLookAngle().scale(3)) : MimicMoves.chest(at);
                    MimicMoves.privately(p, Piece.MIMIC_ABOUT, MimicMoves.chest(foe), to, 1, foe, at.getId());
                    if (book) for (LivingEntity friend : Casts.friends(p, p.position(), AROUND, false)) if (friend instanceof ServerPlayer q) MimicMoves.privately(q, Piece.MIMIC_ABOUT, MimicMoves.chest(foe), to, 1, foe, at.getId());
                }
            }
            if (age % 20 == 0) MimicMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, .4F, 1.3F);
            return true;
        }
    }
    /** At a run: whoever they brush past, they've got something of. */
    static final class Brushing extends Casts.Cast {
        private final Set<UUID> met = new HashSet<>();
        Brushing(ServerPlayer p) { super(p, ModAbilities.MIMICRY_ID); }
        @Override protected boolean tick() {
            if (age <= 6) StyleMotion.push(p, MimicMoves.forward(p).scale(.75).add(0, Math.max(-.2, p.getDeltaMovement().y), 0));
            for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(BRUSH - .3), t -> t != p && t.isAlive() && !t.isSpectator() && met.add(t.getUUID()))) feel(p, t);
            return age < BRUSHES;
        }
        @Override protected void end() { if (met.isEmpty()) MimicMoves.say(p, "mimicry.heroesevolved.nobody_there"); }
    }
    static void forget(ServerPlayer p) { KNOW.remove(p.getUUID()); }
    static void clear() { KNOW.clear(); }
}
