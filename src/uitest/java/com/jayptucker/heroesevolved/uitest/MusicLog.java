package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.sound.BossMusic;
import com.jayptucker.heroesevolved.client.sound.EndingMusic;
import com.jayptucker.heroesevolved.client.sound.PlungeMusic;
import com.jayptucker.heroesevolved.client.sound.SceneMusic;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * In a run whose sound is recorded ({@link FilmRoll}, {@code -Pwave}), says twice a second where the ending's music (or the piece of a scene that has its own, {@link SceneMusic}) should be, where it is and
 * how many times it has begun, by how many bytes of sound there were: {@code MUSIC <bytes> <wanted> <heard> <begun> <song> <scene>}; and for a boss's
 * ({@link BossMusic}) {@code BOSSMUSIC <bytes> <part> <heard> <begun> <scene>}.
 *
 * <p>In every film and every such run it also says each tick which scene this is, for how many ticks, and where the ending's music should be, by the frame and the
 * bytes of sound: {@code TRACK <frame> <bytes> <wanted> <ticks> <scene>}. By these the sound of one run and the recording itself are laid under the frames of another.</p>
 *
 * <p>It also closes voice chat's speaker. That opens as a player joins whatever its settings say, and with the sound going to a file it is
 * the same file: its silence would be written over all but the last ten seconds.</p>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MusicLog {
    private static int ticks, since;
    private static String scene = "";

    private MusicLog() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (FilmRoll.rolling()) {
            if (!scene.equals(FilmRoll.scene())) { scene = FilmRoll.scene(); since = 0; }
            System.out.println(String.format(Locale.ROOT, "TRACK %d %d %.3f %d %s", FilmRoll.taken(), FilmRoll.heard(), EndingMusic.wanted(), since++, scene));
        }
        if (!FilmRoll.LIVE || Minecraft.getInstance().level == null) return;
        if (!FilmRoll.WAVE.isEmpty()) hush();
        if (++ticks % 10 != 0) return;
        // (A boss's: which part of his fight it is in stands where the others say where they should be. It rings out under the film after it.)
        if (!Double.isNaN(BossMusic.heard())) System.out.println(String.format(Locale.ROOT, "BOSSMUSIC %d %d %.2f %d %s", FilmRoll.heard(), BossMusic.part(), BossMusic.heard(), BossMusic.begun(), FilmRoll.scene()));
        // (What the Dragon says has its own piece, while the one before it rings out.)
        if (Double.isNaN(SceneMusic.heard()) && (!Double.isNaN(PlungeMusic.heard()) || !Double.isNaN(PlungeMusic.wanted()))) {
            System.out.println(String.format(Locale.ROOT, "MUSIC %d %.2f %.2f %d false PLUNGE", FilmRoll.heard(), PlungeMusic.wanted(), PlungeMusic.heard(), PlungeMusic.begun()));
            return;
        }
        boolean scene = !Double.isNaN(SceneMusic.heard());
        System.out.println(String.format(Locale.ROOT, "MUSIC %d %.2f %.2f %d %b %s", FilmRoll.heard(), scene ? SceneMusic.wanted() : EndingMusic.wanted(), scene ? SceneMusic.heard() : EndingMusic.heard(),
                scene ? SceneMusic.begun() : EndingMusic.begun(), EndingMusic.song(), scene ? "SCENE" : FilmRoll.scene()));
    }

    /** (By name: voice chat's own classes aren't there to compile against, only its API.) */
    private static void hush() {
        try {
            Object voice = Class.forName("de.maxhenkel.voicechat.voice.client.ClientManager").getMethod("getClient").invoke(null);
            Object speaker = voice == null ? null : voice.getClass().getMethod("getSoundManager").invoke(voice);
            if (speaker == null || (boolean) speaker.getClass().getMethod("isClosed").invoke(speaker)) return;
            speaker.getClass().getMethod("close").invoke(speaker);
            System.out.println("MUSIC_LOG voice chat's speaker is closed");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Voice chat's speaker can't be closed: the recording would come out silent", e);
        }
    }
}
