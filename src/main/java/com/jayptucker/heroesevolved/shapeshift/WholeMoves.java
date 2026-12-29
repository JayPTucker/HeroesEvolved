package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Move;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Out;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftTraits.Trait;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** Morph: all of you. A look and you're it; hold it on a block and you're that. */
final class WholeMoves {
    private WholeMoves() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case SNEAK -> ShapeshiftService.openWheel(p);
            case SPRINT -> ShapeshiftSkills.quickChange(p);
            case AIR -> fly(p);
            case DODGE -> ShapeshiftTricks.reflect(p, ShapeMoves.attacker(p, ShapeshiftTricks.REFLECT_REACH));
            default -> tap(p);
        };
    }
    private static boolean tap(ServerPlayer p) {
        double reach = ShapeshiftSkills.glance(p) ? PartGeometry.GLANCE : ShapeshiftService.STUDY_REACH;
        LivingEntity t = Targeting.livingEntityInSight(p, reach, e -> e != p && e.isAlive());
        if (t != null || ShapeshiftBlocks.inSight(p, ShapeshiftService.STUDY_REACH) == null) return ShapeshiftService.study(p);
        ShapeMoves.say(p, "shapeshift.heroesevolved.hold_for_block");
        com.jayptucker.heroesevolved.newpower.Casts.start(new Still(p));
        return true;
    }
    /** Nobody there to be, but there's a wall: they've got to hold on for it, or every press that misses is a brick. */
    private static final class Still extends Out {
        Still(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!held(Move.MORPH)) return false;
            if (age < Press.HOLD) return true;
            ShapeshiftService.study(p);
            return false;
        }
    }
    /** The best thing with wings they know. If there isn't one, a chicken: it's not flying, but it's a soft landing. */
    static boolean fly(ServerPlayer p) {
        ShapeshiftForm best = null;
        double much = 0;
        for (ShapeshiftForm f : ShapeshiftService.forms(p)) {
            LivingEntity e = f.creature() ? ShapeshiftForms.example(p.serverLevel(), f.type()) : null;
            if (e == null || ShapeshiftService.refusal(p, e) != null) continue;
            double worth = wings(p, e);
            if (worth > much) { much = worth; best = f; }
        }
        for (ShapeshiftForm f : Bestiary.met(p)) {
            LivingEntity e = ShapeshiftForms.example(p.serverLevel(), f.type());
            if (e == null || ShapeshiftService.refusal(p, e) != null) continue;
            double worth = wings(p, e);
            if (worth > much) { much = worth; best = f; }
        }
        if (best != null && ShapeshiftService.morph(p, best)) return true;
        return best == null && ShapeshiftService.soft(p, EntityType.CHICKEN);
    }
    private static double wings(ServerPlayer p, LivingEntity e) {
        var t = ShapeshiftTraits.of(e);
        boolean old = com.jayptucker.heroesevolved.mimicry.MimicryService.unlockLevel(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.SHAPESHIFTING_ID) >= ShapeshiftForms.ODD;
        return t.contains(Trait.FLIGHT) ? 3 : t.contains(Trait.FLUTTER) && old ? 2 : 0;
    }
}
