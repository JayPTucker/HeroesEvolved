package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.absorption.AbsorptionGameTests;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Guynorman on the last night, without a Noonday: what the shield over him is to him. The night itself is {@code reborn/LastNightGameTests}. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GuyNightGameTests {
    private GuyNightGameTests() {}

    /** A shield that has grown as often as a test says, and writes down what is asked of it. */
    private static final class Shield implements GuyNight.Shield {
        int grown, carried, climbs, beaten, lets, wound;
        @Override public boolean open(int part) { return grown >= part; }
        @Override public void carried(ServerPlayer p) { carried++; }
        @Override public void climbs() { climbs++; }
        @Override public void beaten() { beaten++; }
        @Override public void lets(boolean all) { if (all) wound++; else lets++; }
    }
    private interface Runs { void run(GuyFight f, Shield shield, ServerPlayer p, Vec3 centre); }

    /** He stands on open stone under a mirror sixteen blocks away and thirty up, and {@code p} is out of his way. */
    private static void yard(GameTestHelper h, int x, String name, int part, Runs run) {
        ServerLevel level = h.getLevel();
        BlockPos middle = new BlockPos(x, -40, 20_300);
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(middle), 2).toList();
        chunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-26, -1, -26), middle.offset(26, -1, 26))) level.setBlock(at, Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-26, 0, -26), middle.offset(26, 7, 26))) if (!level.getBlockState(at).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        ServerPlayer p = AbsorptionGameTests.player(h, name);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
        p.setHealth(60);
        Shield shield = new Shield();
        try {
            Vec3 at = Vec3.atBottomCenterOf(middle);
            p.setPos(at.add(0, 0, 21));
            GuyFight f = GuyFight.lastNight(level, at, at.add(0, 30, -16), List.of(p), part, shield);
            h.assertTrue(f != null && f.night() != null && f.him() != null && f.part() == part, "He is there, as far along as he was: " + (f == null ? null : f.part()));
            run.run(f, shield, p, at);
        } finally {
            GuyFight.stop();
            p.discard();
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
        }
        h.succeed();
    }
    private static void steps(GuyFight f, int n) { for (int i = 0; i < n; i++) { f.ahead++; f.step(); } }
    /** Until he has a ribbon in his hand, for {@code n} ticks at the most, with {@code p} kept whole and out of his reach. */
    private static boolean has(GuyFight f, ServerPlayer p, Vec3 out, int n) {
        for (int i = 0; i < n && !f.night().has(); i++) { p.setHealth(60); p.setPos(out); steps(f, 1); }
        return f.night().has();
    }
    /** {@code p} hits him with as much as counts, for as long as it takes to be at the end of the part he is in. */
    private static void wear(GuyFight f, ServerPlayer p, int blows) {
        for (int i = 0; i < blows; i++) {
            GuyFight.waits(1_000);
            p.setHealth(60);
            p.setPos(f.him().position().add(0, 0, 3));
            f.him().invulnerableTime = 0;
            f.him().hurt(p.damageSources().playerAttack(p), 200);
            steps(f, 21);
        }
    }

    /** However hard he is hit he doesn't get past a part of his before the shield has grown; once it has, one more blow is enough. */
    @GameTest(template = "rewind_empty", batch = "guynorman.night.gate", timeoutTicks = 200)
    public static void heStaysWhereHeIsUntilTheShieldGrows(GameTestHelper h) {
        yard(h, 26_000, "guy-gate", 1, (f, shield, p, at) -> {
            float max = f.him().getMaxHealth();
            wear(f, p, 60);
            h.assertTrue(f.part() == 1 && Math.abs(f.him().getHealth() - max * GuyGeometry.PART_TWO) < 1, "Not past his first: part " + f.part() + ", " + f.him().getHealth() + " of " + max);
            shield.grown = 1;
            f.dark();
            h.assertTrue(f.act() == GuyAct.DARK, "It goes dark in him: " + f.act());
            wear(f, p, 1);
            h.assertTrue(f.part() == 2, "And one more takes him on");
            wear(f, p, 60);
            h.assertTrue(f.part() == 2 && shield.climbs == 0 && Math.abs(f.him().getHealth() - max * GuyGeometry.PART_THREE) < 1, "Not past his second: " + f.him().getHealth());
            shield.grown = 2;
            wear(f, p, 1);
            h.assertTrue(shield.climbs > 0 && shield.beaten == 0, "Then the arm has had enough of the yard: " + shield.climbs);
            Vec3 up = at.add(8, 0, 0);
            f.aside(true);
            h.assertTrue(f.him().isInvisible() && f.things().isEmpty(), "Nobody sees him here while a film has him");
            f.aside(false);
            f.up(up, up.add(1, 0, 0), up.add(6, 1, 0));
            h.assertTrue(f.part() == 3 && !f.him().isInvisible() && f.centre().equals(up) && f.lit(), "He is up there: part " + f.part());
            wear(f, p, 60);
            h.assertTrue(shield.beaten == 0 && f.him().isAlive() && Math.abs(f.him().getHealth() - max * GuyGeometry.ENDS) < 1, "Not beaten under two thirds of a shield: " + f.him().getHealth());
            shield.grown = 3;
            wear(f, p, 1);
            h.assertTrue(shield.beaten > 0 && f.him().isAlive(), "And then he is, and nobody has killed him");
        });
    }

    /** He takes hold of a ribbon; hit hard enough he lets go of it, left alone he has all of it, and it is a while before it is up again. */
    @GameTest(template = "rewind_empty", batch = "guynorman.night.ribbon", timeoutTicks = 200)
    public static void heLetsGoOfARibbonForABlow(GameTestHelper h) {
        yard(h, 26_200, "guy-ribbon", 1, (f, shield, p, at) -> {
            Vec3 out = at.add(0, 0, 21);
            h.assertTrue(!has(f, p, out, GuyNight.FIRST - 40), "Not at once");
            h.assertTrue(has(f, p, out, 2_000) && f.act() == GuyAct.WINDS && f.night().hold() == 1, "He takes one: " + f.act());
            float health = f.him().getHealth();
            for (int i = 0; i < 40 && f.night().has(); i++) { f.him().invulnerableTime = 0; p.setHealth(60); p.setPos(f.him().position().add(0, 0, 4)); f.him().hurt(p.damageSources().playerAttack(p), 30); steps(f, 4); }
            h.assertTrue(!f.night().has() && shield.lets == 1 && shield.wound == 0 && f.act().open(), "He lets go, and stands there: " + f.act() + ", " + shield.lets);
            h.assertTrue(f.him().getHealth() < health, "And it hurts him all the while: " + health + ", " + f.him().getHealth());
            h.assertTrue(has(f, p, out, 3_000), "He goes for another");
            for (int i = 0; i < GuyGeometry.WINDS + 5 && shield.wound == 0; i++) { p.setHealth(60); p.setPos(out); steps(f, 1); }
            h.assertTrue(shield.wound == 1 && f.night().has() && f.night().hold() == 0, "Left alone he has all of it, and it stays down");
            steps(f, GuyNight.DOWN + 2);
            h.assertTrue(!f.night().has(), "for a while");
            // And when it grows it is out of his hand whatever he is doing.
            h.assertTrue(has(f, p, out, 4_000), "Again");
            f.dark();
            h.assertTrue(!f.night().has() && f.act() == GuyAct.DARK && shield.lets == 2, "The shield takes it from him: " + f.act());
        });
    }

    /** Nobody dies of him: whoever would have is somebody else's to carry. And there is a word for where he is with it. */
    @GameTest(template = "rewind_empty", batch = "guynorman.night.carried", timeoutTicks = 200)
    public static void nobodyDiesOfHimTonight(GameTestHelper h) {
        yard(h, 26_400, "guy-carried", 2, (f, shield, p, at) -> {
            p.setHealth(1);
            p.invulnerableTime = 0;
            h.assertTrue(CommonHooks.onLivingDeath(p, p.damageSources().mobAttack(f.him())) && shield.carried == 1, "Carried off");
            h.assertTrue(GuyFight.status().contains("part 2") && GuyFight.status().contains("shield"), "The console knows what he waits for: " + GuyFight.status());
        });
    }
}
