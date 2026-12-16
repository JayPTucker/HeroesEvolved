package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.team.Allies;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * December 2026: the far hand once refused anything riding or ridden (every jockey, a ravager's illager, a mob in a
 * boat), and the powers' foe tests disagreed about armour stands. Riders are taken and pulled off their mount, and an
 * armour stand is never a foe. (A fake player can't ride, so the caster's own mount is left to play.)
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TelekinesisRidersGameTests {
    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "tk-riders"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.TELEKINESIS_ID).unlock(ModAbilities.TELEKINESIS_ID));
        PlayerProgressionService.setLevel(p, 5);
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, int x) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(true); mob.setPersistenceRequired();
        mob.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 2, 6))));
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "rewind_empty", batch = "telekinesis.riders")
    public static void ridersAndMountsAreTakenAndARiderIsPulledOff(GameTestHelper h) {
        ServerPlayer p = player(h);
        var rider = mob(h, EntityType.ZOMBIE, 2);
        var mount = mob(h, EntityType.CHICKEN, 2);
        rider.startRiding(mount, true);
        h.assertTrue(rider.isPassenger(), "Fixture: a chicken jockey");
        h.assertTrue(TelekinesisService.eligibleTarget(p, rider) && TelekinesisService.hostile(p, rider), "The far hand takes a rider");
        h.assertTrue(TelekinesisService.eligibleTarget(p, mount), "and a mount");
        TelekinesisService.setVelocity(rider, new Vec3(0, .4, 0));
        h.assertTrue(!rider.isPassenger() && rider.getDeltaMovement().y > .3, "Moving the rider pulls it off its mount");

        ArmorStand stand = EntityType.ARMOR_STAND.create(h.getLevel());
        stand.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(7, 2, 6))));
        h.getLevel().addFreshEntity(stand);
        h.assertTrue(!Allies.foe(p, stand), "An armour stand is never a foe");
        h.assertTrue(Allies.foe(p, mount), "A plain creature is");
        h.succeed();
    }
}
