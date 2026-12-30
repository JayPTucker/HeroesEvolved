package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.PanePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static com.jayptucker.heroesevolved.invisibility.ForceMoves.*;

/** Bubble: round one of them, round yourself, or round somebody who may never know. What it holds is {@link ForceFieldService}'s. */
final class Bubbles {
    private static final int BOUNCE = 60, ROLLS = 44, FRIEND = 160;
    private Bubbles() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> bounce(p);
            case SPRINT -> roll(p);
            case SNEAK -> friend(p);
            case DODGE -> fist(p);
            default -> {
                if (!ForceFieldService.bubble(p)) yield false;
                // Kept hold of: it closes.
                Casts.start(new Out(p) {
                    @Override protected boolean tick() {
                        if (!held(Move.BUBBLE)) return false;
                        if (age < 16) return true;
                        ForceFieldService.crush(p);
                        return false;
                    }
                });
                yield true;
            }
        };
    }
    /** Round themselves as they fall. The further it was, the higher they go. */
    private static boolean bounce(ServerPlayer p) {
        ForceFieldService.shelter(p, p, BOUNCE);
        pose(p, ArmPose.FORCE_CURL, 20);
        StyleMotion.cushion(p, BOUNCE + 60);
        Casts.start(new Out(p) {
            int bounces;
            double down = Math.max(.4, -p.getDeltaMovement().y);
            @Override protected boolean tick() {
                if (!ForceFieldService.sheltered(p)) return false;
                down = Math.max(down * .995, -p.getDeltaMovement().y);
                p.resetFallDistance();
                if (p.onGround() && age > 1) {
                    if (++bounces > 2 || p.isShiftKeyDown()) return false;
                    double up = Math.min(1.5, down * 1.05 + .25);
                    Vec3 v = p.getDeltaMovement();
                    StyleMotion.push(p, new Vec3(v.x * 1.3, up, v.z * 1.3));
                    for (LivingEntity t : foes(p, p.position().add(0, .6, 0), 2.6)) { ForceFieldService.hurt(p, t, 3 + tier(p)); if (!Casts.boss(t)) StyleHits.away(t, p.position(), forward(p), .7, .3); }
                    sound(p, p.position(), SoundEvents.SLIME_BLOCK_FALL, 1.1F, 1.2F);
                    down = .4;
                }
                return age < BOUNCE;
            }
        });
        return true;
    }
    /** In they get, and over them it goes. */
    private static boolean roll(ServerPlayer p) {
        ForceFieldService.shelter(p, p, ROLLS + 6);
        pose(p, ArmPose.FORCE_CURL, ROLLS);
        double k = Panes.nowhere(p, !Panes.shining(p));
        InvisibilityService.gives(p);
        Casts.start(new Hands(p) {
            final Set<UUID> over = new HashSet<>();
            @Override protected boolean tick() {
                if (!ForceFieldService.sheltered(p) || p.isShiftKeyDown()) return false;
                Vec3 v = forward(p).scale(.62);
                StyleMotion.push(p, new Vec3(v.x, p.horizontalCollision && p.onGround() ? .42 : p.getDeltaMovement().y, v.z));
                p.resetFallDistance();
                for (LivingEntity t : foes(p, p.position().add(0, .9, 0), 2)) if (over.add(t.getUUID())) {
                    ForceFieldService.hurt(p, t, (float) ((6 + 1.2 * tier(p)) * (over.size() == 1 ? k : 1)));
                    if (!Casts.boss(t)) { ForceFieldService.throwAway(t, forward(p).scale(.5).add(0, .4, 0)); Panes.flat(t, 24); }
                    sound(p, t.position(), SoundEvents.AMETHYST_BLOCK_HIT, 1.2F, .7F);
                }
                return age < ROLLS;
            }
            @Override protected void end() { ForceFieldService.popShelter(p); }
        });
        return true;
    }
    /** Round a friend, who may never know. */
    private static boolean friend(ServerPlayer p) {
        LivingEntity t = ForceFieldService.friendInSight(p);
        if (t == null) return refuse(p, "invisibility.heroesevolved.no_friend");
        ForceFieldService.shelter(p, t, FRIEND);
        Panes.room(p);
        pose(p, ArmPose.FORCE_QUIET, 14);
        sound(p, t.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .5F, 1.8F);
        return true;
    }
    /** Round the fist. */
    private static boolean fist(ServerPlayer p) {
        LivingEntity t = attacker(p, 6);
        if (t == null) return refuse(p, "invisibility.heroesevolved.nobody");
        if (!Sore.takes(t)) return refuse(p, "invisibility.heroesevolved.not_again");
        pose(p, ArmPose.FORCE_FIST, 14);
        Sore.hold(p, t);
        return true;
    }
}
