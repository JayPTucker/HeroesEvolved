package com.jayptucker.heroesevolved.progression;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.Map;

/**
 * The Evolved trial: the last step from Level 19 to 20. Each power has its own feat, counted from the
 * moment the power awakens; once the player has the Mastery for Level 20 and the feat is done, the power
 * Evolves. Most powers ask for enemies defeated with the power; a few ask for what only they can do.
 */
public final class EvolutionTrials {
    public record Trial(String description, int goal) {}

    /** The generic feat: enemies defeated within three seconds of using your power. */
    public static final Trial DEFEATS = new Trial("Defeat 60 enemies with your power", 60);
    private static final Map<String, Trial> TRIALS = Map.ofEntries(
            Map.entry("regeneration", new Trial("Get back up 5 times after being put down", 5)),
            Map.entry("radiation", new Trial("Hold it in: cancel your own Nuclear Detonation 3 times at Critical Core", 3)),
            Map.entry("time_manipulation", new Trial("Undo your own death with Rewrite the Moment", 1)),
            Map.entry("electrokinesis", new Trial("Unleash 25 Overcharged powers", 25)),
            Map.entry("superspeed", new Trial("Run 20 km (20,000 blocks) with Accelerate", 20000)),
            Map.entry("sonic_resonance", new Trial("Catch 40 enemies in the burst of a Resonant Note", 40)),
            Map.entry("phasing", new Trial("Move 2,000 blocks of earth", 2000)),
            Map.entry("quake", new Trial("Push through it: land 40 quake hits while at 80 Strain or more", 40)),
            Map.entry("vibe", new Trial("Catch 40 hostile projectiles in a Breach Guard", 40)),
            Map.entry("shapeshifting", new Trial("Spend 30 minutes in disguise among your shape's own kind", 1800)),
            Map.entry("hydrokinesis", new Trial("Hit 60 enemies with your water on its way home", 60)),
            Map.entry("power_amplification", new Trial("Supercharge allies 60 times", 60)),
            Map.entry("matter_assembly", new Trial("Strike enemies 40 times with assembled Shards", 40)),
            Map.entry("power_absorption", new Trial("Draw 15 powers out of people and creatures", 15)),
            Map.entry("aurora", new Trial("Turn 40 hostile projectiles aside with your field", 40)),
            Map.entry("sunborn", new Trial("Hit 40 enemies with light bent by a prism, a seam or a glance off something", 40)),
            Map.entry("worldwalking", new Trial("Send 40 things through your seams: shots, foes, friends or yourself", 40)),
            Map.entry("redshift", new Trial("Beat 40 foes, shots and falls with your late light", 40)),
            Map.entry("heavyweight", new Trial("Catch 40 things with Got It: a blow, a shot, a body or a boulder", 40)),
            Map.entry("shade", new Trial("Touch 40 foes who never saw you", 40)),
            Map.entry("overgrowth", new Trial("Pick 40 of your plants once they are in blossom", 40)),
            Map.entry("entropy", new Trial("Break 60 things you have made old: what foes hold, wear or stand on", 60)),
            Map.entry("duplication", new Trial("Hit 60 foes with two or more of yourselves at once", 60)),
            Map.entry("mirage", new Trial("Have 40 lies come true that were believed all the way", 40))
    );

    private EvolutionTrials() {}

    public static Trial trial(String power) {
        return TRIALS.getOrDefault(power, DEFEATS);
    }

    /** True if this power's trial counts something other than defeats. */
    public static boolean special(String power) { return TRIALS.containsKey(power); }

    public static int progress(ServerPlayer player, String power) {
        return player.getData(ModDataAttachments.POWER_JOURNEY).trial(power);
    }

    /** One step on the player's own power's trial, if {@code power} is theirs. */
    public static void advance(ServerPlayer player, ResourceLocation power) { advance(player, power, 1); }

    /** {@code amount} steps on the player's own power's trial, if {@code power} is theirs. */
    public static void advance(ServerPlayer player, ResourceLocation power, int amount) {
        var assigned = PlayerAbilityService.getData(player).assignedPower();
        if (assigned.isEmpty() || !assigned.get().getKey().equals(power) || !assigned.get().getValue().isUnlocked()) return;
        String path = power.getPath();
        var journey = player.getData(ModDataAttachments.POWER_JOURNEY);
        if (journey.isEvolved(path)) return;
        Trial trial = trial(path);
        int before = journey.trial(path);
        if (before >= trial.goal()) return;
        player.setData(ModDataAttachments.POWER_JOURNEY, journey.advance(path, Math.min(amount, trial.goal() - before)));
        if (before + amount >= trial.goal())
            player.displayClientMessage(Component.literal("Evolved trial complete: " + trial.description() + ".")
                    .withStyle(ChatFormatting.LIGHT_PURPLE), false);
        check(player);
    }

    /** A defeat counts toward the generic trial. */
    public static void defeated(ServerPlayer player) {
        PlayerAbilityService.getData(player).assignedPower()
                .filter(e -> !special(e.getKey().getPath()))
                .ifPresent(e -> advance(player, e.getKey()));
    }

    /** Evolves the power once both the Mastery for Level 20 and the trial are in hand. */
    public static void check(ServerPlayer player) {
        var assigned = PlayerAbilityService.getData(player).assignedPower();
        if (assigned.isEmpty() || !assigned.get().getValue().isUnlocked()) return;
        String path = assigned.get().getKey().getPath();
        var journey = player.getData(ModDataAttachments.POWER_JOURNEY);
        if (journey.isEvolved(path) || journey.trial(path) < trial(path).goal()
                || PlayerProgressionService.getData(player).mastery() < PowerLevels.masteryFor(PowerLevels.EVOLVED)) return;
        player.setData(ModDataAttachments.POWER_JOURNEY, journey.evolve(path));
        com.jayptucker.heroesevolved.skills.SkillTreeService.build(player, assigned.get().getKey());
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 30));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("EVOLVED").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Level 20: your power has become something new")
                .withStyle(ChatFormatting.GOLD)));
        player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 0.8F);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.2F);
        com.jayptucker.heroesevolved.skills.SkillTreeService.sync(player);
    }
}
