package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.village.Rebuild;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Trello #290 and #291: renegades that use every move, never stand stuck, fight with a sword or run once nullified and
 * tear the town apart; and guardians with Regeneration who go down and get back up, as players with it do.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RenegadeWitsGameTests {
    private RenegadeWitsGameTests() {}

    private static BlockPos at(GameTestHelper h, int x, int y, int z) { return h.absolutePos(new BlockPos(x, y, z)); }

    private static Mob renegade(GameTestHelper h, int x, int z) {
        Mob mob = h.spawn(EntityType.PILLAGER, new BlockPos(x, 2, z));
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        mob.setNoAi(true);
        GiftedMobs.bestow(mob, ModAbilities.PHASING_ID, Rarity.RARE, true, Gift.Origin.RENEGADE, at(h, x, 2, z), "Test Renegade");
        Renegades.disarm(mob);
        return mob;
    }

    private static ServerPlayer player(GameTestHelper h, Vec3 where) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Wits" + h.getLevel().random.nextInt(1000)));
        p.setPos(where);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void cleanup(GameTestHelper h, List<Entity> made) {
        for (Entity e : made) {
            if (e instanceof ServerPlayer p) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            else if (e instanceof Mob m) { GiftedMobs.cleanse(m); m.discard(); }
            else if (e != null) e.discard();
        }
    }

    /** Every move of every power has a band to stand in, near no further than far. */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "gifted.wits.band")
    public static void everyMoveHasABandToStandIn(GameTestHelper h) {
        for (MobMoves.Move m : MobMoves.ALL) {
            double[] band = RenegadeWits.band(m);
            h.assertTrue(band[0] <= band[1] && band[1] <= m.maxRange() && band[0] >= m.minRange() - 1e-6,
                    m.id() + "'s band " + band[0] + ".." + band[1] + " lies inside its reach " + m.minRange() + ".." + m.maxRange());
        }
        h.succeed();
    }

    /** Nullified next to one player it draws a sword; badly hurt it runs instead, and puts the sword away. */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "gifted.wits.nullified")
    public static void nullifiedItFightsWithASwordOrRuns(GameTestHelper h) {
        Mob mob = renegade(h, 7, 7);
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(at(h, 9, 2, 7)));
        List<Entity> made = new ArrayList<>(List.of(mob, p));
        mob.setTarget(p);
        Dampening.strike(null, mob, mob.getBoundingBox().getCenter());
        h.runAfterDelay(6, () -> {
            try {
                GiftedMob g = GiftedMobs.of(mob);
                h.assertTrue(Dampening.dampened(mob) && g.wits != null, "It is a dampened renegade");
                h.assertTrue(mob.getMainHandItem().is(Items.IRON_SWORD) && g.wits.armed, "Nullified, it draws a sword");
                mob.setHealth(mob.getMaxHealth() * .3F);
                // Mercy and GiftedMobs both listen to the server tick, and which goes first is up to the order the files
                // were listed in: on GitHub it is Mercy, here GiftedMobs. Mercy first is the harder one (the falter begins
                // before the sword is put away), so it is staged here whatever the machine.
                Mercy.tick(g);
                h.assertTrue(g.staggered(), "At 30% it falters");
            } catch (RuntimeException | AssertionError e) { cleanup(h, made); throw e; }
            h.runAfterDelay(4, () -> {
                try {
                    h.assertTrue(mob.getMainHandItem().isEmpty(), "Badly hurt, it puts the sword away and runs");
                    h.succeed();
                } finally { cleanup(h, made); }
            });
        });
    }

    /** A foe shut in where it can't reach is left alone a while, so it goes back to the town. */
    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "gifted.wits.stuck")
    public static void aFoeItCannotReachIsLeftAlone(GameTestHelper h) {
        Mob mob = renegade(h, 3, 3);
        // A stone cell round the player, ten blocks off: no sight of them and no way in.
        BlockPos cell = at(h, 13, 2, 3);
        for (BlockPos b : BlockPos.betweenClosed(cell.offset(-1, -1, -1), cell.offset(1, 2, 1)))
            if (!b.equals(cell) && !b.equals(cell.above())) h.getLevel().setBlockAndUpdate(b, Blocks.STONE.defaultBlockState());
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(cell));
        List<Entity> made = new ArrayList<>(List.of(mob, p));
        mob.setTarget(p);
        h.runAfterDelay(RenegadeWits.STUCK_TICKS + 30, () -> {
            try {
                GiftedMob g = GiftedMobs.of(mob);
                h.assertTrue(g.wits.shuns(p), "It gave up on a foe it couldn't reach");
                h.assertTrue(g.target() != p, "and doesn't take them back while it leaves them be");
                h.succeed();
            } finally {
                cleanup(h, made);
                for (BlockPos b : BlockPos.betweenClosed(cell.offset(-1, -1, -1), cell.offset(1, 2, 1))) h.getLevel().setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
            }
        });
    }

    /** In a siege it tears holes in the village's houses, never a player's blocks, and the village mends them after. */
    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "gifted.wits.wreck")
    public static void itTearsTheTownApartAndTheVillageMendsIt(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos bell = at(h, 6, 2, 6);
        level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        // A little plank house round a bed at (12, 2, 12).
        BlockPos bed = at(h, 12, 2, 12);
        level.setBlockAndUpdate(bed, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
        level.setBlockAndUpdate(bed.south(), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
        List<BlockPos> walls = new ArrayList<>();
        for (BlockPos b : BlockPos.betweenClosed(bed.offset(-2, 0, -2), bed.offset(2, 2, 3))) {
            boolean edge = Math.abs(b.getX() - bed.getX()) == 2 || b.getZ() - bed.getZ() == -2 || b.getZ() - bed.getZ() == 3;
            if (!edge) continue;
            level.setBlockAndUpdate(b, Blocks.OAK_PLANKS.defaultBlockState());
            walls.add(b.immutable());
        }
        Villager turning = EntityType.VILLAGER.create(level), first = EntityType.VILLAGER.create(level);
        turning.setPos(Vec3.atBottomCenterOf(at(h, 4, 2, 4)));
        first.setPos(Vec3.atBottomCenterOf(at(h, 7, 2, 4)));
        level.addFreshEntity(turning);
        level.addFreshEntity(first);
        GiftedVillagers.give(turning, ModAbilities.PHASING_ID);
        UUID id = turning.getUUID();
        List<Entity> made = new ArrayList<>(List.of(turning, first));
        h.assertTrue(Renegades.awaken(turning, true) == turning, "The gift begins to turn them");
        h.runAfterDelay(Renegades.TURN_TICKS + 3, () -> {
            Mob r = Renegades.turnedFrom(id);
            try {
                h.assertTrue(r != null && Renegades.of(r) != null, "They turned and lay siege");
                made.add(r);
                int torn = Renegades.wreckNow(r);
                h.assertTrue(torn > 0 && Renegades.wrecked(r) == torn, "It tore a hole in the house: " + torn);
                long gone = walls.stream().filter(b -> level.getBlockState(b).isAir()).count();
                h.assertTrue(gone == torn, "out of its walls (" + gone + " of " + walls.size() + " gone)");
                h.assertTrue(level.getBlockState(bed).is(Blocks.RED_BED) && level.getBlockState(bell).is(Blocks.BELL), "but never the bed or the bell");
                // Unloaded, or the server restarted, before the siege ends: what it tore out is still to be mended.
                Renegades.reload(r);
                h.assertTrue(Renegades.of(r) != null && Renegades.wrecked(r) == torn, "Back from its data, it still knows the hole: " + Renegades.wrecked(r));
                int before = (int) Rebuild.all(level).stream().filter(s -> s.mending() && s.bell().equals(bell)).count();
                Renegades.cancel(r);
                h.assertTrue(Rebuild.all(level).stream().filter(s -> s.mending() && s.bell().equals(bell) && s.size() == torn).count() == before + 1,
                        "When the siege ends, the village has the hole to mend");
                h.succeed();
            } finally {
                Renegades.cancelAll();
                cleanup(h, made);
                Rebuild.all(level).stream().filter(s -> s.bell().equals(bell)).forEach(s -> Rebuild.drop(level, s));
                VillageMemory.forget(level, bell);
                for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(bell).inflate(24))) v.discard();
            }
        });
    }

    /** A guardian with Regeneration goes down instead of dying, and gets back up; /kill still kills them. */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.guardian.down")
    public static void aRegenerationGuardianGoesDownAndGetsBackUp(GameTestHelper h) {
        Villager v = EntityType.VILLAGER.create(h.getLevel());
        v.setPos(Vec3.atBottomCenterOf(at(h, 5, 2, 5)));
        v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        h.getLevel().addFreshEntity(v);
        GiftedMobs.bestow(v, ModAbilities.REGENERATION_ID, Rarity.RARE, false, Gift.Origin.GUARDIAN, at(h, 5, 2, 5), "Test Guardian");
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(at(h, 7, 2, 5)));
        List<Entity> made = new ArrayList<>(List.of(v, p));
        // A bed of their own: a villager's death lets go of it before the death event can be cancelled.
        BlockPos home = at(h, 3, 2, 5);
        var pois = h.getLevel().getPoiManager();
        pois.add(home, BuiltInRegistries.POINT_OF_INTEREST_TYPE.getHolderOrThrow(PoiTypes.HOME));
        pois.take(t -> t.is(PoiTypes.HOME), (t, pos) -> pos.equals(home), home, 1);
        v.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(h.getLevel().dimension(), home));
        try {
            h.assertTrue(pois.getFreeTickets(home) == 0, "Their bed is taken");
            v.hurt(v.damageSources().playerAttack(p), 1000);
            h.assertTrue(v.isAlive() && GuardianDown.down(v) && GuardianDown.left(v) > 0, "A killing blow puts them down, not dead");
            h.assertTrue(pois.getFreeTickets(home) == 0 && v.getBrain().getMemory(MemoryModuleType.HOME).isPresent(),
                    "and they keep their bed: the blow never became a death");
            h.assertTrue(v.isNoAi() && v.isInvulnerable(), "Down, they lie still and can't be hurt");
            h.assertTrue(GuardianDown.revive(v) && !GuardianDown.down(v) && v.getHealth() >= v.getMaxHealth() / 2 && !v.isNoAi(),
                    "When the wait is over they get back up, half healed");
            v.kill();
            h.assertTrue(!v.isAlive(), "/kill still kills them");
            h.succeed();
        } finally {
            cleanup(h, made);
            pois.remove(home);
        }
    }
}
