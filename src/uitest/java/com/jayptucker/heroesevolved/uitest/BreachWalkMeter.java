package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.BreachWalkClient;
import com.jayptucker.heroesevolved.client.effects.BreachViewClient;
import com.jayptucker.heroesevolved.network.BreachViewPayload;
import com.jayptucker.heroesevolved.vibe.VibeGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Measures a walk through a breach frame by frame, as the player sees it: how far the picture moves from one frame to the next
 * once the two mouths are laid over each other, against how fast the player goes; how far it turns; and whether they lost speed
 * or their run. A photograph can't show a jump; this can. The first-person scenes named "walk-" run it.
 */
final class BreachWalkMeter {
    private record Frame(double time, Vec3 at, float yaw, float pitch, double speed, boolean runs, int walks, boolean ground, List<BreachViewPayload> doors) {}
    private static final List<Frame> FRAMES = new ArrayList<>();
    /** A picture that jumps by more than this, past what the player's own pace explains, shows. */
    private static final double JUMP = .3, TURN = 4;
    private BreachWalkMeter() {}

    static void frame(boolean on) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || mc.player == null || mc.level == null) return;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        var camera = mc.gameRenderer.getMainCamera();
        FRAMES.add(new Frame((double) mc.player.tickCount + partial, camera.getPosition(), camera.getYRot(), camera.getXRot(),
                mc.player.position().subtract(mc.player.xo, mc.player.yo, mc.player.zo).length(), mc.player.isSprinting(), BreachWalkClient.walks(), mc.player.onGround(), BreachViewClient.views()));
    }

    /** The end of a scene: what its crossing was like, and FAIL if it showed. */
    static void report(String scene) {
        List<Frame> f = List.copyOf(FRAMES);
        FRAMES.clear();
        int over = -1;
        for (int i = 1; i < f.size(); i++) if (f.get(i).walks != f.get(i - 1).walks) { over = i; break; }
        if (over < 0) { PreviewQuiet.report("BREACH_WALK FAIL " + scene + ": never went through"); return; }
        Frame before = f.get(over - 1), after = f.get(over);
        BreachViewPayload door = null;
        double nearest = 1e9;
        for (var known : List.of(before.doors, after.doors)) for (BreachViewPayload d : known) { double off = map(d, before.at).distanceTo(after.at); if (off < nearest) { nearest = off; door = d; } }
        if (door == null) { PreviewQuiet.report("BREACH_WALK FAIL " + scene + ": no door known"); return; }
        // They run into a wall just past the door on purpose here: only the picture counts.
        boolean wall = scene.contains("wall");
        double worst = 0, turn = 0, slowest = 9, usual = 0, longest = 0;
        boolean ran = before.runs;
        String kept = "kept";
        StringBuilder steps = new StringBuilder(), where = new StringBuilder();
        for (int i = Math.max(1, over - 6); i < f.size() && f.get(i).time < after.time + 14; i++) {
            Frame a = f.get(i - 1), b = f.get(i);
            double dt = b.time - a.time, step = Math.min(b.at.distanceTo(a.at), Math.min(b.at.distanceTo(map(door, a.at)), map(door, b.at).distanceTo(a.at)));
            float swing = Math.min(swing(a, b, door, 0), Math.min(swing(a, b, door, 1), swing(b, a, door, 1)));
            // What the pace explains: the faster of the two ticks' moves, for as long as the frame took.
            double jump = step - Math.max(.05, Math.max(a.speed, b.speed)) * Math.max(dt, 0);
            if (i > over && b.speed < usual * .75) where.append(String.format(" [pace %.2f y%+.2f %s at %+.1f]", b.speed, b.at.y - after.at.y, b.ground ? "ground" : "air", b.time - after.time));
            if (jump > JUMP) where.append(String.format(" [%.2f at %+.1f]", jump, b.time - after.time));
            worst = Math.max(worst, jump); turn = Math.max(turn, swing); longest = Math.max(longest, dt);
            if (i < over) usual = Math.max(usual, b.speed); else slowest = Math.min(slowest, b.speed);
            if (ran && !b.runs && kept.equals("kept")) kept = String.format("LOST %.1f ticks after, pace %.2f, %s", b.time - after.time, b.speed, b.ground ? "on the ground" : "in the air");
            if (i >= over - 2 && i < over + 12) steps.append(String.format(" %.2f/%.2f%s", step, dt, i == over ? "*" : ""));
        }
        PreviewQuiet.report(String.format("BREACH_WALK %s %s: picture jumps %.2f blocks at most, turns %.1f degrees; pace %.2f before, %.2f at the slowest after; run %s; longest frame %.2f ticks; jumps%s; steps%s",
                worst > JUMP || turn > TURN || !wall && slowest < usual * .75 || !wall && ran && !kept.equals("kept") ? "FAIL" : "PASS", scene, worst, turn, usual, slowest, !ran ? "not running" : kept, longest, where, steps));
    }

    private static Vec3 map(BreachViewPayload d, Vec3 at) { return d.farCenter().add(VibeGeometry.rotate(at.subtract(d.center()), d.normal(), d.yaw(), d.farNormal(), d.farYaw())); }
    /** Degrees between where two frames look, the first of them taken through the door {@code through} times. */
    private static float swing(Frame a, Frame b, BreachViewPayload d, int through) {
        Vec3 from = Vec3.directionFromRotation(a.pitch, a.yaw), to = Vec3.directionFromRotation(b.pitch, b.yaw);
        if (through > 0) from = VibeGeometry.rotate(from, d.normal(), d.yaw(), d.farNormal(), d.farYaw());
        return (float) Math.toDegrees(Math.acos(Mth.clamp(from.dot(to), -1, 1)));
    }
}
