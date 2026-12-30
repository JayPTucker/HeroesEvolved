package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.AdminStatePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** The admin console's Empathic Mimicry row: who they're being, what they've just seen, everybody at once, and only themselves again; and whoever they've met (Players). */
public final class MimicAdmin {
    public static final String[] STARTS = {"Selected: Everyone I've Met (their overcharge)", "Selected: threads to everyone near", "Selected: meet every power there is", "Selected: only themselves again"};
    private MimicAdmin() {}

    /** What a mimic's up to, in words. */
    static String doing(ServerPlayer p) {
        ResourceLocation being = MimicryService.channel(p);
        Glimpse bright = Glimpses.bright(p);
        StringBuilder out = new StringBuilder(MetEveryone.quiet(p) ? "quiet: nothing to copy" : being == null ? "themselves" : "being " + MimicryService.name(being).getString());
        if (MetEveryone.MET.surging(p)) out.append(", with everyone they've met");
        out.append(", carrying ").append(MimicryService.memory(p).kept().size()).append(" of ").append(Met.everybody(p).size()).append(" met");
        if (bright != null) out.append(", has just seen ").append(bright.name().getString());
        int threads = Threads.of(p).size();
        if (threads > 0) out.append(", ").append(threads).append(threads == 1 ? " thread" : " threads");
        MimicTravel.Way feet = MimicTravel.feet(p);
        if (feet != null) out.append(", ").append(feet.name().toLowerCase(java.util.Locale.ROOT)).append(" like what they watched");
        return out.toString();
    }
    private static List<ServerPlayer> all() {
        var server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? List.of() : server.getPlayerList().getPlayers().stream().filter(MimicryService::isMimic).toList();
    }
    private static boolean busy(ServerPlayer p) { return MetEveryone.MET.surging(p) || MimicryService.channel(p) != null || !Threads.of(p).isEmpty() || MimicTravel.feet(p) != null; }
    public static boolean active() { return all().stream().anyMatch(MimicAdmin::busy); }
    public static String status() {
        List<ServerPlayer> all = all();
        return all.isEmpty() ? "Nobody online is a mimic." : all.stream().map(p -> p.getGameProfile().getName() + ": " + doing(p)).collect(Collectors.joining("; ")) + ".";
    }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.MIMICRY_ID)) return name + " hasn't got Empathic Mimicry: give it to them first.";
        return switch (variant) {
            case 0 -> MetEveryone.MET.surge(target, true) ? name + " is everyone they've ever met, for 8 seconds. After that it'll start to cost." : name + " is already, or is still quiet.";
            case 1 -> {
                int tied = 0;
                for (LivingEntity near : com.jayptucker.heroesevolved.newpower.Casts.friends(target, target.position(), 24, false)) if (tied < Threads.MOST) { Threads.tie(target, near); tied++; }
                yield tied == 0 ? "None of " + name + "'s friends are within 24 blocks." : name + " is tied to " + tied + (tied == 1 ? " friend." : " friends.");
            }
            case 2 -> {
                List<ResourceLocation> every = AbilityRegistry.ABILITIES.keySet().stream().filter(id -> !id.equals(ModAbilities.MIMICRY_ID)).toList();
                Met.add(target, every);
                Met.again(target);
                yield name + " has met " + every.size() + " powers, and can be one of them again today.";
            }
            default -> { still(target); yield name + " is only themselves, and rested."; }
        };
    }
    /** Whatever they were doing is over, and whoever they were being they aren't. */
    private static void still(ServerPlayer p) { MimicEvents.stopAll(p); MimicryService.beYourself(p); MimicryService.sync(p); }
    public static String reset() {
        List<ServerPlayer> busy = all().stream().filter(MimicAdmin::busy).toList();
        busy.forEach(MimicAdmin::still);
        return busy.isEmpty() ? "Nobody was being anybody else." : busy.size() + (busy.size() == 1 ? " mimic is" : " mimics are") + " only themselves again.";
    }

    // ------------------------------------------------------------------ whoever they've met (the Players page)

    public static String memory(ServerPlayer target, boolean meet, ResourceLocation power) {
        String name = target.getGameProfile().getName();
        if (!MimicryService.isMimic(target)) return name + " isn't a mimic.";
        if (power == null) {
            if (meet) return start(target, 2);
            Met.forgetEverybody(target);
            target.setData(ModDataAttachments.MIMIC_MEMORY, MimicryService.Memory.empty());
            MimicEvents.stopAll(target);
            MimicryService.sync(target);
            return name + " has never met anybody.";
        }
        if (!AbilityRegistry.ABILITIES.containsKey(power) || power.equals(ModAbilities.MIMICRY_ID)) return "No such power: " + power;
        String what = MimicryService.name(power).getString();
        if (meet) {
            Met.add(target, List.of(power));
            boolean themselves = MimicryService.themselves(target);
            MimicryService.remember(target, power, 1);
            if (themselves) MimicryService.beYourself(target);
            MimicryService.sync(target);
            return name + " has met " + what + ", and carries it.";
        }
        Met.forget(target, power);
        List<MimicryService.Imprint> kept = MimicryService.memory(target).kept();
        for (int i = kept.size() - 1; i >= 0; i--) if (kept.get(i).power().equals(power)) MimicryService.forgetSlot(target, i);
        MimicryService.sync(target);
        return name + " has forgotten " + what + ".";
    }

    public static List<AdminStatePayload.Met> met(ServerPlayer player) {
        if (!MimicryService.isMimic(player)) return List.of();
        List<AdminStatePayload.Met> out = new ArrayList<>();
        for (ResourceLocation power : Met.everybody(player)) out.add(new AdminStatePayload.Met(power.toString(), MimicryService.carries(player, power)));
        return out;
    }
}
