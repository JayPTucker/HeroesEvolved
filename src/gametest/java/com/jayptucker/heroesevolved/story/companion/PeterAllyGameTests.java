package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.MobMoves;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Peter as an ally among players (December 20, 2026; docs/peter.md, "Following you"): he fights with his friends'
 * powers and shows whose, never from someone he can't see as they are; he holds a power five seconds; he reads the
 * fight (an area blow against a crowd, a reaching one against a flier); he mends a hurt friend with Claire's healing,
 * his own, unless a healer is beside them; he steps out of marked hits ({@code combat/Telegraphs}); and he keeps his
 * range and keeps moving. A world keeps one Peter, and tests in one batch share a world: a test that waits for ticks gets a
 * batch of its own, or another test's summon replaces its Peter mid-run.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PeterAllyGameTests {
    /** A fake player that can be hurt (a FakePlayer can't). */
    private static final class Friend extends FakePlayer {
        Friend(GameTestHelper h, String name) { super(h.getLevel(), new GameProfile(UUID.randomUUID(), name)); }
        @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
    }

    private static Friend player(GameTestHelper h, String name, BlockPos at, ResourceLocation power) {
        Friend p = new Friend(h, name);
        p.moveTo(h.absolutePos(at).getBottomCenter(), 180, 0);
        p.setOnGround(true);
        p.setGameMode(GameType.SURVIVAL);
        var data = com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty();
        p.setData(ModDataAttachments.PLAYER_ABILITIES, power == null ? data : data.replaceWithUnlockedPower(power));
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void power(ServerPlayer p, ResourceLocation power) {
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().replaceWithUnlockedPower(power));
    }

    /** Puts {@code a} and {@code b} on one scoreboard team: allies, so his leader's ally is his friend. */
    private static String ally(ServerPlayer a, ServerPlayer b) {
        var board = a.getScoreboard();
        String name = "peter-" + UUID.randomUUID().toString().substring(0, 8);
        var team = board.addPlayerTeam(name);
        board.addPlayerToTeam(a.getScoreboardName(), team);
        board.addPlayerToTeam(b.getScoreboardName(), team);
        return name;
    }

    private static <T extends Mob> T foe(GameTestHelper h, EntityType<T> type, Vec3 relative) {
        T mob = type.create(h.getLevel());
        mob.moveTo(h.absoluteVec(relative));
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        // Tough, not invulnerable (an invulnerable mob is nobody's foe): his blows wear on it all test long.
        var health = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(1000);
        mob.setHealth(1000);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** Peter following {@code lead}, at {@code at} (relative). */
    private static CompanionEntity peter(GameTestHelper h, ServerPlayer lead, Vec3 at) {
        MinecraftServer server = h.getLevel().getServer();
        PeterHome.reset(server);
        ClaireStory.reset(server);
        h.assertTrue(PeterHome.summon(lead).startsWith("Peter is here"), "The console brings him");
        CompanionEntity peter = PeterHome.find(server);
        h.assertTrue(peter != null && peter.leader() != null, "He follows");
        peter.moveTo(h.absoluteVec(at));
        return peter;
    }

    private static Runnable cleanUp(GameTestHelper h, List<String> teams, List<Entity> also, ServerPlayer... players) {
        MinecraftServer server = h.getLevel().getServer();
        boolean won = WayBackData.get(server).won();
        return () -> {
            PeterHome.reset(server);
            ClaireStory.reset(server);
            if (!won) WayBackData.get(server).reset();
            var board = server.getScoreboard();
            for (String t : teams) { var team = board.getPlayerTeam(t); if (team != null) board.removePlayerTeam(team); }
            for (Entity e : also) e.discard();
            for (ServerPlayer p : players) if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        };
    }

    private static void guarded(Runnable cleanUp, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException | AssertionError e) {
            cleanUp.run();
            throw e;
        }
    }

    /**
     * He fights with a friend's power, not his own, and says whose (Jade's line, the thread); never from someone he
     * can't see as they are, or who isn't his friend; and a power he took is held five seconds, then gives way to one
     * as good he used longer ago, so his friends' powers take turns.
     */
    @GameTest(template = "rewind_empty", batch = "companion.ally", timeoutTicks = 100)
    public static void peterFightsWithHisFriendsPowersAndShowsWhose(GameTestHelper h) {
        Friend ana = player(h, "pa-ana", new BlockPos(2, 2, 2), ModAbilities.TELEPATHY_ID);
        Friend ben = player(h, "pa-ben", new BlockPos(4, 2, 2), ModAbilities.PYROKINESIS_ID);
        Friend cal = player(h, "pa-cal", new BlockPos(3, 2, 4), ModAbilities.HYDROKINESIS_ID);
        List<String> teams = new ArrayList<>(List.of(ally(ana, ben)));
        List<Entity> mobs = new ArrayList<>();
        Runnable clean = cleanUp(h, teams, mobs, ana, ben, cal);
        guarded(clean, () -> {
            CompanionEntity peter = peter(h, ana, new Vec3(3.5, 2, 3.5));
            var gift = GiftedMobs.of(peter);
            Zombie zombie = foe(h, EntityType.ZOMBIE, new Vec3(7.5, 2, 7.5));
            mobs.add(zombie);
            var near = PeterPick.near(peter, zombie);
            h.assertTrue(near.stream().anyMatch(p -> p.power().equals(ModAbilities.PYROKINESIS_ID) && p.from() == ben),
                    "His leader's ally is his friend: her fire is his to take");
            h.assertTrue(near.stream().noneMatch(p -> p.power().equals(ModAbilities.HYDROKINESIS_ID)), "Not from someone who isn't his friend");
            h.assertTrue(near.stream().anyMatch(p -> p.power().equals(ModAbilities.REGENERATION_ID) && p.from() == null),
                    "Claire's healing is one of his own");
            var pick = PeterPick.against(peter, zombie);
            h.assertTrue(pick.from() == ana || pick.from() == ben, "A friend's power before his own: " + pick.power() + " from " + pick.from());
            gift.imprint(pick.power(), pick.from());
            h.assertTrue(peter.copyingFrom().equals(pick.from().getName().getString()) && peter.copiedFrom() == pick.from(),
                    "Whose power it is goes to Jade: " + peter.copyingFrom());
            // Ben goes invisible: his power is out of reach, and a power he holds from her goes with it.
            ben.setInvisible(true);
            h.assertTrue(PeterPick.near(peter, zombie).stream().noneMatch(p -> p.power().equals(ModAbilities.PYROKINESIS_ID)),
                    "Never from someone invisible");
            ben.setInvisible(false);
            // Held five seconds; after that, as good a power he used longer ago takes its turn.
            gift.imprint(ModAbilities.PYROKINESIS_ID, ben);
            var kept = PeterPick.choose(peter, zombie, ModAbilities.PYROKINESIS_ID);
            h.assertTrue(kept.power().equals(ModAbilities.PYROKINESIS_ID) && kept.from() == ben, "Held for five seconds: " + kept.power());
            peter.pickedAt = peter.tickCount - PeterPick.ROTATE - 1;
            var turn = PeterPick.choose(peter, zombie, ModAbilities.PYROKINESIS_ID);
            h.assertTrue(turn.power().equals(ModAbilities.TELEPATHY_ID) && turn.from() == ana,
                    "Then his friends' powers take turns: " + turn.power());
            gift.imprint(ModAbilities.REGENERATION_ID, null);
            h.assertTrue(peter.copyingFrom().isEmpty() && peter.copiedFrom() == null, "One of his own names nobody");
            clean.run();
            h.succeed();
        });
    }

    /** Against a crowd he takes a friend's area blow and throws it; against a flier, a power that reaches it. */
    @GameTest(template = "rewind_empty", batch = "companion.ally", timeoutTicks = 100)
    public static void peterReadsACrowdAndAFlier(GameTestHelper h) {
        Friend ana = player(h, "pr-ana", new BlockPos(2, 2, 2), ModAbilities.PHASING_ID);
        Friend ben = player(h, "pr-ben", new BlockPos(4, 2, 2), ModAbilities.TELEPATHY_ID);
        List<String> teams = new ArrayList<>(List.of(ally(ana, ben)));
        List<Entity> mobs = new ArrayList<>();
        Runnable clean = cleanUp(h, teams, mobs, ana, ben);
        guarded(clean, () -> {
            CompanionEntity peter = peter(h, ana, new Vec3(2.5, 2, 4.5));
            Zombie target = foe(h, EntityType.ZOMBIE, new Vec3(2.5, 2, 8.5));
            mobs.add(target);
            for (Vec3 at : List.of(new Vec3(4.5, 2, 8.5), new Vec3(0.5, 2, 8.5), new Vec3(2.5, 2, 10.5))) mobs.add(foe(h, EntityType.ZOMBIE, at));
            h.assertTrue(PeterPick.moment(peter, target).crowd(), "Four of them together are a crowd");
            var crowd = PeterPick.against(peter, target);
            h.assertTrue(crowd.power().equals(ModAbilities.PHASING_ID) && crowd.from() == ana, "Her ground pound for the crowd: " + crowd.power());
            var earth = MobMoves.known(ModAbilities.PHASING_ID, GiftedMobs.of(peter).gift().rarity(), false);
            h.assertTrue(PeterPick.move(peter, earth, target).id().equals("ground_pound"), "He throws the area blow");
            for (Entity e : mobs) e.discard();
            mobs.clear();
            // A phantom overhead, and Ben's lightning reaches it.
            power(ben, ModAbilities.ELECTROKINESIS_ID);
            Phantom phantom = foe(h, EntityType.PHANTOM, new Vec3(2.5, 9, 6.5));
            mobs.add(phantom);
            h.assertTrue(PeterPick.flier(phantom) && PeterPick.moment(peter, phantom).flier(), "A phantom is in the air");
            var flier = PeterPick.against(peter, phantom);
            h.assertTrue(flier.power().equals(ModAbilities.ELECTROKINESIS_ID) && flier.from() == ben, "Lightning that reaches it: " + flier.power());
            h.assertTrue(PeterPick.move(peter, earth, phantom).id().equals("rock_throw"), "Of the ground's blows, the one that reaches");
            clean.run();
            h.succeed();
        });
    }

    /**
     * A friend under half their health is mended with Claire's healing, his own (Blood Mend's thread), at most once
     * every fifteen seconds; a friend with a healer beside them is left to the healer unless their life is in it.
     */
    @GameTest(template = "rewind_empty", batch = "companion.ally.mend", timeoutTicks = 240)
    public static void peterMendsAHurtFriendUnlessAHealerIsBeside(GameTestHelper h) {
        Friend ana = player(h, "pm-ana", new BlockPos(2, 2, 2), ModAbilities.TELEPATHY_ID);
        Friend ben = player(h, "pm-ben", new BlockPos(9, 2, 9), ModAbilities.REGENERATION_ID);
        List<String> teams = new ArrayList<>(List.of(ally(ana, ben)));
        Runnable clean = cleanUp(h, teams, new ArrayList<>(), ana, ben);
        guarded(clean, () -> {
            CompanionEntity peter = peter(h, ana, new Vec3(3.5, 2, 3.5));
            var gift = GiftedMobs.of(peter);
            ana.setHealth(8);
            h.assertTrue(PeterPick.mendee(peter) == ana, "Under half her health: she is his to mend");
            // A Regeneration player beside her: he leaves it to them, unless her life is in it.
            ben.moveTo(ana.position().add(2, 0, 0));
            h.assertTrue(PeterPick.mendee(peter) == null, "A healer beside her is left to it");
            ana.setHealth(5);
            h.assertTrue(PeterPick.mendee(peter) == ana, "Under a third, he mends her anyway");
            ben.moveTo(h.absoluteVec(new Vec3(10.5, 2, 10.5)));
            ana.setHealth(8);
            h.assertTrue(PeterPick.mend(peter, gift) && gift.casting() && gift.castingId().equals("blood_mend")
                    && gift.power().equals(ModAbilities.REGENERATION_ID), "Claire's healing, his own: " + gift.castingId());
            h.assertTrue(peter.copyingFrom().isEmpty(), "His own, from nobody");
            h.assertTrue(PeterPick.mendee(peter) == null, "Once every fifteen seconds at most");
            h.runAfterDelay(40, () -> guarded(clean, () -> {
                h.assertTrue(ana.getHealth() >= 13.9F, "The blood thread closed her wounds: " + ana.getHealth());
                // A hurt friend ten blocks off, not the one he follows: he goes to them and mends them (a fresh Peter,
                // whose Blood Mend isn't cooling).
                power(ben, ModAbilities.TELEPATHY_ID);
                CompanionEntity fresh = peter(h, ana, new Vec3(3.5, 2, 3.5));
                ben.moveTo(h.absoluteVec(new Vec3(10.5, 2, 10.5)));
                ben.setHealth(8);
                h.assertTrue(PeterPick.mendee(fresh) == ben, "Ben is his to mend");
                h.runAfterDelay(90, () -> guarded(clean, () -> {
                    h.assertTrue(ben.getHealth() >= 13.9F, "He went to Ben and mended him: " + ben.getHealth()
                            + ", " + Math.round(fresh.distanceTo(ben) * 10) / 10.0 + " blocks off");
                    clean.run();
                    h.succeed();
                }));
            }));
        });
    }

    /** A marked hit on him: he gets out of it before it lands, in a fight or out of one. */
    @GameTest(template = "rewind_empty", batch = "companion.ally.dodge", timeoutTicks = 120)
    public static void peterStepsOutOfAMarkedHit(GameTestHelper h) {
        Friend ana = player(h, "pd-ana", new BlockPos(2, 2, 2), ModAbilities.TELEPATHY_ID);
        Runnable after = cleanUp(h, List.of(), new ArrayList<>(), ana);
        Runnable clean = () -> { after.run(); Telegraphs.clear(); };
        guarded(clean, () -> {
            CompanionEntity peter = peter(h, ana, new Vec3(6.5, 2, 6.5));
            Vec3 at = peter.position();
            Telegraphs.circle(h.getLevel(), at, 2.5, 80);
            h.assertTrue(Telegraphs.over(peter) != null, "The mark covers him");
            h.runAfterDelay(50, () -> guarded(clean, () -> {
                h.assertTrue(Telegraphs.active(h.getLevel()) > 0, "The mark hasn't landed yet");
                h.assertTrue(Telegraphs.over(peter) == null, "He is out of it: " + peter.position().distanceTo(at));
                clean.run();
                h.succeed();
            }));
        });
    }

    /** Fighting, he keeps the range his power reaches from and never stands trading blows: he circles. */
    @GameTest(template = "rewind_empty", batch = "companion.ally.moves", timeoutTicks = 200)
    public static void peterKeepsHisRangeAndKeepsMoving(GameTestHelper h) {
        Friend ana = player(h, "pk-ana", new BlockPos(1, 2, 1), ModAbilities.PYROKINESIS_ID);
        List<Entity> mobs = new ArrayList<>();
        Runnable clean = cleanUp(h, List.of(), mobs, ana);
        guarded(clean, () -> {
            CompanionEntity peter = peter(h, ana, new Vec3(2.5, 2, 2.5));
            Zombie zombie = foe(h, EntityType.ZOMBIE, new Vec3(6.5, 2, 6.5));
            mobs.add(zombie);
            peter.setTarget(zombie);
            List<Vec3> seen = new ArrayList<>();
            for (int i = 1; i <= 14; i++) h.runAfterDelay(i * 10L, () -> seen.add(peter.position()));
            h.runAfterDelay(150, () -> guarded(clean, () -> {
                double walked = 0;
                int spots = 0;
                for (int i = 1; i < seen.size(); i++) {
                    double step = seen.get(i).distanceTo(seen.get(i - 1));
                    walked += step;
                    if (step > .4) spots++;
                }
                h.assertTrue(walked > 4 && spots >= 4, "He moves round it: " + Math.round(walked * 10) / 10.0 + " blocks, " + spots + " moves");
                double d = peter.distanceTo(zombie);
                h.assertTrue(d > 1 && d < 12, "In his power's reach of it: " + Math.round(d * 10) / 10.0);
                clean.run();
                h.succeed();
            }));
        });
    }

    /** The warnings: circles and lanes cover what their hits will, they end when the hit lands, and refuge is outside them. */
    @GameTest(template = "rewind_empty", batch = "companion.ally.marks", timeoutTicks = 60)
    public static void telegraphsCoverWhatTheirHitsWill(GameTestHelper h) {
        Telegraphs.clear();
        var level = h.getLevel();
        Vec3 c = h.absoluteVec(new Vec3(6, 2, 6));
        Telegraphs.circle(level, c, 2, 20);
        h.assertTrue(!Telegraphs.clear(level, c.add(1, 0, 0)) && Telegraphs.clear(level, c.add(4, 0, 0)), "A circle covers its radius and a margin");
        h.assertTrue(Telegraphs.clear(level, c.add(0, 5, 0)), "Not far above it");
        Vec3 a = h.absoluteVec(new Vec3(1, 2, 10)), b = h.absoluteVec(new Vec3(11, 2, 10));
        Telegraphs.lane(level, a, b, 1, 20);
        h.assertTrue(!Telegraphs.clear(level, a.add(5, 0, .5)) && Telegraphs.clear(level, a.add(5, 0, 3)), "A lane covers its width");
        h.assertTrue(Telegraphs.active(level) == 2, "Two warnings");
        // Every gifted move has a gesture of the players' own for Peter to make.
        for (MobMoves.Move m : MobMoves.ALL) h.assertTrue(PeterMoves.GESTURES.containsKey(m.id()), "A gesture for " + m.id());
        h.runAfterDelay(22, () -> {
            h.assertTrue(Telegraphs.active(level) == 0 && Telegraphs.clear(level, c), "They end when their hits land");
            Telegraphs.clear();
            h.succeed();
        });
    }
}
