package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.SuppressorField;
import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.dungeon.FreighterGameTests;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.forcefield.ForceFieldGeneratorBlockEntity.Doing;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.jayptucker.heroesevolved.helix.Totality;
import com.jayptucker.heroesevolved.network.FieldActionPayload;
import com.jayptucker.heroesevolved.network.FieldScreenPayload;
import com.jayptucker.heroesevolved.network.FieldTouchPayload;
import com.jayptucker.heroesevolved.network.FieldsPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Tuple;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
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
import java.util.concurrent.CompletableFuture;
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

    /** A shot that covers the wall and whoever is behind it in one tick has to be stopped before it flies; one that hits somebody on its own side still does. */
    @GameTest(template = "rewind_empty", batch = "force_field.fast_shots", timeoutTicks = 1200)
    public static void theFastestShotStopsAtIt(GameTestHelper h) {
        Ground s = new Ground(h, 2);
        s.generator.owned(java.util.UUID.randomUUID(), "Nobody");
        Mob behind = s.still(EntityType.HUSK, s.at(11, 0, 0)), blown = s.still(EntityType.HUSK, s.at(11, 0, 5)), before = s.still(EntityType.HUSK, s.at(18, 0, -5)), next = s.still(EntityType.HUSK, s.at(11, 0, -5));
        BlockPos glass = BlockPos.containing(s.at(11, 3, 5));
        float[] health = {0};
        Entity[] shot = {null, null, null};
        s.play(List.of(
                s::up,
                s.wait(3),
                () -> {
                    s.world.setBlock(glass, Blocks.GLASS.defaultBlockState(), 2);
                    health[0] = before.getHealth();
                    shot[0] = s.arrow(s.at(20, 1, 0), 14);
                    // (One that goes on through whoever it hits.)
                    shot[2] = s.arrow(s.at(22, 1, -5), 14);
                    var tag = shot[2].saveWithoutId(new net.minecraft.nbt.CompoundTag());
                    tag.putByte("PierceLevel", (byte) 3);
                    shot[2].load(tag);
                    shot[2].setDeltaMovement(-14, 0, 0);
                    var ball = s.add(EntityType.FIREBALL, s.at(20, 1, 5));
                    ball.setDeltaMovement(-14, 0, 0);
                    shot[1] = ball;
                    return true;
                },
                s.wait(4),
                () -> {
                    h.assertTrue(behind.getHealth() == behind.getMaxHealth() && blown.getHealth() == blown.getMaxHealth(), "Nobody behind it is hit: " + behind.getHealth() + ", " + blown.getHealth());
                    h.assertTrue(s.world.getBlockState(glass).is(Blocks.GLASS), "and nothing blown up");
                    h.assertTrue(!s.inside(shot[0]) && s.off(shot[0]) < 2 && shot[1].isRemoved(), "They end at the wall: " + s.off(shot[0]));
                    h.assertTrue(before.getHealth() < health[0], "Whoever stands in front of it is hit as anywhere");
                    h.assertTrue(next.getHealth() == next.getMaxHealth() && !s.inside(shot[2]), "but not whoever stands behind both: " + s.off(shot[2]));
                    return true;
                }));
    }

    /**
     * What other mods do says nothing of a wall, or of who does it: plain magic, an effect with no name to it, a block simply
     * changed. Done by somebody outside, none of it reaches in, now or put off till later; by somebody inside, all of it does.
     */
    @GameTest(template = "rewind_empty", batch = "force_field.reach", timeoutTicks = 1200)
    public static void whoeverActsFromOutsideFindsNobodyInside(GameTestHelper h) {
        Ground s = new Ground(h, 2);
        ServerPlayer owner = s.one(NewPowers.REDSHIFT, s.at(2, 0, 2)), stranger = s.one(NewPowers.SHADE, s.out(17));
        s.generator.owned(owner.getUUID(), "Owner");
        Mob in = s.still(EntityType.HUSK, s.out(11)), out = s.still(EntityType.HUSK, s.at(18, 0, 3));
        BlockPos ore = BlockPos.containing(s.at(10, 0, 3));
        var everywhere = s.generator.shape().box().inflate(10);
        var magic = s.world.damageSources().magic();
        Runnable harm = () -> {
            in.invulnerableTime = 0;
            in.hurt(magic, 4);
            in.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100));
        };
        List<Runnable> later = new ArrayList<>();
        s.play(List.of(
                s::up,
                s.wait(3),
                () -> {
                    s.world.setBlock(ore, Blocks.IRON_ORE.defaultBlockState(), 2);
                    Act.by(stranger, () -> {
                        var found = s.world.getEntitiesOfClass(LivingEntity.class, everywhere);
                        h.assertTrue(found.contains(out) && found.contains(stranger) && !found.contains(in) && !found.contains(owner), "They find who is out there with them, and nobody inside: " + found);
                        h.assertTrue(!s.world.getEntities(stranger, everywhere).contains(in), "however they ask");
                        harm.run();
                        later.add(new Tuple<>(harm, 1).getA());
                        later.add(new TickTask(1, harm));
                        h.assertTrue(s.world.getBlockState(ore).getDestroySpeed(s.world, ore) == -1 && Block.getDrops(s.world.getBlockState(ore), s.world, ore, null).isEmpty(), "To them a block in there is bedrock, and yields nothing");
                        h.assertTrue(!s.world.destroyBlock(ore, true) && !s.world.setBlockAndUpdate(ore, Blocks.AIR.defaultBlockState()) && s.world.getChunkAt(ore).setBlockState(ore, Blocks.AIR.defaultBlockState(), false) == null, "and doesn't change");
                        h.assertTrue(!s.world.setBlockAndUpdate(ore.above(), Blocks.FIRE.defaultBlockState()), "They light nothing in there");
                        Mob called = EntityType.VEX.create(s.world);
                        called.setPos(s.out(9));
                        h.assertTrue(!s.world.addFreshEntity(called), "and call nothing up");
                    });
                    later.forEach(Runnable::run);
                    h.assertTrue(in.getHealth() == in.getMaxHealth() && !in.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "No harm came to anybody inside: " + in.getHealth());
                    Act.by(owner, () -> {
                        var found = s.world.getEntitiesOfClass(LivingEntity.class, everywhere);
                        h.assertTrue(found.contains(in) && !found.contains(out), "Whoever acts inside finds who is in there, and nobody outside");
                        harm.run();
                        h.assertTrue(s.world.getBlockState(ore).getDestroySpeed(s.world, ore) > 0 && s.world.destroyBlock(ore, false), "and may dig");
                    });
                    h.assertTrue(in.getHealth() < in.getMaxHealth() && in.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Inside, harm is harm");
                    float left = in.getHealth();
                    owner.setPos(s.out(18));
                    return left > 0;
                },
                s.wait(2),
                () -> {
                    float left = in.getHealth();
                    Act.by(owner, () -> {
                        harm.run();
                        h.assertTrue(s.world.setBlockAndUpdate(ore, Blocks.STONE.defaultBlockState()), "Its owner's hands reach in");
                    });
                    h.assertTrue(in.getHealth() == left, "but not their harm");
                    return true;
                }));
    }

    /**
     * A big bomb's crater is dug over the seconds after it, by its mod's own clock, in nobody's turn. For a while after one went
     * off outside, what that mod's code goes on to do is done from there. (This mod stands in for it.)
     */
    @GameTest(template = "rewind_empty", batch = "force_field.owed", timeoutTicks = 1200)
    public static void whatABombStillOwesStopsAtIt(GameTestHelper h) {
        Ground s = new Ground(h, 2);
        s.generator.owned(java.util.UUID.randomUUID(), "Nobody");
        Mob in = s.still(EntityType.HUSK, s.out(11));
        Mob[] comes = {null};
        BlockPos inside = BlockPos.containing(s.at(8, 0, 0)), outside = BlockPos.containing(s.at(18, 0, 0));
        s.play(List.of(
                s::up,
                s.wait(3),
                () -> {
                    for (BlockPos p : List.of(inside, outside)) s.world.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
                    Act.bomb(HeroesEvolved.MOD_ID, s.world, s.out(18));
                    s.world.getChunkAt(inside).setBlockState(inside, Blocks.AIR.defaultBlockState(), false);
                    s.world.getChunkAt(outside).setBlockState(outside, Blocks.AIR.defaultBlockState(), false);
                    h.assertTrue(s.world.getBlockState(outside).isAir() && s.world.getBlockState(inside).is(Blocks.STONE), "It digs up to the wall and no further");
                    h.assertTrue(!s.world.getEntitiesOfClass(Mob.class, in.getBoundingBox()).contains(in) && !in.hurt(s.world.damageSources().magic(), 2), "and shoves and hurts nobody behind it");
                    Act.stopped();
                    h.assertTrue(s.world.setBlockAndUpdate(inside, Blocks.AIR.defaultBlockState()) && in.hurt(s.world.damageSources().magic(), 2), "When that is over, what is nobody's doing is let be");
                    // Whoever steps in the moment they have come into the world is still somebody from outside.
                    comes[0] = s.still(EntityType.HUSK, s.at(14.6, 0, 5));
                    comes[0].setPos(s.at(11, 0, 5));
                    return true;
                },
                s.wait(3),
                () -> { h.assertTrue(!s.inside(comes[0]), "They are put back: " + s.off(comes[0])); return true; }));
    }

    /** A sword swung once outside, whose mod then digs up the land for half a minute by its own clock. */
    @GameTest(template = "rewind_empty", batch = "force_field.going", timeoutTicks = 1200)
    public static void whatIsSetGoingOutsideStopsAtIt(GameTestHelper h) {
        Ground s = new Ground(h, 2);
        s.generator.owned(java.util.UUID.randomUUID(), "Nobody");
        ServerPlayer swings = s.one(NewPowers.SHADE, s.out(18)), guest = s.one(NewPowers.REDSHIFT, s.at(-4, 0, 0));
        Mob in = s.still(EntityType.HUSK, s.out(11));
        BlockPos inside = BlockPos.containing(s.at(8, 0, 0)), outside = BlockPos.containing(s.at(18, 0, 3));
        // (In nobody's turn, and by code that is ours only because a test has no other mod's.)
        BooleanSupplier digs = () -> {
            for (BlockPos p : List.of(inside, outside)) s.world.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            s.world.setBlockAndUpdate(outside, Blocks.AIR.defaultBlockState());
            s.world.setBlockAndUpdate(inside, Blocks.AIR.defaultBlockState());
            h.assertTrue(s.world.getBlockState(outside).isAir(), "Outside it digs as it likes");
            return s.world.getBlockState(inside).isAir();
        };
        s.play(List.of(
                s::up,
                s.wait(3),
                () -> {
                    h.assertTrue(digs.getAsBoolean(), "What nobody has set going is let be");
                    Act.going(guest, HeroesEvolved.MOD_ID);
                    h.assertTrue(digs.getAsBoolean(), "and so is what somebody inside has");
                    h.assertTrue(s.world.getEntitiesOfClass(Mob.class, in.getBoundingBox().inflate(30)).contains(in), "which finds whoever is there");
                    for (BlockPos p : List.of(inside, outside)) s.world.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
                    Act.going(swings, HeroesEvolved.MOD_ID);
                    s.world.setBlockAndUpdate(outside, Blocks.AIR.defaultBlockState());
                    s.world.setBlockAndUpdate(inside, Blocks.AIR.defaultBlockState());
                    h.assertTrue(s.world.getBlockState(outside).isAir() && s.world.getBlockState(inside).is(Blocks.STONE), "What somebody outside has set going digs up to the wall and no further");
                    h.assertTrue(!in.hurt(s.world.damageSources().magic(), 2) && !in.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "and does nobody behind it any harm");
                    h.assertTrue(!s.world.getEntitiesOfClass(Mob.class, in.getBoundingBox().inflate(30)).contains(in), "nor finds them, to hold them up in the air");
                    // A bomb that writes its crater past the level and the chunk, and kills from a thread of its own with what kills anybody.
                    var chunk = s.world.getChunkAt(inside);
                    chunk.getSection(chunk.getSectionIndex(inside.getY())).setBlockState(inside.getX() & 15, inside.getY() & 15, inside.getZ() & 15, Blocks.AIR.defaultBlockState());
                    h.assertTrue(s.world.getBlockState(inside).is(Blocks.STONE), "nor digs it past the chunk");
                    h.assertTrue(!CompletableFuture.supplyAsync(() -> in.hurt(s.world.damageSources().genericKill(), 10_000)).join() && in.isAlive(), "nor kills from a thread of its own");
                    s.generator.field().going.clear();
                    s.generator.field().used.clear();
                    h.assertTrue(digs.getAsBoolean() && in.hurt(s.world.damageSources().magic(), 2), "When that is over, so is this");
                    // Another mod's thing, swung as a player's own game asks for it. (A made-up player's connection does nothing with what it is sent.)
                    var gun = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("tacz:modern_kinetic_gun"));
                    swings.setItemInHand(InteractionHand.MAIN_HAND, gun.getDefaultInstance());
                    CompletableFuture.runAsync(() -> PacketUtils.ensureRunningOnSameThread(new ServerboundSwingPacket(InteractionHand.MAIN_HAND), swings.connection, s.world));
                    return true;
                },
                () -> s.generator.field().going.containsKey("tacz")));
    }

    /** What switches powers off all round it does it on its own side of the wall: a dampener, a Suppressor, the necklace, Eclipse armour. */
    @GameTest(template = "rewind_empty", batch = "force_field.quiet", timeoutTicks = 1200)
    public static void noQuietGoesThroughIt(GameTestHelper h) {
        Ground s = new Ground(h, 2);
        ServerPlayer in = s.one(NewPowers.REDSHIFT, s.out(12)), beside = s.one(NewPowers.SHADE, s.at(18, 0, 2)), wearer = s.one(NewPowers.SUNBORN, s.out(16));
        s.generator.owned(in.getUUID(), "Owner");
        BlockPos stands = BlockPos.containing(s.at(17, 0, -2));
        AbilityDampenerBlockEntity[] dampener = {null};
        CompanyAgentEntity suppressor = CompanyAgentEntity.create(ModEntities.COMPANY_AGENT.get(), s.world, CompanyAgentEntity.Role.SUPPRESSOR, s.at(16, 0, -4), 0, true);
        suppressor.setNoAi(true);
        s.play(List.of(
                s::up,
                s.wait(3),
                () -> {
                    s.world.setBlockAndUpdate(stands, ModBlocks.ABILITY_DAMPENER.get().defaultBlockState());
                    dampener[0] = (AbilityDampenerBlockEntity) s.world.getBlockEntity(stands);
                    dampener[0].stock();
                    s.added.add(suppressor);
                    h.assertTrue(s.world.addFreshEntity(suppressor), "Fixture: a Suppressor");
                    return true;
                },
                () -> dampener[0].live() && SuppressorField.active().contains(suppressor),
                () -> {
                    h.assertTrue(Dampening.field(beside) != null && Dampening.field(in) == null, "A dampener's field ends at it: " + Dampening.field(beside) + ", " + Dampening.field(in));
                    h.assertTrue(SuppressorField.suppresses(beside) && !SuppressorField.suppresses(in), "So does a Suppressor's quiet");
                    h.assertTrue(!Dampening.dampened(in), "and whoever is inside has their power");
                    suppressor.discard();
                    s.world.removeBlock(stands, false);
                    // The necklace, and then the armour, on somebody who stands outside; and what they would do from inside.
                    wearer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HAITIAN_NECKLACE.get()));
                    for (int i = 0; i < 2; i++) {
                        if (i == 0) wearer.getMainHandItem().use(s.world, wearer, InteractionHand.MAIN_HAND);
                        else {
                            wearer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                            Item[] set = {HelixItems.ECLIPSE_HELM.get(), HelixItems.ECLIPSE_CUIRASS.get(), HelixItems.ECLIPSE_GREAVES.get(), HelixItems.ECLIPSE_SABATONS.get()};
                            for (int k = 0; k < 4; k++) wearer.setItemSlot(EclipseArmour.ORDER[k], EclipseArmour.charged(set[k]));
                            Totality.toggle(wearer);
                            h.assertTrue(Totality.holding(wearer) == 1, "It counts, and burns for, nobody behind the wall: " + Totality.holding(wearer));
                        }
                        String what = i == 0 ? "The necklace's quiet" : "Eclipse armour's";
                        h.assertTrue(Dampening.dampened(beside) && !Dampening.dampened(in), what + " ends at it: " + Dampening.dampened(beside) + ", " + Dampening.dampened(in));
                        wearer.setPos(s.at(11, 0, 1));
                        h.assertTrue(!Dampening.dampened(beside) && Dampening.dampened(in), what + " doesn't go out through it either: " + Dampening.dampened(beside) + ", " + Dampening.dampened(in));
                        wearer.setPos(s.out(16));
                    }
                    Totality.off(wearer, null);
                    return true;
                }));
    }

    /** Nobody's magnet draws anything through it, and nothing thrown at it goes through. */
    @GameTest(template = "rewind_empty", batch = "force_field.lying", timeoutTicks = 1200)
    public static void whatLiesInsideStaysThere(GameTestHelper h) {
        Ground s = new Ground(h, 2);
        s.generator.owned(java.util.UUID.randomUUID(), "Nobody");
        ServerPlayer thief = s.one(NewPowers.SHADE, s.out(16)), guest = s.one(NewPowers.REDSHIFT, s.at(-4, 0, 0));
        ItemEntity[] things = {null, null, null};
        ExperienceOrb[] orb = {null};
        s.play(List.of(
                s::up,
                s.wait(3),
                () -> {
                    for (int i = 0; i < 3; i++) {
                        things[i] = s.add(EntityType.ITEM, s.at(i == 2 ? 17 : 11, .2, i * 3 - 3));
                        things[i].setItem(new ItemStack(i == 0 ? net.minecraft.world.item.Items.DIAMOND : net.minecraft.world.item.Items.STICK));
                        things[i].setDeltaMovement(Vec3.ZERO);
                    }
                    orb[0] = s.add(EntityType.EXPERIENCE_ORB, s.at(11, .2, 5));
                    orb[0].value = 7;
                    // (As a magnet does: at once, or by a push.)
                    things[0].setPos(thief.position());
                    things[0].playerTouch(thief);
                    orb[0].playerTouch(thief);
                    things[1].setDeltaMovement(2.6, .1, 0);
                    things[2].setDeltaMovement(-2.6, .1, 0);
                    return true;
                },
                s.wait(8),
                () -> {
                    h.assertTrue(thief.getInventory().isEmpty() && thief.totalExperience == 0, "Nothing of it is had from outside: " + thief.getInventory().items.getFirst() + ", " + thief.totalExperience);
                    h.assertTrue(things[0].isAlive() && s.inside(things[0]) && s.inside(things[1]), "What lay inside is inside: " + s.off(things[0]) + ", " + s.off(things[1]));
                    h.assertTrue(!s.inside(things[2]), "and what lay outside isn't: " + s.off(things[2]));
                    things[0].setPos(guest.position());
                    things[0].playerTouch(guest);
                    h.assertTrue(guest.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 1, "Whoever is in there with it picks it up");
                    return true;
                }));
    }

    /** Lightning, and a blast's shove, a block away from it. */
    @GameTest(template = "rewind_empty", batch = "force_field.weather", timeoutTicks = 1200)
    public static void lightningAndBlastsBesideItAreNotFeltInside(GameTestHelper h) {
        Ground s = new Ground(h, 2);
        s.generator.owned(java.util.UUID.randomUUID(), "Nobody");
        Mob in = s.still(EntityType.HUSK, s.out(12.9)), out = s.still(EntityType.HUSK, s.at(16, 0, 1.5));
        ItemEntity[] lies = {null};
        s.play(List.of(
                s::up,
                s.wait(3),
                () -> {
                    lies[0] = s.add(EntityType.ITEM, s.at(12.6, .1, 1));
                    lies[0].setItem(new ItemStack(net.minecraft.world.item.Items.PAPER));
                    lies[0].setDeltaMovement(Vec3.ZERO);
                    s.add(EntityType.LIGHTNING_BOLT, s.out(15));
                    return true;
                },
                s.wait(6),
                () -> {
                    h.assertTrue(out.getHealth() < out.getMaxHealth(), "(It struck.)");
                    h.assertTrue(in.getHealth() == in.getMaxHealth() && in.getRemainingFireTicks() <= 0 && lies[0].isAlive(), "It neither hurts, lights nor burns anything inside: " + in.getHealth() + ", " + in.getRemainingFireTicks());
                    for (BlockPos p : BlockPos.betweenClosed(s.at.offset(-14, 0, -14), s.at.offset(14, 2, 14))) if (s.world.getBlockState(p).is(net.minecraft.tags.BlockTags.FIRE)) h.assertTrue(!s.generator.field().shape().holds(Vec3.atCenterOf(p)), "Fire inside at " + p.subtract(s.at));
                    var tnt = s.add(EntityType.TNT, s.out(15.2));
                    tnt.setFuse(1);
                    return true;
                },
                s.wait(4),
                () -> {
                    h.assertTrue(out.isDeadOrDying() || out.getHealth() < out.getMaxHealth() - 6, "(It went off.)");
                    h.assertTrue(in.getHealth() == in.getMaxHealth() && in.getDeltaMovement().horizontalDistance() < .01 && in.position().distanceTo(s.out(12.9)) < .1, "A blast doesn't so much as shove anybody inside: " + in.getDeltaMovement() + " at " + in.position().subtract(s.out(12.9)));
                    return true;
                }));
    }

    /** What holds a wall up is bedrock to everything but its own people's hands, and another mod's machinery that has come in still works from outside. */
    @GameTest(template = "rewind_empty", batch = "force_field.machines", timeoutTicks = 1200)
    public static void nothingButItsPeoplesHandsTakesItAway(GameTestHelper h) {
        Ground s = new Ground(h, 1);
        ServerPlayer owner = s.one(NewPowers.REDSHIFT, s.at(2, 0, 2)), stranger = s.one(NewPowers.SHADE, s.at(-2, 0, 2));
        s.generator.owned(owner.getUUID(), "Owner");
        Entity[] arm = {null, null};
        BlockPos dispenser = s.at.offset(8, 0, 0);
        Mob in = s.still(EntityType.HUSK, s.at(3, 0, -3));
        Runnable tries = () -> h.assertTrue(!s.world.setBlockAndUpdate(s.at, Blocks.AIR.defaultBlockState()) && !s.world.destroyBlock(s.at, true) && !s.world.removeBlock(s.at, false)
                && s.world.getChunkAt(s.at).setBlockState(s.at, Blocks.AIR.defaultBlockState(), false) == null && s.world.getBlockState(s.at).getDestroySpeed(s.world, s.at) == -1, "It doesn't go");
        s.play(List.of(
                s::up,
                () -> { arm[0] = s.add(EntityType.ITEM_DISPLAY, s.at(12, 0, 0)); arm[1] = s.add(EntityType.ITEM_DISPLAY, s.at(0, 3, 0)); return true; },
                s.wait(7),
                () -> { h.assertTrue(s.world.getBlockEntity(s.at) == s.generator, "It is there"); arm[0].setPos(s.at(4, 0, 0)); arm[1].setPos(s.at(0, 4, 0)); return true; },
                s.wait(3),
                () -> {
                    tries.run();
                    Act.by(stranger, tries);
                    Act.by(arm[0], tries);
                    Act.machine(s.world, s.at.offset(3, 0, 0), tries);
                    Act.machine(s.world, s.at.offset(12, 0, 0), tries);
                    Act.by(stranger, () -> h.assertTrue(!stranger.gameMode.destroyBlock(s.at), "nor by a stranger's pick"));
                    Act.by(arm[0], () -> h.assertTrue(!in.hurt(s.world.damageSources().magic(), 1) && s.world.getEntitiesOfClass(Mob.class, in.getBoundingBox()).isEmpty(), "A drill on an arm that has swung in from outside meets nobody"));
                    Act.by(arm[1], () -> h.assertTrue(s.world.getEntitiesOfClass(Mob.class, in.getBoundingBox()).contains(in), "One that belongs inside does"));
                    h.assertTrue(!Fields.sweeps(arm[0], in) && Fields.sweeps(arm[1], in), "nor does the arm itself shove them");
                    // (A machine may set a block down in there, not water; a wire's own change is let through.)
                    BlockPos free = s.at.offset(5, 0, 5);
                    Act.machine(s.world, s.at.offset(12, 0, 0), () -> {
                        h.assertTrue(!s.world.setBlockAndUpdate(free, Blocks.WATER.defaultBlockState()) && s.world.setBlockAndUpdate(free, Blocks.REDSTONE_LAMP.defaultBlockState()), "A plain block, and no water");
                        h.assertTrue(!s.world.setBlockAndUpdate(free, Blocks.AIR.defaultBlockState()) && s.world.setBlock(free, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, true), 2), "It can be lit, not taken");
                    });
                    s.world.setBlock(dispenser, Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING, Direction.WEST), 2);
                    ((net.minecraft.world.level.block.entity.DispenserBlockEntity) s.world.getBlockEntity(dispenser)).setItem(0, new ItemStack(net.minecraft.world.item.Items.LAVA_BUCKET));
                    h.assertTrue(!s.generator.field().shape().holds(Vec3.atCenterOf(dispenser)) && s.generator.field().shape().holds(Vec3.atCenterOf(dispenser.west())), "(The one stands outside, and pours in.)");
                    s.world.getBlockState(dispenser).tick(s.world, dispenser, s.world.random);
                    h.assertTrue(s.world.getBlockState(dispenser.west()).isAir(), "A dispenser pours nothing in: " + s.world.getBlockState(dispenser.west()));
                    Act.by(owner, () -> h.assertTrue(owner.gameMode.destroyBlock(s.at), "Its owner's pick takes it"));
                    h.assertTrue(s.world.getBlockState(s.at).isAir() && s.generator.isRemoved(), "and it is gone");
                    return true;
                }));
    }

    /** Whose turn it is is noted wherever the server gives somebody one; where no wall stands, nowhere. */
    @GameTest(template = "rewind_empty", batch = "force_field.turns", timeoutTicks = 1200)
    public static void everyTurnIsNoted(GameTestHelper h) {
        Ground s = new Ground(h, 1);
        ServerPlayer somebody = s.one(NewPowers.REDSHIFT, s.at(2, 0, 2));
        s.generator.owned(somebody.getUUID(), "Owner");
        boolean[] seen = new boolean[5];
        BlockPos machine = s.at.offset(4, 0, 4);
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre> own = e -> { if (e.getEntity() == somebody && Act.now() != null && Act.now().who == somebody) seen[2] = true; };
        Runnable began = () -> {
            var ticks = new ItemEntity(s.world, s.at.getX() + 3, s.at.getY(), s.at.getZ(), new ItemStack(net.minecraft.world.item.Items.STICK)) {
                @Override public void tick() { seen[0] |= Act.now() != null && Act.now().who == this; }
            };
            s.world.addFreshEntity(ticks);
            s.added.add(ticks);
            int[] left = {3};
            s.world.addBlockEntityTicker(new net.minecraft.world.level.block.entity.TickingBlockEntity() {
                @Override public void tick() { left[0]--; seen[1] |= Act.now() != null && Act.now().machine && Act.now().from.equals(Vec3.atCenterOf(machine)); }
                @Override public boolean isRemoved() { return left[0] <= 0; }
                @Override public BlockPos getPos() { return machine; }
                @Override public String getType() { return "test"; }
            });
        };
        s.play(List.of(
                s::up,
                () -> { began.run(); return true; },
                s.wait(4),
                () -> {
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre.class, own);
                    try { somebody.doTick(); } finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(own); }
                    new net.neoforged.neoforge.network.handling.ServerPayloadContext(somebody.connection, ResourceLocation.fromNamespaceAndPath("heroesevolved", "test")).enqueueWork(() -> { seen[3] = Act.now() != null && Act.now().who == somebody; });
                    // (A loop that isn't this thread's, and does what it is given at once.)
                    var loop = new net.minecraft.util.thread.BlockableEventLoop<Runnable>("test") {
                        @Override protected Runnable wrapRunnable(Runnable work) { return work; }
                        @Override protected boolean shouldRun(Runnable work) { return true; }
                        @Override protected Thread getRunningThread() { return null; }
                        @Override public void executeIfPossible(Runnable work) { work.run(); }
                    };
                    var swing = new net.minecraft.network.protocol.game.ServerboundSwingPacket(net.minecraft.world.InteractionHand.MAIN_HAND) {
                        @Override public void handle(net.minecraft.network.protocol.game.ServerGamePacketListener theirs) { seen[4] = Act.now() != null && Act.now().who == somebody; }
                    };
                    try { net.minecraft.network.protocol.PacketUtils.ensureRunningOnSameThread(swing, somebody.connection, loop); } catch (net.minecraft.server.RunningOnDifferentThreadException expected) { }
                    String[] whose = {"an entity's tick", "a machine's tick", "a player's own tick", "a mod's packet", "the game's packet"};
                    for (int i = 0; i < seen.length; i++) h.assertTrue(seen[i], "Not noted: " + whose[i]);
                    h.assertTrue(Act.now() == null, "and it is nobody's when it is over");
                    s.generator.on(false);
                    return true;
                },
                s.wait(3),
                () -> { Act.by(somebody, () -> h.assertTrue(Act.now() == null, "Without a wall nobody counts turns")); return true; }));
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

    /** What stands just behind its first skin, which nobody outside may break, is no shield to the skins further in. */
    @GameTest(template = "rewind_empty", batch = "force_field.behind", timeoutTicks = 1200)
    public static void whatIsBehindItIsNoShieldToIt(GameTestHelper h) {
        Ground s = new Ground(h, LEVELS);
        s.generator.reach(1);
        s.generator.owned(java.util.UUID.randomUUID(), "Nobody");
        ServerPlayer aurora = s.one(NewPowers.AURORA, s.at(-.8, 0, -13)), sunborn = s.one(NewPowers.SUNBORN, s.at(.8, 0, -13));
        // A bank of earth from the face of the wall inward.
        List<BlockPos> bank = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(s.at.offset(-3, 0, -radius(1)), s.at.offset(3, 4, 3 - radius(1)))) bank.add(p.immutable());
        s.play(List.of(
                s::up,
                () -> {
                    for (BlockPos p : bank) s.world.setBlock(p, s.generator.shape().holds(Vec3.atCenterOf(p)) ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                    TrueBlue.start(new TrueBlue.Pair(aurora, sunborn));
                    return true;
                },
                () -> { h.assertTrue(TrueBlue.running(aurora) || !s.generator.field().shut(), "One beam goes through all of it: " + s.generator.field().burnt()); return !s.generator.field().shut(); },
                () -> { TrueBlue.stop(aurora); for (BlockPos p : bank) s.world.setBlock(p, Blocks.AIR.defaultBlockState(), 2); return true; }));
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

    /** Broken, picked up and set down again, it is still broken for as long as it was; mended, its item says nothing of it. */
    @GameTest(template = "rewind_empty", batch = "force_field.picked_up", timeoutTicks = 600)
    public static void pickingItUpDoesNotMendIt(GameTestHelper h) {
        Ground s = new Ground(h, 2);
        s.play(List.of(
                s::up,
                () -> { s.generator.broken(); return true; },
                s.wait(3),
                () -> {
                    ItemStack held = Block.getDrops(s.world.getBlockState(s.at), s.world, s.at, s.generator).getFirst();
                    var again = new ForceFieldGeneratorBlockEntity(s.at, s.world.getBlockState(s.at));
                    again.setLevel(s.world);
                    again.applyComponentsFromItemStack(held);
                    h.assertTrue(again.fieldLevel() == 2 && again.down() > 0 && again.down() == s.generator.down(), "Set down again it is down as long: " + again.down() + " of " + s.generator.down());
                    s.generator.mended();
                    held = Block.getDrops(s.world.getBlockState(s.at), s.world, s.at, s.generator).getFirst();
                    h.assertTrue(!held.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA), "One that isn't broken carries nothing of it");
                    return true;
                }));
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
        /** One that stands where it is put, and has no mind of its own. */
        <T extends Mob> T still(EntityType<T> type, Vec3 where) {
            T mob = add(type, where);
            mob.setNoAi(true);
            return mob;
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
            // (Nothing takes it away while its wall stands.)
            if (!generator.isRemoved()) { generator.on(false); if (generator.field() != null) generator.work(world); }
            world.removeBlock(at, false);
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-WIDE - 8, -2, -WIDE - 8), at.offset(WIDE + 8, 1, WIDE + 8))) if (!world.getBlockState(p).isAir()) world.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            for (Entity e : world.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, generator.shape().box().inflate(30))) e.discard();
            chunks().forEach(c -> world.getChunkSource().removeRegionTicket(TicketType.FORCED, c, 2, c));
        }
    }
}
