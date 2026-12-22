package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;
import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;

/**
 * Burning Glass: a beam gathered through a lens in front of the hand. A press is a short cut; held, it stays, widens and
 * heats what it lies on, and goes wherever a prism or an Aurora's field sends it. It heats and cuts; it never lights a
 * fire.
 */
public final class BurningGlass {
    /** Stamina and Daylight a second while it is held. */
    public static final double DRAIN = 4, LIGHT = 6;

    private BurningGlass() {}

    static boolean press(ServerPlayer p, Press how, double power) {
        boolean scythe = has(p, "scythe");
        switch (how) {
            case SPRINT -> sweep(p, power, 1);
            case SNEAK -> { Casts.stop(p, Held.class); Casts.start(new Held(p, power, true)); }
            case DODGE -> sweep(p, power * 1.15, -1);
            default -> {
                if (scythe && how == Press.TAP) { Casts.start(new Reap(p, power)); return true; }
                Casts.stop(p, Held.class); Casts.start(new Held(p, power, false));
            }
        }
        return true;
    }

    /** The beam while the key is down; let go early it was a cut. */
    static final class Held extends Casts.Cast {
        private final double power;
        private final boolean far, cutting;
        private final Map<UUID, Integer> heated = new HashMap<>();
        /** A held beam weighs on the hand: you walk slower behind it, until Burning Sky. */
        private static final net.minecraft.resources.ResourceLocation STEADY = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", "sunborn_beam");
        private boolean on;
        private BlockPos working;
        private int work;
        Held(ServerPlayer p, double power, boolean far) {
            super(p, NewPowers.SUNBORN);
            this.power = power; this.far = far; cutting = has(p, "cutting_focus");
            pose(p, ArmPose.SUN_BEAM, 14);
            sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .5F, 1.9F);
        }
        @Override protected boolean tick() {
            if (age < GLASS_FORMS) return true;
            boolean held = Press.held(p, Move.GLASS.key);
            if (!on) {
                on = true;
                var speed = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                if (speed != null && !has(p, "burning_sky")) speed.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(STEADY, -.35,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                flag(p, BEAM, true); flag(p, FOCUS_BEAM, cutting || far); flag(p, WIDE, Daylight.DAYLIGHT.surging(p));
                pose(p, ArmPose.SUN_BEAM, 1200);
            }
            // Let go in the first moments it is a cut: it burns out its beat and closes.
            if (!held && age >= GLASS_FORMS + CUT_TICKS || age > 1200) return false;
            if (held && age > Press.HOLD && age % 5 == 0) {
                if (!OverexertionService.drain(p, DRAIN / 4) || Daylight.DAYLIGHT.pay(p, LIGHT / 4) < .6) return false;
            }
            int since = age - GLASS_FORMS;
            double width = (cutting || far ? .14 : beam(since)) * Daylight.DAYLIGHT.width(p);
            if (Casts.running(p, Prisms.Set.class) instanceof Prisms.Set s && s.kind == Prisms.Kind.HELD) width *= 1.3;
            Vec3 eye = p.getEyePosition(), way = p.getLookAngle();
            List<Light.Ray> rays = Light.beam(p, eye.add(way.scale(.4)), way, far ? GLASS_RANGE * 1.8 : GLASS_RANGE, width, has(p, "clear_through"));
            if (rays.size() > 1) {
                if (!rays.get(1).seam()) Techniques.find(p, NewPowers.SUNBORN, "burning_mirror");
                if (age % 3 == 0) for (int i = 1; i < rays.size(); i++) show(p, Piece.SUN_RAY, rays.get(i).from(), rays.get(i).to(), width * 2, null, i);
            }
            if (since % 4 == 0) for (int i = 0; i < rays.size(); i++) for (LivingEntity foe : rays.get(i).foes()) {
                if (i > 0 && !heated.containsKey(foe.getUUID())) Light.bentHit(p);
                burn(foe, rays.get(i).share(), way);
            }
            Light.Ray last = rays.getFirst();
            if (rays.size() == 1 && last.block() != null && last.block().getType() == HitResult.Type.BLOCK) {
                work(last.block().getBlockPos());
                if (has(p, "focal_point")) Sunspot.widen(p, last.to());
            }
            if (since % 4 == 0) for (Light.Ray r : rays) cook(r);
            if (has(p, "clear_through") && since % 6 == 0) melt(rays.getFirst());
            // Pointed down as you fall it holds you up.
            if (!p.onGround() && way.y < -.6 && Soaring.ride(p) == null && last.from().distanceTo(last.to()) < 12) {
                Vec3 v = p.getKnownMovement();
                Casts.launch(p, new Vec3(v.x * .96, Math.min(.22, Math.max(v.y, -.5) + .16), v.z * .96));
            }
            if (since % 12 == 0) sound(p, last.to(), SoundEvents.BEACON_AMBIENT, .9F, 1.9F);
            if (since % 10 == 0 && !last.foes().isEmpty()) sound(p, last.to(), SoundEvents.LAVA_EXTINGUISH, .3F, 1.8F);
            return true;
        }

        private void burn(LivingEntity foe, double k, Vec3 way) {
            int held = heated.merge(foe.getUUID(), 1, Integer::sum);
            // Heat Haze: the longer it is held on one of them, the more it takes.
            double haze = has(p, "heat_haze") ? 1 + Math.min(1, held * .06) : 1;
            Casts.hurt(p, foe, damage(p, com.jayptucker.heroesevolved.shade.Dusk.dims(foe) * (cutting ? 1.35 : far ? .9 : 1) * power * k * haze * (SunbornNodes.marked(p, foe) ? 1.25 : 1)));
            com.jayptucker.heroesevolved.entropy.Places.lit(p, foe);
            SunbornNodes.mark(p, foe);
            if (held % 3 == 1) Light.strike(p, Casts.centre(foe).subtract(way.scale(foe.getBbWidth() * .5)), way.scale(-1), has(p, "heat_haze") ? .6 + Math.min(.8, held * .05) : .6, foe);
            if (has(p, "halo_rounds") && held % 6 == 0) SunbornNodes.halo(p, foe);
            // Steady heat thaws: it warms whoever is frozen.
            if (far) foe.setTicksFrozen(0);
        }

        /** Held on one block long enough: sand fuses, snow and ice go, and Cutting Focus goes through. */
        private void work(BlockPos at) {
            if (!at.equals(working)) { working = at.immutable(); work = 0; }
            work++;
            BlockState state = level.getBlockState(at);
            if (state.is(BlockTags.SAND) && work == 24 && !state.is(Blocks.SUSPICIOUS_SAND)) {
                Techniques.find(p, NewPowers.SUNBORN, "glassmaker");
                if (WorldMutationPolicy.place(p, level, at, Blocks.GLASS.defaultBlockState())) { fused(at); work = 0; }
            } else if (cold(state) && work >= 6) { thaw(p, at, state); work = 0; }
            else if (cutting) {
                float hard = state.getDestroySpeed(level, at);
                if (hard < 0 || hard > 50 || state.is(net.neoforged.neoforge.common.Tags.Blocks.ORES) || level.getBlockEntity(at) != null || state.is(BlockTags.WITHER_IMMUNE)) return;
                if (work % 4 == 1) level.destroyBlockProgress(-p.getId() - 1000, at, Math.min(9, (int) (work / (4 + hard * 6) * 10)));
                if (work < 4 + hard * 6) return;
                level.destroyBlockProgress(-p.getId() - 1000, at, -1);
                if (WorldMutationPolicy.canEdit(p, level, at)) { level.destroyBlock(at, true, p); fused(at); }
                work = 0;
            }
        }
        private void fused(BlockPos at) { Light.strike(p, Vec3.atCenterOf(at), p.getLookAngle().scale(-1), 1, null); sound(p, Vec3.atCenterOf(at), SoundEvents.LAVA_EXTINGUISH, .6F, 1.5F); }
        private void melt(Light.Ray ray) {
            Vec3 way = ray.to().subtract(ray.from());
            for (double d = 0; d < way.length(); d += .8) {
                BlockPos at = BlockPos.containing(ray.from().add(way.normalize().scale(d)));
                if (cold(level.getBlockState(at))) thaw(p, at, level.getBlockState(at));
            }
        }

        /** Sun Cooking: raw food lying in the beam. */
        private void cook(Light.Ray ray) {
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(ray.to(), ray.to()).inflate(1.2))) {
                var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(item.getItem()), level);
                if (recipe.isEmpty()) continue;
                int heat = item.getPersistentData().getInt("heroesevolved_sun_heat") + 1;
                item.getPersistentData().putInt("heroesevolved_sun_heat", heat);
                if (heat < 6) continue;
                Techniques.find(p, NewPowers.SUNBORN, "sun_cooking");
                ItemStack done = recipe.get().value().assemble(new SingleRecipeInput(item.getItem()), level.registryAccess());
                done.setCount(item.getItem().getCount());
                item.setItem(done);
                item.getPersistentData().remove("heroesevolved_sun_heat");
                Light.strike(p, item.position(), new Vec3(0, 1, 0), .5, null);
                sound(p, item.position(), SoundEvents.CAMPFIRE_CRACKLE, 1, 1.4F);
            }
        }
        @Override protected void end() {
            if (!on) return;
            flag(p, BEAM, false); flag(p, WIDE, false); flag(p, FOCUS_BEAM, false);
            var speed = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(STEADY);
            ArmPosePayload.clear(p);
            if (working != null) level.destroyBlockProgress(-p.getId() - 1000, working, -1);
        }
    }

    static boolean cold(BlockState state) { return state.is(BlockTags.SNOW) || state.is(Blocks.SNOW) || state.is(BlockTags.ICE) && !state.is(Blocks.BLUE_ICE); }

    static void thaw(ServerPlayer p, BlockPos at, BlockState state) {
        if (!WorldMutationPolicy.canEdit(p, p.serverLevel(), at)) return;
        boolean ice = state.is(BlockTags.ICE) && !p.level().dimensionType().ultraWarm();
        p.serverLevel().setBlock(at, ice ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        sound(p, Vec3.atCenterOf(at), SoundEvents.FIRE_EXTINGUISH, .3F, 1.7F);
    }

    /** One sweep of the beam across the front: {@code turn} 1 left to right, -1 back. */
    static void sweep(ServerPlayer p, double strength, int turn) {
        pose(p, turn > 0 ? ArmPose.SUN_SWEEP : ArmPose.SUN_SLASH, 14);
        Vec3 aim = StyleHits.level(p), from = p.position().add(0, 1.2, 0);
        double reach = turn > 0 ? 11 : 7;
        show(p, Piece.SUN_SWEEP, from, from.add(aim.scale(reach)), reach, p, turn);
        sound(p, from, SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.6F);
        Casts.start(new Casts.Cast(p, NewPowers.SUNBORN) {
            private final java.util.Set<UUID> cut = new java.util.HashSet<>();
            @Override protected boolean tick() {
                // The blade of light crosses the front in seven ticks, and each foe is cut as it passes them.
                double at = -1.1 + 2.2 * Math.clamp((age - 1) / 7.0, 0, 1);
                for (LivingEntity foe : StyleHits.foes(p, from, reach + .5)) {
                    if (cut.contains(foe.getUUID())) continue;
                    Vec3 to = Casts.centre(foe).subtract(from).multiply(1, 0, 1);
                    double side = Math.atan2(to.dot(StyleHits.right(aim)), to.dot(aim)) * turn;
                    if (Math.abs(side) > 1.15 || side > at + .15 || !StyleHits.exposed(p, from, Casts.centre(foe))) continue;
                    cut.add(foe.getUUID());
                    Casts.hurt(p, foe, damage(p, 4.5 * strength * com.jayptucker.heroesevolved.shade.Dusk.dims(foe)));
                    com.jayptucker.heroesevolved.entropy.Places.lit(p, foe);
                    Casts.move(foe, to.normalize().scale(.3).add(0, .1, 0));
                    Light.strike(p, Casts.centre(foe), to.normalize().scale(-1), 1, foe);
                }
                return age < 9;
            }
        });
    }

    /** Scythe: the beam is a blade, swung for as long as the key is down, one way and then the other. */
    static final class Reap extends Casts.Cast {
        private final double power;
        private int swings;
        Reap(ServerPlayer p, double power) { super(p, NewPowers.SUNBORN); this.power = power; }
        @Override protected boolean tick() {
            if (age != 1 && age % 10 != 0) return true;
            if (swings > 0 && (!Press.held(p, Move.GLASS.key) || !OverexertionService.drain(p, 2) || Daylight.DAYLIGHT.pay(p, 2.5) < .6)) return false;
            sweep(p, power * 1.25, swings++ % 2 == 0 ? 1 : -1);
            return swings < 40;
        }
    }
}
