package com.jayptucker.heroesevolved.ability;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * December 2026: every power's non-elemental hit used vanilla indirect magic, which witches take 15% of. A power's own
 * damage ({@link PowerDamage}) hurts a witch in full, still passes armour as magic does, and names who did it.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PowerDamageGameTests {
    @GameTest(template = "rewind_empty", batch = "ability.power_damage")
    public static void aPowerHurtsAWitchInFullAndNamesWhoDidIt(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "power-damage"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2))));
        var witch = EntityType.WITCH.create(h.getLevel());
        witch.setNoAi(true);
        witch.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4))));
        h.getLevel().addFreshEntity(witch);
        var source = PowerDamage.of(p);
        h.assertTrue(source.is(PowerDamage.POWER), "A power's hit is its own type");
        h.assertTrue(!source.is(DamageTypeTags.WITCH_RESISTANT_TO), "which witches don't resist");
        h.assertTrue(source.is(DamageTypeTags.BYPASSES_ARMOR), "and which passes armour, as magic does");
        h.assertTrue(source.getEntity() == p, "It names who did it, for experience, loot and revenge");
        float before = witch.getHealth();
        witch.hurt(source, 8);
        h.assertTrue(before - witch.getHealth() >= 7.9F, "A witch takes it in full: " + (before - witch.getHealth()));
        h.succeed();
    }
}
