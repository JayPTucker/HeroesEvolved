package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;
import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * Gone Wild, and what it costs. For as long as it lasts everything comes up ripe and free; but its planter goes on
 * growing too, slower each second, until they pick themselves (as hard as they are old) or the wood closes over them:
 * six seconds a tree in blossom, that friends mend round and an axe has open sooner.
 */
public final class Wild {
    private static final ResourceLocation ROOTS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "overgrowth_wild");
    private static final class Wood { final ServerPlayer p; long until; Vec3 at; Wood(ServerPlayer p, long until) { this.p = p; this.until = until; at = p.position(); } }
    private static final Map<UUID, Wood> SHUT = new HashMap<>();

    private Wild() {}

    static void start(ServerPlayer p) {
        pose(p, ArmPose.OG_WILD, 26);
        Vec3 at = ground(p, p.position().add(0, .3, 0));
        show(p, Piece.OG_WILD, at, at.add(0, 1, 0), 1, p);
        sound(p, at, SoundEvents.SPORE_BLOSSOM_PLACE, 1.6F, .6F);
        sound(p, at, SoundEvents.ROOTED_DIRT_BREAK, 1.6F, .5F);
        shake(p, at, 12, .3F, 10);
        for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), 3.5)) Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.6).add(0, .3, 0));
        say(p, "overgrowth.heroesevolved.wild");
    }

    /** Roots catch at the feet: a little slower each second. */
    static void grow(ServerPlayer p, int held, int safe) {
        double k = Math.min(1, held / (double) safe);
        if (held % 10 == 0) slow(p, -.65 * k * k - .08);
        if (held % 20 == 0) sound(p, p.position(), SoundEvents.WOOD_STEP, .8F + (float) k * .6F, 1.1F - (float) k * .5F);
        if (held == safe - 40) say(p, "overgrowth.heroesevolved.pick_yourself");
        if (held > safe * .4 && Soaring.riding(p, Soaring.Kind.RUNNER)) Soaring.stop(p, true);
    }
    private static void slow(ServerPlayer p, double by) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(ROOTS, by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** They picked themselves: the bark bursts off in thorns and petals, harder the longer it was left. */
    static void sprung(ServerPlayer p, double k) {
        loose(p);
        double r = 3.5 + 4 * k;
        Vec3 at = p.position();
        pose(p, ArmPose.OG_BURST_OUT, 18);
        show(p, Piece.OG_SELF, at, at.add(0, 1, 0), r, p, (int) (k * 100));
        sound(p, at, SoundEvents.WOOD_BREAK, 1.8F, .6F);
        sound(p, at, SoundEvents.CROSSBOW_SHOOT, 1.4F, .7F);
        sound(p, at, SoundEvents.CAVE_VINES_PICK_BERRIES, 1.4F, .7F);
        shake(p, at, 18, .25F + .3F * (float) k, 9);
        for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), r)) {
            OvergrowthService.strike(p, t, damage(p, 5 + 15 * k), at.add(0, 1, 0), 1 + .6 * k);
            Casts.hurl(p, t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.7 + .7 * k).add(0, .35, 0), 2 + 2 * k);
        }
    }

    // ---- The wood

    public static boolean wooden(ServerPlayer p) { Wood w = SHUT.get(p.getUUID()); return w != null && w.p == p; }

    static void wood(ServerPlayer p) {
        Soaring.stop(p, false);
        SHUT.put(p.getUUID(), new Wood(p, Reserve.now(p) + GrowthGeometry.WOODEN));
        slow(p, -1);
        var jump = p.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) jump.addOrUpdateTransientModifier(new AttributeModifier(ROOTS, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        flag(p, OvergrowthService.WOODEN, true);
        pose(p, ArmPose.OG_WOODEN, GrowthGeometry.WOODEN + 4);
        sound(p, p.position(), SoundEvents.WOOD_PLACE, 1.8F, .4F);
        sound(p, p.position(), SoundEvents.SPORE_BLOSSOM_PLACE, 1.4F, .8F);
        say(p, "overgrowth.heroesevolved.closed");
    }

    private static void loose(ServerPlayer p) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(ROOTS);
        var jump = p.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) jump.removeModifier(ROOTS);
    }
    static void stop(ServerPlayer p) {
        loose(p);
        if (SHUT.remove(p.getUUID()) != null) flag(p, OvergrowthService.WOODEN, false);
    }

    static void tick(MinecraftServer server) {
        for (Wood w : List.copyOf(SHUT.values())) {
            ServerPlayer p = w.p;
            long now = Reserve.now(p);
            if (!p.isAlive() || p.isRemoved()) { SHUT.remove(p.getUUID()); continue; }
            // Pinned where they stood; they still fall if the ground goes.
            Vec3 v = p.getDeltaMovement();
            if (v.horizontalDistanceSqr() > 1e-4) StyleMotion.push(p, new Vec3(0, Math.min(0, v.y), 0));
            for (ServerPlayer f : p.serverLevel().players()) {
                if (!f.swinging || f.swingTime != 0 || f == p || f.distanceToSqr(p) > 20 || !(f.getMainHandItem().getItem() instanceof AxeItem) || !Garden.friend(p, f)) continue;
                if (p.getBoundingBox().inflate(.6).clip(f.getEyePosition(), f.getEyePosition().add(f.getLookAngle().scale(4.5))).isEmpty()) continue;
                w.until -= 40;
                show(p, Piece.OG_CHIPS, p.position().add(0, 1.1, 0), f.getEyePosition(), 1.4, null, 1);
                sound(p, p.position(), SoundEvents.AXE_STRIP, 1.4F, .8F);
            }
            // A tree in blossom: everyone on their side within eight blocks mends the whole time.
            if (now % 20 == 0) for (LivingEntity f : Casts.friends(p, p.position(), WILD_MENDS, true)) if (f.getHealth() < f.getMaxHealth()) Garden.mended(p, f, 1, p.position().add(0, 3, 0));
            if (now < w.until) continue;
            Vec3 at = p.position();
            stop(p);
            pose(p, ArmPose.OG_STEP_OUT, 18);
            show(p, Piece.OG_SPLIT, at, at.add(StyleHits.level(p)), 1, null);
            sound(p, at, SoundEvents.WOOD_BREAK, 1.8F, .5F);
        }
    }

    static void clear() { SHUT.clear(); }
}
