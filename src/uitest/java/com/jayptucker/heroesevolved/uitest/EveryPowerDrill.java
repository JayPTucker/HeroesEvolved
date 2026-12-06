package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.skills.Loadout;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * Fires every base action of every power in turn, as a player pressing each key would: each power is granted through
 * the admin commands at Power Level 20 with unlimited stamina, and each action is pressed at a few still foes and
 * released 25 ticks later. The multiplayer check runs it on a dedicated server, so every packet crosses the network;
 * the modpack check ({@link ClientModsCheck} with {@code heroes.check.everypower}) runs it in a single-player world
 * next to a whole modpack's mods.
 */
final class EveryPowerDrill {
    /** Puts a step on the caller's own clock; the caller catches whatever the step throws. */
    interface Plan {
        void at(int tick, String what, Runnable step);
    }

    /** Hears each action as it fires, with the use's result. */
    interface Fired {
        void fired(ResourceLocation power, AbilitySlot slot, String what, AbilityUseResult result);
    }

    private EveryPowerDrill() {
    }

    /** Schedules the drill from tick {@code t} and returns the tick after its last step. */
    static int schedule(ServerPlayer p, int t, List<Mob> foes, Plan plan, Fired fired, Consumer<String> fail) {
        String name = p.getGameProfile().getName();
        List<ResourceLocation> powers = new ArrayList<>(AbilityRegistry.ABILITIES.keySet());
        powers.sort(Comparator.comparing(ResourceLocation::toString));
        for (ResourceLocation power : powers) {
            Ability ability = AbilityRegistry.ABILITIES.get(power);
            plan.at(t, "grant " + power, () -> {
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
                // Space-Time's awakening is the walkable Odessa scene, remembered on its own flag: without it, granting the
                // power sent the player into the scene, every later power was refused and the dialogue's speaker was left
                // 128 blocks behind.
                p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
                // The command takes the power's path as one word; a namespaced id fails to parse.
                command(p, "heroesevolved power replace " + name + " " + power.getPath());
                command(p, "heroesevolved power level " + name + " 20");
                command(p, "heroesevolved stamina unlimited " + name + " true");
            });
            t += 30;
            List<AbilitySlot> slots = new ArrayList<>(ability.actions().keySet());
            Collections.sort(slots);
            for (AbilitySlot slot : slots) {
                String key = Loadout.base(slot);
                String what = power.getPath() + " " + slot;
                plan.at(t, what, () -> {
                    foes(p, foes);
                    CooldownService.clearAll(p);
                    AbilityUseResult result = AbilityUseService.activateAction(p, key, false);
                    fired.fired(power, slot, what, result);
                    if (result == AbilityUseResult.NO_ASSIGNED_POWER) fail.accept(power + " was never granted, so " + what + " did not run");
                });
                plan.at(t + 25, what + " release", () -> AbilityUseService.releaseAction(p, key));
                t += 45;
            }
            t += 40;
        }
        return t;
    }

    /** Keeps three still zombies a few blocks in front of the player, and turns the player to face them. */
    static void foes(ServerPlayer p, List<Mob> foes) {
        foes.removeIf(foe -> !foe.isAlive() || foe.isRemoved());
        var level = p.serverLevel();
        for (int i = foes.size(); i < 3; i++) {
            Mob foe = EntityType.ZOMBIE.create(level);
            if (foe == null) continue;
            foe.setNoAi(true);
            foe.setPersistenceRequired();
            Vec3 at = p.position().add(-2 + 2 * i, 0, 6);
            foe.moveTo(at.x, at.y, at.z, 180, 0);
            level.addFreshEntity(foe);
            foes.add(foe);
        }
        if (!foes.isEmpty()) p.lookAt(EntityAnchorArgument.Anchor.EYES, foes.get(foes.size() / 2).getEyePosition());
    }

    static void command(ServerPlayer p, String command) {
        var server = p.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }
}
