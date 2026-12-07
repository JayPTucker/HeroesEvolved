package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** A tester could neither catch nor bat back a ghast's fireball in their own slowed time (December 2026). */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SlowedFireballGameTests {
    private static FakePlayer slower(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "fireball-batter"));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        player.setYRot(0); player.setXRot(0);
        player.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setLevel(player, 5);
        PlayerEnergyService.restore(player, 999);
        return player;
    }

    /** A ghast's fireball 4 blocks ahead, coming at the player as a ghast fires it. */
    private static LargeFireball incoming(GameTestHelper h, FakePlayer player) {
        var ball = new LargeFireball(EntityType.FIREBALL, h.getLevel());
        ball.moveTo(player.getEyePosition().add(0, -.5, 4));
        ball.setDeltaMovement(0, 0, -.6);
        h.getLevel().addFreshEntity(ball);
        return ball;
    }

    @GameTest(template = "rewind_empty", batch = "time.slowed_fireball_catch", timeoutTicks = 60)
    public static void aFireballInSlowedTimeCanBeCaught(GameTestHelper h) {
        var player = slower(h);
        TimeSlowService.start(player, 5);
        var ball = incoming(h, player);
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(ProjectileTimeService.canCatch(player, ball), "Slowed time grants a catch of the fireball");
                h.assertTrue(SpeedService.catchShot(player, ball) && ball.isRemoved(), "Right-click catches it");
                h.assertTrue(player.getInventory().countItem(Items.FIRE_CHARGE) == 1, "A caught fireball becomes a fire charge");
                h.succeed();
            } finally { ball.discard(); TimeSlowService.stop(player); SpeedService.forget(player); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.slowed_fireball_bat", timeoutTicks = 60)
    public static void aFireballInSlowedTimeCanBeBattedBack(GameTestHelper h) {
        var player = slower(h);
        TimeSlowService.start(player, 5);
        var ball = incoming(h, player);
        h.runAfterDelay(3, () -> {
            Vec3 before = ball.position();
            // What Player.attack does to a fireball it strikes.
            ball.deflect(net.minecraft.world.entity.projectile.ProjectileDeflection.AIM_DEFLECT, player, player, true);
            h.runAfterDelay(3, () -> {
                try {
                    h.assertTrue(ball.isAlive() && ball.position().z > before.z,
                            "Struck, it flies off the way the player looks (+z), still slowed: from " + before + " to " + ball.position());
                    h.assertTrue(ball.getOwner() == player, "The fireball is now the player's");
                    h.succeed();
                } finally { ball.discard(); TimeSlowService.stop(player); SpeedService.forget(player); }
            });
        });
    }
}
