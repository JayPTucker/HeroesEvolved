package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.company.CompanyGeometry.*;

/**
 * The combat raid ({@link Raid}): its waves, kits and bar; cover behind a wall and how an agent fights from it
 * ({@link Cover}, {@link RaidTactics}); a field tech's pylon ({@link FieldTech}, {@link RaidPylons}); and a breacher's
 * flashbang ({@link Flashbang}). Each test is in its own batch.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RaidGameTests {
    private static BlockPos at(GameTestHelper h, int x, int y, int z) { return h.absolutePos(new BlockPos(x, y, z)); }

    private static BlockPos at(GameTestHelper h, int x, int z) { return at(h, x, 2, z); }

    private static Vec3 spot(GameTestHelper h, int x, int z) { return Vec3.atBottomCenterOf(at(h, x, z)); }

    /** A test player: in survival, with {@code power} if given; nothing hurts them unless {@code mortal}. */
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

    private static void cleanup(GameTestHelper h, Entity... entities) {
        CompanyOps.callOffAll();
        for (Entity e : entities) {
            if (e instanceof ServerPlayer p) {
                CompanyAttention.forget(p);
                p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            } else if (e != null) e.discard();
        }
    }

    private static void killAll(List<CompanyAgentEntity> agents, ServerPlayer by) {
        for (CompanyAgentEntity a : agents) if (a.isAlive()) a.hurt(by.damageSources().playerAttack(by), 1000);
    }

    /** A two-high stone wall at x = 7 from z = 3 to 9: cover from anyone on the west side. */
    private static void wall(GameTestHelper h) {
        for (int z = 3; z <= 9; z++)
            for (int y = 2; y <= 3; y++) h.getLevel().setBlockAndUpdate(at(h, 7, y, z), Blocks.STONE.defaultBlockState());
    }

    /** An armed agent of a squad at {@code at}, after {@code target}, out of any operation. */
    private static CompanyAgentEntity soldier(GameTestHelper h, Vec3 at, CompanyAgentEntity.Kit kit, Squad squad, ServerPlayer target) {
        CompanyAgentEntity a = CompanyAgentEntity.create(ModEntities.COMPANY_AGENT.get(), h.getLevel(), CompanyAgentEntity.Role.GUARD,
                at, 90, false);
        if (a == null) throw new AssertionError("An agent");
        a.kit(kit);
        a.clearRestriction();
        h.getLevel().addFreshEntity(a);
        squad.join(a);
        a.setTarget(target);
        return a;
    }

    private static int count(List<CompanyAgentEntity> agents, CompanyAgentEntity.Kit kit) {
        int n = 0;
        for (CompanyAgentEntity a : agents) if (a.kit() == kit) n++;
        return n;
    }

    // ------------------------------------------------------------------
    // Waves
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "company.raid.waves")
    public static void wavesComeInTurnUnderARaidBarEachWithItsKit(GameTestHelper h) {
        ServerPlayer p = player(h, spot(h, 6, 6), "Wren", null);
        CompanyAttention.set(p, 90);
        Raid op = Raid.start(h.getLevel(), p, at(h, 6, 6), spot(h, 3, 3));
        h.assertTrue(op != null, "A raid");
        op.now();
        Vec3[] first = {null};
        h.runAfterDelay(6, () -> {
            // Another test's player within reach adds a rifleman (one a wave for each other player at home).
            h.assertTrue(op.wave() == 1 && op.suppressor() == null && op.guards().size() >= Raid.GUARDS
                    && count(op.guards(), CompanyAgentEntity.Kit.RIFLEMAN) == op.guards().size(), "Riflemen first: wave " + op.wave()
                    + ", " + op.guards().size());
            h.assertTrue(op.guards().stream().allMatch(a -> PowerWeapons.is(a.pistol(), PowerWeapons.AGENT_RIFLE)), "Each with an M4A1");
            h.assertTrue(op.guards().stream().allMatch(a -> a.squad() == op.squad()), "They fight as one squad");
            h.assertTrue(op.bar().getPlayers().contains(p) && op.bar().getName().getString().contains("Wave 1 of " + RAID_WAVES),
                    "The raid bar: " + op.bar().getName().getString());
            first[0] = op.guards().getFirst().position();
            killAll(op.agents(), p);
        });
        h.runAfterDelay(8, () -> {
            h.assertTrue(!op.over() && op.lull() > 0 && op.wave() == 1, "A quiet before the next wave: " + op.lull());
            h.assertTrue(op.bar().getName().getString().contains("Wave 2 of " + RAID_WAVES), "The bar says what's coming: "
                    + op.bar().getName().getString());
            h.assertTrue(op.nextWave().contains("now"), "The admin's next wave cuts the quiet short");
        });
        h.runAfterDelay(12, () -> {
            List<CompanyAgentEntity> two = op.guards();
            h.assertTrue(op.wave() == 2 && count(two, CompanyAgentEntity.Kit.RIFLEMAN) >= 2
                    && count(two, CompanyAgentEntity.Kit.NULLIFIER) == 1 && count(two, CompanyAgentEntity.Kit.FIELD_TECH) == 1,
                    "Two riflemen, a Nullifier gunner and a field tech: " + two.stream().map(CompanyAgentEntity::kit).toList());
            for (CompanyAgentEntity a : two) {
                if (a.kit() == CompanyAgentEntity.Kit.FIELD_TECH) h.assertTrue(a.pylons() == 1, "The tech carries a pylon");
                if (a.kit() == CompanyAgentEntity.Kit.NULLIFIER) h.assertTrue(!a.nullifier().isEmpty(), "The gunner carries a Nullifier");
            }
            h.assertTrue(two.getFirst().position().distanceToSqr(first[0]) > 4, "From another side");
            op.lastWave();
            List<CompanyAgentEntity> last = op.guards();
            h.assertTrue(op.wave() == RAID_WAVES && op.suppressor() != null, "The last wave brings the Suppressor");
            CompanyAgentEntity breacher = last.stream().filter(a -> a.kit() == CompanyAgentEntity.Kit.BREACHER).findFirst().orElse(null);
            h.assertTrue(breacher != null && breacher.bangs() == BANGS && PowerWeapons.is(breacher.pistol(), PowerWeapons.AGENT_SMG),
                    "A breacher with an MP5 and flashbangs");
        });
        h.runAfterDelay(14, () -> {
            h.assertTrue(SuppressorField.suppresses(op.suppressor()), "His quiet comes with him");
            killAll(op.agents(), p);
        });
        h.runAfterDelay(16, () -> {
            h.assertTrue(op.over() && op.stage() == Raid.Stage.BEATEN, "The last wave down: beaten (" + op.stage() + ")");
            h.assertTrue(op.bar().getPlayers().isEmpty(), "The bar goes");
            cleanup(h, p);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------
    // Cover
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "company.raid.cover")
    public static void coverIsBehindTheWallWithAPlaceToShootFromAndFailsWhenWalkedRound(GameTestHelper h) {
        wall(h);
        ServerPlayer p = player(h, spot(h, 1, 6), "Wren", null);
        Squad squad = new Squad();
        CompanyAgentEntity a = soldier(h, spot(h, 5, 6), CompanyAgentEntity.Kit.RIFLEMAN, squad, p);
        Cover.Spot s = Cover.find(h.getLevel(), a, p, 30, COVER_BEST, x -> false, null);
        h.assertTrue(s != null && s.pos().getX() > at(h, 7, 6).getX(), "Cover behind the wall: " + s);
        h.assertTrue(Cover.hidden(h.getLevel(), p.getEyePosition(), s.pos(), CROUCH_CHEST, p), "Crouched there, the wall hides him");
        h.assertTrue(!Cover.hidden(h.getLevel(), p.getEyePosition(), s.peek(), STAND_EYE, p), "From where he comes out, he can see them");
        h.assertTrue(Cover.holds(h.getLevel(), s, p), "It holds");
        // Two of a squad never take the same cover.
        Cover.Spot other = Cover.find(h.getLevel(), a, p, 30, COVER_BEST, x -> x.distSqr(s.pos()) <= 2, null);
        h.assertTrue(other == null || other.pos().distSqr(s.pos()) > 2, "Claimed cover is left for him");
        // A test player's teleport waits for a client that isn't there: set them down instead.
        p.setPos(s.pos().getX() + 2.5, s.pos().getY(), s.pos().getZ() + .5);
        h.assertTrue(!Cover.holds(h.getLevel(), s, p), "Walked round, it no longer hides him");
        cleanup(h, p, a);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 400, batch = "company.raid.tactics")
    public static void anAgentRunsForCoverGetsDownAndComesUpToShoot(GameTestHelper h) {
        wall(h);
        ServerPlayer p = player(h, spot(h, 1, 6), "Wren", null);
        Squad squad = new Squad();
        CompanyAgentEntity a = soldier(h, spot(h, 5, 6), CompanyAgentEntity.Kit.RIFLEMAN, squad, p);
        boolean[] down = {false}, up = {false};
        h.onEachTick(() -> {
            if (a.cover() == RaidTactics.Phase.DOWN && a.isCrouching() && a.coverSpot() != null
                    && a.blockPosition().equals(a.coverSpot().pos())
                    && Cover.hidden(h.getLevel(), p.getEyePosition(), a.blockPosition(), CROUCH_CHEST, p)) down[0] = true;
            if (down[0] && a.cover() == RaidTactics.Phase.UP && !a.isCrouching() && a.aiming()) up[0] = true;
        });
        h.succeedWhen(() -> {
            h.assertTrue(down[0], "Down behind the wall, crouched (" + a.cover() + " at " + a.blockPosition() + ")");
            h.assertTrue(up[0], "Up again, aiming (" + a.cover() + ")");
            h.assertTrue(a.getBbHeight() > CROUCH_HEIGHT || a.isCrouching(), "His box is short only while he is down");
            cleanup(h, p, a);
        });
    }

    // ------------------------------------------------------------------
    // Pylons
    // ------------------------------------------------------------------

    /** The raid's first wave sent home for its second, its field tech at {@code tech} and everyone else of it sent away. */
    private static CompanyAgentEntity techOf(GameTestHelper h, Raid op, Vec3 tech, ServerPlayer target) {
        op.nextWave();
        CompanyAgentEntity found = null;
        for (CompanyAgentEntity a : op.guards()) {
            if (a.kit() == CompanyAgentEntity.Kit.FIELD_TECH && found == null) found = a;
            else a.discard();
        }
        if (found == null) throw new AssertionError("The second wave has a field tech");
        found.teleportTo(tech.x, tech.y, tech.z);
        found.setTarget(target);
        return found;
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "company.raid.pylon")
    public static void aFieldTechKneelsSetsAPylonThatQuietsPowersAndGoesWithTheRaid(GameTestHelper h) {
        ServerPlayer p = player(h, spot(h, 2, 6), "Wren", ModAbilities.PYROKINESIS_ID);
        CompanyAttention.set(p, 90);
        Raid op = Raid.start(h.getLevel(), p, at(h, 6, 6), spot(h, 3, 3));
        op.now();
        CompanyAgentEntity[] tech = {null};
        BlockPos[] placed = {null};
        long[] kneeled = {-1};
        h.runAfterDelay(4, () -> tech[0] = techOf(h, op, spot(h, 8, 6), p));
        h.onEachTick(() -> {
            if (tech[0] == null || placed[0] != null) return;
            BlockPos at = tech[0].placing();
            if (at != null) {
                placed[0] = at;
                kneeled[0] = h.getTick();
                h.assertTrue(tech[0].isCrouching() && h.getLevel().getBlockState(at).isAir(), "He kneels; the pylon isn't up yet");
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(placed[0] != null, "He sets a pylon down");
            h.assertTrue(h.getTick() - kneeled[0] >= PYLON_KNEEL + com.jayptucker.heroesevolved.dampener.DampenerGeometry.SPIN_UP + 2,
                    "Waiting for the kneel and the spin-up");
            h.assertTrue(h.getLevel().getBlockState(placed[0]).is(ModBlocks.ABILITY_DAMPENER.get())
                    && h.getLevel().getBlockEntity(placed[0]) instanceof AbilityDampenerBlockEntity f && f.company()
                    && f.radius() == PYLON_RADIUS, "A raid's pylon, its field " + PYLON_RADIUS + " across");
            h.assertTrue(RaidPylons.of(op).contains(placed[0]) && tech[0].pylons() == 0, "The raid's, and he has no more");
            h.assertTrue(Dampening.dampened(p), "Inside its ring, their power is quiet");
            op.callOff();
            h.assertTrue(h.getLevel().getBlockState(placed[0]).isAir() && RaidPylons.of(op).isEmpty(), "It goes with the raid");
            cleanup(h, p);
        });
    }

    /** From across the field he closes in to fight from near enough to set his pylon, not from a rifleman's distance. */
    @GameTest(template = "rewind_empty", timeoutTicks = 400, batch = "company.raid.pylonfar")
    public static void aFieldTechFromAfarComesNearEnoughToSetHisPylon(GameTestHelper h) {
        ServerPlayer p = player(h, spot(h, 1, 1), "Wren", ModAbilities.PYROKINESIS_ID);
        CompanyAttention.set(p, 90);
        Raid op = Raid.start(h.getLevel(), p, at(h, 6, 6), spot(h, 3, 3));
        op.now();
        CompanyAgentEntity[] tech = {null};
        boolean[] knelt = {false};
        h.runAfterDelay(4, () -> {
            tech[0] = techOf(h, op, spot(h, 10, 10), p);
            h.assertTrue(tech[0].distanceTo(p) > PYLON_REACH, "He starts too far off to set it");
        });
        h.onEachTick(() -> {
            if (tech[0] != null && tech[0].placing() != null) knelt[0] = true;
        });
        h.succeedWhen(() -> {
            h.assertTrue(knelt[0], "He comes near enough and kneels (" + (tech[0] == null ? "-" : tech[0].cover() + ", "
                    + String.format("%.1f", tech[0].distanceTo(p)) + " off") + ")");
            op.callOff();
            cleanup(h, p);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 120, batch = "company.raid.pylonhit")
    public static void aFieldTechHitWhileKneelingStops(GameTestHelper h) {
        ServerPlayer p = player(h, spot(h, 2, 6), "Wren", ModAbilities.PYROKINESIS_ID);
        CompanyAttention.set(p, 90);
        Raid op = Raid.start(h.getLevel(), p, at(h, 6, 6), spot(h, 3, 3));
        op.now();
        CompanyAgentEntity[] tech = {null};
        BlockPos[] placed = {null};
        long[] hit = {-1};
        h.runAfterDelay(4, () -> tech[0] = techOf(h, op, spot(h, 8, 6), p));
        h.onEachTick(() -> {
            if (tech[0] == null || hit[0] >= 0) return;
            BlockPos at = tech[0].placing();
            if (at == null) return;
            placed[0] = at;
            tech[0].hurt(p.damageSources().playerAttack(p), 1);
            hit[0] = h.getTick();
        });
        h.succeedWhen(() -> {
            h.assertTrue(hit[0] >= 0, "He started to kneel, and was hit");
            h.assertTrue(h.getTick() - hit[0] >= PYLON_KNEEL + 4, "Waiting past when it would have stood");
            h.assertTrue(tech[0].placing() == null && !h.getLevel().getBlockState(placed[0]).is(ModBlocks.ABILITY_DAMPENER.get())
                    && tech[0].pylons() == 1, "Hit, he stopped: no pylon, and he still has it");
            cleanup(h, p);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "company.raid.pylonshot")
    public static void aRaidsPylonBreaksUnderFourShotsAndDropsEmpty(GameTestHelper h) {
        ServerPlayer p = player(h, spot(h, 2, 6), "Wren", null);
        CompanyAttention.set(p, 90);
        Raid op = Raid.start(h.getLevel(), p, at(h, 6, 6), spot(h, 3, 3));
        BlockPos at = at(h, 9, 9);
        h.getLevel().setBlockAndUpdate(at, ModBlocks.ABILITY_DAMPENER.get().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(at) instanceof AbilityDampenerBlockEntity field)) throw new AssertionError("A pylon");
        field.deploy(PYLON_RADIUS, PYLON_FE);
        RaidPylons.add(h.getLevel(), at, op);
        h.assertTrue(field.cell().isEmpty(), "The Company's pylon carries no Corona Cell");
        h.assertTrue(!RaidPylons.shot(h.getLevel(), at, null), "Nobody's shot (an agent's) doesn't count");
        for (int i = 1; i < PYLON_HITS; i++) RaidPylons.shot(h.getLevel(), at, p);
        h.assertTrue(h.getLevel().getBlockState(at).is(ModBlocks.ABILITY_DAMPENER.get()), "Still standing after " + (PYLON_HITS - 1));
        RaidPylons.shot(h.getLevel(), at, p);
        h.assertTrue(h.getLevel().getBlockState(at).isAir(), "Broken on the last");
        h.runAfterDelay(2, () -> {
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2));
            h.assertTrue(drops.stream().anyMatch(i -> i.getItem().is(ModItems.ABILITY_DAMPENER.get())
                    && !i.getItem().has(ModItems.STORED_ENERGY.get())), "It drops empty: " + drops.stream().map(ItemEntity::getItem).toList());
            h.assertTrue(drops.stream().noneMatch(i -> com.jayptucker.heroesevolved.helix.CoronaCellItem.is(i.getItem())),
                    "and no Corona Cell comes out of it: " + drops.stream().map(ItemEntity::getItem).toList());
            for (ItemEntity i : drops) i.discard();
            cleanup(h, p);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------
    // Flashbangs
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 100, batch = "company.raid.bang")
    public static void aFlashbangBlindsOnlyWhoeverCanSeeItAndOnlyWhenItGoesOff(GameTestHelper h) {
        wall(h);
        ServerPlayer seen = player(h, spot(h, 3, 6), "Wren", null), hidden = player(h, spot(h, 8, 4), "Ash", null),
                far = player(h, spot(h, 11, 11), "Tamsin", null);
        Squad squad = new Squad();
        CompanyAgentEntity a = soldier(h, spot(h, 1, 1), CompanyAgentEntity.Kit.BREACHER, squad, seen);
        a.setNoAi(true);
        Vec3 to = spot(h, 5, 6);
        h.assertTrue(Flashbang.clear(h.getLevel(), a.getEyePosition(), to, a), "A clear lob");
        Flashbang bang = Flashbang.toss(h.getLevel(), a, to);
        h.assertTrue(bang != null, "Thrown");
        h.runAfterDelay(BANG_FLIGHT + 2, () -> h.assertTrue(bang.where().distanceToSqr(to) < 1.5, "It lands where they stood: " + bang.where()));
        h.runAfterDelay(BANG_FUSE - 4, () -> h.assertTrue(!seen.hasEffect(MobEffects.BLINDNESS), "Nothing before it goes off"));
        h.runAfterDelay(BANG_FUSE + 3, () -> {
            h.assertTrue(bang.gone(), "Gone off");
            h.assertTrue(seen.hasEffect(MobEffects.BLINDNESS) && seen.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Blinded and slowed");
            h.assertTrue(!hidden.hasEffect(MobEffects.BLINDNESS), "Behind the wall: not");
            h.assertTrue(!far.hasEffect(MobEffects.BLINDNESS), "Outside the ring: not");
            h.assertTrue(seen.getHealth() >= seen.getMaxHealth(), "It hurts nobody");
            cleanup(h, seen, hidden, far, a);
            h.succeed();
        });
    }
}
