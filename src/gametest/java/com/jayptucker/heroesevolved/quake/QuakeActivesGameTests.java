package com.jayptucker.heroesevolved.quake;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Quake's three actives of December 2026: Liquefaction, Shake Loose and Skipping Stone do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class QuakeActivesGameTests {
    private static ServerPlayer player(GameTestHelper h, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "quake-actives")) {
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public void teleportTo(double x, double y, double z) {
                super.teleportTo(x, y, z); absMoveTo(x, y, z, getYRot(), getXRot());
            }
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 2))));
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        // A fresh player's three seconds of spawn protection never tick away for a fake one: clear them, or no blow lands.
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.QUAKE_ID).unlock(ModAbilities.QUAKE_ID));
        PlayerProgressionService.setLevel(p, 5); p.setOnGround(true);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.QUAKE_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T mob = type.create(h.getLevel());
        mob.setPos(at); mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void done(ServerPlayer p, Entity... others) {
        QuakeKit.forget(p);
        for (Entity e : others) if (e != null) e.discard();
    }

    /** The top of the template's floor, where bodies stand. */
    private static double floor(GameTestHelper h) { return h.absolutePos(new BlockPos(0, 2, 0)).getY(); }

    @GameTest(template = "rewind_empty", batch = "quake.actives.liquefy", timeoutTicks = 80)
    public static void liquefactionWarnsThenMiresWhoeverStandsInItAndSetsHard(GameTestHelper h) {
        var p = player(h, "quake_liquefaction");
        // Aimed at the floor about five blocks ahead.
        p.setXRot(18);
        Vec3 spot = Liquefaction.aim(p);
        h.assertTrue(spot != null && Math.abs(spot.y - floor(h)) < .01, "She aims at the ground ahead: " + spot);
        var caught = mob(h, EntityType.PILLAGER, new Vec3(spot.x, floor(h), spot.z));
        var clear = mob(h, EntityType.PILLAGER, new Vec3(spot.x + QuakeGeometry.LIQUEFY_RADIUS + 1, floor(h), spot.z));
        // The control: the one standing clear can be hurt at all, so its staying whole below means something.
        float before = clear.getHealth();
        clear.hurt(p.damageSources().playerAttack(p), 1);
        h.assertTrue(clear.getHealth() < before, "A blow can land on the one standing clear");
        float clearHealth = clear.getHealth(), full = caught.getHealth();
        h.assertTrue(Liquefaction.canUse(p) && Liquefaction.start(p, 4), "Liquefaction casts at the ground she aims at");
        h.assertTrue(Liquefaction.running(p) && !Liquefaction.liquid(p), "At first it only warns");
        h.assertTrue(!caught.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and nobody is slowed yet");
        h.runAfterDelay(QuakeGeometry.LIQUEFY_DELAY + 4, () -> {
            try {
                h.assertTrue(Liquefaction.liquid(p), "Then the ground turns");
                h.assertTrue(caught.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && caught.hasEffect(MobEffects.JUMP),
                        "Whoever stands in it wades at a crawl and can't jump");
                h.assertTrue(!clear.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Whoever stands clear is not");
                h.assertTrue(caught.getHealth() == full, "The slurry itself does no harm");
                h.assertTrue(Liquefaction.press(p), "A second press sets it hard");
                float blow = QuakeGeometry.liquefyDamage(4) * QuakeKit.power(p);
                h.assertTrue(Math.abs(full - caught.getHealth() - blow) < .3F, "Whoever is in it takes the blow: " + (full - caught.getHealth()) + " of " + blow);
                h.assertTrue(clear.getHealth() == clearHealth, "Whoever stands clear takes nothing");
                h.assertTrue(caught.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() >= 6, "and the set ground holds it fast");
                h.assertTrue(!Liquefaction.running(p) && !Liquefaction.press(p), "Then it is over, and the key casts anew");
                h.succeed();
            } finally { done(p, caught, clear); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "quake.actives.loose", timeoutTicks = 160)
    public static void shakeLooseTearsTheWeaponAwayNumbsTheArmAndGivesItBack(GameTestHelper h) {
        var p = player(h, "quake_shake_loose");
        var foe = mob(h, EntityType.VINDICATOR, p.position().add(0, 0, 6));
        foe.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        var other = mob(h, EntityType.VINDICATOR, p.position().add(3, 0, 6));
        var victim = mob(h, EntityType.PILLAGER, p.position().add(-3, 0, 6));
        float full = foe.getHealth();
        h.assertTrue(ShakeLoose.canUse(p) && ShakeLoose.start(p, 4), "Shake Loose finds the hand of the enemy she aims at");
        h.assertTrue(foe.getMainHandItem().is(Items.IRON_AXE), "For a beat its hand only shakes");
        h.runAfterDelay(QuakeGeometry.LOOSE_TUNE + 3, () -> {
            float tear = full - foe.getHealth(), expected = QuakeGeometry.looseDamage(4);
            h.assertTrue(tear >= expected - .01F && tear <= expected * 1.1F, "The tear hurts: " + tear + " of " + expected);
            h.assertTrue(foe.getMainHandItem().isEmpty() && ShakeLoose.loose(foe), "and the weapon is out of its hand");
            h.assertTrue(ShakeLoose.numb(foe) && !ShakeLoose.numb(other), "Its arm is numb; nobody else's is");
            // The control blow first (a body not numbed), then the numbed one, on the same victim.
            float v0 = victim.getHealth();
            victim.invulnerableTime = 0;
            victim.hurt(victim.damageSources().mobAttack(other), 6);
            float plain = v0 - victim.getHealth(), v1 = victim.getHealth();
            victim.invulnerableTime = 0;
            victim.hurt(victim.damageSources().mobAttack(foe), 6);
            float numbed = v1 - victim.getHealth();
            h.assertTrue(plain > 1 && Math.abs(numbed - plain * QuakeGeometry.LOOSE_NUMB) < .05F,
                    "A numbed arm's blow lands at half: " + numbed + " against " + plain);
            h.assertTrue(!h.getLevel().getEntitiesOfClass(Display.ItemDisplay.class, foe.getBoundingBox().inflate(6)).isEmpty(),
                    "The weapon lies a few blocks off, where you can see it");
        });
        h.runAfterDelay(QuakeGeometry.LOOSE_TUNE + QuakeGeometry.LOOSE_TICKS + 4, () -> {
            try {
                h.assertTrue(foe.getMainHandItem().is(Items.IRON_AXE) && !ShakeLoose.loose(foe), "Then it has its weapon back");
                h.assertTrue(!ShakeLoose.numb(foe), "and its arm is steady again");
                h.assertTrue(h.getLevel().getEntitiesOfClass(Display.ItemDisplay.class, foe.getBoundingBox().inflate(8)).isEmpty(),
                        "and the weapon it lay as is gone");
                h.succeed();
            } finally { done(p, foe, other, victim); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "quake.actives.skip_direct", timeoutTicks = 40)
    public static void skippingStoneStrikesTheFirstEnemyInItsWay(GameTestHelper h) {
        var p = player(h, "quake_skipping_stone");
        var foe = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 6));
        float full = foe.getHealth();
        h.assertTrue(SkippingStone.canUse(p) && SkippingStone.start(p, 4), "Skipping Stone flicks a pellet from the palm");
        h.runAfterDelay(6, () -> {
            try {
                float hit = full - foe.getHealth(), expected = QuakeGeometry.skipDamage(4, 0) * QuakeKit.power(p);
                h.assertTrue(Math.abs(hit - expected) < .3F, "A straight shot stings for the base: " + hit + " of " + expected);
                h.assertTrue(!SkippingStone.flying(p), "and is spent on the body it struck");
                h.succeed();
            } finally { done(p, foe); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "quake.actives.skip_bank", timeoutTicks = 40)
    public static void skippingStoneSkipsOffTheFloorAndHitsHarder(GameTestHelper h) {
        var p = player(h, "quake_skipping_stone");
        // Aimed down at the floor: straight on, it could never reach a body; it can only arrive by skipping.
        p.setXRot(20);
        Vec3 palm = QuakeGeometry.palm(p, 1, false, .6), dir = p.getLookAngle();
        double floor = floor(h);
        Vec3 skip = palm.add(dir.scale((palm.y - floor) / -dir.y));
        Vec3 up = QuakeGeometry.reflect(dir, new Vec3(0, 1, 0));
        Vec3 meet = skip.add(up.scale(.8 / up.y));
        var foe = mob(h, EntityType.PILLAGER, new Vec3(meet.x, floor, meet.z));
        float full = foe.getHealth();
        h.assertTrue(SkippingStone.start(p, 4), "Skipping Stone flicks a pellet at the floor");
        h.runAfterDelay(8, () -> {
            try {
                float hit = full - foe.getHealth(), expected = QuakeGeometry.skipDamage(4, 1) * QuakeKit.power(p);
                h.assertTrue(Math.abs(hit - expected) < .4F, "It skips up off the floor and strikes half again as hard: " + hit + " of " + expected);
                h.assertTrue(expected > QuakeGeometry.skipDamage(4, 0) * 1.4F, "(a skip is worth half again)");
                h.succeed();
            } finally { done(p, foe); }
        });
    }
}
