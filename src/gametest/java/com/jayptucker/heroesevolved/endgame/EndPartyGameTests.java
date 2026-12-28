package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;
import com.jayptucker.heroesevolved.grid.TestMachines;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The End fight against a party of four, as the Dragon and as Sylar (docs/the-living-seal.md): both of them take the charge out
 * of powered armor with every blow that reaches it, and neither of them leaves three players alone to fight the fourth.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class EndPartyGameTests {
    private static final int FULL = 100_000;
    /** Where up to six of them stand: a few strides from him to right across the island. */
    static final double[][] SPOTS = {{14.5, 17.5}, {9.5, 12.5}, {22.5, 14.5}, {30.5, 8.5}, {18.5, 5.5}, {6.5, 16.5}};

    /** Suits that swallow a whole blow for charge, as MekaSuit does: the blow is cancelled and paid for out of the cell. */
    private static final Map<UUID, EnergyStorage> SWALLOWS = new HashMap<>();
    private static final int SWALLOW_COSTS = 10;
    @EventBusSubscriber(modid = "heroesevolved")
    public static final class Swallowing {
        @SubscribeEvent public static void on(LivingIncomingDamageEvent event) {
            EnergyStorage cell = SWALLOWS.get(event.getEntity().getUUID());
            if (cell == null || cell.getEnergyStored() < SWALLOW_COSTS) return;
            cell.extractEnergy(SWALLOW_COSTS, false);
            event.setCanceled(true);
        }
    }

    interface Body { void run(EndBattle.Encounter e, List<ServerPlayer> party); }

    /** Up to six fighters who can take a whole fight's blows, really in the level (or no shard could find them), on ground that is loaded. */
    static void party(GameTestHelper h, int size, boolean sylar, int phase, Body body) {
        EndBattleGameTests.clean(h);
        List<ServerPlayer> party = new ArrayList<>();
        try {
            for (int i = 0; i < size; i++) party.add(EndBattleGameTests.player(h, 16));
            var e = EndBattleGameTests.fight(h, party.getFirst());
            ground(h, e.level);
            for (int i = 0; i < size; i++) {
                ServerPlayer p = party.get(i);
                e.join(p);
                p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                EndBattleGameTests.stand(e, p, SPOTS[i][0], SPOTS[i][1]);
                e.level.addNewPlayer(p);
            }
            h.assertTrue(e.fighters().size() == size, size + " of them are in the fight (" + e.fighters().size() + ")");
            if (sylar) {
                EndBattleGameTests.toSylar(e);
                e.still(false);
                hush(e);
                e.sylar.setPos(14.5, e.duel.stand(14.5, e.data.floor + 12, 9.5), 9.5);
                for (int next = 2; next <= phase; next++) {
                    e.sylar.setHealth(e.sylar.getMaxHealth() * (next == 2 ? 0.6F : 0.3F));
                    e.phaseChange();
                    for (int i = 0; i < 200 && e.duel.changing >= 0; i++) e.tick();
                    h.assertTrue(e.phase == next && e.duel.changing < 0, "He is in phase " + next);
                    hush(e);
                }
            } else if (phase > 1) EndBattleGameTests.toPhase(e, phase);
            for (ServerPlayer p : party) heal(p);
            body.run(e, party);
        } finally {
            SWALLOWS.clear();
            Dampening.clear();
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }
    /**
     * Waits for the ground they fight on: whoever stands in a chunk that isn't ticking yet is found by no shard and no copy.
     * The fight holds it already. Never force it as well: the fight drops those tickets when it ends, and a chunk left on
     * the level's forced list with no ticket can't be held again, so a later test waits for it for ever.
     */
    private static void ground(GameTestHelper h, ServerLevel end) {
        List<BlockPos> middles = new ArrayList<>();
        for (int x = -2; x <= 3; x++) for (int z = -2; z <= 3; z++) middles.add(new BlockPos(x * 16 + 8, 64, z * 16 + 8));
        h.assertTrue(LoadedGround.ticking(end, middles.toArray(BlockPos[]::new)), "The island they fight on is loaded");
    }
    /** He chooses nothing for himself, and nothing of his is on its way to anyone. */
    static void hush(EndBattle.Encounter e) { e.duel.rest = 1_000_000; e.duel.echoAt = 1_000_000; e.duel.otherHandAt = 1_000_000; }
    static void quietly(EndBattle.Encounter e, int ticks) { for (int i = 0; i < ticks; i++) { hush(e); e.tick(); } }
    static void heal(ServerPlayer p) { p.setHealth(p.getMaxHealth()); p.invulnerableTime = 0; p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); }
    /** A full charged suit on {@code p}: anything with a Forge Energy store in an armor slot. */
    private static EnergyStorage suit(ServerPlayer p) {
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.COMPASS));
        return TestMachines.power(p.getItemBySlot(EquipmentSlot.CHEST), FULL, FULL);
    }
    private static double gone(EnergyStorage cell) { return 1 - cell.getEnergyStored() / (double) FULL; }
    /** Every tick of the fight: the shards it threw too, which are the level's to tick. */
    private static void whole(EndBattle.Encounter e) {
        e.tick();
        for (EndBolt bolt : List.copyOf(e.bolts)) if (!bolt.isRemoved()) bolt.tick();
        e.bolts.removeIf(EndBolt::isRemoved);
    }

    // ------------------------------------------------------------------ armor that runs on power

    @GameTest(template = "rewind_empty", batch = "endparty_01", timeoutTicks = 200)
    public static void hisClawsTakeChargeAndADodgeKeepsIt(GameTestHelper h) {
        party(h, 1, true, 1, (e, party) -> {
            ServerPlayer p = party.getFirst();
            EnergyStorage cell = suit(p);
            EndBattleGameTests.stand(e, p, 14.5, 12.5);
            h.assertTrue(InheritanceMoves.begin(e.duel, p, InheritanceMoves.byId("talons")), "He begins his claws");
            EndBattleGameTests.stand(e, p, 26.5, 17.5);
            quietly(e, 70);
            h.assertTrue(cell.getEnergyStored() == FULL && p.getHealth() == p.getMaxHealth(), "Out of his claws' way nothing leaves the suit (" + cell.getEnergyStored() + ")");
            e.sylar.setPos(14.5, e.duel.stand(14.5, e.data.floor + 12, 9.5), 9.5);
            EndBattleGameTests.stand(e, p, 14.5, 12.5);
            e.duel.recover = 0;
            h.assertTrue(InheritanceMoves.begin(e.duel, p, InheritanceMoves.byId("talons")), "and again");
            int first = -1;
            for (int i = 0; i < 70 && first < 0; i++) { quietly(e, 1); if (p.getHealth() < p.getMaxHealth()) first = cell.getEnergyStored(); }
            h.assertTrue(first >= 0 && first < FULL * 0.95 && first > FULL * 0.6, "One claw that lands takes a real share of the charge, not all of it (" + first + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_02", timeoutTicks = 200)
    public static void aHandfulOfBlowsLeavesASuitFlat(GameTestHelper h) {
        for (boolean sylar : new boolean[] {true, false}) {
            party(h, 1, sylar, 1, (e, party) -> {
                ServerPlayer p = party.getFirst();
                EnergyStorage cell = suit(p);
                int blows = 0;
                while (cell.getEnergyStored() > 0 && blows < 40) {
                    if (sylar) h.assertTrue(e.duel.land(p, 15, false, e.sylar.position()), "His blow lands"); else h.assertTrue(e.seal.hit(p, Move.BITE, 15), "Its blow lands");
                    heal(p);
                    blows++;
                }
                h.assertTrue(blows >= 3 && blows <= 10, (sylar ? "Sylar" : "The Dragon") + " empties a full suit in a handful of blows (" + blows + ")");
                h.assertTrue(e.suits.status(e.fighters()).contains(" 0%"), "and the console says so (" + e.suits.status(e.fighters()) + ")");
            });
        }
    }

    @GameTest(template = "rewind_empty", batch = "endparty_03", timeoutTicks = 200)
    public static void aSuitThatSwallowsTheBlowPaysForItAllTheSame(GameTestHelper h) {
        for (boolean sylar : new boolean[] {true, false}) {
            party(h, 1, sylar, 1, (e, party) -> {
                ServerPlayer p = party.getFirst();
                EnergyStorage cell = suit(p);
                SWALLOWS.put(p.getUUID(), cell);
                if (sylar) e.duel.land(p, 15, false, e.sylar.position()); else e.seal.hit(p, Move.BITE, 15);
                h.assertTrue(p.getHealth() == p.getMaxHealth(), "The suit takes the whole blow");
                h.assertTrue(cell.getEnergyStored() < FULL * 0.9, "and far more leaves it than it spent on that (" + cell.getEnergyStored() + ")");
                for (int i = 0; i < 12 && p.getHealth() == p.getMaxHealth(); i++) { if (sylar) e.duel.land(p, 15, false, e.sylar.position()); else e.seal.hit(p, Move.BITE, 15); }
                h.assertTrue(cell.getEnergyStored() < SWALLOW_COSTS && p.getHealth() < p.getMaxHealth(), "Kept up, it runs flat and the blows come through (" + cell.getEnergyStored() + ")");
            });
        }
    }

    @GameTest(template = "rewind_empty", batch = "endparty_04", timeoutTicks = 200)
    public static void aDrainedSuitCannotBeFilledStraightBackUp(GameTestHelper h) {
        party(h, 1, true, 1, (e, party) -> {
            ServerPlayer p = party.getFirst();
            EnergyStorage cell = suit(p);
            e.duel.land(p, 15, false, e.sylar.position());
            int left = cell.getEnergyStored();
            h.assertTrue(left < FULL, "It is drained");
            // As a wireless charger does, every tick.
            for (int i = 0; i < SuitDrain.HOLDS - 2; i++) { cell.receiveEnergy(FULL, false); quietly(e, 1); h.assertTrue(cell.getEnergyStored() <= left, "Tick " + i + ": nothing stays in it (" + cell.getEnergyStored() + ")"); }
            quietly(e, 4);
            cell.receiveEnergy(FULL, false);
            quietly(e, 2);
            h.assertTrue(cell.getEnergyStored() == FULL, "Left alone long enough, it charges again (" + cell.getEnergyStored() + ")");
            e.duel.land(p, 15, false, e.sylar.position());
            EnergyStorage spare = suit(p);
            quietly(e, 5);
            h.assertTrue(spare.getEnergyStored() == FULL, "A fresh suit put on over it is its own");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_05", timeoutTicks = 200)
    public static void hisSiphonEmptiesAllFourWhoStandOnIt(GameTestHelper h) {
        party(h, 4, true, 1, (e, party) -> {
            List<EnergyStorage> cells = new ArrayList<>();
            for (ServerPlayer p : party) cells.add(suit(p));
            e.duel.ticks = Math.max(e.duel.ticks, 200);
            h.assertTrue(InheritanceMoves.begin(e.duel, party.getFirst(), InheritanceMoves.byId("siphon")), "He reaches for their charge");
            // The last of them walks off its mark.
            EndBattleGameTests.stand(e, party.get(3), 30.5, 16.5);
            quietly(e, InheritanceGeometry.SIPHON + 1);
            for (int i = 0; i < 3; i++) h.assertTrue(cells.get(i).getEnergyStored() == 0, "Fighter " + i + " stood on the mark and is empty (" + cells.get(i).getEnergyStored() + ")");
            h.assertTrue(cells.get(3).getEnergyStored() == FULL, "The one who stepped off keeps it all (" + cells.get(3).getEnergyStored() + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_06", timeoutTicks = 200)
    public static void theRiftbrandDrinksFromASuitToo(GameTestHelper h) {
        party(h, 1, false, 2, (e, party) -> {
            ServerPlayer p = party.getFirst();
            EndBattleGameTests.landed(e, .5, .5, 0);
            EnergyStorage cell = suit(p);
            e.seal.brand(p);
            h.assertTrue(p.hasEffect(com.jayptucker.heroesevolved.registry.ModItems.RIFTBRAND), "Branded");
            for (int i = 0; i < 81; i++) { p.setHealth(p.getMaxHealth()); e.tick(); }
            h.assertTrue(gone(cell) > 0.1 && gone(cell) < 0.35, "Four seconds of the brand take a share of the charge (" + cell.getEnergyStored() + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_07", timeoutTicks = 100)
    public static void theDragonSaysNothingOfWhoItIs(GameTestHelper h) {
        try (var in = EndPartyGameTests.class.getResourceAsStream("/assets/heroesevolved/lang/en_us.json")) {
            h.assertTrue(in != null, "The texts are on the path");
            var texts = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String key : List.of("seal.suit", "seal.scatter", "suit.flat", "sylar.suit", "sylar.warn.other_hand", "sylar.warn.copies", "sylar.warn.copies_out", "sylar.say.copies", "sylar.say.copies_broken")) h.assertTrue(texts.has("endgame.heroesevolved." + key), key + " is written");
            // A warning is one line across the middle of the screen: past this it runs off both sides.
            for (var text : texts.entrySet()) if (text.getKey().startsWith("endgame.heroesevolved.sylar.warn.")) h.assertTrue(text.getValue().getAsString().length() <= 95, text.getKey() + " fits on the screen (" + text.getValue().getAsString().length() + ")");
            for (String key : List.of("seal.suit", "seal.scatter", "suit.flat")) {
                String said = texts.get("endgame.heroesevolved." + key).getAsString();
                h.assertTrue(!said.contains("Sylar") && !said.matches("(?i).*\\b(he|his|him)\\b.*"), "What players read while it is still the Dragon gives nobody away: " + said);
            }
        } catch (java.io.IOException error) { throw new AssertionError(error); }
        h.succeed();
    }

    // ------------------------------------------------------------------ all of them at once

    /** Who is hurt in each half minute of a real fight, everything chosen by the boss itself, none of them dodging. */
    private static void everyoneIsHit(GameTestHelper h, boolean sylar) {
        for (int phase = 1; phase <= 3; phase++) {
            int now = phase;
            party(h, 4, sylar, phase, (e, party) -> {
                if (sylar) { e.duel.rest = 0; e.duel.echoAt = 0; e.duel.otherHandAt = 0; } else { e.still(false); e.seal.brood.nextSpew = 1_000_000; }
                for (int half = 1; half <= 2; half++) {
                    Set<Integer> hit = new HashSet<>();
                    for (int t = 0; t < 600; t++) {
                        for (int i = 0; i < party.size(); i++) { EndBattleGameTests.stand(e, party.get(i), SPOTS[i][0], SPOTS[i][1]); heal(party.get(i)); party.get(i).removeAllEffects(); }
                        if (sylar) e.sylar.setHealth(e.sylar.getMaxHealth() * (now == 1 ? 0.9F : now == 2 ? 0.6F : 0.3F));
                        whole(e);
                        for (int i = 0; i < party.size(); i++) if (party.get(i).getHealth() < party.get(i).getMaxHealth()) hit.add(i);
                    }
                    h.assertTrue(hit.size() == party.size(), (sylar ? "Sylar" : "The Dragon") + ", phase " + now + ": all four of them are hit within half a minute, not only " + hit);
                }
            });
        }
    }
    @GameTest(template = "rewind_empty", batch = "endparty_08", timeoutTicks = 1200)
    public static void sylarLeavesNobodyInAPartyOfFourAlone(GameTestHelper h) { everyoneIsHit(h, true); }
    @GameTest(template = "rewind_empty", batch = "endparty_09", timeoutTicks = 1200)
    public static void theDragonLeavesNobodyInAPartyOfFourAlone(GameTestHelper h) { everyoneIsHit(h, false); }

    @GameTest(template = "rewind_empty", batch = "endparty_10", timeoutTicks = 200)
    public static void hisOtherHandThrowsAtWhoeverHeIsNotFighting(GameTestHelper h) {
        party(h, 4, true, 1, (e, party) -> {
            Inheritance f = e.duel;
            Set<ServerPlayer> at = new HashSet<>();
            f.otherHandAt = 0;
            for (int t = 0; t < 260; t++) {
                f.rest = 1_000_000; f.echoAt = 1_000_000;
                for (int i = 0; i < party.size(); i++) { EndBattleGameTests.stand(e, party.get(i), SPOTS[i][0], SPOTS[i][1]); heal(party.get(i)); }
                e.tick();
                for (var rock : f.rocks) if (rock.at != null) at.add(rock.at);
            }
            h.assertTrue(at.size() >= 3 , "With his claws busy on one, the rocks go to the others (" + at.size() + ")");
            f.otherHandAt = 0;
            for (int t = 0; t < 60 && f.rocks.isEmpty(); t++) { f.rest = 1_000_000; e.tick(); }
            h.assertTrue(!f.rocks.isEmpty(), "One hangs over his shoulder");
            f.cancel();
            h.assertTrue(f.rocks.isEmpty(), "Broken off, he drops it");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_11", timeoutTicks = 200)
    public static void theDragonThrowsAShardAtEveryoneItsBiteIsNotFor(GameTestHelper h) {
        party(h, 4, false, 1, (e, party) -> {
            var body = EndBattleGameTests.landed(e, .5, .5, 0);
            ServerPlayer near = party.getFirst();
            EndBattleGameTests.stand(e, near, body.x, body.z + 9);
            h.assertTrue(e.seal.start(Move.BITE), "It goes for the one in front of it");
            var loose = e.bolts.stream().filter(bolt -> bolt.loose).toList();
            h.assertTrue(loose.size() == 3, "A shard for each of the other three (" + loose.size() + ")");
            float[] was = new float[4];
            for (int i = 0; i < 4; i++) was[i] = party.get(i).getHealth();
            EndBattleGameTests.stand(e, party.get(3), 30.5, 18.5);
            for (int t = 0; t <= SealGeometry.LOOSE_FLIGHT + 1; t++) for (EndBolt bolt : loose) if (!bolt.isRemoved()) bolt.tick();
            h.assertTrue(party.get(1).getHealth() < was[1] && party.get(2).getHealth() < was[2], "Whoever stands on the mark is hit");
            h.assertTrue(party.get(3).getHealth() == was[3] && near.getHealth() == was[0], "Whoever steps off it isn't, nor the one it is biting");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_12", timeoutTicks = 200)
    public static void nobodyElseThereMeansNothingExtra(GameTestHelper h) {
        party(h, 1, false, 1, (e, party) -> {
            var body = EndBattleGameTests.landed(e, .5, .5, 0);
            EndBattleGameTests.stand(e, party.getFirst(), body.x, body.z + 9);
            h.assertTrue(e.seal.start(Move.BITE) && e.bolts.isEmpty(), "One fighter gets the bite and no shards");
        });
        party(h, 1, true, 1, (e, party) -> {
            e.duel.otherHandAt = 0;
            for (int t = 0; t < 200; t++) { e.duel.rest = 1_000_000; e.duel.echoAt = 1_000_000; e.tick(); h.assertTrue(e.duel.rocks.isEmpty(), "and Sylar's other hand has nobody to throw at"); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_13", timeoutTicks = 200)
    public static void aStringOfClawsTurnsToSomebodyElse(GameTestHelper h) {
        for (int phase = 1; phase <= 3; phase++) party(h, 2, true, phase, (e, party) -> {
            ServerPlayer one = party.get(0), two = party.get(1);
            boolean both = false;
            for (int go = 0; go < 6 && !both; go++) {
                e.duel.cancel(); e.duel.recover = 0;
                e.sylar.setPos(14.5, e.duel.stand(14.5, e.data.floor + 12, 12.5), 12.5);
                heal(one); heal(two);
                h.assertTrue(InheritanceMoves.begin(e.duel, one, InheritanceMoves.byId(e.phase == 1 ? "talons" : "flay")), "A string of claws at the first of them");
                for (int t = 0; t < 90 && e.duel.casting != null; t++) {
                    // One stands in front of him and the other behind.
                    EndBattleGameTests.stand(e, one, e.sylar.getX(), e.sylar.getZ() + 2.6);
                    EndBattleGameTests.stand(e, two, e.sylar.getX(), e.sylar.getZ() - 2.6);
                    quietly(e, 1);
                }
                both = one.getHealth() < one.getMaxHealth() && two.getHealth() < two.getMaxHealth();
            }
            h.assertTrue(both, "Phase " + e.phase + ": one string reaches both of them");
        });
    }

    // ------------------------------------------------------------------ more of him

    /** Everyone stands where they were, in good health. */
    private static void hold(EndBattle.Encounter e, List<ServerPlayer> party) {
        for (int i = 0; i < party.size(); i++) { EndBattleGameTests.stand(e, party.get(i), SPOTS[i][0], SPOTS[i][1]); heal(party.get(i)); party.get(i).removeAllEffects(); }
    }
    private static void split(GameTestHelper h, EndBattle.Encounter e, ServerPlayer at) {
        e.duel.ticks = Math.max(e.duel.ticks, InheritanceGeometry.COPIES_FROM);
        e.duel.recover = 0;
        h.assertTrue(InheritanceMoves.begin(e.duel, at, InheritanceMoves.byId("copies")), "He begins to split");
    }
    private static List<com.jayptucker.heroesevolved.story.sylar.SylarEntity> bodies(EndBattle.Encounter e) {
        return e.level.getEntitiesOfClass(com.jayptucker.heroesevolved.story.sylar.SylarEntity.class, e.sylar.getBoundingBox().inflate(80), body -> body != e.sylar && !body.isRemoved());
    }

    /** Until they are copies of him, and the first of them has done laughing. */
    private static void apart(EndBattle.Encounter e) { quietly(e, InheritanceGeometry.SPLIT); e.duel.mocking = 0; }

    @GameTest(template = "rewind_empty", batch = "endparty_20", timeoutTicks = 200)
    public static void oneOfHimStandsForEachOfTheOthers(GameTestHelper h) {
        for (int phase = 1; phase <= 3; phase++) party(h, 4, true, phase, (e, party) -> {
            split(h, e, party.getFirst());
            var marked = List.copyOf(e.duel.ways);
            // Everybody changes places while he flickers.
            for (int i = 0; i < party.size(); i++) EndBattleGameTests.stand(e, party.get(i), SPOTS[(i + 1) % 4][0], SPOTS[(i + 1) % 4][1]);
            quietly(e, InheritanceGeometry.SPLIT - 1);
            for (var body : bodies(e)) h.assertTrue(EndBattle.copy(body) == null && body.duel() == e.duel, "Until he is done, each of them is only a place he is in by turns");
            quietly(e, 1);
            int wanted = e.phase == 1 ? 2 : 3;
            h.assertTrue(e.duel.copies.size() == wanted && bodies(e).size() == wanted, "Phase " + e.phase + ": there are " + wanted + " more of him (" + e.duel.copies.size() + ")");
            Set<ServerPlayer> preys = new HashSet<>();
            for (var copy : e.duel.copies) { preys.add(copy.prey); h.assertTrue(copy.self.copy() && copy.self.places() == 0 && !copy.self.fighting() && copy.self.duel() == copy, "Each is a copy, with a fight of its own"); }
            h.assertTrue(preys.size() == wanted && !preys.contains(party.getFirst()), "each for somebody else, and none for the one he is on himself");
            for (int i = 0; i < wanted; i++) {
                var copy = e.duel.copies.get(i);
                h.assertTrue(copy.to.equals(marked.get(i).to()) && copy.prey == marked.get(i).prey() && copy.self.position().distanceTo(copy.to) < 0.3, "and each stands on its clock, wherever they ran to");
            }
        });
        party(h, 1, true, 3, (e, party) -> {
            split(h, e, party.getFirst());
            quietly(e, InheritanceGeometry.SPLIT + 1);
            h.assertTrue(e.duel.copies.size() == 1, "Somebody alone meets one (" + e.duel.copies.size() + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_33", timeoutTicks = 100)
    public static void heGoesRoundEveryPlaceAndEndsInAllOfThem(GameTestHelper h) {
        for (int places = 2; places <= 5; places++) {
            int[] visits = new int[places];
            for (int t = 0, was = -1; t < InheritanceGeometry.EVERYWHERE; t++) {
                int in = -1;
                for (int i = 0; i < places; i++) if (InheritanceGeometry.there(t, i, places)) { h.assertTrue(in < 0, "One place at a time"); in = i; }
                h.assertTrue(in >= 0 && (t > 0 || in == 0), "He is always somewhere, and begins where he stood");
                if (in != was) visits[in]++;
                was = in;
            }
            for (int i = 0; i < places; i++) {
                h.assertTrue(visits[i] >= 2, "Between " + places + " places he comes back to every one (" + visits[i] + ")");
                h.assertTrue(InheritanceGeometry.there(InheritanceGeometry.EVERYWHERE, i, places), "and then he is in all of them");
            }
        }
        h.assertTrue(InheritanceGeometry.EVERYWHERE < InheritanceGeometry.SPLIT, "Everyone sees all of him before they are his copies");
        h.succeed();
    }

    /** One hard blow at {@code body}. */
    private static boolean blow(EndBattle.Encounter e, ServerPlayer by, com.jayptucker.heroesevolved.story.sylar.SylarEntity body) {
        e.sylar.invulnerableTime = body.invulnerableTime = 0;
        EndBattle.swing(by);
        return body.hurt(body.damageSources().playerAttack(by), 12);
    }

    @GameTest(template = "rewind_empty", batch = "endparty_21", timeoutTicks = 200)
    public static void aChargedBlowWhereHeIsStopsHimSplitting(GameTestHelper h) {
        // Once in the first of the other places, and once back in his own.
        for (int back = 0; back < 2; back++) {
            boolean own = back == 1;
            party(h, 4, true, 1, (e, party) -> {
                e.duel.steadyUntil = 0;
                split(h, e, party.getFirst());
                h.assertTrue(bodies(e).size() == 2 && e.sylar.places() == 3, "He begins to flicker between three places");
                quietly(e, InheritanceGeometry.comes(own ? 4 : 2) - 1);
                var there = own ? e.sylar : e.duel.copies.getFirst().self;
                float health = e.sylar.getHealth();
                for (var body : new com.jayptucker.heroesevolved.story.sylar.SylarEntity[] {e.sylar, e.duel.copies.get(0).self, e.duel.copies.get(1).self})
                    if (!InheritanceGeometry.caught(e.duel.castAge, body.place(), 3)) h.assertTrue(!blow(e, party.getFirst(), body) && e.sylar.getHealth() == health && e.duel.casting != null, "A blow at a place he isn't in finds nothing");
                h.assertTrue(blow(e, party.getFirst(), there) && e.sylar.getHealth() < health, "One where he is finds him, whichever that is");
                blow(e, party.getFirst(), there);
                h.assertTrue(e.duel.casting != null, "One of the four isn't enough to stop him, however often they hit him");
                for (int i = 1; i < Crowd.together(4); i++) blow(e, party.get(i), there);
                h.assertTrue(e.duel.casting == null && e.duel.reeling > 0, "and it is broken off");
                h.assertTrue(e.duel.copies.isEmpty() && bodies(e).isEmpty() && e.sylar.places() == 0, "There is one of him again");
                quietly(e, InheritanceGeometry.SPLIT + 20);
                h.assertTrue(e.duel.copies.isEmpty() && bodies(e).isEmpty(), "and none of the others ever comes");
            });
        }
        party(h, 4, true, 1, (e, party) -> {
            split(h, e, party.getFirst());
            quietly(e, 9);
            Dampening.quiet(party.getFirst(), e.duel.copies.getLast().self, 200);
            quietly(e, 1);
            h.assertTrue(e.duel.casting == null && e.duel.copies.isEmpty() && bodies(e).isEmpty() && e.sylar.places() == 0, "A dampener's round for any of them stops it too");
            Dampening.clear();
            e.duel.recover = 0;
            split(h, e, party.getFirst());
            quietly(e, 9);
            e.sylar.setHealth(e.sylar.getMaxHealth() * 0.6F);
            e.phaseChange();
            h.assertTrue(e.phase == 2 && bodies(e).isEmpty() && e.sylar.places() == 0, "He changes, and is in one place again");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_34", timeoutTicks = 300)
    public static void theFirstTimeAllOfHimMockThemTogether(GameTestHelper h) {
        party(h, 4, true, 1, (e, party) -> {
            var swing = com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing.MOCK;
            split(h, e, party.getFirst());
            quietly(e, InheritanceGeometry.SPLIT);
            h.assertTrue(e.duel.mocking > 0, "He stops to laugh at them");
            for (ServerPlayer p : party) {
                var said = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p);
                h.assertTrue(said != null && said.name().getString().contains("3") && said.line().contains("butterfly"), "All three of him say it, to everyone's face (" + (said == null ? "nothing" : said.name().getString()) + ")");
            }
            for (int t = 0; t < InheritanceGeometry.MOCKS - 2; t++) {
                for (var body : bodies(e)) h.assertTrue(com.jayptucker.heroesevolved.story.actor.SwordMotion.swing(body.swing()) == swing, "All of them do it at once (" + t + ")");
                h.assertTrue(com.jayptucker.heroesevolved.story.actor.SwordMotion.swing(e.sylar.swing()) == swing && e.duel.casting == null, "and he with them");
                quietly(e, 1);
            }
            for (ServerPlayer p : party) h.assertTrue(p.getHealth() == p.getMaxHealth(), "Nobody is touched while they laugh");
            quietly(e, 60);
            h.assertTrue(e.duel.mocking == 0 && e.duel.copies.stream().anyMatch(c -> c.turn > 0), "Then they come");
            InheritanceCopies.gone(e.duel);
            e.duel.cancel();
            split(h, e, party.getFirst());
            quietly(e, InheritanceGeometry.SPLIT);
            h.assertTrue(e.duel.copies.size() == 2 && e.duel.mocking == 0, "He only says it once");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_22", timeoutTicks = 400)
    public static void everyCopyFightsWhoeverItCameOutFor(GameTestHelper h) {
        party(h, 4, true, 2, (e, party) -> {
            List<EnergyStorage> cells = new ArrayList<>();
            for (ServerPlayer p : party) cells.add(suit(p));
            split(h, e, party.getFirst());
            quietly(e, InheritanceGeometry.SPLIT + 1);
            // The same blow from each of them.
            float[] lost = new float[2];
            for (int i = 0; i < 2; i++) {
                heal(party.get(1));
                if (i == 0) e.duel.harm(party.get(1), 12, false); else e.duel.copies.getFirst().harm(party.get(1), 12, false);
                lost[i] = party.get(1).getMaxHealth() - party.get(1).getHealth();
            }
            h.assertTrue(lost[1] > 0 && Math.abs(lost[1] / lost[0] - InheritanceGeometry.copyDamage(4)) < 0.06, "Against four a copy's blow is worth three fifths of his (" + lost[0] + ", " + lost[1] + ")");
            Set<Integer> hit = new HashSet<>();
            for (int t = 0; t < 300; t++) {
                hold(e, party);
                quietly(e, 1);
                for (int i = 0; i < 4; i++) if (party.get(i).getHealth() < party.get(i).getMaxHealth()) hit.add(i);
            }
            h.assertTrue(hit.containsAll(Set.of(1, 2, 3)), "He himself does nothing, and the other three are all being hit (" + hit + ")");
            for (int i = 1; i < 4; i++) h.assertTrue(cells.get(i).getEnergyStored() < FULL * 0.95, "A copy's blows drain a suit too (" + cells.get(i).getEnergyStored() + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_32", timeoutTicks = 200)
    public static void aCopyWhoseOpponentFallsGoesForWhoeverHasNobodyOnThem(GameTestHelper h) {
        party(h, 4, true, 1, (e, party) -> {
            split(h, e, party.getFirst());
            apart(e);
            var copy = e.duel.copies.getFirst();
            ServerPlayer was = copy.prey, other = e.duel.copies.get(1).prey, free = null;
            for (ServerPlayer p : party) if (p != party.getFirst() && p != was && p != other) free = p;
            h.assertTrue(was != null && free != null && was != other, "Three of the four have somebody on them");
            was.setHealth(0);
            e.duel.focus = party.getFirst();
            for (int t = 0; t < InheritanceGeometry.RECOVER + 60 && copy.prey == was; t++) quietly(e, 1);
            h.assertTrue(copy.prey == free, "It turns to the one who was left alone, not to one he or the other copy is on");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_23", timeoutTicks = 200)
    public static void breakingThemCostsHimAndLeavingThemMendsHim(GameTestHelper h) {
        party(h, 4, true, 1, (e, party) -> {
            ServerPlayer p = party.getFirst();
            split(h, e, p);
            apart(e);
            float health = e.sylar.getHealth(), guard = e.duel.stance;
            var first = e.duel.copies.get(0);
            int blows = 0;
            while (e.duel.copies.contains(first) && blows < 60) { first.self.hurt(first.self.damageSources().playerAttack(p), 500); blows++; }
            h.assertTrue(blows >= 3 && blows <= 6, "However hard it is hit, a copy takes a few blows (" + blows + ")");
            h.assertTrue(first.self.isRemoved() && e.sylar.getHealth() < health && e.duel.stance > guard, "Broken, it costs him health and guard");
            h.assertTrue(e.duel.reeling == 0, "With another still out he keeps his feet");
            var second = e.duel.copies.get(0);
            for (int i = 0; i < 60 && e.duel.copies.contains(second); i++) second.self.hurt(second.self.damageSources().playerAttack(p), 500);
            h.assertTrue(e.duel.copies.isEmpty() && e.duel.reeling > 0, "The last of them staggers him");
            quietly(e, InheritanceGeometry.COPIES_REEL + 5);
            // Now nobody touches them.
            split(h, e, p);
            for (int t = 0; t < InheritanceGeometry.SPLIT + 1; t++) quietly(e, 1);
            h.assertTrue(e.duel.copies.size() == 2, "Out again");
            for (int t = 0; t < InheritanceGeometry.COPIES_STAY + 120 && !e.duel.copies.isEmpty(); t++) { hold(e, party); e.duel.stance = 0.8F; e.duel.stanceAt = e.duel.ticks; quietly(e, 1); }
            h.assertTrue(e.duel.copies.isEmpty() && bodies(e).isEmpty() && e.duel.cameHome == 2, "Left alone they go home (" + e.duel.cameHome + ")");
            h.assertTrue(e.duel.stance < 0.8F && e.duel.reeling == 0, "and mend his guard (" + e.duel.stance + ")");
            h.assertTrue(e.duel.ready.get("copies") > e.duel.ticks, "He can't split again at once");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_24", timeoutTicks = 200)
    public static void hisCopiesNeverOutliveWhatHoldsThem(GameTestHelper h) {
        party(h, 4, true, 1, (e, party) -> {
            Runnable out = () -> { e.duel.broken = e.duel.reeling = 0; split(h, e, party.getFirst()); quietly(e, InheritanceGeometry.SPLIT + 5); h.assertTrue(!bodies(e).isEmpty(), "They are out"); };
            out.run();
            e.duel.down(20, 0);
            h.assertTrue(e.duel.copies.isEmpty() && bodies(e).isEmpty(), "His guard breaks and they are gone");
            quietly(e, 40);
            out.run();
            Dampening.quiet(party.getFirst(), e.sylar, 200);
            quietly(e, 1);
            h.assertTrue(e.duel.copies.isEmpty() && bodies(e).isEmpty(), "A dampener takes the gift, and them with it");
            Dampening.clear();
            e.sylar.removeEffect(com.jayptucker.heroesevolved.registry.ModItems.DAMPENED);
            out.run();
            e.sylar.setHealth(e.sylar.getMaxHealth() * 0.6F);
            e.phaseChange();
            h.assertTrue(e.phase == 2 && bodies(e).isEmpty(), "They go as he changes");
            for (int i = 0; i < 200 && e.duel.changing >= 0; i++) e.tick();
            hush(e);
            out.run();
            e.sylar.setHealth(1);
            e.sylar.invulnerableTime = 0;
            e.sylar.hurt(e.sylar.damageSources().playerAttack(party.getFirst()), 200);
            h.assertTrue(e.stage == EndBattle.VICTORY && bodies(e).isEmpty(), "and none is left standing in his ending");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_25", timeoutTicks = 200)
    public static void aPowerThatOpensThingsBreaksACopySooner(GameTestHelper h) {
        party(h, 4, true, 1, (e, party) -> {
            split(h, e, party.getFirst());
            apart(e);
            var copy = e.duel.copies.getFirst();
            h.assertTrue(copy.self.lock() == com.jayptucker.heroesevolved.combat.BossLocks.Lock.SHIELD, "An aimed power can answer a copy as it can him");
            var strong = com.jayptucker.heroesevolved.combat.BossLocks.key(party.getFirst(), com.jayptucker.heroesevolved.combat.BossLocks.Lock.SHIELD);
            h.assertTrue(strong != null, "Fire opens a guard");
            int uses = 0;
            while (e.duel.copies.contains(copy) && uses < 10) { copy.self.answered(party.getFirst(), strong); uses++; }
            h.assertTrue(uses == 3, "Three of them break it (" + uses + ")");
            for (var left : List.copyOf(e.duel.copies)) left.self.kill();
            h.assertTrue(e.duel.copies.isEmpty(), "and a kill command ends the rest");
        });
    }

    // ------------------------------------------------------------------ the end of his reveal: the charge they walked in wearing

    /** The same four, and he is revealing himself: {@code before} ticks short of where his fight would begin. */
    private static void reveal(GameTestHelper h, int size, boolean returning, int before, Body body) {
        party(h, size, true, 1, (e, party) -> {
            e.duel.end();
            e.duel = null;
            if (returning) { e.sylar.discard(); e.sylar = null; e.waiting(); }
            e.stage = EndBattle.CHANGE;
            e.lay = e.sylar.position();
            e.stageAge = (returning ? EndGeometry.RETURN_TICKS : EndGeometry.CHANGE_TICKS) - before;
            body.run(e, party);
        });
    }
    private static void ticks(EndBattle.Encounter e, int n) { for (int i = 0; i < n; i++) e.tick(); }

    @GameTest(template = "rewind_empty", batch = "endparty_26", timeoutTicks = 200)
    public static void heTakesTheChargeOutOfTheirArmorBeforeHisFight(GameTestHelper h) {
        reveal(h, 4, false, 1, (e, party) -> {
            // Two of the four wear a charge, one of those half of one; the other two wear none.
            EnergyStorage full = suit(party.get(0)), half = suit(party.get(2));
            half.extractEnergy(FULL / 2, false);
            e.tick();
            h.assertTrue(e.stage == EndBattle.CHANGE && e.free != null && e.free.status().contains("2 suits"), "He hears both of them, and his fight waits (" + EndBattle.status(e.level.getServer()) + ")");
            ticks(e, EndGeometry.FREE_BOLT - 1);
            h.assertTrue(full.getEnergyStored() == FULL && half.getEnergyStored() == FULL / 2 && !e.sylar.supercharged(), "Nothing leaves them before his bolts stand");
            ticks(e, (EndGeometry.FREE_DRY - EndGeometry.FREE_BOLT) / 2);
            h.assertTrue(Math.abs(full.getEnergyStored() / (double) FULL - 0.5) < 0.05 && Math.abs(half.getEnergyStored() / (double) FULL - 0.25) < 0.05,
                    "Half way through, half of what each had is gone (" + full.getEnergyStored() + ", " + half.getEnergyStored() + ")");
            ticks(e, EndGeometry.FREE_DRY - e.free.age());
            h.assertTrue(full.getEnergyStored() == 0 && half.getEnergyStored() == 0, "Then both are empty on the same tick (" + full.getEnergyStored() + ", " + half.getEnergyStored() + ")");
            h.assertTrue(!e.sylar.supercharged(), "He hasn't let it out yet");
            ticks(e, EndGeometry.FREE_BURST - e.free.age());
            h.assertTrue(e.sylar.supercharged() && e.stage == EndBattle.CHANGE, "It bursts out of him");
            while (e.stage == EndBattle.CHANGE && e.free.age() < EndGeometry.FREE_TICKS + 5) { full.receiveEnergy(FULL, false); e.tick(); }
            hush(e);
            h.assertTrue(e.stage == EndBattle.SYLAR && e.free == null, "and his fight begins once he has told them what they are");
            h.assertTrue(e.sylar.supercharged() && e.duel.supercharge == InheritanceGeometry.supercharged(2) && e.duel.supercharge > InheritanceGeometry.supercharged(1),
                    "He goes into it with what two suits held (x" + e.duel.supercharge + ")");
            for (ServerPlayer p : party) h.assertTrue(p.getHealth() == p.getMaxHealth(), "Nobody is hurt by any of it");
            for (int i = 0; i < SuitDrain.HOLDS - 4; i++) { full.receiveEnergy(FULL, false); quietly(e, 1); }
            h.assertTrue(full.getEnergyStored() == 0, "and nothing charges their armor as it begins (" + full.getEnergyStored() + ")");
            quietly(e, 8);
            full.receiveEnergy(FULL, false);
            quietly(e, 1);
            h.assertTrue(full.getEnergyStored() == FULL, "until a few seconds in (" + full.getEnergyStored() + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_27", timeoutTicks = 200)
    public static void withNoChargeWornHisFightBeginsWhenItAlwaysDid(GameTestHelper h) {
        reveal(h, 4, false, 3, (e, party) -> {
            suit(party.get(1)).extractEnergy(FULL, false);
            party.get(2).setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            ticks(e, 2);
            h.assertTrue(e.stage == EndBattle.CHANGE, "He is still talking");
            h.assertTrue(!e.toFreeEnergy(), "The console has nothing to skip to");
            e.tick();
            h.assertTrue(e.free == null && e.closing != null, "An empty suit and plain armor are nothing to him: he goes on to his last words");
            ticks(e, e.closing.length);
            h.assertTrue(e.stage == EndBattle.SYLAR && e.duel.supercharge == 1 && !e.sylar.supercharged(), "and he fights, with nothing in him");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_28", timeoutTicks = 200)
    public static void breakingHisGuardKnocksTheirChargeOutOfHim(GameTestHelper h) {
        party(h, 4, true, 1, (e, party) -> {
            float plain = e.duel.strength();
            e.duel.wear(1);
            int down = e.duel.broken;
            h.assertTrue(down > 0, "His guard breaks");
            quietly(e, down + 30);
            e.duel.supercharge(InheritanceGeometry.supercharged(4));
            h.assertTrue(e.sylar.supercharged() && Math.abs(e.duel.strength() / plain - InheritanceGeometry.supercharged(4)) < 0.001, "With it in him his blows are worth more (x" + e.duel.strength() / plain + ")");
            e.sylar.inheritancePose(1, com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.NONE, false, false);
            h.assertTrue(e.sylar.supercharged(), "It stays on him however he stands");
            h.assertTrue(e.duel.status().contains("supercharged"), "and the console says so");
            e.duel.wear(1);
            h.assertTrue(e.duel.broken == down + InheritanceGeometry.GROUNDED, "Breaking his guard leaves him down longer (" + e.duel.broken + " against " + down + ")");
            h.assertTrue(!e.sylar.supercharged() && e.duel.supercharge == 1 && Math.abs(e.duel.strength() - plain) < 0.001, "and it is gone from him");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_29", timeoutTicks = 200)
    public static void comeBackWithItChargedAndHeTakesItAgain(GameTestHelper h) {
        reveal(h, 4, true, 1, (e, party) -> {
            EnergyStorage cell = suit(party.get(3));
            e.tick();
            h.assertTrue(e.returning && e.free != null, "He hears it when they come back to him, too");
            ticks(e, EndGeometry.FREE_TICKS);
            h.assertTrue(e.stage == EndBattle.SYLAR && cell.getEnergyStored() == 0 && e.duel.supercharge == InheritanceGeometry.supercharged(1), "and takes it (" + cell.getEnergyStored() + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_30", timeoutTicks = 200)
    public static void whoHeTakesOutOfTheAirLandsUnhurtAndTheConsoleCanCutItShort(GameTestHelper h) {
        reveal(h, 2, false, 400, (e, party) -> {
            ServerPlayer flyer = party.get(1);
            suit(flyer);
            h.assertTrue(e.toFreeEnergy(), "The console skips to it");
            ticks(e, 1 + EndGeometry.FREE_BOLT + 5);
            h.assertTrue(e.free != null && e.free.age() == EndGeometry.FREE_BOLT + 5, "His bolts are standing (" + e.free.age() + ")");
            flyer.setOnGround(false);
            e.tick();
            flyer.fallDistance = 60;
            e.tick();
            h.assertTrue(flyer.fallDistance == 0, "Whoever was flying on it falls as if from nowhere (" + flyer.fallDistance + ")");
            flyer.setOnGround(true);
            e.tick();
            flyer.setOnGround(false);
            flyer.fallDistance = 7;
            e.free = null;
            e.suits.tick();
            h.assertTrue(flyer.fallDistance == 7, "but only until they land");
            flyer.setOnGround(true);
            // Cut short before it burst out of him, he has nothing of it.
            e.beginSylar();
            h.assertTrue(e.stage == EndBattle.SYLAR && e.duel.supercharge == 1 && !e.sylar.supercharged(), "Skipped to his fight, he hasn't had it");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endparty_31", timeoutTicks = 200)
    public static void heGetsOnWithItIfWhoeverHeHeardIsGone(GameTestHelper h) {
        reveal(h, 4, false, 1, (e, party) -> {
            suit(party.get(1));
            ticks(e, 10);
            h.assertTrue(e.free != null, "He has heard it");
            party.get(1).setHealth(0);
            ticks(e, 2);
            h.assertTrue(e.stage == EndBattle.CHANGE && e.closing != null, "With nobody left to take it from, he goes on");
            ticks(e, e.closing.length);
            h.assertTrue(e.stage == EndBattle.SYLAR && e.duel.supercharge == 1, "and fights");
        });
    }

    // ------------------------------------------------------------------ the real thing

    /**
     * Powered armor that players really wear, where its mod is there to test with (it isn't on GitHub: run it with their jars in
     * the game, docs/agents/testing.md). Each piece is filled through its own Forge Energy store, as a charger does it.
     */
    private static final List<String> REAL = List.of("mekanism:mekasuit_helmet", "mekanism:mekasuit_bodyarmor", "mekanism:mekasuit_pants", "mekanism:mekasuit_boots", "mekanism:free_runners",
            "advanced_ae:quantum_helmet", "advanced_ae:quantum_chestplate", "advanced_ae:quantum_leggings", "advanced_ae:quantum_boots", "ironjetpacks:jetpack");

    private static net.neoforged.neoforge.energy.IEnergyStorage store(ItemStack stack) { return stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM); }
    private static double fullness(ItemStack stack) { var cell = store(stack); return cell == null || cell.getMaxEnergyStored() <= 0 ? -1 : cell.getEnergyStored() / (double) cell.getMaxEnergyStored(); }
    private static void charge(ItemStack stack) {
        for (int i = 0; i < 20_000; i++) if (store(stack).receiveEnergy(Integer.MAX_VALUE, false) <= 0) return;
    }
    /** One of {@code id}, charged; or null where its mod isn't loaded. */
    private static ItemStack real(String id) {
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse(id)).orElse(null);
        if (item == null) return null;
        ItemStack stack = new ItemStack(item);
        // (A jetpack is only one once it knows which: the first of them its own creative tab holds.)
        if (fullness(stack) < 0) for (var tab : net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB) for (ItemStack made : tab.getDisplayItems()) if (made.is(item) && fullness(made) >= 0) { stack = made.copy(); break; }
        if (fullness(stack) >= 0) charge(stack);
        return stack;
    }

    @GameTest(template = "rewind_empty", batch = "endparty_14", timeoutTicks = 1200)
    public static void realPoweredArmorIsDrainedByBothOfThem(GameTestHelper h) {
        List<String> found = new ArrayList<>(), missing = new ArrayList<>();
        for (boolean sylar : new boolean[] {true, false}) party(h, 1, sylar, 1, (e, party) -> {
            net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(e.level.enabledFeatures(), true, e.level.registryAccess());
            String who = sylar ? "Sylar" : "The Dragon";
            for (String id : REAL) {
                ItemStack made = real(id);
                if (made == null) { if (sylar) missing.add(id); continue; }
                h.assertTrue(fullness(made) > 0.9, id + " takes a charge to test with (" + fullness(made) + ")");
                ServerPlayer p = party.getFirst();
                for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor()) p.setItemSlot(slot, ItemStack.EMPTY);
                e.suits.clear();
                p.setItemSlot(p.getEquipmentSlotForItem(made), made);
                ItemStack worn = p.getItemBySlot(p.getEquipmentSlotForItem(made));
                double full = fullness(worn), last = full;
                StringBuilder went = new StringBuilder();
                int blows = 0;
                while (last > 0 && blows < 40) {
                    if (sylar) e.duel.land(p, 15, false, e.sylar.position()); else e.seal.hit(p, Move.BITE, 15);
                    double now = fullness(worn);
                    went.append(String.format(" %.0f%%", now * 100));
                    h.assertTrue(now < last, who + "'s blow takes charge out of " + id + " (" + last + " to " + now + ")");
                    last = now; blows++;
                    heal(p);
                }
                h.assertTrue(last <= 0 && blows <= 10, who + " leaves " + id + " flat in a handful of blows (" + blows + ")");
                charge(worn);
                e.suits.tick();
                h.assertTrue(fullness(worn) <= 0.001, id + " can't be filled straight back up (" + fullness(worn) + ")");
                found.add(who + " / " + id + ":" + went);
                if (!sylar) continue;
                // His bolt at the reveal: the same charge drawn out evenly, a little each tick, until none is left.
                e.suits.clear();
                charge(worn);
                double whole = fullness(worn), half = -1;
                for (int left = EndGeometry.FREE_DRY - EndGeometry.FREE_BOLT; left > 0; left--) {
                    h.assertTrue(e.suits.drawOut(p, (left - 1) / (float) left, SuitDrain.HOLDS), id + " still has some for him with " + left + " ticks to go");
                    if (left == (EndGeometry.FREE_DRY - EndGeometry.FREE_BOLT) / 2 + 1) half = fullness(worn);
                }
                h.assertTrue(whole > 0.9 && Math.abs(half - whole / 2) < 0.03 && fullness(worn) <= 0, "His bolt empties " + id + " evenly (" + whole + ", " + half + ", " + fullness(worn) + ")");
                charge(worn);
                e.suits.tick();
                h.assertTrue(fullness(worn) <= 0.001, id + " can't be filled straight back up after it (" + fullness(worn) + ")");
            }
        });
        for (String line : found) com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("Real powered armor: {}", line);
        if (!missing.isEmpty()) com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("Real powered armor not here, so NOT tested: {}", missing);
    }
}
