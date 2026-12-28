package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * Four Seasons: a whole year goes by inside a ring twelve blocks across. Spring takes them off their feet, summer closes
 * over them and holds, autumn comes down brown and hard, and in winter the bare boughs they hang in snap. The ring is
 * shown in seed leaves a second before, and doesn't move once it is.
 */
public final class FourSeasons extends Signatures.Run {
    public static final String MECHANIC = "four_seasons";
    private final Vec3 at;

    private FourSeasons(ServerPlayer p, int tier, Vec3 at) { super(p, tier); this.at = at; }

    /** From the ground, or from up in a tree of theirs: anywhere there is something underfoot to press their palms to. */
    static boolean canUse(ServerPlayer p) { return !Wild.wooden(p) && (p.onGround() || ground(p, p.position().add(0, .3, 0)).distanceTo(p.position()) < 3); }
    public static boolean usable(ServerPlayer p) { return canUse(p); }
    public static boolean activate(ServerPlayer p, int tier) {
        Vec3 at = aimed(p, 9, 0);
        if (Math.abs(at.y - p.getY()) > 14) at = ground(p, p.position().add(0, .3, 0));
        pose(p, ArmPose.OG_PALMS, 40);
        show(p, Piece.OG_YEAR, at, at.add(0, 1, 0), YEAR_WIDE, null);
        sound(p, at, SoundEvents.AZALEA_LEAVES_PLACE, 1.6F, .6F);
        sound(p, p.position(), SoundEvents.ROOTED_DIRT_PLACE, 1.4F, .6F);
        return Signatures.start(MECHANIC, new FourSeasons(p, tier, at));
    }

    private List<LivingEntity> inside() {
        return StyleHits.foes(player, at.add(0, 1.5, 0), YEAR_WIDE + 2).stream().filter(t -> flat(t.position(), at) <= YEAR_WIDE + t.getBbWidth() * .5 && Math.abs(t.getY() - at.y) < 6).toList();
    }

    @Override protected boolean tick() {
        ServerPlayer p = player;
        if (age == SPRING_AT) {
            sound(p, at, SoundEvents.ROOTED_DIRT_BREAK, 2, .6F);
            sound(p, at, SoundEvents.SPORE_BLOSSOM_PLACE, 1.6F, 1);
            shake(p, at, 18, .3F, 8);
            for (LivingEntity t : inside()) { OvergrowthService.strike(p, t, damage(p, 3.5), t.position(), 1); Casts.move(t, new Vec3(0, .82, 0)); }
        }
        if (age == SUMMER_AT) sound(p, at, SoundEvents.AZALEA_LEAVES_PLACE, 2, .5F);
        if (age >= SUMMER_AT && age < WINTER_AT) for (LivingEntity t : inside()) {
            Captives.Captive c = Captives.hold(p, t, Captives.How.HUNG, 6);
            if (c != null) c.at = new Vec3(t.getX(), ground(p, t.position().add(0, .5, 0)).y + 1.5, t.getZ());
        }
        if (age >= AUTUMN_AT && age < WINTER_AT && (age - AUTUMN_AT) % 5 == 2) {
            sound(p, at, SoundEvents.CHERRY_LEAVES_FALL, 2, .6F);
            sound(p, at, SoundEvents.ARROW_HIT, .5F, 1.6F);
            for (LivingEntity t : inside()) OvergrowthService.strike(p, t, damage(p, 1.7), Casts.centre(t).add(0, 2, 0), .5);
        }
        if (age == WINTER_AT) {
            sound(p, at, SoundEvents.WOOD_BREAK, 2, .5F);
            sound(p, at, SoundEvents.GLASS_BREAK, .7F, .6F);
            shake(p, at, 20, .5F, 9);
            for (LivingEntity t : inside()) {
                Captives.free(t, p);
                OvergrowthService.strike(p, t, damage(p, 7), Casts.centre(t).add(0, 2, 0), 1.6);
                Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.3).add(0, -.7, 0));
            }
            Regrowth.round(p, at, YEAR_WIDE);
        }
        return age < YEAR;
    }
}
