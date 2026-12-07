package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientCompany;
import com.jayptucker.heroesevolved.company.CompanyOps;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/**
 * A Company raid's music (the user's own track, {@code music/company_raid.ogg}): looped on the music channel while the
 * server says a raid is on this player ({@link ClientCompany#op}, which it says to the one raided and to anyone else
 * within the raid's reach of their home), from the radio's warning until the raid ends. It fades in as it starts and
 * away as it ends; vanilla's music stays out while it plays. The file joins end to start without a gap
 * ({@code tools/wav-to-ogg.py --loop}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class RaidMusic {
    /** Ticks to fade in, and to fade away. */
    static final int FADE_IN = 40, FADE_OUT = 60;
    /** A track the engine still hasn't started after this long was stopped from outside (a dimension change): start again. */
    private static final int GRACE = 40;

    private static Track track;

    private RaidMusic() {}

    /** Whether the server says a raid is on. */
    static boolean wanted() { return ClientCompany.op() == CompanyOps.Kind.RAID.ordinal(); }

    /** Whether it is playing and not on its way out (tests, previews). */
    public static boolean playing() { return track != null && !track.leaving; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (track != null) mc.getSoundManager().stop(track);
            track = null;
            return;
        }
        if (track != null && track.age > GRACE && !mc.getSoundManager().isActive(track)) track = null;
        if (wanted()) {
            // Back before it had faded away: it comes up again where it is.
            if (track != null) track.leaving = false;
            else {
                mc.getMusicManager().stopPlaying();
                track = new Track();
                mc.getSoundManager().play(track);
            }
        } else if (track != null) track.leaving = true;
    }

    /** Nothing of vanilla's while it plays. */
    @SubscribeEvent
    public static void select(SelectMusicEvent event) {
        if (track != null) event.setMusic(null);
    }

    private static final class Track extends AbstractTickableSoundInstance {
        int age;
        boolean leaving;
        float fade = 1;

        Track() {
            super(ModSounds.COMPANY_RAID_MUSIC.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.001F;
        }

        @Override public boolean canStartSilent() { return true; }

        @Override public void tick() {
            age++;
            fade = leaving ? fade - 1F / FADE_OUT : Math.min(1, fade + 1F / FADE_IN);
            if (fade <= 0) {
                stop();
                if (track == this) track = null;
                return;
            }
            float in = Math.min(1, age / (float) FADE_IN);
            volume = Math.max(0.001F, in * in * (3 - 2 * in) * fade);
        }
    }
}
