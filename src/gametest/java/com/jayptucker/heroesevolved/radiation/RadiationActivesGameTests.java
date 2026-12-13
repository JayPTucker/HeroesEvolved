package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Induced Radioactivity's three actives of December 2026: Blowback, Fuel Rod and Quarantine do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RadiationActivesGameTests {
    /** A radioactive player standing on the arena floor at {@code (x, z)}, facing +z, with these nodes bought. */
    private static ServerPlayer player(GameTestHelper h, int x, int z, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "radiation-actives")) {
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public void teleportTo(double x, double y, double z) {
                super.teleportTo(x, y, z); absMoveTo(x, y, z, getYRot(), getXRot());
            }
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
        };
        // Core changes are synced to the player: give the fake connection a channel to write to.
        try {
            Connection connection = p.connection.getConnection();
            var channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 2, z))));
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        // A fresh player's three seconds of spawn protection never tick away for a fake one: clear them, or no blow lands.
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.RADIATION_ID).unlock(ModAbilities.RADIATION_ID));
        PlayerProgressionService.setLevel(p, 5); p.setOnGround(true);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.RADIATION_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T mob = type.create(h.getLevel());
        mob.setPos(at); mob.setNoAi(true); mob.setNoGravity(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static AbilityUseContext context(ServerPlayer p, int tier) { return new AbilityUseContext(p, ModAbilities.RADIATION_ID, tier, false); }

    private static void done(ServerPlayer p, Entity... others) {
        RadiationService.stopAll(p);
        for (Entity e : others) if (e != null) e.discard();
    }

    private static boolean sick(LivingEntity e) { return e.hasEffect(ModItems.RADIATION_SICKNESS); }

    @GameTest(template = "rewind_empty", batch = "radiation.actives.blowback")
    public static void blowbackBurnsAndThrowsWhatIsInFrontAndHurlsYouTheOtherWay(GameTestHelper h) {
        var p = player(h, 6, 2, "radiation_0_1", "radiation_blowback");
        var front = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 3));
        var behind = mob(h, EntityType.PILLAGER, p.position().add(0, 0, -2));
        try {
            // The control: a blow from this player does land on the one behind.
            behind.hurt(p.damageSources().indirectMagic(p, p), 1);
            h.assertTrue(behind.getHealth() < behind.getMaxHealth(), "A blow from this player lands (the control)");
            behind.setHealth(behind.getMaxHealth()); behind.invulnerableTime = 0;
            var node = SkillCatalog.find("radiation", "radiation_blowback").orElseThrow();
            h.assertTrue(node.action().canUse(context(p, 3)), "Blowback can be cast through the skill pipeline");
            h.assertTrue(RadiationSkills.technique(context(p, 3), "blowback"), "Blowback fires");
            h.assertTrue(Math.abs(front.getMaxHealth() - front.getHealth() - 5) < .1F,
                    "The one in front takes 2 + level: " + (front.getMaxHealth() - front.getHealth()));
            h.assertTrue(front.isOnFire(), "and catches fire");
            h.assertTrue(front.getDeltaMovement().z > .5, "and is thrown along the aim: " + front.getDeltaMovement());
            h.assertTrue(behind.getHealth() == behind.getMaxHealth(), "Nothing behind you is touched");
            Vec3 push = p.getDeltaMovement();
            h.assertTrue(push.z < -1 && push.y >= .4, "You are hurled back the other way: " + push);
            h.assertTrue(Blowback.cushioned(p), "and the fall will not hurt you");
            h.assertTrue(RadiationService.mass(p) == Blowback.CORE, "The heat builds Core: " + RadiationService.mass(p));
            // Aimed at the ground, it throws you up.
            p.setXRot(90);
            h.assertTrue(RadiationSkills.technique(context(p, 3), "blowback"), "It fires again aimed down");
            push = p.getDeltaMovement();
            h.assertTrue(push.y > 1 && Math.abs(push.x) + Math.abs(push.z) < .1, "Aimed down, it throws you straight up: " + push);
            h.succeed();
        } finally { done(p, front, behind); }
    }

    @GameTest(template = "rewind_empty", batch = "radiation.actives.fuel_rod", timeoutTicks = 100)
    public static void fuelRodSticksRadiatesAndBringsItsCoreHome(GameTestHelper h) {
        var p = player(h, 6, 1, "radiation_reactor_core", "radiation_fuel_rod");
        var foe = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 6));
        var near = mob(h, EntityType.COW, p.position().add(2, 0, 6));
        var far = mob(h, EntityType.COW, p.position().add(-4, 0, 1));
        var node = SkillCatalog.find("radiation", "radiation_fuel_rod").orElseThrow();
        float[] before = new float[1];
        try {
            RadiationService.addMass(p, 30);
            h.assertTrue(!node.action().followUp(context(p, 4)), "With no rod out, the key casts as usual");
            h.assertTrue(node.action().canUse(context(p, 4)) && RadiationSkills.technique(context(p, 4), "fuel_rod"), "The rod is thrown");
            h.assertTrue(RadiationService.mass(p) == 15 && FuelRod.carried(p) == 15, "It carries 15 Core out of you: " + RadiationService.mass(p));
            h.assertTrue(FuelRod.stuck(p) == foe && !FuelRod.landed(p), "It flies at the first foe on the line");
            h.assertTrue(!node.action().canUse(context(p, 4)), "One rod at a time");
        } catch (RuntimeException e) { done(p, foe, near, far); throw e; }
        h.runAfterDelay(RadiationGeometry.ROD_MAX_FLIGHT + 4, () -> {
            try {
                h.assertTrue(FuelRod.landed(p), "It has landed");
                h.assertTrue(foe.getMaxHealth() - foe.getHealth() >= 6 - .1F, "It sticks in for 2 + level: " + (foe.getMaxHealth() - foe.getHealth()));
                h.assertTrue(sick(foe) && sick(near), "It radiates the one it is in and those beside it");
                h.assertTrue(!sick(far), "but not what is out of its reach");
                before[0] = foe.getHealth();
                h.assertTrue(node.action().followUp(context(p, 4)), "A second press calls it home");
                h.assertTrue(before[0] - foe.getHealth() >= 3 - .1F, "It tears free for 1 + half the level: " + (before[0] - foe.getHealth()));
                h.assertTrue(FuelRod.stuck(p) == null && RadiationService.mass(p) == 15, "It is on its way; the Core is not back yet");
            } catch (RuntimeException e) { done(p, foe, near, far); throw e; }
        });
        h.runAfterDelay(RadiationGeometry.ROD_MAX_FLIGHT + 4 + RadiationGeometry.ROD_HOME + 3, () -> {
            try {
                h.assertTrue(!FuelRod.out(p), "It is home");
                h.assertTrue(RadiationService.mass(p) == 30, "and gives back the Core it carried: " + RadiationService.mass(p));
                h.assertTrue(!node.action().followUp(context(p, 4)), "Nothing waits for a press now");
                h.succeed();
            } finally { done(p, foe, near, far); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "radiation.actives.quarantine", timeoutTicks = 100)
    public static void quarantineFencesFoesInAndOutAfterItsWarning(GameTestHelper h) {
        var p = player(h, 6, 1, "radiation_2_1", "radiation_quarantine");
        p.setXRot(20);
        Vec3[] centre = new Vec3[1];
        Mob[] foes = new Mob[2];
        float[] health = new float[2];
        try {
            h.assertTrue(RadiationSkills.technique(context(p, 4), "quarantine"), "Quarantine marks the ground you point at");
            centre[0] = Quarantine.center(p);
            h.assertTrue(centre[0] != null && centre[0].distanceTo(p.position()) < RadiationGeometry.QUARANTINE_RANGE, "within reach: " + centre[0]);
            h.assertTrue(!Quarantine.closed(p), "At first it is only a warning");
            foes[0] = mob(h, EntityType.PILLAGER, centre[0].add(1.5, 0, 0));
            foes[1] = mob(h, EntityType.PILLAGER, centre[0].add(-5.2, 0, 0));
        } catch (RuntimeException e) { done(p, foes); throw e; }
        h.runAfterDelay(RadiationGeometry.QUARANTINE_WINDUP + 3, () -> {
            try {
                h.assertTrue(Quarantine.closed(p), "The fence closes when the warning fills");
                h.assertTrue(RadiationService.inOwnZone(p, centre[0]), "and the ground inside is contaminated");
                health[0] = foes[0].getHealth(); health[1] = foes[1].getHealth();
                // Each tries to cross: the one inside walks out, the one outside walks in.
                Vec3 out = centre[0].add(RadiationGeometry.QUARANTINE_RADIUS + .6, 0, 0), in = centre[0].add(-2, 0, 0);
                foes[0].teleportTo(out.x, out.y, out.z);
                foes[1].teleportTo(in.x, in.y, in.z);
            } catch (RuntimeException e) { done(p, foes); throw e; }
        });
        h.runAfterDelay(RadiationGeometry.QUARANTINE_WINDUP + 5, () -> {
            try {
                double r = RadiationGeometry.QUARANTINE_RADIUS;
                double inside = foes[0].position().subtract(centre[0]).horizontalDistance(), outside = foes[1].position().subtract(centre[0]).horizontalDistance();
                h.assertTrue(inside < r, "The one inside is put back in: " + inside);
                h.assertTrue(outside > r, "The one outside is put back out: " + outside);
                for (int i = 0; i < 2; i++)
                    h.assertTrue(health[i] - foes[i].getHealth() >= 4 - .1F, "Crossing burns for 2 + half the level: " + (health[i] - foes[i].getHealth()));
                h.succeed();
            } finally { done(p, foes); }
        });
    }
}
