package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Ice Skater: the blade cuts, and the third cut takes hold of what they were doing. An outside edge and an inside edge glide past
 * them; the toe-pick stops dead on one toe with a palm out, and their own swing freezes in front of it. Any strike breaks a still
 * within its reach, so the next thing hit is hit by that too. Every dodge is a glide that leaves a strip they slide on (backward it
 * is one long skate with the arms out), and the counter, Hard Freeze, hangs the blow that missed.
 */
public final class CryoStyle extends ComboStyle {
    public static final CryoStyle STYLE = new CryoStyle();
    public static final double EDGE_REACH = 4, PICK_REACH = 4.5, RING = 3.5;
    /** How long a skate's strip of ice lingers. */
    public static final int STRIP_TICKS = 60;

    private record Strip(ServerPlayer owner, Vec3 from, Vec3 to, long until) {}
    private final List<Strip> strips = new ArrayList<>();

    private CryoStyle() { super(ModAbilities.CRYOKINESIS_ID, "cryo.heroesevolved.too_tired"); }

    private static ServerLevel world(ServerPlayer p) { return p.serverLevel(); }

    public int strips(ServerPlayer p) { return (int) strips.stream().filter(s -> s.owner == p).count(); }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        // A still in front of the blade is what the blade meets.
        Still still = Stills.aimed(p, EDGE_REACH + .5, false);
        if (still != null && move != Move.LOW) Stills.crack(still, loaded ? 1.5 : 1);
        switch (move) {
            case LEAD, REAR -> edge(p, level, move == Move.REAR, loaded, still);
            case FINISHER -> toePick(p, level, still);
            case LOW -> ring(p, level);
        }
    }

    /** A long low cut as they glide past: outside edge, then inside edge with the other foot. */
    private void edge(ServerPlayer p, int level, boolean inside, boolean loaded, Still still) {
        Vec3 forward = StyleHits.level(p), side = StyleHits.right(forward).scale(inside ? -1 : 1), feet = p.position().add(0, .35, 0);
        LivingEntity target = StyleHits.aimed(p, EDGE_REACH, .6);
        if (p.onGround()) StyleMotion.push(p, forward.scale(.22).add(side.scale(.1)));
        if (target != null && Stills.holding(target) == null) {
            CryoMoves.hurt(p, target, (.9F + .2F * level) * (loaded ? 1.3F : 1));
            StyleHits.shove(target, side.scale(-.16).add(0, .04, 0));
        }
        CryoMoves.show(p, Piece.CRYO_KNOCK, feet.add(side.scale(1.3)).add(forward.scale(1.2)), feet.subtract(side.scale(1.1)).add(forward.scale(2.2)), .5, null);
        pose(p, inside ? ArmPose.CRYO_CROSS : ArmPose.CRYO_JAB, 9);
        StyleHits.sound(p, SoundEvents.GLASS_STEP, .8F, inside ? 1.7F : 1.4F);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .3F, 1.7F);
    }

    /** Dead stop on one toe, palm out: what they were about to do is in the ice in front of it, pointing back at them. */
    private void toePick(ServerPlayer p, int level, Still still) {
        LivingEntity target = StyleHits.aimed(p, PICK_REACH, .8);
        StyleMotion.push(p, new Vec3(0, Math.min(0, p.getDeltaMovement().y), 0));
        if (target != null && still == null) {
            CryoMoves.hurt(p, target, 1.5F + .4F * level);
            StyleHits.shove(target, StyleHits.level(p).scale(.45).add(0, .1, 0));
            Still swing = Stills.blow(p, p, target, swing(target));
            if (swing != null) {
                // An arm's length off, so they never stand inside it.
                Vec3 fwd = StyleHits.level(p);
                Stills.put(swing, p.position().add(fwd.scale(Math.max(2, target.position().subtract(p.position()).horizontalDistance() - .4))));
                Stills.turn(swing, fwd);
            }
        }
        Vec3 palm = CryoGeometry.hand(p, 1);
        CryoMoves.show(p, Piece.CRYO_BREATH, palm, palm.add(p.getLookAngle().scale(1.6)), .5, p);
        pose(p, ArmPose.CRYO_TOEPICK, 14);
        StyleHits.sound(p, SoundEvents.GLASS_PLACE, 1, 1.3F);
        StyleHits.sound(p, SoundEvents.PLAYER_HURT_FREEZE, .4F, 1.6F);
    }
    private static float swing(LivingEntity foe) { return foe.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 3 : (float) foe.getAttributeValue(Attributes.ATTACK_DAMAGE); }

    /** One turn on the spot, low, blade out: everybody round them is cut and sent sliding. */
    private void ring(ServerPlayer p, int level) {
        Vec3 feet = p.position();
        for (LivingEntity target : StyleHits.foes(p, feet, RING + 1)) {
            if (Math.abs(target.getY() - feet.y) > 1.5 || target.position().subtract(feet).horizontalDistance() > RING + target.getBbWidth() * .5 || Stills.holding(target) != null) continue;
            CryoMoves.hurt(p, target, .7F + .2F * level);
            StyleHits.away(target, feet, StyleHits.level(p), .55, .1);
        }
        CryoMoves.show(p, Piece.CRYO_FLOE, feet, feet.add(0, 1, 0), RING, null);
        pose(p, ArmPose.CRYO_GROUND, 14);
        StyleHits.sound(p, SoundEvents.GLASS_STEP, 1, .8F);
    }

    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Vec3 from = p.position();
        double length = special ? 6 : 5;
        StyleMotion.dash(p, direction.scale(special ? 1.15 : 1.2), .04, 5, special ? 9 : 7, false, false);
        pose(p, special ? ArmPose.CRYO_SPIN : ArmPose.CRYO_SURF, special ? 14 : 10);
        Vec3 to = from.add(direction.scale(length));
        strips.add(new Strip(p, from, to, now(p) + STRIP_TICKS));
        SetPiecePayload.send(world(p), Piece.STYLE_ICE_STRIP, from, to, 1, null);
        AbilityEffects.send(world(p), Kind.CRYO_RIDE, from, to, 1);
        StyleHits.sound(p, SoundEvents.GLASS_STEP, .8F, 1.5F);
    }

    /** Hard Freeze: the blow that missed is hanging there, and points back at whoever swung it. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity attacker = f.marked();
        if (attacker != null && attacker.distanceToSqr(p) < 10 * 10) {
            Still swing = Catches.missed(p, attacker);
            if (swing != null) Stills.turn(swing, CryoMoves.flat(attacker.position().subtract(swing.at()), p.getYRot()));
        }
        pose(p, ArmPose.CRYO_PRISON, 10);
        StyleHits.sound(p, SoundEvents.GLASS_PLACE, .9F, 1.7F);
        say(p, "cryo.heroesevolved.hard_freeze");
    }

    /** Foes on a skate's strip can't stop until they're off the end of it. */
    @Override
    public void tick(net.minecraft.server.MinecraftServer server) {
        super.tick(server);
        long now = server.overworld().getGameTime();
        strips.removeIf(s -> now > s.until || !s.owner.isAlive());
        if (now % 2 != 0) return;
        for (Strip s : strips) {
            Vec3 ab = s.to.subtract(s.from), way = CryoMoves.flat(ab, 0);
            for (LivingEntity target : StyleHits.foes(s.owner, s.from.lerp(s.to, .5), ab.length() * .5 + 1.5)) {
                double t = Math.clamp(target.position().subtract(s.from).dot(ab) / Math.max(1e-4, ab.lengthSqr()), 0, 1);
                if (target.position().distanceTo(s.from.add(ab.scale(t))) > 1.1 || Math.abs(target.getY() - s.from.y) > 1.2 || Casts.boss(target) || Stills.holding(target) != null) continue;
                StyleHits.shove(target, way.scale(.3));
            }
        }
    }

    @Override
    public void forget(ServerPlayer player) {
        super.forget(player);
        strips.removeIf(s -> s.owner == player);
    }

    @Override public void clear() { super.clear(); strips.clear(); }
}
