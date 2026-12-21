package com.jayptucker.heroesevolved.client.conjure;

import com.jayptucker.heroesevolved.conjure.Element;

/**
 * One palette for coats and conjured armour, a row per element, each taken from its power's own art (CryoArt's ice,
 * PyroArt's ember, ElectroArt's ion, EarthArt's stone and jade) so a coat reads as that power's. {@code deep} shades,
 * {@code body} fills, {@code bright} rims and {@code core} is the hottest light.
 */
public record ConjurePalette(float[] deep, float[] body, float[] bright, float[] core) {
    private static final ConjurePalette FROST = new ConjurePalette(rgb(0x2E5470), rgb(0xA6D8EE), rgb(0xDDF1F8), rgb(0xF6FCFF));
    private static final ConjurePalette FLAME = new ConjurePalette(rgb(0xA32813), rgb(0xF76A13), rgb(0xFFBE42), rgb(0xFFF1C8));
    private static final ConjurePalette CHARGE = new ConjurePalette(rgb(0x3D52B8), rgb(0x5588FF), rgb(0x84D5FF), rgb(0xEAF5FF));
    private static final ConjurePalette STONE = new ConjurePalette(rgb(0x4A4440), rgb(0x8A8580), rgb(0x5FA36A), rgb(0xCFEBC9));

    private static final ConjurePalette LODE = new ConjurePalette(rgb(0x3E454D), rgb(0x8C99A8), rgb(0x4CFFA0), rgb(0xB8FFFF));

    public static ConjurePalette of(Element element) {
        if (element == null) return FROST;
        return switch (element) {
            case FROST -> FROST;
            case FLAME -> FLAME;
            case CHARGE -> CHARGE;
            case STONE -> STONE;
            case LODE -> LODE;
        };
    }

    public static float[] rgb(int color) {
        return new float[] {(color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F};
    }
}
