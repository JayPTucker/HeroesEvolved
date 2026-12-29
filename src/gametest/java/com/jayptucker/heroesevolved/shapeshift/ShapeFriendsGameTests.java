package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.hydro.HydroMoves;
import com.jayptucker.heroesevolved.hydro.Waters;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a shapeshifter does with a friend ({@link Partners}), and their three Ultimates ({@link ShapeUltimates}). */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShapeFriendsGameTests {
    private static final String T = "rewind_empty";
    private ShapeFriendsGameTests() {}
    private static NewHero shifter(GameTestHelper h, int level) { return new NewHero(h, ModAbilities.SHAPESHIFTING_ID, level, true); }
    /** On their feet again: a real player in the world falls, and nothing's holding these two up but the floor. */
    private static void stand(NewHero n, double x, double z, Vec3 look) { n.p.setPos(n.at(x, 2, z)); n.p.setOnGround(true); n.look(look); }

    // ---- With a friend
    @GameTest(template = T, batch = "shapefriend.dragon", timeoutTicks = 160)
    public static void aFriendsFireComesOutOfADragonsMouth(GameTestHelper h) {
        NewHero n = shifter(h, 6), friend = new NewHero(h, ModAbilities.PYROKINESIS_ID, 6, true);
        LivingEntity[] foe = new LivingEntity[2];
        n.check(() -> {
            n.ally(friend);
            stand(friend, 5, .6, n.at(5, 3, 2)); friend.p.setShiftKeyDown(true);
            foe[0] = n.foe(0, 7, true); foe[1] = n.foe(3.4, 5, true);
        });
        n.after(14, () -> {
            n.ok(!Partners.breathing(n.p), "Not with their own head on");
            Bestiary.meet(n.p, ShapeshiftForm.of(EntityType.GOAT));
            n.ok(Parts.PARTS.grow(n.p, Slot.HEAD, ShapeshiftForm.of(EntityType.GOAT), 400) != null, "Horns");
        });
        n.after(28, () -> {
            n.ok(Partners.breathing(n.p) && (Parts.PARTS.payload(n.p).flags() & (Parts.DRAGON | Parts.WINGS)) == (Parts.DRAGON | Parts.WINGS), "A hand on the back, and they're a dragon: " + n.told);
            n.look(foe[0].getBoundingBox().getCenter());
        });
        for (int i = 32; i < 100; i += 4) n.after(i, () -> n.look(foe[0].getBoundingBox().getCenter()));
        n.finish(150, () -> {
            float hurt = NewHero.hurt(foe[0]), other = NewHero.hurt(foe[1]);
            boolean lit = foe[0].isOnFire() || hurt > 12, on = Partners.breathing(n.p);
            friend.clean();
            n.ok(hurt > 12 && lit, "Seven blocks off, and burnt: " + hurt);
            n.ok(other == 0, "It goes where they look, and nowhere else: " + other);
            n.ok(!on && (Parts.PARTS.payload(n.p).flags() & Parts.DRAGON) == 0, "Five seconds of it");
        });
    }

    @GameTest(template = T, batch = "shapefriend.water", timeoutTicks = 160)
    public static void theyreInTheWaterAndItsGoingYourWay(GameTestHelper h) {
        NewHero n = shifter(h, 6), friend = new NewHero(h, ModAbilities.HYDROKINESIS_ID, 6, true);
        LivingEntity[] foe = new LivingEntity[1];
        Vec3[] was = new Vec3[1];
        n.check(() -> {
            n.ally(friend);
            stand(friend, 3.5, 2, n.at(3.5, 3, 12)); stand(n, 4.5, 3, n.at(5, 3, 12));
            was[0] = n.p.position();
            Parts.PARTS.grow(n.p, Slot.ARM, ShapeshiftForm.of(EntityType.WOLF), 100);
            foe[0] = n.foe(-.6, 6, true);
            n.p.setShiftKeyDown(true);
        });
        n.after(6, () -> { n.ok(!Partners.swimming(n.p), "Not while it's round somebody's waist"); n.ok(HydroMoves.press(friend.p, HydroMoves.Move.WAVE, Press.TAP), "Off it goes: " + friend.told); });
        boolean[] in = new boolean[1];
        for (int i = 8; i < 60; i++) n.after(i, () -> {
            boolean now = Partners.swimming(n.p);
            in[0] |= now && (Parts.PARTS.payload(n.p).flags() & Parts.TAIL) != 0;
            // Nobody's playing them, so what they've been pushed is what they do.
            if (now) n.p.setPos(n.p.position().add(n.p.getDeltaMovement()));
        });
        n.finish(90, () -> {
            float hurt = NewHero.hurt(foe[0]);
            friend.clean();
            n.ok(in[0], "In it, with a tail: " + n.told);
            n.ok(n.p.position().distanceTo(was[0]) > 2, "It's taken them along: " + n.p.position().subtract(was[0]));
            n.ok(hurt > 8, "Mouth first: " + hurt);
        });
    }

    @GameTest(template = T, batch = "shapefriend.stranger", timeoutTicks = 60)
    public static void aStrangersWaterIsOnlyWet(GameTestHelper h) {
        NewHero n = shifter(h, 6), other = new NewHero(h, ModAbilities.HYDROKINESIS_ID, 6, true);
        n.check(() -> {
            stand(other, 3.5, 2, n.at(3.5, 3, 12)); stand(n, 4.5, 3, n.at(5, 3, 12));
            n.p.setShiftKeyDown(true);
            n.ok(HydroMoves.press(other.p, HydroMoves.Move.WAVE, Press.TAP), "Off it goes");
        });
        boolean[] in = new boolean[1];
        for (int i = 1; i < 30; i++) n.after(i, () -> in[0] |= Partners.swimming(n.p));
        n.finish(34, () -> { other.clean(); n.ok(!in[0], "Nobody asked them in"); });
    }

    // ---- The Ultimates
    @GameTest(template = T, batch = "shapefriend.apex", timeoutTicks = 170)
    public static void apexPredatorIsFourAnimalsInARow(GameTestHelper h) {
        NewHero n = shifter(h, 10);
        LivingEntity[] foe = new LivingEntity[1];
        Set<Object> seen = new java.util.HashSet<>();
        n.check(() -> {
            for (var on : Map.of(Slot.LEGS, EntityType.CAT, Slot.ARM, EntityType.IRON_GOLEM, Slot.HEAD, EntityType.GOAT, Slot.HIDE, EntityType.SLIME).entrySet()) {
                Bestiary.meet(n.p, ShapeshiftForm.of(on.getValue()));
                n.ok(Bestiary.choose(n.p, on.getKey(), ShapeshiftForm.of(on.getValue()).key()), on.getValue() + "");
            }
            foe[0] = n.foe(0, 5, false);
            n.ok(Ultimates.start(new ShapeUltimates.ApexPredator(n.p, 5, foe[0])), "Off they go");
        });
        for (int i = 8; i < ShapeUltimates.ApexPredator.BACK; i += 4) n.after(i, () -> {
            for (ShapeDecoy d : h.getLevel().getEntitiesOfClass(ShapeDecoy.class, n.p.getBoundingBox().inflate(16))) if (!d.isRemoved()) seen.add(d.form().type());
        });
        n.finish(ShapeUltimates.ApexPredator.TICKS + 6, () -> {
            n.ok(seen.size() == 4, "Pounce, maul, toss, and down, each of them somebody else: " + seen);
            n.ok(NewHero.hurt(foe[0]) > 20, "and it's had all four: " + NewHero.hurt(foe[0]));
            n.ok(h.getLevel().getEntitiesOfClass(ShapeDecoy.class, n.p.getBoundingBox().inflate(16)).stream().allMatch(d -> d.isRemoved()), "Nobody's left");
        });
    }

    @GameTest(template = T, batch = "shapefriend.fortress", timeoutTicks = 60)
    public static void livingFortressHasRoomBehindIt(GameTestHelper h) {
        NewHero n = shifter(h, 10), friend = new NewHero(h, ModAbilities.TELEKINESIS_ID, 3, true);
        Mob[] foe = new Mob[1];
        n.check(() -> {
            n.ally(friend);
            stand(friend, 5, .8, n.at(5, 3, 8));
            foe[0] = n.foe(0, 2, true);
            n.ok(Ultimates.start(new ShapeUltimates.LivingFortress(n.p, 5, null)), "Plates");
        });
        n.finish(30, () -> {
            float before = n.p.getHealth(), theirs = friend.p.getHealth();
            n.p.invulnerableTime = friend.p.invulnerableTime = 0;
            n.p.hurt(h.getLevel().damageSources().mobAttack(foe[0]), 10);
            friend.p.hurt(h.getLevel().damageSources().mobAttack(foe[0]), 5);
            float took = before - n.p.getHealth(), friendTook = theirs - friend.p.getHealth(), back = NewHero.hurt(foe[0]);
            friend.clean();
            n.ok(took > 0 && took < 5, "Under half gets in: " + took);
            n.ok(friendTook > 0 && friendTook < 3.6, "and less of it reaches whoever's behind: " + friendTook);
            n.ok(back > 0, "It cuts whoever hit it: " + back);
        });
    }

    @GameTest(template = T, batch = "shapefriend.faces", timeoutTicks = 60)
    public static void manyFacesLendsTheirFriendsAPart(GameTestHelper h) {
        NewHero n = shifter(h, 10), friend = new NewHero(h, ModAbilities.TELEKINESIS_ID, 3, true);
        Mob[] foe = new Mob[1];
        n.check(() -> {
            n.ally(friend);
            stand(friend, 7, 2, n.at(7, 3, 8));
            foe[0] = n.foe(0, 7, true);
            foe[0].setTarget(friend.p);
            n.ok(Ultimates.start(new ShapeUltimates.ManyFaces(n.p, 5, null)), "Out they come");
        });
        n.finish(20, () -> {
            var out = h.getLevel().getEntitiesOfClass(ShapeDecoy.class, n.p.getBoundingBox().inflate(16)).stream().filter(d -> !d.isRemoved()).toList();
            var lent = Parts.PARTS.all(friend.p);
            boolean mends = friend.p.hasEffect(MobEffects.REGENERATION), fooled = foe[0].getTarget() instanceof ShapeDecoy;
            friend.clean();
            n.ok(out.size() == ShapeUltimates.ManyFaces.COPIES, "Four of them: " + out.stream().map(d -> d.form().type().toShortString()).collect(Collectors.joining(", ")));
            n.ok(lent.size() == 1 && lent.iterator().next().lent && mends, "One of them's got something of theirs, and mends: " + lent.size() + ", " + mends);
            n.ok(fooled, "Whatever was after them is after one of the four");
        });
    }
}
