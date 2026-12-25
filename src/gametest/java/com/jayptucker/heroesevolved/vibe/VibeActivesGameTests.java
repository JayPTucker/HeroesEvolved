package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.grid.GridGameTests;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vibe's three actives of December 2026, cast through their real keys: Kickback (Concussion), Wrong Door (Breaching)
 * and Same Wavelength (Dimensional Sight) do what their cards say. Pillagers stand in for foes (daylight burns zombies),
 * all within nine blocks of the viber so the arena's barrier walls never decide a result.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class VibeActivesGameTests {
    /** The test viber stands at (5, 2, 2) facing +Z, Power Level 5 (so a move's tier is 5). */
    private static ServerPlayer viber(GameTestHelper h, String... skills) {
        ServerPlayer player = GridGameTests.player(h, ModAbilities.VIBE_ID, 5);
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(0, 2, 0))).add(5, 0, 2));
        player.setYRot(0);
        player.setXRot(0);
        player.setOnGround(true);
        player.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.VIBE_ID.toString(),
                new SkillTreeData.Build(15, Set.of(skills), Map.of(), 0)));
        return player;
    }

    private static Pillager foe(GameTestHelper h, ServerPlayer player, double x, double z) {
        Pillager mob = EntityType.PILLAGER.create(h.getLevel());
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.setPos(player.position().add(x, 0, z));
        mob.setOnGround(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static AbilityUseResult press(ServerPlayer player, String action) {
        return AbilityUseService.activateAction(player, action, false);
    }

    /** Runs a check and, if it fails, tidies the test's player and mobs first so nothing leaks into later tests. */
    private static void step(List<Entity> cleanup, Runnable check) {
        try {
            check.run();
        } catch (RuntimeException | AssertionError failure) {
            clean(cleanup);
            throw failure;
        }
    }

    private static void finish(GameTestHelper h, List<Entity> cleanup, Runnable check) {
        try {
            check.run();
            h.succeed();
        } finally {
            clean(cleanup);
        }
    }

    private static void clean(List<Entity> cleanup) {
        for (Entity entity : cleanup) {
            if (entity instanceof ServerPlayer player) VibeService.forget(player);
            else entity.discard();
        }
    }

    private static List<Entity> track(Entity... entities) { return new ArrayList<>(List.of(entities)); }

    // ------------------------------------------------------------------ Kickback

    @GameTest(template = "rewind_empty", batch = "vibe.actives")
    public static void kickbackBlastsTheFoeAheadAndThrowsTheViberTheOtherWay(GameTestHelper h) {
        ServerPlayer p = viber(h, "vibe_kickback");
        Pillager ahead = foe(h, p, 0, 2.5);
        Pillager control = foe(h, p, 3, 7);
        var cleanup = track(p, ahead, control);
        step(cleanup, () -> {
            h.assertTrue(press(p, "vibe_kickback") == AbilityUseResult.SUCCESS, "Kickback casts once learned");
            h.assertTrue(p.getDeltaMovement().lengthSqr() < .01, "Nothing moves while the note is found on the palm");
        });
        h.runAfterDelay(VibeGeometry.GATHER_PALM + 2, () -> step(cleanup, () -> {
            Vec3 thrown = p.getDeltaMovement();
            h.assertTrue(thrown.z < -.6 && thrown.y > .1, "The recoil throws the viber back and up, away from the aim: " + thrown);
            // A second press in the air is a free kick off the air, along the new aim; only one.
            p.setOnGround(false);
            p.setXRot(70);
            h.assertTrue(press(p, "vibe_kickback") == AbilityUseResult.SUCCESS, "The second kick in the air is free");
            h.assertTrue(p.getDeltaMovement().y > .5, "Aimed down, the second kick lifts: " + p.getDeltaMovement());
            h.assertTrue(press(p, "vibe_kickback") == AbilityUseResult.ON_COOLDOWN, "There is only one free kick");
        }));
        h.runAfterDelay(VibeGeometry.GATHER_PALM + 10, () -> finish(h, cleanup, () -> {
            float hit = ahead.getMaxHealth() - ahead.getHealth();
            h.assertTrue(Math.abs(hit - VibeGeometry.kickDamage(5) * 1.25F) < .5F,
                    "The blast strikes the foe in its reach once, for 3 + tier, a quarter more for finding its beat: " + hit);
            h.assertTrue(control.getHealth() == control.getMaxHealth(), "A foe beyond the short reach and off the line is untouched");
        }));
    }

    // ------------------------------------------------------------------ Wrong Door

    @GameTest(template = "rewind_empty", batch = "vibe.actives")
    public static void wrongDoorDropsTheFoeOutWhereYouLook(GameTestHelper h) {
        ServerPlayer p = viber(h, "vibe_wrong_door");
        Pillager held = foe(h, p, 0, 5);
        Vec3 caught = held.position();
        var cleanup = track(p, held);
        step(cleanup, () -> {
            h.assertTrue(press(p, "vibe_wrong_door") == AbilityUseResult.SUCCESS, "Wrong Door opens round the foe in your sights");
            h.assertTrue(WrongDoor.holding(p), "The tear holds it, waiting for the second press");
        });
        h.runAfterDelay(4, () -> held.setPos(caught.add(1.5, 0, 0)));
        h.runAfterDelay(6, () -> finish(h, cleanup, () -> {
            h.assertTrue(held.position().distanceTo(caught) < .4, "Held in the tear, it stays where it was caught: "
                    + held.position().subtract(caught));
            // Turn to the side and look at the floor a few blocks off: the exit opens there.
            p.setYRot(90);
            p.setXRot(28);
            h.assertTrue(press(p, "vibe_wrong_door") == AbilityUseResult.SUCCESS, "The second press is free");
            h.assertTrue(!WrongDoor.holding(p), "The tear lets go once it has sent the foe");
            h.assertTrue(held.getX() < p.getX() - 2 && Math.abs(held.getZ() - p.getZ()) < 1.5 && Math.abs(held.getY() - p.getY()) < 1,
                    "It drops out of a tear where the viber looks, beside them on the floor: " + held.position().subtract(p.position()));
            h.assertTrue(held.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "It comes out knocked out of step");
        }));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.actives")
    public static void wrongDoorLeftAloneThrowsTheFoeFartherAway(GameTestHelper h) {
        ServerPlayer p = viber(h, "vibe_wrong_door");
        // From one corner of the arena toward the other, so the throw lands inside it.
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(0, 2, 0))));
        p.setYRot(-45);
        Pillager held = foe(h, p, 2, 2);
        Vec3 caught = held.position();
        var cleanup = track(p, held);
        step(cleanup, () -> h.assertTrue(press(p, "vibe_wrong_door") == AbilityUseResult.SUCCESS, "Wrong Door opens"));
        h.runAfterDelay(VibeGeometry.DOOR_HOLD + 2, () -> finish(h, cleanup, () -> {
            h.assertTrue(!WrongDoor.holding(p), "The hold ends on its own");
            h.assertTrue(held.position().distanceTo(caught) > 5 && held.distanceTo(p) > caught.distanceTo(p.position()) + 5
                            && Math.abs(held.getY() - caught.y) < 1,
                    "Left alone, the tear throws it out on the ground farther from the viber: " + held.position().subtract(caught));
            h.assertTrue(held.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "It comes out knocked out of step");
        }));
    }

    // ------------------------------------------------------------------ Same Wavelength

    @GameTest(template = "rewind_empty", batch = "vibe.actives")
    public static void sameWavelengthSharesBlowsAndThePluckStrikesBoth(GameTestHelper h) {
        ServerPlayer p = viber(h, "vibe_same_wavelength");
        Pillager first = foe(h, p, 0, 5);
        Pillager second = foe(h, p, 2.5, 6);
        var cleanup = track(p, first, second);
        step(cleanup, () -> {
            h.assertTrue(press(p, "vibe_same_wavelength") == AbilityUseResult.SUCCESS, "Same Wavelength tunes the foe in your sights");
            var tuned = SameWavelength.tuned(p);
            h.assertTrue(tuned != null && tuned.contains(first) && tuned.contains(second),
                    "It is tuned to the foe nearest it: " + tuned);
            h.assertTrue(VibeSight.marked(p, first) && VibeSight.marked(p, second), "Both are marked as if read");
            first.hurt(h.getLevel().damageSources().generic(), 6);
        });
        h.runAfterDelay(5, () -> step(cleanup, () -> {
            float shared = second.getMaxHealth() - second.getHealth();
            h.assertTrue(Math.abs(shared - 6 * VibeGeometry.TUNE_SHARE) < .3F,
                    "Half the blow on one rings down the string into the other: " + shared);
            h.assertTrue(first.getMaxHealth() - first.getHealth() < 6.3F, "A shared blow is never shared back: " + first.getHealth());
            h.assertTrue(press(p, "vibe_same_wavelength") == AbilityUseResult.SUCCESS, "The pluck is free");
            h.assertTrue(SameWavelength.tuned(p) == null, "The pluck breaks the note");
        }));
        h.runAfterDelay(5 + VibeGeometry.PLUCK_TICKS + 2, () -> finish(h, cleanup, () -> {
            float pluck = VibeGeometry.pluckDamage(5);
            h.assertTrue(Math.abs(first.getMaxHealth() - first.getHealth() - 6 - pluck) < .5F,
                    "The pluck strikes the first for 3 + tier: " + first.getHealth());
            h.assertTrue(Math.abs(second.getMaxHealth() - second.getHealth() - 6 * VibeGeometry.TUNE_SHARE - pluck) < .5F,
                    "And the second, and neither is shared: " + second.getHealth());
        }));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.actives")
    public static void sameWavelengthNeedsASecondFoeNearTheFirst(GameTestHelper h) {
        ServerPlayer p = viber(h, "vibe_same_wavelength");
        Pillager lone = foe(h, p, 0, 5);
        var cleanup = track(p, lone);
        finish(h, cleanup, () -> {
            h.assertTrue(press(p, "vibe_same_wavelength") == AbilityUseResult.CANNOT_USE,
                    "With no second foe within eight blocks of it, there is nothing to tune it to");
            h.assertTrue(SameWavelength.tuned(p) == null, "Nothing is tuned");
        });
    }
}
