package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.phasing.StoneFixtures;
import com.jayptucker.heroesevolved.sonic.Note.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.sonic.SonicReworkGameTests.*;

/** What a singer does with a friend ({@link SonicPartners}), and their three Ultimates ({@link SonicUltimates}). */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SonicFriendsGameTests {
    private static final String T = "rewind_empty";
    private static NewHero singer(GameTestHelper h, int level) { return new NewHero(h, ModAbilities.SONIC_RESONANCE_ID, level, true); }
    private static void stand(NewHero n, double x, double z) { n.p.setPos(n.at(x, 2, z)); n.p.setOnGround(true); n.p.setDeltaMovement(Vec3.ZERO); }

    @GameTest(template = T, batch = "sonicfriend.stones", timeoutTicks = 60)
    public static void stonesAFriendsStoodUpGoOnSinging(GameTestHelper h) {
        NewHero n = singer(h, 10), friend = new NewHero(h, ModAbilities.PHASING_ID, 10, true);
        n.check(() -> {
            n.ally(friend); stand(friend, 2, 2);
            for (int[] q : new int[][] {{2, 7}, {8, 7}, {5, 10}}) StoneFixtures.pillar(friend.p, BlockPos.containing(n.at(q[0], 2, q[1])), 2);
        });
        n.finish(20, () -> {
            Notes.sing(n.p, n.at(5, 3, 8));
            long up = Notes.theirs(n.p).stream().filter(q -> q.kind == Kind.ECHO).count();
            friend.clean();
            n.ok(up == 3, "Every one of them: " + up + ", " + n.told);
            n.ok(Notes.out(n.p) == 1, "and they aren't the singer's to count");
        });
    }

    @GameTest(template = T, batch = "sonicfriend.flypast", timeoutTicks = 60)
    public static void aFriendInTheAirTakesANoteWithThem(GameTestHelper h) {
        NewHero n = singer(h, 10), friend = new NewHero(h, ModAbilities.FLIGHT_ID, 10, true);
        n.check(() -> {
            n.ally(friend);
            Notes.sing(n.p, n.at(5, 4, 6));
            friend.p.setPos(n.at(5, 4, 9));
            friend.p.setData(ModDataAttachments.PLAYER_FLIGHT.get(), friend.p.getData(ModDataAttachments.PLAYER_FLIGHT.get()).startLaunch(false, 0));
        });
        n.after(3, () -> { n.ok(Notes.left(n.p).getFirst().on == null, "It's too far off"); friend.p.setPos(n.at(5, 4, 7)); });
        n.after(7, () -> { n.ok(Notes.left(n.p).getFirst().on == friend.p, "Through it, and it goes with them"); friend.p.setPos(n.at(8, 4, 9)); });
        n.finish(9, () -> {
            Note q = Notes.left(n.p).getFirst();
            double off = q.at.distanceTo(friend.p.position());
            friend.clean();
            n.ok(q.kind == Kind.CARRIED && off < 3, "It's still with them: " + off);
        });
    }

    // ---- The three

    @GameTest(template = T, batch = "sonicfriend.final", timeoutTicks = 170)
    public static void fiveNotesAndTheyreThrown(GameTestHelper h) {
        NewHero n = hero(h, 15);
        LivingEntity foe = n.foe(0, 4, true);
        n.check(() -> n.ok(Ultimates.start(new SonicUltimates.FinalMovement(n.p, 5, foe)), "They hum"));
        n.after(40, () -> {
            n.ok(foe.getY() > n.p.getY() + 1, "It's off the ground");
            n.ok(Notes.theirs(n.p).stream().filter(q -> q.kind == Kind.SHOWN).count() >= 2, "with notes round it");
        });
        n.finish(SonicUltimates.FinalMovement.THROWN + 4, () -> n.ok(NewHero.hurt(foe) >= 25, "Five of them and a scream: " + NewHero.hurt(foe)));
    }

    @GameTest(template = T, batch = "sonicfriend.dead", timeoutTicks = 280)
    public static void nothingsHeardInItAndThenItAllIs(GameTestHelper h) {
        NewHero n = hero(h, 15);
        LivingEntity foe = n.foe(3, 5, true);
        SonicUltimates.DeadAir[] air = new SonicUltimates.DeadAir[1];
        Arrow[] shot = new Arrow[1];
        n.check(() -> n.ok(Ultimates.start(air[0] = new SonicUltimates.DeadAir(n.p, 5, null)), "Quiet"));
        n.after(30, () -> {
            n.ok(foe.hasEffect(MobEffects.WEAKNESS) && Dampening.dampened(foe), "There's nothing in there for them");
            shot[0] = n.arrow(foe, new Vec3(0, 1.4, 6), new Vec3(0, 0, -1));
        });
        n.after(40, () -> n.ok(shot[0].getDeltaMovement().length() < .4 && air[0].kept() >= 1, "It's stopped, and it's been kept: " + air[0].kept()));
        n.after(SonicUltimates.DeadAir.TICKS - 6, () -> foe.setHealth(foe.getMaxHealth()));
        n.finish(SonicUltimates.DeadAir.TICKS + 3, () -> n.ok(NewHero.hurt(foe) >= 5, "and out it all comes: " + NewHero.hurt(foe)));
    }

    @GameTest(template = T, batch = "sonicfriend.anthem", timeoutTicks = 340)
    public static void everybodyHasAPartInIt(GameTestHelper h) {
        NewHero n = singer(h, 15), friend = new NewHero(h, ModAbilities.FLIGHT_ID, 10, true);
        n.check(() -> {
            n.ally(friend); stand(friend, 6, 3);
            friend.p.setHealth(4); n.p.setHealth(n.p.getMaxHealth());
            n.ok(Ultimates.start(new SonicUltimates.Anthem(n.p, 5, null)), "They sing");
        });
        n.finish(SonicUltimates.Anthem.CHORD * 2 + 5, () -> {
            float now = friend.p.getHealth();
            boolean strong = friend.p.hasEffect(MobEffects.DAMAGE_BOOST) && friend.p.hasEffect(MobEffects.DAMAGE_RESISTANCE);
            friend.clean();
            n.ok(now >= 15.5 && strong, "Close together, it's twice the good: " + now);
        });
    }
}
