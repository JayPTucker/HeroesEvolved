package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * What's left of a loud noise in somebody's head ({@link SonicDaze}), and the Quiet Zone. The five keys are in {@code SonicReworkGameTests},
 * the tree in {@code SonicTreeGameTests}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SonicGameTests {
    private static ServerPlayer singer(GameTestHelper h, int tier) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "singer-test")) {
            @Override public boolean isInvulnerableTo(DamageSource s) { return false; }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setYRot(0); p.setXRot(0);
        var id = ModAbilities.SONIC_RESONANCE_ID;
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(id).unlock(id));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(id));
        PlayerProgressionService.setLevel(p, tier);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, ServerPlayer p, double dx, double dz, boolean ai) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(!ai); mob.setPersistenceRequired();
        mob.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); mob.setHealth(100);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "rewind_empty", batch = "sonic.daze")
    public static void theRingingHoldsThenDrainsAndSparesCreativePlayers(GameTestHelper h) {
        h.assertTrue(SonicDaze.decayed(.5F, SonicDaze.HOLD) == .5F, "It holds for a moment after the last hit");
        h.assertTrue(SonicDaze.decayed(.5F, SonicDaze.HOLD + 50) < .5F, "Then drains");
        h.assertTrue(SonicDaze.decayed(.5F, SonicDaze.lasts(.5F)) == 0, "And is gone when it says it will be");
        h.assertTrue(SonicDaze.lasts(1) >= 200, "A full daze lasts ten seconds or more, got " + SonicDaze.lasts(1) + " ticks");
        h.assertTrue(SonicDaze.exposure(12) > SonicDaze.exposure(4), "A harder hit rings harder");
        var builder = singer(h, 1);
        try {
            builder.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            h.assertTrue(SonicDaze.expose(builder, .5F) == 0 && SonicDaze.level(builder) == 0, "Creative players are never dazed");
            h.assertTrue(SonicDaze.set(builder, .6F) && Math.abs(SonicDaze.level(builder) - .6F) < .001F,
                    "But the admin command can daze them, to see and hear it");
            SonicDaze.clear(builder);
            h.succeed();
        } finally { SonicService.forget(builder); SonicDaze.clear(builder); }
    }

    @GameTest(template = "rewind_empty", batch = "sonic.quiet", timeoutTicks = 30)
    public static void theQuietZoneKeepsMobsFromTargeting(GameTestHelper h) {
        var p = singer(h, 3);
        var zombie = mob(h, EntityType.ZOMBIE, p, 2, 0, true);
        zombie.setTarget(p);
        SonicSkills.quietZone(p);
        h.runAfterDelay(6, () -> {
            try {
                h.assertTrue(zombie.getTarget() == null && SonicSkills.hushed(zombie), "Inside the zone it loses its target");
                zombie.setTarget(p);
                h.assertTrue(zombie.getTarget() == null, "And can't pick a new one");
                h.succeed();
            } finally { zombie.discard(); SonicService.forget(p); }
        });
    }
}
