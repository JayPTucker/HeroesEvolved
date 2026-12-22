package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.SoarPayload;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Dandelion's key ({@code overgrowth/Runner}): Jump held while they fall. Any player near a planter who is drifting may
 * hold it too, so the key is told for them as well; the server decides who drifts.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class OvergrowthClient {
    private static boolean asked;
    private static int held;

    private OvergrowthClient() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) { asked = false; held = 0; return; }
        if (mc.isPaused()) return;
        boolean jump = mc.screen == null && mc.options.keyJump.isDown() && p.isAlive() && !p.isSpectator();
        held = jump ? held + 1 : 0;
        // A moment's hold, falling: a jump's own way down, or a double tap, is neither.
        boolean falling = held > 6 && !p.onGround() && !p.isInWater() && !p.isFallFlying() && !p.getAbilities().flying && !p.isPassenger() && p.getDeltaMovement().y < -.06 && !SoarClient.active();
        boolean want = falling && (asked || p.fallDistance > 1) && near(p);
        if (want && (!asked || p.tickCount % 4 == 0)) PacketDistributor.sendToServer(new SoarPayload(SoarPayload.DRIFT, 0, 0, true, false));
        else if (asked && !want) PacketDistributor.sendToServer(new SoarPayload(SoarPayload.DRIFT, 0, 0, false, false));
        asked = want;
        // The wind takes a seed clock where its holder leans.
        if (want && drifting(p.getId()) && p.input.forwardImpulse > 0) {
            Vec3 way = Vec3.directionFromRotation(0, p.getYRot()).scale(.012);
            p.setDeltaMovement(p.getDeltaMovement().add(way));
        }
    }
    private static boolean near(LocalPlayer p) {
        if (ClientReserves.get(p.getId(), "overgrowth") != null) return true;
        for (ClientReserves.Held h : ClientReserves.of("overgrowth")) if (h.flag(OvergrowthService.DRIFTING) && p.level().getEntity(h.entity) instanceof net.minecraft.world.entity.player.Player f && f.distanceToSqr(p) < 36) return true;
        return false;
    }
    public static boolean drifting(int entity) { ClientReserves.Held h = ClientReserves.get(entity, "overgrowth"); return h != null && h.flag(OvergrowthService.DRIFTING); }
}
