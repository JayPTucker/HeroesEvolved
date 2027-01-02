package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;


/**
 * No gun gets past Sylar's hand ({@link SylarProjectiles}; the user, December 23, 2026): real Nullifier and rifle shots in
 * the duel, from point blank too; more rounds at once than he can hold; a Nullifier's round that lands while he reels in
 * his Collection leaving him able to stop the next; and the frozen city, where his hand is up even with his guard broken.
 * The End's own rules are in {@code InheritanceGameTests.noBulletReachesHimUnlessHeIsOpen}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SylarBulletGameTests {
    private static long lastTick;

    private SylarBulletGameTests() {}

    /** A round of {@code gun}'s in the air at {@code from}, on its way to {@code at} fast enough to be there within the tick. */
    public static Projectile round(ServerLevel level, LivingEntity owner, ResourceLocation gun, Vec3 from, Vec3 at) {
        Projectile round = (Projectile) PowerWeapons.testBullet(level, 0);
        try {
            var id = round.getClass().getDeclaredField("gunId");
            id.setAccessible(true);
            id.set(round, gun);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
        round.setPos(from);
        round.setOwner(owner);
        round.setDeltaMovement(at.subtract(from).normalize().scale(8));
        level.addFreshEntity(round);
        return round;
    }

    private static Vec3 chest(SylarEntity sylar) { return sylar.getBoundingBox().getCenter(); }

    private static Projectile add(List<Projectile> shots, Projectile shot) { shots.add(shot); return shot; }
    private static boolean stopped(ServerLevel level, Projectile shot) {
        return SylarProjectiles.intercept(level, shot, shot.position(), shot.position().add(shot.getDeltaMovement()));
    }

    @GameTest(template = "rewind_empty", batch = "frozencity.bullets", timeoutTicks = 1400)
    public static void inTheFrozenCityNoBulletReachesHimEvenWithHisGuardBroken(GameTestHelper h) {
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        FrozenCityGameTests.toTheStab(h, owner, friend, "fc-bullets", 1400)
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    SylarEntity s = FrozenCityFight.sylar();
                    ServerLevel city = (ServerLevel) s.level();
                    float health = s.getHealth();
                    Vec3 chest = chest(s);
                    for (int broken : new int[] {0, 60}) {
                        f.broken = broken;
                        for (ResourceLocation gun : new ResourceLocation[] {PowerWeapons.DAMPENER_GUN, PowerWeapons.DAMPENER_SNIPER, PowerWeapons.AGENT_RIFLE}) {
                            // Straight through TaCZ's own hit (which tests the box of a body that has moved behind where it is).
                            s.setOldPosAndRot();
                            Projectile near = round(city, friend[0], gun, chest.add(0, 0, 2.5), chest);
                            near.tick();
                            h.assertTrue(near.isRemoved(), gun + " is knocked aside as it lands, his guard broken: " + (broken > 0));
                            Projectile far = round(city, friend[0], gun, chest.add(0, 0, 3), chest);
                            h.assertTrue(stopped(city, far), gun + " is stopped, his guard broken: " + (broken > 0));
                            far.discard();
                        }
                    }
                    h.assertTrue(!Dampening.struck(s) && s.getHealth() == health, "Nothing out of a gun touched him: " + s.getHealth() + " of " + health);
                    f.broken = 0;
                    FrozenCityGameTests.cleanUp(h.getLevel().getServer(), owner[0], friend[0]);
                })
                .thenSucceed();
    }
}
