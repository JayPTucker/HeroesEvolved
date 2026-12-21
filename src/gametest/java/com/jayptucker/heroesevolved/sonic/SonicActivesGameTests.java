package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Sonic Resonance's three actives of December 2026: Supersonic, Slapback and Counterpoint do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SonicActivesGameTests {
    /** What stopped a singer acting, for a failure message: the outside causes another test could leave nearby. */
    private static String whyNot(ServerPlayer p, int tick) {
        return "at tick " + tick + ": stopped in time " + com.jayptucker.heroesevolved.time.TimeStopService.isStopped(p)
                + ", dampened " + com.jayptucker.heroesevolved.dampener.Dampening.dampened(p)
                + ", suppressed " + com.jayptucker.heroesevolved.company.SuppressorField.suppresses(p)
                + ", Eclipse " + com.jayptucker.heroesevolved.events.EclipseService.arePowersSuppressed(p)
                + "; " + com.jayptucker.heroesevolved.time.TimeFlow.status(p.getServer());
    }

    private static ServerPlayer singer(GameTestHelper h, int level, float yaw) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "sonic-actives")) {
            @Override public boolean isInvulnerableTo(DamageSource s) { return false; }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 2))));
        p.setYRot(yaw); p.setXRot(0); p.setYHeadRot(yaw);
        // A fresh player's three seconds of spawn protection never tick away for a fake one: clear them, or no blow lands.
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        var id = ModAbilities.SONIC_RESONANCE_ID;
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(id).unlock(id));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(id));
        PlayerProgressionService.setLevel(p, level);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        p.setOnGround(true);
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(true); mob.setPersistenceRequired();
        mob.moveTo(at.x, at.y, at.z, 180, 0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); mob.setHealth(100);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void done(ServerPlayer p, Entity... others) {
        SonicService.forget(p);
        for (Entity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "sonic.actives.supersonic", timeoutTicks = 60)
    public static void supersonicFlingsYouAndTheBoomCatchesUpAlongYourPath(GameTestHelper h) {
        var p = singer(h, 5, 0);
        // Facing +Z: one foe on the path, one four blocks off it.
        var onPath = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 4));
        var aside = mob(h, EntityType.PILLAGER, p.position().add(4, 0, 4));
        try {
            h.assertTrue(Supersonic.canUse(p) && Supersonic.start(p, 4), "Supersonic sets off along your aim");
            var run = Supersonic.run(p);
            h.assertTrue(run != null && run.length() >= 6, "Its path is planned at once, most of ten blocks: " + (run == null ? 0 : run.length()));
            h.assertTrue(run.to.z > run.from.z + 5 && Math.abs(run.to.x - run.from.x) < .01, "along your heading: " + run.from + " -> " + run.to);
            h.assertTrue(!Supersonic.canUse(p), "A second can't start while the boom is still on its way");
        } catch (RuntimeException e) { done(p, onPath, aside); throw e; }
        h.runAfterDelay(4, () -> {
            try {
                h.assertTrue(onPath.getHealth() == 100, "The trail warns first: nothing is struck before the boom comes");
            } catch (RuntimeException e) { done(p, onPath, aside); throw e; }
        });
        h.runAfterDelay(30, () -> {
            try {
                float dealt = 100 - onPath.getHealth();
                h.assertTrue(Math.abs(dealt - SonicGeometry.supersonicDamage(4)) < .1F, "The boom strikes the foe on your path for 3 + level: " + dealt);
                h.assertTrue(SonicService.ringing(onPath), "and leaves it Ringing");
                h.assertTrue(aside.getHealth() == 100, "A foe off the trail is spared");
                h.assertTrue(!Supersonic.running(p), "Then the boom is spent");
                h.succeed();
            } finally { done(p, onPath, aside); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "sonic.actives.slapback", timeoutTicks = 40)
    public static void slapbackBouncesOffAWallAndStrikesAroundCoverLouder(GameTestHelper h) {
        // A wall to the singer's right front, and cover between her and the foe.
        for (int y = 2; y <= 4; y++) {
            for (int z = 0; z <= 11; z++) h.setBlock(new BlockPos(7, y, z), Blocks.STONE);
            h.setBlock(new BlockPos(4, y, 5), Blocks.STONE);
            h.setBlock(new BlockPos(4, y, 6), Blocks.STONE);
        }
        // Yaw -45 looks along +X+Z: the note strikes the wall, echoes back along -X+Z and passes the foe.
        var p = singer(h, 3, -45);
        var foe = mob(h, EntityType.PILLAGER, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 7))));
        var behind = mob(h, EntityType.PILLAGER, p.position().add(-2, 0, -1.5));
        String[] plan = {""};
        try {
            var legs = Slapback.path(p);
            h.assertTrue(legs.size() >= 2 && legs.get(0).face() == Direction.WEST, "The note's path bounces off the wall: " + legs);
            // From here the note meets the wall right on the joint between two of its blocks, and whether the game calls that
            // the wall's face or the farther block's covered side depends on where in the world the test stands.
            BlockPos far = h.absolutePos(new BlockPos(7, 3, 6));
            var joint = new BlockHitResult(new Vec3(far.getX() + 1e-7, far.getY() + .5, far.getZ()), Direction.NORTH, far, false);
            h.assertTrue(Slapback.face(h.getLevel(), joint, p.getLookAngle()) == Direction.WEST, "A joint in the wall is still the wall");
            BlockPos end = h.absolutePos(new BlockPos(7, 3, 0));
            var corner = new BlockHitResult(new Vec3(end.getX() + .5, end.getY() + .5, end.getZ()), Direction.NORTH, end, false);
            h.assertTrue(Slapback.face(h.getLevel(), corner, p.getLookAngle()) == Direction.NORTH, "and the wall's open end is its end");
            h.assertTrue(Slapback.cast(p, 3), "Slapback is thrown");
            h.assertTrue(Slapback.flying(p), "and flies on its own schedule");
            plan[0] = "planned strikes: " + Slapback.plan(p) + "(thrown at " + SonicService.now(p) + ", foe at " + foe.position() + ")";
        } catch (RuntimeException e) { done(p, foe, behind); throw e; }
        // A note in flight is dropped the moment its singer can't act (Slapback.tick asks SonicService.singer): if a
        // neighbouring test's stopped time, dampener or suppressor reaches the singer, the message says which, and when.
        String[] stopped = {null};
        for (int t = 1; t < 20; t++) {
            int tick = t;
            h.runAfterDelay(t, () -> { if (stopped[0] == null && !SonicService.singer(p)) stopped[0] = whyNot(p, tick); });
        }
        h.runAfterDelay(20, () -> {
            try {
                float dealt = 100 - foe.getHealth();
                h.assertTrue(Math.abs(dealt - SonicGeometry.slapbackDamage(3, 1)) < .1F,
                        "The echo strikes the foe behind cover, 2 louder for its bounce: " + dealt
                                + (stopped[0] == null ? "" : " (the singer couldn't act " + stopped[0] + ")")
                                + "; " + plan[0] + "; now " + SonicService.now(p) + ", still flying " + Slapback.flying(p)
                                + ", foe at " + foe.position() + ", hurt time " + foe.hurtTime + ", alive " + foe.isAlive());
                h.assertTrue(behind.getHealth() == 100, "A foe nowhere on its path is spared");
                h.succeed();
            } finally { done(p, foe, behind); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "sonic.actives.counterpoint", timeoutTicks = 40)
    public static void counterpointAnswersTheFirstBlowOnYouOrAFriend(GameTestHelper h) {
        var p = singer(h, 5, 0);
        var striker = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 3));
        Wolf wolf = EntityType.WOLF.create(h.getLevel());
        wolf.moveTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
        wolf.setNoAi(true);
        h.getLevel().addFreshEntity(wolf);
        // Her own wolf: a friend (Allies.allied), set by hand so no advancement fires for a fake player.
        wolf.setTame(true, false);
        wolf.setOwnerUUID(p.getUUID());
        try {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(striker), 2);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "Unguarded, a blow lands (the test can hurt this player)");
            p.setHealth(p.getMaxHealth());

            h.assertTrue(Counterpoint.canUse(p) && Counterpoint.start(p, 4) && Counterpoint.humming(p), "Counterpoint holds its note");
            h.assertTrue(!Counterpoint.canUse(p), "and can't be held twice");
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(striker), 6);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "The first blow doesn't land: " + p.getHealth());
            float dealt = 100 - striker.getHealth();
            h.assertTrue(Math.abs(dealt - SonicGeometry.counterDamage(4)) < .1F, "The note answers the striker for 4 + level: " + dealt);
            h.assertTrue(SonicService.ringing(striker), "and leaves it Ringing");
            h.assertTrue(!Counterpoint.humming(p), "Then the note is spent");
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(striker), 2);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "so the next blow lands");

            // A friend close by is covered too.
            striker.setHealth(100);
            h.assertTrue(Counterpoint.start(p, 4), "Held again");
            float wolfHealth = wolf.getHealth();
            wolf.invulnerableTime = 0;
            wolf.hurt(wolf.damageSources().mobAttack(striker), 4);
            h.assertTrue(wolf.getHealth() == wolfHealth, "A blow on a friend within five blocks doesn't land: " + wolf.getHealth());
            h.assertTrue(striker.getHealth() < 100, "and its striker is answered");
            h.succeed();
        } finally { done(p, striker, wolf); }
    }
}
