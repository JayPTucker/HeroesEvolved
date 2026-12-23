package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.absorption.AbsorptionService;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * An admin's two ways round "one player has each power". <b>Moving</b> one: what somebody has, there or not, goes to a
 * player who is here, awake or asleep as it was, and the one it came from gets another (at once, or when they come back).
 * And <b>letting more than one have the same</b> ({@link #give}), beside its owner, as the Formula does. Nothing ever moves
 * by itself, and nobody but an admin does either ({@link AdminService}, {@code /heroesevolved power move} and {@code share}).
 *
 * <p>Someone who isn't here keeps their saved file as it is: that the power in it is somebody else's now is written down in
 * {@link PowerOwnershipSavedData#moved}, everything that reads the file asks {@link PowerOwnershipSavedData#gone}, and it
 * leaves them as they join ({@link #login}).</p>
 */
public final class PowerMove {
    private PowerMove() {}

    /** What somebody has. */
    private record Has(ResourceLocation power, boolean awake) {}

    private static @Nullable Has has(MinecraftServer server, UUID id) {
        ServerPlayer p = Bearer.online(server, id);
        if (p == null) p = OfflinePlayers.read(server, id).orElse(null);
        return p == null ? null : PlayerAbilityService.getData(p).assignedPower().map(e -> new Has(e.getKey(), e.getValue().isUnlocked())).orElse(null);
    }

    // ------------------------------------------------------------------
    // Moving one
    // ------------------------------------------------------------------

    /** {@code from}'s power goes to {@code to}. Returns what came of it, or why nothing did, for the console. */
    public static String move(MinecraftServer server, UUID from, @Nullable UUID to) {
        String no = refusal(server, from, to);
        if (no != null) return no;
        Has has = has(server, from);
        ResourceLocation power = has.power();
        ServerPlayer donor = Bearer.online(server, from), heir = Bearer.online(server, to);
        String who = name(server, from), whom = name(server, to), what = label(power);
        NewWorldData world = NewWorldData.get(server);
        PowerOwnershipSavedData owners = PowerOwnershipSavedData.get(server);
        boolean there = world.crossed(to) != null, shards = NewPowers.WORLDWALKING.equals(power) && from.equals(world.bearer()), lost = to.equals(world.bearer()) && !shards;
        Has before = has(server, to);

        // Out of the one who had it.
        AbsorptionService.movedOn(server, from);
        if (donor != null) PlayerAbilityService.removeAssignedAbility(donor);
        else {
            owners.unshare(power, from);
            owners.moved(from, power);
        }
        if (owners.owner(power).filter(from::equals).isPresent()) owners.release(power);
        Sleepers.moved(server, from, who, power, to, whom);

        // Into the other, as it was. (Whoever else shares it keeps it.)
        if (lost) Bearer.letGo(server, to);
        if (there) Sleepers.settle(heir);
        if (shards) Bearer.hand(server, from, heir);
        if (has.awake()) PlayerAbilityService.giveShared(heir, power, true);
        else if (there && (shards || NewPowers.drawn(power))) {
            PlayerAbilityService.removeAssignedAbility(heir);
            // (With the shards it lies down in them by itself, as it did in whoever had them.)
            if (!shards) Sleepers.lay(heir, power);
            PlayerAbilityService.settleClaims(heir);
        } else PlayerAbilityService.giveShared(heir, power, false);
        if (before != null && !before.power().equals(power)) letGo(owners, before.power(), to);
        say(heir, Component.translatable("message.heroesevolved.moved.to_you", title(power), who));

        // And something else for whoever had it: now, or when they are back.
        if (donor != null) another(donor, power);
        return what + " went from " + who + " to " + whom + (has.awake() ? ", awake." : ", asleep.")
                + (shards ? " The shards of the blade went with it." : "")
                + (before == null || before.power().equals(power) ? "" : " " + whom + " no longer has " + label(before.power()) + ".")
                + (lost ? " They carried the shards of the blade: nobody does now, so set Worldwalking for somebody." : "")
                + " " + who + (donor != null ? " has been given another." : " gets another when they come back.")
                + (donor == null && Reborn.on(server) && Reborn.waitsFor(server, from) ? " Chapter One still waits for " + who + ": if they aren't coming back, take them off its list (Story page)." : "");
    }

    /** Why {@code from}'s power can't go to {@code to}, or null: it can. */
    public static @Nullable String refusal(MinecraftServer server, UUID from, @Nullable UUID to) {
        if (Bearer.online(server, from) == null && !OfflinePlayers.known(server, from)) return "This server doesn't know that player.";
        String who = name(server, from);
        Has has = has(server, from);
        if (has == null) return from.equals(NewWorldData.get(server).bearer())
                ? who + " carries the shards of the blade, and nothing sleeps in them yet: set Worldwalking for somebody else instead (New world, Powers, Who gets which)."
                : who + " has no power to move.";
        ServerPlayer heir = to == null ? null : Bearer.online(server, to);
        if (heir == null) return to == null ? "Pick who gets it." : name(server, to) + " isn't here: whoever gets a power has to be online.";
        if (from.equals(to)) return "Pick somebody else to get it.";
        String whom = name(server, to), what = label(has.power());
        if (PlayerAbilityService.getData(heir).hasAbility(has.power())) return whom + " has " + what + " too. Remove it from " + who + " if only one of them should.";
        if (NewWorld.barred(heir, has.power())) return whom + " has crossed into the new world, and no old power goes there. (New world, Powers, Old powers can let them have one.)";
        if (NewPowers.is(has.power()) && NewWorldData.get(server).crossed(from) != null && NewWorldData.get(server).crossed(to) == null)
            return whom + " hasn't crossed into the new world, and the crossing takes whatever power they have. Set " + what + " for them instead (New world, Powers, Who gets which).";
        return null;
    }

    /** {@code power} isn't {@code id}'s any more: free, or whoever's shares it. */
    private static void letGo(PowerOwnershipSavedData owners, ResourceLocation power, UUID id) {
        owners.unshare(power, id);
        if (owners.owner(power).filter(id::equals).isPresent()) owners.release(power);
    }

    /** At login, before anything else asks what power they have: one that went to somebody else while they were away is gone, and they get another. */
    public static void login(ServerPlayer p) {
        PowerOwnershipSavedData owners = PowerOwnershipSavedData.get(p.getServer());
        ResourceLocation power = owners.takeMoved(p.getUUID()).orElse(null);
        if (power == null || !PlayerAbilityService.getData(p).hasAbility(power)) return;
        PlayerAbilityService.removeAssignedAbility(p);
        letGo(owners, power, p.getUUID());
        another(p, power);
    }

    /**
     * {@code p}'s power went to somebody else. In the new world they draw one like anyone, once they are on their feet
     * ({@link Sleepers#moved}); in the old one a random power nobody has lies down in them.
     */
    private static void another(ServerPlayer p, ResourceLocation gone) {
        if (NewWorldData.get(p.getServer()).crossed(p.getUUID()) != null) {
            say(p, Component.translatable("message.heroesevolved.moved.new_world", title(gone)));
            return;
        }
        List<ResourceLocation> free = new ArrayList<>(AbilityRegistry.ABILITIES.keySet().stream().filter(ModAbilities::rollable)
                .filter(power -> !power.equals(gone) && PlayerAbilityService.availableTo(p, power)).sorted(Comparator.comparing(ResourceLocation::toString)).toList());
        boolean given = !free.isEmpty() && PlayerAbilityService.assignDormantAbility(p, free.get(p.getRandom().nextInt(free.size())));
        say(p, Component.translatable(given ? "message.heroesevolved.moved.old_world" : "message.heroesevolved.moved.none", title(gone)));
    }

    // ------------------------------------------------------------------
    // More than one with the same
    // ------------------------------------------------------------------

    /**
     * An admin gives {@code power} to {@code p} in place of what they had. If somebody else has it, only with {@code both}:
     * then each of them does. Returns what came of it, for the console.
     */
    public static String give(ServerPlayer p, ResourceLocation power, boolean awake, boolean both) {
        MinecraftServer server = p.getServer();
        String name = p.getGameProfile().getName(), what = label(power), state = awake ? "awake" : "dormant";
        if (NewWorld.barred(p, power)) return name + " has crossed into the new world, and no old power goes there. (New world, Powers, Old powers can let them have one.)";
        if (PlayerAbilityService.getData(p).ability(power).filter(a -> a.isUnlocked() == awake).isPresent()) return name + " already has that power " + state + ".";
        List<String> others = names(server, power, p.getUUID());
        if (!both) {
            String holder = PlayerAbilityService.adminFree(p, power);
            if (holder != null) return "One player has each power, and " + holder + " has " + what + ". Let both have it (/heroesevolved power share), move it to " + name + " (power move), or remove it from " + holder + " first.";
        }
        boolean done = both ? PlayerAbilityService.giveShared(p, power, awake) : awake ? PlayerAbilityService.replaceWithAbility(p, power) : PlayerAbilityService.replaceWithDormantAbility(p, power);
        if (!done) return "Could not give " + name + " " + what + ".";
        return "Gave " + name + " " + what + " (" + state + ")." + (others.isEmpty() ? "" : " " + Reborn.names(others) + (others.size() == 1 ? " has it too." : " have it too."));
    }

    /** Everyone who has {@code power} now, there or not: its owner, then whoever shares it. */
    public static List<UUID> holders(MinecraftServer server, ResourceLocation power) {
        PowerOwnershipSavedData owners = PowerOwnershipSavedData.get(server);
        Set<UUID> all = new LinkedHashSet<>();
        owners.owner(power).ifPresent(all::add);
        all.addAll(owners.sharers(power));
        // (A claim outlives a power removed by hand, and a power moved outlives its claim in a file: what they have is asked.)
        all.removeIf(id -> { Has has = has(server, id); return has == null || !has.power().equals(power); });
        return List.copyOf(all);
    }

    /** {@link #holders} by name, without {@code but}; whoever isn't here says so. */
    public static List<String> names(MinecraftServer server, ResourceLocation power, @Nullable UUID but) {
        return holders(server, power).stream().filter(id -> !id.equals(but)).map(id -> name(server, id) + (Bearer.online(server, id) == null ? " (offline)" : "")).toList();
    }

    // ------------------------------------------------------------------

    static String label(ResourceLocation power) { return title(power).getString(); }
    private static MutableComponent title(ResourceLocation power) { return Component.translatable("ability." + power.getNamespace() + "." + power.getPath()); }

    static String name(MinecraftServer server, UUID id) {
        ServerPlayer p = Bearer.online(server, id);
        return p != null ? p.getGameProfile().getName() : OfflinePlayers.name(server, id);
    }

    private static void say(ServerPlayer p, MutableComponent line) { p.sendSystemMessage(line.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)); }
}
