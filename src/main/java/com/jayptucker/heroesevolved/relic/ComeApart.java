package com.jayptucker.heroesevolved.relic;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import static com.jayptucker.heroesevolved.relic.RelicGeometry.*;

/**
 * Hiro's hilt for somebody who isn't a Worldwalker: turned in the belt behind them, it does to them what it did to its own blade. They hang
 * together by a hair, and the next blow finds nothing between the pieces and goes through. One blow, or {@link RelicGeometry#APART_LASTS} ticks.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ComeApart extends RelicMoves.Use {
    /** The age a blow went through, or -1. */
    private int through = -1;

    ComeApart(ServerPlayer p) { super(p, RelicMoves.Move.HILT); }

    @Override void begins() {
        ArmPosePayload.show(p, ArmPose.RELIC_HILT, 16);
        StyleHits.sound(p, SoundEvents.CHAIN_STEP, .7F, 1.2F);
    }

    @Override protected boolean tick() {
        if (age == APART_TURNED) {
            stands(Piece.RELIC_APART, p.position(), APART_TURNED + APART_LASTS);
            SetPiecePayload.send(level, Piece.RELIC_APART, p.position(), p.position().add(0, 1, 0), 1, p);
            StyleHits.sound(p, SoundEvents.AMETHYST_CLUSTER_BREAK, .8F, .8F);
            StyleHits.sound(p, SoundEvents.GLASS_BREAK, .35F, 1.8F);
        }
        return through < 0 ? age < APART_TURNED + APART_LASTS : age < through + APART_PASSES;
    }

    @Override boolean again() { return age > APART_TURNED; }

    /** Whether they are loose now, with no blow through them yet. */
    public static boolean loose(ServerPlayer p) { return Casts.running(p, ComeApart.class) instanceof ComeApart cast && cast.age >= APART_TURNED && cast.through < 0; }

    /** Whether a blow lands on {@code p} at all: the first one goes through, and so does the rest of it. */
    private static boolean passes(ServerPlayer p) {
        if (!(Casts.running(p, ComeApart.class) instanceof ComeApart cast) || cast.age < APART_TURNED) return false;
        if (cast.through < 0) cast.goesThrough();
        return true;
    }
    private void goesThrough() {
        through = age;
        Vec3 at = p.position();
        SetPiecePayload.send(level, Piece.RELIC_THROUGH, at, at.add(0, 1, 0), 1, p);
        StyleHits.sound(p, SoundEvents.AMETHYST_CLUSTER_BREAK, 1, 1.4F);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .7F, .6F);
    }

    /** Somebody's blow, of whatever kind: a fall, a fire or hunger is nobody's, and finds them whole. */
    private static boolean blow(DamageSource source, Entity on) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && source.getEntity() != on && (source.getEntity() != null || source.getDirectEntity() != null);
    }

    /** Late, so a blow that a dodge or a shield of theirs already stopped doesn't cost them this. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void blow(LivingIncomingDamageEvent event) {
        if (event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer p && blow(event.getSource(), p) && passes(p)) event.setCanceled(true);
    }
    /** What is shot at them flies on. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void shot(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof ServerPlayer p && event.getProjectile().getOwner() != p && passes(p)) event.setCanceled(true);
    }
}
