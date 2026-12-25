package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.network.LiePayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** What the admin console shows of Mirage and can do to it: every lie that is out, and every building that isn't there. */
public final class MirageAdmin {
    private MirageAdmin() {}

    public static boolean active(MinecraftServer server) { return Lies.any() || Buildings.any(); }

    public static String status(MinecraftServer server, @Nullable ServerPlayer target) {
        String own = target == null || !MirageService.wields(target) ? "" : target.getName().getString() + ": " + Shimmers.SHIMMERS.home(target) + " of " + (int) Shimmers.SHIMMERS.capacity(target)
                + " shimmers home" + (Shimmers.SHIMMERS.spent(target) ? ", Only Light" : Shimmers.SHIMMERS.surging(target) ? ", in Heatstroke" : "") + ". ";
        return own + Lies.all().size() + " lie(s) told and " + Buildings.lots() + " building(s) hidden. No block is ever changed: a hidden building is only hidden on strangers' screens, for a minute.";
    }

    /** 0: every shimmer home and Heatstroke ready; 1: the heat, then Only Light; 2: touched, and there again. */
    public static String act(@Nullable ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!MirageService.wields(target)) return name + " doesn't have Mirage.";
        if (variant == 2) {
            if (!Shimmers.SHIMMERS.spent(target)) return name + " isn't Only Light.";
            Heatstroke.touched(target, null);
            return name + " is there again.";
        }
        if (variant == 0) {
            if (Shimmers.SHIMMERS.spent(target)) Heatstroke.touched(target, null);
            Shimmers.SHIMMERS.allHome(target); Shimmers.SHIMMERS.glow(target, 1);
            return name + "'s shimmers are home, and Heatstroke is ready (Cry Wolf and Come True together).";
        }
        if (Shimmers.SHIMMERS.surging(target) || Shimmers.SHIMMERS.surge(target, true)) { Shimmers.SHIMMERS.endSurge(target); return name + "'s heat has broken: Only Light until somebody touches them, or it passes."; }
        return name + " is Only Light already.";
    }

    /** Takes every lie back and shows every hidden building again. */
    public static String cancel(MinecraftServer server) {
        int n = 0, b = Buildings.lots();
        for (Lie l : Lies.all()) { l.end(LiePayload.FADED); n++; }
        Buildings.reveal();
        return "Took back " + n + " lie(s) and showed " + b + " hidden building(s).";
    }
}
