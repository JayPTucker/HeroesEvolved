package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import static com.jayptucker.heroesevolved.invisibility.ForceMoves.*;

/** Squeeze, Not a Sound and On Edge, and the pane that was There All Along. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ForceSkills {
    public static final double SQUEEZE_REACH = 16, SQUEEZE_SIDE = 2.4, HUSH_REACH = 16, EDGE_REACH = 16, ALONG_REACH = 16;
    public static final int SQUEEZE_TICKS = 12, HUSH_TICKS = 100, EDGE_TICKS = 6, ALONG_AGAIN = 1200;
    private static final Map<UUID, Long> ALONG = new HashMap<>();
    private ForceSkills() {}
    static double squeeze(int tier) { return 6 + 1.2 * tier; }
    static double edge(int tier) { return 5 + 1.1 * tier; }

    static LivingEntity aim(ServerPlayer p, double reach) { return StyleHits.aimed(p, reach, .6); }
    static boolean canUse(ServerPlayer p, String mechanic) {
        return switch (mechanic) {
            case "squeeze" -> aim(p, SQUEEZE_REACH) != null || refuse(p, "invisibility.heroesevolved.nobody");
            case "not_a_sound" -> { LivingEntity t = aim(p, HUSH_REACH); yield t == null ? refuse(p, "invisibility.heroesevolved.nobody") : Sore.takes(t) || refuse(p, "invisibility.heroesevolved.not_again"); }
            case "on_edge" -> !Panes.theirs(p).stream().filter(q -> near(p, q) != null).toList().isEmpty() || refuse(p, "invisibility.heroesevolved.no_edge");
            default -> true;
        };
    }

    /** One on each side of them, and then they come together. */
    static boolean squeeze(ServerPlayer p) {
        LivingEntity t = aim(p, SQUEEZE_REACH);
        if (t == null) return false;
        pose(p, ArmPose.FORCE_WEAVE, SQUEEZE_TICKS);
        Vec3 at = middle(t), across = at.subtract(p.getEyePosition()).cross(new Vec3(0, 1, 0)).normalize();
        if (across.lengthSqr() < .5) across = new Vec3(1, 0, 0);
        Vec3 side = across;
        ForceFieldService.show(p, Piece.FORCE_SQUEEZE, at, at.add(side.scale(SQUEEZE_SIDE)), t.getBbHeight() + .4, t, true);
        sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.4F);
        double k = Panes.nowhere(p, !Panes.shining(p));
        InvisibilityService.gives(p);
        after(p, SQUEEZE_TICKS, () -> {
            if (!t.isAlive() || t.level() != p.level()) return;
            pose(p, ArmPose.FORCE_CRUSH, 10);
            Vec3 now = middle(t);
            for (LivingEntity f : foes(p, now, SQUEEZE_SIDE)) {
                if (f != t && Math.abs(middle(f).subtract(now).dot(side)) > SQUEEZE_SIDE) continue;
                ForceFieldService.hurt(p, f, (float) (squeeze(tier(p)) * k * (f == t ? 1 : .6)));
                if (!Casts.boss(f)) { ForceFieldService.throwAway(f, now.subtract(middle(f)).multiply(1, 0, 1).scale(.3).add(0, .1, 0)); f.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, false, false)); }
            }
            show(p, Piece.FORCE_SMACK, now.add(side.scale(.4)), now, 1.2, null);
            show(p, Piece.FORCE_SMACK, now.subtract(side.scale(.4)), now, 1.2, null);
            sound(p, now, SoundEvents.GLASS_HIT, 1.5F, .6F);
            sound(p, now, SoundEvents.PLAYER_ATTACK_CRIT, 1, .6F);
        });
        return true;
    }

    /** A bubble round their head. */
    static boolean hush(ServerPlayer p) {
        LivingEntity t = aim(p, HUSH_REACH);
        if (t == null || !Sore.takes(t)) return false;
        pose(p, ArmPose.FORCE_QUIET, 14);
        Sore.hush(p, t, HUSH_TICKS);
        return true;
    }

    /** Every pane they've got turns sideways, and goes through whoever's nearest to it. */
    static boolean onEdge(ServerPlayer p) {
        pose(p, ArmPose.FORCE_SHOVE, 16);
        Map<LivingEntity, Integer> times = new HashMap<>();
        boolean any = false;
        for (Pane q : Panes.theirs(p)) {
            LivingEntity t = near(p, q);
            if (t == null) continue;
            any = true;
            int n = times.merge(t, 1, Integer::sum);
            boolean clear = q.clear();
            Vec3 from = q.at(), to = middle(t), on = to.add(to.subtract(from).normalize().scale(2.5));
            Panes.end(q, 0);
            ForceFieldService.show(p, Piece.FORCE_EDGE, from, on, EDGE_TICKS, null, true);
            after(p, EDGE_TICKS, () -> {
                if (!t.isAlive()) return;
                t.invulnerableTime = 0;
                ForceFieldService.hurt(p, t, (float) (edge(tier(p)) * Panes.nowhere(p, clear) * Math.pow(.6, n - 1)));
                show(p, Piece.FORCE_SMACK, middle(t), middle(t).add(on.subtract(from).normalize()), .8, null);
                sound(p, t.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 1.6F);
                sound(p, t.position(), SoundEvents.GLASS_BREAK, .8F, 1.6F);
            });
        }
        if (any) InvisibilityService.gives(p);
        return any;
    }
    private static LivingEntity near(ServerPlayer p, Pane q) {
        if (q.kind == Pane.Kind.UMBRELLA) return null;
        Vec3 at = q.at();
        return foes(p, at, EDGE_REACH).stream().filter(t -> StyleHits.exposed(p, at, middle(t))).min(Comparator.comparingDouble(t -> middle(t).distanceToSqr(at))).orElse(null);
    }

    /** There All Along: a friend's about to go down, and there's a pane there. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void along(LivingDamageEvent.Pre event) {
        LivingEntity t = event.getEntity();
        if (!(t.level() instanceof net.minecraft.server.level.ServerLevel level) || event.getNewDamage() < t.getHealth() || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        for (ServerPlayer p : level.players()) if (saves(p, t)) { event.setNewDamage(0); return; }
    }
    static boolean saves(ServerPlayer p, LivingEntity t) {
        long now = ForceFieldService.now(p);
        if (p == t || t.distanceTo(p) > ALONG_REACH || ALONG.getOrDefault(p.getUUID(), -100000L) > now || !mine(p) || !has(p, InvisibilitySkills.THERE_ALL_ALONG) || !ForceFieldService.friend(p, t)
                || !(t instanceof net.minecraft.world.entity.player.Player) && !(t instanceof net.minecraft.world.entity.TamableAnimal) && !(t instanceof net.minecraft.world.entity.npc.AbstractVillager)) return false;
        ALONG.put(p.getUUID(), now + ALONG_AGAIN);
        LivingEntity by = t.getLastHurtByMob();
        Vec3 way = by != null && by.level() == t.level() ? middle(by).subtract(middle(t)).multiply(1, 0, 1) : t.getLookAngle().multiply(1, 0, 1);
        way = way.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : way.normalize();
        Pane pane = Panes.put(new Pane(p, Pane.Kind.SAVE, t.position().add(0, 1.15, 0).add(way.scale(.9)), way, ForceGeometry.PANE, ForceGeometry.PANE_HIGH, most(p), ForceGeometry.PANE_TICKS));
        Panes.find(p, pane.found, most(p) * .5, 0, .2F);
        sound(p, t.position(), SoundEvents.AMETHYST_BLOCK_HIT, 1.2F, 1);
        return true;
    }
    static void forget(ServerPlayer p) { ALONG.remove(p.getUUID()); }
    static void clear() { ALONG.clear(); }
}
