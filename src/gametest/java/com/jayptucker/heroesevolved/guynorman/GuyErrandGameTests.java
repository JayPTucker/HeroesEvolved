package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.absorption.AbsorptionGameTests;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.guynorman.GuyErrand.Call;
import com.jayptucker.heroesevolved.guynorman.GuyErrand.Said;
import com.jayptucker.heroesevolved.reborn.NightGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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

/** The night he comes to town, without a town: doors that are only places, and everything he does at them. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GuyErrandGameTests {
    private GuyErrandGameTests() {}

    /** A street that writes down what is asked of it. */
    private static final class Street implements GuyErrand.Night {
        final List<String> did = new ArrayList<>();
        final List<LivingEntity> behind = new ArrayList<>();
        @Nullable ServerPlayer rings;
        int strokes;
        @Override public List<Vec3> way(Vec3 from, Vec3 to) { return List.of(to); }
        @Override public void says(Said what) { did.add("says " + what); }
        @Override public int lasts(Said what) { return 10; }
        @Override public void answers(int door) { did.add("answers " + door); }
        @Override public void swings(int door, boolean open) { did.add((open ? "opens " : "shuts ") + door); }
        @Override public void breaks(int door) { did.add("breaks " + door); }
        @Override public List<LivingEntity> inside(int door) { return door == 0 ? behind : List.of(); }
        @Override public void letGo(LivingEntity who) { did.add("lets go"); behind.remove(who); }
        @Override public @Nullable ServerPlayer rings() { return rings; }
        @Override public int strokes() { return strokes; }
        @Override public void carried(ServerPlayer p) { did.add("carried"); }
    }
    private interface Runs { void run(GuyFight f, Street street, ServerPlayer p, Vec3 middle); }

    /** Three doors in a row on open stone, the middle one safe; he begins at the first, and {@code p} is well out of his way. */
    private static void street(GameTestHelper h, int x, String name, Runs run) {
        ServerLevel level = h.getLevel();
        BlockPos middle = new BlockPos(x, -40, 19_600);
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(middle), 2).toList();
        chunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-26, -1, -22), middle.offset(26, -1, 22))) level.setBlock(at, Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-26, 0, -22), middle.offset(26, 7, 22))) if (!level.getBlockState(at).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        ServerPlayer p = AbsorptionGameTests.player(h, name);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
        p.setHealth(60);
        Street street = new Street();
        try {
            Vec3 at = Vec3.atBottomCenterOf(middle);
            p.setPos(at.add(0, 0, 18));
            List<Call> calls = new ArrayList<>();
            for (int i = 0; i < 3; i++) calls.add(new Call(at.add(10 * (i - 1), 0, -6), new Vec3(0, 0, 1), i == 1));
            GuyFight f = GuyFight.calls(level, calls.getFirst().stands(), List.of(p), calls, 0, street);
            h.assertTrue(f != null && f.errand() != null && f.him() != null, "He is out there");
            run.run(f, street, p, at);
        } finally {
            GuyFight.stop();
            street.behind.forEach(LivingEntity::discard);
            p.discard();
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
        }
        h.succeed();
    }
    private static void steps(GuyFight f, int n) { for (int i = 0; i < n; i++) { f.ahead++; f.step(); } }
    /** Until {@code what} has been done, for {@code n} ticks at the most. */
    private static boolean until(GuyFight f, Street s, String what, int n) { for (int i = 0; i < n && !s.did.contains(what); i++) steps(f, 1); return s.did.contains(what); }

    /** Whoever is behind the first door is pulled out of it; at the second he is told she isn't there, and believes it; and on he goes. */
    @GameTest(template = "rewind_empty", batch = "guynorman.doors", timeoutTicks = 200)
    public static void heGoesFromDoorToDoor(GameTestHelper h) {
        street(h, 24_000, "guy-doors", (f, s, p, at) -> {
            var pig = EntityType.PIG.create(h.getLevel());
            pig.setPos(at.add(-10, 0, -8));
            pig.setNoAi(true);
            h.getLevel().addFreshEntity(pig);
            s.behind.add(pig);
            h.assertTrue(until(f, s, "says ASKS", 160) && s.did.getFirst().equals("opens 0"), "He knocks, looks in and asks: " + s.did);
            h.assertTrue(until(f, s, "lets go", 200) && s.did.contains("breaks 0"), "and has whoever is in there out through the door: " + s.did);
            h.assertTrue(pig.isAlive() && pig.position().z > at.z - 5, "They are in the road, alive: " + pig.position());
            h.assertTrue(until(f, s, "says NOT_MINE", 40), "She isn't his: " + s.did);
            h.assertTrue(until(f, s, "answers 1", 500), "At the next somebody answers: " + s.did);
            h.assertTrue(until(f, s, "shuts 1", 200) && !s.did.contains("breaks 1") && s.did.contains("says SORRY"), "He is sorry, and shuts it after him: " + s.did);
            h.assertTrue(until(f, s, "opens 2", 500) && f.errand().been() == 2, "and goes on to the third: " + s.did);
            pig.discard();
        });
    }

    /** Hit, he has all of him for whoever did it, and nothing gets him down; then he remembers what he was doing. */
    @GameTest(template = "rewind_empty", batch = "guynorman.angry", timeoutTicks = 200)
    public static void hittingHimBuysTimeAndNoMore(GameTestHelper h) {
        street(h, 24_200, "guy-angry", (f, s, p, at) -> {
            steps(f, 10);
            p.setPos(f.him().position().add(0, 0, 5));
            for (int i = 0; i < 60; i++) { f.him().invulnerableTime = 0; f.him().hurt(p.damageSources().playerAttack(p), 60); }
            h.assertTrue(f.him().isAlive() && f.part() == 1 && f.him().getHealth() >= f.him().getMaxHealth() * GuyGeometry.TOWN_FLOOR - 1, "He can't be beaten in the street: " + f.him().getHealth());
            float before = p.getHealth();
            int blows = 0;
            for (int i = 0; i < 100; i++) { steps(f, 1); if (!f.errand().asks() && f.act() != GuyAct.STAND) blows++; p.setHealth(60); p.setPos(f.him().position().add(GuyGeometry.ahead(Vec3.ZERO, f.him().yBodyRot, 5, 0))); }
            h.assertTrue(blows > 10, "He goes for them: " + blows + ", " + before);
            p.setPos(at.add(0, 0, 18));
            s.did.clear();
            h.assertTrue(until(f, s, "says WHERE_WAS_I", 800), "and forgets them: " + s.did);
            h.assertTrue(until(f, s, "says ASKS", 700), "and is at a door again: " + s.did);
        });
    }

    /** The first stroke stops him where he is, and every one after it brings him nearer. */
    @GameTest(template = "rewind_empty", batch = "guynorman.bell", timeoutTicks = 200)
    public static void aBellHasHimAtOnce(GameTestHelper h) {
        street(h, 24_400, "guy-bell", (f, s, p, at) -> {
            h.assertTrue(until(f, s, "opens 0", 160), "At the first door");
            s.rings = p;
            s.strokes = 1;
            f.errand().hears();
            h.assertTrue(f.act() == GuyAct.HEARS, "He stands and counts: " + f.act());
            double far = GuyGeometry.flat(p.position(), f.him().position());
            steps(f, GuyAct.HEARS.length + 30);
            s.strokes = 2;
            f.errand().hears();
            steps(f, 50);
            h.assertTrue(GuyGeometry.flat(p.position(), f.him().position()) < far - 3, "He is on his way to it: " + far + " to " + GuyGeometry.flat(p.position(), f.him().position()));
            // Whoever goes down to him isn't dead.
            p.setHealth(1);
            p.invulnerableTime = 0;
            f.him().strike(p, 40, true);
            // (A test's player doesn't die by themselves: the event is all that happens to them.)
            h.assertTrue(CommonHooks.onLivingDeath(p, p.damageSources().mobAttack(f.him())) && p.isAlive() && s.did.contains("carried"), "Somebody carries them off: " + s.did);
        });
    }

    /** Both films: everything in them comes after what it answers, no line comes up over another, and every lamp goes and comes. */
    @GameTest(template = "rewind_empty", batch = "guynorman.films", timeoutTicks = 40)
    public static void theTwoFilmsKeepTheirOrder(GameTestHelper h) {
        for (List<NightGeometry.Line> film : List.of(NightGeometry.In.lines(), NightGeometry.Six.lines())) for (int i = 1; i < film.size(); i++)
            h.assertTrue(film.get(i).at() > film.get(i - 1).said() && (film.get(i).who() == film.get(i - 1).who() || film.get(i).at() > film.get(i - 1).read()), "\"" + film.get(i).text() + "\" waits for the one before it");
        int[] in = {NightGeometry.In.DARKENED, NightGeometry.In.HAND, NightGeometry.In.KNOCKS, NightGeometry.In.INSIDE, NightGeometry.In.OPENS, NightGeometry.In.BENDS, NightGeometry.In.PORCH, NightGeometry.In.ACROSS, NightGeometry.In.FACE,
                NightGeometry.In.HEARD, NightGeometry.In.LOOKS, NightGeometry.In.SUPPER.at(), NightGeometry.In.LAMP, NightGeometry.In.FALLS, NightGeometry.In.END};
        for (int i = 1; i < in.length; i++) h.assertTrue(in[i] > in[i - 1], "The first film's beat " + i + ": " + in[i - 1] + ", " + in[i]);
        int[] six = {NightGeometry.Six.FACE, NightGeometry.Six.LAYS, NightGeometry.Six.DOWN, NightGeometry.Six.DOOR, NightGeometry.Six.STANDS, NightGeometry.Six.LEFT, NightGeometry.Six.GONE, NightGeometry.Six.LAST, NightGeometry.Six.BLACK, NightGeometry.Six.GLASS, NightGeometry.Six.END};
        for (int i = 1; i < six.length; i++) h.assertTrue(six[i] > six[i - 1], "The second film's beat " + i + ": " + six[i - 1] + ", " + six[i]);
        // He is never shown an instant he has not come to yet, and jumps back twice.
        int jumps = 0;
        for (int t = 1; t < NightGeometry.In.END; t++) { float a = NightGeometry.In.shows(t - 1), b = NightGeometry.In.shows(t); if (b < a) jumps++; h.assertTrue(b <= t, "At " + t); }
        h.assertTrue(jumps == NightGeometry.In.TIMES - 1, "Three times, so back twice: " + jumps);
        List<Double> down = List.of(0D, 8D, 16D, 24D, 48D, 64D, 80D, 87D);
        for (int i = 0; i < down.size(); i++) h.assertTrue(i == 1 || NightGeometry.Six.on(i, down, 1) < NightGeometry.Six.LAST, "Lamp " + i + " is on before the last");
        h.succeed();
    }
}
