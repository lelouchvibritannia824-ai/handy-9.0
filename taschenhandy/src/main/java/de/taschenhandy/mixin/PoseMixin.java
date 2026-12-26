package de.taschenhandy.mixin;

import de.taschenhandy.Handy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arme des eigenen Modells anheben. */
@Mixin(PlayerModel.class)
public class PoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void taschenhandy$pose(AvatarRenderState state, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || state.id != mc.player.getId()) return;
        PlayerModel model = (PlayerModel) (Object) this;
        if (Handy.mode == Handy.Mode.CAMERA && mc.options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_FRONT) {
            model.rightArm.xRot = -1.25f + model.head.xRot;
            model.rightArm.yRot = 0.35f + model.head.yRot;
            model.rightArm.zRot = 0;
        } else if (Handy.mode == Handy.Mode.CAMERA) {
            model.rightArm.xRot = model.leftArm.xRot = -1.45f + model.head.xRot;
            model.rightArm.yRot = -0.45f + model.head.yRot;
            model.leftArm.yRot = 0.45f + model.head.yRot;
            model.rightArm.zRot = model.leftArm.zRot = 0;
        } else if (Handy.mode == Handy.Mode.SMALL) {
            boolean left = mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
            var arm = left ? model.leftArm : model.rightArm;
            arm.xRot = -0.95f;
            arm.yRot = left ? 0.25f : -0.25f;
            arm.zRot = 0;
        }
    }
}
