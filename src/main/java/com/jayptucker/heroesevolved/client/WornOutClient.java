package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.reborn.Worn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whoever is worn out ({@code reborn/Worn}), as everybody sees them: their hands shake, their light goes out for a blink in the middle of whatever they do with it, and the end of their
 * stamina bar isn't there.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class WornOutClient {
    private static final Map<Integer, Integer> STAGES = new ConcurrentHashMap<>();

    private WornOutClient() {}

    public static void set(int entity, int stage) { if (stage <= 0) STAGES.remove(entity); else STAGES.put(entity, stage); }
    public static int stage(int entity) { return STAGES.isEmpty() ? 0 : STAGES.getOrDefault(entity, 0); }
    /** The local player's own. */
    public static int stage() { var p = Minecraft.getInstance().player; return p == null ? 0 : stage(p.getId()); }

    /** How far one hand of theirs is off at {@code clock}, -1 to 1: quick and uneven, and it comes and goes, as it does. */
    private static float shake(float clock, int which) {
        float swell = .55F + .45F * Mth.sin(clock * .071F + which);
        return swell * (Mth.sin(clock * 1.93F + which * 2.1F) * .6F + Mth.sin(clock * 3.17F + which * 4.7F) * .4F);
    }

    /** After every other pose of {@code body}'s ({@code mixin/PlayerModelMixin}): both arms, a little. */
    public static void shakes(PlayerModel<?> model, LivingEntity body, float age) {
        int stage = age == 0 ? 0 : stage(body.getId());
        if (stage == 0) return;
        float most = stage == 1 ? .062F : .034F, clock = age % 24_000;
        ModelPart[] arms = {model.rightArm, model.leftArm};
        for (int i = 0; i < 2; i++) { arms[i].xRot += most * shake(clock, i * 3); arms[i].zRot += most * .7F * shake(clock, i * 3 + 1); }
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
    }

    /** And their own hands, before anything draws them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hands(RenderHandEvent event) {
        int stage = stage();
        var player = Minecraft.getInstance().player;
        if (stage == 0 || player == null) return;
        float most = stage == 1 ? .011F : .006F, clock = (player.tickCount % 24_000) + event.getPartialTick();
        int hand = event.getHand() == InteractionHand.MAIN_HAND ? 0 : 5;
        event.getPoseStack().translate(most * shake(clock, hand), most * shake(clock, hand + 1), 0);
    }

    /** Whether what {@code entity} draws with their power is out for this blink of it. {@code seed} is the piece's own, so that no two go out together. */
    public static boolean blinks(int entity, int seed, long now) {
        int stage = entity < 0 ? 0 : stage(entity);
        if (stage == 0) return false;
        long roll = ((now / 2) % 12_000 * 0x9E3779B1L ^ seed * 0x5F356495L) * 0x2545F491L;
        return Math.floorMod(roll >>> 13, 10) < (stage == 1 ? 3 : 1);
    }

    /** The end of the bar that isn't there: dark, with the ghost of where it was. {@code x}, {@code y}, {@code w} and {@code h} are the bar's. */
    public static void cuts(GuiGraphics g, int x, int y, int w, int h) {
        int stage = stage();
        if (stage == 0) return;
        int from = x + Math.round(w * (float) Worn.share(stage));
        g.fill(from, y, x + w, y + h, 0xF0100C12);
        for (int i = from; i < x + w; i++) for (int j = 0; j < h; j++) if ((i + j) % 4 == 0) g.fill(i, y + j, i + 1, y + j + 1, 0x50FFFFFF);
        g.fill(from, y - 1, from + 1, y + h + 1, 0xC0FFFFFF);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { STAGES.clear(); }
}
