package com.jayptucker.heroesevolved.client.landfalls;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Letters as the Navigator makes them: single strokes in capitals, each a little different from the last. A letter is a few lines on
 * a grid four wide and six tall, so it can be written at any size and slant, in ink, pencil or print.
 */
final class Scrawl {
    private Scrawl() {}

    /** Each letter's strokes: two figures to a point (across, down), a space between strokes. */
    private static final Map<Character, String> LETTERS = new HashMap<>();
    static {
        String[] all = {
                "A 062046 1434", "B 00063635340303 0030413203", "C 41301001051636 3645", "D 0006264541200000", "E 400006 46064606 0333", "F 0600 0040 0333",
                "G 4130100105163645 4323 4345", "H 0006 4046 0343", "I 2026", "J 40453616050504", "K 0006 4003 0346", "L 000646", "M 0600234046", "N 06004640",
                "O 1030414536160501 0110", "P 0600304142330303", "Q 10304145361605011010 3446", "R 0600304142330303 2346", "S 41301001021333444536160505", "T 0040 2026", "U 000516364540",
                "V 002640", "W 0016233640", "X 0046 4006", "Y 002340 2326", "Z 00400646", "0 1030414536160501 0110", "1 112026 1636", "2 0110304142060646", "3 0110304142332333444536160505",
                "4 36300444", "5 400003334445360606", "6 40100205163645443303", "7 004016", "8 10304142331302011010 13040516364544331313", "9 43130201103041444536160606",
                ". 2526", ", 251706", "' 2021", "? 0110304142232324 2526", "! 2024 2526", "- 1333", ": 2222 2525", "/ 4006", "_ 0646", "( 30121436", ") 10323416", "\" 1011 3031", "+ 2224 1333", "# 1016 3036 0242 0444"};
        for (String one : all) LETTERS.put(one.charAt(0), one.substring(2));
    }

    static float width(String text, float tall) { return Math.max(0, text.length() * 5.6F - 1.6F) * tall / 6; }

    /** {@code text}, its top left at {@code x, y}, {@code tall} pixels high; {@code shake} is how unsteady the hand is (0 is print). */
    static void write(Ink on, String text, float x, float y, float tall, float wide, int color, float strength, float shake) {
        float unit = tall / 6, at = x;
        int n = 0;
        for (char c : text.toUpperCase(Locale.ROOT).toCharArray()) {
            String strokes = LETTERS.get(c);
            int seed = 31 * n++ + text.hashCode();
            if (strokes != null) {
                float up = (Ink.hash(seed, 1, 3) - .5F) * shake * unit * 1.6F, lean = (Ink.hash(seed, 2, 3) - .5F) * shake * .22F, grow = 1 + (Ink.hash(seed, 3, 3) - .5F) * shake * .2F;
                for (String stroke : strokes.split(" ")) {
                    float px = 0, py = 0;
                    for (int i = 0; i + 1 < stroke.length(); i += 2) {
                        float gx = stroke.charAt(i) - '0', gy = stroke.charAt(i + 1) - '0';
                        gx += (Ink.hash(seed, i + 11, 5) - .5F) * shake * .5F;
                        gy += (Ink.hash(seed, i + 57, 5) - .5F) * shake * .5F;
                        float qx = at + (gx + (3 - gy) * lean) * unit * grow, qy = y + gy * unit * grow + up;
                        if (i > 0) on.line(px, py, qx, qy, wide, color, strength);
                        px = qx; py = qy;
                    }
                }
            }
            at += 5.6F * unit;
        }
    }
    static void middle(Ink on, String text, float cx, float y, float tall, float wide, int color, float strength, float shake) {
        write(on, text, cx - width(text, tall) / 2, y, tall, wide, color, strength, shake);
    }
}
