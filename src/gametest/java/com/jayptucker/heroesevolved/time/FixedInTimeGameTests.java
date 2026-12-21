package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.registry.ModEntities;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What a rewind leaves as it is ({@link FixedInTime}): bosses, the creatures and props of their fights, the people of the
 * story's scenes, and the shots they fire; and where a rewind may not reach (across a fight's end, into or out of a
 * scene's world). The fights themselves are tested with their own (WitherGameTests, EndBattleGameTests, "Rewind").
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FixedInTimeGameTests {
    private static <T extends Entity> T spawn(GameTestHelper h, ServerLevel level, EntityType<T> type, Vec3 at, List<Entity> made) {
        T entity = type.create(level);
        if (entity == null) throw new AssertionError("Could not create " + type);
        entity.moveTo(at.x, at.y, at.z, 0, 0);
        made.add(entity);
        return entity;
    }

    @GameTest(template = "rewind_empty", batch = "FixedInTimeGameTests.entities")
    public static void bossesTheirFightsAndScenesAreFixedButLooseThingsAreNot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerLevel hall = level.getServer().getLevel(com.jayptucker.heroesevolved.story.sylar.SylarGeometry.DIMENSION);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2)));
        List<Entity> made = new ArrayList<>();
        try {
            Zombie zombie = spawn(h, level, EntityType.ZOMBIE, at, made);
            h.assertFalse(FixedInTime.entity(zombie), "An ordinary mob is rewound");
            var sylar = spawn(h, level, ModEntities.SYLAR.get(), at, made);
            h.assertTrue(FixedInTime.entity(sylar), "A boss is fixed");
            h.assertTrue(FixedInTime.entity(spawn(h, level, EntityType.WITHER, at, made)), "So is a vanilla Wither");
            var dragon = spawn(h, level, EntityType.ENDER_DRAGON, at, made);
            h.assertTrue(FixedInTime.entity(dragon) && FixedInTime.entity(dragon.getSubEntities()[0]),
                    "A Dragon and its parts, which are Dragons by type");
            h.assertTrue(FixedInTime.entity(spawn(h, level, ModEntities.RIFTWING.get(), at, made)), "The Seal's Riftwings");
            h.assertTrue(FixedInTime.entity(spawn(h, level, ModEntities.CIVILIAN.get(), at, made)), "A scene's people, anywhere");
            Zombie echo = spawn(h, level, EntityType.ZOMBIE, at, made);
            echo.addTag(com.jayptucker.heroesevolved.story.sylar.SylarEntity.ECHO);
            h.assertTrue(FixedInTime.entity(echo), "Sylar's echoes");
            Zombie brood = spawn(h, level, EntityType.ZOMBIE, at, made);
            brood.getPersistentData().putBoolean(com.jayptucker.heroesevolved.wither.WitherMoves.BROOD, true);
            h.assertTrue(FixedInTime.entity(brood), "The Wither's brood");
            var skull = spawn(h, level, ModEntities.RIFT_SKULL.get(), at, made);
            skull.setOwner(sylar);
            h.assertTrue(FixedInTime.entity(skull), "A boss's shot is the boss's");
            Arrow arrow = spawn(h, level, EntityType.ARROW, at, made);
            arrow.setOwner(zombie);
            h.assertFalse(FixedInTime.entity(arrow), "An ordinary shot comes back as it always did");
            ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.DIAMOND));
            made.add(item);
            h.assertFalse(FixedInTime.entity(item), "What was dropped is rewound");
            if (hall != null) {
                Zombie inHall = spawn(h, hall, EntityType.ZOMBIE, com.jayptucker.heroesevolved.story.sylar.SylarGeometry.center(), made);
                h.assertTrue(FixedInTime.entity(inHall), "Everything of a scene's own world is its scene's");
                ItemEntity dropped = new ItemEntity(hall, 0, 0, 0, new ItemStack(Items.DIAMOND));
                made.add(dropped);
                h.assertFalse(FixedInTime.entity(dropped), "but what a player dropped there still comes back");
            }
            h.succeed();
        } finally { made.forEach(Entity::discard); }
    }

    @GameTest(template = "rewind_empty", batch = "FixedInTimeGameTests.reach")
    public static void aRewindCannotCrossAFightsEndOrAScenesThreshold(GameTestHelper h) {
        FixedInTime.clear();
        ServerLevel level = h.getLevel();
        ServerPlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "fixed-in-time-test"));
        Vec3 here = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1)));
        p.setPos(here);
        long now = level.getServer().overworld().getGameTime();
        try {
            h.assertTrue(FixedInTime.refusal(p, now - 300, level.dimension(), here, false) == null, "An ordinary rewind may go");
            h.assertTrue(FixedInTime.refusal(p, now - 300, com.jayptucker.heroesevolved.story.sylar.SylarGeometry.DIMENSION, Vec3.ZERO, false) != null,
                    "but not back into Sylar's hall");
            h.assertTrue(FixedInTime.refusal(p, now - 300, com.jayptucker.heroesevolved.wither.WitherGeometry.DIMENSION, Vec3.ZERO, true) != null,
                    "nor into the Ossuary with no fight there, even undoing a death");
            FixedInTime.settle(level, here.add(200, 0, 0), 32, Component.literal("the test"), List.of());
            h.assertTrue(FixedInTime.refusal(p, now - 300, level.dimension(), here, false) == null, "A fight that ended far away settles nothing here");
            FixedInTime.settle(level, here.add(10, 0, 0), 32, Component.literal("the test"), List.of());
            h.assertTrue(FixedInTime.refusal(p, now - 300, level.dimension(), here, false) != null, "One that ended near is fixed: no rewind across it");
            h.assertTrue(FixedInTime.refusal(p, now + 1, level.dimension(), here, false) == null, "A rewind to after it is fine");
            FixedInTime.clear();
            FixedInTime.settle(level, here.add(500, 0, 0), 8, Component.literal("the test"), List.of(p.getUUID()));
            h.assertTrue(FixedInTime.refusal(p, now - 300, level.dimension(), here, false) != null,
                    "Its fighters can't rewind across it anywhere: its prizes are in their packs");
            h.succeed();
        } finally { FixedInTime.clear(); }
    }
}
