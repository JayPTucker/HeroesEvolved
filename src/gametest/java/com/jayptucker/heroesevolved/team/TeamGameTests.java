package com.jayptucker.heroesevolved.team;

import com.jayptucker.heroesevolved.cryo.ColdDomeService;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.UUID;

/**
 * Hero teams: inviting, joining, leading and leaving; the scoreboard mirror that makes vanilla spare allies; the one
 * ally question every power asks; and an area power that freezes foes but not an ally's pet.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TeamGameTests {
    /** A player in the level who can be hurt and sent packets. Scoreboard teams work by name, so names are unique. */
    private static ServerPlayer player(GameTestHelper h, int x, String name) {
        String unique = (name + "-" + UUID.randomUUID().toString().substring(0, 6));
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), unique)) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 2, 3))));
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, double x, double z) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(0, 2, 0))).add(x, 0, z));
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void done(Entity... entities) {
        for (Entity e : entities) {
            if (e instanceof ServerPlayer p) {
                if (HeroTeams.teamOf(p.getServer(), p.getUUID()) != null) HeroTeams.kick(p.getServer(), p.getUUID());
                ColdDomeService.stop(p);
                p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            } else e.discard();
        }
    }

    private static PlayerTeam board(ServerPlayer p) { return p.getServer().getScoreboard().getPlayersTeam(p.getScoreboardName()); }

    @GameTest(template = "rewind_empty", batch = "team")
    public static void inviteAcceptMirrorAndLeaveCloses(GameTestHelper h) {
        ServerPlayer a = player(h, 1, "team-a"), b = player(h, 3, "team-b");
        try {
            h.assertFalse(Allies.allied(a, b), "Strangers are not allies");
            h.assertTrue(HeroTeams.accept(b, a.getUUID()) == HeroTeams.Result.NOT_INVITED, "Nothing to accept before an invitation");
            h.assertTrue(HeroTeams.invite(a, b) == HeroTeams.Result.OK, "The invitation goes out");
            h.assertTrue(HeroTeams.invitesTo(b).size() == 1 && HeroTeams.invitesFrom(a).size() == 1, "It waits for an answer");
            h.assertTrue(HeroTeams.invite(a, a) == HeroTeams.Result.SELF, "Nobody invites themself");
            h.assertTrue(HeroTeams.accept(b, a.getUUID()) == HeroTeams.Result.OK, "Accepting forms a team");
            TeamData.Team team = HeroTeams.teamOf(a.getServer(), a.getUUID());
            h.assertTrue(team != null && team.has(b.getUUID()) && team.leader().equals(a.getUUID()), "Both are on it and the inviter leads");
            h.assertTrue(HeroTeams.invitesTo(b).isEmpty(), "The invitation is used up");
            PlayerTeam board = board(a);
            h.assertTrue(board != null && board == board(b) && board.getName().startsWith(HeroTeams.PREFIX), "The team is mirrored on the scoreboard");
            h.assertFalse(board.isAllowFriendlyFire(), "Friendly fire is off, so vanilla refuses blows between allies");
            h.assertTrue(board.canSeeFriendlyInvisibles(), "Allies see each other faintly when invisible");
            h.assertTrue(a.isAlliedTo(b) && Allies.allied(a, b) && Allies.allied(b, a), "Each is the other's ally");
            h.assertFalse(a.canHarmPlayer(b), "Vanilla's own question says no harm");
            h.assertTrue(HeroTeams.invite(a, b) == HeroTeams.Result.ALREADY_ALLIED, "No invitation to an ally");
            h.assertTrue(HeroTeams.leave(a) == HeroTeams.Result.OK, "The leader leaves");
            h.assertTrue(HeroTeams.teamOf(b.getServer(), b.getUUID()) == null, "A team left with one player closes");
            h.assertTrue(board(a) == null && board(b) == null, "The scoreboard team goes with it");
            h.assertTrue(a.getServer().getScoreboard().getPlayerTeam(board.getName()) == null, "No orphaned scoreboard team");
            h.assertFalse(Allies.allied(a, b), "They are strangers again");
            h.succeed();
        } finally { done(a, b); }
    }

    @GameTest(template = "rewind_empty", batch = "team")
    public static void askingBackJoinsAndTheLeadPassesOn(GameTestHelper h) {
        ServerPlayer a = player(h, 1, "lead-a"), b = player(h, 3, "lead-b"), c = player(h, 5, "lead-c");
        try {
            HeroTeams.invite(a, b);
            h.assertTrue(HeroTeams.invite(b, a) == HeroTeams.Result.OK && HeroTeams.sameTeam(a.getServer(), a.getUUID(), b.getUUID()),
                    "Inviting someone who already invited you is a yes");
            h.assertTrue(HeroTeams.invite(b, c) == HeroTeams.Result.OK && HeroTeams.accept(c, null) == HeroTeams.Result.OK,
                    "Any member may invite more; accepting with no name takes the newest");
            TeamData.Team team = HeroTeams.teamOf(a.getServer(), a.getUUID());
            h.assertTrue(team.members().size() == 3, "Three on the team");
            h.assertTrue(HeroTeams.remove(b, c.getUUID()) == HeroTeams.Result.NOT_LEADER, "Only the leader removes");
            h.assertTrue(HeroTeams.rename(b, "Nope") == HeroTeams.Result.NOT_LEADER, "Only the leader renames");
            h.assertTrue(HeroTeams.rename(a, "§cThe  Watch§r") == HeroTeams.Result.OK && team.name().equals("The Watch"),
                    "Renaming drops formatting codes and doubled spaces, got " + team.name());
            h.assertTrue(board(a).getDisplayName().getString().equals("The Watch"), "The scoreboard shows the new name");
            h.assertTrue(HeroTeams.recolor(a, 2) == HeroTeams.Result.OK && board(a).getColor() == HeroTeams.COLORS.get(2), "Recolouring reaches the scoreboard");
            h.assertTrue(HeroTeams.lead(a, b.getUUID()) == HeroTeams.Result.OK && team.leader().equals(b.getUUID()), "The lead passes");
            h.assertTrue(HeroTeams.leave(b) == HeroTeams.Result.OK, "The new leader leaves");
            h.assertTrue(team.members().size() == 2 && !team.leader().equals(b.getUUID()), "The lead passes again on leaving");
            UUID leader = team.leader();
            ServerPlayer head = leader.equals(a.getUUID()) ? a : c, other = head == a ? c : a;
            h.assertTrue(HeroTeams.remove(head, other.getUUID()) == HeroTeams.Result.OK, "The leader removes the last other member");
            h.assertTrue(HeroTeams.teamOf(a.getServer(), a.getUUID()) == null && HeroTeams.teamOf(c.getServer(), c.getUUID()) == null,
                    "And the team closes");
            h.succeed();
        } finally { done(a, b, c); }
    }

    @GameTest(template = "rewind_empty", batch = "team")
    public static void theServersOwnTeamComesFirst(GameTestHelper h) {
        ServerPlayer a = player(h, 1, "server-a"), b = player(h, 3, "server-b");
        var scoreboard = a.getServer().getScoreboard();
        String name = "srv" + UUID.randomUUID().toString().substring(0, 6);
        PlayerTeam red = scoreboard.addPlayerTeam(name);
        try {
            scoreboard.addPlayerToTeam(b.getScoreboardName(), red);
            h.assertTrue(HeroTeams.invite(a, b) == HeroTeams.Result.SERVER_TEAM, "A player on the server's team can't be asked");
            scoreboard.addPlayerToTeam(a.getScoreboardName(), red);
            h.assertTrue(Allies.allied(a, b), "The server's team makes them allies by itself");
            h.assertTrue(HeroTeams.teamOf(a.getServer(), a.getUUID()) == null, "No hero team was made");
            h.succeed();
        } finally {
            scoreboard.removePlayerTeam(red);
            done(a, b);
        }
    }

    @GameTest(template = "rewind_empty", batch = "team")
    public static void everyFriendQuestionAsksTheSameThing(GameTestHelper h) {
        ServerPlayer a = player(h, 1, "ask-a"), b = player(h, 3, "ask-b"), c = player(h, 5, "ask-c"), d = player(h, 7, "ask-d");
        Wolf allyPet = mob(h, EntityType.WOLF, 2, 2), strangerPet = mob(h, EntityType.WOLF, 4, 2);
        LivingEntity foe = mob(h, EntityType.PILLAGER, 6, 2);
        boolean pvp = a.getServer().isPvpAllowed();
        try {
            allyPet.tame(b);
            strangerPet.tame(c);
            HeroTeams.invite(a, b);
            HeroTeams.accept(b, a.getUUID());
            h.assertTrue(Allies.allied(a, allyPet) && Allies.allied(allyPet, a), "An ally's pet stands for its owner");
            h.assertTrue(Allies.spares(a, allyPet) && Allies.spares(a, b), "Area powers spare an ally and an ally's pet");
            h.assertFalse(StyleOps.isFoe(a, allyPet) || StyleOps.isFoe(a, b), "No ally is a foe");
            h.assertTrue(StyleOps.isFriend(a, b) && StyleOps.isFriend(a, allyPet), "Allies and their pets are friends");
            h.assertFalse(Allies.allied(a, strangerPet) || Allies.spares(a, strangerPet), "A stranger's pet is not spared");
            h.assertTrue(StyleOps.isFoe(a, strangerPet) && StyleOps.isFoe(a, foe), "A stranger's pet and a raider are foes");
            h.assertFalse(StyleOps.isFriend(a, foe), "A raider is no friend");
            if (!pvp) {
                h.assertTrue(StyleOps.isFriend(a, c) && Allies.spares(a, c), "With PvP off a player with no team is spared and helped");
                HeroTeams.invite(c, d);
                HeroTeams.accept(d, c.getUUID());
                h.assertTrue(Allies.spares(a, c), "With PvP off nobody's power hurts another player");
                h.assertFalse(StyleOps.isFriend(a, c), "But help doesn't reach a player on another team");
            }
            h.succeed();
        } finally { done(a, b, c, d, allyPet, strangerPet, foe); }
    }

    @GameTest(template = "rewind_empty", batch = "team")
    public static void aColdDomeFreezesFoesButNotAnAllysPet(GameTestHelper h) {
        ServerPlayer a = player(h, 1, "dome-a"), b = player(h, 3, "dome-b"), c = player(h, 5, "dome-c");
        Wolf allyPet = mob(h, EntityType.WOLF, 1, 3), strangerPet = mob(h, EntityType.WOLF, 3, 3);
        LivingEntity foe = mob(h, EntityType.PILLAGER, 5, 3);
        try {
            allyPet.tame(b);
            strangerPet.tame(c);
            HeroTeams.invite(a, b);
            HeroTeams.accept(b, a.getUUID());
            ColdDomeService.start(a, 12, 40, false);
            h.assertTrue(CryoService.isFrozen(foe), "The raider freezes");
            h.assertTrue(CryoService.isFrozen(strangerPet), "A stranger's pet freezes");
            h.assertFalse(CryoService.isFrozen(allyPet), "An ally's pet is spared");
            h.assertFalse(CryoService.isFrozen(b), "So is the ally");
            h.succeed();
        } finally { done(a, b, c, allyPet, strangerPet, foe); }
    }

    @GameTest(template = "rewind_empty", batch = "team")
    public static void teamPvpLetsTeammatesSparButKeepsHelpAndPets(GameTestHelper h) {
        ServerPlayer a = player(h, 1, "spar-a"), b = player(h, 3, "spar-b");
        Wolf pet = mob(h, EntityType.WOLF, 2, 2);
        try {
            pet.tame(b);
            HeroTeams.invite(a, b);
            HeroTeams.accept(b, a.getUUID());
            h.assertTrue(Allies.shielded(a, b) && !a.canHarmPlayer(b), "Team PvP starts off: teammates are shielded");
            h.assertTrue(HeroTeams.friendlyFire(b, true) == HeroTeams.Result.NOT_LEADER, "Only the leader switches team PvP");
            h.assertTrue(HeroTeams.friendlyFire(a, true) == HeroTeams.Result.OK, "The leader turns it on");
            TeamData.Team team = HeroTeams.teamOf(a.getServer(), a.getUUID());
            h.assertTrue(team.friendlyFire() && board(a).isAllowFriendlyFire(), "Saved, and the scoreboard allows friendly fire");
            h.assertTrue(Allies.sparring(a, b) && !Allies.shielded(a, b) && !Allies.shielded(b, a), "Harmful powers may reach a sparring teammate");
            h.assertTrue(Allies.allied(a, b) && StyleOps.isFriend(a, b), "Help still reaches them");
            h.assertTrue(Allies.shielded(a, pet) && !StyleOps.isFoe(a, pet), "A teammate's pet is still spared");
            if (!a.getServer().isPvpAllowed())
                h.assertTrue(Allies.spares(a, b) && !StyleOps.isFoe(a, b), "With the server's PvP off nobody is hurt anyway");
            else h.assertTrue(StyleOps.isFoe(a, b) && a.canHarmPlayer(b) && b.canHarmPlayer(a),
                    "With the server's PvP on, blows, shots and powers land between sparring teammates");
            h.assertTrue(HeroTeams.view(a, null).friendlyFire(), "The Team page is told");
            h.assertTrue(HeroTeams.friendlyFire(a, false) == HeroTeams.Result.OK && Allies.shielded(a, b) && !board(a).isAllowFriendlyFire(),
                    "Turning it off shields them again");
            h.succeed();
        } finally { done(a, b, pet); }
    }
}
