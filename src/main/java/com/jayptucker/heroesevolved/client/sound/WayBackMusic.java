package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.intro.IntroScene;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The way back's music, the user's own three tracks (December 21, 2026): {@link Part#INTRO} from the moment everyone
 * lands in the frozen city, {@link Part#FIGHT} fading in under it as Sylar turns on them, and {@link Part#END} from the
 * blow that beats him, through his escape, the theft and Peter's scene, until everyone is home. Each is looped on the
 * music channel (joined end to start by {@code tools/wav-to-ogg.py --loop}) and crosses into the next; losing the hold
 * fades whatever plays, and vanilla's music and his Collection's theme ({@link SylarMusic}) stay out of the city.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class WayBackMusic {
    /** The three tracks, with the ticks each fades in over and away over. */
    public enum Part {
        INTRO(ModSounds.SYLAR_WAYBACK_INTRO, 40, 70), FIGHT(ModSounds.SYLAR_WAYBACK_FIGHT, 50, 30), END(ModSounds.SYLAR_WAYBACK_END, 30, 60);

        private final Supplier<SoundEvent> sound;
        final int in, out;
        Part(Supplier<SoundEvent> sound, int in, int out) { this.sound = sound; this.in = in; this.out = out; }
    }

    /** A track the engine still hasn't started after this long was stopped from outside (a dimension change): start again. */
    private static final int GRACE = 40;
    private static final Map<Part, Track> TRACKS = new EnumMap<>(Part.class);

    private WayBackMusic() {}

    /** The part that should be playing now, or null for none (not in the held moment, or the hold is lost). */
    public static Part wanted() {
        if (!IntroScene.inMoment() || IntroScene.lost()) return null;
        // The fight's comes in under his last line, as the sword comes up (WakeFilm).
        return IntroScene.beatenAt >= 0 ? Part.END : IntroScene.fightAt >= 0 || com.jayptucker.heroesevolved.client.effects.intro.WakeFilm.turning() ? Part.FIGHT : Part.INTRO;
    }

    /** Which part is playing and not on its way out, or null (previews). */
    public static Part playing() {
        for (Track t : TRACKS.values()) if (!t.leaving) return t.part;
        return null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            TRACKS.values().forEach(mc.getSoundManager()::stop);
            TRACKS.clear();
            return;
        }
        if (mc.isPaused()) return;
        for (Track t : List.copyOf(TRACKS.values()))
            if (t.gone || t.age > GRACE && !mc.getSoundManager().isActive(t)) TRACKS.remove(t.part);
        Part wanted = wanted();
        for (Track t : TRACKS.values()) t.leaving = t.part != wanted;
        if (wanted == null || TRACKS.containsKey(wanted)) return;
        mc.getMusicManager().stopPlaying();
        Track next = new Track(wanted);
        TRACKS.put(wanted, next);
        mc.getSoundManager().play(next);
    }

    /** Nothing of vanilla's anywhere in the moment, nor while a track is on its way out. */
    @SubscribeEvent
    public static void select(SelectMusicEvent event) {
        if (!TRACKS.isEmpty() || IntroScene.inMoment()) event.setMusic(null);
    }

    private static final class Track extends AbstractTickableSoundInstance {
        final Part part;
        int age;
        boolean leaving, gone;
        /** 0 silent to 1 full, moved a step a tick either way, so a part called back comes up from where it is. */
        float level;

        Track(Part part) {
            super(part.sound.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.part = part;
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.001F;
        }

        @Override public boolean canStartSilent() { return true; }

        @Override public void tick() {
            age++;
            level = leaving ? level - 1F / part.out : Math.min(1, level + 1F / part.in);
            if (level <= 0) {
                gone = true;
                stop();
                return;
            }
            volume = Math.max(0.001F, level * level * (3 - 2 * level));
        }
    }
}
