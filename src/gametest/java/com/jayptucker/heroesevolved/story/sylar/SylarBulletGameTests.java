package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.story.sylar.SylarCollectionGameTests.*;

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

    /** The duel, past its talk, with him standing still and choosing nothing. */
    private static SylarEntity duel(GameTestHelper helper, ServerPlayer player) {
        SylarDuel.reset();
        SylarSightings.reset();
        SylarData data = wake(helper, player);
        SylarStory.out(player.getServer());
        com.jayptucker.heroesevolved.progression.PlayerProgressionService.setPowerLevel(player, HeroesEvolvedConfig.COMMON.sylarDuelPowerLevel.get());
        data.stalk(player.getUUID()).sightings = SylarStalk.before();
        helper.assertTrue(SylarDuel.begin(player, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 2, 12)))), "The duel starts");
        SylarDuel.skipTalk();
        SylarDuel.sylar().setNoAi(true);
        return SylarDuel.sylar();
    }

    private static void over(GameTestHelper helper, ServerPlayer player) {
        SylarDuel.reset();
        Dampening.clear();
        reset(helper);
        remove(player);
    }

    @GameTest(template = "rewind_empty", batch = "sylar.bullets_real", timeoutTicks = 300)
    public static void realNullifierAndRifleShotsNeverReachHimInTheDuel(GameTestHelper helper) {
        reset(helper);
        ServerPlayer player = player(helper, ModAbilities.PHASING_ID, 4, "bullets-duel");
        List<ArmorStand> guns = new ArrayList<>();
        SylarEntity sylar;
        try {
            sylar = duel(helper, player);
            ServerLevel level = player.serverLevel();
            // A Nullifier, a Longshot and a rifle a few steps off, and a rifle with its muzzle nearly on him.
            ResourceLocation[] ids = {PowerWeapons.DAMPENER_GUN, PowerWeapons.DAMPENER_SNIPER, PowerWeapons.AGENT_RIFLE, PowerWeapons.AGENT_RIFLE};
            Vec3[] at = {new Vec3(7, 0, 0), new Vec3(-7, 0, 0), new Vec3(5, 0, 5), new Vec3(-1, 0, 1)};
            for (int i = 0; i < ids.length; i++) {
                ArmorStand stand = EntityType.ARMOR_STAND.create(level);
                Vec3 p = sylar.position().add(at[i]);
                stand.setPos(p.x, p.y, p.z);
                stand.setNoGravity(true);
                stand.setInvulnerable(true);
                stand.setItemSlot(EquipmentSlot.MAINHAND, PowerWeapons.gun(ids[i]));
                level.addFreshEntity(stand);
                PowerWeapons.draw(stand);
                guns.add(stand);
            }
        } catch (RuntimeException | AssertionError error) { over(helper, player); throw error; }
        float health = sylar.getHealth();
        int[] fired = new int[guns.size()];
        // (TaCZ times shots in real milliseconds: WeaponGameTests.)
        helper.onEachTick(() -> {
            long wait = 50 - (System.currentTimeMillis() - lastTick);
            if (wait > 0 && wait <= 50) try { Thread.sleep(wait); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            lastTick = System.currentTimeMillis();
            for (int i = 0; i < guns.size(); i++) {
                ArmorStand stand = guns.get(i);
                if (stand.isRemoved() || stand.tickCount < 30 || stand.tickCount % 5 != 0) continue;
                if (PowerWeapons.rounds(stand.getMainHandItem()) <= 1) PowerWeapons.reload(stand.getMainHandItem());
                PowerWeapons.bolt(stand);
                if (PowerWeapons.fire(stand, chest(sylar)).equals("SUCCESS")) fired[i]++;
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(fired[0] >= 6 && fired[1] >= 2 && fired[2] >= 8 && fired[3] >= 8,
                        "Every gun has fired: " + java.util.Arrays.toString(fired)))
                .thenExecuteAfter(20, guard(() -> {
                    try {
                        helper.assertTrue(SylarDuel.running() && sylar.isAlive(), "The duel is still on");
                        helper.assertTrue(!Dampening.struck(sylar), "No Nullifier or Longshot round got to him");
                        helper.assertTrue(sylar.getHealth() == health, "and no bullet did: " + sylar.getHealth() + " of " + health);
                        helper.succeed();
                    } finally { guns.forEach(ArmorStand::discard); over(helper, player); }
                }));
    }

    @GameTest(template = "rewind_empty", batch = "sylar.bullets_rules", timeoutTicks = 100)
    public static void hisHandIsUpAtPointBlankHoweverManyComeAndWithHisGiftsShotOff(GameTestHelper helper) {
        reset(helper);
        ServerPlayer player = player(helper, ModAbilities.PHASING_ID, 4, "bullets-rules");
        List<Projectile> shots = new ArrayList<>();
        try {
            SylarEntity sylar = duel(helper, player);
            ServerLevel level = player.serverLevel();
            Vec3 chest = chest(sylar), near = chest.add(1.1, 0, 0), far = chest.add(6, 0, 0);
            Projectile close = round(level, player, PowerWeapons.DAMPENER_GUN, near, chest);
            shots.add(close);
            helper.assertTrue(stopped(level, close) && close.getDeltaMovement().lengthSqr() == 0 && !close.isRemoved(),
                    "Fired from inside his reach, it still stops");
            Projectile past = round(level, player, PowerWeapons.AGENT_RIFLE, near, near.add(4, 0, 0));
            shots.add(past);
            helper.assertTrue(!stopped(level, past), "One fired from there at something else goes on its way");
            // More at once than he can hold.
            for (int i = 0; i < SylarProjectiles.MAX_HELD + 12; i++) {
                Projectile shot = round(level, player, PowerWeapons.AGENT_RIFLE, far, chest);
                shots.add(shot);
                helper.assertTrue(stopped(level, shot), "Round " + i + " of a burst is stopped");
            }
            helper.assertTrue(shots.stream().filter(s -> !s.isRemoved()).count() == SylarProjectiles.MAX_HELD + 1, "The ones past his hands' fill are knocked out of the air");
            // His gifts switched off by a gun: his hand isn't. By a power, it is.
            Dampening.strike(player, sylar, chest);
            helper.assertTrue(Dampening.dampened(sylar) && !Dampening.dampenedPastRounds(sylar), "A round quiets his gifts");
            helper.assertTrue(stopped(level, add(shots, round(level, player, PowerWeapons.DAMPENER_GUN, far, chest))), "but the next round is stopped all the same");
            Dampening.quiet(player, sylar, 100);
            helper.assertTrue(Dampening.dampenedPastRounds(sylar), "A power's touch silences all of him");
            helper.assertTrue(!stopped(level, add(shots, round(level, player, PowerWeapons.AGENT_RIFLE, far, chest))), "and then a bullet gets by");
        } finally { shots.forEach(Projectile::discard); over(helper, player); }
        helper.succeed();
    }

    private static Projectile add(List<Projectile> shots, Projectile shot) { shots.add(shot); return shot; }
    private static boolean stopped(ServerLevel level, Projectile shot) {
        return SylarProjectiles.intercept(level, shot, shot.position(), shot.position().add(shot.getDeltaMovement()));
    }

    @GameTest(template = "rewind_empty", batch = "sylar.bullets_hall", timeoutTicks = 300)
    public static void inHisHallARoundLandsOnlyWhileHeReelsAndOpensNothingAfterIt(GameTestHelper helper) {
        reset(helper);
        ServerPlayer fighter = player(helper, ModAbilities.PHASING_ID, 4, "bullets-hall");
        SylarEntity[] sylar = new SylarEntity[1];
        try { sylar[0] = open(helper, fighter); }
        catch (RuntimeException | AssertionError error) { remove(fighter); throw error; }
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(ready(sylar[0]), unready(sylar[0])))
                .thenExecuteAfter(5, guard(() -> {
                    try {
                        ServerLevel hall = (ServerLevel) sylar[0].level();
                        Vec3 chest = chest(sylar[0]), from = chest.add(0, 0, 5);
                        // Straight through TaCZ's own hit, with nothing sweeping the air before it.
                        round(hall, fighter, PowerWeapons.DAMPENER_GUN, from, chest).tick();
                        helper.assertTrue(!Dampening.struck(sylar[0]), "On his feet, a Nullifier's round does nothing to him");
                        sylar[0].staggerFor(50);
                        round(hall, fighter, PowerWeapons.DAMPENER_GUN, from, chest).tick();
                        helper.assertTrue(Dampening.struck(sylar[0]), "While he reels it lands");
                        sylar[0].stagger = 0;
                        Projectile next = round(hall, fighter, PowerWeapons.DAMPENER_GUN, from, chest);
                        helper.assertTrue(Dampening.dampened(sylar[0]) && stopped(hall, next), "Back on his feet, his gifts quiet, he stops the next one");
                        next.discard();
                        helper.succeed();
                    } finally { Dampening.clear(); reset(helper); remove(fighter); }
                }));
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
