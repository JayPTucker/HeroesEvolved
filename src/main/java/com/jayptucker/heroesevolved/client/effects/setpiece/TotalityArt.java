package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Eclipse armour's Totality (helix/Totality): its wearer carries the moon's shadow. Everything as near them as it reaches stands in
 * twilight, with a sunset all the way round its rim and what is left of the sun falling as crescents just inside it
 * ({@link Radiance#dusk}); so whoever stands in the dusk has no power, and the rim is where it gives it back. The ring behind
 * their shoulders is the eclipsed sun itself: a black face, and the corona streaming off it.
 * <p>It comes on as one does: the shadow runs out from their feet, and the last bead of the sun goes out on the ring. It ends the
 * same way backward, the bead first.
 */
final class TotalityArt {
    private static final float[] SUNSET = rgb(0xFFA24A), PEARL = rgb(0xFFE9C4), BLACK = rgb(0x020205);
    /** Ticks until it stands whole. */
    static final int STANDS = 30;
    /** The ring behind the shoulders (client/EclipseArmourModels, "corona"): how far back it stands, and the black face that fills it. */
    private static final double BACK = .30;
    private static final float FACE = .37F;

    private TotalityArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (!c.soft() || !(a.bound(c) instanceof LivingEntity wearer) || wearer.isRemoved()) return;
        boolean ends = a.piece() == Piece.TOTALITY_ENDS;
        // The piece outlives its last telling a little, so nothing shows between two of them; unheard from for longer, it fades.
        float gone = ends ? smooth(0, 14, t) : smooth(a.piece().ticks - 12, a.piece().ticks, t), there = 1 - gone;
        float runs = ends ? 1 - .35F * gone * gone : smooth(0, 16, t), reach = a.scale() * runs;
        float deep = ends ? there : smooth(2, 26, t) * there, rim = ends ? there : (1 + 1.6F * (1 - smooth(10, 26, t))) * there;
        // From inside it, the dark is lighter: whoever is in it has to fight in it.
        boolean own = wearer == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        Radiance.dusk(c, a.at(c), reach, (own ? .46F : .58F) * deep, rim, 1, SUNSET, (a.seed() & 63) * .37F);
        if (!own) ring(c, wearer, t, ends);
    }

    /** The eclipsed sun behind the shoulders. */
    private static void ring(Canvas c, LivingEntity wearer, float t, boolean ends) {
        Vec3 right = BodyAnchors.shoulder(wearer, c.partial(), true), left = BodyAnchors.shoulder(wearer, c.partial(), false), across = right.subtract(left);
        if (across.lengthSqr() < 1e-6) return;
        Vec3 back = across.cross(UP).normalize();
        Vec3 at = left.add(right).scale(.5).add(back.scale(BACK));
        float there = ends ? 1 - smooth(6, 24, t) : smooth(0, 10, t);
        // The bead: the last of the sun as it goes, and the first of it as it comes back.
        float bead = ends ? smooth(0, 5, t) * (1 - smooth(9, 24, t)) : smooth(0, 4, t) * (1 - smooth(9, STANDS - 4, t));
        float open = ends ? 1 : smooth(8, STANDS, t);
        Radiance.corona(c, at, back, FACE, 1.3F, PEARL, .85F * there, 1, open, (wearer.getId() & 31) * .13F);
        // (A plain black disc: Radiance's own eclipse goes soft this near a body, and there was no face at all.)
        Vec3 face = at.add(back.scale(.045));
        c.disc(face, back, FACE, BLACK, there, there);
        if (bead > .01F) Radiance.glow(c, AuroraShapes.on(face.add(back.scale(.02)), AuroraShapes.across(back), .8F, FACE), .16F + .34F * bead, PEARL, bead, 1, 0, 0);
    }
}
