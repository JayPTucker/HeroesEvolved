package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Soaring;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** What Aurora's moves do, on the ticks they are drawn doing it: the pull, the binds, the Lodes, the ring, the field, the Storm. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AuroraGameTests {
    private static final String PULL = "aurora_pull", RIBBONS = "aurora_ribbons", VOLLEY = "aurora_volley", REPULSE = "aurora_repulse", FIELD = "aurora_field";

    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return new NewHero(h, NewPowers.AURORA, level, nodes); }

    private static Pillager armoured(NewHero hero, double x, double z) {
        Pillager foe = hero.foe(x, z, false);
        foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        foe.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        return foe;
    }

    /** Nothing happens until the aurora has closed round them; then they come, armour first, and it is worth a Lode. */
    @GameTest(template = "rewind_empty", batch = "aurora.pull")
    public static void pullTearsAnArmouredFoeLooseOnItsBeat(GameTestHelper h) {
        NewHero hero = hero(h, 1, "aurora_strip");
        Pillager foe = armoured(hero, 0, 7);
        Lodes.LODES.spend(hero.p, 5);
        double lodes = Lodes.LODES.of(hero.p);
        hero.check(() -> hero.ok(hero.press(PULL) == AbilityUseResult.SUCCESS, "Pull casts"));
        hero.release(PULL);
        hero.after(PULL_TEAR - 2, () -> hero.ok(hurt(foe) == 0, "Only the plan is drawn before it goes taut"));
        hero.after(PULL_TEAR + 3, () -> {
            hero.ok(hurt(foe) > 1, "The tear hurts: " + hurt(foe));
            hero.ok(foe.getZ() < hero.p.getZ() + 6.6, "They are on their way in: " + (foe.getZ() - hero.p.getZ()));
            hero.ok(foe.getItemBySlot(EquipmentSlot.CHEST).isEmpty() != foe.getItemBySlot(EquipmentSlot.LEGS).isEmpty(), "Strip took one piece, and only one");
            hero.ok(Lodes.LODES.of(hero.p) > lodes + 2.5, "It is iron in the orbit now: " + lodes + " to " + Lodes.LODES.of(hero.p));
        });
        // Where they come down, not where they are at the end: they have a mind of their own and stroll off from there.
        double[] landed = {-1};
        for (int t = PULL_TEAR + 4; t < 40; t++) h.runAfterDelay(t, () -> { if (landed[0] < 0 && foe.onGround()) landed[0] = foe.position().distanceTo(hero.p.position()); });
        hero.finish(40, () -> hero.ok(landed[0] >= 0 && landed[0] < 4.5, "They land in front of you: " + landed[0]));
    }

    /** Held: reeled in helpless; let go and they are flung past. */
    @GameTest(template = "rewind_empty", batch = "aurora.reel", timeoutTicks = 160)
    public static void aHeldPullReelsThemInAndFlingsThemPast(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        hero.p.setPos(hero.at(5, 2, 5));
        Pillager foe = armoured(hero, 0, 5);
        hero.check(() -> hero.press(PULL));
        hero.after(26, () -> {
            hero.ok(Captives.is(foe, Captives.How.HUNG), "Held, they hang on the aurora");
            hero.ok(foe.position().distanceTo(hero.p.position()) < 3.6, "and are at arm's length: " + foe.position().distanceTo(hero.p.position()));
            hero.ok((AuroraService.flags(hero.p) & 1 << AuroraService.REELING) != 0, "The drawing knows it");
            hero.release(PULL);
        });
        hero.after(29, () -> {
            hero.ok(!Captives.bound(foe), "Let go");
            hero.ok(foe.getDeltaMovement().z < -.4 || foe.getZ() < hero.p.getZ() + 1, "flung back past the wielder: " + foe.getDeltaMovement());
        });
        hero.finish(50, () -> hero.ok(hurt(foe) > 3, "and hurt by it: " + hurt(foe)));
    }

    /** Ore Tear: raw iron comes out of the rock, and the rock stays. */
    @GameTest(template = "rewind_empty", batch = "aurora.ore")
    public static void oreIsTornOutOfRock(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        for (int x = 3; x <= 7; x++) for (int y = 2; y <= 4; y++) for (int z = 7; z <= 8; z++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        h.setBlock(new BlockPos(5, 3, 8), Blocks.IRON_ORE);
        hero.check(() -> { hero.look(h.absoluteVec(new Vec3(5.5, 3.5, 8.5))); hero.ok(hero.press(PULL) == AbilityUseResult.SUCCESS, "Pull finds the ore through the stone"); hero.release(PULL); });
        hero.finish(PULL_TEAR + 6, () -> {
            h.assertBlockNotPresent(Blocks.IRON_ORE, new BlockPos(5, 3, 8));
            h.assertBlockPresent(Blocks.STONE, new BlockPos(5, 3, 7));
            hero.ok(h.getLevel().getEntitiesOfClass(ItemEntity.class, hero.p.getBoundingBox().inflate(10), i -> i.getItem().is(Items.RAW_IRON)).size() == 1, "Raw iron flies out");
            h.getLevel().getEntitiesOfClass(ItemEntity.class, hero.p.getBoundingBox().inflate(10)).forEach(net.minecraft.world.entity.Entity::discard);
            hero.ok(com.jayptucker.heroesevolved.newpower.Techniques.found(hero.p, NewPowers.AURORA, "ore_tear"), "A technique found");
        });
    }

    /** Lash: three taps are one whip, each paid for and none waiting on the last; the third binds, and the fourth has to wait. */
    @GameTest(template = "rewind_empty", batch = "aurora.lash")
    public static void threeLashesChainAndTheThirdBinds(GameTestHelper h) {
        NewHero hero = hero(h, 20, "aurora_lash");
        Pillager foe = hero.foe(0, 4, false);
        double[] spent = new double[4];
        Runnable tap = () -> { hero.look(Casts.centre(foe)); hero.ok(hero.press(RIBBONS) == AbilityUseResult.SUCCESS, "The next lash follows the last"); hero.release(RIBBONS); };
        java.util.function.DoubleSupplier left = () -> com.jayptucker.heroesevolved.energy.PlayerEnergyService.getEnergy(hero.p);
        hero.check(() -> { spent[0] = left.getAsDouble(); tap.run(); spent[1] = left.getAsDouble(); });
        hero.after(10, () -> {
            hero.ok(hurt(foe) > 2 && !Captives.bound(foe), "The first lash strikes and binds nobody: " + hurt(foe));
            tap.run(); spent[2] = left.getAsDouble();
            hero.ok(spent[1] < spent[0] && spent[2] < spent[1], "Each lash is paid for: " + java.util.Arrays.toString(spent));
        });
        hero.after(20, tap);
        hero.after(28, () -> {
            hero.ok(Captives.bound(foe) && hurt(foe) > 9, "The third comes down on them and binds: " + hurt(foe));
            hero.ok(hero.press(RIBBONS) != AbilityUseResult.SUCCESS, "Three is the whole of it: now it rests");
        });
        hero.finish(32, () -> {});
    }

    /** Web: cast over whoever you look at, it roots everyone the ring on the ground showed. */
    @GameTest(template = "rewind_empty", batch = "aurora.web")
    public static void webFallsOnTheOneYouAimAtAndThoseBesideThem(GameTestHelper h) {
        NewHero hero = hero(h, 20, "aurora_web");
        Pillager aimed = hero.foe(0, 6, false), beside = hero.foe(2, 6, false);
        hero.check(() -> { hero.look(Casts.centre(aimed)); hero.press(RIBBONS); hero.release(RIBBONS); });
        hero.after(8, () -> hero.ok(!Captives.bound(aimed), "It is still falling"));
        hero.finish(20, () -> hero.ok(Captives.is(aimed, Captives.How.ROOTED) && Captives.is(beside, Captives.How.ROOTED), "Both are under it"));
    }

    /** Tapped, a band takes the legs; held, it takes the whole body and hangs it up. */
    @GameTest(template = "rewind_empty", batch = "aurora.ribbons", timeoutTicks = 160)
    public static void ribbonsRootOnATapAndHangWhenHeld(GameTestHelper h) {
        NewHero tap = hero(h, 5), hold = hero(h, 5);
        tap.p.setPos(tap.at(2, 2, 2)); hold.p.setPos(hold.at(9, 2, 2));
        Pillager rooted = tap.foe(0, 5, false), hung = hold.foe(0, 5, false);
        double floor = hung.getY();
        tap.check(() -> { tap.press(RIBBONS); tap.release(RIBBONS); hold.press(RIBBONS); });
        tap.after(WHIP_LANDS - 2, () -> tap.ok(!Captives.bound(rooted) && hurt(rooted) == 0, "The whip is still on its way"));
        tap.after(WHIP_LANDS + 2, () -> tap.ok(Captives.is(rooted, Captives.How.ROOTED) && hurt(rooted) > 1, "It takes the legs"));
        tap.after(WHIP_LANDS + 3, () -> tap.ok(com.jayptucker.heroesevolved.gifted.Mercy.held(rooted), "A renegade tied so can be reached"));
        hold.after(LIFTED + 10, () -> {
            hold.ok(Captives.is(hung, Captives.How.HUNG), "Held, it takes all of them");
            hold.ok(hung.getY() > floor + .9, "and lifts them off the ground: " + (hung.getY() - floor));
            hold.release(RIBBONS);
        });
        tap.after(Ribbons.LEGS_TICKS + WHIP_LANDS + 30, () -> { tap.ok(!Captives.bound(rooted), "It lets go in time"); tap.clean(); });
        hold.finish(Ribbons.LEGS_TICKS + WHIP_LANDS + 32, () -> hold.ok(!Captives.bound(hung) && hung.getY() < floor + .3, "Let go, they fall: " + (hung.getY() - floor)));
    }

    /** Three Lodes go out, strike, and come home: none is ever lost. */
    @GameTest(template = "rewind_empty", batch = "aurora.volley", timeoutTicks = 160)
    public static void lodesStrikeAndComeHome(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 7, true);
        int had = Lodes.LODES.count(hero.p);
        hero.check(() -> { hero.press(VOLLEY); hero.release(VOLLEY); });
        hero.after(VOLLEY_THROW + 1, () -> hero.ok(Lodes.LODES.count(hero.p) == had - 3, "Three are in the air: " + Lodes.LODES.count(hero.p) + " of " + had));
        hero.after(VOLLEY_THROW + 10, () -> hero.ok(hurt(foe) > 5, "All three strike: " + hurt(foe)));
        hero.finish(60, () -> hero.ok(Lodes.LODES.count(hero.p) == had, "and are home again: " + Lodes.LODES.count(hero.p)));
    }

    /** Each foe is thrown on the tick the ring reaches them; holding the key makes it reach further. */
    @GameTest(template = "rewind_empty", batch = "aurora.repulse", timeoutTicks = 160)
    public static void theRingThrowsThemAsItArrivesAndHeldItGrows(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager near = hero.foe(0, 3, false), far = hero.foe(0, 8, false);
        hero.check(() -> { hero.ok(hero.press(REPULSE) == AbilityUseResult.SUCCESS, "Repulse casts"); hero.release(REPULSE); });
        hero.after(REPULSE_FIRES + WAVE_TICKS + 3, () -> {
            hero.ok(hurt(near) > 1 && near.getZ() > hero.p.getZ() + 3.6, "The near one is thrown: " + (near.getZ() - hero.p.getZ()));
            hero.ok(hurt(far) == 0 || far.position().distanceTo(near.position()) < 2, "The far one is out of a tap's reach");
        });
        hero.after(50, () -> {
            hero.rest(); hero.ready();
            far.setHealth(NewHero.FOE_HEALTH); far.teleportTo(hero.p.getX(), hero.p.getY(), hero.p.getZ() + 8); near.discard();
            hero.ok(hero.press(REPULSE) == AbilityUseResult.SUCCESS, "Again, held");
        });
        hero.after(50 + REPULSE_FULL + 6, () -> { hero.ok(hurt(far) == 0, "Gathering, it touches nobody"); hero.release(REPULSE); });
        hero.finish(50 + REPULSE_FULL + 20, () -> hero.ok(hurt(far) > 2, "Full, it reaches eight blocks: " + hurt(far)));
    }

    /** A field turns shots without stopping them, and each one counts once toward the Evolved trial. */
    @GameTest(template = "rewind_empty", batch = "aurora.field", timeoutTicks = 100, skyAccess = true)
    public static void theFieldTurnsShotsAside(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager archer = hero.foe(4, 8, true);
        Arrow[] shot = new Arrow[1];
        hero.check(() -> hero.ok(hero.press(FIELD) == AbilityUseResult.SUCCESS, "The field rises"));
        // Still held: it closes round them as the dome.
        hero.after(Press.HOLD + DOME_RISE, () -> {
            hero.ok(!Casts.all(Fields.Dome.class).isEmpty() && (AuroraService.flags(hero.p) & 1 << AuroraService.DOME) != 0, "Held, it is a dome");
            shot[0] = hero.arrow(archer, new Vec3(0, 1.2, 7), new Vec3(0, 0, -1.2));
        });
        hero.after(Press.HOLD + DOME_RISE + 8, () -> {
            Vec3 v = shot[0].getDeltaMovement();
            hero.ok(!shot[0].isRemoved() && v.length() > .8, "The shot keeps its speed: " + v);
            hero.ok(Math.abs(v.normalize().z + 1) > .1, "on another path: " + v);
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "and never lands");
            hero.ok(hero.p.getData(ModDataAttachments.POWER_JOURNEY).trial("aurora") == 1, "One shot, counted once: " + hero.p.getData(ModDataAttachments.POWER_JOURNEY).trial("aurora"));
            hero.release(FIELD);
        });
        hero.finish(Press.HOLD + DOME_RISE + 12, () -> hero.ok(Casts.all(Fields.Dome.class).stream().noneMatch(d -> d.p == hero.p), "Let go, it falls"));
    }

    /** Bullet Bend: tapped as it arrives, the shot goes round you and into them. */
    @GameTest(template = "rewind_empty", batch = "aurora.bend")
    public static void aPerfectlyTimedFieldSendsTheShotIntoAFoe(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager archer = hero.foe(0, 8, true);
        Arrow shot = hero.arrow(archer, new Vec3(0, 1.4, 5), new Vec3(0, 0, -.9));
        hero.after(1, () -> { hero.press(FIELD); hero.release(FIELD); });
        hero.finish(20, () -> {
            hero.ok(com.jayptucker.heroesevolved.newpower.Techniques.found(hero.p, NewPowers.AURORA, "bullet_bend"), "A technique found");
            hero.ok(shot.getOwner() == hero.p && hurt(archer) > 0, "Their own arrow strikes them: " + hurt(archer));
        });
    }

    /** Pull and Repulse together with the glow full: the Storm, free throws, the burn, and the Lodes on the ground after it. */
    @GameTest(template = "rewind_empty", batch = "aurora.storm", timeoutTicks = 400)
    public static void aStormCostsNothingUntilItBurnsAndLeavesThemDemagnetised(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        var p = hero.p;
        hero.check(() -> {
            hero.press(PULL); hero.press(REPULSE);
            hero.ok(!Lodes.LODES.surging(p), "Without the glow they are only two moves");
            hero.release(PULL); hero.release(REPULSE);
            Casts.forget(p, null);
            Lodes.LODES.fill(p); Lodes.LODES.pulled(p, p.position(), 100);
            hero.ok(Lodes.LODES.ready(p), "Iron pulled in past a full orbit fills the glow");
        });
        hero.after(40, () -> {
            hero.press(PULL); hero.press(REPULSE); hero.release(PULL); hero.release(REPULSE);
            hero.ok(Lodes.LODES.surging(p), "Together they start the Storm");
            hero.ok(Lodes.LODES.take(p, 5) == 5 && Lodes.LODES.count(p) == (int) Lodes.LODES.capacity(p), "Lodes cost nothing");
        });
        hero.after(40 + Reserve.SAFE_TICKS - 10, () -> hero.ok(p.getHealth() == p.getMaxHealth(), "Eight seconds are free"));
        hero.after(40 + Reserve.SAFE_TICKS + 65, () -> {
            hero.ok(p.getHealth() < p.getMaxHealth() && p.isAlive(), "Then it pulls at the iron in their blood: " + p.getHealth());
            hero.press(PULL); hero.press(REPULSE); hero.release(PULL); hero.release(REPULSE);
            hero.ok(!Lodes.LODES.surging(p) && Lodes.LODES.spent(p) && Lodes.LODES.count(p) == 0, "The same two keys end it: Demagnetised");
            hero.ok(hero.press(VOLLEY) != AbilityUseResult.SUCCESS, "Nothing to throw");
        });
        hero.after(40 + Reserve.SAFE_TICKS + 95, () -> {
            hero.ready();
            hero.ok(hero.press(PULL) == AbilityUseResult.SUCCESS, "Their own Lodes still answer"); hero.release(PULL);
            hero.ok(Lodes.LODES.of(p) >= 5, "and lift back up: " + Lodes.LODES.of(p));
        });
        hero.finish(40 + Reserve.SAFE_TICKS + 97, () -> {});
    }

    /** Field Surf: four Lodes make the board; it carries them forward and hands the Lodes back. */
    @GameTest(template = "rewind_empty", batch = "aurora.surf", timeoutTicks = 100)
    public static void theBoardRidesTheGroundAndGivesItsLodesBack(GameTestHelper h) {
        NewHero low = hero(h, Soaring.SURF_LEVEL - 1);
        low.check(() -> low.ok(!Soaring.toggle(low.p), "Not before Level " + Soaring.SURF_LEVEL));
        low.clean();
        NewHero hero = hero(h, Soaring.SURF_LEVEL);
        double had = Lodes.LODES.of(hero.p);
        hero.check(() -> {
            hero.ok(Soaring.toggle(hero.p) && Soaring.riding(hero.p, Soaring.Kind.SURF), "They step on");
            hero.ok(Lodes.LODES.of(hero.p) == had - Soaring.BOARD_LODES, "Four Lodes are the board");
        });
        for (int t = 1; t < 20; t++) hero.after(t, () -> Soaring.input(hero.p, 1, 0, false, false));
        hero.after(20, () -> {
            hero.ok(hero.p.getDeltaMovement().z > .3, "It carries them the way they look: " + hero.p.getDeltaMovement());
            hero.ok(hero.press(VOLLEY) == AbilityUseResult.SUCCESS, "Moves cast from the board");
            hero.release(VOLLEY);
            Soaring.toggle(hero.p);
            hero.ok(Soaring.ride(hero.p) == null && !hero.p.getAbilities().flying, "Stepped off");
        });
        hero.finish(60, () -> hero.ok(Lodes.LODES.of(hero.p) >= had - .01, "All of them are back: " + Lodes.LODES.of(hero.p) + " of " + had));
    }

    /** Scrapstorm drags them round and throws them; Pole Shift hangs them up and slams them down. */
    @GameTest(template = "rewind_empty", batch = "aurora.scrapstorm", timeoutTicks = 300)
    public static void scrapstormTakesThemRoundAndThrowsThem(GameTestHelper h) {
        NewHero hero = hero(h, 20, "aurora_scrapstorm");
        hero.p.setPos(hero.at(5, 2, 5));
        Pillager foe = armoured(hero, 0, 4);
        hero.check(() -> hero.ok(hero.press("aurora_scrapstorm") == AbilityUseResult.SUCCESS, "Scrapstorm casts"));
        hero.finish(STORM_LANDS + 20, () -> hero.ok(hurt(foe) > 8, "It hurts all the way: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "aurora.pole_shift", timeoutTicks = 300, skyAccess = true)
    public static void poleShiftHangsThemAndSlamsThem(GameTestHelper h) {
        NewHero hero = hero(h, 25, "aurora_pole_shift");
        Pillager foe = hero.foe(2, 5, false);
        double floor = foe.getY();
        hero.check(() -> hero.ok(hero.press("aurora_pole_shift") == AbilityUseResult.SUCCESS, "Pole Shift casts"));
        hero.after(SHIFT_HANGS + 30, () -> hero.ok(foe.getY() > floor + 4, "The needles swung and they hang in the air: " + (foe.getY() - floor)));
        hero.finish(SHIFT_SLAMS + 30, () -> hero.ok(foe.getY() < floor + 1 && hurt(foe) > 8, "Then the ground: " + (foe.getY() - floor) + " up, " + hurt(foe) + " hurt"));
    }

    /** Lodestone Mail goes on over bare slots and comes off again. */
    @GameTest(template = "rewind_empty", batch = "aurora.mail", timeoutTicks = 200)
    public static void lodestoneMailGoesOnAndComesOff(GameTestHelper h) {
        NewHero hero = hero(h, 20, "aurora_lodestone_mail");
        hero.check(() -> hero.ok(hero.press("aurora_lodestone_mail") == AbilityUseResult.SUCCESS, "It goes on"));
        hero.after(80, () -> {
            hero.ok(com.jayptucker.heroesevolved.conjure.ConjuredArmor.wearing(hero.p) && hero.p.getArmorValue() > 6, "Plates on every bare slot: " + hero.p.getArmorValue());
            hero.press("aurora_lodestone_mail");
        });
        hero.finish(130, () -> hero.ok(!com.jayptucker.heroesevolved.conjure.ConjuredArmor.wearing(hero.p) && hero.p.getArmorValue() == 0, "Pressed again, it comes off"));
    }
}
