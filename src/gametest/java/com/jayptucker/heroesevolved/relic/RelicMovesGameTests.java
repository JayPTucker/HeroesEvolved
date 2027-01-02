package com.jayptucker.heroesevolved.relic;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.item.LighthouseLensItem;
import com.jayptucker.heroesevolved.item.RedSignalLampItem;
import com.jayptucker.heroesevolved.item.RelicsWorn;
import com.jayptucker.heroesevolved.item.ShipsCompassItem;
import com.jayptucker.heroesevolved.network.RelicMovePayload;
import com.jayptucker.heroesevolved.network.RelicsWornPayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.redshift.SlowLight;
import com.jayptucker.heroesevolved.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.relic.RelicGeometry.*;


/** Relics on the body ({@link RelicsWorn}), and what each does for whoever its power isn't ({@link RelicMoves}). */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RelicMovesGameTests {
    private static final int PACKED = 20;

    private static NewHero hero(GameTestHelper h, ResourceLocation power) { return new NewHero(h, power, 5, true); }
    /** Out of the hands and into the pack, put on. */
    private static ItemStack wear(NewHero hero, Item relic, int slot) {
        ItemStack stack = new ItemStack(relic);
        hero.p.getInventory().setItem(slot, stack);
        RelicsWorn.toggle(hero.p, stack);
        return stack;
    }

    /** One is on at a time, it does what it does in a hand, and it is on whoever put it on and nobody else. */
    @GameTest(template = "rewind_empty", batch = "relics.worn", timeoutTicks = 60)
    public static void oneRelicAtATimeAndOnlyOnWhoeverPutItOn(GameTestHelper h) {
        NewHero hero = hero(h, NewPowers.AURORA), other = hero(h, NewPowers.WORLDWALKING);
        hero.check(() -> {
            ItemStack compass = new ItemStack(ModItems.SHIPS_COMPASS.get());
            hero.p.getInventory().setItem(PACKED, compass);
            hero.ok(!ShipsCompassItem.on(hero.p) && RelicsWorn.seen(hero.p).what() == 0, "Only carried, it does nothing and is not seen");
            compass.getItem().use(h.getLevel(), hero.p, InteractionHand.MAIN_HAND);
            hero.ok(!ShipsCompassItem.on(hero.p), "Empty hands put nothing on");
            hero.p.getInventory().setItem(PACKED, ItemStack.EMPTY);
            hero.p.setItemInHand(InteractionHand.MAIN_HAND, compass);
            compass.use(h.getLevel(), hero.p, InteractionHand.MAIN_HAND);
            hero.p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            hero.p.getInventory().setItem(PACKED, compass);
            hero.ok(ShipsCompassItem.answers(hero.p) && RelicsWorn.seen(hero.p).what() == RelicsWorn.COMPASS, "Used, it is on, answers from the pack, and everybody sees it");
            ItemStack lens = wear(hero, ModItems.LIGHTHOUSE_LENS.get(), PACKED + 1);
            hero.ok(!ShipsCompassItem.on(hero.p) && RelicsWorn.seen(hero.p).what() == RelicsWorn.LENS, "Another takes its place");
            hero.p.getInventory().setItem(PACKED + 1, ItemStack.EMPTY);
            other.p.getInventory().setItem(PACKED, lens);
            hero.ok(RelicsWorn.worn(other.p, lens.getItem()).isEmpty() && RelicsWorn.seen(other.p).what() == 0, "In somebody else's pack it is only carried");
            other.p.getInventory().setItem(PACKED + 1, new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()));
            RelicsWorn.toggle(other.p, lens);
            hero.ok(RelicsWorn.seen(other.p).what() == (RelicsWorn.HILT | RelicsWorn.LENS), "And it takes no other relic's place");
            RelicsWorn.fell(lens);
            hero.ok(!RelicsWorn.put(lens), "Dropped, it is off");
            other.clean();
        });
        hero.finish(1, () -> { });
    }

    /** The hilt is in the belt of whoever carries it, a Space-Time user as much as a Worldwalker: in the hand, put away again, moved about the pack, all the while. */
    @GameTest(template = "rewind_empty", batch = "relics.belt", timeoutTicks = 60)
    public static void theHiltStaysInTheBeltOfWhoeverCarriesIt(GameTestHelper h) {
        NewHero hero = hero(h, ModAbilities.TIME_MANIPULATION_ID), walker = hero(h, NewPowers.WORLDWALKING);
        hero.check(() -> {
            for (NewHero one : new NewHero[] {hero, walker}) {
                ItemStack hilt = new ItemStack(ModItems.HIRO_SWORD_SHARDS.get());
                String who = one == hero ? "Space-Time" : "Worldwalking";
                one.p.getInventory().setItem(PACKED, hilt);
                hero.ok(RelicsWorn.seen(one.p).what() == RelicsWorn.HILT, who + ": in the pack, it is in their belt, with nothing done");
                one.p.getInventory().setItem(PACKED, ItemStack.EMPTY);
                one.p.setItemInHand(InteractionHand.MAIN_HAND, hilt);
                hero.ok(RelicsWorn.seen(one.p).what() == RelicsWorn.HILT, who + ": in the hand (their own screen leaves it out of the belt)");
                one.p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                one.p.containerMenu.setCarried(hilt);
                hero.ok(RelicsWorn.seen(one.p).what() == RelicsWorn.HILT, who + ": on the cursor");
                one.p.containerMenu.setCarried(ItemStack.EMPTY);
                hero.ok(RelicsWorn.seen(one.p).what() == 0, who + ": given away, it is gone");
                one.p.getInventory().setItem(PACKED, hilt);
            }
            ItemStack lens = wear(hero, ModItems.LIGHTHOUSE_LENS.get(), PACKED + 1);
            hero.ok(RelicsWorn.seen(hero.p).what() == (RelicsWorn.HILT | RelicsWorn.LENS), "It takes no other relic's place");
            hero.ok(RelicMoves.at(hero.p, any -> false) == lens, "The key is for the one they put on");
            RelicsWorn.toggle(hero.p, lens);
            hero.ok(RelicMoves.Move.of(RelicMoves.at(hero.p, any -> false)) == RelicMoves.Move.HILT, "and with none, for the hilt");
            walker.clean();
        });
        hero.finish(1, () -> { });
    }

    /** Hiro's hilt: a fall finds them whole, the next blow goes through, the one after it lands; and it is the relic that rests. */
    @GameTest(template = "rewind_empty", batch = "relics.hilt", timeoutTicks = 100)
    public static void theHiltLetsOneBlowThrough(GameTestHelper h) {
        NewHero hero = hero(h, ModAbilities.PYROKINESIS_ID);
        Pillager foe = hero.foe(0, 2, true);
        ItemStack hilt = wear(hero, ModItems.HIRO_SWORD_SHARDS.get(), PACKED);
        float full = hero.p.getHealth();
        hero.check(() -> {
            RelicMoves.press(hero.p);
            hero.ok(Casts.running(hero.p, ComeApart.class) != null && !ComeApart.loose(hero.p), "They reach for it: " + hero.told);
            hero.ok(RelicMoves.left(hilt, h.getLevel()) == APART_EVERY, "It rests: " + RelicMoves.left(hilt, h.getLevel()));
        });
        hero.after(APART_TURNED + 3, () -> {
            hero.ok(ComeApart.loose(hero.p), "Turned, they hang together by a hair");
            hero.p.hurt(hero.p.damageSources().fall(), 2);
            hero.ok(hero.p.getHealth() < full && ComeApart.loose(hero.p), "A fall is nobody's blow: it finds them whole");
            hero.p.setHealth(full);
            hero.p.invulnerableTime = 0;
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 6);
            hero.ok(hero.p.getHealth() == full && !ComeApart.loose(hero.p), "A blow goes through: " + hero.p.getHealth());
        });
        hero.after(APART_TURNED + 3 + APART_PASSES + 3, () -> {
            hero.p.invulnerableTime = 0;
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 6);
            hero.ok(hero.p.getHealth() < full, "The next one lands");
            RelicMoves.press(hero.p);
            hero.ok(Casts.running(hero.p, ComeApart.class) == null, "It is resting");
            RelicMoves.rested(hero.p);
            hero.ok(RelicMoves.left(hilt, h.getLevel()) == 0, "An admin's reset wakes it");
        });
        hero.finish(APART_TURNED + APART_PASSES + 8, () -> { });
    }

    /** An arrow flies on out of the other side of them. */
    @GameTest(template = "rewind_empty", batch = "relics.hilt.arrow", timeoutTicks = 100)
    public static void anArrowGoesThroughThemToo(GameTestHelper h) {
        NewHero hero = hero(h, ModAbilities.PYROKINESIS_ID);
        Pillager foe = hero.foe(3, 5, true);
        wear(hero, ModItems.HIRO_SWORD_SHARDS.get(), PACKED);
        float full = hero.p.getHealth();
        Arrow[] shot = new Arrow[1];
        hero.check(() -> RelicMoves.press(hero.p));
        hero.after(APART_TURNED + 3, () -> shot[0] = hero.arrow(foe, new Vec3(0, 1, 4), new Vec3(0, 0, -1.2)));
        hero.finish(APART_TURNED + 3 + 7, () -> {
            hero.ok(hero.p.getHealth() == full && !ComeApart.loose(hero.p), "It didn't hurt them: " + hero.p.getHealth());
            hero.ok(shot[0].isAlive() && shot[0].getZ() < hero.p.getZ() - .5, "It is past them: " + (shot[0].getZ() - hero.p.getZ()));
        });
    }

    /** The lens: nobody is blind until the beam comes to them, the dead burn in it, and a wall keeps it off. */
    @GameTest(template = "rewind_empty", batch = "relics.lens", timeoutTicks = 100)
    public static void theBeamGoesRoundOnce(GameTestHelper h) {
        NewHero hero = hero(h, ModAbilities.PYROKINESIS_ID);
        Pillager ahead = hero.foe(0, 4, true), walled = hero.foe(4, 0, true);
        Zombie dead = EntityType.ZOMBIE.create(h.getLevel());
        dead.setNoAi(true);
        dead.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
        dead.moveTo(hero.p.getX() - 3, hero.p.getY(), hero.p.getZ(), 0, 0);
        hero.add(dead);
        BlockPos wall = BlockPos.containing(hero.p.position().add(2, 0, 0));
        for (int y = 0; y < 4; y++) for (int z = -2; z <= 2; z++) h.getLevel().setBlockAndUpdate(wall.offset(0, y, z), Blocks.STONE.defaultBlockState());
        ItemStack lens = wear(hero, ModItems.LIGHTHOUSE_LENS.get(), PACKED);
        hero.check(() -> { RelicMoves.press(hero.p); hero.ok(Casts.running(hero.p, OnceRound.class) != null, "They lift it: " + hero.told); });
        hero.after(LAMP_RAISED - 1, () -> hero.ok(!Captives.is(ahead, Captives.How.BLIND) && !dead.isOnFire(), "Nothing yet: it is still going up"));
        hero.after(LAMP_RAISED + 3, () -> hero.ok(Captives.is(ahead, Captives.How.BLIND), "It starts the way they face"));
        hero.finish(LAMP_TICKS + 2, () -> {
            hero.ok(Captives.is(dead, Captives.How.BLIND) && dead.isOnFire(), "The dead burn: " + dead.isOnFire());
            hero.ok(!ahead.isOnFire(), "and the living don't");
            hero.ok(!Captives.is(walled, Captives.How.BLIND), "Stone keeps it off");
            hero.ok(RelicMoves.left(lens, h.getLevel()) > 0 && RelicsWorn.wears(hero.p, lens), "It is resting, and still on");
            for (int y = 0; y < 4; y++) for (int z = -2; z <= 2; z++) h.getLevel().setBlockAndUpdate(wall.offset(0, y, z), Blocks.AIR.defaultBlockState());
        });
    }

    /** The compass: with nobody to point at it says so and doesn't rest; with a friend off, it pulls that way, and sneaking lets go. */
    @GameTest(template = "rewind_empty", batch = "relics.compass", timeoutTicks = 100)
    public static void theNeedlePullsThemToAFriend(GameTestHelper h) {
        NewHero hero = hero(h, ModAbilities.PYROKINESIS_ID), friend = hero(h, NewPowers.AURORA);
        ItemStack compass = wear(hero, ModItems.SHIPS_COMPASS.get(), PACKED);
        hero.check(() -> {
            RelicMoves.press(hero.p);
            hero.ok(Casts.running(hero.p, FollowTheNeedle.class) == null && RelicMoves.left(compass, h.getLevel()) == 0, "Nobody to point at: it doesn't rest for nothing");
            hero.ally(friend);
            friend.p.setPos(hero.p.position().add(0, 0, 14));
            RelicMoves.press(hero.p);
            hero.ok(Casts.running(hero.p, FollowTheNeedle.class) != null && RelicMoves.left(compass, h.getLevel()) > 0, "It settles on them: " + hero.told);
        });
        hero.after(NEEDLE_SETTLES + 4, () -> {
            Vec3 v = hero.p.getDeltaMovement();
            hero.ok(v.z > .4 && Math.abs(v.x) < .2, "It goes, and they with it: " + v);
            hero.p.setShiftKeyDown(true);
        });
        hero.finish(NEEDLE_SETTLES + 8, () -> {
            hero.ok(Casts.running(hero.p, FollowTheNeedle.class) == null, "Sneaking lets go");
            friend.clean();
        });
    }

    /** The lamp: nobody is slowed until it is rapped; then foes near them and their shots are, a boss by half and a friend not at all, it goes where they go, and it lets go. */
    @GameTest(template = "rewind_empty", batch = "relics.lamp", timeoutTicks = 200)
    public static void onRedWhateverComesNearThemCrawls(GameTestHelper h) {
        NewHero hero = hero(h, ModAbilities.PYROKINESIS_ID), friend = hero(h, NewPowers.AURORA);
        hero.ally(friend);
        friend.p.setPos(hero.p.position().add(2, 0, 0));
        Pillager near = hero.foe(0, 5, true), far = hero.foe(0, 13, true);
        net.minecraft.world.entity.boss.wither.WitherBoss boss = EntityType.WITHER.create(h.getLevel());
        boss.setNoAi(true);
        boss.moveTo(hero.p.getX() - 5, hero.p.getY(), hero.p.getZ(), 0, 0);
        hero.add(boss);
        ItemStack lamp = wear(hero, ModItems.RED_SIGNAL_LAMP.get(), PACKED);
        hero.check(() -> { RelicMoves.press(hero.p); hero.ok(Casts.running(hero.p, OnRed.class) != null, "They rap it: " + hero.told); });
        hero.after(RED_TAPPED - 2, () -> hero.ok(SlowLight.interval(near) == 1, "Not yet"));
        hero.after(RED_TAPPED + 4, () -> {
            hero.ok(SlowLight.interval(near) == RED_SLOWS && SlowLight.interval(far) == 1, "Ten blocks round them: " + SlowLight.interval(near) + ", " + SlowLight.interval(far));
            hero.ok(SlowLight.interval(boss) == 2, "A boss at half: " + SlowLight.interval(boss));
            hero.ok(SlowLight.playerInterval(friend.p) == 1 && SlowLight.playerInterval(hero.p) == 1, "Never a friend, nor them");
            Arrow shot = hero.arrow(near, new Vec3(0, 1, 4), new Vec3(0, 0, -1.2));
            hero.ok(SlowLight.shotInterval(shot, shot.position().add(shot.getDeltaMovement())) == RED_SLOWS, "and their shots");
            shot.discard();
            hero.ok(RedSignalLampItem.holds(lamp, h.getLevel()) > .9 && (RelicsWorn.seen(hero.p).light() & RelicsWorn.LAMP_UP) != 0, "Everybody sees it burn");
            hero.p.setPos(hero.p.position().add(0, 0, 5));
        });
        hero.after(RED_TAPPED + 8, () -> hero.ok(SlowLight.interval(far) == RED_SLOWS, "It goes where they go"));
        hero.finish(RED_TICKS + 3, () -> {
            hero.ok(SlowLight.interval(near) == 1 && !SlowLight.any(), "It lets go of all of it");
            hero.ok(RedSignalLampItem.holds(lamp, h.getLevel()) == 0 && RelicMoves.left(lamp, h.getLevel()) > 0, "and rests");
            friend.clean();
        });
    }

    /** Whoever has a relic's own power has no use for its key: nothing happens and it doesn't rest. With another's on as well, the key is for that. */
    @GameTest(template = "rewind_empty", batch = "relics.own", timeoutTicks = 60)
    public static void itsOwnPowerNeedsNoKey(GameTestHelper h) {
        NewHero hero = hero(h, NewPowers.SUNBORN);
        hero.check(() -> {
            ItemStack lens = wear(hero, ModItems.LIGHTHOUSE_LENS.get(), PACKED);
            LighthouseLensItem.light(lens, 1);
            RelicMoves.press(hero.p);
            hero.ok(Casts.running(hero.p, OnceRound.class) == null && RelicMoves.left(lens, h.getLevel()) == 0, "The lens is a Sunborn's already");
            ItemStack hilt = new ItemStack(ModItems.HIRO_SWORD_SHARDS.get());
            hero.p.setItemInHand(InteractionHand.OFF_HAND, hilt);
            RelicMoves.press(hero.p);
            hero.ok(Casts.running(hero.p, ComeApart.class) != null, "The hilt in their other hand isn't: " + hero.told);
        });
        hero.finish(2, () -> { });
    }

    /** Both packets written and read back: only a server writes them, and one that can't be drops the player. */
    @GameTest(template = "rewind_empty", batch = "relics.packets", timeoutTicks = 40)
    public static void itsPacketsComeOutAsTheyWentIn(GameTestHelper h) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            RelicsWornPayload worn = new RelicsWornPayload(1_234_567, RelicsWorn.COMPASS | RelicsWorn.LENS | RelicsWorn.HILT, 3);
            RelicsWornPayload.STREAM_CODEC.encode(buf, worn);
            RelicMovePayload.STREAM_CODEC.encode(buf, RelicMovePayload.INSTANCE);
            h.assertTrue(RelicsWornPayload.STREAM_CODEC.decode(buf).equals(worn), "What is worn");
            h.assertTrue(RelicMovePayload.STREAM_CODEC.decode(buf) == RelicMovePayload.INSTANCE && buf.readableBytes() == 0, "And the key: " + buf.readableBytes() + " left");
        } finally { buf.release(); }
        h.succeed();
    }
}
