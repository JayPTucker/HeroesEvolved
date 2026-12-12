package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.gui.HudRoom;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Simple Voice Chat draws the heads of the players in your group in the top-left corner (at 4, 4 by default), where
 * our ability keys and rings are: they drew on top of each other. Its own move to its configured spot (the third
 * {@code translate} in {@code GroupChatManager.renderIcons}, by the config's x and y) now goes below our keys when
 * it would start inside them ({@code gui/HudRoom.belowKeys}); a spot the player set elsewhere is left alone. Applied
 * only when Simple Voice Chat is installed ({@code HeroesMixinPlugin}), and {@code require = 0}, so a version that draws
 * differently just keeps its own spot.
 */
@Mixin(targets = "de.maxhenkel.voicechat.voice.client.GroupChatManager", remap = false)
public abstract class VoiceGroupHudMixin {
    @WrapOperation(method = "renderIcons",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V", ordinal = 2),
            require = 0)
    private static void heroes$clearKeys(PoseStack pose, double x, double y, double z, Operation<Void> original) {
        double moved = y;
        try {
            moved = HudRoom.belowKeys(x, y);
        } catch (RuntimeException broken) {
            // Never let our layout stop their HUD.
        }
        original.call(pose, x, moved, z);
    }
}
