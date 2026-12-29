package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Reckless Brawler: somebody who can't stay hurt doesn't fight like someone who can. Every swing is a heavy hook or haymaker that costs
 * them a little health and hits harder the more hurt they already are; the finisher is a headbutt that leaves the foe reeling; low is a
 * shoulder-down tackle, and on bone legs it's a stamp. <b>What they're swinging matters:</b> a grown arm, or a grown shoulder, does to them
 * what it does ({@link RegenMoves#blow}). There are no dodges: a Movement-and-direction press is a Brace, and the direction's the part they
 * offer. For a moment every blow lands at half strength, and the first one loads Payback: the next swing gives most of it back.
 */
public final class RegenStyle extends ComboStyle {
    public static final RegenStyle STYLE = new RegenStyle();
    public static final double SWING_REACH = 4, TACKLE_REACH = 5;
    /** How long a brace lasts, and how much of each braced blow still lands. */
    public static final int BRACE_TICKS = 16;
    public static final float BRACED = .5F, PAYBACK = .8F;

    private RegenStyle() { super(ModAbilities.REGENERATION_ID, "regen.heroesevolved.too_tired"); }

    private static ServerLevel world(ServerPlayer p) { return p.serverLevel(); }

    /** A broken arm can't swing (Regeneration's body: see BodyService). */
    @Override
    protected boolean canFight(ServerPlayer player) {
        return super.canFight(player) && BodyService.canUseHand(player, net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    /** The worse they're hurt, the harder they hit: up to half again at the edge of death. */
    private static float rage(ServerPlayer p) { return 1 + .5F * (1 - p.getHealth() / p.getMaxHealth()); }

    /** They pay for the swing themselves; their body pays them back. */
    private static void bleed(ServerPlayer p, float health) {
        if (p.getHealth() > health + 2) p.setHealth(p.getHealth() - health);
    }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        switch (move) {
            case LEAD, REAR -> swing(p, f, level, move == Move.REAR, loaded);
            case FINISHER -> headbutt(p, level);
            case LOW -> tackle(p, level);
        }
    }

    private void swing(ServerPlayer p, Fighter f, int level, boolean rear, boolean loaded) {
        LivingEntity target = StyleHits.aimed(p, SWING_REACH, .6);
        float damage = (.8F + .2F * level) * rage(p) + (loaded ? (float) f.banked * PAYBACK : 0);
        if (target != null) {
            Vec3 way = StyleHits.level(p).scale(loaded ? 1.2 : .18).add(StyleHits.right(StyleHits.level(p)).scale(rear ? -.08 : .08));
            RegenMoves.blow(p, target, rear ? Part.RIGHT_ARM : Part.LEFT_ARM, damage, way);
            if (loaded) CameraShakePayload.sendAround(world(p), target.position(), 10, .25F, 6);
        }
        if (loaded) f.banked = 0;
        else bleed(p, 1);
        pose(p, rear ? ArmPose.REGEN_HAYMAKER : ArmPose.REGEN_HOOK, 10);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, .8F, loaded ? .7F : .95F);
    }

    /** The head driven into theirs: they reel, weak and slow, and it's felt at both ends. */
    private void headbutt(ServerPlayer p, int level) {
        LivingEntity target = StyleHits.aimed(p, SWING_REACH, .6);
        if (target != null) {
            RegenMoves.blow(p, target, Part.BODY, (1 + .5F * level) * rage(p), StyleHits.level(p).scale(.8));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1, false, false, true));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2, false, false, true));
            target.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0, false, false, true));
            CameraShakePayload.sendAround(world(p), target.position(), 8, .2F, 4);
        }
        bleed(p, 2);
        pose(p, ArmPose.REGEN_HEADBUTT, 12);
        StyleHits.sound(p, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .6F, 1.3F);
    }

    /** Shoulder down, five blocks. On bone legs they don't go anywhere: the foot does, and everyone round it feels it. */
    private void tackle(ServerPlayer p, int level) {
        Part leg = Growths.GROWTHS.has(p, Part.RIGHT_LEG, Growth.BONE) ? Part.RIGHT_LEG : Growths.GROWTHS.has(p, Part.LEFT_LEG, Growth.BONE) ? Part.LEFT_LEG : null;
        if (leg != null) {
            for (LivingEntity t : StyleHits.foes(p, p.position().add(0, .5, 0), 3.4)) RegenMoves.blow(p, t, leg, (1 + .3F * level) * rage(p), RegenMoves.away(p.position(), t.position(), StyleHits.level(p)));
            RegenMoves.show(p, Piece.REGEN_SLAM, p.position(), p.position(), 3, null, 1 << Growth.BONE.ordinal());
            CameraShakePayload.sendAround(world(p), p.position(), 10, .3F, 6);
            pose(p, ArmPose.REGEN_STAMP, 12);
            StyleHits.sound(p, SoundEvents.MACE_SMASH_GROUND, .8F, .9F);
            return;
        }
        Vec3 forward = StyleHits.level(p);
        StyleMotion.dash(p, forward.scale(1.3), .05, 4, 6, false, false);
        LivingEntity target = StyleHits.firstInTube(p, p.getEyePosition().add(0, -.8, 0), forward, TACKLE_REACH, .7, false);
        // Whoever's nearest is still in the way of a shoulder.
        if (target == null) target = StyleHits.foes(p, p.position().add(0, .9, 0), 2.4).stream().findFirst().orElse(null);
        if (target != null) {
            RegenMoves.blow(p, target, Part.BODY, (1 + .3F * level) * rage(p), forward.scale(1.2));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, false, false, true));
        }
        pose(p, ArmPose.REGEN_TACKLE, 12);
        StyleHits.sound(p, SoundEvents.RAVAGER_ATTACK, .5F, 1.4F);
    }

    /** No dodging: every direction is a brace, and nothing misses. */
    @Override protected int evadeTicks(boolean special) { return 0; }

    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        StyleMotion.brace(p, BRACE_TICKS);
        // The way they lean is the part they give them.
        Part part = switch (dodge) { case LEFT -> Part.LEFT_ARM; case RIGHT -> Part.RIGHT_ARM; case BACK -> Part.RIGHT_LEG; default -> Part.BODY; };
        Growths.GROWTHS.brace(p, part, BRACE_TICKS + 4);
        Press.dodge(p, null);
        // Forward isn't standing and taking it: a braced shoulder charge straight at them (Trello #252).
        if (dodge == Dodge.FORWARD) StyleMotion.dash(p, direction.scale(1.1), .08, 4, 6, false, false);
        else StyleMotion.push(p, new Vec3(0, p.getDeltaMovement().y, 0));
        f.banked = 0;
        pose(p, switch (part) { case LEFT_ARM -> ArmPose.REGEN_GUARD_LEFT; case RIGHT_ARM -> ArmPose.REGEN_GUARD_RIGHT; case RIGHT_LEG -> ArmPose.REGEN_GUARD_LEG; default -> ArmPose.REGEN_GUARD; }, BRACE_TICKS);
        StyleHits.sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), .8F, .7F);
    }

    /** A braced blow lands at half strength; the whole of it is banked, and the first one loads Payback. */
    @Override
    public float braced(ServerPlayer p, DamageSource source, float amount) {
        Fighter f = fighter(p);
        boolean first = f.banked <= 0;
        f.banked += amount;
        if (first) counter(p, source);
        Press.dodge(p, source.getEntity() instanceof LivingEntity foe ? foe : null);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .7F, .6F);
        return amount * BRACED;
    }

    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        // It lands, and they open out through it: Payback is loaded.
        pose(p, ArmPose.REGEN_PAYBACK, 10);
        RegenMoves.show(p, Piece.REGEN_THUMP, p.position(), p.position(), 1.4, p);
        say(p, "regen.heroesevolved.payback");
    }
}
