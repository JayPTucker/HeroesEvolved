package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.sound.EndingMusic;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * In a run whose sound is recorded ({@link FilmRoll}, {@code -Pwave}), says twice a second where the ending's music should be, where it is and
 * how many times it has begun, by how many bytes of sound there were: {@code MUSIC <bytes> <wanted> <heard> <begun> <song> <scene>}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MusicLog {
    private static int ticks;

    private MusicLog() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!FilmRoll.LIVE || Minecraft.getInstance().level == null || ++ticks % 10 != 0) return;
        System.out.println(String.format(Locale.ROOT, "MUSIC %d %.2f %.2f %d %b %s", FilmRoll.heard(), EndingMusic.wanted(), EndingMusic.heard(), EndingMusic.begun(), EndingMusic.song(), FilmRoll.scene()));
    }
}
