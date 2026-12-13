package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityRanks;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Invisibility's three actives of December 2026 do what their cards say (Blindfold, Skipping Lens, Pressure Mine), and
 * the three passives they replaced (Long Vanish, Steady Disc, Tight Seal) come from using their moves to Rank III.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class InvisibilityActivesGameTests {
    private static final String POWER = "invisibility";

    /** As InvisibilityGameTests' player: a real packet listener (so a teleport moves it), a stone floor, no spawn grace. */
    private static ServerPlayer player(GameTestHelper h, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "force-actives")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            p.connection = new ServerGamePacketListenerImpl(p.server, connection, p,
                    CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
                @Override public void send(Packet<?> packet) { }
            };
            // A fresh player's three seconds of spawn protection never tick away for a fake one.
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++)
            h.getLevel().setBlock(h.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 1))));
        p.setNoGravity(true); p.setYRot(0); p.setXRot(0); p.setYHeadRot(0); p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.INVISIBILITY_ID).unlock(ModAbilities.INVISIBILITY_ID));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY,
                p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.INVISIBILITY_ID));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        learn(p, nodes);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void learn(ServerPlayer p, String... nodes) {
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.INVISIBILITY_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
    }

    /** A pillager (zombies burn by day) that stands where it is put. */
    private static Mob foe(GameTestHelper h, ServerPlayer p, double dx, double dz, float yaw) {
        var mob = EntityType.PILLAGER.create(h.getLevel());
        mob.setNoAi(true); mob.setNoGravity(true); mob.setPersistenceRequired();
        mob.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, yaw, 0);
        mob.setYHeadRot(yaw); mob.yBodyRot = yaw;
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static AbilityUseContext context(ServerPlayer p) { return new AbilityUseContext(p, ModAbilities.INVISIBILITY_ID, 5, false); }

    private static void clean(ServerPlayer p, LivingEntity... others) {
        InvisibilityService.forget(p);
        p.discard();
        for (LivingEntity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "force.actives.blindfold")
    public static void blindfoldHidesYouFromItsFoeAndStepsYouIntoItsBlindSpot(GameTestHelper h) {
        var p = player(h, InvisibilitySkills.VANISHING_SQUAD, InvisibilitySkills.BLINDFOLD);
        // Five blocks ahead, facing you (yaw 180 looks back along -z).
        var hunter = foe(h, p, 0, 5, 180);
        try {
            hunter.setTarget(p);
            h.assertTrue(hunter.getTarget() == p, "Control: in plain sight, the hunter can take you as its target");
            h.assertTrue(Blindfold.canUse(p) && InvisibilitySkills.technique(context(p), "blindfold"),
                    "Blindfold reaches the enemy you aim at");
            h.assertTrue(Blindfold.blinded(hunter) && Blindfold.cannotSee(hunter, p), "It can't see you");
            h.assertTrue(hunter.getTarget() == null, "It loses its target");
            hunter.setTarget(p);
            h.assertTrue(hunter.getTarget() == null, "and can't take you again while it lasts, however close");
            // Into its blind spot: behind its back, facing it.
            var step = SkillCatalog.find(POWER, InvisibilitySkills.BLINDFOLD).orElseThrow().action();
            h.assertTrue(step.followUp(context(p)), "A second press steps you into its blind spot");
            double behind = p.getZ() - hunter.getZ();
            h.assertTrue(behind > .6 && p.distanceTo(hunter) < 2.2, "You stand behind its back: " + behind + " / " + p.distanceTo(hunter));
            Vec3 toward = hunter.getEyePosition().subtract(p.getEyePosition()).normalize();
            h.assertTrue(p.getLookAngle().dot(toward) > .8, "facing it: " + p.getLookAngle().dot(toward));
            h.assertTrue(!Blindfold.step(p) && !step.followUp(context(p)), "Only once a blindfold: then the key casts anew");
            h.assertTrue(Blindfold.cannotSee(hunter, p), "and it is still blind to you behind it");
            // It ends: then it sees you again.
            Blindfold.tick(h.getLevel().getGameTime() + ForceGeometry.BLIND_TICKS);
            h.assertTrue(!Blindfold.blinded(hunter) && !Blindfold.cannotSee(hunter, p), "After six seconds it sees again");
            hunter.setTarget(p);
            h.assertTrue(hunter.getTarget() == p, "and can take you as its target");
            h.succeed();
        } finally { clean(p, hunter); }
    }

    @GameTest(template = "rewind_empty", batch = "force.actives.skipping_lens")
    public static void skippingLensStrikesEachFoeOnceOnItsScheduleAndComesHome(GameTestHelper h) {
        var p = player(h, InvisibilitySkills.FORCE_DISC, InvisibilitySkills.SKIPPING_LENS);
        var first = foe(h, p, 0, 4, 180);
        var second = foe(h, p, -2, 6, 180);
        var third = foe(h, p, -4, 5, 180);
        // In the far corner, out of every skip's reach (more than 8 blocks from each of the three).
        var far = foe(h, p, 6, 10, 180);
        try {
            float full = first.getHealth(), hit = ForceGeometry.skipDamage(ForceFieldService.level(p));
            long now = h.getLevel().getGameTime();
            h.assertTrue(SkippingLens.canUse(p) && InvisibilitySkills.technique(context(p), "skipping_lens"),
                    "Skipping Lens is thrown at the enemy you aim at");
            h.assertTrue(SkippingLens.flying(p) && !SkippingLens.canUse(p), "It is out: one lens at a time");
            h.assertTrue(first.getHealth() == full, "Nothing is struck until the drawn lens arrives");
            // Each leg lands on its own tick; step well past each.
            SkippingLens.tick(now + 30);
            float once = full - first.getHealth();
            h.assertTrue(once > hit * .6F && once < hit * 1.4F, "The first enemy is struck for about " + hit + ": " + once);
            SkippingLens.tick(now + 60);
            SkippingLens.tick(now + 90);
            h.assertTrue(full - second.getHealth() > hit * .6F && full - third.getHealth() > hit * .6F,
                    "It skips on to the others within 8 blocks: " + (full - second.getHealth()) + ", " + (full - third.getHealth()));
            h.assertTrue(SkippingLens.strikes(p) == 3, "Three enemies, three strikes: " + SkippingLens.strikes(p));
            h.assertTrue(full - first.getHealth() == once, "Each enemy is struck once");
            h.assertTrue(far.getHealth() == full, "An enemy beyond every skip is left alone");
            SkippingLens.tick(now + 120);
            h.assertTrue(!SkippingLens.flying(p), "Then it flies home and is caught");
            h.succeed();
        } finally { clean(p, first, second, third, far); }
    }

    @GameTest(template = "rewind_empty", batch = "force.actives.mine_trip")
    public static void aPressureMineFlaresWhenAFoeStepsOnItThenBurstsWhereItWasPressedIn(GameTestHelper h) {
        var p = player(h, InvisibilitySkills.PRESSURE_MINE);
        var walker = foe(h, p, 0, 5, 180);
        var leaver = foe(h, p, 2.5, 5, 180);
        try {
            float full = walker.getHealth();
            long now = h.getLevel().getGameTime();
            h.assertTrue(PressureMine.canUse(p) && InvisibilitySkills.technique(context(p), "pressure_mine"),
                    "Pressure Mine is pressed in under the enemy you aim at");
            Vec3 at = PressureMine.where(p);
            h.assertTrue(at != null && at.distanceTo(walker.position()) < .3, "under its feet: " + at + " vs " + walker.position());
            h.assertTrue(!PressureMine.lit(p), "Not lit until the bead lands and it is armed");
            PressureMine.tick(now + ForceGeometry.MINE_PLANT);
            h.assertTrue(PressureMine.lit(p), "An enemy on it lights it");
            h.assertTrue(walker.getHealth() == full, "Lit, it flares first: nothing is hurt yet");
            // The one beside it walks out of its reach before it goes.
            leaver.teleportTo(leaver.getX() + 3.5, leaver.getY(), leaver.getZ());
            PressureMine.tick(now + ForceGeometry.MINE_PLANT + ForceGeometry.MINE_FUSE);
            h.assertTrue(!PressureMine.planted(p), "Then it bursts, and is spent");
            h.assertTrue(full - walker.getHealth() > 3, "The enemy on it takes the blast: " + (full - walker.getHealth()));
            h.assertTrue(walker.getDeltaMovement().y > .5, "and is thrown up: " + walker.getDeltaMovement());
            h.assertTrue(leaver.getHealth() == full, "An enemy who left its reach during the flare is spared");
            h.succeed();
        } finally { clean(p, walker, leaver); }
    }

    @GameTest(template = "rewind_empty", batch = "force.actives.mine_press")
    public static void aSecondPressSetsOffThePressureMine(GameTestHelper h) {
        var p = player(h, InvisibilitySkills.PRESSURE_MINE);
        // Looking down at the floor a few blocks ahead.
        p.setXRot(35);
        var near = foe(h, p, 0, 5.2, 180);
        try {
            float full = near.getHealth();
            var mine = SkillCatalog.find(POWER, InvisibilitySkills.PRESSURE_MINE).orElseThrow().action();
            h.assertTrue(!mine.followUp(context(p)), "With none down, the key presses one in");
            h.assertTrue(mine.canUse(context(p)) && mine.activate(context(p)) == com.jayptucker.heroesevolved.ability.AbilityActivationResult.SUCCESS, "Pressed into the ground you aim at");
            Vec3 at = PressureMine.where(p);
            h.assertTrue(at != null && at.distanceTo(near.position()) > ForceGeometry.MINE_TRIGGER
                    && at.distanceTo(near.position()) < ForceGeometry.MINE_RADIUS, "Near the enemy, not under it: " + at);
            long now = h.getLevel().getGameTime();
            PressureMine.tick(now + ForceGeometry.MINE_PLANT + 1);
            h.assertTrue(!PressureMine.lit(p), "Nobody on it: it waits");
            h.assertTrue(mine.followUp(context(p)) && PressureMine.lit(p), "A second press lights it");
            PressureMine.tick(now + ForceGeometry.MINE_PLANT + 1 + ForceGeometry.MINE_FUSE);
            h.assertTrue(!PressureMine.planted(p) && near.getHealth() < full, "and it bursts on the enemy near it: " + (full - near.getHealth()));
            h.succeed();
        } finally { clean(p, near); }
    }

    @GameTest(template = "rewind_empty", batch = "force.actives.rewards")
    public static void longVanishSteadyDiscAndTightSealComeFromUseAtRankThree(GameTestHelper h) {
        var p = player(h, InvisibilitySkills.QUIET_LIGHT, InvisibilitySkills.VANISHING_SQUAD,
                InvisibilitySkills.WIDE_LENS, InvisibilitySkills.FORCE_DISC);
        try {
            String[][] rewards = {{InvisibilitySkills.LONG_VANISH, InvisibilitySkills.VANISHING_SQUAD},
                    {InvisibilitySkills.STEADY_DISC, InvisibilitySkills.FORCE_DISC}, {InvisibilitySkills.TIGHT_SEAL, "invisibility_shroud"}};
            int held = ForceFieldService.blastHold(p);
            for (String[] reward : rewards) {
                var perk = SkillCatalog.perk(reward[0]);
                h.assertTrue(perk != null && perk.move().equals(reward[1]) && perk.rank() == 3, reward[0] + " is " + reward[1] + "'s Rank III reward");
                h.assertTrue(SkillCatalog.find(POWER, reward[0]).isEmpty(), reward[0] + " is no longer on the tree");
                h.assertTrue(!SkillTreeService.has(p, reward[0]), reward[0] + " isn't had before its Rank");
                p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY).withUses(POWER, reward[1], AbilityRanks.RANK_THREE));
                h.assertTrue(SkillTreeService.has(p, reward[0]), reward[0] + " is earned at Rank III");
            }
            h.assertTrue(ForceFieldService.blastHold(p) == held + 1, "Tight Seal, earned, holds in a blast a block bigger");
            var tree = SkillCatalog.nodes(POWER).stream().filter(n -> !n.signature()).toList();
            h.assertTrue(tree.stream().filter(SkillCatalog.Node::active).count() == 9, "Nine tree actives besides the Signature");
            h.succeed();
        } finally { clean(p); }
    }
}
