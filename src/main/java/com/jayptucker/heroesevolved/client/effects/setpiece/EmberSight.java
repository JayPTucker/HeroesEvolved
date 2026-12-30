package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/** Whose fire is dark, as this client was last told ({@code PYRO_DARK}, sent again every ten ticks with how long it has been). */
public final class EmberSight {
    /** {@code soot}: how black they are; {@code blue}: how far the cracks have turned; {@code lit}: how bright they are now. */
    public record Dark(float soot, float blue, float lit) {}

    private EmberSight() {}

    public static @Nullable Dark of(LivingEntity e, float partial) {
        Active a = SetPieceClient.boundTo(Piece.PYRO_DARK, e.getId());
        if (a == null || !e.isAlive()) return null;
        if (EmberArt.opened(a, e)) return null;
        float age = (float) a.target().x + a.age(partial), blueAt = (float) a.target().y, out = (float) a.target().z;
        float soot = Mth.clamp(age / 5, 0, 1) * Mth.clamp((out - age) / 10, 0, 1);
        if (soot < .02F) return null;
        // It ticks as it cools: brighter and quicker the nearer it is to turning, then steady blue, guttering at the very end.
        float near = Mth.clamp(age / Math.max(1, blueAt), 0, 1), beat = .5F + .5F * Mth.sin(age * (.25F + .35F * near) + e.getId());
        float lit = (.45F + .4F * near + .15F * Math.min(3, a.seed())) * (.72F + .28F * beat);
        if (out - age < 20) lit *= .55F + .45F * Mth.sin(age * 1.9F);
        return new Dark(soot * .95F, Mth.clamp((age - blueAt) / 8 + .5F, 0, 1), Mth.clamp(lit * soot, 0, 1));
    }
}
