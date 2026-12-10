package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Hard mode (Trello #257): after the Wither's first defeat its light wakes powers in the Overworld's monsters. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WitherTouchGameTests {

    private static <T extends Mob> T appear(GameTestHelper h, EntityType<T> kind, MobSpawnType type) {
        ServerLevel level = h.getLevel();
        T mob = kind.create(level);
        mob.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2))));
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), type, null);
        level.addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "rewind_empty", batch = "wither_touch")
    public static void afterItsFirstDefeatMonstersRiseWithItsLight(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var data = WitherData.get(server);
        boolean was = data.scattered();
        net.minecraft.server.level.ServerPlayer operator = null;
        double chance = HeroesEvolvedConfig.COMMON.witherTouchedChance.get();
        try {
            data.gather();
            HeroesEvolvedConfig.COMMON.witherTouchedChance.set(1.0D);
            Mob before = appear(h, EntityType.ZOMBIE, MobSpawnType.NATURAL);
            h.assertTrue(!GiftedMobs.isGifted(before) && !GiftedMobs.mayCarry(before), "No monster carries a power before the Wither is first beaten");
            h.assertTrue(data.scatter() && !data.scatter(), "Its light scatters once");

            Mob zombie = appear(h, EntityType.ZOMBIE, MobSpawnType.NATURAL), skeleton = appear(h, EntityType.SKELETON, MobSpawnType.NATURAL);
            for (Mob m : new Mob[]{zombie, skeleton}) {
                Gift gift = Gift.read(m);
                h.assertTrue(GiftedMobs.isGifted(m) && gift != null && gift.origin() == Gift.Origin.TOUCHED && gift.evil(),
                        "Then a " + m.getType().getDescription().getString() + " spawning on its own rises with a power, as a foe");
                h.assertTrue(gift.rarity() != Rarity.MYTHIC, "Never a Mythic one");
                h.assertTrue(!m.isPersistenceRequired(), "A touched monster despawns like its own kind (persistent ones leave the mob cap and pile up)");
            }
            Mob vindicator = appear(h, EntityType.VINDICATOR, MobSpawnType.SPAWNER);
            h.assertTrue(!GiftedMobs.isGifted(vindicator) && !vindicator.isPersistenceRequired(), "A spawner's vindicator starts plain");
            h.assertTrue(GiftedMobs.bestow(vindicator, GiftedMobs.randomPower(vindicator.getRandom()), Rarity.RARE, true, Gift.Origin.PATROL, null, null) != null
                    && vindicator.isPersistenceRequired(), "Every other gifted mob still stays in the world");
            h.assertTrue(!GiftedMobs.isGifted(appear(h, EntityType.CREEPER, MobSpawnType.NATURAL)), "Only the kinds the tag names");
            h.assertTrue(!GiftedMobs.isGifted(appear(h, EntityType.ZOMBIE, MobSpawnType.SPAWNER)), "A spawner's monsters stay plain");

            // Saved and loaded: its gift stays (the people-only rule would otherwise take it away).
            CompoundTag saved = zombie.saveWithoutId(new CompoundTag());
            Mob copy = EntityType.ZOMBIE.create(h.getLevel());
            copy.load(saved);
            copy.setUUID(UUID.randomUUID());
            h.getLevel().addFreshEntity(copy);
            h.assertTrue(GiftedMobs.isGifted(copy) && Gift.read(copy).power().equals(Gift.read(zombie).power()), "A touched monster keeps its power when it loads again");

            HeroesEvolvedConfig.COMMON.witherTouchedChance.set(0.0D);
            h.assertTrue(!GiftedMobs.isGifted(appear(h, EntityType.ZOMBIE, MobSpawnType.NATURAL)), "A chance of 0 turns them off");

            data.gather();
            h.assertTrue(WitherArena.status(server).contains("not scattered"), "The console says whether its light is scattered");
            operator = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
            h.assertTrue(WitherArena.operatorStart(operator, 6).contains("hard mode on") && data.scattered(), "The console can scatter it");
            h.assertTrue(WitherArena.operatorStart(operator, 6).contains("hard mode off") && !data.scattered(), "...and gather it back");

            // A world whose Wither was beaten before hard mode existed counts as scattered.
            var access = h.getLevel().registryAccess();
            h.assertTrue(!WitherData.load(new CompoundTag(), access).scattered(), "Never beaten: not scattered");
            CompoundTag beaten = new CompoundTag(), winner = new CompoundTag();
            winner.putUUID("player", UUID.randomUUID());
            ListTag winners = new ListTag();
            winners.add(winner);
            beaten.put("winners", winners);
            h.assertTrue(WitherData.load(beaten, access).scattered(), "Beaten before: scattered");
        } finally {
            HeroesEvolvedConfig.COMMON.witherTouchedChance.set(chance);
            if (was) data.scatter(); else data.gather();
            h.killAllEntities();
        }
        h.succeed();
    }
}
