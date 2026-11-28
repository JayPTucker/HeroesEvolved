package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.BodyMotion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The cracks up Quake's arms when her bones give. She doubles over the moment they do, so they are drawn again every
 * tick along her arms as they are drawn, instead of being left hanging where her arms were.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class QuakeFractures {
    private static final int LIFE = 18;

    private record Fracture(int body, long began, long seed) {}

    private static final List<Fracture> FRACTURES = new ArrayList<>();
    private static ClientLevel world;

    private QuakeFractures() {}

    static void add(ClientLevel level, LivingEntity body, long seed) {
        if (world != level) FRACTURES.clear();
        world = level;
        FRACTURES.add(new Fracture(body.getId(), level.getGameTime(), seed));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (FRACTURES.isEmpty() || mc.isPaused()) return;
        if (mc.level == null || mc.level != world) { FRACTURES.clear(); return; }
        long now = mc.level.getGameTime();
        FRACTURES.removeIf(f -> now - f.began >= LIFE || now < f.began || !(mc.level.getEntity(f.body) instanceof LivingEntity));
        for (Fracture f : FRACTURES) {
            LivingEntity body = (LivingEntity) mc.level.getEntity(f.body);
            float fade = 1 - (now - f.began) / (float) LIFE;
            for (int arm = 0; arm < 2; arm++) {
                Vec3[] ends = BodyMotion.arm(body, 1, arm == 0);
                // The same seed every tick, so the cracks stay the same shape as the arm moves.
                List<Vec3> crack = ElectroEffects.channel(ends[0], ends[1], RandomSource.create(f.seed + arm), .25, 2);
                LightningRenderer.stroke(crack, .16F, .08F, QuakeEffects.HEART, .6F * fade, 2, 0);
                LightningRenderer.stroke(crack, .07F, .03F, QuakeEffects.CORE, fade, 2, 0);
                LightningRenderer.star(ends[0].lerp(ends[1], .55), .5F * fade, QuakeEffects.HEART, .9F * fade, 2, 0);
            }
        }
    }
}
