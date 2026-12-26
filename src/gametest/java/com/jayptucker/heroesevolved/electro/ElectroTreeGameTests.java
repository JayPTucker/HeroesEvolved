package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.grid.TestMachines;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.electro.ElectroGameTests.*;
import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** What each skill of Electrokinesis's tree does, its hidden techniques, and the High Wire. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ElectroTreeGameTests {
    private static void blow(NewHero hero, LivingEntity foe, float amount) { hero.p.invulnerableTime = 0; hero.p.hurt(hero.p.damageSources().mobAttack(foe), amount); }
    /** One who is in the world, for what a stand-in player never does: dying, being fought, being found. */
    private static NewHero real(GameTestHelper h, int level, String... nodes) {
        NewHero hero = new NewHero(h, ModAbilities.ELECTROKINESIS_ID, level, true, nodes);
        Rungs.RUNGS.fill(hero.p);
        return hero;
    }
    private static void calm(GameTestHelper h) { h.getLevel().setWeatherParameters(6000, 0, false, false); }

    // ---- Conductor

    @GameTest(template = "rewind_empty", batch = "electro.tree.cling", timeoutTicks = 60)
    public static void staticClingAndTwitch(GameTestHelper h) {
        NewHero hero = hero(h, 12, "static_cling", "twitch");
        Pillager one = hero.foe(-2, 5, true), beside = hero.foe(-1.3, 5, true), off = hero.foe(4, 5, true);
        hero.check(() -> { line(hero, one); });
        hero.after(12, () -> {
            hero.ok(Circuit.on(hero.p, beside) && !Circuit.on(hero.p, off), "Whoever it brushes against is on too, and nobody else");
            hero.ok(Rungs.RUNGS.home(hero.p) == 4, "for nothing: " + Rungs.RUNGS.home(hero.p));
            float full = hero.p.getHealth();
            blow(hero, one, 4);
            hero.ok(hero.p.getHealth() == full, "Its first blow goes wide");
            blow(hero, one, 4);
            hero.ok(hero.p.getHealth() < full, "Its second doesn't");
            hero.p.setHealth(full);
            blow(hero, off, 4);
            hero.ok(hero.p.getHealth() < full, "and a foe off the line never misses");
        });
        hero.finish(14, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "electro.tree.fork", timeoutTicks = 60)
    public static void forkFindsTwoAndHeavyGaugeCountsForTwo(GameTestHelper h) {
        NewHero fork = hero(h, 12, "fork"), heavy = hero(h, 12, "heavy_gauge");
        heavy.p.setPos(fork.p.position().add(4, 0, 0));
        Pillager one = fork.foe(-1, 5, true), two = fork.foe(1, 6, true);
        fork.check(() -> { at(fork, one); tap(fork, CHAIN); at(heavy, one); tap(heavy, CHAIN); });
        fork.finish(8, () -> {
            fork.ok(Circuit.foes(fork.p).size() == 2 && Rungs.RUNGS.home(fork.p) == 3, "Two foes, a rung each: " + Circuit.foes(fork.p).size());
            fork.ok(Circuit.foes(heavy.p).size() == 1 && Circuit.turns(heavy.p, one) == 2 && Rungs.RUNGS.home(heavy.p) == 4, "One foe, twice, for one rung: " + Circuit.turns(heavy.p, one));
            heavy.clean();
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.tree.fuses", timeoutTicks = 100)
    public static void slowBlowWaitsAndHairTriggerDoesNot(GameTestHelper h) {
        NewHero slow = hero(h, 12, "slow_blow"), hair = hero(h, 12, "hair_trigger");
        hair.p.setPos(slow.p.position().add(2, 0, 0));
        Pillager foe = slow.foe(-3, 4, true), a = slow.foe(1, 5, true), b = slow.foe(2.5, 5, true), c = slow.foe(4, 5, true), d = slow.foe(5.5, 5, true);
        slow.check(() -> {
            line(slow, foe); tap(slow, SHORT);
            line(hair, a, b, c);
            slow.ok(!Circuit.closing(hair.p), "Three of them: not yet");
            line(hair, d);
            slow.ok(Circuit.closing(hair.p), "The fourth closes it");
        });
        slow.after(6, () -> slow.ok(hurt(a) > 5 && hurt(d) > 5 && !Circuit.open(hair.p), "all by itself: " + hurt(a)));
        slow.after(34, () -> slow.ok(hurt(foe) == 0 && Circuit.open(slow.p), "Lit, and still burning down"));
        slow.finish(48, () -> { slow.ok(near(hurt(foe), closing(1, 1) * 2 * com.jayptucker.heroesevolved.newpower.NewPowers.grown(12), .8), "Two seconds on, twice as hard: " + hurt(foe)); hair.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "electro.tree.pulls", timeoutTicks = 60)
    public static void nobodyGetsOffAStretchedLine(GameTestHelper h) {
        NewHero hero = hero(h, 12, "nobody_gets_off");
        Pillager one = hero.foe(0, 4, true), two = hero.foe(2, 4, true);
        hero.check(() -> { line(hero, one, two); two.setPos(one.position().add(0, LINE_REACH + 3, 0)); two.setNoGravity(true); });
        hero.finish(4, () -> {
            hero.ok(Circuit.on(hero.p, two), "It holds");
            hero.ok(two.getDeltaMovement().y < -.2, "and hauls them back: " + two.getDeltaMovement());
        });
    }

    // ---- Groundkeeper

    @GameTest(template = "rewind_empty", batch = "electro.tree.marbles", timeoutTicks = 100)
    public static void marblesGoLookingAndTheBeachBallEatsArrows(GameTestHelper h) {
        NewHero marbles = hero(h, 12, "marbles"), ball = hero(h, 12, "beach_ball");
        ball.p.setPos(marbles.p.position().add(5, 0, 0));
        Pillager a = marbles.foe(-4, 6, true), b = marbles.foe(-1.5, 7, true), c = marbles.foe(1, 6, true), rolled = marbles.foe(5, 7, true);
        Entity[] shot = new Entity[1];
        marbles.check(() -> { marbles.look(marbles.p.getEyePosition().add(0, 0, 5)); tap(marbles, BALL); ball.look(ball.p.getEyePosition().add(0, 0, 5)); tap(ball, BALL); });
        marbles.after(12, () -> shot[0] = ball.arrow(rolled, new Vec3(0, 1, 5), new Vec3(0, 0, -.35)));
        marbles.finish(60, () -> {
            marbles.ok(Circuit.on(marbles.p, a) && Circuit.on(marbles.p, b) && Circuit.on(marbles.p, c), "Three marbles, three foes: " + Circuit.foes(marbles.p).size());
            marbles.ok(Circuit.on(ball.p, rolled), "The ball rolled over its own");
            marbles.ok(shot[0].isRemoved() && ball.p.getHealth() == ball.p.getMaxHealth(), "and ate the arrow on its way");
            ball.clean();
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.tree.rod", timeoutTicks = 80)
    public static void everyShotGoesToTheRodAndTheLineSendsThemBack(GameTestHelper h) {
        NewHero rod = hero(h, 12, "lightning_rod"), back = hero(h, 12, "return_to_sender");
        back.p.setPos(rod.p.position().add(40, 0, 0));
        Pillager archer = rod.foe(0, 9, true);
        Arrow[] shots = new Arrow[2];
        rod.check(() -> { rod.look(rod.p.position().add(3, 0, 4)); hold(rod, "electrokinesis_lightning_rod"); rod.release("electrokinesis_lightning_rod"); });
        rod.after(12, () -> { rod.ok(ElectroNodes.rods(rod.p) == 1, "It stands"); shots[0] = rod.arrow(archer, new Vec3(0, 1.4, 8), new Vec3(0, 0, -.7)); });
        rod.after(40, () -> {
            rod.ok(shots[0].isRemoved() && rod.p.getHealth() == rod.p.getMaxHealth(), "The arrow went to the rod");
            ElectroNodes.forget(rod.p);
            back.p.setPos(rod.p.position().add(-3, 0, 0));
            Pillager post = rod.foe(-2, 5, true), other = rod.foe(2, 5, true);
            line(back, post, other);
            shots[1] = rod.arrow(archer, new Vec3(0, 1, 7), new Vec3(0, 0, -.9));
        });
        rod.after(44, () -> rod.ok(shots[1].getDeltaMovement().z > 0 && shots[1].getOwner() == back.p, "One that crosses the line goes back: " + shots[1].getDeltaMovement()));
        rod.finish(56, () -> { rod.ok(hurt(archer) > 0, "to whoever sent it"); back.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "electro.tree.sky", timeoutTicks = 100)
    public static void itStrikesTwiceAndBringsTheWeather(GameTestHelper h) {
        NewHero twice = hero(h, 12, "strikes_twice"), storm = hero(h, 12, "bring_the_weather");
        storm.p.setPos(twice.p.position().add(4, 0, 0));
        Pillager foe = twice.foe(-2, 6, true);
        float[] first = new float[1];
        twice.check(() -> { twice.look(foe.position()); tap(twice, STRIKE); });
        twice.after(STRIKE_DELAY + 4, () -> first[0] = hurt(foe));
        twice.after(STRIKE_DELAY + 26, () -> {
            twice.ok(first[0] > 4 && hurt(foe) > first[0] + 4, "The same spot, a second later: " + first[0] + " then " + hurt(foe));
            ElectroCommands.set(storm.p, 0);
            storm.look(storm.p.position().add(3, 0, 7)); tap(storm, STRIKE);
        });
        twice.finish(STRIKE_DELAY + 50, () -> {
            try {
                twice.ok(h.getLevel().getLevelData().isThundering(), "It is a real storm");
                twice.ok(Rungs.RUNGS.home(storm.p) >= 1, "and the rungs come home three times as fast: " + Rungs.RUNGS.of(storm.p));
            } finally { calm(h); storm.clean(); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.tree.fuse", timeoutTicks = 120)
    public static void theSpareFuseBlowsInsteadOfThem(GameTestHelper h) {
        NewHero hero = real(h, 20, "electrokinesis_spare_fuse");
        Pillager foe = hero.foe(0, 4, true);
        hero.check(() -> {
            blow(hero, foe, 500);
            hero.ok(hero.p.isAlive() && Rungs.RUNGS.spent(hero.p), "It all goes dark, and they are not dead");
        });
        hero.after(46, () -> hero.ok(hero.p.getHealth() >= hero.p.getMaxHealth() * .39 && !Rungs.RUNGS.spent(hero.p), "The heart starts: " + hero.p.getHealth()));
        hero.finish(50, () -> { hero.p.removeAllEffects(); blow(hero, foe, 500); hero.ok(!hero.p.isAlive() || com.jayptucker.heroesevolved.capture.Downed.downed(hero.p), "Once in five minutes"); });
    }

    // ---- Grid

    @GameTest(template = "rewind_empty", batch = "electro.tree.friends", timeoutTicks = 140)
    public static void suitsFillAndAFuseIsMended(GameTestHelper h) {
        NewHero hero = hero(h, 12, "trickle_charge", "jump_start"), friend = new NewHero(h, ModAbilities.ELECTROKINESIS_ID, 5, true);
        Pillager foe = hero.foe(3, 5, true);
        ItemStack suit = new ItemStack(HelixItems.ECLIPSE_CUIRASS.get());
        hero.check(() -> {
            friend.p.setPos(hero.p.position().add(-2, 0, 2)); hero.ally(friend);
            EclipseArmour.set(suit, 0); friend.p.setItemSlot(EquipmentSlot.CHEST, suit);
            line(hero, foe);
        });
        hero.after(45, () -> {
            hero.ok(EclipseArmour.charge(friend.p.getItemBySlot(EquipmentSlot.CHEST)) > 0, "Their suit fills while the line is open");
            Rungs.RUNGS.blow(friend.p, 400);
            hero.look(friend.p.position().add(0, 1, 0)); hold(hero, "electrokinesis_jump_start"); hero.release("electrokinesis_jump_start");
            hero.ok(Rungs.RUNGS.spent(friend.p), "Both hands first");
        });
        hero.finish(58, () -> { hero.ok(!Rungs.RUNGS.spent(friend.p) && Rungs.RUNGS.home(friend.p) == 3, "It gets up: " + Rungs.RUNGS.home(friend.p)); friend.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "electro.tree.ride", timeoutTicks = 100)
    public static void takeOneAlongAndLeaveItOn(GameTestHelper h) {
        NewHero takes = hero(h, 12, "take_one_along"), leaves = hero(h, 12, "leave_it_on");
        leaves.p.setPos(takes.p.position().add(5, 0, 0));
        Pillager first = takes.foe(-3, 3, true), last = takes.foe(0, 8, true), late = takes.foe(5, 11, true);
        takes.check(() -> { line(takes, first, last); tap(takes, RIDE); });
        takes.after(4, () -> takes.ok(first.distanceTo(last) < 4 && hurt(last) > 1, "The first of them came along: " + first.distanceTo(last)));
        takes.after(5, () -> { leaves.p.setYRot(0); leaves.p.setXRot(0); tap(leaves, RIDE); });
        takes.after(12, () -> {
            takes.ok(leaves.p.getZ() > late.getZ() - 8, "The other rode off ahead: " + leaves.p.position().subtract(late.position()));
            // Somebody who wasn't there steps into it.
            late.setPos(leaves.at(10, 2, 5));
        });
        takes.finish(24, () -> { takes.ok(hurt(late) > 0 && Circuit.on(leaves.p, late), "and the way they went is still live: " + hurt(late)); leaves.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "electro.tree.battery", timeoutTicks = 100)
    public static void aBatteryJoinsForNothingAndIsRememberedFarOff(GameTestHelper h) {
        NewHero hero = hero(h, 20, "extension_lead", "substation");
        BlockPos at = new BlockPos(2, 2, 6);
        h.setBlock(at, Blocks.BARREL);
        var cell = TestMachines.power(h.getBlockEntity(at), 1_000_000, 1_000_000);
        Pillager foe = hero.foe(1, 5, true);
        float[] plain = new float[1];
        hero.check(() -> { line(hero, foe); Circuit.close(hero.p, 1, Circuit.How.PALM, null); });
        hero.after(6, () -> {
            plain[0] = hurt(foe);
            hero.ok(cell.getEnergyStored() == 1_000_000, "(it hasn't been touched yet)");
            int home = Rungs.RUNGS.home(hero.p);
            hero.ok(Circuit.linkBlock(hero.p, h.absolutePos(at)) && Rungs.RUNGS.home(hero.p) == home, "A battery costs no rung");
            Circuit.of(hero.p).clear(true);
            line(hero, foe); Circuit.close(hero.p, 1, Circuit.How.PALM, null);
        });
        hero.finish(14, () -> {
            float with = hurt(foe) - plain[0];
            hero.ok(with > plain[0] * 1.4 && cell.getEnergyStored() < 1_000_000, "Off the line, it still pours into every closing: " + plain[0] + " then " + with);
        });
    }

    // ---- What nobody tells them

    @GameTest(template = "rewind_empty", batch = "electro.techniques", timeoutTicks = 140)
    public static void merryGoRoundBadIdeaAndFulgurite(GameTestHelper h) {
        NewHero hero = real(h, 20);
        Pillager a = hero.foe(-2, 4, true), b = hero.foe(2, 4, true), c = hero.foe(0, 7, true);
        float[] once = new float[1];
        hero.check(() -> {
            line(hero, a, b, c, a);
            hero.ok(Techniques.found(hero.p, ModAbilities.ELECTROKINESIS_ID, "merry_go_round"), "Back to the first: a ring");
            Circuit.close(hero.p, 1, Circuit.How.PALM, null);
        });
        hero.after(4, () -> once[0] = hurt(b));
        hero.after(14, () -> {
            hero.ok(once[0] > 3 && hurt(b) > once[0] + 1, "It goes round again: " + once[0] + " then " + hurt(b));
            Creeper creeper = EntityType.CREEPER.create(h.getLevel());
            creeper.setNoAi(true); creeper.setPos(hero.p.position().add(-3, 0, 1)); hero.add(creeper);
            line(hero, creeper); Circuit.close(hero.p, 1, Circuit.How.PALM, null);
            hero.after(6, () -> hero.ok(creeper.isPowered() && creeper.isAlive() && Allies.allied(creeper, hero.p) && hurt(creeper) == 0
                    && Techniques.found(hero.p, ModAbilities.ELECTROKINESIS_ID, "bad_idea"), "A creeper on a closed circuit is charged, and theirs"));
        });
        hero.after(26, () -> {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { h.setBlock(new BlockPos(9 + x, 0, 4 + z), Blocks.STONE); h.setBlock(new BlockPos(9 + x, 1, 4 + z), Blocks.SAND); }
            hero.look(h.absolutePos(new BlockPos(9, 1, 4)).getCenter().add(0, .5, 0)); tap(hero, STRIKE);
        });
        hero.after(26 + STRIKE_DELAY + 4, () -> hero.p.setPos(h.absolutePos(new BlockPos(9, 2, 4)).getBottomCenter()));
        hero.after(26 + STRIKE_DELAY + 12, () -> {
            hero.ok(Sparks.carrying(hero.p) && Techniques.found(hero.p, ModAbilities.ELECTROKINESIS_ID, "fulgurite"), "Glass where it went into the sand, and it comes up in the hand");
            Rungs.RUNGS.fill(hero.p);
            at(hero, b); tap(hero, CHAIN);
        });
        hero.finish(26 + STRIKE_DELAY + 26, () -> {
            hero.ok(!Sparks.carrying(hero.p) && Circuit.turns(hero.p, b) == 2, "Thrown, it winds twice: " + Circuit.turns(hero.p, b));
            hero.ok(Rungs.RUNGS.home(hero.p) == 7, "for nothing: " + Rungs.RUNGS.home(hero.p));
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.carpet", timeoutTicks = 200)
    public static void shufflingOnCarpetIsAShockAndAKiteIsAnother(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 3, true);
        for (int x = 3; x <= 7; x++) h.setBlock(new BlockPos(x, 2, 2), Blocks.RED_CARPET);
        Vec3 start = hero.p.position().add(0, .07, 0);
        h.onEachTick(() -> { if (h.getTick() < 112) { hero.p.setPos(start.add(Math.sin(h.getTick() * .3) * 1.5, 0, 0)); hero.p.setOnGround(true); } });
        hero.after(114, () -> {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.AttackEntityEvent(hero.p, foe));
            hero.ok(hurt(foe) > 9 && Techniques.found(hero.p, ModAbilities.ELECTROKINESIS_ID, "carpet_shock"), "One finger: " + hurt(foe));
            // And a rod held up into a thunderstorm.
            ElectroCommands.set(hero.p, 0);
            h.getLevel().setWeatherParameters(0, 600, true, true);
            h.getLevel().setRainLevel(1); h.getLevel().setThunderLevel(1);
            hero.p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Blocks.LIGHTNING_ROD)); hero.p.setXRot(-60);
        });
        hero.finish(120, () -> {
            boolean open = h.getLevel().isRainingAt(hero.p.blockPosition().above());
            calm(h); h.getLevel().setRainLevel(0); h.getLevel().setThunderLevel(0);
            if (open) hero.ok(Rungs.RUNGS.ready(hero.p) && Techniques.found(hero.p, ModAbilities.ELECTROKINESIS_ID, "kite_day"), "The sky answers, and the arc is full");
        });
    }

    /** A real press of jump twice: the line takes them up to what they look at, and stepping off keeps the speed. */
    @GameTest(template = "rewind_empty", batch = "electro.wire", timeoutTicks = 100)
    public static void theHighWireCarriesThemAcross(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        BlockPos post = new BlockPos(5, 5, 10);
        for (int y = 2; y <= 5; y++) h.setBlock(post.atY(y), Blocks.STONE);
        Vec3 start = hero.p.position(), end = h.absolutePos(post).getCenter();
        hero.check(() -> {
            hero.look(end);
            hero.ok(HighWire.toggle(hero.p) && HighWire.on(hero.p), "The line is thrown: " + hero.told);
        });
        // The client moves them; here the test does.
        for (int i = 1; i < 30; i++) hero.after(i, () -> { if (HighWire.on(hero.p)) hero.p.setPos(hero.p.position().add(hero.p.getDeltaMovement())); });
        hero.finish(32, () -> {
            hero.ok(!HighWire.on(hero.p) && hero.p.position().distanceTo(end) < 3.5 && hero.p.getY() > start.y + 1.5, "They ran it to its end: " + hero.p.position().subtract(start));
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.pvp", timeoutTicks = 60)
    public static void aPlayerCanCrouchTheLineIntoTheGround(GameTestHelper h) {
        NewHero hero = real(h, 12), other = new NewHero(h, ModAbilities.PHASING_ID, 5, true);
        hero.check(() -> {
            hero.pvp();
            other.p.setPos(hero.p.position().add(1, 0, 5));
            line(hero, other.p);
            other.p.setShiftKeyDown(true);
        });
        hero.after(12, () -> hero.ok(Circuit.on(hero.p, other.p), "Not at once"));
        hero.finish(26, () -> { hero.ok(!Circuit.on(hero.p, other.p) && other.p.getHealth() == other.p.getMaxHealth(), "A second of crouching still, and it runs into the ground"); other.clean(); });
    }
}
