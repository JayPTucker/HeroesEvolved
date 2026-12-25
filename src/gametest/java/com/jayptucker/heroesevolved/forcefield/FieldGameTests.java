package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.dungeon.FreighterGameTests;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.forcefield.ForceFieldGeneratorBlockEntity.Doing;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.network.FieldActionPayload;
import com.jayptucker.heroesevolved.network.FieldScreenPayload;
import com.jayptucker.heroesevolved.network.FieldTouchPayload;
import com.jayptucker.heroesevolved.network.FieldsPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

import static com.jayptucker.heroesevolved.forcefield.FieldGeometry.*;

/**
 * Somebody's own force field (docs/force-field.md): who and what it stops, that whoever is inside can leave, what it burns, what
 * a Field Coil buys, that only True Blue breaks it, and where it may not stand. The quest places' walls are tested with their
 * quests ({@code reborn/ShipGameTests}, {@code reborn/NoonGameTests}).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FieldGameTests {
    private FieldGameTests() {}

    /** The shape says what it means, each level is worth more than the last, and every word the screen can show exists. */
    @GameTest(template = "rewind_empty", batch = "force_field.numbers", timeoutTicks = 100)
    public static void itsShapeAndItsLevelsAddUp(GameTestHelper h) {
        Shape ball = Shape.ball(new Vec3(3, 70, 3), 8), box = Shape.round(new net.minecraft.world.phys.AABB(0, 60, 0, 40, 80, 20), 24);
        for (Shape shape : List.of(ball, box)) {
            Vec3 from = shape.centre().add(shape.half().x + 60, 5, 11), way = shape.centre().subtract(from).normalize();
            double d = shape.meets(from, way, 200);
            h.assertTrue(d > 0 && Math.abs(shape.off(from.add(way.scale(d)))) < .05, "A line meets it where it is: " + d);
            h.assertTrue(shape.meets(from, way, d - 2) < 0 && shape.meets(from, way.scale(-1), 200) < 0, "and not before, nor behind");
            h.assertTrue(shape.holds(shape.centre()) && !shape.holds(from) && Math.abs(shape.off(shape.surface(from, 1.5)) - 1.5) < .01, "Its inside is inside");
            h.assertTrue(Math.abs(shape.off(shape.surface(shape.centre().add(.3, 0, .2), 0))) < .01, "The way out from the middle leads out");
        }
        h.assertTrue(ball.touches(Shape.ball(new Vec3(18.9, 70, 3), 8)) && !ball.touches(Shape.ball(new Vec3(19.1, 70, 3), 8)), "Two of them touch when they do");
        for (int n = 2; n <= LEVELS; n++) h.assertTrue(radius(n) > radius(n - 1) && upkeep(n) > upkeep(n - 1) && skins(n) > skins(n - 1) && downTicks(n) < downTicks(n - 1) && coils(n) > coils(n - 1) && battery(n) > battery(n - 1), "Level " + n + " is worth more, and costs more");
        h.assertTrue(skins(LEVELS) * BURNS < 64 && NOONDAY_SKINS * BURNS < 64, "One whole beam goes through the thickest there is");
        Language words = Language.getInstance();
        for (Doing doing : Doing.values()) if (doing != Doing.REFUSED) h.assertTrue(words.has("force_field.heroesevolved.doing." + doing.name().toLowerCase(Locale.ROOT)), "Unsaid: " + doing);
        for (Doing doing : Doing.values()) h.assertTrue(words.has("jade.heroesevolved.force_field." + doing.name().toLowerCase(Locale.ROOT)), "Jade doesn't say " + doing);
        for (String why : List.of("elsewhere", "quest", "town", "village", "station", "other")) h.assertTrue(words.has("force_field.heroesevolved.refused." + why), "Unsaid: " + why);
        for (String said : List.of("done", "coils", "highest", "yours")) h.assertTrue(words.has("force_field.heroesevolved.said." + said), "Unsaid: " + said);
        h.succeed();
    }

    /** Single-player sends none of this as bytes, so nothing else would notice a field read in the wrong order. */
    @GameTest(template = "rewind_empty", batch = "force_field.numbers", timeoutTicks = 100)
    public static void whatTheClientsAreToldSurvivesTheWire(GameTestHelper h) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        Shape ball = Shape.ball(new Vec3(-30_000_000.25, 71.5, 5.5), 8), box = new Shape(new Vec3(1, 2, 3), new Vec3(31, 30, 20.5), 24);
        var fields = new FieldsPayload(List.of(new FieldsPayload.Field(300, ball, 5, 0x6FE8D2, true, false, 8_400_000_123L, 2.25F, new Vec3(4, 5, 6), true), new FieldsPayload.Field(1, box, 4, 0xFFB45A, false, true, 7, 0, Vec3.ZERO, false)));
        FieldsPayload.STREAM_CODEC.encode(buf, fields);
        h.assertTrue(FieldsPayload.STREAM_CODEC.decode(buf).equals(fields), "The walls round somebody");
        var page = new FieldScreenPayload(new BlockPos(-9, 200, 77), 5, 2, 50_000_000, true, false, true, Doing.BROKEN.ordinal(), 599, "station", "SixteenCharsName", FieldScreenPayload.OPENS);
        FieldScreenPayload.STREAM_CODEC.encode(buf, page);
        h.assertTrue(FieldScreenPayload.STREAM_CODEC.decode(buf).equals(page), "Its page");
        for (FieldActionPayload.What what : FieldActionPayload.What.values()) {
            var press = new FieldActionPayload(new BlockPos(3, -60, -3), what, 5);
            FieldActionPayload.STREAM_CODEC.encode(buf, press);
            h.assertTrue(FieldActionPayload.STREAM_CODEC.decode(buf).equals(press), "A button of it");
        }
        var touch = new FieldTouchPayload(9, new Vec3(.1, .2, .3), .6F);
        FieldTouchPayload.STREAM_CODEC.encode(buf, touch);
        h.assertTrue(FieldTouchPayload.STREAM_CODEC.decode(buf).equals(touch) && buf.readableBytes() == 0, "A touch, and nothing left over");
        h.succeed();
    }

    /** Strangers are put back however they got in; its people, their pets and whoever's bed is there walk through; whoever is inside may leave. */
    @GameTest(template = "rewind_empty", batch = "force_field.people", timeoutTicks = 1200)
    public static void itStopsStrangersAndNobodyElse(GameTestHelper h) {
        Ground s = new Ground(h, 1);
        ServerPlayer owner = s.one(NewPowers.REDSHIFT, s.out(12)), stranger = s.one(NewPowers.SHADE, s.out(14)), caught = s.one(NewPowers.ENTROPY, s.at(3, 0, 0)), lodger = s.one(NewPowers.HEAVYWEIGHT, s.out(16));
        lodger.setRespawnPosition(s.world.dimension(), s.at.offset(2, 0, 2), 0, true, false);
        s.generator.owned(owner.getUUID(), "Owner");
        TamableAnimal dog = s.add(EntityType.WOLF, s.out(13));
        dog.tame(owner);
        Mob neighbour = s.add(EntityType.WANDERING_TRADER, s.out(17));
        neighbour.setNoAi(true);
        s.play(List.of(
                s::up,
                s.wait(3),
                () -> { for (ServerPlayer p : List.of(owner, stranger, lodger)) p.setPos(s.at(-3, 0, 1)); dog.setPos(s.at(-2, 0, 1)); neighbour.setPos(s.at(2, 0, -2)); return true; },
                s.wait(3),
                () -> {
                    h.assertTrue(s.inside(owner), "Its owner walks through it");
                    h.assertTrue(s.inside(dog), "and so does their dog");
                    h.assertTrue(s.inside(neighbour), "and anybody who only comes to trade");
                    h.assertTrue(s.inside(lodger), "and whoever sleeps there");
                    h.assertTrue(!s.inside(stranger) && stranger.position().distanceTo(s.out(14)) < 1, "A stranger is put back where they stood, however they got in: " + stranger.position());
                    h.assertTrue(s.inside(caught), "Whoever it shut round may stay");
                    h.assertTrue(!s.world.mayInteract(stranger, s.at.above(3)) && s.world.mayInteract(owner, s.at.above(3)), "Nor do a stranger's hands reach in");
                    h.assertTrue(s.world.mayInteract(caught, s.at.offset(2, 0, 0)) && !s.world.mayInteract(caught, s.at), "Whoever is caught inside may dig their way about, but not at what holds it up");
                    caught.setPos(s.out(12));
                    return true;
                },
                s.wait(3),
                () -> { h.assertTrue(!s.inside(caught) && caught.position().distanceTo(s.out(12)) < 1, "They may leave: " + caught.position()); caught.setPos(s.at(3, 0, 0)); return true; },
                s.wait(3),
                () -> {
                    h.assertTrue(!s.inside(caught), "but not come back");
                    // (Straight down on it, and up out of the ground.)
                    stranger.setPos(s.at(0, 6, 0)); caught.setPos(s.at(0, -6, 0));
                    return true;
                },
                s.wait(3),
                () -> { h.assertTrue(!s.inside(stranger) && !s.inside(caught), "It is as shut over the top and underneath"); s.generator.anyone(true); stranger.setPos(s.at(3, 0, 0)); return true; },
                s.wait(3),
                () -> { h.assertTrue(s.inside(stranger), "Told to let anyone in, it does"); return true; }));
    }

    /** Monsters, arrows, blows, blasts and water stop at it, from both sides; and none of that so much as marks it. */
    @GameTest(template = "rewind_empty", batch = "force_field.things", timeoutTicks = 1200)
    public static void nothingCrossesIt(GameTestHelper h) {
        Ground s = new Ground(h, 2);
        ServerPlayer owner = s.one(NewPowers.REDSHIFT, s.at(2, 0, 2)), stranger = s.one(NewPowers.SHADE, s.out(18));
        s.generator.owned(owner.getUUID(), "Owner");
        Mob zombie = s.add(EntityType.HUSK, s.out(17)), theirs = s.add(EntityType.HUSK, s.at(4, 0, 0));
        zombie.setNoAi(true); theirs.setNoAi(true);
        BlockPos in = BlockPos.containing(s.out(12)), out = BlockPos.containing(s.out(16));
        Arrow[] shot = {null, null};
        float[] health = {0};
        s.play(List.of(
                s::up,
                s.wait(3),
                () -> {
                    zombie.setPos(s.at(-3, 0, 0));
                    shot[0] = s.arrow(s.out(18).add(0, 1, 0), 1.6);
                    shot[1] = s.arrow(s.out(8).add(0, 1, 0), -1.6);
                    health[0] = theirs.getHealth();
                    theirs.hurt(s.world.damageSources().playerAttack(stranger), 6);
                    h.assertTrue(theirs.getHealth() == health[0], "A blow from outside doesn't land inside");
                    zombie.hurt(s.world.damageSources().playerAttack(owner), 6);
                    return true;
                },
                s.wait(20),
                () -> {
                    h.assertTrue(!s.inside(zombie), "A monster is put back out: " + zombie.position());
                    h.assertTrue(s.inside(theirs), "One that was inside already is still there");
                    h.assertTrue(!s.inside(shot[0]) && s.inside(shot[1]), "A shot stops at it, coming and going: " + s.off(shot[0]) + ", " + s.off(shot[1]));
                    s.world.setBlock(in, Blocks.GLASS.defaultBlockState(), 2);
                    s.world.setBlock(out, Blocks.GLASS.defaultBlockState(), 2);
                    health[0] = owner.getHealth();
                    s.world.explode(null, out.getX() + 2.5, out.getY() + 1, out.getZ() + .5, 8, Level.ExplosionInteraction.TNT);
                    h.assertTrue(s.world.getBlockState(in).is(Blocks.GLASS) && !s.world.getBlockState(out).is(Blocks.GLASS), "A blast breaks what is on its own side of it");
                    h.assertTrue(owner.getHealth() == health[0], "and hurts nobody on the other");
                    h.assertTrue(s.generator.field().shut() && s.generator.field().burnt() == 0, "None of it marks the wall");
                    s.floor();
                    s.world.setBlockAndUpdate(BlockPos.containing(s.out(15.5)), Blocks.WATER.defaultBlockState());
                    return true;
                },
                s.wait(60),
                () -> {
                    boolean ran = false;
                    for (BlockPos p : BlockPos.betweenClosed(s.at.offset(-24, 0, -24), s.at.offset(24, 0, 24))) if (s.world.getBlockState(p).getBlock() instanceof LiquidBlock) {
                        h.assertTrue(!s.generator.field().shape().holds(Vec3.atCenterOf(p)), "Water ran in at " + p.subtract(s.at));
                        ran |= !p.equals(BlockPos.containing(s.out(15.5)));
                    }
                    h.assertTrue(ran, "(It ran everywhere else.)");
                    return true;
                }));
    }

    /** It burns Forge Energy, whatever feeds it, and gives none back; dry, or with a signal, the wall is gone; fed again, it is back. */
    @GameTest(template = "rewind_empty", batch = "force_field.power", timeoutTicks = 1200)
    public static void itRunsOnForgeEnergyAndNothingElse(GameTestHelper h) {
        Ground s = new Ground(h, 1);
        s.generator.fill(-battery(1));
        int[] had = {0};
        s.play(List.of(
                () -> s.generator.doing() == Doing.UNPOWERED,
                () -> {
                    h.assertTrue(!s.generator.field().standing(), "Empty, there is no wall");
                    var side = s.world.getCapability(Capabilities.EnergyStorage.BLOCK, s.at, Direction.NORTH);
                    h.assertTrue(side != null && side.receiveEnergy(120_000, false) == 120_000 && side.extractEnergy(1_000, false) == 0 && !side.canExtract(), "Any side takes Forge Energy, and gives none back");
                    return true;
                },
                s::up,
                () -> { had[0] = s.generator.stored(); return true; },
                s.wait(9),
                () -> {
                    int used = had[0] - s.generator.stored();
                    h.assertTrue(used >= 9 * upkeep(1) && used <= 12 * upkeep(1), "It burns " + upkeep(1) + " a tick: " + used);
                    h.assertTrue(s.world.getBlockState(s.at).getValue(ForceFieldGeneratorBlock.ACTIVE), "and is seen to");
                    return true;
                },
                () -> s.generator.doing() == Doing.UNPOWERED,
                () -> { h.assertTrue(!s.generator.field().standing() && s.generator.stored() < upkeep(1), "Dry, it goes"); s.generator.fill(500_000); return true; },
                s::up,
                () -> { s.world.setBlockAndUpdate(s.at.north(), Blocks.REDSTONE_BLOCK.defaultBlockState()); return true; },
                s.wait(3),
                () -> { h.assertTrue(s.generator.doing() == Doing.SIGNAL && !s.generator.field().standing(), "A signal holds it off"); s.world.removeBlock(s.at.north(), false); return true; },
                s::up,
                () -> { s.generator.on(false); return true; },
                s.wait(3),
                () -> { h.assertTrue(s.generator.doing() == Doing.OFF && !s.generator.field().standing(), "and so does its own switch"); had[0] = s.generator.stored(); return true; },
                s.wait(5),
                () -> { h.assertTrue(s.generator.stored() == had[0], "Off, it burns nothing"); return true; }));
    }

    /** Coils raise it a level at a time, all of a level's at once; its wall can be kept closer for less; and its item keeps both. */
    @GameTest(template = "rewind_empty", batch = "force_field.levels", timeoutTicks = 1200)
    public static void coilsRaiseItAndItKeepsWhatItHas(GameTestHelper h) {
        Ground s = new Ground(h, 1);
        ServerPlayer owner = s.one(NewPowers.REDSHIFT, s.at(2, 0, 2)), stranger = s.one(NewPowers.SHADE, s.at(-2, 0, 2));
        s.generator.owned(owner.getUUID(), "Owner");
        s.play(List.of(
                s::up,
                () -> {
                    h.assertTrue(s.generator.upgrade(owner).equals("coils") && s.generator.fieldLevel() == 1, "Not without the coils");
                    int all = 0;
                    for (int n = 2; n <= LEVELS; n++) all += coils(n);
                    owner.getInventory().add(new ItemStack(ModItems.FIELD_COIL.get(), all));
                    for (int n = 2; n <= LEVELS; n++) {
                        all -= coils(n);
                        h.assertTrue(s.generator.upgrade(owner).equals("done") && s.generator.fieldLevel() == n && s.generator.reach() == n, "Level " + n);
                        h.assertTrue(owner.getInventory().countItem(ModItems.FIELD_COIL.get()) == all, "takes " + coils(n) + ": " + owner.getInventory().countItem(ModItems.FIELD_COIL.get()) + " left");
                    }
                    h.assertTrue(s.generator.upgrade(owner).equals("highest"), "There is nothing over five");
                    h.assertTrue(s.generator.mayChange(owner) && !s.generator.mayChange(stranger), "It is nobody else's to change");
                    s.generator.fill(battery(LEVELS));
                    s.generator.reach(2);
                    return true;
                },
                s::up,
                () -> {
                    h.assertTrue(s.generator.shape().r() == radius(2) && s.generator.field().skins() == LEVELS, "Kept closer, it is as thick");
                    int before = s.generator.stored();
                    s.generator.work(s.world);
                    h.assertTrue(before - s.generator.stored() == upkeep(2), "and burns what a wall that size does");
                    var drops = Block.getDrops(s.world.getBlockState(s.at), s.world, s.at, s.generator);
                    h.assertTrue(drops.size() == 1 && drops.getFirst().getOrDefault(ModItems.FIELD_LEVEL.get(), 1) == LEVELS && drops.getFirst().getOrDefault(ModItems.STORED_ENERGY.get(), 0) == s.generator.stored(), "Picked up, it keeps its level and its charge: " + drops);
                    var saved = s.generator.saveWithoutMetadata(s.world.registryAccess());
                    var again = new ForceFieldGeneratorBlockEntity(s.at, s.world.getBlockState(s.at));
                    again.loadWithComponents(saved, s.world.registryAccess());
                    h.assertTrue(again.fieldLevel() == LEVELS && again.reach() == 2 && again.stored() == s.generator.stored() && owner.getUUID().equals(again.owner()), "Saved and loaded, it is the same");
                    return true;
                }));
    }

    /** From level 2 no monster comes out of the dark inside it, and from level 3 its nights are a town's. */
    @GameTest(template = "rewind_empty", batch = "force_field.nights", timeoutTicks = 600)
    public static void aGoodOneIsSafeByNight(GameTestHelper h) {
        Ground s = new Ground(h, 1);
        s.play(List.of(
                s::up,
                () -> { h.assertTrue(!Fields.shelters(s.world, s.at.above(2)), "Not the first"); s.generator.setLevel(3); return true; },
                s::up,
                () -> {
                    h.assertTrue(Fields.shelters(s.world, s.at.above(2)) && !Fields.shelters(s.world, s.at.offset(radius(3) + 2, 0, 0)), "The third keeps the Endborn off whoever is in it");
                    h.assertTrue(s.spawns(s.at(4, 0, 0)) == net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result.FAIL, "No monster appears in there");
                    h.assertTrue(s.spawns(s.out(radius(3) + 4)) != net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result.FAIL, "and out here they do");
                    return true;
                }));
    }

    /** True Blue goes through it a skin at a time, and then it is down for a while; its owner's own beam passes through. */
    @GameTest(template = "rewind_empty", batch = "force_field.beam", timeoutTicks = 2400)
    public static void onlyTrueBlueBreaksIt(GameTestHelper h) {
        Ground s = new Ground(h, LEVELS);
        s.generator.reach(1);
        ServerPlayer owner = s.one(NewPowers.REDSHIFT, s.at(2, 0, 2));
        s.generator.owned(owner.getUUID(), "Owner");
        ServerPlayer aurora = s.one(NewPowers.AURORA, s.at(-.8, 0, -13)), sunborn = s.one(NewPowers.SUNBORN, s.at(.8, 0, -13));
        float[] most = {0};
        long[] began = {0};
        s.play(List.of(
                s::up,
                () -> { TrueBlue.start(new TrueBlue.Pair(aurora, sunborn)); began[0] = s.world.getGameTime(); return true; },
                () -> {
                    ForceField f = s.generator.field();
                    if (f.shut()) { h.assertTrue(f.burnt() >= most[0] && f.front().r() <= radius(1), "Skin after skin: " + f.burnt()); most[0] = f.burnt(); return false; }
                    return true;
                },
                () -> {
                    h.assertTrue(most[0] > LEVELS - 1, "All five had to go: " + most[0]);
                    h.assertTrue(s.world.getGameTime() - began[0] >= LEVELS * BURNS, "One at a time");
                    return true;
                },
                s.wait(3),
                () -> {
                    h.assertTrue(s.generator.doing() == Doing.BROKEN && s.generator.down() > downTicks(LEVELS) - 200 && !s.generator.field().standing(), "It is down for " + downMinutes(LEVELS) + " minutes: " + s.generator.down());
                    TrueBlue.stop(aurora);
                    aurora.setPos(s.at(2, 0, -2));
                    return true;
                },
                s.wait(3),
                () -> { h.assertTrue(s.inside(aurora), "and anybody may walk in"); s.generator.mended(); s.generator.owned(sunborn.getUUID(), "Sunborn"); aurora.setPos(s.at(-.8, 0, -13)); return true; },
                s::up,
                () -> { TrueBlue.start(new TrueBlue.Pair(aurora, sunborn)); return true; },
                s.wait(70),
                () -> { h.assertTrue(s.generator.field().shut() && s.generator.field().burnt() == 0, "Their own wall they shoot straight through"); return true; }));
    }

    /** Half burnt, it grows back. */
    @GameTest(template = "rewind_empty", batch = "force_field.grows", timeoutTicks = 1200)
    public static void whatTheBeamLeavesGrowsBack(GameTestHelper h) {
        Ground s = new Ground(h, 3);
        s.generator.reach(1);
        s.generator.owned(java.util.UUID.randomUUID(), "Nobody");
        ServerPlayer aurora = s.one(NewPowers.AURORA, s.at(-.8, 0, -13)), sunborn = s.one(NewPowers.SUNBORN, s.at(.8, 0, -13));
        s.play(List.of(
                s::up,
                () -> { TrueBlue.start(new TrueBlue.Pair(aurora, sunborn)); return true; },
                () -> s.generator.field().burnt() > 1.4F,
                () -> { TrueBlue.stop(aurora); return true; },
                s.wait(HEALS_AFTER + 20),
                () -> { h.assertTrue(s.generator.field().shut() && s.generator.field().burnt() < 1.45F, "It begins to mend: " + s.generator.field().burnt()); return true; },
                () -> s.generator.field().burnt() == 0));
    }

    /** Not in the old world, not over somebody else's, nor where it would shut a village in; and then it burns nothing and says why. */
    @GameTest(template = "rewind_empty", batch = "force_field.ground", timeoutTicks = 1200)
    public static void itMayNotStandJustAnywhere(GameTestHelper h) {
        Ground s = new Ground(h, 1);
        ServerPlayer owner = s.one(NewPowers.REDSHIFT, s.at(2, 0, 2));
        s.generator.owned(owner.getUUID(), "Owner");
        Shape here = s.generator.shape();
        s.play(List.of(
                s::up,
                () -> {
                    h.assertTrue("elsewhere".equals(FieldGround.refuses(h.getLevel(), here, owner.getUUID(), null)), "Not in the old world");
                    h.assertTrue("other".equals(FieldGround.refuses(s.world, Shape.ball(here.centre().add(14, 0, 0), 8), java.util.UUID.randomUUID(), null)), "Not over a stranger's");
                    h.assertTrue(FieldGround.refuses(s.world, Shape.ball(here.centre().add(14, 0, 0), 8), owner.getUUID(), null) == null, "Two of your own may meet");
                    s.world.setBlockAndUpdate(s.at.offset(4, 0, 4), Blocks.BELL.defaultBlockState());
                    s.generator.on(true);
                    return true;
                },
                () -> s.generator.doing() == Doing.REFUSED,
                () -> {
                    h.assertTrue(!s.generator.field().standing() && "village".equals(FieldGround.refuses(s.world, here, owner.getUUID(), s.generator.field())), "Nor round a village's bell");
                    s.world.removeBlock(s.at.offset(4, 0, 4), false);
                    s.generator.on(true);
                    return true;
                },
                s::up));
    }

    /** The console: one given, brought down and mended, by hand and by command. */
    @GameTest(template = "rewind_empty", batch = "force_field.admin", timeoutTicks = 1200)
    public static void theConsoleHasAllOfIt(GameTestHelper h) {
        Ground s = new Ground(h, 2);
        ServerPlayer admin = s.one(NewPowers.REDSHIFT, s.out(20));
        s.generator.owned(java.util.UUID.randomUUID(), "Somebody");
        var server = h.getLevel().getServer();
        s.play(List.of(
                s::up,
                () -> {
                    FieldsAdmin.start(server, admin, 0);
                    FieldsAdmin.start(server, admin, 1);
                    h.assertTrue(admin.getInventory().countItem(ModItems.FIELD_COIL.get()) == 15 && admin.getInventory().countItem(ModItems.FORCE_FIELD_GENERATOR.get()) == 2, "Two generators and the coils");
                    h.assertTrue(FieldsAdmin.any() && FieldsAdmin.status(server).contains("Somebody's at " + s.at.toShortString() + ": level 2, 14 blocks, up"), "It says what stands: " + FieldsAdmin.status(server));
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "heroesevolved fields alldown");
                    return true;
                },
                s.wait(2),
                () -> {
                    h.assertTrue(s.generator.doing() == Doing.BROKEN, "Down it comes, by command: " + s.generator.doing());
                    FieldsAdmin.start(server, null, 4);
                    return true;
                },
                s::up,
                () -> { FieldsAdmin.start(server, admin, 2); return true; },
                s.wait(2),
                () -> { h.assertTrue(s.generator.down() > 0 && !s.generator.field().standing(), "and the nearest, by hand"); return true; }));
    }

    // ------------------------------------------------------------------ the ground

    /** A stone floor high over the new world, a generator in the middle of it, and whoever and whatever is put there. */
    private static final class Ground implements AutoCloseable {
        private static final int WIDE = 26;
        final GameTestHelper h;
        final ServerLevel world;
        /** Where the generator is: feet level, on the floor. */
        final BlockPos at = new BlockPos(-9_000, 170, 7_000);
        final ForceFieldGeneratorBlockEntity generator;
        private final List<ServerPlayer> people = new ArrayList<>();
        private final List<Entity> added = new ArrayList<>();
        private boolean closed;

        Ground(GameTestHelper h, int level) {
            this.h = h;
            world = NewWorld.world(h.getLevel().getServer());
            chunks().forEach(c -> { world.getChunkSource().addRegionTicket(TicketType.FORCED, c, 2, c); world.getChunk(c.x, c.z); });
            // (In real time, since a busy run gets through 700 ticks in under a second. And a world with nobody in it stops running
            // its blocks after 15 seconds; people made for a test aren't counted.)
            world.resetEmptyTime();
            h.assertTrue(LoadedGround.ticking(world, chunks().stream().map(c -> c.getMiddleBlockPosition(at.getY())).toArray(BlockPos[]::new)), "The ground is loaded and ticking");
            floor();
            world.setBlockAndUpdate(at, ModBlocks.FORCE_FIELD_GENERATOR.get().defaultBlockState());
            generator = (ForceFieldGeneratorBlockEntity) world.getBlockEntity(at);
            generator.setLevel(level);
            generator.fill(battery(level));
        }
        private List<ChunkPos> chunks() { return ChunkPos.rangeClosed(new ChunkPos(at), 3).toList(); }
        void floor() { for (BlockPos p : BlockPos.betweenClosed(at.offset(-WIDE, -1, -WIDE), at.offset(WIDE, -1, WIDE))) world.setBlock(p, Blocks.STONE.defaultBlockState(), 2); }

        Vec3 at(double x, double y, double z) { return Vec3.atBottomCenterOf(at).add(x, y, z); }
        /** {@code far} blocks from the generator, off to the east. */
        Vec3 out(double far) { return at(far, 0, 0); }
        double off(Entity e) { return generator.shape().off(e.position()); }
        boolean inside(Entity e) { return off(e) < 0; }
        boolean up() { return generator.doing() == Doing.UP && generator.field() != null && generator.field().shut(); }

        ServerPlayer one(ResourceLocation power, Vec3 where) {
            ServerPlayer p = FreighterGameTests.player(world, where, power);
            p.tickCount = 100;
            p.setOnGround(true);
            people.add(p);
            return p;
        }
        <T extends Entity> T add(EntityType<T> type, Vec3 where) {
            T e = type.create(world);
            e.setPos(where);
            if (e instanceof Mob mob) mob.setPersistenceRequired();
            if (!world.addFreshEntity(e)) throw new GameTestAssertException("Fixture: " + e);
            added.add(e);
            return e;
        }
        /** One flying at the generator (or away from it, {@code speed} under 0). */
        Arrow arrow(Vec3 from, double speed) {
            Arrow arrow = add(EntityType.ARROW, from);
            arrow.setNoGravity(true);
            arrow.setDeltaMovement(-speed, 0, 0);
            return arrow;
        }
        net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result spawns(Vec3 where) {
            Mob mob = EntityType.HUSK.create(world);
            mob.setPos(where);
            var event = new net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck(mob, world, net.minecraft.world.entity.MobSpawnType.NATURAL, null);
            Fields.spawns(event);
            return event.getResult();
        }

        BooleanSupplier wait(int ticks) { int[] left = {ticks}; return () -> left[0]-- <= 0; }
        void play(List<BooleanSupplier> steps) {
            int[] on = {0, 0};
            h.onEachTick(() -> {
                if (closed) return;
                world.resetEmptyTime();
                try {
                    if (++on[1] > 700) throw new GameTestAssertException("Step " + on[0] + " never came: " + generator.doing() + ", " + generator.stored() + " FE, burnt " + (generator.field() == null ? "-" : generator.field().burnt()));
                    if (steps.get(on[0]).getAsBoolean()) { on[0]++; on[1] = 0; }
                    if (on[0] == steps.size()) { close(); h.succeed(); }
                } catch (RuntimeException | Error broken) { close(); throw broken; }
            });
        }
        @Override public void close() {
            if (closed) return;
            closed = true;
            for (ServerPlayer p : people) { TrueBlue.stop(p); com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(p); p.discard(); }
            added.forEach(Entity::discard);
            world.removeBlock(at, false);
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-WIDE - 8, -2, -WIDE - 8), at.offset(WIDE + 8, 1, WIDE + 8))) if (!world.getBlockState(p).isAir()) world.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            for (Entity e : world.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, generator.shape().box().inflate(30))) e.discard();
            chunks().forEach(c -> world.getChunkSource().removeRegionTicket(TicketType.FORCED, c, 2, c));
        }
    }
}
