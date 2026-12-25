package com.jayptucker.heroesevolved.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * Per-player comfort and accessibility settings for power effects. They
 * change only what this client sees; gameplay is unaffected. Editable in
 * game from Mods -> Heroes Evolved -> Config, or the Powers screen.
 *
 * <p>This class is also loaded on dedicated servers (the config is
 * registered by the main mod class), so it must not touch client classes;
 * see {@code client.VisualComfort} for the helpers that do.</p>
 */
public final class ClientVisualSettings {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue SHAKE, FLASH, FOG;
    /** Redshift: how far the world bends for a runner at speed (client/effects/RedshiftView). At zero only the colour stays. */
    public static final ModConfigSpec.DoubleValue SPEED_VIEW;
    public static final ModConfigSpec.BooleanValue REDUCE_FLASHING, SEVERED_LIMBS;
    /** Pyrokinesis controls: empty-handed left clicks throw fire, and Movement (Left Alt) with left, right or back dodges. */
    public static final ModConfigSpec.BooleanValue STYLE_STRIKES, STYLE_DODGES;
    /** Combos: the gold glow on foes you and a partner could combo, and the camera that pulls back to frame the move. */
    public static final ModConfigSpec.BooleanValue COMBO_GLOW, COMBO_CAMERA;
    /**
     * Vibe's beat: a wider moment to strike (the server allows it), a larger ring, a tick to hear as it lands, and whether a
     * jump on the ring round your own running feet opens a door.
     */
    public static final ModConfigSpec.BooleanValue BEAT_WIDER, BEAT_LARGER, BEAT_TICK, STRIDE;
    /** Ultimates: the cinematic camera (and letterbox) that frames your own Ultimate. */
    public static final ModConfigSpec.BooleanValue ULTIMATE_CAMERA;
    /** The sky: holes torn in the clouds by flyers, shots at the sky, blasts and storms (client/sky). */
    public static final ModConfigSpec.BooleanValue CLOUD_HOLES;
    /** Key clashes: whether pressing one of our keys that another action shares asks what to do, and the clashes kept. */
    public static final ModConfigSpec.BooleanValue KEY_CLASH_PROMPT;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> KEPT_KEY_CLASHES;
    /**
     * Consent, not comfort: whether Sylar may speak in this player's own voice (Simple Voice Chat) while he wears their
     * face, on a server that allows it ({@code sylar.voiceMimicry}). Off by default; sent to the server on joining and on
     * every change ({@code VoiceConsentPayload}).
     */
    public static final ModConfigSpec.BooleanValue SYLAR_VOICE;
    /**
     * Where the ability keys and the rings under them start (gui/HudRoom), for a pack where another mod draws in the
     * top-left corner. The stamina bar needs no setting: it takes its row in NeoForge's shared status stack.
     */
    public static final ModConfigSpec.IntValue HUD_KEYS_X, HUD_KEYS_Y;

    static {
        var b = new ModConfigSpec.Builder();
        SHAKE = b.comment("Personal camera shake intensity; zero disables shake.").defineInRange("cameraShake", 1D, 0, 1);
        FLASH = b.comment("Personal power flash intensity; zero disables full-screen flashes and white-outs.").defineInRange("screenFlashes", 1D, 0, 1);
        FOG = b.comment("Cold fog intensity. A minimum preserves the storm's combat cue.").defineInRange("coldFog", 1D, .25, 1);
        SPEED_VIEW = b.comment("Redshift: how much your view bends as you gather speed. At zero the world stays straight and only its edges redden.").defineInRange("speedView", .5D, 0, 1);
        REDUCE_FLASHING = b.comment("Photosensitivity: cap full-screen flashes at a soft wash and stop pulsing edges from throbbing. "
                        + "Also enabled automatically by Minecraft's 'Hide Lightning Flashes' accessibility option.")
                .define("reduceFlashing", false);
        SEVERED_LIMBS = b.comment("Show Regeneration's severed limbs growing back from the bone. Off: the limb fades out and back in.")
                .define("showSeveredLimbs", true);
        STYLE_STRIKES = b.comment("Fighting styles (Pyrokinesis, Electrokinesis, Hydrokinesis): left-click with no weapon or tool in",
                        "hand to strike with your power (fire, lightning or water) instead of punching.")
                .define("fightingStyleStrikes", true);
        STYLE_DODGES = b.comment("Fighting styles: hold Movement (Left Alt) and press left, right or back to dodge (a jet of flame, a flash of lightning,",
                        "a slide on water).")
                .define("fightingStyleDodges", true);
        COMBO_GLOW = b.comment("Combos: a gold outline on foes you and a partner could combo together. Off: only the rising",
                        "glint and the key prompt under the crosshair show.")
                .define("comboGlow", true);
        COMBO_CAMERA = b.comment("Combos: the camera pulls back to a still side view of you, your partner and the foe while",
                        "your combo plays. Off: the camera stays where it is.")
                .define("comboCamera", true);
        ULTIMATE_CAMERA = b.comment("Ultimates: the camera flies the shots of your own Ultimate (and of a speedster's awakening),",
                        "with letterbox bars, and your feet stay put while it plays. Off: the camera stays where it is and",
                        "you keep walking.")
                .define("ultimateCamera", true);
        BEAT_WIDER = b.comment("Vibe: give yourself half as long again to strike on the beat.").define("beatWider", false);
        BEAT_LARGER = b.comment("Vibe: draw the ring that closes on a foe larger and bolder.").define("beatLarger", false);
        BEAT_TICK = b.comment("Vibe: a soft tick as the ring lands on whoever's beat you have.").define("beatTick", false);
        STRIDE = b.comment("Vibe: while you sprint, a ring closes round your feet, and a jump as it lands opens a door ahead of you.",
                        "Off: a jump is only a jump.")
                .define("stride", true);
        CLOUD_HOLES = b.comment("The sky: flying fast through clouds, shots aimed at the sky, big blasts and tornadoes tear holes",
                        "in the clouds (vanilla's, or Create: Sky's) that widen, drift and fill back in.",
                        "Off: the clouds stay whole.")
                .define("cloudHoles", true);
        KEY_CLASH_PROMPT = b.comment("Controls: when a Heroes Evolved key you press is also bound to another action (Minecraft's or",
                        "another mod's), ask whether to free the key, pick a new one, or keep both.")
                .define("askAboutKeyClashes", true);
        KEPT_KEY_CLASHES = b.comment("Key clashes you chose to keep, as \"our key|other key|shared key\". Asked again if either moves.")
                .defineListAllowEmpty("keptKeyClashes", List.of(), () -> "", o -> o instanceof String);
        SYLAR_VOICE = b.comment("Let Sylar copy my voice: on a server that allows it, while he wears your face he may speak to",
                        "someone in a few words you really said lately (Simple Voice Chat). Those words are kept in the",
                        "server's memory only, never saved, and played to that one person. Off: he never uses your voice.")
                .define("letSylarCopyMyVoice", false);
        HUD_KEYS_X = b.comment("HUD: how far from the left edge of the screen the ability keys and the rings under them start, in",
                        "GUI pixels. Move them if another mod draws in the top-left corner. Simple Voice Chat's group heads",
                        "and FTB Ultimine's panel already move below them by themselves.")
                .defineInRange("hudKeysX", 8, 0, 4000);
        HUD_KEYS_Y = b.comment("HUD: how far from the top of the screen the ability keys and the rings under them start, in GUI pixels.")
                .defineInRange("hudKeysY", 8, 0, 4000);
        SPEC = b.build();
    }

    private ClientVisualSettings() {
    }
}
