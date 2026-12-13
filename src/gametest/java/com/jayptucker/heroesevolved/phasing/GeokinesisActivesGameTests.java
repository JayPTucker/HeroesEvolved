package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.phasing.DensityGameTests.*;

/**
 * Geokinesis's three tree actives of December 2026, in the slots of the passives that became Rank III rewards: Rockfall
 * (Boulder), Landslip (Mountain) and Burrowing Fang (Listener) do what their cards say. Pillagers, not zombies: a test
 * can run in daylight. Every foe stands within nine blocks, inside the arena's barrier walls.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GeokinesisActivesGameTests {
    private static ServerPlayer bender(GameTestHelper h, BlockPos at, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "earth-actives")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(at))); p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.PHASING_ID).unlock(ModAbilities.PHASING_ID));
        PlayerProgressionService.setLevel(p, 10);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.PHASING_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
        p.setOnGround(true);
        // A fresh player's spawn protection never ticks away for a fake one: clear it, or no blow lands.
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        return p;
    }

    private static float lost(LivingEntity t) { return t.getMaxHealth() - t.getHealth(); }

    private static double flat(Vec3 a, Vec3 b) { return a.subtract(b).horizontalDistance(); }

    // ------------------------------------------------------------------ Rockfall

    @GameTest(template = "rewind_empty", batch = "geo.actives.rockfall", timeoutTicks = 80)
    public static void rockfallLandsOnTheMarkedSpotOverCover(GameTestHelper h) {
        floor(h, Blocks.STONE);
        // Low cover between them: a stone thrown straight would hit it.
        fill(h, 3, 2, 5, 7, 2, 5, Blocks.STONE);
        var p = bender(h, new BlockPos(5, 2, 1), DensitySkills.ROCKFALL);
        var t = mob(h, EntityType.PILLAGER, new BlockPos(5, 2, 8));
        var aside = mob(h, EntityType.PILLAGER, new BlockPos(1, 2, 8));
        try {
            look(p, t);
            h.assertTrue(DensitySkills.technique(context(p, 5), "rockfall") && Rockfall.flying(p), "The boulder is heaved up and thrown");
            h.assertTrue(flat(Rockfall.landing(p), t.position()) < .75, "Its landing is fixed under the foe looked at: " + Rockfall.landing(p));
            h.assertTrue(lost(t) == 0, "Nothing is hurt while it flies");
        } catch (RuntimeException e) { done(p, t, aside); throw e; }
        h.runAfterDelay(EarthGeometry.ROCKFALL_LANDS + 3, () -> {
            try {
                h.assertTrue(!Rockfall.flying(p), "It has landed");
                h.assertTrue(lost(t) >= Rockfall.damage(5) - .01F, "It lands on the foe behind cover for 4 + half the level: " + lost(t));
                h.assertTrue(t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and slows it");
                h.assertTrue(lost(aside) == 0, "A foe four blocks off the spot is untouched");
                h.succeed();
            } finally { done(p, t, aside); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.actives.rockfall_roof")
    public static void rockfallNeedsAClearThrowAndGroundUnderfoot(GameTestHelper h) {
        floor(h, Blocks.STONE);
        // A roof over the foe: no arc can reach under it.
        fill(h, 2, 5, 6, 8, 5, 10, Blocks.STONE);
        var p = bender(h, new BlockPos(5, 2, 1), DensitySkills.ROCKFALL);
        var t = mob(h, EntityType.PILLAGER, new BlockPos(5, 2, 8));
        try {
            look(p, t);
            h.assertTrue(!Rockfall.cast(p, 5) && !Rockfall.flying(p), "No clear throw under a roof: refused, and free");
            p.setPos(p.getX(), p.getY() + 4, p.getZ());
            p.setOnGround(false);
            look(p, t);
            h.assertTrue(!Rockfall.cast(p, 5), "No ground underfoot: no boulder");
            h.succeed();
        } finally { done(p, t); }
    }

    // ------------------------------------------------------------------ Landslip

    @GameTest(template = "rewind_empty", batch = "geo.actives.landslip", timeoutTicks = 80)
    public static void landslipDrawsFoesInAndTheSecondPressHeavesThem(GameTestHelper h) {
        floor(h, Blocks.STONE);
        var p = bender(h, new BlockPos(5, 2, 1), DensitySkills.LANDSLIP);
        var middle = mob(h, EntityType.PILLAGER, new BlockPos(5, 2, 7));
        var rim = mob(h, EntityType.PILLAGER, new BlockPos(8, 2, 7));
        var outside = mob(h, EntityType.PILLAGER, new BlockPos(10, 2, 2));
        Vec3 outsideAt = outside.position();
        try {
            look(p, middle);
            h.assertTrue(DensitySkills.technique(context(p, 5), "landslip") && Landslip.active(p), "The ground under the foe starts to warn");
            h.assertTrue(flat(Landslip.centre(p), middle.position()) < .75, "The bowl is fixed under the foe looked at");
            h.assertTrue(flat(rim.position(), Landslip.centre(p)) > 2.5, "Nobody has moved during the warning");
        } catch (RuntimeException e) { done(p, middle, rim, outside); throw e; }
        h.runAfterDelay(EarthGeometry.SLIP_WARN + EarthGeometry.SLIP_PULL + 3, () -> {
            try {
                Vec3 centre = Landslip.centre(p);
                h.assertTrue(centre != null, "The bowl is still open for the heave");
                h.assertTrue(flat(rim.position(), centre) < EarthGeometry.SLIP_GATHER + .4, "The foe at the rim slid down into the middle: " + flat(rim.position(), centre));
                h.assertTrue(rim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and is slowed there");
                h.assertTrue(outside.position().distanceTo(outsideAt) < .01, "A foe off the bowl stays put");
                h.assertTrue(lost(rim) == 0 && lost(middle) == 0, "The slide itself hurts nobody");
                h.assertTrue(DensitySkills.followUp(context(p, 5), 1, "landslip"), "The second press is the free heave");
                float blow = Landslip.heaveDamage(5);
                h.assertTrue(lost(rim) >= blow - .01F && lost(middle) >= blow - .01F, "The heave hurts everyone in the bowl: " + lost(rim) + ", " + lost(middle));
                h.assertTrue(rim.getDeltaMovement().y > .5, "and throws them up");
                h.assertTrue(lost(outside) == 0, "but not the foe outside it");
                h.assertTrue(!Landslip.active(p) && !DensitySkills.followUp(context(p, 5), 1, "landslip"),
                        "With the bowl gone the key casts a new Landslip");
                h.succeed();
            } finally { done(p, middle, rim, outside); }
        });
    }

    // ------------------------------------------------------------------ Burrowing Fang

    @GameTest(template = "rewind_empty", batch = "geo.actives.fang", timeoutTicks = 80)
    public static void burrowingFangsFindFoesOnTheGroundBehindWalls(GameTestHelper h) {
        floor(h, Blocks.STONE);
        // A wall the bender cannot see through: the fangs run under it.
        fill(h, 2, 2, 5, 8, 4, 5, Blocks.STONE);
        var p = bender(h, new BlockPos(5, 2, 2), DensitySkills.BURROWING_FANG);
        h.assertTrue(!BurrowingFang.cast(p, 5) && BurrowingFang.running(p) == 0, "Nobody to feel: refused, and free");
        var behind = mob(h, EntityType.PILLAGER, new BlockPos(5, 2, 8));
        var beside = mob(h, EntityType.PILLAGER, new BlockPos(9, 2, 2));
        Pillager flying = mob(h, EntityType.PILLAGER, new BlockPos(2, 3, 3));
        flying.setNoGravity(true);
        flying.setOnGround(false);
        try {
            var prey = BurrowingFang.prey(p);
            h.assertTrue(prey.contains(behind) && prey.contains(beside), "Both foes on the ground are felt, the one behind the wall too");
            h.assertTrue(!prey.contains(flying), "A foe off the ground has no footsteps to feel");
            h.assertTrue(DensitySkills.technique(context(p, 5), "burrowing_fang") && BurrowingFang.running(p) == 2, "Two fangs set off");
        } catch (RuntimeException e) { done(p, behind, beside, flying); throw e; }
        h.runAfterDelay(30, () -> {
            try {
                float blow = BurrowingFang.damage(5);
                h.assertTrue(lost(behind) >= blow - .01F, "The fang under the wall bursts up under its foe: " + lost(behind));
                h.assertTrue(lost(beside) >= blow - .01F, "and the other under its own: " + lost(beside));
                h.assertTrue(lost(flying) == 0, "The foe in the air is untouched");
                h.succeed();
            } finally { done(p, behind, beside, flying); }
        });
    }
}
