package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A renegade's siege brought up to the standard of the other world events (December 2026): every kill is telegraphed by
 * the Mark, a ring of thorns closing on one villager, which players can break; and a renegade near the end of its
 * strength can be brought back instead of killed. Each test stands its own bell in its own batch.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SiegeGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    private static BlockPos bell(GameTestHelper h) {
        BlockPos bell = at(h, 6, 6);
        h.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        return bell;
    }

    private static Villager villager(GameTestHelper h, int x, int z) {
        Villager v = EntityType.VILLAGER.create(h.getLevel());
        if (v == null) throw new AssertionError("No villager");
        v.setPos(Vec3.atBottomCenterOf(at(h, x, z)));
        h.getLevel().addFreshEntity(v);
        return v;
    }

    /** A player standing at {@code at}, with {@code power} awakened if given. */
    private static ServerPlayer player(GameTestHelper h, Vec3 at, String name, ResourceLocation power) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        var data = com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty();
        if (power != null) data = data.assignDormant(power).unlock(power);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, data);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void crouch(ServerPlayer p) {
        p.setShiftKeyDown(true);
        p.setPose(Pose.CROUCHING);
    }

    private static void cleanup(GameTestHelper h, BlockPos bell, List<Entity> entities) {
        Renegades.cancelAll();
        for (Entity e : entities) {
            if (e instanceof ServerPlayer p) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            else if (e != null) e.discard();
        }
        // Whoever was brought back stands where the renegade was.
        for (Villager v : h.getLevel().getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(bell).inflate(24))) v.discard();
        VillageMemory.forget(h.getLevel(), bell);
    }

    /**
     * Turns a villager at (4, 4) with {@code power} into a renegade laying siege to two neighbours at (7, 4) and (9, 4),
     * then runs {@code then} with the renegade, its siege and the neighbours, cleaning up after it whatever happens.
     */
    private static void siege(GameTestHelper h, ResourceLocation power, Consumer<Siege> then) {
        BlockPos bell = bell(h);
        Villager turning = villager(h, 4, 4), first = villager(h, 7, 4), second = villager(h, 9, 4);
        GiftedVillagers.give(turning, power);
        UUID id = turning.getUUID();
        List<Entity> made = new ArrayList<>(List.of(turning, first, second));
        h.assertTrue(Renegades.awaken(turning, true) == turning, "The gift begins to turn them");
        h.runAfterDelay(Renegades.TURN_TICKS + 3, () -> {
            Mob renegade = Renegades.turnedFrom(id);
            try {
                h.assertTrue(renegade != null && Renegades.of(renegade) != null, "They turned and lay siege");
                made.add(renegade);
                then.accept(new Siege(renegade, Renegades.of(renegade), first, second, bell, made));
            } catch (RuntimeException | AssertionError e) {
                cleanup(h, bell, made);
                throw e;
            }
        });
    }

    private record Siege(Mob renegade, Renegades.Terror terror, Villager first, Villager second, BlockPos bell, List<Entity> made) {}

    private static boolean lands(Mob renegade, Villager on) {
        float before = on.getHealth();
        on.invulnerableTime = 0;
        on.hurt(renegade.damageSources().mobAttack(renegade), 2);
        return on.getHealth() < before;
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "gifted.siege.mark")
    public static void theMarkClosesBeforeItsBlowCanLand(GameTestHelper h) {
        siege(h, ModAbilities.TELEKINESIS_ID, s -> {
            Renegades.mark(s.renegade(), s.first(), 0);
            h.assertTrue(s.terror().prey() == s.first() && s.first().hasEffect(MobEffects.GLOWING), "It marks one of them, who glows");
            h.assertTrue(!s.terror().markClosed() && !lands(s.renegade(), s.first()), "While the ring closes its blows don't land");
            Renegades.mark(s.renegade(), s.first(), SiegeGeometry.MARK_TICKS - 1);
            h.runAfterDelay(2, () -> {
                try {
                    h.assertTrue(s.terror().markClosed(), "With nobody near when it closes, the ring has closed");
                    h.assertTrue(lands(s.renegade(), s.first()), "and now its blow lands on them");
                    h.assertTrue(!lands(s.renegade(), s.second()), "but only on them");
                    h.succeed();
                } finally { cleanup(h, s.bell(), s.made()); }
            });
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "gifted.siege.held")
    public static void holdingItAsTheRingClosesSavesThem(GameTestHelper h) {
        siege(h, ModAbilities.TELEKINESIS_ID, s -> {
            Renegades.mark(s.renegade(), s.first(), SiegeGeometry.MARK_TICKS - 1);
            GiftedMobs.of(s.renegade()).falter(20);
            long now = h.getLevel().getGameTime();
            h.runAfterDelay(2, () -> {
                try {
                    h.assertTrue(s.terror().prey() == null && s.terror().saves() == 1, "Held still as it closed: the mark breaks");
                    h.assertTrue(s.terror().nextKill() >= now + Renegades.killInterval() - 5, "and its next turn waits a full interval");
                    h.assertTrue(!s.first().hasEffect(MobEffects.GLOWING) && !lands(s.renegade(), s.first()), "They stop glowing, and are safe");
                    h.succeed();
                } finally { cleanup(h, s.bell(), s.made()); }
            });
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "gifted.siege.guard")
    public static void standingBesideThemSavesThem(GameTestHelper h) {
        siege(h, ModAbilities.TELEKINESIS_ID, s -> {
            ServerPlayer guard = player(h, s.first().position().add(1, 0, 0), "Guard", null);
            s.made().add(guard);
            Renegades.mark(s.renegade(), s.first(), SiegeGeometry.MARK_TICKS - 1);
            h.runAfterDelay(2, () -> {
                try {
                    h.assertTrue(s.terror().prey() == null && s.terror().saves() == 1, "Someone beside them as it closes saves them");
                    h.assertTrue(s.renegade().getTarget() == guard, "and it turns on them instead: " + s.renegade().getTarget());
                    h.succeed();
                } finally { cleanup(h, s.bell(), s.made()); }
            });
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 160, batch = "gifted.siege.mercy")
    public static void aFalteringRenegadeIsBroughtBack(GameTestHelper h) {
        siege(h, ModAbilities.PYROKINESIS_ID, s -> {
            Mob r = s.renegade();
            Gift gift = Gift.read(r);
            ServerPlayer friend = player(h, r.position().add(2, 0, 0), "Friend", null);
            s.made().add(friend);
            crouch(friend);
            r.setHealth(r.getMaxHealth() * .25F);
            Vec3 start = r.position();
            // A trace of every tick the reach did not grow, for the message below (CI only failed it: December 2026).
            StringBuilder trace = new StringBuilder();
            float[] last = {0};
            long born = h.getLevel().getGameTime();
            h.startSequence().thenWaitUntil(() -> {
                float now = Mercy.reach(r);
                if (now <= last[0] && trace.length() < 1500)
                    trace.append(" t").append(h.getLevel().getGameTime() - born).append(" reach ").append(String.format("%.3f", now))
                            .append(" hp ").append(String.format("%.2f", r.getHealth() / r.getMaxHealth())).append(" held ").append(Mercy.held(r))
                            .append(" mobTick ").append(r.tickCount).append(" ticking ").append(h.getLevel().isPositionEntityTicking(r.blockPosition()))
                            .append(" d ").append(String.format("%.2f", friend.distanceTo(r))).append(" crouch ").append(friend.isCrouching())
                            .append(" alive ").append(friend.isAlive()).append(";");
                last[0] = now;
                if (h.getLevel().getGameTime() - born < SiegeGeometry.MERCY_TICKS + 3)
                    throw new net.minecraft.gametest.framework.GameTestAssertException("tracing");
            });
            h.runAfterDelay(2, () -> {
                try {
                    h.assertTrue(Mercy.faltered(r) && GiftedMobs.of(r).staggered(), "Low on strength it falters");
                    h.assertTrue(Mercy.reach(r) > 0, "and someone crouching beside it starts to reach them");
                } catch (RuntimeException | AssertionError e) { cleanup(h, s.bell(), s.made()); throw e; }
            });
            h.runAfterDelay(SiegeGeometry.MERCY_TICKS + 4, () -> {
                try {
                    h.assertTrue(Mercy.returning(r), "Reached all the way, it is being brought back: reach " + Mercy.reach(r) + ", distance " + String.format("%.2f", friend.distanceTo(r)) + ", moved " + String.format("%.2f", r.position().distanceTo(start)) + ", staggered " + GiftedMobs.of(r).staggered() + ", held " + Mercy.held(r) + ", crouching " + friend.isCrouching() + ", target " + r.getTarget() + ", goals " + r.goalSelector.getAvailableGoals().stream().filter(net.minecraft.world.entity.ai.goal.WrappedGoal::isRunning).map(w -> w.getGoal().getClass().getSimpleName()).toList() + "; trace:" + trace);
                    float before = r.getHealth();
                    r.hurt(r.damageSources().playerAttack(friend), 40);
                    h.assertTrue(r.isAlive() && r.getHealth() == before, "and nothing hurts it while the body changes");
                } catch (RuntimeException | AssertionError e) { cleanup(h, s.bell(), s.made()); throw e; }
            });
            h.runAfterDelay(SiegeGeometry.MERCY_TICKS + SiegeGeometry.RETURN_TICKS + 8, () -> {
                try {
                    h.assertTrue(r.isRemoved() && Renegades.of(r) == null, "The renegade is gone, and the siege is over");
                    Villager back = null;
                    for (Villager v : h.getLevel().getEntitiesOfClass(Villager.class, r.getBoundingBox().inflate(3)))
                        if (GiftedMobs.isGifted(v)) back = v;
                    h.assertTrue(back != null && GiftedMobs.isGood(back), "A villager stands there, guarding with the gift");
                    Gift now = Gift.read(back);
                    h.assertTrue(now.power().equals(gift.power()) && now.name().equals(gift.name()) && now.origin() == Gift.Origin.GUARDIAN,
                            "the same person, power and name: " + now);
                    var hero = friend.getEffect(MobEffects.HERO_OF_THE_VILLAGE);
                    h.assertTrue(hero != null && hero.getAmplifier() == 1, "Whoever reached them is thanked for saving the village");
                    h.succeed();
                } finally { cleanup(h, s.bell(), s.made()); }
            });
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 120, batch = "gifted.siege.mind")
    public static void aTelepathReachesThemFromAfarAndFaster(GameTestHelper h) {
        siege(h, ModAbilities.PHASING_ID, s -> {
            Mob r = s.renegade();
            // Both stand well past arm's reach, inside the arena (its walls would block the telepath's sight).
            ServerPlayer far = player(h, r.position().add(0, 0, 6), "Plain", null);
            ServerPlayer telepath = player(h, r.position().add(6, 0, 6), "Mind", ModAbilities.TELEPATHY_ID);
            s.made().add(far);
            s.made().add(telepath);
            crouch(far);
            crouch(telepath);
            r.setHealth(r.getMaxHealth() * .25F);
            h.runAfterDelay(SiegeGeometry.MERCY_TICKS / 2 + 4, () -> {
                try {
                    h.assertTrue(Mercy.returning(r), "A telepath reaches the person inside from eight blocks off, twice as fast: " + Mercy.reach(r));
                    h.succeed();
                } finally { cleanup(h, s.bell(), s.made()); }
            });
        });
    }
}
