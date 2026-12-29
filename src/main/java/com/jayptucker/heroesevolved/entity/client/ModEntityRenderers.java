package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only registration keeps rendering code out of dedicated servers. */
@EventBusSubscriber(
        modid = HeroesEvolved.MOD_ID,
        value = Dist.CLIENT,
        bus = EventBusSubscriber.Bus.MOD
)
public final class ModEntityRenderers {
    private ModEntityRenderers() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(com.jayptucker.heroesevolved.registry.ModBlocks.ALARM_BEACON_ENTITY.get(),
                com.jayptucker.heroesevolved.client.block.AlarmBeaconRenderer::new);
        event.registerBlockEntityRenderer(com.jayptucker.heroesevolved.registry.ModBlocks.ECLIPSE_CALENDAR_ENTITY.get(),
                com.jayptucker.heroesevolved.client.block.EclipseCalendarRenderer::new);
        event.registerBlockEntityRenderer(com.jayptucker.heroesevolved.registry.ModBlocks.LANDING_CHART_ENTITY.get(),
                com.jayptucker.heroesevolved.client.landfalls.ChartRenderer::new);
        event.registerEntityRenderer(ModEntities.END_BOLT.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.RIFT_WITHER.get(), RiftWitherRenderer::new);
        event.registerEntityRenderer(ModEntities.HERO_STATUE.get(), com.jayptucker.heroesevolved.client.HeroStatueRenderer::new);
        event.registerEntityRenderer(ModEntities.RIFT_SKULL.get(), RiftSkullRenderer::new);
        // Drawn as set-piece geometry by the Wither's aura (WitherArt), which knows its state.
        event.registerEntityRenderer(ModEntities.HUNGER_HEART.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.CLAIRE_SPOOL.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.ENDBORN.get(), EndbornRenderer::new);
        event.registerEntityRenderer(ModEntities.SEALBOUND.get(), EndbornRenderer::new);
        event.registerEntityRenderer(ModEntities.NAVIGATOR.get(), EndbornRenderer::new);
        // The freighter's coils: drawn as set-piece geometry by FreighterArt.
        event.registerEntityRenderer(ModEntities.FREIGHTER_COIL.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.LIGHTHOUSE_MIRROR.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.SIGNAL_LEVER.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        // The seam at the crash site: CrashArt.
        event.registerEntityRenderer(ModEntities.ENDBORN_SEAM.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.SEAL_KNOT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.RIFTWING.get(), RiftwingRenderer::new);
        // Their globs are light and nothing else: RiftwingArt.
        event.registerEntityRenderer(ModEntities.RIFT_GLOB.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        // A meteor's body: drawn as set-piece geometry by MeteorArt, which knows its path and its cracks.
        event.registerEntityRenderer(ModEntities.METEOR.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.SYLAR.get(), SylarRenderer::new);
        // Sylar's clockwork: drawn as set-piece geometry by ChargeArt (its drum, its clock face and its last ring).
        event.registerEntityRenderer(ModEntities.CLOCKWORK_CHARGE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.COMPANY_AGENT.get(), CompanyAgentRenderer::new);
        // A Company drone: drawn as set-piece geometry by CompanyArt (its body, rotors, lamp and searchlight).
        event.registerEntityRenderer(ModEntities.COMPANY_DRONE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.SHAPE_DECOY.get(), ShapeDecoyRenderer::new);
        // Only ever on the server (its road is what is drawn), but a type with no renderer stops the game loading.
        event.registerEntityRenderer(ModEntities.LATE_LIGHT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.STORY_ACTOR.get(), StoryActorRenderer::new);
        event.registerEntityRenderer(ModEntities.CIVILIAN.get(), CivilianRenderer::new);
        event.registerEntityRenderer(ModEntities.POLICE_OFFICER.get(), PoliceOfficerRenderer::new);
        event.registerEntityRenderer(ModEntities.MERIDIAN_GUARD.get(), MeridianGuardRenderer::new);
        event.registerEntityRenderer(ModEntities.DIRECTOR.get(), DirectorRenderer::new);
        // Drawn by client/effects/setpiece/NoonArt.
        event.registerEntityRenderer(ModEntities.NOON_MIRROR.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.GUYNORMAN.get(), GuyRenderer::new);
        // Drawn with him, or by client/effects/setpiece/GuyArt.
        event.registerEntityRenderer(ModEntities.GUYNORMAN_PIECE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.LIGHTHOUSE_KEEPER.get(), KeeperRenderer::new);
        event.registerEntityRenderer(ModEntities.SIGNAL_BLOW.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.SIGNALMAN.get(), SignalmanRenderer::new);
        event.registerEntityRenderer(ModEntities.COMPANION.get(), CompanionRenderer::new);
        event.registerEntityRenderer(ModEntities.EMP_GRENADE.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.SHANTI_STRAIN.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(
                ModEntities.CARRY_ANCHOR.get(),
                CarryAnchorRenderer::new
        );
        event.registerEntityRenderer(ModEntities.HEFT.get(), HeftRenderer::new);
        event.registerEntityRenderer(
                ModEntities.TEMPORAL_GHOST_BLOCK.get(),
                TemporalGhostBlockRenderer::new
        );
        event.registerEntityRenderer(
                ModEntities.QUAKE_DEBRIS.get(),
                QuakeDebrisRenderer::new
        );
    }
}
