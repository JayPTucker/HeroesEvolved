package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/**
 * Sylar's theme, as the game's own music (it follows the music slider and replaces the vanilla track): while a fighter is
 * in the Collection, the loop for his phase plays (Viewing Hours, Unlocked, the Masterwork; tools/generate-sylar-music.py),
 * a stinger marks each phase change, and when he dies the music ends on his last chord and then silence. Only those in
 * the hall hear it. His second fight, in the frozen city of the way back, plays the same: his phase's loop, the stinger at
 * each change, and the last chord when he is down to one hit.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SylarMusic {
    private static final Music[] LOOPS = {loop("sylar_viewing"), loop("sylar_unlocked"), loop("sylar_masterwork")};
    private static final SoundEvent STINGER = event("sylar_stinger"), LAST_CHORD = event("sylar_last_chord");
    private static int lastPhase;
    private static boolean ended;

    private SylarMusic() {}

    private static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name));
    }

    private static Music loop(String name) { return new Music(Holder.direct(event(name)), 0, 0, true); }

    /** Where his music plays: his hall, and the frozen city while his second fight runs there. */
    private static boolean here(Minecraft mc) {
        return mc.level != null && (mc.level.dimension().equals(SylarGeometry.DIMENSION)
                || mc.level.dimension().equals(com.jayptucker.heroesevolved.time.intro.TimeIntroService.DIMENSION));
    }

    /** The fighting Sylar near the local player, in his hall or the frozen city. */
    private static SylarEntity boss(Minecraft mc) {
        if (!here(mc) || mc.player == null) return null;
        boolean city = !mc.level.dimension().equals(SylarGeometry.DIMENSION);
        return mc.level.getEntitiesOfClass(SylarEntity.class, new AABB(mc.player.blockPosition()).inflate(city ? 128 : 64),
                        s -> s.fighting() && (!city || s.frozenCity()))
                .stream().findFirst().orElse(null);
    }

    /** He is finished: dying in his hall, or down on one knee with one hit left in the city. */
    private static boolean over(SylarEntity sylar) {
        return sylar.is(SylarEntity.DYING) || sylar.frozenCity() && sylar.castPose() == SylarEntity.Pose.KNEEL;
    }

    @SubscribeEvent public static void select(SelectMusicEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!here(mc)) return;
        SylarEntity sylar = boss(mc);
        // The frozen city keeps its own silence until he turns on everyone.
        if (sylar == null && !mc.level.dimension().equals(SylarGeometry.DIMENSION)) return;
        // In his hall the only music is his: silence before he wakes and after his last chord.
        event.setMusic(sylar == null || ended || over(sylar) ? null : LOOPS[Math.clamp(sylar.phase(), 1, 3) - 1]);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        SylarEntity sylar = boss(mc);
        if (sylar == null) {
            if (!here(mc) || !mc.level.dimension().equals(SylarGeometry.DIMENSION)) { lastPhase = 0; ended = false; }
            return;
        }
        int phase = sylar.phase();
        if (lastPhase != 0 && phase > lastPhase) mc.getSoundManager().play(SimpleSoundInstance.forMusic(STINGER));
        lastPhase = phase;
        if (over(sylar) && !ended) {
            ended = true;
            mc.getMusicManager().stopPlaying();
            mc.getSoundManager().play(SimpleSoundInstance.forMusic(LAST_CHORD));
        }
    }
}
