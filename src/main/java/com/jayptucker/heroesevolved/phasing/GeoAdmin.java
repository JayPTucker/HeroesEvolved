package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The console's Geokinesis row: whose holes are open, and what an admin can hand somebody to try it with. */
public final class GeoAdmin {
    public static final String[] STARTS = {"Selected: open every hole they're allowed", "Selected: Planted now", "Selected: Broken Ground now"};

    private GeoAdmin() {}

    public static boolean active() { return !Pits.all().isEmpty(); }
    public static String status() {
        List<Pits.Pit> all = Pits.all();
        long inside = all.stream().mapToLong(k -> k.inside().size()).sum();
        return all.isEmpty() ? "No holes open." : all.size() + (all.size() == 1 ? " hole open" : " holes open") + (inside == 0 ? "." : ", " + inside + " in them.");
    }

    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.PHASING_ID)) return name + " hasn't got Geokinesis: give it to them first.";
        switch (variant) {
            case 0 -> {
                int most = GeoGeometry.allowed(GeoMoves.level(target)), was = Pits.count(target);
                for (int i = 0; i < most; i++) {
                    double a = i * Math.PI * 2 / most;
                    BlockPos top = Pits.top(target.serverLevel(), BlockPos.containing(target.position().add(Math.sin(a) * 6, -1, Math.cos(a) * 6)), 3, true);
                    if (top != null && Pits.count(target) < most) Pits.open(target, new ArrayList<>(List.of(top, top.east(), top.south(), top.east().south())), 2, 10);
                }
                int now = Pits.count(target);
                return now == was ? "No earth round " + name + " to open, or they already have all " + most + "." : name + " has " + now + " of " + most + " holes open. Rock Strike and Earth Stamp at once is Broken Ground when it's all of them.";
            }
            case 1 -> { DensityService.fillRoot(target); return name + " is Planted, until they move."; }
            default -> { return Plates.PLATES.surge(target, true) ? "The ground's broken round " + name + "." : name + " already has it broken, or their feet are still in it."; }
        }
    }

    /** Every hole put back as it was. Nobody is hurt, and whoever was in one is stood beside it. */
    public static String reset() {
        int n = Pits.all().size();
        Pits.clear();
        return "Put " + n + (n == 1 ? " hole" : " holes") + " back. Nobody was hurt.";
    }
}
