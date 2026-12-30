package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sonic.Note.Kind;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.sonic.SonicReworkGameTests.*;

/** What Sonic Resonance's tree does to the notes, its signature, and what nobody's told them. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SonicTreeGameTests {
    private static final String T = "rewind_empty";
    private static final Notes N = Notes.NOTES;
    private static Wolf dog(NewHero n, double x, double z) {
        Wolf dog = EntityType.WOLF.create(n.h.getLevel());
        dog.setTame(true, false); dog.setOwnerUUID(n.p.getUUID()); dog.setNoAi(true); dog.setPersistenceRequired();
        dog.moveTo(at(n, x, 0, z));
        return n.add(dog);
    }
    /** One of theirs with a ring at {@code t} this very moment. */
    private static Note ringed(NewHero n, LivingEntity t) { Note q = Notes.sing(n.p, t.position().add(3, 1, 0)); q.phase = 7.5; return q; }
    private static void quiet(NewHero n) { for (Note q : List.copyOf(Notes.theirs(n.p))) Notes.end(q, false); }

    // ---- Resonant Breaker

    @GameTest(template = T, batch = "sonictree.cries", timeoutTicks = 60)
    public static void bracedTwoOfThemOrOneThroughEverybody(GameTestHelper h) {
        NewHero n = hero(h, 10, SonicSkills.BRACED_VOICE), two = hero(h, 10, SonicSkills.DUET), high = hero(h, 10, SonicSkills.HIGH_C);
        LivingEntity near = n.foe(0, 3, false), far = n.foe(0, 7, false);
        n.check(() -> {
            Vec3 was = n.p.getDeltaMovement();
            Cries.crouched(n.p);
            n.ok(press(n, Move.CRY, Press.TAP) && n.p.getDeltaMovement().distanceTo(was) < .01, "Braced, it doesn't push them back");
            n.ok(near.getDeltaMovement().z > .7, "and it throws whoever it hits: " + near.getDeltaMovement());
            near.setDeltaMovement(Vec3.ZERO); near.moveTo(at(n, 0, 0, 3)); near.setHealth(near.getMaxHealth());
            n.ok(press(two, Move.CRY, Press.TAP) && Notes.left(two.p).size() == 2, "A Duet's two of them");
            List<Note> pair = Notes.left(two.p);
            near(n, pair.get(0).at.distanceTo(pair.get(1).at), 6, .6, "three blocks each side");
            far.setHealth(far.getMaxHealth()); near.setHealth(near.getMaxHealth());
            boolean sung = press(high, Move.CRY, Press.TAP);
            float a = NewHero.hurt(near), b = NewHero.hurt(far);
            two.clean(); high.clean();
            n.ok(sung && a > 3 && b > 3, "A High C goes through the lot of them: " + a + ", " + b);
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "sonictree.again", timeoutTicks = 220)
    public static void aRoundStartsAgainAndABellJarComesBack(GameTestHelper h) {
        NewHero n = hero(h, 10, SonicSkills.ROUND), jar = hero(h, 10, SonicSkills.BELL_JAR), plain = hero(h, 10);
        n.check(() -> {
            Notes.sing(n.p, at(n, 0, 1, 5)); Notes.sing(plain.p, at(n, 0, 1, 6));
            Note j = Notes.sing(jar.p, at(n, 0, 1, 4));
            n.ok(j.way == SonicGeometry.BACK && j.reach == SonicGeometry.JAR && j.period < SonicGeometry.PERIOD, "Its rings stop at five blocks and come back");
        });
        n.after(SonicGeometry.SUNG + 6, () -> {
            n.ok(Notes.out(plain.p) == 0, "One's over when it's over");
            n.ok(Notes.out(n.p) == 1 && Notes.left(n.p).getFirst().again, "A Round's sung once more");
        });
        n.finish(SonicGeometry.SUNG + 8, () -> { jar.clean(); plain.clean(); });
    }

    @GameTest(template = T, batch = "sonictree.crescendo", timeoutTicks = 90)
    public static void theyGoOnFromTheBeginningOrFriendsJoinIn(GameTestHelper h) {
        NewHero n = hero(h, 14, SonicSkills.DA_CAPO), choir = hero(h, 14, SonicSkills.FULL_CHOIR);
        n.check(() -> {
            Notes.sing(n.p, at(n, -2, 1, 4)); Notes.sing(n.p, at(n, 2, 1, 4));
            n.ok(press(n, Move.CRESCENDO, Press.TAP), "All of them");
            Wolf dog = dog(choir, 3, 3);
            Notes.sing(choir.p, at(n, 0, 1, 6));
            n.ok(press(choir, Move.CRESCENDO, Press.TAP), "and theirs");
            boolean joined = dog.isAlive();
            n.ok(joined, "There's a dog");
        });
        n.after(2, () -> {
            long hard = Notes.theirs(choir.p).stream().filter(q -> q.hard).count();
            choir.clean();
            n.ok(hard == 3, "The note, the singer and the dog: " + hard);
        });
        n.finish(30, () -> n.ok(Notes.out(n.p) == 2, "Da Capo: they're still there: " + Notes.out(n.p)));
    }

    @GameTest(template = T, batch = "sonictree.breaker", timeoutTicks = 60)
    public static void itGoesThroughStoneAndHoldsThemAndShotsAreDust(GameTestHelper h) {
        NewHero n = hero(h, 18, SonicSkills.RESONANT_BREAKER, SonicSkills.SHAKE_TO_DUST);
        LivingEntity foe = n.foe(1, 4, true);
        BlockPos stone = BlockPos.containing(at(n, 1, 1, 6));
        Arrow[] shot = new Arrow[1];
        n.check(() -> {
            h.getLevel().setBlockAndUpdate(stone, Blocks.COBBLESTONE.defaultBlockState());
            // Three of them, all three blocks off.
            Notes.sing(n.p, at(n, -2, 1, 4)); Notes.sing(n.p, at(n, 4, 1, 4)); Notes.sing(n.p, at(n, 1, 1, 1));
            shot[0] = n.arrow(foe, new Vec3(1, .6, 9), new Vec3(0, 0, -.5));
        });
        n.finish(20, () -> {
            n.ok(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && foe.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() >= 6, "Three of them hold it still");
            n.ok(h.getLevel().getBlockState(stone).isAir(), "Stone's no better than glass");
            n.ok(shot[0].isRemoved(), "and there's nothing left of the arrow");
        });
    }

    @GameTest(template = T, batch = "sonictree.feedback", timeoutTicks = 40)
    public static void aCryThroughTheirWallComesOutAsTwoAndAShriekIsTheOtherOne(GameTestHelper h) {
        NewHero n = hero(h, 10, SonicSkills.FEEDBACK_LOOP);
        LivingEntity foe = n.foe(0, 7, true);
        n.check(() -> {
            n.ok(press(n, Move.WALL, Press.TAP) && press(n, Move.CRY, Press.TAP) && Notes.left(n.p).size() == 2, "Two come out: " + Notes.left(n.p).size());
            quiet(n);
            float was = NewHero.hurt(foe);
            n.ok(SonicSkills.focusedShriek(n.p, 3), "A shriek");
            near(n, NewHero.hurt(foe) - was, 11, .2, "by itself");
            quiet(n); ringed(n, foe);
            was = NewHero.hurt(foe);
            n.ok(SonicSkills.focusedShriek(n.p, 3), "And with a ring on them");
            near(n, NewHero.hurt(foe) - was, 11 + SonicGeometry.crossing(SonicMoves.tier(n.p), 2), .3, "it's a crossing as well");
        });
        n.finish(1, () -> {});
    }

    // ---- Echo Cartographer

    @GameTest(template = T, batch = "sonictree.hearing", timeoutTicks = 100)
    public static void aRingShowsThemAndAGoodEarKnowsWhereItHurts(GameTestHelper h) {
        NewHero n = hero(h, 10, SonicSkills.PERFECT_PITCH, SonicSkills.GOOD_EAR), plain = hero(h, 10);
        Mob foe = n.foe(0, 6, true), other = n.foe(-3, 1, true);
        // (Nobody's glow outlasts the tick for a player who isn't in the list.)
        boolean[] seen = new boolean[2];
        for (int i = 1; i < 16; i++) n.after(i, () -> { N.tick(h.getLevel().getServer()); seen[0] |= PrivateGlow.shows(n.p, other); seen[1] |= PrivateGlow.shows(plain.p, other); });
        n.check(() -> { Notes.sing(plain.p, at(n, -4, 1, 3)); Notes.sing(n.p, at(n, -4, 1, 3)); n.look(foe.getEyePosition()); foe.setTarget(n.p); n.ok(hold(n, Move.LISTEN), "Listening"); });
        n.after(16, () -> n.ok(seen[0] && !seen[1], "What a ring goes over shows: " + seen[0] + seen[1]));
        n.after(30, () -> n.ok(!Listening.known(n.p, foe), "Not for two seconds"));
        n.finish(60, () -> {
            plain.clean();
            n.ok(Listening.known(n.p, foe), "and then they know it");
            let(n, Move.LISTEN);
            quiet(n);
            float was = NewHero.hurt(foe);
            Notes.cross(n.p, foe, 2);
            near(n, NewHero.hurt(foe) - was, 1.5 * SonicGeometry.crossing(SonicMoves.tier(n.p), 2), .3, "Half as much again");
        });
    }

    @GameTest(template = T, batch = "sonictree.echo", timeoutTicks = 60)
    public static void theSweepLeavesARingInEverybodyAndTheirOwnNoiseIsOneToo(GameTestHelper h) {
        NewHero n = hero(h, 14, SonicSkills.DEEP_ECHO, SonicSkills.OWN_GOAL), plain = hero(h, 10);
        LivingEntity a = n.foe(3, 5, true), b = n.foe(-3, 6, true);
        n.check(() -> {
            n.ok(SonicSkills.echoMap(plain.p) && Notes.theirs(plain.p).isEmpty(), "A sweep");
            plain.clean();
            n.ok(SonicSkills.echoMap(n.p) && Notes.theirs(n.p).stream().filter(q -> q.kind == Kind.ECHO).count() == 2, "With Deep Echo there's one out of each of them: " + Notes.theirs(n.p).size());
            quiet(n);
            Notes.sing(n.p, at(n, 0, 1, 8));
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().mobAttack(a), 2);
            n.ok(Notes.theirs(n.p).stream().filter(q -> q.kind == Kind.THEIRS && q.base.distanceTo(a.position()) < 1).count() == 1, "They swung, and that's one more");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "sonictree.howl", timeoutTicks = 90)
    public static void afterAHowlTheyGoAndLookAtTheNearestNote(GameTestHelper h) {
        NewHero n = hero(h, 14);
        Mob foe = n.foe(3, 5, false);
        double[] was = new double[1];
        n.check(() -> {
            foe.setTarget(n.p);
            Notes.put(new Note(n.p, Kind.CHORD, at(n, -4, 1, 7), 160));
            was[0] = foe.distanceToSqr(at(n, -4, 0, 7));
            n.ok(SonicSkills.dissonantWave(n.p) && foe.getTarget() == null && SonicSkills.hushed(foe), "It can't tell which of them it is");
        });
        n.finish(60, () -> n.ok(foe.getTarget() == null && foe.distanceToSqr(at(n, -4, 0, 7)) < was[0] - 4, "so it goes to look: " + was[0] + " to " + foe.distanceToSqr(at(n, -4, 0, 7)) + ", sent to " + SonicSkills.lost(foe)));
    }

    @GameTest(template = T, batch = "sonictree.map", timeoutTicks = 60)
    public static void aCartographerHearsEverythingThatsAlive(GameTestHelper h) {
        NewHero n = hero(h, 18, SonicSkills.CARTOGRAPHER);
        Mob still = n.foe(3, 6, true);
        n.check(() -> { Listening.each(n.p, 20); n.ok(PrivateGlow.shows(n.p, still), "It hasn't made a sound"); });
        n.finish(1, () -> {});
    }

    // ---- Harmonist

    @GameTest(template = T, batch = "sonictree.strings", timeoutTicks = 60)
    public static void aFriendsShotGoesThroughFasterAndARingComesBackOffTheWall(GameTestHelper h) {
        NewHero n = hero(h, 14, SonicSkills.SYMPATHETIC, SonicSkills.ECHO);
        Arrow[] shot = new Arrow[1];
        n.check(() -> {
            Wolf dog = dog(n, 0, -1);
            n.ok(press(n, Move.WALL, Press.TAP), "A wall");
            shot[0] = n.arrow(dog, new Vec3(0, 1.2, .8), new Vec3(0, 0, .6));
            Notes.sing(n.p, at(n, 0, 1, 6));
        });
        n.after(7, () -> {
            n.ok(shot[0].getDeltaMovement().z > .8 && Math.abs(shot[0].getBaseDamage() - 3) < .01, "Half as fast and half as hard again: " + shot[0].getDeltaMovement() + ", " + shot[0].getBaseDamage());
        });
        n.finish(20, () -> {
            n.ok(Notes.theirs(n.p).stream().anyMatch(q -> q.kind == Kind.ECHO && q.loud == 2 && q.base.distanceTo(at(n, 0, 0, 2.2)) < 1), "It got to the wall and it's come back, twice as loud");
        });
    }

    @GameTest(template = T, batch = "sonictree.sustain", timeoutTicks = 260)
    public static void withAFriendByItOneGoesOn(GameTestHelper h) {
        NewHero n = hero(h, 10, SonicSkills.SUSTAIN);
        n.check(() -> { dog(n, 2, 4); Notes.sing(n.p, at(n, 0, 1, 4)); });
        n.after(SonicGeometry.SUNG + 20, () -> n.ok(Notes.out(n.p) == 1, "Still going"));
        n.finish(SonicGeometry.SUSTAINED + 6, () -> n.ok(Notes.out(n.p) == 0, "but not for ever"));
    }

    @GameTest(template = T, batch = "sonictree.along", timeoutTicks = 60)
    public static void aFriendsBlowInARingBreaksItAndItMendsTheNearest(GameTestHelper h) {
        NewHero n = hero(h, 18, SonicSkills.SING_ALONG, SonicSkills.HARMONIST);
        LivingEntity foe = n.foe(0, 5, true);
        Wolf[] dog = new Wolf[1];
        n.check(() -> {
            dog[0] = dog(n, 0, 3.5);
            dog[0].setHealth(dog[0].getMaxHealth() - 5);
            foe.hurt(foe.damageSources().mobAttack(dog[0]), 2);
        });
        n.after(3, () -> { near(n, NewHero.hurt(foe), 2, .1, "A bite's a bite"); foe.setHealth(foe.getMaxHealth()); foe.invulnerableTime = 0; ringed(n, foe); foe.hurt(foe.damageSources().mobAttack(dog[0]), 2); });
        n.finish(6, () -> {
            near(n, NewHero.hurt(foe), 2 + SonicGeometry.crossing(SonicMoves.tier(n.p), 2), 1, "In a ring it's the other one");
            n.ok(dog[0].getHealth() > dog[0].getMaxHealth() - 5, "and it does them good: " + dog[0].getHealth());
        });
    }

    @GameTest(template = T, batch = "sonictree.round", timeoutTicks = 60)
    public static void aWallAllRoundThemAndShotsGoRoundThatWay(GameTestHelper h) {
        NewHero n = hero(h, 14, SonicSkills.IN_THE_ROUND), guard = hero(h, 14);
        Arrow[] shot = new Arrow[2];
        n.check(() -> {
            LivingEntity by = n.foe(5, 8, true);
            n.ok(press(n, Move.WALL, Press.TAP) && Walls.one(n.p, Walls.Kind.ROUND) != null, "All the way round");
            shot[0] = n.arrow(by, new Vec3(5, 1, 0), new Vec3(-.7, 0, 0));
        });
        n.after(8, () -> n.ok(shot[0].getDeltaMovement().x > 0 && shot[0].getOwner() == n.p, "From any side it goes back: " + shot[0].getDeltaMovement()));
        n.after(10, () -> {
            n.clean(); guard.p.setPos(guard.at(5, 2, 2));
            guard.ok(SonicSkills.resonantGuard(guard.p), "A hum");
            shot[1] = guard.arrow(guard.foe(5, 8, true), new Vec3(0, 1, 7), new Vec3(0, 0, -.9));
        });
        guard.finish(20, () -> {
            guard.ok(Math.abs(shot[1].getDeltaMovement().x) > .3 && shot[1].getOwner() != guard.p, "It goes round them: " + shot[1].getDeltaMovement());
            guard.ok(Notes.theirs(guard.p).stream().anyMatch(q -> q.kind == Kind.ECHO), "and that's a ring");
        });
    }

    // ---- Standing Wave

    @GameTest(template = T, batch = "sonictree.standing", timeoutTicks = 100)
    public static void whereRingsCrossInAStandingWaveTheyStay(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            n.look(at(n, 0, 0, 4));
            n.ok(StandingWave.activate(n.p, 3), "One stands");
            Notes.sing(n.p, at(n, -4, 1, 4)); Notes.sing(n.p, at(n, 4, 1, 4));
        });
        n.finish(38, () -> n.ok(StandingWave.bars(n.p) > 2, "They've stayed: " + StandingWave.bars(n.p)));
    }

    // ---- What nobody's told them

    @GameTest(template = T, batch = "sonictree.glass", timeoutTicks = 60)
    public static void onePaneOutOfAWindowWhole(GameTestHelper h) {
        NewHero n = hero(h, 6);
        BlockPos pane = BlockPos.containing(n.p.getEyePosition().add(0, 0, 6));
        n.check(() -> {
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) h.getLevel().setBlock(pane.offset(x, y, 0), Blocks.GLASS.defaultBlockState(), 2);
            n.ok(Cries.cry(n.p, false), "Sung at it");
            n.ok(Techniques.found(n.p, ModAbilities.SONIC_RESONANCE_ID, "wine_glass"), "They've found something out");
            n.ok(h.getLevel().getBlockState(pane).isAir(), "It's come out");
            n.ok(!h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pane).inflate(1.5), e -> e.getItem().is(Items.GLASS)).isEmpty(), "in one piece");
        });
        n.finish(2, () -> n.ok(h.getLevel().getBlockState(pane.east()).is(Blocks.GLASS), "and the rest of the window's still there"));
    }

    @GameTest(template = T, batch = "sonictree.goat", timeoutTicks = 60)
    public static void aGoatAnswersBack(GameTestHelper h) {
        NewHero n = hero(h, 6);
        n.check(() -> {
            Goat goat = EntityType.GOAT.create(h.getLevel());
            goat.setNoAi(true); goat.moveTo(at(n, 0, 0, 5)); goat.setHealth(goat.getMaxHealth()); n.add(goat);
            n.look(goat.getEyePosition());
            for (int i = 0; i < SonicHidden.PATIENCE; i++) { n.ok(!SonicHidden.goats(n.p), "Not yet"); Cries.cry(n.p, false); goat.setHealth(goat.getMaxHealth()); }
            n.ok(SonicHidden.goats(n.p), "It's had enough");
            quiet(n);
            Notes.voice(n.p);
            n.ok(Notes.theirs(n.p).stream().anyMatch(q -> q.kind == Kind.ECHO && q.base.distanceTo(goat.position()) < 1), "and it joins in from now on");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "sonictree.secrets", timeoutTicks = 60)
    public static void inTheDarkAndAfterALongSilence(GameTestHelper h) {
        NewHero n = hero(h, 6);
        LivingEntity foe = n.foe(0, 4, true), other = n.foe(3, 5, true);
        n.check(() -> {
            n.p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200));
            other.setHealth(1);
            SonicService.hit(n.p, other, 10);
            n.ok(SonicHidden.seesInTheDark(n.p), "Blind Man's Buff");
            n.ok(hold(n, Move.LISTEN), "Listening");
        });
        n.finish(12, () -> {
            for (int i = 0; i < 10; i++) Listening.each(n.p, i);
            n.ok(!n.p.hasEffect(MobEffects.BLINDNESS), "They don't need to see");
            let(n, Move.LISTEN);
            Cries.cry(n.p, false);
            float loud = NewHero.hurt(foe);
            foe.setHealth(foe.getMaxHealth());
            SonicHidden.quietFor(n.p, SonicHidden.SILENT);
            Cries.cry(n.p, false);
            near(n, NewHero.hurt(foe), loud * 3, .5, "Ten minutes without a sound");
            foe.setHealth(foe.getMaxHealth());
            SonicHidden.noise(n.p);
            Cries.cry(n.p, false);
            near(n, NewHero.hurt(foe), loud, .3, "and then it's only a cry");
        });
    }

    @GameTest(template = T, batch = "sonictree.time", timeoutTicks = 100)
    public static void besideAJukeboxTheyKeepTime(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Wolf[] dog = new Wolf[1];
        n.check(() -> {
            dog[0] = dog(n, -2, 5);
            BlockPos at = BlockPos.containing(at(n, 2, 0, 5));
            h.getLevel().setBlockAndUpdate(at, Blocks.JUKEBOX.defaultBlockState());
            ((JukeboxBlockEntity) h.getLevel().getBlockEntity(at)).setTheItem(new ItemStack(Items.MUSIC_DISC_CAT));
            Notes.sing(n.p, at(n, 1, 1, 5));
        });
        n.finish(26, () -> {
            n.ok(Techniques.found(n.p, ModAbilities.SONIC_RESONANCE_ID, "keeping_time"), "On the beat");
            n.ok(Notes.left(n.p).getFirst().period == SonicGeometry.BEAT, "One every beat: " + Notes.left(n.p).getFirst().period);
            n.ok(dog[0].hasEffect(MobEffects.MOVEMENT_SPEED), "and it gets into everybody's feet");
        });
    }
}
