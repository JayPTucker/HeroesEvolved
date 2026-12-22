package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Cut Loose, the second signature: a foe's shadow cut off at the heels. It gets up, and for fifteen seconds whatever the foe
 * does, it does back to the foe. A boss's comes only half away: it stays on its feet, and gives back the next three blows.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CutLoose extends Signatures.Run {
    public static final String MECHANIC = "cut_loose";
    private static final List<CutLoose> ALL = new ArrayList<>();
    private final LivingEntity foe;
    private final boolean boss;
    private Vec3 at;
    private int next = CUT_LOOSE_AT + 24, back;

    private CutLoose(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier); this.foe = foe; boss = Casts.boss(foe); at = ShadeGeometry.behind(foe.position(), foe.getYHeadRot(), 1); }

    private static LivingEntity target(ServerPlayer p) {
        LivingEntity foe = aimed(p, 12);
        return foe != null && foe.distanceToSqr(p) < 144 ? foe : null;
    }
    public static boolean canUse(ServerPlayer p) {
        if (!ShadeService.wields(p) || Umbra.UMBRA.spent(p) || Under.is(p) || Scout.out(p)) return false;
        boolean any = target(p) != null;
        if (!any) say(p, "shade.heroesevolved.nobody");
        return any;
    }

    public static boolean activate(ServerPlayer p, int tier) {
        LivingEntity foe = target(p);
        if (foe == null) return false;
        if (reach(p, foe) == null) { short_(p, Shadows.fall(foe).foot()); return false; }
        CutLoose run = new CutLoose(p, tier, foe);
        if (!Signatures.start(MECHANIC, run)) return false;
        // Down at its heels, wherever it stood: through the shadow, as ever.
        if (foe.distanceToSqr(p) > 2.6 * 2.6) {
            Vec3 heel = ShadeGeometry.behind(foe.position(), foe.getYHeadRot(), 1.15 + foe.getBbWidth() * .5), stand = Under.stand(p, heel, net.minecraft.core.Direction.UP);
            if (stand != null) {
                show(p, Piece.SHADE_HOLE, p.position(), p.position().add(0, 1, 0), 1, null);
                Vec3 to = foe.position().subtract(stand);
                p.teleportTo(p.serverLevel(), stand.x, stand.y, stand.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 35);
                p.absMoveTo(stand.x, stand.y, stand.z);
                show(p, Piece.SHADE_HOLE, stand, stand.add(0, 1, 0), 1, p);
            }
        }
        ALL.add(run);
        pose(p, ArmPose.SHADE_CUT, 22);
        show(p, Piece.SHADE_CUT, Shadows.fall(foe).foot(), foe.position(), 1, foe, run.length());
        sound(p, foe.position(), SoundEvents.SHEEP_SHEAR, 1.4F, .6F);
        return true;
    }

    private int length() { return boss ? CUT_LOOSE_BOSS : CUT_LOOSE_TICKS; }

    @Override protected boolean tick() {
        if (!foe.isAlive() || foe.level() != level) return false;
        if (age < CUT_LOOSE_AT) return true;
        if (age == CUT_LOOSE_AT) {
            sound(player, foe.position(), SoundEvents.SHEEP_SHEAR, 1.4F, .4F);
            sound(player, foe.position(), SoundEvents.WARDEN_EMERGE, .5F, 1.6F);
            Umbra.UMBRA.glow(player, .2);
        }
        // It keeps in front of the foe, a step off, whichever way that turns.
        Vec3 face = Vec3.directionFromRotation(0, foe.getYHeadRot());
        Vec3 want = foe.position().add((boss ? face.scale(-1) : face).scale(1.5 + foe.getBbWidth() * .5));
        double g = Shadows.ground(level, want.x, foe.getY(), want.z, 1.6, 3);
        at = at.lerp(new Vec3(want.x, Double.isNaN(g) ? foe.getY() : g, want.z), .22);
        if (age % 2 == 0) { Marks.LOOSE.on(foe, boss ? .5 : 1, 8, at); }
        if (age % 20 == 0) {
            Marks.PARTED.on(foe, boss ? .5 : 1, 40);
            foe.removeEffect(MobEffects.INVISIBILITY);
            for (LivingEntity f : Casts.friends(player, player.position(), 48, true)) if (f instanceof ServerPlayer viewer) PrivateGlow.glow(viewer, foe, 40);
        }
        if (!boss && age >= next) {
            next = age + 22;
            if (at.distanceToSqr(foe.position()) < 9 + foe.getBbWidth() * foe.getBbWidth()) strike(damage(player, 1.2 + tier * .25));
        }
        return age < length() && !(boss && back >= 3);
    }

    private void strike(double damage) {
        show(player, Piece.SHADE_LOOSE_HIT, at, Casts.centre(foe), 1, foe);
        blow(player, foe, damage, at);
        if (!boss) Casts.move(foe, foe.position().subtract(at).multiply(1, 0, 1).normalize().scale(.2).add(0, .08, 0));
    }

    /** Blow for blow: what the foe has just done to somebody is done back to it. */
    @SubscribeEvent
    public static void backAgain(LivingDamageEvent.Post event) {
        if (ALL.isEmpty() || event.getNewDamage() <= 0 || event.getEntity().level().isClientSide) return;
        for (CutLoose run : List.copyOf(ALL)) if (event.getSource().getEntity() == run.foe && event.getEntity() != run.foe && run.age > CUT_LOOSE_AT && Signatures.running(MECHANIC, run.player)) {
            run.back++;
            float hit = Math.min(event.getNewDamage(), 20);
            Casts.start(later(run.player, 4, () -> { if (run.foe.isAlive()) run.strike(Math.max(hit, damage(run.player, 1.5))); }));
        }
    }

    private void over() { ALL.remove(this); Marks.LOOSE.off(foe); Marks.PARTED.off(foe); }
    @Override protected void cancel() { over(); }
    static void sweep() { ALL.removeIf(run -> { if (Signatures.running(MECHANIC, run.player)) return false; Marks.LOOSE.off(run.foe); Marks.PARTED.off(run.foe); return true; }); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { ALL.clear(); }
}
