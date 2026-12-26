package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.network.TurningPayload;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.turning.NoonFight;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What this client knows of the turned masts and of Noonday's dome (network/TurningPayload), for {@code NoonArt} and the sky. */
public final class TurningClient {
    private static List<BlockPos> masts = List.of();
    private static BlockPos meet = BlockPos.ZERO;
    private static int stage;
    private static OutpostStructure.@Nullable Site site;
    /** The world's tick this stage began. */
    private static long began;
    private static float field, light, shownField, shownLight;
    /** Ticks since the dome came down (it fades), or -1. */
    private static long fell = -1;
    private static boolean open;

    private TurningClient() {}

    public static void set(TurningPayload p) {
        var level = Minecraft.getInstance().level;
        long now = level == null ? 0 : level.getGameTime();
        masts = p.masts();
        meet = p.meet();
        if (p.stage() == TurningPayload.QUIET) {
            if (stage != TurningPayload.QUIET && !open) fell = now;
            stage = TurningPayload.QUIET;
            return;
        }
        if (stage != p.stage() || Math.abs(now - began - p.age()) > 8) began = now - p.age();
        if (stage == TurningPayload.QUIET) { shownField = p.field(); shownLight = p.light(); }
        stage = p.stage();
        site = new OutpostStructure.Site(p.origin(), Rotation.values()[Math.clamp(p.turn(), 0, 3)]);
        field = p.field();
        light = p.light();
        open = p.open();
        fell = -1;
    }
    /** Forgets it (leaving a world). */
    public static void clear() { masts = List.of(); meet = BlockPos.ZERO; stage = 0; site = null; open = false; fell = -1; field = light = shownField = shownLight = 0; }

    public static List<BlockPos> masts() { return masts; }
    /** Where their lights come down, or null while each of them only stands over its mast. */
    public static @Nullable Vec3 meet() { return meet.equals(BlockPos.ZERO) ? null : Vec3.atCenterOf(meet); }
    public static OutpostStructure.@Nullable Site site() { return site; }
    /** What is happening there, or null. */
    public static NoonFight.@Nullable Stage stage() { return stage == TurningPayload.QUIET ? null : NoonFight.Stage.values()[Math.clamp(stage - 1, 0, NoonFight.Stage.values().length - 1)]; }
    public static float age(float partial) { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime() - began + partial; }

    /** Whether he is fighting under the open sky, with nothing over the yard. */
    public static boolean open() { return open && stage != TurningPayload.QUIET; }

    /** How far up the dome is, 0 to 1. */
    public static float dome(float partial) {
        var level = Minecraft.getInstance().level;
        if (level == null || site == null) return 0;
        if (stage == TurningPayload.QUIET) return fell < 0 ? 0 : Mth.clamp(1 - (level.getGameTime() - fell + partial) / 50F, 0, 1);
        if (open) return 0;
        if (stage() == NoonFight.Stage.RISING) return Mth.clamp(age(partial) / (NoonGeometry.RISE * .6F), 0, 1);
        if (stage() == NoonFight.Stage.FINISH) return Mth.clamp(1 - (age(partial) - NoonGeometry.THROWN - 40) / 60F, 0, 1);
        return 1;
    }
    /** How far the flare has been thrown back, 0 to 1: the wave runs out of the sky and the scar on the sun closes ({@code render/FlareSkyRenderer}). */
    public static float thrown(float partial) {
        return stage() == NoonFight.Stage.FINISH ? Mth.clamp((age(partial) - 40) / (NoonGeometry.THROWN - 40F), 0, 1) : 0;
    }
    /** The field and the light, eased. Called once a frame. */
    public static float[] fills() {
        shownField = Mth.lerp(.06F, shownField, field);
        shownLight = Mth.lerp(.06F, shownLight, light);
        return new float[] {shownField, shownLight};
    }
}
