package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.absorption.AbsorptionGameTests;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.guynorman.GuyKite.Said;
import com.jayptucker.heroesevolved.reborn.KiteGeometry;
import com.jayptucker.heroesevolved.reborn.KiteGeometry.Comes;
import com.jayptucker.heroesevolved.reborn.KiteGeometry.Goes;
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
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Guynorman at the third mast, without a mast: what makes him let go of its light, and what doesn't. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GuyKiteGameTests {
    private GuyKiteGameTests() {}

    /** A light that writes down what is asked of it. */
    private static final class Lamp implements GuyKite.Light {
        final List<Said> said = new ArrayList<>();
        boolean carried, free;
        @Override public void says(Said what) { said.add(what); }
        @Override public void carried(ServerPlayer p) { carried = true; }
        @Override public void free() { free = true; }
    }
    private interface Runs { void run(GuyFight f, Lamp lamp, ServerPlayer p, Vec3 foot); }

    /** He stands on open stone, eight blocks from the foot of what would be the mast, and {@code p} is well out of his way. */
    private static void yard(GameTestHelper h, int x, String name, @Nullable Vec3 fist, Runs run) {
        ServerLevel level = h.getLevel();
        BlockPos middle = new BlockPos(x, -40, 19_900);
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(middle), 2).toList();
        chunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-26, -1, -26), middle.offset(26, -1, 26))) level.setBlock(at, Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-26, 0, -26), middle.offset(26, 7, 26))) if (!level.getBlockState(at).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        ServerPlayer p = AbsorptionGameTests.player(h, name);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
        p.setHealth(60);
        Lamp lamp = new Lamp();
        try {
            Vec3 at = Vec3.atBottomCenterOf(middle), foot = at.add(0, 0, 8);
            p.setPos(at.add(0, 0, 21));
            GuyFight f = GuyFight.winds(level, at, fist == null ? null : at.add(fist), foot, List.of(p), lamp);
            h.assertTrue(f != null && f.kite() != null && f.him() != null, "He is there");
            run.run(f, lamp, p, foot);
        } finally {
            GuyFight.stop();
            p.discard();
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
        }
        h.succeed();
    }
    private static void steps(GuyFight f, int n) { for (int i = 0; i < n; i++) { f.ahead++; f.step(); } }
    /** Until he has it in his hands, for {@code n} ticks at the most, with {@code p} kept alive and away. */
    private static boolean has(GuyFight f, ServerPlayer p, Vec3 foot, int n) {
        for (int i = 0; i < n && !f.kite().has(); i++) { p.setHealth(60); p.setPos(foot.add(0, 0, 13)); steps(f, 1); }
        return f.kite().has();
    }
    private static void hit(GuyFight f, ServerPlayer p, float amount) { f.him().invulnerableTime = 0; f.him().hurt(p.damageSources().playerAttack(p), amount); }

    /** Nobody stops him: he has all of it, finds nobody on the end, is spent for it, and begins again. */
    @GameTest(template = "rewind_empty", batch = "guynorman.winds", timeoutTicks = 200)
    public static void heWindsItInAndNobodyIsThere(GameTestHelper h) {
        yard(h, 24_600, "guy-winds", null, (f, lamp, p, foot) -> {
            h.assertTrue(has(f, p, foot, 700) && lamp.said.equals(List.of(Said.COMES)), "He goes to it and takes it: " + f.act() + ", " + lamp.said);
            steps(f, GuyGeometry.WINDS);
            h.assertTrue(lamp.said.contains(Said.NOBODY) && f.kite().grips() == GuyGeometry.GRIPS && f.act() == GuyAct.SPENT, "Nobody is on the end: " + f.act() + ", " + lamp.said);
            h.assertTrue(has(f, p, foot, 1400), "And he begins again: " + f.act());
        });
    }

    /** Hit with his hands full he lets go, once for each hold he had of it; hit any other time he doesn't, and none of it gets him down. */
    @GameTest(template = "rewind_empty", batch = "guynorman.letsgo", timeoutTicks = 200)
    public static void hittingHimWithHisHandsFullMakesHimLetGo(GameTestHelper h) {
        yard(h, 24_800, "guy-lets", null, (f, lamp, p, foot) -> {
            steps(f, 5);
            for (int i = 0; i < 30; i++) hit(f, p, 40);
            h.assertTrue(f.kite().grips() == GuyGeometry.GRIPS && f.him().isAlive() && f.part() == 1, "With nothing in his hands there is nothing to let go of: " + f.kite().grips());
            for (int left = GuyGeometry.GRIPS - 1; left >= 0; left--) {
                h.assertTrue(has(f, p, foot, 1400), "He has it again: " + f.act() + " at " + f.him().position());
                float before = f.kite().hold();
                hit(f, p, GuyGeometry.GRIP * .3F);
                h.assertTrue(f.kite().hold() < before && f.kite().grips() == left + 1, "It slips: " + before + " to " + f.kite().hold());
                // (A second of anybody's blows only counts for so much, as in the rest of his fight.)
                for (int i = 0; i < GuyGeometry.WINDS / 10 && f.kite().grips() > left; i++) { p.setHealth(60); steps(f, 8); hit(f, p, GuyGeometry.GRIP * .3F); }
                h.assertTrue(f.kite().grips() == left && f.act() == GuyAct.DROPPED && lamp.free == (left == 0), "And is gone: " + f.kite().grips() + ", " + f.act() + ", " + lamp.free);
            }
            h.assertTrue(lamp.said.equals(List.of(Said.COMES, Said.NEARLY, Said.ONLY_UP_THERE)), "What he says of it: " + lamp.said);
        });
    }

    /** A power at the foot of the mast goes into the light and pulls; from across the yard it does nothing to it. */
    @GameTest(template = "rewind_empty", batch = "guynorman.pulls", timeoutTicks = 200)
    public static void aPowerAtItsFootPullsItBack(GameTestHelper h) {
        yard(h, 25_000, "guy-pulls", null, (f, lamp, p, foot) -> {
            h.assertTrue(!GuyFight.used(p, 30), "He hasn't got it yet");
            h.assertTrue(has(f, p, foot, 700), "He takes it: " + f.act());
            h.assertTrue(!GuyFight.used(p, 30) && f.kite().hold() == 1, "Not from over there");
            p.setPos(foot.add(1, 0, 1));
            int uses = 0;
            while (uses < 60 && f.kite().grips() == GuyGeometry.GRIPS) { h.assertTrue(GuyFight.used(p, 25), "At its foot it goes into the light"); uses++; }
            h.assertTrue(f.kite().grips() == GuyGeometry.GRIPS - 1 && uses >= 3, "Pulled out of his hand: " + uses);
        });
    }

    /** He comes with a fist down that comes down again, and whoever goes down to him is carried clear. */
    @GameTest(template = "rewind_empty", batch = "guynorman.again", timeoutTicks = 200)
    public static void whatHeCameWithComesDownAgain(GameTestHelper h) {
        yard(h, 25_200, "guy-again", new Vec3(5, 0, 0), (f, lamp, p, foot) -> {
            h.assertTrue(!f.things().isEmpty(), "His fist hangs where it landed");
            boolean closes = false;
            for (int i = 0; i < 200 && !closes; i++) { steps(f, 1); closes = f.act() == GuyAct.CLOSE; }
            h.assertTrue(closes, "The first thing he does is close his hand on it: " + f.act());
            p.setHealth(1);
            p.invulnerableTime = 0;
            h.assertTrue(CommonHooks.onLivingDeath(p, p.damageSources().mobAttack(f.him())) && lamp.carried, "Somebody drags them clear");
        });
    }

    /** Both films: everything in them comes after what it answers, and no line comes up over somebody else's. */
    @GameTest(template = "rewind_empty", batch = "guynorman.kitefilms", timeoutTicks = 40)
    public static void theTwoFilmsAtTheMastKeepTheirOrder(GameTestHelper h) {
        for (boolean goes : new boolean[] {false, true}) {
            List<KiteGeometry.Line> film = KiteGeometry.lines(goes);
            for (int i = 1; i < film.size(); i++) {
                KiteGeometry.Line was = film.get(i - 1), is = film.get(i);
                h.assertTrue(is.at() > was.said(), "\"" + is.text() + "\" (" + is.at() + ") waits for the one before it (" + was.said() + ")");
            }
            h.assertTrue(film.getLast().said() <= KiteGeometry.end(goes), "The last is all out by the end: " + film.getLast().said() + " of " + KiteGeometry.end(goes));
        }
        int[][] beats = {{0, Comes.UP, Comes.SHAKES, Comes.HAND, Comes.WINDS, Comes.FROM, Comes.ENDS, Comes.SEES, Comes.FALLS, Comes.END}, {0, Goes.FREE, Goes.SKY, Goes.LEANS, Goes.LEANT, Goes.FACE, Goes.WALKS, Goes.FAR, Goes.BLACK, Goes.END}};
        for (int[] film : beats) for (int i = 1; i < film.length; i++) h.assertTrue(film[i] > film[i - 1], "Beat " + i + ": " + film[i - 1] + ", " + film[i]);
        h.assertTrue(Comes.wound(Comes.WINDS) == 0 && Comes.wound(Comes.ENDS) == 1 && Comes.held(Comes.SHAKES) == 0 && Comes.held(Comes.WINDS) == 1 && Goes.held(Goes.SKY) == 0 && Goes.leans(Goes.FACE) == 1, "It is where they say it is");
        h.succeed();
    }
}
