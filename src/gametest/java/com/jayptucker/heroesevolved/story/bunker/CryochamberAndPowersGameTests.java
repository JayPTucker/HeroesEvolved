package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.invisibility.InvisibilityService;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.phasing.DensityService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CryochamberAndPowersGameTests {
    private static ServerPlayer player(GameTestHelper h, ResourceLocation power, int level) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "bunker-test")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
            // FakePlayers ignore connection teleports; move them directly, as the speed tests do.
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)))); p.setYRot(0); p.setXRot(0);
        if (power != null) p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setLevel(p, level);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    private static LivingEntity target(GameTestHelper h, ServerPlayer p, double distance) {
        var target = EntityType.PILLAGER.create(h.getLevel());
        target.setNoAi(true); target.setPersistenceRequired();
        target.moveTo(p.getX(), p.getY(), p.getZ() + distance, 180, 0);
        h.getLevel().addFreshEntity(target);
        return target;
    }

    private static BlockPos pod(GameTestHelper h, BlockPos relative, boolean open) {
        BlockPos base = h.absolutePos(relative);
        var state = ModBlocks.CRYOCHAMBER.get().defaultBlockState().setValue(CryoChamberBlock.FACING, Direction.SOUTH).setValue(CryoChamberBlock.OPEN, open);
        h.getLevel().setBlock(base, state, 2);
        h.getLevel().setBlock(base.above(), state.setValue(CryoChamberBlock.HALF, DoubleBlockHalf.UPPER), 2);
        return base;
    }

    @GameTest(template = "rewind_empty", batch = "cryochamber")
    public static void cryochamberSealsHealsProtectsAndSetsRespawn(GameTestHelper h) {
        ServerPlayer p = player(h, null, 1);
        BlockPos base = pod(h, new BlockPos(3, 2, 3), true);
        try {
            h.assertTrue(CryoChamberService.use(p, base), "Using an open pod steps inside");
            h.assertTrue(CryoChamberService.isInside(p) && !h.getLevel().getBlockState(base).getValue(CryoChamberBlock.OPEN),
                    "The pod seals around its sleeper");
            h.assertTrue(base.equals(p.getRespawnPosition()), "A pod becomes the sleeper's respawn point");
            var respawn = ModBlocks.CRYOCHAMBER.get().getRespawnPosition(h.getLevel().getBlockState(base), EntityType.PLAYER, h.getLevel(), base, 0);
            h.assertTrue(respawn.isPresent(), "A pod offers a place to respawn");
            float health = p.getHealth();
            p.hurt(p.damageSources().generic(), 5);
            h.assertTrue(p.getHealth() == health, "Stasis blocks ordinary damage");
            h.assertTrue(CryoChamberService.exit(p) && !CryoChamberService.isInside(p)
                    && h.getLevel().getBlockState(base).getValue(CryoChamberBlock.OPEN), "Stepping out opens the pod");
            h.succeed();
        } finally { CryoChamberService.release(p); }
    }

    @GameTest(template = "rewind_empty", batch = "invisibility")
    public static void fadeHidesFromMobsAndABlowFindsSomeOfIt(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.INVISIBILITY_ID, 5);
        var zombie = EntityType.ZOMBIE.create(h.getLevel());
        zombie.setNoAi(true); zombie.moveTo(p.getX(), p.getY(), p.getZ() + 6, 0, 0);
        h.getLevel().addFreshEntity(zombie);
        try {
            h.assertTrue(InvisibilityService.toggleFade(p) && InvisibilityService.isUnseen(p), "Fade makes you unseen");
            zombie.setTarget(p);
            h.assertTrue(zombie.getTarget() == null, "A mob six blocks away cannot pick out an unseen player");
            p.hurt(p.damageSources().generic(), 1);
            h.assertTrue(InvisibilityService.isFaded(p) && InvisibilityService.exposure(p) > 0, "A blow finds a bit of you, and doesn't end the fade");
            h.assertTrue(InvisibilityService.toggleFade(p) && !InvisibilityService.isFaded(p), "Pressing again reappears");
            h.succeed();
        } finally { InvisibilityService.forget(p); zombie.discard(); }
    }

    @GameTest(template = "rewind_empty", batch = "mimicry")
    public static void mimicRemembersAPowerAndEchoesIt(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.MIMICRY_ID, 3);
        LivingEntity victim = target(h, p, 5);
        try {
            h.assertTrue(MimicryService.remember(p, ModAbilities.PYROKINESIS_ID, 3), "A power can be remembered");
            h.assertTrue(!MimicryService.remember(p, ModAbilities.MIMICRY_ID, 3), "Mimicry cannot copy itself");
            var echo = com.jayptucker.heroesevolved.ability.types.MimicryAbility.echoes().get(AbilitySlot.PRIMARY);
            var context = new AbilityUseContext(p, ModAbilities.MIMICRY_ID, 3, false);
            float health = victim.getHealth();
            h.assertTrue(echo.canUse(context) && echo.activate(context) == AbilityActivationResult.SUCCESS, "Echo I charges the borrowed Cinder Spear");
            echo.release(context);
            h.assertTrue(MimicryService.memory(p).powers().size() == 1, "Memories are kept");
            // The spear is in the air for a moment.
            h.runAfterDelay(6, () -> {
                try { h.assertTrue(victim.getHealth() < health, "The borrowed fire actually burns"); h.succeed(); }
                finally { victim.discard(); MimicryService.forget(p); com.jayptucker.heroesevolved.pyro.PyroService.forget(p); }
            });
        } catch (RuntimeException | AssertionError e) { victim.discard(); MimicryService.forget(p); com.jayptucker.heroesevolved.pyro.PyroService.forget(p); throw e; }
    }

    /** Every technique in every tree can be cast without error, with an enemy and a friend nearby. */
    @GameTest(template = "rewind_empty", batch = "techniques", timeoutTicks = 400)
    public static void everyTechniqueActivatesSafely(GameTestHelper h) {
        int tried = 0;
        for (var power : AbilityRegistry.ABILITIES.keySet()) {
            // Physical kits use dedicated target/state/resource fixtures, including real learned actions.
            if (power.equals(ModAbilities.FLIGHT_ID) || power.equals(ModAbilities.MATTER_ASSEMBLY_ID)) continue;
            // The new world's powers cast their own skills; NewPowerSweepGameTests fires every one of them.
            if (com.jayptucker.heroesevolved.newpower.NewPowers.is(power)) continue;
            for (var node : SkillCatalog.nodes(power.getPath())) {
                // Signature abilities run for seconds over a wide area; SignatureAbilityGameTests covers them with cleanup.
                if (!node.active() || node.mechanic().isEmpty() || node.signature()) continue;
                ServerPlayer p = player(h, power, 5);
                LivingEntity victim = target(h, p, 5);
                try {
                    ExpansionSkills.activate(new AbilityUseContext(p, power, 5, false), node.mechanic());
                    tried++;
                } catch (RuntimeException error) {
                    throw new AssertionError("Technique " + node.id() + " failed: " + error, error);
                } finally {
                    victim.discard();
                    ExpansionSkills.forget(p);
                    // Perception lasts while it is paid for: left up, it slows the shots of whichever test sits beside this one.
                    com.jayptucker.heroesevolved.expansion.AdvancedTechniques.endPerception(p);
                    InvisibilityService.forget(p);
                    DensityService.forget(p);
                    com.jayptucker.heroesevolved.pyro.PyroService.forget(p);
                }
            }
        }
        // A floor and not the number itself, which moves with every tree that is redone: this only catches a loop that skips them all.
        // A power made again on the 2.0 kit casts its own skills too, and has tests of its own, so fewer come through here each time.
        h.assertTrue(tried > 30, "Expected most of the other fifteen powers' techniques, tried " + tried);
        h.succeed();
    }
}
