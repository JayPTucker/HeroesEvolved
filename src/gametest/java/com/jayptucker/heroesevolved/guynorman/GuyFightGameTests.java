package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.absorption.AbsorptionGameTests;
import com.jayptucker.heroesevolved.combat.BossBars;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.duplication.DupFixtures;
import com.jayptucker.heroesevolved.guynorman.GuyThing.Kind;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.BiConsumer;

/** Guynorman's fight (docs/guynorman.md): what he breaks he breaks twice, what each blade is for, and what everybody can do about it. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GuyFightGameTests {
    private GuyFightGameTests() {}

    private static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer p = AbsorptionGameTests.player(h, name);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        var full = p.getAttribute(Attributes.MAX_HEALTH);
        if (full != null) full.setBaseValue(60);
        return p;
    }

    /** A stone yard far from any other test's, him in the middle of it facing south, and {@code p} in front of him. */
    private static void yard(GameTestHelper h, int x, String name, BiConsumer<GuyFight, ServerPlayer> run) {
        ServerLevel level = h.getLevel();
        BlockPos middle = new BlockPos(x, -40, 19_600);
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(middle), 2).toList();
        chunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-22, -1, -22), middle.offset(22, -1, 22))) level.setBlock(at, Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-22, 0, -22), middle.offset(22, 7, 22))) if (!level.getBlockState(at).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        ServerPlayer p = player(h, name);
        try {
            Vec3 at = Vec3.atBottomCenterOf(middle);
            p.setPos(at.add(0, 0, 4));
            GuyFight f = GuyFight.begin(level, at, List.of(p));
            h.assertTrue(f != null && f.him() != null && f.fighters().contains(p), "He stands there, and they are in it");
            GuyFight.waits(1_000_000);
            put(f, p, 4, 0);
            run.accept(f, p);
        } finally {
            GuyFight.stop();
            p.discard();
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
        }
        h.succeed();
    }
    /** {@code n} ticks of it. He does only what a test tells him to. */
    private static void steps(GuyFight f, int n) { for (int i = 0; i < n; i++) { if (f.act() == GuyAct.STAND) f.rest = 1_000; f.ahead++; f.step(); } }
    /** {@code p}, whole again, so far in front of him and to his right; he looks south. */
    private static void put(GuyFight f, ServerPlayer p, double ahead, double right) {
        f.free(p);
        f.him().face(0);
        Vec3 at = GuyGeometry.ahead(f.him().position(), 0, ahead, right);
        p.setPos(at);
        p.setDeltaMovement(Vec3.ZERO);
        p.invulnerableTime = 0;
        p.setHealth(p.getMaxHealth());
        p.clearFire();
    }
    private static void cast(GameTestHelper h, GuyFight f, GuyAct act) {
        GuyMoves.lets(f);
        f.rests();
        h.assertTrue(GuyFight.castNow(act), "He starts " + act);
        GuyFight.waits(1_000_000);
    }
    private static void power(ServerPlayer p, ResourceLocation id) { p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(id)); }
    private static float lost(ServerPlayer p) { float was = p.getMaxHealth() - p.getHealth(); p.setHealth(p.getMaxHealth()); p.invulnerableTime = 0; return was; }
    private static GuyThing first(GuyFight f, Kind kind) { return f.things().stream().filter(t -> t.kind() == kind).findFirst().orElse(null); }
    private static List<GuyPiece> pieces(GuyFight f, GuyPiece.Of of) { return f.pieces().stream().filter(p -> p.of() == of).toList(); }
    private static void breaks(GuyPiece piece, ServerPlayer by) { for (int i = 0; i < 40 && !piece.isRemoved(); i++) { piece.invulnerableTime = 0; piece.hurt(by.damageSources().playerAttack(by), 20); } }

    // ------------------------------------------------------------------

    /** The fist lands where the mark was, stays there, and lands again when his hand closes: harder, on whoever went back too soon. */
    @GameTest(template = "rewind_empty", batch = "guynorman.twice", timeoutTicks = 100)
    public static void whatHeBreaksHeBreaksTwice(GameTestHelper h) {
        yard(h, 21_000, "guy-twice", (f, p) -> {
            cast(h, f, GuyAct.SLAM);
            int lands = f.windup();
            steps(f, 4);
            GuyThing blow = first(f, Kind.BLOW);
            h.assertTrue(blow != null && blow.at().distanceTo(p.position()) < GuyGeometry.SLAM, "It is marked where they stood: " + blow);
            Vec3 there = p.position();
            steps(f, lands - 4 - 1);
            h.assertTrue(lost(p) == 0, "Nothing before it lands");
            steps(f, 2);
            float once = lost(p);
            h.assertTrue(once >= 6, "Standing in it: " + once);
            put(f, p, 9, 6);
            steps(f, 60);
            h.assertTrue(f.act() == GuyAct.STAND && GuyMoves.hangs(f, first(f, Kind.BLOW)) && pieces(f, GuyPiece.Of.FIST).size() == 1, "It is still up there, and can be struck");
            cast(h, f, GuyAct.CLOSE);
            f.free(p);
            p.setPos(there);
            steps(f, f.windup() + 2);
            float twice = lost(p);
            h.assertTrue(twice > once, "The second time is worse: " + once + ", " + twice);
            steps(f, GuyGeometry.BROKEN_GROUND + 30);
            h.assertTrue(f.things().isEmpty() && pieces(f, GuyPiece.Of.FIST).isEmpty(), "and then the ground is only ground: " + f.things());
            // From aside: neither of them.
            put(f, p, 4, 0);
            cast(h, f, GuyAct.SLAM);
            steps(f, 6);
            Vec3 at = f.him().position();
            p.setPos(at.add(10, 0, 0));
            steps(f, f.windup());
            h.assertTrue(lost(p) == 0, "Whoever moved is where it isn't");
            // The fist in the air, broken: it doesn't land again.
            steps(f, 40);
            GuyPiece fist = pieces(f, GuyPiece.Of.FIST).getFirst();
            breaks(fist, p);
            h.assertTrue(!fist.isRemoved(), "Nobody without a power can");
            power(p, NewPowers.ENTROPY);
            breaks(fist, p);
            steps(f, 2);
            h.assertTrue(first(f, Kind.BLOW) == null || first(f, Kind.BLOW).over() != 0, "Broken, it has come to nothing");
        });
    }

    /** The sweep goes round him the one way and comes back the other; close in, or over it, is out of it. */
    @GameTest(template = "rewind_empty", batch = "guynorman.sweep", timeoutTicks = 100)
    public static void theSweepComesBack(GameTestHelper h) {
        yard(h, 21_100, "guy-sweep", (f, p) -> {
            put(f, p, GuyGeometry.SWEEP_MID, 0);
            cast(h, f, GuyAct.SWEEP);
            steps(f, f.windup() + 12);
            h.assertTrue(lost(p) >= 5, "In its way");
            put(f, p, 9, 0);
            steps(f, 16);
            p.setPos(GuyGeometry.ahead(f.him().position(), f.him().getYRot(), GuyGeometry.SWEEP_MID, 0));
            steps(f, 40);
            h.assertTrue(lost(p) >= 5, "and on its way back");
            steps(f, 120);
            put(f, p, 2, 0);
            cast(h, f, GuyAct.SWEEP);
            steps(f, f.windup() + 12);
            h.assertTrue(lost(p) == 0, "Under his arm it goes over them");
        });
    }

    /** Broken while it is lit, a blade is out of him for good, and what it was for goes off in his own arm. */
    @GameTest(template = "rewind_empty", batch = "guynorman.blades", timeoutTicks = 200)
    public static void aLitBladeCanBeBroken(GameTestHelper h) {
        yard(h, 21_200, "guy-blades", (f, p) -> {
            for (GuyAct act : List.of(GuyAct.YARD, GuyAct.RODS, GuyAct.COLD, GuyAct.SLAM)) {
                put(f, p, 5, 0);
                cast(h, f, act);
                steps(f, GuyGeometry.LIGHTS + 3);
                List<GuyPiece> lit = pieces(f, GuyPiece.Of.BLADE);
                h.assertTrue(lit.size() == 1 && lit.getFirst().blade() == act.blade, act + " lights " + act.blade + ": " + lit);
                float before = f.him().getHealth();
                breaks(lit.getFirst(), p);
                h.assertTrue(f.gone(act.blade) && f.act() == GuyAct.BROKEN && f.him().getHealth() < before && f.him().broke() == act.blade, "Broken in " + act + ": " + f.act());
                h.assertTrue(f.act().open() && pieces(f, GuyPiece.Of.BLADE).isEmpty(), "He is open, and nothing is lit");
                steps(f, GuyAct.BROKEN.length + 2);
                h.assertTrue(f.act() == GuyAct.STAND, "He gets over it: " + f.act());
            }
            for (int i = 0; i < 60; i++) { GuyAct next = GuyMoves.choose(f, p); h.assertTrue(next == null || next.blade == null || !f.gone(next.blade) || next == GuyAct.SLAM || next == GuyAct.SWEEP, "Without its blade he has no " + next); steps(f, 1); }
            // Without the one that stops time he strikes all the same, and nothing of it stays.
            put(f, p, 4, 0);
            cast(h, f, GuyAct.SLAM);
            steps(f, f.windup() + 20);
            h.assertTrue(lost(p) >= 6 && !GuyMoves.hangs(f, first(f, Kind.BLOW)) && pieces(f, GuyPiece.Of.FIST).isEmpty(), "It lands once");
            h.assertTrue(GuyFight.status().contains("blades left: heal") && !GuyFight.breakNow(GuyBlade.TIME), GuyFight.status());
        });
    }

    /** Four blades and a circuit: whoever is between them when it closes is held and hurt; a gap in it goes back up his arm. */
    @GameTest(template = "rewind_empty", batch = "guynorman.rods", timeoutTicks = 200)
    public static void aCircuitWithAGapInIt(GameTestHelper h) {
        yard(h, 21_300, "guy-rods", (f, p) -> {
            put(f, p, 5, 0);
            cast(h, f, GuyAct.RODS);
            steps(f, f.windup() - 2);
            h.assertTrue(pieces(f, GuyPiece.Of.ROD).size() == GuyGeometry.RODS && lost(p) < 8, "They all stand: " + pieces(f, GuyPiece.Of.ROD).size());
            Vec3 middle = first(f, Kind.RODS).at();
            p.setPos(middle);
            steps(f, 4);
            h.assertTrue(lost(p) >= 6 && f.held(p), "Between them as it closes");
            steps(f, 100);
            h.assertTrue(!f.held(p) && f.act() == GuyAct.STAND, "It lets go of them: " + f.act());
            put(f, p, 5, 0);
            cast(h, f, GuyAct.RODS);
            steps(f, f.windup() / 2);
            float before = f.him().getHealth();
            breaks(pieces(f, GuyPiece.Of.ROD).getFirst(), p);
            p.setPos(first(f, Kind.RODS).at());
            steps(f, f.windup() / 2 + 4);
            h.assertTrue(f.act() == GuyAct.SHOCKED && lost(p) < 8 && f.him().getHealth() < before, "One of them down, it goes back up his arm: " + f.act());
        });
    }

    /** The arm comes open every quarter. Left alone it knits and is bigger; with something in it, it can't, and everything hurts him more. */
    @GameTest(template = "rewind_empty", batch = "guynorman.split", timeoutTicks = 200)
    public static void theSplitWantsSomethingInIt(GameTestHelper h) {
        yard(h, 21_400, "guy-split", (f, p) -> {
            float full = f.him().getMaxHealth(), size = f.him().size();
            int blows = 0;
            while (f.act() != GuyAct.SPLIT && blows++ < 400) { f.him().hurt(p.damageSources().playerAttack(p), 500); steps(f, 5); }
            h.assertTrue(f.act() == GuyAct.SPLIT && Math.abs(f.him().getHealth() - full * GuyGeometry.SPLITS[0]) <= full * GuyGeometry.HIT_CAP + 1 && blows > 3, "At three quarters it opens, and nobody takes him there at a blow: " + f.him().getHealth() + " after " + blows);
            h.assertTrue(f.him().lock() == BossLocks.Lock.WEAK_POINT, "Any power has an answer to it");
            float open = f.him().getHealth();
            steps(f, GuyGeometry.SPLIT_SHUT + 40);
            h.assertTrue(f.him().size() > size && f.him().getHealth() > open, "Left alone he is bigger, and has some of it back: " + f.him().size());
            size = f.him().size();
            steps(f, 40);
            GuyFight.castNow(GuyAct.SPLIT);
            steps(f, 20);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_BARS, 2));
            f.him().interact(p, InteractionHand.MAIN_HAND);
            h.assertTrue(f.act() == GuyAct.WEDGED && p.getMainHandItem().getCount() == 1, "A bar from the yard holds it: " + f.act());
            float before = f.him().getHealth();
            steps(f, 25);
            f.him().hurt(p.damageSources().playerAttack(p), 10);
            float took = before - f.him().getHealth();
            h.assertTrue(took >= 10 * GuyGeometry.PLAIN * GuyGeometry.DOUBLE - .01F, "and everything in there counts double: " + took);
            steps(f, GuyGeometry.WEDGED + 4);
            h.assertTrue(f.him().size() == size && f.act() != GuyAct.GROW, "It didn't grow");
        });
    }

    /** What one power can do to him that another can't: the split under slowed light, his own fist sent back, the yard dropped by weight, the sweep turned, a blow dodged. */
    @GameTest(template = "rewind_empty", batch = "guynorman.answers", timeoutTicks = 200)
    public static void whatOnePowerCanDoToHim(GameTestHelper h) {
        yard(h, 21_700, "guy-answers", (f, p) -> {
            // Slowed light on the split: it is still open long after it would have closed.
            GuyFight.castNow(GuyAct.SPLIT);
            steps(f, 10);
            power(p, NewPowers.REDSHIFT);
            f.him().hurt(p.damageSources().playerAttack(p), 4);
            h.assertTrue(f.act() == GuyAct.SPLIT, "It isn't wedged by that");
            steps(f, 2 * GuyGeometry.SPLIT_CLOSES);
            h.assertTrue(f.act() == GuyAct.SPLIT, "It closes slowly: " + f.act());
            steps(f, 2 * GuyGeometry.SPLIT_CLOSES);
            h.assertTrue(f.act() != GuyAct.SPLIT, "and it does close");
            steps(f, 60);
            // Two blows with weight behind them wedge it.
            power(p, NewPowers.HEAVYWEIGHT);
            GuyFight.castNow(GuyAct.SPLIT);
            steps(f, 10);
            for (int i = 0; i < 2; i++) f.him().hurt(p.damageSources().playerAttack(p), 4);
            h.assertTrue(f.act() == GuyAct.WEDGED, "Weighed open: " + f.act());
            steps(f, GuyGeometry.WEDGED + 2);
            // and one drops the yard on him.
            put(f, p, 6, 0);
            cast(h, f, GuyAct.YARD);
            steps(f, f.windup() + 6);
            float before = f.him().getHealth();
            f.him().hurt(p.damageSources().playerAttack(p), 16);
            h.assertTrue(f.act() == GuyAct.DROPPED && f.him().getHealth() < before - 20, "The yard is down on him: " + f.act());
            steps(f, GuyAct.DROPPED.length + 2);
            // A fist that hangs goes through a cut, and back at him.
            power(p, NewPowers.WORLDWALKING);
            put(f, p, 4, 0);
            cast(h, f, GuyAct.SLAM);
            steps(f, 4);
            p.setPos(f.him().position().add(9, 0, 0));
            steps(f, f.windup() + 30);
            breaks(pieces(f, GuyPiece.Of.FIST).getFirst(), p);
            h.assertTrue(f.things().stream().anyMatch(t -> t.kind() == Kind.FIST && t.seed() == 1), "It is on its way: " + f.things());
            before = f.him().getHealth();
            steps(f, GuyGeometry.SENT + 1);
            h.assertTrue(f.him().getHealth() < before - f.him().getMaxHealth() * GuyGeometry.FIST_COSTS * .9F && lost(p) == 0, "It hits him, and only him");
            // A power used as it lands.
            put(f, p, 4, 0);
            cast(h, f, GuyAct.SLAM);
            steps(f, f.windup() - 1);
            BossLocks.markUsed(p);
            steps(f, 3);
            h.assertTrue(lost(p) == 0, "Out from under it");
            power(p, NewPowers.AURORA);
            steps(f, 60);
            put(f, p, GuyGeometry.SWEEP_MID, 0);
            cast(h, f, GuyAct.SWEEP);
            steps(f, f.windup());
            BossLocks.markUsed(p);
            steps(f, 9);
            GuyThing cut = first(f, Kind.SWEEP);
            h.assertTrue(lost(p) == 0 && (cut == null || cut.over() != 0), "Turned aside, it doesn't come back: " + cut);
        });
    }

    /** He can't tell what isn't there from what is: one blow at each lie, and what falls out of the air goes after any of a Duplicator. */
    @GameTest(template = "rewind_empty", batch = "guynorman.fooled", timeoutTicks = 200)
    public static void heGoesForTheWrongOne(GameTestHelper h) {
        yard(h, 21_800, "guy-fooled", (f, p) -> {
            h.assertTrue(GuyAnswers.places(f).size() == 1 && GuyAnswers.aimed(f, p).equals(p.position()), "One of them, and that is where he strikes");
            NewHero two = new NewHero(h, NewPowers.DUPLICATION, 12);
            try {
                two.p.setPos(p.position());
                f.join(two.p);
                LivingEntity other = DupFixtures.posted(two, p.position().add(4, 0, 2));
                h.assertTrue(GuyAnswers.places(f).size() == 3, "Three of them stand there: " + GuyAnswers.places(f));
                boolean wrong = false;
                for (int i = 0; i < 60; i++) wrong |= GuyAnswers.aimed(f, two.p).distanceTo(other.position()) < .1;
                h.assertTrue(wrong, "Now and then it is the other one he is after");
            } finally { two.p.discard(); }
        });
    }

    /** Nobody dies of him: the others carry them out, and they are back in a while. Alone, his part begins again. */
    @GameTest(template = "rewind_empty", batch = "guynorman.carried", timeoutTicks = 100)
    public static void nobodyDiesOfHim(GameTestHelper h) {
        yard(h, 21_500, "guy-carried", (f, p) -> {
            GuyFight.nextPart();
            steps(f, 100);
            f.him().hurt(p.damageSources().playerAttack(p), 100);
            p.setHealth(1);
            f.him().strike(p, 60, true);
            // (A test's player doesn't die by themselves: the event is all that happens to them.)
            h.assertTrue(CommonHooks.onLivingDeath(p, p.damageSources().mobAttack(f.him())), "They don't die of it");
            h.assertTrue(p.isAlive() && !f.fighters().contains(p) && f.out(p), "Out of it, and alive: " + p.getHealth());
            steps(f, GuyGeometry.EMPTY + 2);
            h.assertTrue(Math.abs(f.him().getHealth() - f.him().getMaxHealth() * GuyGeometry.PART_TWO) < 1 && f.part() == 2 && f.act() == GuyAct.STAND, "His part begins again, and not his first");
            steps(f, GuyGeometry.CARRIED);
            put(f, p, 6, 0);
            h.assertTrue(f.fighters().contains(p), "They can go back in");
        });
    }

    /** Every one of his blows from its start to its end, in all three parts: he gets through them, and nothing of them is left. */
    @GameTest(template = "rewind_empty", batch = "guynorman.all", timeoutTicks = 400)
    public static void everyBlowHasAnEnd(GameTestHelper h) {
        yard(h, 21_600, "guy-all", (f, p) -> {
            h.assertTrue(BossBars.of(Component.translatable("entity.heroesevolved.guynorman")) == BossBars.Look.GUYNORMAN, "He has a bar of his own");
            for (int part = 1; part <= 3; part++) {
                h.assertTrue(f.part() == part, "Part " + f.part());
                for (GuyAct act : GuyAct.values()) {
                    if (!act.his() && act != GuyAct.DARK) continue;
                    f.him().setPos(f.ground(f.centre()));
                    put(f, p, act == GuyAct.HURL || act == GuyAct.HAUL ? 11 : 5, 1);
                    cast(h, f, act);
                    for (int i = 0; i < 400 && f.act() != GuyAct.STAND; i++) { steps(f, 1); if (!f.fighters().contains(p) || p.getHealth() < 30) { p.setHealth(p.getMaxHealth()); } }
                    h.assertTrue(f.act() == GuyAct.STAND, act + " in part " + part + " comes to an end: " + f.act() + " for " + f.age());
                }
                steps(f, GuyGeometry.HANGS + GuyGeometry.BROKEN_GROUND);
                h.assertTrue(f.things().isEmpty() && f.pieces().isEmpty(), "Nothing is left of it in part " + part + ": " + f.things() + f.pieces());
                h.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) > .05, "and nobody is held");
                GuyFight.nextPart();
                steps(f, GuyAct.GROW.length + 4);
            }
            h.assertTrue(f.stage() == GuyFight.Stage.DOWN && !f.him().isRemoved() && f.him().getHealth() > 0, "He is down, and he lives");
        });
    }
}
