package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.motion.Gestures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mimicry.MimicGeometry.*;

/**
 * Same as You: how a mimic fights when they're being themselves, which is however whoever's in front of them does. The first strike is
 * <b>theirs</b>, the last punch they were seen to throw, with the same hand. The second's theirs <b>the other way round</b>. The third's
 * their own: an open palm, flat on their chest, and it's gold. Low, they step when it steps, and put their foot where its was going. The
 * dodge is Mirror Step: past each other, the same way. A blow it beats is After You: the same swing, half a beat behind, and inside it.
 *
 * <p>At rest they pick up whatever the nearest person's doing, and if that person notices, they both stop.</p>
 */
public final class SameAsYou extends ComboStyle {
    public static final SameAsYou STYLE = new SameAsYou();
    /** How long a punch somebody threw is remembered, how near they've to be, and how long they stand about before they pick up a stance. */
    static final int REMEMBERED = 400, STANDS = 40, STOPS = 100, AFTER = 5;
    static final double SEES = 14, NEAR = 5;

    private record Threw(ArmPose pose, long at) {}
    private static final Map<UUID, Threw> THREW = new HashMap<>();
    private static final Map<UUID, Integer> STOOD = new HashMap<>();
    private static final Map<UUID, Long> NOTICED = new HashMap<>();

    private SameAsYou() { super(ModAbilities.MIMICRY_ID, "mimicry.heroesevolved.too_tired"); }

    /** {@code p} has thrown a strike, whichever style it was ({@code FightingStyles.strikeInput}). */
    public static void threw(ServerPlayer p) {
        if (MimicryService.themselves(p)) return;
        ArmPose pose = ArmPosePayload.playing(p);
        if (pose != null && !Gestures.held(pose)) THREW.put(p.getUUID(), new Threw(pose, Glimpses.now(p)));
    }
    /** The last punch somebody near was seen to throw: whoever they're facing if they've thrown one, or the nearest who has. Null for a plain one. */
    static ArmPose theirs(ServerPlayer p) {
        ServerPlayer best = null;
        for (ServerPlayer q : p.serverLevel().players()) {
            Threw t = q == p || q.isSpectator() || q.distanceToSqr(p) > SEES * SEES ? null : THREW.get(q.getUUID());
            if (t == null || Glimpses.now(p) - t.at > REMEMBERED || !MimicMoves.sees(p, q)) continue;
            if (best == null || q.distanceToSqr(p) < best.distanceToSqr(p)) best = q;
        }
        return best == null ? null : THREW.get(best.getUUID()).pose;
    }

    private static boolean near(ServerPlayer p, LivingEntity t, double reach) { return t != null && t.isAlive() && t.level() == p.level() && t.distanceToSqr(p) < (reach + t.getBbWidth()) * (reach + t.getBbWidth()); }

    @Override protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        switch (move) {
            case LEAD -> same(p, level, false);
            case REAR -> same(p, level, true);
            case FINISHER -> palm(p, level);
            case LOW -> step(p, level);
        }
    }
    private void same(ServerPlayer p, int level, boolean mirrored) {
        LivingEntity t = StyleHits.aimed(p, STRIKE_REACH, .7);
        ArmPose theirs = theirs(p);
        ArmPosePayload.show(p, theirs == null ? ArmPose.MIMIC_THEIRS : theirs, 10, mirrored);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, .6F, mirrored ? 1.25F : 1.1F);
        Casts.start(new Copies.Later(p, STRIKE_HIT, () -> {
            if (!near(p, t, STRIKE_REACH + 1)) return;
            StyleHits.hurt(p, t, .8F + .13F * level);
            StyleHits.shove(t, StyleHits.level(p).scale(.16).add(StyleHits.right(StyleHits.level(p)).scale(mirrored ? .1 : -.1)));
            StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, .7F, mirrored ? 1.3F : 1.1F);
        }));
    }
    /** Theirs, and nobody else's. */
    private void palm(ServerPlayer p, int level) {
        LivingEntity t = StyleHits.aimed(p, PALM_REACH, .8);
        ArmPosePayload.show(p, ArmPose.MIMIC_OWN, 16);
        Vec3 way = StyleHits.level(p);
        StyleMotion.push(p, way.scale(.28));
        Casts.start(new Copies.Later(p, PALM_HIT, () -> {
            boolean hit = near(p, t, PALM_REACH + 1);
            Vec3 at = hit ? MimicMoves.chest(t) : p.getEyePosition().add(way.scale(1.6)).add(0, -.4, 0);
            MimicMoves.show(p, Piece.MIMIC_PALM, at.subtract(way.scale(.6)), at, hit ? 2 : 0, p, hit ? t.getId() : 0);
            if (!hit) return;
            StyleHits.hurt(p, t, 1.5F + .22F * level);
            if (t.isAlive()) StyleHits.shove(t, way.scale(.75).add(0, .18, 0));
            StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, 1.1F);
            StyleHits.sound(p, t.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.3F);
        }));
    }
    /** It steps, so they step, and there's a foot where its own was going. */
    private void step(ServerPlayer p, int level) {
        LivingEntity t = StyleHits.aimed(p, STRIKE_REACH + 1, .9);
        Vec3 way = StyleHits.level(p), goes = t == null ? Vec3.ZERO : MimicTravel.went(t);
        ArmPosePayload.show(p, ArmPose.MIMIC_STEPS, 14);
        Vec3 to = t == null ? way : goes.lengthSqr() < .0004 ? way : goes.normalize().add(way).normalize();
        StyleMotion.push(p, to.scale(STEPS / 5));
        Casts.start(new Copies.Later(p, STEP_HIT, () -> {
            if (!near(p, t, STRIKE_REACH + 1.5)) return;
            StyleHits.hurt(p, t, 1.1F + .18F * level);
            if (t.isAlive()) { StyleHits.shove(t, way.scale(.2).add(0, .22, 0)); Captives.hold(p, t, Captives.How.ROOTED, Casts.boss(t) ? 4 : 16); }
            StyleHits.sound(p, t.position(), SoundEvents.PLAYER_SMALL_FALL, 1, .8F);
        }));
    }

    /** They go left, so they go left: and they've gone straight past each other. */
    @Override protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        LivingEntity t = dodge == Dodge.LEFT || dodge == Dodge.RIGHT ? StyleHits.aimed(p, 4, 1) : null;
        Vec3 way = t == null ? direction : direction.scale(.75).add(StyleHits.level(p)).normalize();
        double far = t == null ? special ? 3.2 : 2.4 : 2.4 + t.getBbWidth();
        StyleMotion.skid(p, way.scale(far / StyleMotion.skidReach(MIRROR_TICKS)), MIRROR_TICKS);
        ArmPosePayload.show(p, dodge == Dodge.BACK ? ArmPose.MIMIC_AWAY : ArmPose.MIMIC_MIRROR_STEP, 12, dodge == Dodge.RIGHT);
        MimicMoves.show(p, Piece.MIMIC_ROUND, p.position(), p.position().add(way.scale(far)), .6, p, t == null ? 0 : t.getId());
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .5F, 1.5F);
    }
    /** After You: they swing, and it's the same swing back, half a beat behind, and inside it. */
    @Override protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        if (!(source.getEntity() instanceof LivingEntity t) || t == p || t.distanceToSqr(p) > 6 * 6) return;
        f.loadedUntil = -1000; f.mark = null;
        f.readyAt = now(p) + AFTER + 6;
        ArmPose theirs = t instanceof ServerPlayer q && THREW.get(q.getUUID()) instanceof Threw h ? h.pose : null;
        double hard = t.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 2 : t.getAttributeValue(Attributes.ATTACK_DAMAGE);
        int level = Math.max(1, com.jayptucker.heroesevolved.progression.PlayerProgressionService.getLevel(p));
        Casts.start(new Copies.Later(p, AFTER, () -> {
            ArmPosePayload.show(p, theirs == null ? ArmPose.MIMIC_AFTER_YOU : theirs, 12, true);
            if (!near(p, t, 6)) return;
            // As hard as it meant it, up to a point.
            StyleHits.hurt(p, t, (float) Math.min(3 + level, .9 + hard * .35 + level * .25));
            if (t.isAlive()) StyleHits.shove(t, StyleHits.level(p).scale(.6).add(0, .2, 0));
            StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, 1.2F);
        }));
    }

    // ---- At rest
    /** They pick up whatever whoever's nearest is doing. If it's noticed, they both stop. */
    static void rest(ServerPlayer p) {
        if (!MimicryService.themselves(p) || !p.onGround() || p.getKnownMovement().horizontalDistanceSqr() > .0004 || p.isCrouching() || p.isUsingItem() || p.swinging || !p.getMainHandItem().isEmpty()) { STOOD.remove(p.getUUID()); return; }
        int stood = STOOD.merge(p.getUUID(), 10, Integer::sum);
        long now = Glimpses.now(p);
        ArmPose playing = ArmPosePayload.playing(p);
        if (stood < STANDS || now < NOTICED.getOrDefault(p.getUUID(), -1000L) || playing != null && !Gestures.held(playing)) return;
        LivingEntity near = null;
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(NEAR), t -> t != p && t.isAlive() && (t instanceof AbstractVillager || t instanceof ServerPlayer q && !q.isSpectator())))
            if ((near == null || t.distanceToSqr(p) < near.distanceToSqr(p)) && MimicMoves.sees(p, t)) near = t;
        if (near == null) return;
        ArmPose theirs = near instanceof ServerPlayer q ? ArmPosePayload.playing(q) : ArmPose.MIMIC_FOLDED;
        if (theirs == null || !Gestures.held(theirs)) return;
        if (looks(near, p) && looks(p, near)) {
            NOTICED.put(p.getUUID(), now + STOPS);
            ArmPosePayload.clearIf(p, theirs);
            if (near instanceof ServerPlayer q && MimicryService.themselves(q)) { NOTICED.put(q.getUUID(), now + STOPS); ArmPosePayload.clearIf(q, theirs); }
            return;
        }
        ArmPosePayload.show(p, theirs, 14);
    }
    private static boolean looks(LivingEntity a, LivingEntity b) { return b.getEyePosition().subtract(a.getEyePosition()).normalize().dot(a.getViewVector(1)) > .97; }

    @Override public void forget(ServerPlayer p) { THREW.remove(p.getUUID()); STOOD.remove(p.getUUID()); NOTICED.remove(p.getUUID()); }
    @Override public void clear() { THREW.clear(); STOOD.clear(); NOTICED.clear(); }
}
