package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What some of a Mirage's presses need in front of them before the sweep can press them: a lie somebody believes, a real wall, a small house, a blow struck. */
public final class MirageFixtures {
    private MirageFixtures() {}

    public static void rested(NewHero hero) { Shimmers.SHIMMERS.fill(hero.p); }

    /** A wolf of {@code hero}'s, already believed {@code steps} deep. */
    public static Lie wolf(NewHero hero, Vec3 at, double steps) {
        Lie l = CryWolf.wolf(hero.p, at);
        l.belief = steps;
        return Lies.tell(hero.p, l);
    }
    /** The hero's one lie of a shape. */
    static Lie only(NewHero hero, Shape shape) {
        var all = Lies.of(hero.p).stream().filter(l -> l.shape == shape).toList();
        hero.ok(all.size() == 1, "One " + shape + ": " + all.size() + " of " + Lies.of(hero.p).size() + " (" + hero.told + ")");
        return all.getFirst();
    }

    /** Before a press of the sweep's. */
    public static void stage(NewHero hero, LivingEntity foe, String move, Press how) {
        rested(hero);
        if (move.equals("mirage_come_true") && how != Press.DODGE) wolf(hero, foe.position().add(1.6, 0, -.6), 2);
        if (move.equals("mirage_false_front") && how == Press.SPRINT) { foe.setPos(hero.p.position().add(3, 0, 4)); wall(hero, 5); }
    }
    /** The foe is looked at; a wall and the ground are looked for along the level. */
    public static void aim(NewHero hero, LivingEntity foe, String move, Press how) {
        if (move.equals("mirage_false_front") && how == Press.SPRINT) { hero.look(hero.p.position().add(0, 1.62, 5)); return; }
        hero.look(Casts.centre(foe));
    }
    /** Before one of the tree's own keys. */
    public static void active(NewHero hero, LivingEntity foe, String node) {
        rested(hero);
        switch (node) {
            case "mirage_take_the_blame" -> { MirageNodes.struckBy(hero.p, foe, 4); hero.look(Casts.centre(foe)); }
            case "mirage_spitting_image", "mirage_vacant_lot" -> { foe.setPos(hero.p.position().add(4, 0, 6)); hero.look(Vec3.atCenterOf(wall(hero, 3).above())); }
            // A town needs a sky to hang in, and the arena has a lid.
            case "mirage_fata_morgana" -> { net.minecraft.gametest.framework.StructureUtils.removeBarriers(hero.h.getBounds(), hero.h.getLevel()); hero.look(Casts.centre(foe)); }
            default -> hero.look(Casts.centre(foe));
        }
    }

    /** A real wall of planks three wide and high, {@code far} ahead; its middle at the foot. Cleared away by the arena. */
    static BlockPos wall(NewHero hero, int far) {
        BlockPos foot = BlockPos.containing(hero.p.position().add(0, .1, far));
        for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++) hero.h.getLevel().setBlockAndUpdate(foot.offset(x, y, 0), Blocks.OAK_PLANKS.defaultBlockState());
        return foot;
    }
}
