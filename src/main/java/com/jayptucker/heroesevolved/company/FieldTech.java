package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.EnumSet;

import static com.jayptucker.heroesevolved.company.CompanyGeometry.*;

/**
 * A raid's field tech sets down an Ability Dampener pylon near anyone with a power. He kneels with it for
 * {@link CompanyGeometry#PYLON_KNEEL}, the place fixed when he starts, while a ring the size of its field fills on the
 * ground round it; then it stands, and its field spins up on its own. Hit while he kneels, he stops and tries again
 * later. The pylon is the raid's ({@link RaidPylons}): taken away when the raid ends, broken by anyone's bullets or arrows,
 * and spent when it breaks.
 */
final class FieldTech extends Goal {
    static final Vector3f RING = new Vector3f(.62F, .55F, .86F);

    private final CompanyAgentEntity a;
    private BlockPos at;
    private int kneel, retry;
    private boolean struck;
    private ItemStack gun = ItemStack.EMPTY;

    FieldTech(CompanyAgentEntity agent) {
        this.a = agent;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** He was hit: kneeling, he stops. */
    void struck() { struck = true; }

    /** Where he is setting a pylon down now, or null. */
    BlockPos placing() { return kneel > 0 ? at : null; }

    @Override public boolean canUse() {
        if (retry > 0) retry--;
        if (retry > 0 || a.pylons() <= 0 || a.outCold() || !(a.level() instanceof ServerLevel level)) return false;
        Raid raid = CompanyOps.of(a) instanceof Raid r && !r.over() ? r : null;
        LivingEntity target = a.getTarget();
        if (raid == null || target == null || !target.isAlive() || !CompanyAgentEntity.gifted(target) || Dampening.dampened(target)) return false;
        if (a.distanceToSqr(target) > PYLON_REACH * PYLON_REACH || a.distanceToSqr(target) < 3 * 3) return false;
        if (com.jayptucker.heroesevolved.weapons.Stun.held(a)) return false;
        at = place(level);
        return at != null;
    }

    /** A free block beside him for the pylon (not where the target stands). */
    private BlockPos place(ServerLevel level) {
        BlockPos feet = a.blockPosition();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = feet.relative(d);
            if (free(level, p)) return p;
        }
        return null;
    }

    static boolean free(ServerLevel level, BlockPos p) {
        var state = level.getBlockState(p);
        return level.hasChunkAt(p) && (state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty())
                && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                && level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(p)).isEmpty();
    }

    @Override public boolean canContinueToUse() {
        return !struck && kneel < PYLON_KNEEL && a.isAlive() && !a.outCold() && !com.jayptucker.heroesevolved.weapons.Stun.held(a);
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void start() {
        kneel = 0;
        struck = false;
        a.getNavigation().stop();
        a.aiming(false);
        a.crouch(true);
        gun = a.getMainHandItem();
        a.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.ABILITY_DAMPENER.get()));
        a.level().playSound(null, a.getX(), a.getY(), a.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.HOSTILE, .9F, .6F);
        if (CompanyOps.of(a) instanceof Raid raid) {
            raid.call(a, "Setting the pylon!", 32);
            if (a.level() instanceof ServerLevel level)
                for (var p : level.getPlayers(p -> p.distanceToSqr(a) < 32 * 32))
                    p.sendSystemMessage(net.minecraft.network.chat.Component.literal("A field tech kneels to set a Dampener pylon: hit him and he stops. "
                            + "Standing, it quiets powers in its ring; break it by hand, with explosions, or with four bullets or arrows.")
                            .withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
        }
    }

    @Override public void tick() {
        kneel++;
        a.getNavigation().stop();
        a.getLookControl().setLookAt(Vec3.atCenterOf(at));
        if (!(a.level() instanceof ServerLevel level)) return;
        if (kneel % 2 == 0) ring(level, at, kneel / (float) PYLON_KNEEL);
        if (kneel % 10 == 0)
            level.playSound(null, at, SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, .5F, .6F + kneel / (float) PYLON_KNEEL);
        if (kneel >= PYLON_KNEEL) set(level);
    }

    /** The ring on the ground round {@code at}, drawn as far round as {@code done}: full as the pylon stands. */
    static void ring(ServerLevel level, BlockPos at, float done) {
        DustParticleOptions dust = new DustParticleOptions(RING, 1.4F);
        int points = 56, shown = Math.max(1, Math.round(points * Math.min(1, done)));
        double y = at.getY() + .15;
        for (int i = 0; i < shown; i++) {
            double angle = i * Math.PI * 2 / points;
            level.sendParticles(dust, at.getX() + .5 + Math.cos(angle) * PYLON_RADIUS, y, at.getZ() + .5 + Math.sin(angle) * PYLON_RADIUS,
                    1, 0, 0, 0, 0);
        }
    }

    private void set(ServerLevel level) {
        if (!free(level, at) || !(CompanyOps.of(a) instanceof Raid raid) || raid.over()) { retry = PYLON_RETRY; return; }
        level.setBlock(at, ModBlocks.ABILITY_DAMPENER.get().defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        if (!(level.getBlockEntity(at) instanceof AbilityDampenerBlockEntity field)) { retry = PYLON_RETRY; return; }
        field.deploy(PYLON_RADIUS, PYLON_FE);
        RaidPylons.add(level, at, raid);
        a.pylons(a.pylons() - 1);
        level.playSound(null, at, SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, .5F, 1.4F);
        raid.tell(Vec3.atCenterOf(at), 48, "A pylon stands up out of the grass, humming. Inside its ring, powers will go quiet: break it.");
    }

    @Override public void stop() {
        if (struck || kneel < PYLON_KNEEL) {
            retry = PYLON_RETRY;
            a.level().playSound(null, a.getX(), a.getY(), a.getZ(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.HOSTILE, .8F, .7F);
        }
        kneel = 0;
        struck = false;
        a.crouch(false);
        if (!gun.isEmpty()) a.setItemSlot(EquipmentSlot.MAINHAND, gun);
        gun = ItemStack.EMPTY;
    }
}
