package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.forcefield.FieldTestSupport;
import com.jayptucker.heroesevolved.network.BreachViewPayload;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.reborn.OldPeter;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.vibe.Doorway;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;

/**
 * Hiro's hilt as the handle of Peter's shop door: turned, the door stands ahead of them and opens on a shop that is somewhere else;
 * seen through, walked through both ways and from behind, by people and their animals and nothing else; paid for, shut again, opened back
 * from inside; refused where it should be. And there is one hilt. The shop here is one small room in the far corner of the test's ground.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ShopDoorGameTests {
    /** Ticks after it is turned by which it stands, and by which it can be walked through. */
    private static final int STANDS = KEY_TURNED + 3, OPENS = STANDS + Doorway.OPEN + 2;

    /** Somebody who knows, with the hilt in their hand, in the near corner. */
    private static NewHero hero(GameTestHelper h, int level) {
        NewHero hero = new NewHero(h, NewPowers.WORLDWALKING, level, true);
        Shards.SHARDS.fill(hero.p);
        Heartbeat.next(hero.p, 100_000);
        hero.p.setPos(hero.at(1, 2, 1));
        hero.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()));
        ShopDoor.teach(hero.p, true);
        return hero;
    }
    private static OldPeter.Front shop(GameTestHelper h) { return shop(h.getLevel(), h.absolutePos(new BlockPos(9, 2, 10))); }
    /** One wall with a door in it, south of a room. */
    private static OldPeter.Front shop(ServerLevel level, BlockPos door) {
        for (int x = -2; x <= 2; x++) for (int y = 0; y < 3; y++) level.setBlockAndUpdate(door.offset(x, y, 0), Blocks.STONE.defaultBlockState());
        BlockState leaf = Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        level.setBlock(door, leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2 | 16);
        level.setBlock(door.above(), leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        return new OldPeter.Front(level, door, Direction.SOUTH, new BoundingBox(door.getX() - 2, door.getY() - 1, door.getZ() - 6, door.getX() + 2, door.getY() + 3, door.getZ()));
    }
    private static boolean open(OldPeter.Front shop) { BlockState s = shop.world().getBlockState(shop.door()); return s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.OPEN); }
    private static boolean in(OldPeter.Front shop, Entity who) { return shop.inside((ServerLevel) who.level(), who.position()); }

    /** {@code who} walks from {@code a} to {@code b} between one tick and the next. */
    private static void walk(NewHero hero, int tick, java.util.function.Supplier<? extends LivingEntity> who, java.util.function.Supplier<Vec3> a, java.util.function.Supplier<Vec3> b) {
        hero.after(tick, () -> { who.get().setPos(a.get()); who.get().setDeltaMovement(Vec3.ZERO); });
        hero.after(tick + 2, () -> who.get().setPos(b.get()));
    }
    private static Vec3 near(NewHero hero, double ahead) { Doorway.End e = ShopDoor.ends(hero.p).getFirst(); return e.sill().add(e.in().scale(ahead)); }
    private static Vec3 far(NewHero hero, double ahead) { Doorway.End e = ShopDoor.ends(hero.p).getLast(); return e.sill().add(e.in().scale(ahead)); }

    private static void end(NewHero hero, NewHero... others) {
        ShopDoor.shut(hero.p);
        WalkerData.get(hero.p.getServer()).forget(hero.p.getUUID());
        for (NewHero o : others) o.clean();
    }

    // ---- Opening it

    /** Taught, it opens a few steps ahead with the shop's own door; seen on every side; in by the front and by the back, out where they stood; and turned again it shuts. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.shop", timeoutTicks = 200)
    public static void theHiltOpensTheShopBothWays(GameTestHelper h) {
        NewHero hero = hero(h, 1);
        OldPeter.Front shop = shop(h);
        Vec3 stood = hero.p.position();
        hero.check(() -> {
            ShopDoor.teach(hero.p, false);
            hero.ok(!ShopDoor.turn(hero.p, shop) && hero.told.contains("sells them"), "Not before they know what it is: " + hero.told);
            ShopDoor.teach(hero.p, true);
            hero.ok(!ShopDoor.turn(hero.p, null) && hero.told.contains("turns on nothing"), "Nor in a world with no shop to open: " + hero.told);
            hero.ok(ShopDoor.turn(hero.p, shop), "Turned: " + hero.told);
            hero.ok(!ShopDoor.turn(hero.p, shop), "Once at a time");
        });
        hero.after(KEY_TURNED - 2, () -> hero.ok(ShopDoor.ends(hero.p) == null && !open(shop), "Not before the handle has gone round"));
        hero.after(STANDS, () -> {
            hero.ok(ShopDoor.ends(hero.p) != null && open(shop), "It stands, and the shop's own is open: " + hero.told);
            Doorway.End near = ShopDoor.ends(hero.p).getFirst();
            hero.ok(near.in().dot(new Vec3(0, 0, 1)) > .99 && near.sill().distanceTo(stood) > 1 && near.sill().distanceTo(stood) < 3 && Math.abs(near.sill().y - stood.y) < .01, "Square to them, a step ahead, on the ground: " + near.sill().subtract(stood));
            hero.p.setPos(near(hero, 1));
        });
        hero.after(STANDS + 3, () -> { hero.ok(!in(shop, hero.p), "Shut yet, it lets nobody through"); hero.p.setPos(stood); });
        hero.after(OPENS, () -> {
            Doorway door = ShopDoor.standing(hero.p);
            hero.ok(door.shown(0, hero.p) && door.shown(1, hero.p) && door.shown(2, hero.p), "All three faces of it are shown to whoever is by");
            BreachViewPayload view = door.view(0);
            hero.ok(view.doorway() && view.route() == BreachViewPayload.ROUTE_SAME_WORLD && view.farCenter().distanceTo(Vec3.atCenterOf(shop.door()).add(0, .5, 0)) < .01, "The front shows the shop from its doorway: " + view.farCenter());
            hero.ok(view.snapshot().state(shop.door()).isAir() && view.snapshot().state(shop.door().above()).isAir() && view.snapshot().state(shop.door().west()).is(Blocks.STONE), "past the leaf, which is the one that swings here");
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
            BreachViewPayload.STREAM_CODEC.encode(buf, view);
            BreachViewPayload read = BreachViewPayload.STREAM_CODEC.decode(buf);
            hero.ok(read.doorway() && read.id() == view.id() && read.farYaw() == view.farYaw() && buf.readableBytes() == 0, "It crosses the network as the door it is");
            buf.release();
        });
        // In by the front, as they faced.
        walk(hero, OPENS + 2, () -> hero.p, () -> near(hero, -.5), () -> near(hero, .3));
        hero.after(OPENS + 7, () -> hero.ok(in(shop, hero.p) && Math.abs(Mth.wrapDegrees(hero.p.getYRot() - 180)) < 1, "In the shop, facing into it: " + hero.p.position().subtract(Vec3.atCenterOf(shop.door())) + " " + hero.p.getYRot()));
        // Out by the shop's door: where they stood, not the street.
        walk(hero, OPENS + 9, () -> hero.p, () -> far(hero, .6), () -> far(hero, -.3));
        hero.after(OPENS + 14, () -> hero.ok(hero.p.position().distanceTo(stood) < 2.5 && hero.p.position().subtract(near(hero, 0)).dot(new Vec3(0, 0, 1)) < 0, "Out on this side of it: " + hero.p.position().subtract(stood)));
        // In from behind it.
        walk(hero, OPENS + 16, () -> hero.p, () -> near(hero, .6), () -> near(hero, -.3));
        hero.after(OPENS + 21, () -> hero.ok(in(shop, hero.p), "Behind it is the shop as well: " + hero.p.position().subtract(Vec3.atCenterOf(shop.door()))));
        // In by the street, which is the street's door as ever.
        walk(hero, OPENS + 23, () -> hero.p, () -> far(hero, -.6), () -> far(hero, .3));
        hero.after(OPENS + 28, () -> {
            hero.ok(in(shop, hero.p), "Whoever comes in by the street is in the shop");
            hero.p.setPos(stood);
            hero.ok(ShopDoor.turn(hero.p, shop) && ShopDoor.ends(hero.p) == null && !open(shop), "Turned again it is shut, and the shop's with it");
            hero.ok(!ShopDoor.turn(hero.p, shop) && hero.told.contains("still ringing"), "Not another at once: " + hero.told);
        });
        hero.finish(OPENS + 28 + DOOR_AGAIN + 1, () -> { hero.ok(ShopDoor.turn(hero.p, shop), "and then again: " + hero.told); end(hero); });
    }

    /** People come through, and their animals; a monster doesn't, nor somebody else's trouble. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.shop", timeoutTicks = 120)
    public static void anybodyMayUseItAndNoMonster(GameTestHelper h) {
        NewHero hero = hero(h, 5), other = new NewHero(h, NewPowers.AURORA, 5, true);
        other.p.setPos(hero.at(4, 2, 1));
        OldPeter.Front shop = shop(h);
        Pillager foe = hero.foe(3, 0, true);
        Wolf pet = EntityType.WOLF.create(h.getLevel());
        pet.setNoAi(true);
        pet.setPos(hero.at(5, 2, 1));
        pet.tame(other.p);
        hero.add(pet);
        hero.check(() -> hero.ok(ShopDoor.turn(hero.p, shop), "Turned: " + hero.told));
        walk(hero, OPENS + 1, () -> foe, () -> near(hero, -.7), () -> near(hero, .4));
        hero.after(OPENS + 6, () -> { hero.ok(!in(shop, foe), "A raider walks past it"); foe.discard(); });
        walk(hero, OPENS + 7, () -> other.p, () -> near(hero, -.5), () -> near(hero, .3));
        hero.after(OPENS + 12, () -> { hero.ok(in(shop, other.p), "Somebody else goes in"); other.p.setPos(far(hero, 2.5)); });
        walk(hero, OPENS + 13, () -> pet, () -> near(hero, -.7), () -> near(hero, .4));
        hero.finish(OPENS + 18, () -> { hero.ok(in(shop, pet), "and their dog"); end(hero, other); });
    }

    /** It costs stamina for as long as it stands, wherever they have got to; it stands as long as their Level says, or as they can pay. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.shop", timeoutTicks = 420)
    public static void itStandsAsLongAsItIsPaidFor(GameTestHelper h) {
        NewHero hero = hero(h, 1), poor = hero(h, 1);
        OldPeter.Front shop = shop(h);
        poor.p.setPos(poor.at(4, 2, 1));
        double[] had = new double[1];
        hero.check(() -> {
            hero.ok(doorStands(1) == DOOR_STANDS && doorStands(20) > doorStands(1) && doorStands(50) <= DOOR_MOST, "Longer with their Level: " + doorStands(1) + ", " + doorStands(20));
            hero.ok(ShopDoor.turn(hero.p, shop) && ShopDoor.turn(poor.p, shop), "Two of them may stand at once");
        });
        hero.after(STANDS + 2, () -> { had[0] = PlayerEnergyService.getStamina(hero.p); setStamina(poor.p, DOOR_DRAIN * 20); });
        hero.after(STANDS + 22, () -> { double paid = had[0] - PlayerEnergyService.getStamina(hero.p); hero.ok(Math.abs(paid - DOOR_DRAIN * 20) < .6, "A second of it: " + paid); });
        hero.after(STANDS + 40, () -> hero.ok(ShopDoor.ends(poor.p) == null && ShopDoor.ends(hero.p) != null && open(shop), "One is out of breath, and theirs has shut; the other's keeps the shop open"));
        hero.after(STANDS + DOOR_STANDS - 8, () -> hero.ok(ShopDoor.ends(hero.p) != null, "It stands nearly to the end"));
        hero.finish(STANDS + DOOR_STANDS + 4, () -> { hero.ok(ShopDoor.ends(hero.p) == null && !open(shop), "and then it is shut"); end(hero, poor); });
    }
    private static void setStamina(ServerPlayer p, double now) { PlayerEnergyService.spend(p, PlayerEnergyService.getStamina(p) - now); }

    /** From inside the shop it is the shop's own door, and opens on wherever they last came from, though they have walked in by the street since. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.shop", timeoutTicks = 200)
    public static void fromInsideItOpensWhereTheyWere(GameTestHelper h) {
        NewHero hero = hero(h, 1);
        OldPeter.Front shop = shop(h);
        Vec3 stood = hero.p.position(), inside = Vec3.atBottomCenterOf(shop.door()).add(0, 0, -2.5);
        Vec3[] was = new Vec3[1];
        hero.check(() -> {
            hero.p.setPos(inside);
            hero.ok(!ShopDoor.turn(hero.p, shop) && hero.told.contains("by the street"), "There is nowhere yet: " + hero.told);
            hero.p.setPos(Vec3.atBottomCenterOf(shop.door()).add(0, 0, 1.2));
            hero.ok(!ShopDoor.turn(hero.p, shop) && hero.told.contains("right there"), "On its doorstep there is a door already: " + hero.told);
            hero.p.setPos(stood);
            hero.ok(ShopDoor.turn(hero.p, shop), "Turned: " + hero.told);
        });
        hero.after(OPENS, () -> { was[0] = near(hero, 0); ShopDoor.shut(hero.p); ShopDoor.rested(hero.p); hero.p.setPos(inside); hero.p.setYRot(90); hero.ok(ShopDoor.turn(hero.p, shop), "From in here: " + hero.told); });
        hero.after(OPENS + OPENS, () -> hero.ok(ShopDoor.ends(hero.p) != null && near(hero, 0).distanceTo(was[0]) < .8 && ShopDoor.ends(hero.p).getFirst().in().dot(new Vec3(0, 0, 1)) > .99, "It stands where it stood, the way it stood: " + hero.told));
        walk(hero, OPENS + OPENS + 2, () -> hero.p, () -> far(hero, .6), () -> far(hero, -.3));
        hero.finish(OPENS + OPENS + 7, () -> { hero.ok(hero.p.position().distanceTo(stood) < 3, "and they are back: " + hero.p.position().subtract(stood)); end(hero); });
    }

    /** No room between walls; hanging level with their feet over a drop; and shut when it is built into, when they let go of the hilt or fall. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.shop", timeoutTicks = 200)
    public static void itNeedsRoomToStand(GameTestHelper h) {
        NewHero hero = hero(h, 1);
        OldPeter.Front shop = shop(h);
        ServerLevel level = h.getLevel();
        BlockPos feet = hero.p.blockPosition();
        hero.check(() -> {
            for (Direction d : Direction.Plane.HORIZONTAL) for (int y = 0; y < 3; y++) level.setBlockAndUpdate(feet.relative(d).above(y), Blocks.STONE.defaultBlockState());
            hero.ok(!ShopDoor.turn(hero.p, shop) && hero.told.contains("no room"), "Boxed in: " + hero.told);
            for (Direction d : Direction.Plane.HORIZONTAL) for (int y = 0; y < 3; y++) level.setBlockAndUpdate(feet.relative(d).above(y), Blocks.AIR.defaultBlockState());
            hero.p.setPos(hero.p.position().add(0, 2, 0));
            Doorway.End hangs = ShopDoor.place(hero.p);
            hero.ok(hangs != null && Math.abs(hangs.sill().y - hero.p.getY()) < .01, "Over a drop it hangs where they are: " + (hangs == null ? null : hangs.sill().y - hero.p.getY()));
            hero.p.setPos(hero.p.position().add(0, -2, 0));
            level.setBlockAndUpdate(feet.south(2), Blocks.STONE_SLAB.defaultBlockState());
            Doorway.End slab = ShopDoor.place(hero.p);
            hero.ok(slab != null && Math.abs(slab.sill().y - hero.p.getY() - .5) < .01, "On a slab it stands on the slab: " + (slab == null ? null : slab.sill().y - hero.p.getY()));
            level.setBlockAndUpdate(feet.south(2), Blocks.AIR.defaultBlockState());
            hero.ok(ShopDoor.turn(hero.p, shop), "Turned: " + hero.told);
        });
        hero.after(OPENS, () -> level.setBlockAndUpdate(BlockPos.containing(near(hero, 0).add(0, .1, 0)), Blocks.STONE.defaultBlockState()));
        hero.after(OPENS + 13, () -> {
            hero.ok(ShopDoor.ends(hero.p) == null && !open(shop), "Built into, it shuts");
            ShopDoor.rested(hero.p);
            level.setBlockAndUpdate(feet.south(2), Blocks.AIR.defaultBlockState());
            hero.ok(ShopDoor.turn(hero.p, shop), "Again: " + hero.told);
        });
        hero.after(OPENS + 20, () -> hero.p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        hero.finish(OPENS + 13 + OPENS, () -> { hero.ok(ShopDoor.ends(hero.p) == null, "The hilt put away before it had gone round: no door"); end(hero); });
    }

    /** A wall of force that has shut round where the door leads: whoever came out of it goes back, nobody else does. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.shop", timeoutTicks = 200)
    public static void aWallRoundItLetsBackOnlyWhoeverCameOut(GameTestHelper h) {
        NewHero hero = hero(h, 1), other = new NewHero(h, NewPowers.AURORA, 5, true);
        OldPeter.Front shop = shop(h);
        Vec3 stood = hero.p.position();
        other.p.setPos(Vec3.atBottomCenterOf(shop.door()).add(1, 0, -3));
        Runnable[] wall = {() -> {}};
        hero.check(() -> hero.ok(ShopDoor.turn(hero.p, shop), "Turned: " + hero.told));
        walk(hero, OPENS + 1, () -> hero.p, () -> near(hero, -.5), () -> near(hero, .3));
        hero.after(OPENS + 6, () -> { hero.ok(in(shop, hero.p), "They go in"); wall[0] = FieldTestSupport.wall(h.getLevel(), near(hero, 0), 4); });
        walk(hero, OPENS + 7, () -> other.p, () -> far(hero, .6), () -> far(hero, -.3));
        hero.after(OPENS + 12, () -> { boolean out = other.p.position().distanceTo(stood) < 5; if (out) wall[0].run(); hero.ok(!out, "Somebody who was never out there doesn't get in by the shop"); other.p.setPos(Vec3.atBottomCenterOf(shop.door()).add(1, 0, -3)); });
        walk(hero, OPENS + 13, () -> hero.p, () -> far(hero, .6), () -> far(hero, -.3));
        hero.after(OPENS + 18, () -> {
            boolean back = hero.p.position().distanceTo(stood) < 5;
            // Opened anew from inside, it doesn't: they left.
            ShopDoor.shut(hero.p); ShopDoor.rested(hero.p);
            hero.p.setPos(Vec3.atBottomCenterOf(shop.door()).add(0, 0, -2.5));
            boolean again = ShopDoor.turn(hero.p, shop);
            wall[0].run();
            hero.ok(back, "Whoever did goes back");
            hero.ok(!again && hero.told.contains("wall round"), "A new one doesn't open inside it: " + hero.told);
        });
        hero.finish(OPENS + 20, () -> end(hero, other));
    }

    /** From one world to another and home again, with the door still standing behind them. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.shop", timeoutTicks = 260)
    public static void itReachesTheShopFromAnotherWorld(GameTestHelper h) {
        ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos door = new BlockPos(200, 128, 200);
        ChunkPos chunk = new ChunkPos(door);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) nether.getChunk(chunk.x + x, chunk.z + z);
        for (int x = -4; x <= 4; x++) for (int z = -8; z <= 4; z++) {
            nether.setBlockAndUpdate(door.offset(x, -1, z), Blocks.STONE.defaultBlockState());
            for (int y = 0; y < 3; y++) nether.setBlockAndUpdate(door.offset(x, y, z), Blocks.AIR.defaultBlockState());
        }
        OldPeter.Front shop = shop(nether, door);
        NewHero hero = hero(h, 10);
        Vec3 stood = hero.p.position();
        ServerLevel here = h.getLevel();
        hero.check(() -> hero.ok(ShopDoor.turn(hero.p, shop), "Turned: " + hero.told));
        int[] at = {-1};
        // (The other side is held loaded by the turning itself; how long that takes is the machine's business, up to KEY_WAITS.)
        for (int t = STANDS; t < KEY_TURNED + KEY_WAITS + 5; t++) {
            int now = t;
            hero.after(t, () -> {
                if (at[0] < 0) { if (ShopDoor.ends(hero.p) != null) at[0] = now; else hero.ok(now < KEY_TURNED + KEY_WAITS + 3, "It never opened: " + hero.told); }
                int since = at[0] < 0 ? -1 : now - at[0];
                if (since == Doorway.OPEN + 6) hero.p.setPos(near(hero, -.5));
                if (since == Doorway.OPEN + 8) hero.p.setPos(near(hero, .3));
                if (since == Doorway.OPEN + 13) hero.ok(hero.p.level() == nether && in(shop, hero.p) && ShopDoor.ends(hero.p) != null, "In a shop a world away, the door still standing: " + hero.p.level().dimension().location() + " " + hero.told);
                if (since == Doorway.OPEN + 22) hero.p.setPos(far(hero, .6));
                if (since == Doorway.OPEN + 24) hero.p.setPos(far(hero, -.3));
                if (since == Doorway.OPEN + 29) {
                    hero.ok(hero.p.level() == here && hero.p.position().distanceTo(stood) < 3, "and home again: " + hero.p.level().dimension().location());
                    end(hero);
                    hero.clean();
                    h.succeed();
                }
            });
        }
    }

    // ---- The hilt

    /** One is handed back, and every other is the old one: gone from a pack, from a chest somebody opens and from the ground. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.shop", timeoutTicks = 60)
    public static void thereIsOneHilt(GameTestHelper h) {
        NewHero hero = hero(h, 1);
        WalkerData data = WalkerData.get(hero.p.getServer());
        int before = data.hilt();
        data.hilt(0);  // The hilt they are given is the first there was, whoever was handed another earlier in this world.
        ItemEntity[] lies = new ItemEntity[2];
        hero.check(() -> {
            ItemStack first = hero.p.getMainHandItem();
            hero.ok(Hilt.has(hero.p) && !Hilt.carried(first, hero.p) && Hilt.opens(first), "The one there is, and it says what it opens");
            ShopDoor.teach(hero.p, false);
            Hilt.carried(first, hero.p);
            hero.ok(!Hilt.opens(first), "to whoever knows");
            hero.p.getInventory().clearContent();
            hero.ok(!Hilt.has(hero.p), "Lost");
            Hilt.hand(hero.p);
            hero.ok(Hilt.has(hero.p) && !Hilt.carried(hero.p.getMainHandItem(), hero.p), "and handed back");
            ItemStack old = first.copy();
            hero.ok(Hilt.old(hero.p.getServer(), old) && Hilt.carried(old, hero.p) && old.isEmpty(), "The old one is gone from whatever pack it is in");
            h.setBlock(new BlockPos(3, 2, 3), Blocks.CHEST);
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) h.getBlockEntity(new BlockPos(3, 2, 3));
            chest.setItem(4, first.copy());
            chest.setItem(5, new ItemStack(net.minecraft.world.item.Items.BREAD));
            Hilt.opened(new net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Open(hero.p, ChestMenu.threeRows(1, hero.p.getInventory(), chest)));
            hero.ok(chest.getItem(4).isEmpty() && !chest.getItem(5).isEmpty() && Hilt.has(hero.p), "and from a chest, alone");
            lies[0] = hero.add(new ItemEntity(h.getLevel(), hero.p.getX() + 4, hero.p.getY(), hero.p.getZ(), first.copy()));
            lies[1] = hero.add(new ItemEntity(h.getLevel(), hero.p.getX() + 6, hero.p.getY(), hero.p.getZ(), hero.p.getMainHandItem().copy()));
        });
        hero.after(10, () -> {
            boolean gone = lies[0].isRemoved(), stays = !lies[1].isRemoved();
            Hilt.broke(hero.p.getServer());
            boolean first = !Hilt.old(hero.p.getServer(), new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()));
            data.hilt(before);
            hero.ok(gone && stays, "and from the ground, where the new one stays: " + gone + ", " + stays);
            hero.ok(first, "A sword that breaks anew leaves the first again");
        });
        hero.finish(12, () -> end(hero));
    }
}
