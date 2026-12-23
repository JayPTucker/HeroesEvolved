package com.jayptucker.heroesevolved.mixin;

import net.minecraft.core.Holder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** What a registered name stands for, so {@code minecraft:overworld} can mean Minecraft's own land again (newworld/KeptLand). */
@Mixin(Holder.Reference.class)
public interface HolderReferenceInvoker<T> {
    @Invoker("bindValue") void heroesEvolved$bindValue(T value);
}
