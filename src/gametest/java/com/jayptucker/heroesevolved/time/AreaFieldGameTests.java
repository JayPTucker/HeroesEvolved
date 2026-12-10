package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Time fields kept to an area (Trello: the whole server froze whenever anyone stopped time): each stays where it began,
 * reaches its radius across the ground at any height, catches whoever walks in, lets those outside watch the traveller,
 * and spares players by the server's {@code fieldsCatchPlayers}. Each test is its own batch.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AreaFieldGameTests {
    private static ServerPlayer player(GameTestHelper h, String name, Vec3 at, ResourceLocation power) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(at);
        if (power != null) p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, 999);
        return p;
    }

    private static Vec3 origin(GameTestHelper h) { return Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))); }

    private static Zombie zombie(GameTestHelper h, Vec3 at) {
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        zombie.setPos(at);
        return zombie;
    }

    @GameTest(template = "rewind_empty", batch = "time.area_stays")
    public static void aFieldStaysWhereItBeganWhileItsCasterWalksAway(GameTestHelper h) {
        Vec3 origin = origin(h);
        ServerPlayer traveller = player(h, "area-traveller", origin, ModAbilities.TIME_MANIPULATION_ID);
        ServerPlayer runner = player(h, "area-runner", origin.add(0, 0, 4), ModAbilities.SUPERSPEED_ID);
        double r = TimeFlow.radius();
        Zombie atStart = zombie(h, origin.add(5, 0, 0)), whereTheyWent = zombie(h, origin.add(r + 30, 0, 0));
        try {
            TimeSlowService.start(traveller, 5);
            AdvancedTechniques.startPerception(runner);
            traveller.setPos(origin.add(r + 28, 0, 0));
            runner.setPos(origin.add(r + 28, 0, 2));
            h.assertTrue(TimeSlowService.mobInterval(atStart) > 1 && AdvancedTechniques.perceptionInterval(atStart) > 1,
                    "Where Between Seconds and Perception began, time stays slowed after their casters leave");
            h.assertTrue(TimeSlowService.mobInterval(whereTheyWent) == 1 && AdvancedTechniques.perceptionInterval(whereTheyWent) == 1,
                    "and the fields don't follow them");
            var described = TimeFlow.fields(h.getLevel().getServer()).stream()
                    .filter(f -> f.owner().equals(traveller.getUUID()) || f.owner().equals(runner.getUUID())).toList();
            h.assertTrue(described.size() == 2 && described.stream().allMatch(f -> f.center().distanceTo(origin) < 5),
                    "The field picture the clients draw stays where the fields began: " + described);
            h.succeed();
        } finally { TimeSlowService.stop(traveller); AdvancedTechniques.endPerception(runner); TimeVeil.forget(traveller); TimeVeil.forget(runner); }
    }

    @GameTest(template = "rewind_empty", batch = "time.area_column")
    public static void aFieldReachesAcrossTheGroundAtAnyHeight(GameTestHelper h) {
        Vec3 origin = origin(h);
        ServerPlayer traveller = player(h, "column-traveller", origin, ModAbilities.TIME_MANIPULATION_ID);
        double r = TimeFlow.radius();
        Zombie above = zombie(h, origin.add(0, 150, 0)), below = zombie(h, origin.add(3, -60, 0)),
                edge = zombie(h, origin.add(r - 1, 0, 0)), past = zombie(h, origin.add(r + 1, 0, 0));
        Arrow shot = new Arrow(EntityType.ARROW, h.getLevel());
        shot.setPos(origin.add(r + 4, 1, 0));
        try {
            TimeStopService.start(traveller, 5);
            h.assertTrue(TimeStopService.isStopped(above) && TimeStopService.isStopped(below),
                    "Flying up or digging down never takes anyone out of it");
            h.assertTrue(TimeStopService.isStopped(edge) && !TimeStopService.isStopped(past), "Its edge is its radius across the ground");
            h.assertTrue(TimeStopService.stopsProjectile(shot, shot.position().add(-8, 0, 0)),
                    "A shot that would cross the edge this tick is caught at it");
            h.assertTrue(!TimeStopService.stopsProjectile(shot, shot.position().add(8, 0, 0)), "One flying away is not");
            h.succeed();
        } finally { TimeStopService.stop(traveller); TimeVeil.forget(traveller); shot.discard(); }
    }

    @GameTest(template = "rewind_empty", batch = "time.area_walk_in")
    public static void whoeverWalksInIsCaughtAndThoseOutsideWatchTheTraveller(GameTestHelper h) {
        Vec3 origin = origin(h);
        double r = TimeFlow.radius();
        ServerPlayer traveller = player(h, "walk-traveller", origin, ModAbilities.TIME_MANIPULATION_ID);
        ServerPlayer frozen = player(h, "walk-frozen", origin.add(3, 0, 0), null);
        ServerPlayer walker = player(h, "walk-walker", origin.add(r + 20, 0, 0), null);
        var list = h.getLevel().getServer().getPlayerList();
        List<ServerPlayer> joined = List.of(traveller, frozen, walker);
        joined.forEach(p -> { players(list).add(p); byId(list).put(p.getUUID(), p); });
        try {
            TimeStopService.start(traveller, 5);
            h.assertTrue(TimeStopService.isStopped(frozen) && !TimeStopService.isStopped(walker), "Inside is stopped, outside is not");
            h.assertTrue(!TimeVeil.seesThrough(frozen, traveller.getUUID()) && TimeVeil.seesThrough(walker, traveller.getUUID()),
                    "The frozen see a stand-in; someone outside watches the traveller as they are");
            h.assertTrue(origin.equals(TimeVeil.standIn(frozen, traveller)), "The frozen see them where time stopped");
            // The traveller walks on; the walker, watching, follows them into the field and is frozen there.
            TimeVeil.refresh(walker);
            Vec3 moved = origin.add(10, 0, 0);
            traveller.setPos(moved);
            walker.setPos(origin.add(r - 10, 0, 0));
            h.assertTrue(TimeStopService.isStopped(walker), "Walking in, they are caught too");
            PlayerTimeSlow.update(walker);
            h.assertTrue(TimeHeld.state(walker) == TimeHeld.STOPPED, "and told time holds them");
            h.assertTrue(moved.equals(TimeVeil.standIn(walker, traveller)),
                    "and they see the traveller held where they were the moment time took them, not where it stopped: "
                            + TimeVeil.standIn(walker, traveller));
            h.assertTrue(origin.equals(TimeVeil.standIn(frozen, traveller)), "while those frozen from the start still see the first spot");
            h.succeed();
        } finally {
            TimeStopService.stop(traveller);
            TimeVeil.forget(traveller);
            joined.forEach(p -> { TimeHeld.forget(p); players(list).remove(p); byId(list).remove(p.getUUID()); });
        }
    }

    /** Trello #292: someone held in stopped time can't land a blow, by hand or by their fighting style. */
    @GameTest(template = "rewind_empty", batch = "time.area_frozen_hits")
    public static void someoneHeldInStoppedTimeCantHitAnything(GameTestHelper h) {
        Vec3 origin = origin(h);
        ServerPlayer traveller = player(h, "hits-traveller", origin, ModAbilities.TIME_MANIPULATION_ID);
        ServerPlayer frozen = player(h, "hits-frozen", origin.add(3, 0, 0), ModAbilities.PYROKINESIS_ID);
        frozen.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Zombie target = zombie(h, origin.add(4.2, 0, 0));
        h.getLevel().addFreshEntity(target);
        var list = h.getLevel().getServer().getPlayerList();
        List<ServerPlayer> joined = List.of(traveller, frozen);
        joined.forEach(p -> { players(list).add(p); byId(list).put(p.getUUID(), p); });
        try {
            TimeStopService.start(traveller, 5);
            h.assertTrue(TimeStopService.isStopped(frozen), "They are held");
            float before = target.getHealth();
            frozen.resetAttackStrengthTicker();
            frozen.attack(target);
            com.jayptucker.heroesevolved.combat.FightingStyles.strikeInput(frozen, target.getId());
            h.assertTrue(target.getHealth() == before && !TimeStopService.hasStored(frozen.getUUID(), target),
                    "Neither their punch nor their style's strike lands, or waits to land: " + before + " -> " + target.getHealth());
            h.succeed();
        } finally {
            TimeStopService.stop(traveller);
            TimeVeil.forget(traveller);
            target.discard();
            joined.forEach(p -> { TimeHeld.forget(p); players(list).remove(p); byId(list).remove(p.getUUID()); });
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.area_mobs")
    public static void creaturesOutsideTheFieldChaseTheRealTraveller(GameTestHelper h) {
        Vec3 origin = origin(h);
        double r = TimeFlow.radius();
        ServerPlayer traveller = player(h, "mob-traveller", origin, ModAbilities.TIME_MANIPULATION_ID);
        Zombie inside = zombie(h, origin.add(6, 0, 0)), outside = zombie(h, origin.add(r + 12, 0, 0));
        try {
            TimeSlowService.start(traveller, 5);
            h.assertTrue(TimeVeil.perceivedTarget(inside, traveller) != traveller,
                    "A slowed creature swings at where it last saw the traveller");
            h.assertTrue(TimeVeil.perceivedTarget(outside, traveller) == traveller,
                    "one outside the field, in normal time, sees them as they are");
            h.succeed();
        } finally { TimeSlowService.stop(traveller); TimeVeil.forget(traveller); }
    }

    @GameTest(template = "rewind_empty", batch = "time.area_spares")
    public static void theServerChoosesWhichPlayersAFieldCatches(GameTestHelper h) {
        Vec3 origin = origin(h);
        ServerPlayer traveller = player(h, "spare-traveller", origin, ModAbilities.TIME_MANIPULATION_ID);
        ServerPlayer ally = player(h, "spare-ally", origin.add(4, 0, 0), null);
        ServerPlayer stranger = player(h, "spare-stranger", origin.add(-4, 0, 0), null);
        var server = h.getLevel().getServer();
        var list = server.getPlayerList();
        List<ServerPlayer> joined = List.of(traveller, ally, stranger);
        joined.forEach(p -> { players(list).add(p); byId(list).put(p.getUUID(), p); });
        var scoreboard = h.getLevel().getScoreboard();
        var team = scoreboard.addPlayerTeam("area-spare-test");
        scoreboard.addPlayerToTeam(traveller.getScoreboardName(), team);
        scoreboard.addPlayerToTeam(ally.getScoreboardName(), team);
        try {
            TimeSlowService.start(traveller, 5);
            TemporalSharing.spare(server);
            h.assertTrue(TimeSlowService.playerSlowInterval(ally) > 1 && TimeSlowService.playerSlowInterval(stranger) > 1,
                    "ALWAYS (the default): every player in the field is slowed, allies too");
            TimeFieldTestSupport.catches(TimeFlow.Catches.PVP);
            TemporalSharing.spare(server);
            h.assertTrue(TemporalSharing.movesWith(traveller.getUUID(), ally) && TimeSlowService.playerSlowInterval(ally) == 1,
                    "PVP: an ally the traveller can't hurt moves through it freely, as a guest");
            h.assertTrue(TimeVeil.movesInTime(ally), "and sees the traveller as they are");
            TimeFieldTestSupport.catches(TimeFlow.Catches.NEVER);
            TemporalSharing.spare(server);
            h.assertTrue(TemporalSharing.movesWith(traveller.getUUID(), stranger) && TimeSlowService.playerSlowInterval(stranger) == 1,
                    "NEVER: no player is caught, strangers included");
            TimeSlowService.stop(traveller);
            h.assertTrue(!TemporalSharing.shared(ally) && !TemporalSharing.shared(stranger), "When the field ends, so does their pass");
            h.succeed();
        } finally {
            TimeFieldTestSupport.catches(TimeFlow.Catches.ALWAYS);
            TimeSlowService.stop(traveller);
            TimeVeil.forget(traveller);
            joined.forEach(p -> { TimeVeil.forget(p); TimeHeld.forget(p); players(list).remove(p); byId(list).remove(p.getUUID()); });
            scoreboard.removePlayerTeam(team);
        }
    }

    @SuppressWarnings("unchecked") private static List<ServerPlayer> players(PlayerList list) { return (List<ServerPlayer>) field(list, "players"); }
    @SuppressWarnings("unchecked") private static Map<UUID, ServerPlayer> byId(PlayerList list) { return (Map<UUID, ServerPlayer>) field(list, "playersByUUID"); }
    private static Object field(PlayerList list, String name) {
        try { var f = PlayerList.class.getDeclaredField(name); f.setAccessible(true); return f.get(list); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
}
