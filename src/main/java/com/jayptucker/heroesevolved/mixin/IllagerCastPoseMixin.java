package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ClientGifted;
import com.jayptucker.heroesevolved.client.GiftedArms;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.monster.AbstractIllager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A gifted illager winding up a move ({@code gifted/GiftedMob}) holds its arms the way the move will leave: both raised
 * like an evoker's spell for a cast, one aimed at its target for a pointed move, both overhead for a slam. Arms that
 * were crossed uncross ({@link GiftedArms} has the shapes). Everything else about the model is vanilla's.
 */
@Mixin(IllagerModel.class)
public abstract class IllagerCastPoseMixin {
    @Shadow @Final private ModelPart head;
    @Shadow @Final private ModelPart arms;
    @Shadow @Final private ModelPart rightArm;
    @Shadow @Final private ModelPart leftArm;

    @Shadow @Final private ModelPart leftLeg;
    @Shadow @Final private ModelPart rightLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/monster/AbstractIllager;FFFFF)V", at = @At("TAIL"))
    private void heroesevolved$castPose(AbstractIllager illager, float limbSwing, float limbSwingAmount, float age, float headYaw,
                                         float headPitch, CallbackInfo ci) {
        ClientGifted.State state = ClientGifted.get(illager);
        if (state == null) return;
        GiftedArms.pose(state, age, age - illager.tickCount, head, rightArm, leftArm, rightLeg, leftLeg, this::heroesevolved$uncross);
    }

    @Unique private void heroesevolved$uncross() {
        arms.visible = false;
        leftArm.visible = true;
        rightArm.visible = true;
        rightArm.z = 0; rightArm.x = -5; leftArm.z = 0; leftArm.x = 5;
    }
}
