package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.formula.SynthesisStationBlockEntity;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * What people make of the four ores besides armour (docs/new-ores.md): Launch Pads, the chest behind a Nightglass Panel, the
 * Ballast Hammer, Dayglass Arrows, and what a Synthesis Station fills flasks and syringes with.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class OreGearGameTests {
    private static Zombie zombie(NewHero hero, double x, double z) {
        Zombie dead = EntityType.ZOMBIE.create(hero.h.getLevel());
        dead.moveTo(hero.p.getX() + x, hero.p.getY(), hero.p.getZ() + z, 0, 0);
        dead.setPersistenceRequired();
        dead.setBaby(false);
        dead.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        dead.setNoAi(true);
        return hero.add(dead);
    }

    private static void clear(ServerLevel level, BlockPos from, BlockPos to) {
        for (BlockPos b : BlockPos.betweenClosed(from, to)) level.setBlock(b.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
    }

    /** What a player can hold as a block, they can put down and take up again: with a hand, a pickaxe or a shovel. (Helixite Glass once gave nothing back.) */
    @GameTest(template = "rewind_empty", batch = "ore.taken_up")
    public static void everyBlockThatCanBeHeldComesUpAgain(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(HeroesEvolved.MOD_ID) || block.asItem() == Items.AIR) continue;
            var state = block.defaultBlockState();
            boolean up = false;
            for (var tool : List.of(Items.AIR, Items.NETHERITE_PICKAXE, Items.NETHERITE_SHOVEL))
                up |= (!state.requiresCorrectToolForDrops() || new ItemStack(tool).isCorrectToolForDrops(state)) && !Block.getDrops(state, level, at, null, null, new ItemStack(tool)).isEmpty();
            h.assertTrue(up, block + " is lost when it is broken");
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ launch pads

    /** How far {@code n} pads throw a player who comes down level with them, as their own client moves them. */
    static double thrown(int n) {
        Vec3 push = LaunchPadBlock.push(Direction.SOUTH, n);
        double x = 0, y = 0, v = push.y;
        for (int t = 0; y >= 0; t++) {
            x += push.z * (t < 2 ? Math.pow(.91, t) : Math.pow(LaunchPadBlock.KEEPS, t));
            y += v;
            v = (v - .08) * .98;
        }
        return x;
    }

    @GameTest(template = "rewind_empty", batch = "ore.pads", timeoutTicks = 60, skyAccess = true)
    public static void padsInARowThrowHarderAndTheLandingIsSoft(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5);
        ServerLevel level = h.getLevel();
        ServerPlayer p = hero.p;
        BlockPos first = p.blockPosition();
        var pad = OreGear.LAUNCH_PAD.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        hero.check(() -> {
            for (int i = 0; i < 6; i++) { level.setBlockAndUpdate(first.offset(0, -1, i), Blocks.STONE.defaultBlockState()); level.setBlockAndUpdate(first.offset(0, 0, i), pad); }
            hero.ok(LaunchPadBlock.row(level, first, Direction.SOUTH) == 1 && LaunchPadBlock.row(level, first.south(2), Direction.SOUTH) == 3, "Each counts those behind it");
            hero.ok(LaunchPadBlock.row(level, first.south(5), Direction.SOUTH) == LaunchPadBlock.MOST, "Four is the most");
            // The page in JEI says about 18 and about 60.
            hero.ok(thrown(1) > 16 && thrown(1) < 20 && thrown(4) > 54 && thrown(4) < 66, "One throws you " + thrown(1) + " blocks and four " + thrown(4));
            clear(level, first.south(), first.south(5));
        });
        var ball = hero.add(new ItemEntity(level, first.getX() + .5, first.getY() + .2, first.getZ() + .5, new ItemStack(Items.IRON_INGOT), 0, 0, 0));
        ball.setNeverPickUp();
        double from = ball.getZ();
        hero.after(12, () -> hero.ok(ball.getZ() - from > 3, "It throws what lies on it too: " + (ball.getZ() - from)));
        h.runAfterDelay(14, () -> {
            hero.check(() -> {
                p.setPos(Vec3.atBottomCenterOf(first).add(0, .125, 0));
                pad.entityInside(level, first, p);
                hero.ok(CommonHooks.onLivingFall(p, 12, 1)[1] == 0, "Coming down off one doesn't hurt");
                hero.ok(CommonHooks.onLivingFall(p, 12, 1)[1] == 1, "The next fall does");
                // A signal switches it off.
                level.setBlockAndUpdate(first.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                var off = level.getBlockState(first);
                hero.ok(off.getValue(LaunchPadBlock.POWERED), "A signal switches it off");
                off.entityInside(level, first, p);
                hero.ok(CommonHooks.onLivingFall(p, 12, 1)[1] == 1, "And then it throws nobody");
            });
            clear(level, first.offset(0, 0, 0), first.offset(1, 0, 5));
            hero.clean();
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ the hidden chest

    @GameTest(template = "rewind_empty", batch = "ore.cache", timeoutTicks = 60)
    public static void aPanelHidesAChestFromEveryoneElse(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SHADE, 5), other = new NewHero(h, NewPowers.SUNBORN, 5);
        ServerLevel level = h.getLevel();
        ServerPlayer p = hero.p;
        BlockPos at = p.blockPosition().offset(2, 0, 2);
        Runnable tidy = () -> { clear(level, at.offset(-1, -1, -1), at.offset(1, 1, 1)); other.clean(); };
        try {
            for (Direction way : new Direction[] {Direction.EAST, Direction.WEST, Direction.SOUTH}) level.setBlockAndUpdate(at.relative(way), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(at, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) level.getBlockEntity(at)).setItem(13, new ItemStack(Items.DIAMOND, 7));
            ItemStack panel = new ItemStack(OreGear.NIGHTGLASS_PANEL.get(), 2);
            p.setItemInHand(InteractionHand.MAIN_HAND, panel);
            var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);
            panel.onItemUseFirst(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
            hero.ok(level.getBlockEntity(at) instanceof HiddenCacheBlock.Entity, "The panel goes over the chest: " + level.getBlockState(at));
            var cache = (HiddenCacheBlock.Entity) level.getBlockEntity(at);
            hero.ok(cache.mimic().is(Blocks.DEEPSLATE_BRICKS) && cache.getItem(13).getCount() == 7 && panel.getCount() == 1, "It looks like the wall and keeps what was in it: " + cache.mimic());
            hero.ok(level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2)).isEmpty(), "Nothing fell out");
            hero.ok(cache.opens(p) && !cache.opens(other.p), "It opens for whoever hid it and for nobody else");
            hero.ok(level.getBlockState(at).useWithoutItem(level, other.p, hit) == net.minecraft.world.InteractionResult.PASS, "To anybody else it is a wall");
            hero.ok(level.getBlockState(at).getCloneItemStack(hit, level, at, p).is(Items.DEEPSLATE_BRICKS), "And is named as one");
            // What a client is told: how to draw it and whose it is, never what is in it.
            var told = cache.getUpdateTag(level.registryAccess());
            hero.ok(told.contains("Wall") && !told.contains("Items"), "Nobody's game is told what is in it: " + told.getAllKeys());
            var again = new HiddenCacheBlock.Entity(at, level.getBlockState(at));
            again.loadWithComponents(cache.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
            hero.ok(again.mimic() == cache.mimic() && p.getUUID().equals(again.owner()) && again.getItem(13).getCount() == 7, "All of it is saved");
            level.setBlockAndUpdate(at.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
            for (int i = 0; i < 20; i++) HopperBlockEntity.suckInItems(level, (HopperBlockEntity) level.getBlockEntity(at.below()));
            hero.ok(((HopperBlockEntity) level.getBlockEntity(at.below())).isEmpty() && cache.getItem(13).getCount() == 7, "A hopper under it finds a wall");
            // Down on the bedrock it looks like bedrock, and can still be taken up.
            float asWall = level.getBlockState(at).getDestroyProgress(p, level, at);
            cache.look(Blocks.BEDROCK.defaultBlockState());
            hero.ok(asWall > 0 && level.getBlockState(at).getDestroyProgress(p, level, at) > 0, "It breaks in time, whatever it looks like: " + asWall + ", " + level.getBlockState(at).getDestroyProgress(p, level, at));
            level.destroyBlock(at, true, p);
            var out = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3));
            for (var item : List.of(Items.DIAMOND, Items.CHEST, OreGear.NIGHTGLASS_PANEL.get()))
                hero.ok(out.stream().anyMatch(e -> e.getItem().is(item)), "Broken, it gives back " + item + ": " + out.stream().map(e -> e.getItem().toString()).toList());
            hero.ok(out.stream().filter(e -> e.getItem().is(Items.DIAMOND)).mapToInt(e -> e.getItem().getCount()).sum() == 7, "All seven");
            out.forEach(ItemEntity::discard);
        } catch (RuntimeException | AssertionError failure) { tidy.run(); hero.clean(); throw failure; }
        tidy.run();
        hero.clean();
        h.succeed();
    }

    // ------------------------------------------------------------------ the hammer and the arrow

    @GameTest(template = "rewind_empty", batch = "ore.hammer", timeoutTicks = 60)
    public static void theHammerTakesTheWallRoundWhatItHits(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.HEAVYWEIGHT, 5);
        ServerLevel level = h.getLevel();
        ServerPlayer p = hero.p;
        BlockPos middle = p.blockPosition().offset(0, 1, 3);
        ItemStack hammer = new ItemStack(OreGear.BALLAST_HAMMER.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, hammer);
        Runnable wall = () -> {
            for (BlockPos b : BlockPos.betweenClosed(middle.offset(-1, -1, 0), middle.offset(1, 1, 1))) level.setBlockAndUpdate(b.immutable(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(middle.above(), Blocks.OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(middle.east(), Blocks.CHEST.defaultBlockState());
        };
        try {
            p.setYRot(0); p.setXRot(0);
            wall.run();
            p.gameMode.destroyBlock(middle);
            int left = 0, behind = 0;
            for (BlockPos b : BlockPos.betweenClosed(middle.offset(-1, -1, 0), middle.offset(1, 1, 0))) if (level.getBlockState(b).is(Blocks.STONE)) left++;
            for (BlockPos b : BlockPos.betweenClosed(middle.offset(-1, -1, 1), middle.offset(1, 1, 1))) if (level.getBlockState(b).is(Blocks.STONE)) behind++;
            hero.ok(left == 0 && behind == 9, "Three by three of the face it hit, and nothing behind it: " + left + ", " + behind);
            hero.ok(level.getBlockState(middle.above()).is(Blocks.OBSIDIAN) && level.getBlockState(middle.east()).is(Blocks.CHEST), "What is far harder stays, and so does a chest");
            hero.ok(hammer.getDamageValue() == 7, "Each wears it: " + hammer.getDamageValue());
            wall.run();
            p.setShiftKeyDown(true);
            p.gameMode.destroyBlock(middle);
            hero.ok(level.getBlockState(middle).isAir() && level.getBlockState(middle.west()).is(Blocks.STONE), "Sneaking, only the one");
            p.setShiftKeyDown(false);
            var foe = hero.foe(2, 0, true);
            p.setOnGround(true);
            hammer.use(level, p, InteractionHand.MAIN_HAND);
            hero.ok(NewHero.hurt(foe) > 3 && p.getCooldowns().isOnCooldown(hammer.getItem()), "Used, it hits the ground, and rests: " + NewHero.hurt(foe));
        } catch (RuntimeException | AssertionError failure) { clear(level, middle.offset(-1, -1, 0), middle.offset(1, 1, 1)); hero.clean(); throw failure; }
        clear(level, middle.offset(-1, -1, 0), middle.offset(1, 1, 1));
        level.getEntitiesOfClass(ItemEntity.class, new AABB(middle).inflate(4)).forEach(ItemEntity::discard);
        hero.clean();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "ore.arrow", timeoutTicks = 60)
    public static void aDayglassArrowIsAFlashOfNoon(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5);
        Zombie dead = zombie(hero, 0, 6), aside = zombie(hero, 2, 6);
        var living = hero.foe(-2, 6, true);
        hero.finish(1, () -> {
            float before = aside.getHealth();
            int caught = Sunglass.burst(h.getLevel(), dead.position().add(0, 1, 0), hero.p, null);
            hero.ok(caught == 2 && aside.getHealth() < before && aside.isOnFire(), "It burns the dead near where it breaks: " + caught + ", " + aside.getHealth());
            hero.ok(NewHero.hurt(living) == 0 && living.hasEffect(MobEffects.GLOWING), "The living only show");
            float left = dead.getHealth();
            hero.ok(Sunglass.spark(h.getLevel(), dead.position(), hero.p, null, dead) && dead.getHealth() < left && !Sunglass.spark(h.getLevel(), living.position(), hero.p, null, living), "A Dayglass Round burns the dead it hits and nobody else");
        });
    }

    // ------------------------------------------------------------------ the Synthesis Station

    @GameTest(template = "rewind_empty", batch = "ore.brews")
    public static void aSynthesisStationMakesFlasksDosesAndMoreOre(GameTestHelper h) {
        ItemStack saline = new ItemStack(ModItems.BUFFERED_SALINE.get()), syringe = new ItemStack(OreGear.SALINE_SYRINGE.get());
        for (Flasks.Kind kind : Flasks.Kind.values()) h.assertTrue(Brews.all().stream().anyMatch(b -> b.makes().is(kind.item()) && b.bottle().test(saline)), kind + " comes out of saline and its ore");
        h.assertTrue(SynthesisStationBlockEntity.result(saline, new ItemStack(OreItems.BALLAST_INGOT.get())).is(Flasks.Kind.BALLAST.item()), "Ballast makes a Ballast Flask");
        h.assertTrue(SynthesisStationBlockEntity.result(new ItemStack(ModItems.EMPTY_SYRINGE.get()), saline).is(OreGear.SALINE_SYRINGE.get()), "Saline fills a syringe");
        for (var dose : List.of(OreGear.HEALING_SYRINGE, OreGear.STAMINA_SYRINGE, OreGear.COOLING_SYRINGE, OreGear.OVERCHARGE_SYRINGE, OreGear.PRACTICE_SYRINGE, OreGear.LAST_BREATH_SYRINGE))
            h.assertTrue(Brews.all().stream().anyMatch(b -> b.makes().is(dose.get()) && b.bottle().test(syringe)), dose.getId() + " is brewed in a Saline Syringe");
        for (Brews.Brew one : Brews.all()) for (Brews.Brew two : Brews.all())
            if (one != two) for (ItemStack bottle : one.bottle().getItems()) for (ItemStack with : one.with().getItems())
                h.assertTrue(!(two.bottle().test(bottle) && two.with().test(with)), "No two brews want the same things: " + bottle + " with " + with);

        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(at, ModBlocks.SYNTHESIS_STATION.get().defaultBlockState());
        try {
            var station = (SynthesisStationBlockEntity) level.getBlockEntity(at);
            station.stock();
            station.setItem(0, new ItemStack(OreItems.DAYGLASS_SHARD.get()));
            station.setItem(1, new ItemStack(ModItems.HELIXITE_SHARD.get()));
            station.setItem(SynthesisStationBlockEntity.INGREDIENT, saline.copy());
            int corona = CoronaCellItem.charge(station.getItem(SynthesisStationBlockEntity.CELL));
            for (int i = 0; i < Brews.BREWING + 5; i++) tick(level, at, station);
            h.assertTrue(station.getItem(0).getCount() == 1 && station.brewing(), "An ore grows slowly: " + station.waiting());
            for (int i = 0; i < Brews.GROWING; i++) { if (i % 1000 == 0) station.energy().set(station.energy().getMaxEnergyStored()); tick(level, at, station); }
            h.assertTrue(station.getItem(0).is(OreItems.DAYGLASS_SHARD.get()) && station.getItem(0).getCount() == 2 && station.getItem(1).getCount() == 2, "One becomes two: " + station.getItem(0) + ", " + station.getItem(1));
            h.assertTrue(station.getItem(SynthesisStationBlockEntity.INGREDIENT).isEmpty(), "One bottle of saline for all three");
            h.assertTrue(corona - CoronaCellItem.charge(station.getItem(SynthesisStationBlockEntity.CELL)) == 5, "And one brew's Corona");

            // An ore slipped in beside a syringe that is nearly full waits as long as any other, and so does the syringe.
            station.clearContent();
            station.stock();
            station.setItem(0, new ItemStack(ModItems.EMPTY_SYRINGE.get()));
            station.setItem(SynthesisStationBlockEntity.INGREDIENT, saline.copy());
            for (int i = 0; i < Brews.BREWING - 10; i++) tick(level, at, station);
            station.setItem(1, new ItemStack(OreItems.DAYGLASS_SHARD.get()));
            for (int i = 0; i < 100; i++) tick(level, at, station);
            h.assertTrue(station.brewing() && station.getItem(1).getCount() == 1 && station.brewed() < .1F, "Not in the syringe's last half second: " + station.getItem(1) + ", " + station.brewed());
            station.setItem(1, ItemStack.EMPTY);
            for (int i = 0; i < 5; i++) tick(level, at, station);
            h.assertTrue(station.getItem(0).is(OreGear.SALINE_SYRINGE.get()), "Taken out again, the syringe is full: " + station.getItem(0));
        } finally { level.removeBlock(at, false); }
        h.succeed();
    }

    private static void tick(ServerLevel level, BlockPos at, SynthesisStationBlockEntity station) { SynthesisStationBlockEntity.serverTick(level, at, level.getBlockState(at), station); }

    @GameTest(template = "rewind_empty", batch = "ore.flasks", timeoutTicks = 100)
    public static void eachFlaskLetsItsOreLoose(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SHADE, 5);
        ServerPlayer p = hero.p;
        Vec3 there = p.position().add(0, .1, 5);
        Zombie dead = zombie(hero, 0, 5);
        var foe = hero.foe(3, 5, false);
        foe.setNoAi(false);
        double[] far = new double[1];
        hero.after(1, () -> {
            Flasks.breaks(h.getLevel(), there, Flasks.Kind.DAYGLASS, p, null);
            hero.ok(dead.isOnFire() && NewHero.hurt(foe) == 0, "Dayglass burns the dead");
            dead.discard();
            hero.ok(!Unlit.hidden(p), "In plain sight");
            Flasks.breaks(h.getLevel(), p.position(), Flasks.Kind.NIGHTGLASS, p, null);
            hero.ok(Unlit.hidden(p) && !Unlit.hidden(foe), "Nightglass hides whoever threw it, in full daylight, and not who is after them");
            Flasks.breaks(h.getLevel(), there, Flasks.Kind.POLARITE, p, null);
            far[0] = foe.distanceToSqr(there);
        });
        hero.after(20, () -> {
            hero.ok(foe.distanceToSqr(there) < far[0] - 2, "Polarite drags foes to its middle: " + Math.sqrt(far[0]) + " to " + Math.sqrt(foe.distanceToSqr(there)));
            Flasks.breaks(h.getLevel(), foe.position(), Flasks.Kind.BALLAST, p, null);
        });
        hero.after(45, () -> hero.ok(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "On spilt Ballast they wade"));
        hero.finish(60, () -> {
            var flask = new ItemStack(Flasks.Kind.NIGHTGLASS.item(), 2);
            p.setItemInHand(InteractionHand.MAIN_HAND, flask);
            flask.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
            var flying = h.getLevel().getEntitiesOfClass(Flasks.Thrown.class, p.getBoundingBox().inflate(4));
            hero.ok(flask.getCount() == 1 && flying.size() == 1 && flying.getFirst().getOwner() == p, "It is thrown, one at a time");
            flying.forEach(net.minecraft.world.entity.Entity::discard);
        });
    }

    @GameTest(template = "rewind_empty", batch = "ore.doses")
    public static void eachSyringeDoesWhatItSays(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5, true), friend = new NewHero(h, NewPowers.AURORA, 5);
        ServerPlayer p = hero.p;
        hero.finish(1, () -> {
            try {
                p.setHealth(4);
                ItemStack stack = new ItemStack(OreGear.HEALING_SYRINGE.get());
                p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                stack.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
                hero.ok(p.getHealth() == 4 + DoseItem.HEALS && p.hasEffect(MobEffects.REGENERATION), "Healing gives five hearts at once and more after: " + p.getHealth());
                hero.ok(p.getMainHandItem().is(ModItems.EMPTY_SYRINGE.get()), "The Empty Syringe comes back");
                p.removeAllEffects();

                // Given to a friend, it is theirs.
                friend.p.setHealth(6);
                ItemStack two = new ItemStack(OreGear.HEALING_SYRINGE.get(), 2);
                p.setItemInHand(InteractionHand.MAIN_HAND, two);
                two.interactLivingEntity(p, friend.p, InteractionHand.MAIN_HAND);
                hero.ok(friend.p.getHealth() == 6 + DoseItem.HEALS && two.getCount() == 1, "It goes into whoever it is held to: " + friend.p.getHealth());

                // The Overcharge.
                Reserve own = Reserve.awake(p);
                hero.ok(own != null && !own.ready(p), "Theirs isn't ready");
                DoseItem over = OreGear.OVERCHARGE_SYRINGE.get();
                hero.ok(over.refused(p) == null, "So it can be given");
                over.apply(p);
                hero.ok(own.ready(p) && "charged".equals(over.refused(p)), "Now it is, and another would be wasted: " + over.refused(p));

                // Practice.
                long before = PlayerProgressionService.getData(p).mastery();
                MasteryService.grantMastery(p, 10);
                long once = PlayerProgressionService.getData(p).mastery() - before;
                OreGear.PRACTICE_SYRINGE.get().apply(p);
                MasteryService.grantMastery(p, 10);
                long twice = PlayerProgressionService.getData(p).mastery() - before - once;
                hero.ok(once > 0 && twice == 2 * once, "Practised, a power learns twice as much: " + once + ", " + twice);

                // Cooling: half of a fire's harm.
                p.setHealth(p.getMaxHealth());
                p.removeAllEffects();
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().inFire(), 4);
                float burnt = p.getMaxHealth() - p.getHealth();
                p.setHealth(p.getMaxHealth());
                OreGear.COOLING_SYRINGE.get().apply(p);
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().inFire(), 4);
                float cool = p.getMaxHealth() - p.getHealth();
                hero.ok(burnt > 0 && Math.abs(cool - burnt / 2) < .01 && DoseItem.cooled(p), "Cooled, fire hurts half as much: " + burnt + ", " + cool);

                // The Last Breath: once, and none after it for a while.
                p.setHealth(p.getMaxHealth());
                OreGear.LAST_BREATH_SYRINGE.get().apply(p);
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().generic(), 500);
                hero.ok(p.getHealth() == 1 && !p.hasEffect(OreGear.LAST_BREATH) && p.hasEffect(OreGear.WINDED), "It leaves them half a heart: " + p.getHealth());
                hero.ok("winded".equals(OreGear.LAST_BREATH_SYRINGE.get().refused(p)), "Another won't take yet");
                p.setHealth(p.getMaxHealth());
                p.removeAllEffects();
            } finally { friend.clean(); }
        });
    }
}
