package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Matter Assembly's three actives of December 2026: Felled Span, Round Trip and Breakaway do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MatterAssemblyActivesGameTests {
    /** The last refusal shown to a test player (so a failed cast says why). */
    private static String said = "";

    private static ServerPlayer player(GameTestHelper h, String node) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "matter-actives")) {
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
            @Override public void displayClientMessage(net.minecraft.network.chat.Component text, boolean bar) { said = text.getString(); }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            p.connection = new ServerGamePacketListenerImpl(p.server, connection, p, CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
                @Override public void send(Packet<?> packet) {}
            };
            // A fresh player's spawn protection never ticks away for a fake one: clear it, or no blow lands.
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 2))));
        p.setNoGravity(true); p.setYRot(0); p.setXRot(0); p.setYHeadRot(0); p.setOnGround(true); p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.MATTER_ASSEMBLY_ID).unlock(ModAbilities.MATTER_ASSEMBLY_ID));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.MATTER_ASSEMBLY_ID));
        PlayerProgressionService.setLevel(p, 5);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.MATTER_ASSEMBLY_ID.toString(),
                new SkillTreeData.Build(15, Set.of(node), Map.of())));
        h.getLevel().addNewPlayer(p);
        Matter.fill(p);
        return p;
    }

    private static AbilityUseContext context(ServerPlayer p) { return new AbilityUseContext(p, ModAbilities.MATTER_ASSEMBLY_ID, 5, false); }

    /** A still pillager (zombies burn in a daytime test) with health to spare. */
    private static Mob foe(GameTestHelper h, Vec3 at) {
        Mob mob = EntityType.PILLAGER.create(h.getLevel());
        mob.setNoAi(true); mob.setPersistenceRequired(); mob.setPos(at);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); mob.setHealth(100);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** The test can hurt this foe at all: one point, then healed again. */
    private static void control(GameTestHelper h, ServerPlayer p, Mob foe) {
        foe.invulnerableTime = 0;
        foe.hurt(p.damageSources().playerAttack(p), 1);
        h.assertTrue(foe.getHealth() < foe.getMaxHealth(), "A plain blow lands on the foe (the test can hurt it)");
        foe.setHealth(foe.getMaxHealth()); foe.invulnerableTime = 0;
    }

    private static void done(ServerPlayer p, Entity... others) {
        PowerRules.rewinding(p, false); MatterAssemblyService.forget(p); p.discard();
        for (Entity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "matter.actives.span", timeoutTicks = 100)
    public static void felledSpanTopplesOntoTheFoeYouAimAtAndLiesAsABridge(GameTestHelper h) {
        var p = player(h, "matter_assembly_felled_span");
        var foe = foe(h, p.position().add(0, 0, 4));
        control(h, p, foe);
        int full = Matter.of(p);
        BlockPos base = foe.blockPosition().north();
        h.assertTrue(MatterAssemblyService.canUse(context(p), "matter_assembly_felled_span"), "Felled Span can be cast");
        h.assertTrue(FelledSpan.aim(p, p.getDirection()).equals(base), "It stands in front of the foe she aims at: "
                + FelledSpan.aim(p, p.getDirection()) + " vs " + base + ", matter " + full);
        h.assertTrue(MatterAssemblyService.activate(context(p), "matter_assembly_felled_span"), "Felled Span stands up there (" + said + ")");
        h.assertTrue(FelledSpan.running(p) && !MatterAssemblyService.canUse(context(p), "felled_span"), "One wall falls at a time");
        h.assertTrue(Matter.of(p) == full - AssemblyGeometry.SPAN_ROWS * AssemblyGeometry.SPAN_WIDTH,
                "A full wall takes three Matter a row: " + (full - Matter.of(p)));
        h.assertTrue(MatterAssemblyService.cells(p).isEmpty(), "The standing wall is only drawn: no real block stands in its animation");
        h.runAfterDelay(AssemblyGeometry.SPAN_LAND - 2, () -> h.assertTrue(foe.getHealth() == foe.getMaxHealth(), "Nothing is struck while it stands"));
        h.runAfterDelay(FelledSpan.LAY + 3, () -> {
            try {
                float taken = foe.getMaxHealth() - foe.getHealth();
                h.assertTrue(Math.abs(taken - AssemblyGeometry.spanDamage(5)) < .1F, "The landing strikes it for 4 + level: " + taken);
                var cells = MatterAssemblyService.cells(p);
                h.assertTrue(cells.size() >= AssemblyGeometry.SPAN_ROWS * AssemblyGeometry.SPAN_WIDTH - 2,
                        "The fallen wall lies as real cells (a cell a body still filled is skipped): " + cells.size());
                h.assertTrue(cells.stream().allMatch(c -> c.getY() == base.getY() && c.getZ() > base.getZ() && Math.abs(c.getX() - base.getX()) <= 1),
                        "It lies flat on the strip ahead of where it stood: " + cells + " from " + base);
                h.assertTrue(!FelledSpan.running(p) && MatterAssemblyService.canUse(context(p), "felled_span"), "The run is over and it can be cast again");
                h.succeed();
            } finally { done(p, foe); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "matter.actives.disc", timeoutTicks = 120)
    public static void roundTripCutsOnTheWayOutAndBackThenComesHomeOrIsCalled(GameTestHelper h) {
        var p = player(h, "matter_assembly_round_trip");
        Mob near = foe(h, p.position().add(0, 0, 3)), far = foe(h, p.position().add(0, 0, 7));
        control(h, p, near);
        int full = Matter.of(p);
        float pass = AssemblyGeometry.discDamage(5);
        h.assertTrue(MatterAssemblyService.activate(context(p), "matter_assembly_round_trip"), "Round Trip throws its disc");
        h.assertTrue(RoundTrip.out(p) && Matter.of(p) == full - AssemblyGeometry.DISC_MATTER, "The disc is out, carrying two Matter");
        h.runAfterDelay(40, () -> {
            float a = near.getMaxHealth() - near.getHealth(), b = far.getMaxHealth() - far.getHealth();
            h.assertTrue(Math.abs(a - 2 * pass) < .1F && Math.abs(b - 2 * pass) < .1F,
                    "Both foes on the line are cut once out and once back: " + a + " and " + b + " (a pass is " + pass + ")");
            h.assertTrue(!RoundTrip.out(p) && Matter.of(p) == full, "It came home and its Matter rejoined the orbit: " + Matter.of(p) + " of " + full);
            h.assertTrue(!MatterAssemblyService.followUp(context(p), "round_trip"), "With no disc out, a press is a fresh throw, not a recall");
            // Thrown again and called straight back: it turns at once and is home long before a full trip.
            near.setHealth(near.getMaxHealth()); far.setHealth(far.getMaxHealth());
            h.assertTrue(MatterAssemblyService.activate(context(p), "round_trip") && MatterAssemblyService.followUp(context(p), "round_trip"),
                    "Pressing again calls the disc home, for nothing");
        });
        h.runAfterDelay(47, () -> {
            try {
                h.assertTrue(!RoundTrip.out(p), "Called back, it is caught within a few ticks");
                h.assertTrue(far.getHealth() == far.getMaxHealth(), "It never reached the far foe");
                h.succeed();
            } finally { done(p, near, far); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "matter.actives.brace", timeoutTicks = 80)
    public static void breakawayPlatesHalveABlowAndBurstAtTheStriker(GameTestHelper h) {
        var p = player(h, "matter_assembly_breakaway");
        var brute = foe(h, p.position().add(0, 0, 2));
        control(h, p, brute);
        // Unguarded, a blow costs her this much (difficulty scales a mob's blow on a player).
        p.invulnerableTime = 0;
        p.hurt(p.damageSources().mobAttack(brute), 6);
        float plain = p.getMaxHealth() - p.getHealth();
        h.assertTrue(plain > 0, "Unguarded, a blow lands on her");
        p.setHealth(p.getMaxHealth());
        int full = Matter.of(p);
        h.assertTrue(MatterAssemblyService.activate(context(p), "matter_assembly_breakaway"), "With no friend in her aim, Breakaway plates herself");
        h.assertTrue(Breakaway.plates(p) == AssemblyGeometry.BRACE_PLATES && Matter.of(p) == full - AssemblyGeometry.BRACE_PLATES,
                "Four plates, a Matter each: " + Breakaway.plates(p));
        h.runAfterDelay(1, () -> {
            // Before its plate lands, a blow still lands in full.
            p.invulnerableTime = 0; float before = p.getHealth();
            p.hurt(p.damageSources().mobAttack(brute), 6);
            h.assertTrue(Math.abs((before - p.getHealth()) - plain) < .05F && Breakaway.plates(p) == AssemblyGeometry.BRACE_PLATES,
                    "A plate guards only once it has landed: " + (before - p.getHealth()));
            p.setHealth(p.getMaxHealth());
        });
        h.runAfterDelay((int) AssemblyGeometry.braceArrival(AssemblyGeometry.BRACE_PLATES - 1) + 2, () -> {
            try {
                p.invulnerableTime = 0; float before = p.getHealth();
                p.hurt(p.damageSources().mobAttack(brute), 6);
                float taken = before - p.getHealth();
                h.assertTrue(Math.abs(taken - plain * AssemblyGeometry.BRACE_TAKEN) < .05F, "A plate takes half the blow: " + taken + " of " + plain);
                h.assertTrue(Breakaway.plates(p) == AssemblyGeometry.BRACE_PLATES - 1, "and breaks: " + Breakaway.plates(p) + " left");
                float spall = brute.getMaxHealth() - brute.getHealth();
                h.assertTrue(Math.abs(spall - AssemblyGeometry.spallDamage(5)) < .1F, "It bursts at the striker for 2 + half the level: " + spall);
                int matter = Matter.of(p);
                h.assertTrue(MatterAssemblyService.dismantle(p) && Breakaway.plates(p) == 0, "Taking things apart takes the plates off");
                h.assertTrue(Matter.of(p) == matter + AssemblyGeometry.BRACE_PLATES - 1, "and the three plates left fly home as Matter: " + Matter.of(p));
                h.succeed();
            } finally { done(p, brute); }
        });
    }
}
