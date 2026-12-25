package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Act;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A spell of Iron's Spells that takes a while is cast by the mod's own clock, in nobody's turn: it is its caster's ({@link Act}).
 * And one that another mod has added may set that mod's clock going.
 * Applied only with it installed; {@code require = 0} leaves a changed one be.
 */
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.api.spells.AbstractSpell", remap = false)
public abstract class IronsSpellsTurnMixin {
    @Inject(method = "castSpell", at = @At("HEAD"), require = 0, remap = false)
    private void heroesevolved$theirTurn(Level level, int rank, ServerPlayer caster, @Coerce Object how, boolean cooldown, CallbackInfo ci) {
        Act.uses(caster, this);
        Act.begins(caster);
    }
    @Inject(method = "castSpell", at = @At("RETURN"), require = 0, remap = false)
    private void heroesevolved$turnOver(Level level, int rank, ServerPlayer caster, @Coerce Object how, boolean cooldown, CallbackInfo ci) { Act.ends(caster); }
}
