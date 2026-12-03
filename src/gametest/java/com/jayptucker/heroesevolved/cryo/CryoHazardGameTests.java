package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.mixin.CreeperSwellAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Cold against what burns and what flies (Trello, November 2026): creepers' fuses and primed TNT go out, undead in
 * daylight still freeze, leather doesn't shield a mob, and arrows freeze in Ice Blast's stream.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CryoHazardGameTests {
    private CryoHazardGameTests() {}

    private static <T extends net.minecraft.world.entity.Mob> T mob(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.setPos(at);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "rewind_empty", batch = "cryo.hazard_fuse", timeoutTicks = 60)
    public static void coldPutsOutACreepersFuse(GameTestHelper h) {
        ServerPlayer caster = CryoReworkGameTests.player(h, 3, true);
        Creeper creeper = mob(h, EntityType.CREEPER, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 7))));
        CreeperSwellAccess fuse = (CreeperSwellAccess) creeper;
        creeper.ignite();
        fuse.heroesEvolved$setSwell(fuse.heroesEvolved$maxSwell() - 4);
        try {
            CryoService.chill(creeper, 28, caster);
            h.assertTrue(!creeper.isIgnited(), "Cold puts out a lit fuse");
            h.assertTrue(fuse.heroesEvolved$swell() == 0, "One pulse of cold runs a nearly-done fuse back: " + fuse.heroesEvolved$swell());
        } catch (RuntimeException e) {
            CryoReworkGameTests.clean(caster);
            throw e;
        }
        h.runAfterDelay(4, () -> {
            try {
                // Lit again while still chilled: the cold keeps it from catching.
                creeper.ignite();
            } catch (RuntimeException e) {
                CryoReworkGameTests.clean(caster);
                throw e;
            }
        });
        h.runAfterDelay(40, () -> {
            try {
                h.assertTrue(creeper.isAlive(), "A chilled creeper never goes off");
                h.assertTrue(fuse.heroesEvolved$swell() < fuse.heroesEvolved$maxSwell() / 2,
                        "Its fuse stays out while the cold lasts: " + fuse.heroesEvolved$swell());
                h.succeed();
            } finally {
                CryoReworkGameTests.clean(caster);
                creeper.discard();
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.hazard_tnt", timeoutTicks = 80)
    public static void iceBlastDousesPrimedTnt(GameTestHelper h) {
        ServerPlayer caster = CryoReworkGameTests.player(h, 3, true);
        Vec3 spot = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 9)));
        PrimedTnt tnt = new PrimedTnt(h.getLevel(), spot.x, spot.y, spot.z, null);
        tnt.setNoGravity(true);
        tnt.setFuse(60);
        h.getLevel().addFreshEntity(tnt);
        CryoReworkGameTests.aim(caster, spot.add(0, .5, 0));
        try {
            h.assertTrue(CryoBlastService.start(caster, 1), "Ice Blast starts");
        } catch (RuntimeException e) {
            CryoReworkGameTests.clean(caster);
            throw e;
        }
        h.runAfterDelay(10, () -> {
            try {
                h.assertTrue(!tnt.isAlive(), "The stream puts the fuse out before it burns down");
                var dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(spot, spot).inflate(2),
                        item -> item.getItem().is(Items.TNT));
                h.assertTrue(!dropped.isEmpty(), "The doused TNT drops whole where it was");
                h.succeed();
            } finally {
                CryoReworkGameTests.clean(caster);
            }
        });
    }

    /** The sun lit undead every tick, and fire wiped the cold every tick, so a skeleton in daylight never froze. */
    @GameTest(template = "rewind_empty", batch = "cryo.hazard_sun", timeoutTicks = 80)
    public static void undeadInDaylightStillFreeze(GameTestHelper h) {
        ServerPlayer caster = CryoReworkGameTests.player(h, 3, true);
        Zombie zombie = mob(h, EntityType.ZOMBIE, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 7))));
        int[] age = {0};
        h.onEachTick(() -> {
            if (CryoService.isFrozen(zombie)) return;
            // What the sun does (sets it alight every tick: a frozen mob doesn't tick, so the sun stops with it) and
            // what Ice Blast adds (a pulse every four ticks).
            zombie.igniteForSeconds(8);
            if (age[0]++ % 4 == 0) CryoService.chill(zombie, 28, caster);
        });
        h.runAfterDelay(60, () -> {
            try {
                h.assertTrue(CryoService.isFrozen(zombie), "A burning zombie still freezes under a steady blast");
                h.succeed();
            } finally {
                CryoReworkGameTests.clean(caster);
                zombie.discard();
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.hazard_leather")
    public static void leatherDoesNotShieldAMob(GameTestHelper h) {
        ServerPlayer caster = CryoReworkGameTests.player(h, 3, true);
        Zombie zombie = mob(h, EntityType.ZOMBIE, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 7))));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        try {
            CryoService.chill(zombie, 200, caster);
            h.assertTrue(CryoService.isFrozen(zombie), "A leather helmet doesn't make a mob immune to a Cryokinetic");
            h.succeed();
        } finally {
            CryoReworkGameTests.clean(caster);
            zombie.discard();
        }
    }

    @GameTest(template = "rewind_empty", batch = "cryo.hazard_arrow", timeoutTicks = 60)
    public static void arrowsFreezeInTheStream(GameTestHelper h) {
        ServerPlayer caster = CryoReworkGameTests.player(h, 3, true);
        var level = h.getLevel();
        Vec3 target = caster.getEyePosition().add(0, 0, 8);
        CryoReworkGameTests.aim(caster, target);
        var skeleton = mob(h, EntityType.SKELETON, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(9, 2, 7))));
        // Fired across the stream, from the side, at the caster's head height.
        Arrow arrow = new Arrow(level, target.x + 4, target.y - 1.6 + caster.getEyeHeight(), target.z - 3,
                new ItemStack(Items.ARROW), null);
        arrow.setOwner(skeleton);
        arrow.setNoGravity(true);
        arrow.setPos(caster.getEyePosition().add(4, 0, 4));
        arrow.setDeltaMovement(-1.6, 0, 0);
        level.addFreshEntity(arrow);
        try {
            h.assertTrue(CryoBlastService.start(caster, 1), "Ice Blast starts");
        } catch (RuntimeException e) {
            CryoReworkGameTests.clean(caster);
            throw e;
        }
        h.runAfterDelay(8, () -> {
            try {
                h.assertTrue(arrow.getDeltaMovement().horizontalDistance() < .1,
                        "An enemy's arrow crossing the stream stops dead: " + arrow.getDeltaMovement());
                h.assertTrue(arrow.getBaseDamage() == 0, "A frozen arrow can't hurt anyone it falls on");
                h.succeed();
            } finally {
                CryoReworkGameTests.clean(caster);
                skeleton.discard();
                arrow.discard();
            }
        });
    }
}
