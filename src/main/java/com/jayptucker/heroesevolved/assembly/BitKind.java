package com.jayptucker.heroesevolved.assembly;

import net.minecraft.network.chat.Component;

/** The five pieces, in the order their keys come. (A {@code Piece} is a drawing in this mod, so one of these is a "bit" in the code.) */
public enum BitKind {
    PLATE, BLADE, SPRING, WHEEL, EYE;

    public Component title() { return Component.translatable("piece.heroesevolved." + name().toLowerCase(java.util.Locale.ROOT)); }
}
