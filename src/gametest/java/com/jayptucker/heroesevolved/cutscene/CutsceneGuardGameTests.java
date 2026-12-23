package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.endgame.CutsceneStages;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** No mob can go for, or hurt, anyone in a cutscene; before and after it they can. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class CutsceneGuardGameTests {
    private CutsceneGuardGameTests() {}

    private static Mob mob(ServerLevel level, EntityType<? extends Mob> type, ServerPlayer near) {
        Mob mob = type.create(level);
        mob.setPos(near.position().add(2, 0, 0));
        mob.setNoAi(true);
        level.addFreshEntity(mob);
        return mob;
    }

    private static float hurt(ServerPlayer p, java.util.function.Supplier<net.minecraft.world.damagesource.DamageSource> by) {
        p.setHealth(p.getMaxHealth());
        p.invulnerableTime = 0;
        p.hurt(by.get(), 4);
        return p.getMaxHealth() - p.getHealth();
    }

    /** What a zombie, a skeleton's arrow and a creeper can do to {@code p}: all of it, or none. */
    private static void mobs(GameTestHelper h, ServerPlayer p, boolean watching, String when) {
        ServerLevel level = p.serverLevel();
        Mob zombie = mob(level, EntityType.ZOMBIE, p), skeleton = mob(level, EntityType.SKELETON, p), creeper = mob(level, EntityType.CREEPER, p);
        Arrow arrow = new Arrow(level, skeleton, new ItemStack(Items.ARROW), null);
        try {
            h.assertTrue(CutsceneGuard.watching(p) == watching, when + ": in a cutscene is " + watching);
            zombie.setTarget(p);
            h.assertTrue((zombie.getTarget() == p) != watching, when + ": a zombie " + (watching ? "can't go" : "goes") + " for them");
            h.assertTrue(hurt(p, () -> p.damageSources().mobAttack(zombie)) > 0 != watching, when + ": its blow");
            h.assertTrue(hurt(p, () -> p.damageSources().arrow(arrow, skeleton)) > 0 != watching, when + ": a skeleton's arrow");
            // (Not a real blast: a test's player isn't in the level for one to find.)
            h.assertTrue(hurt(p, () -> p.damageSources().explosion(creeper, creeper)) > 0 != watching, when + ": a creeper's blast");
            Vec3 thrown = EventHooks.getExplosionKnockback(level, new Explosion(level, creeper, p.getX() + 1, p.getY(), p.getZ(), 3, false, Explosion.BlockInteraction.KEEP), p, new Vec3(-1, 0.4, 0));
            h.assertTrue(thrown.length() > 0.1 != watching, when + ": and its push");
        } finally {
            zombie.discard(); skeleton.discard(); creeper.discard(); arrow.discard();
            p.setHealth(p.getMaxHealth());
        }
    }

    @GameTest(template = "rewind_empty", batch = "cutscene_guard", timeoutTicks = 12000)
    public static void noMobTouchesAnyoneThroughTheRevealOrHisDeath(GameTestHelper h) {
        CutsceneStages.run(h, (p, stages) -> {
            mobs(h, p, false, "While the Dragon fights");
            Mob hunter = mob(p.serverLevel(), EntityType.ENDERMAN, p);
            hunter.setTarget(p);
            h.assertTrue(hunter.getTarget() == p, "An Enderman is after them");
            stages.fall();
            mobs(h, p, true, "As it lies fallen");
            CutsceneGuard.lose(p);
            h.assertTrue(hunter.getTarget() == null, "The one already after them loses them");
            hunter.discard();
            stages.change();
            mobs(h, p, true, "As it changes");
            stages.sylar();
            mobs(h, p, false, "Once he fights");
            stages.dies();
            mobs(h, p, true, "In his death's scene");
        });
    }
}
