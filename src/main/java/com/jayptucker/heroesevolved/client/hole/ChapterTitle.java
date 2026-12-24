package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.GroundLetters;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.endportal.PlungeGeometry;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.endportal.ChapterGeometry.*;

/**
 * VOLUME ONE on the end stone behind them, and CHAPTER FIVE before the Dragon (docs/end-portal.md, "The titles"): the first
 * shot of {@link PlungeFilm}'s last part, on {@code endportal/ChapterGeometry}'s path. The lettering is {@link GroundLetters},
 * as the second volume's is ({@code client/newworld/VolumeTitle}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
final class ChapterTitle {
    private static final ResourceLocation VOLUME = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effect/volume_one.png"),
            CHAPTER = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effect/chapter_five.png");

    private static @Nullable GroundLetters letters;
    private static Vec3 at = Vec3.ZERO, in = new Vec3(0, 0, 1);
    /** To which side it goes past them, and how high the lens keeps over the lettering, and over them. */
    private static double lane, high, low;

    private ChapterTitle() {}

    /** Over the ground {@code count} of them came down on, on the way {@code in}. */
    static void begin(ClientLevel level, Vec3 at, Vec3 in, int count) {
        ChapterTitle.at = at;
        com.jayptucker.heroesevolved.client.Warmup.picture(CHAPTER);
        ChapterTitle.in = in;
        lane = lane(count);
        // Over whatever stands under it (not the towers it goes between), and over the ground they stand on.
        high = at.y + HIGH;
        low = at.y + low(count);
        for (double along = FROM - 6; along <= REST + 2; along++) for (double aside = -6; aside <= 6; aside++) {
            Vec3 p = place(at, in, along, aside, 0);
            double top = GroundLetters.top(level, Mth.floor(p.x), Mth.floor(p.z));
            if (along < -4) high = Math.max(high, Math.min(top + 5, at.y + HIGH + 4));
            if (along > -9 && Math.abs(aside - lane) < 1.6) low = Math.max(low, top + 1.6);
        }
        Vec3 over = place(at, in, LETTERS, 0, 0);
        letters = new GroundLetters(level, VOLUME, over, PlungeGeometry.faces(in), new Vec3(over.x, high, over.z), true);
    }

    static void end() { letters = null; }
    static void tick(ClientLevel level) { if (letters != null) letters.tick(level); }

    static TempestCamera.Shot shot(float t) {
        float down = down(t);
        Vec3 from = place(at, in, along(t), lane * down, 0);
        return new TempestCamera.Shot(new Vec3(from.x, Mth.lerp(down, high, low), from.z), PlungeGeometry.faces(in), pitch(t));
    }

    /** Ticks into it, or -1 with none of it on. */
    private static float t(RenderLevelStageEvent event) {
        float t = letters == null || !PlungeFilm.greeting() ? -1 : PlungeFilm.t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        return t < CUT ? t : -1;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            if (t(event) >= 0) letters.draw(event);
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            float shown = shown(t(event));
            if (shown <= .004F) return;
            // It stays where it hangs as the lens comes on toward it.
            Vec3 rest = place(at, in, REST, lane, 0), way = Vec3.directionFromRotation(LETTERS_UNDER - UP, PlungeGeometry.faces(in)), right = PlungeGeometry.across(in);
            Vec3 middle = new Vec3(rest.x, low, rest.z).add(way.scale(HANGS));
            GroundLetters.hang(event, CHAPTER, middle.subtract(event.getCamera().getPosition()), right.scale(HALF), right.cross(way).scale(HALF * VolumeGeometry.HEIGHT / VolumeGeometry.WIDTH), shown);
        }
    }
}
