package com.jayptucker.heroesevolved.formula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What the Formula has done to one body, kept for good (it survives death): how many times it woke a power, and when
 * the last dose went in. The count moves the player along their blood's order and builds tolerance; the time keeps the
 * next dose waiting ({@link FormulaService}).
 *
 * @param awakenings how many doses woke a power in this body
 * @param lastDose   the calendar time ({@code village/Days.clock}) of the last dose taken, or -1 for never
 */
public record FormulaHistory(int awakenings, long lastDose) {
    public static final FormulaHistory NONE = new FormulaHistory(0, -1);

    public static final Codec<FormulaHistory> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("awakenings", 0).forGetter(FormulaHistory::awakenings),
            Codec.LONG.optionalFieldOf("last_dose", -1L).forGetter(FormulaHistory::lastDose)
    ).apply(instance, FormulaHistory::new));

    public FormulaHistory dosed(long at, boolean awakened) { return new FormulaHistory(awakenings + (awakened ? 1 : 0), at); }
}
