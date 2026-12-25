package com.jayptucker.heroesevolved;

import com.mojang.logging.LogUtils;

import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.particles.ModParticles;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;

@Mod(HeroesEvolved.MOD_ID)
public final class HeroesEvolved {
    public static final String MOD_ID = "heroesevolved";
    public static final Logger LOGGER = LogUtils.getLogger();

    public HeroesEvolved(IEventBus modEventBus, ModContainer modContainer) {

        modContainer.registerConfig(ModConfig.Type.COMMON, HeroesEvolvedConfig.COMMON_SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, com.jayptucker.heroesevolved.config.ClientVisualSettings.SPEC);
        // The Discord link's bot token lives in its own COMMON file: never a SERVER config, which goes to every player.
        modContainer.registerConfig(ModConfig.Type.COMMON, com.jayptucker.heroesevolved.discord.DiscordSettings.SPEC,
                com.jayptucker.heroesevolved.discord.DiscordSettings.FILE);
        // The new world's terrain and what its generation leaves out (2.0): its own COMMON file, read by the server alone.
        modContainer.registerConfig(ModConfig.Type.COMMON, com.jayptucker.heroesevolved.newworld.NewWorldSettings.SPEC,
                com.jayptucker.heroesevolved.newworld.NewWorldSettings.FILE);
        AbilityRegistry.register(modEventBus);
        ModAbilities.register(modEventBus);
        com.jayptucker.heroesevolved.assembly.AssemblyBlocks.register(modEventBus);
        ModDataAttachments.register(modEventBus);
        ModSounds.register(modEventBus);
        ModParticles.register(modEventBus);
        ModEntities.register(modEventBus);
        com.jayptucker.heroesevolved.structure.RuinsWorldgen.register(modEventBus);
        com.jayptucker.heroesevolved.town.TownStructure.register(modEventBus);
        com.jayptucker.heroesevolved.outpost.OutpostStructure.register(modEventBus);
        com.jayptucker.heroesevolved.foretold.IsaacLoot.register(modEventBus);
        com.jayptucker.heroesevolved.story.bunker.ClaireLoot.register(modEventBus);
        com.jayptucker.heroesevolved.flare.SunStruck.register(modEventBus);
        com.jayptucker.heroesevolved.registry.ModItems.register(modEventBus);
        com.jayptucker.heroesevolved.time.PlayerTimeSlow.register(modEventBus);
        modEventBus.addListener(com.jayptucker.heroesevolved.time.TaczAmmoRecovery::setup);
        com.jayptucker.heroesevolved.weapons.PowerWeapons.init();
        // Sable Ragdolls (optional): ragdolls slow and stop with time fields.
        com.jayptucker.heroesevolved.compat.ragdoll.RagdollTime.init();

        LOGGER.info("Heroes Evolved initialized.");
    }
}
