package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Where the taken are held: a camp is pitched with someone in its cell and packs up leaving the ground as it was; seen
 * inside, it raises the alarm; got out unseen, they go home free and nobody files a thing. Each camp stands on an open
 * platform high over its test (the arena is too small and has a ceiling).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CampGameTests {
    /** The platform's height: open sky above it, and room under the build limit for the drones. */
    private static final int HIGH = 280;

    private static BlockPos ground(GameTestHelper h) {
        BlockPos mid = h.absolutePos(new BlockPos(6, 2, 6));
        return new BlockPos(mid.getX(), HIGH + 1, mid.getZ());
    }

    /** Grass {@code Camp.FREE + 3} each way round the middle, one below {@code ground}. */
    private static void platform(GameTestHelper h, BlockPos ground, boolean on) {
        int r = (int) Camp.FREE + 3;
        for (BlockPos b : BlockPos.betweenClosed(ground.offset(-r, -1, -r), ground.offset(r, -1, r)))
            h.getLevel().setBlockAndUpdate(b, on ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState());
    }

    private static Map<BlockPos, BlockState> snapshot(GameTestHelper h, BlockPos ground) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos b : BlockPos.betweenClosed(ground.offset(-Camp.R - 1, -1, -Camp.R - 1), ground.offset(Camp.R + 1, 6, Camp.R + 1)))
            out.put(b.immutable(), h.getLevel().getBlockState(b));
        return out;
    }

    private static List<BlockPos> changed(GameTestHelper h, Map<BlockPos, BlockState> before) {
        List<BlockPos> out = new ArrayList<>();
        for (var e : before.entrySet()) if (!h.getLevel().getBlockState(e.getKey()).equals(e.getValue())) out.add(e.getKey());
        return out;
    }

    private static Taken.Person take(GameTestHelper h, BlockPos home) {
        Villager was = EntityType.VILLAGER.create(h.getLevel());
        if (was == null) throw new AssertionError("No villager");
        was.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1))));
        GiftedVillagers.give(was, ModAbilities.QUAKE_ID);
        Taken.Person person = Taken.add(h.getLevel(), was, ModAbilities.QUAKE_ID, home, "Elmwood");
        if (person == null) throw new AssertionError("Not taken");
        return person;
    }

    private static ServerPlayer player(GameTestHelper h, Vec3 at, String name) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void cleanup(GameTestHelper h, Camp camp, Taken.Person person, BlockPos ground, Entity... entities) {
        if (camp != null && !camp.over()) camp.callOff();
        if (person != null) Taken.forget(h.getLevel(), person.id());
        for (Entity e : entities) {
            if (e instanceof ServerPlayer p) {
                CompanyAttention.forget(p);
                p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            } else if (e != null && !e.isRemoved()) e.discard();
        }
        for (Villager v : h.getLevel().getEntitiesOfClass(Villager.class, new AABB(ground).inflate(Camp.FREE + 8, 8, Camp.FREE + 8))) v.discard();
        platform(h, ground, false);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "company.camp.pitch")
    public static void aCampHoldsThemAndPacksUpLeavingTheGroundAsItWas(GameTestHelper h) {
        BlockPos ground = ground(h);
        platform(h, ground, true);
        Map<BlockPos, BlockState> before = snapshot(h, ground);
        Taken.Person person = take(h, ground.offset(80, 0, 0));
        Camp camp = Camp.pitch(h.getLevel(), person, ground, null);
        try {
            h.assertTrue(camp != null, "A camp is pitched");
            h.assertTrue(h.getLevel().getBlockState(camp.gate()).is(Blocks.SPRUCE_FENCE_GATE), "Its cell has a gate");
            h.assertTrue(h.getLevel().getBlockState(ground.offset(Camp.R, 0, 0)).is(Blocks.DARK_OAK_FENCE), "A fence round it");
            h.assertTrue(h.getLevel().getBlockState(ground.offset(0, 0, Camp.R)).isAir(), "with a way in on the south");
            h.assertTrue(h.getLevel().getBlockState(ground.offset(Camp.R, 3, Camp.R)).is(Blocks.SEA_LANTERN), "and floodlights");
            Villager prisoner = camp.prisoner();
            h.assertTrue(prisoner != null && prisoner.getTags().contains(Camp.PRISONER) && camp.holds(prisoner), "Held in the cell");
            h.assertTrue(camp.agents().size() == 3, "Two guards and a Suppressor: " + camp.agents().size());
            for (var a : camp.agents())
                h.assertTrue(a.getY() < ground.getY() + 1, "On the ground, not on the canopy: " + a.getY() + " over " + ground.getY());
            h.assertTrue(camp.stage() == Camp.Stage.HOLDING && Camp.all().contains(camp), "Holding them");
        } catch (RuntimeException | AssertionError e) { cleanup(h, camp, person, ground); throw e; }
        camp.age(Camp.LASTS);
        Villager prisoner = camp.prisoner();
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(camp.over() && camp.stage() == Camp.Stage.STRUCK, "A day on, it packs up: " + camp.stage());
                List<BlockPos> left = changed(h, before);
                h.assertTrue(left.isEmpty(), "Every block as it was: " + left);
                h.assertTrue(prisoner.isRemoved(), "They go with it");
                h.assertTrue(Taken.all(h.getLevel()).stream().anyMatch(t -> t.id().equals(person.id())), "and the Company still has them");
                h.succeed();
            } finally { cleanup(h, camp, person, ground); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "company.camp.alarm")
    public static void seenInsideTheCampRaisesTheAlarm(GameTestHelper h) {
        BlockPos ground = ground(h);
        platform(h, ground, true);
        Taken.Person person = take(h, ground.offset(80, 0, 0));
        Camp camp = Camp.pitch(h.getLevel(), person, ground, null);
        ServerPlayer p = null;
        try {
            h.assertTrue(camp != null, "A camp is pitched");
            // The Suppressor stands still by the cell, and right beside him is seen whichever way he looks.
            Vec3 mid = Vec3.atBottomCenterOf(ground);
            CompanyAgentEntity by = camp.agents().stream()
                    .min(java.util.Comparator.comparingDouble(a -> a.position().distanceToSqr(mid))).orElseThrow();
            p = player(h, by.position().add(0.4, 0, 0.4), "Ines");
        } catch (RuntimeException | AssertionError e) { cleanup(h, camp, person, ground, p); throw e; }
        ServerPlayer seen = p;
        h.runAfterDelay(8, () -> {
            try {
                h.assertTrue(camp.stage() == Camp.Stage.ALARM && camp.seen(), "Seen inside, the alarm goes up: " + camp.stage());
                h.assertTrue(CompanyAttention.of(seen) >= Camp.BROKE_IN, "and the Company remembers who broke in: " + CompanyAttention.of(seen));
                h.assertTrue(camp.agents().stream().allMatch(a -> camp.stops(a, seen)), "Every agent comes for them");
                h.succeed();
            } finally { cleanup(h, camp, person, ground, seen); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "company.camp.freed")
    public static void gotOutUnseenTheyGoHomeFreeAndNobodyFilesAThing(GameTestHelper h) {
        BlockPos ground = ground(h);
        platform(h, ground, true);
        BlockPos home = ground.offset(80, 0, 0);
        Taken.Person person = take(h, home);
        Camp camp = Camp.pitch(h.getLevel(), person, ground, null);
        ServerPlayer p = null;
        Villager[] prisoner = {null};
        try {
            h.assertTrue(camp != null, "A camp is pitched");
            prisoner[0] = camp.prisoner();
            // Unseen: invisible, beside the cell's gate.
            p = player(h, Vec3.atBottomCenterOf(camp.gate().south()), "Wren");
            p.setInvisible(true);
            h.getLevel().setBlockAndUpdate(camp.gate(), h.getLevel().getBlockState(camp.gate()).setValue(FenceGateBlock.OPEN, true));
        } catch (RuntimeException | AssertionError e) { cleanup(h, camp, person, ground, p); throw e; }
        ServerPlayer freer = p;
        h.runAfterDelay(8, () -> {
            try {
                h.assertTrue(camp.opened(), "The gate open, the cell is open");
                h.assertTrue(camp.stage() == Camp.Stage.HOLDING && !camp.seen(), "and nobody saw: " + camp.stage());
                // Led past the fence.
                prisoner[0].teleportTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + Camp.FREE + 2.5);
            } catch (RuntimeException | AssertionError e) { cleanup(h, camp, person, ground, freer); throw e; }
        });
        h.runAfterDelay(14, () -> {
            try {
                h.assertTrue(camp.stage() == Camp.Stage.FREED, "Out past the fence, they are free: " + camp.stage());
                h.assertTrue(Taken.all(h.getLevel()).stream().noneMatch(t -> t.id().equals(person.id())), "The Company no longer has them");
                Villager back = null;
                for (Villager v : h.getLevel().getEntitiesOfClass(Villager.class, new AABB(ground).inflate(Camp.FREE + 6, 4, Camp.FREE + 6)))
                    if (GiftedMobs.isGood(v)) back = v;
                h.assertTrue(back != null && home.equals(GiftedMobs.of(back).gift().home()), "Themselves again, their gift good, guarding home");
                h.assertTrue(CompanyAttention.of(freer) == 0, "Out unseen, nobody files a thing: " + CompanyAttention.of(freer));
                h.assertTrue(freer.hasEffect(MobEffects.HERO_OF_THE_VILLAGE), "and whoever got them out is thanked");
                h.succeed();
            } finally { cleanup(h, camp, person, ground, freer); }
        });
    }
}
