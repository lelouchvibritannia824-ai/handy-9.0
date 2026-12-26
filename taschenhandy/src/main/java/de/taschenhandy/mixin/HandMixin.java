package de.taschenhandy.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.taschenhandy.Handy;
import de.taschenhandy.Phone3D;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ersetzt in der Ich-Ansicht die Haende durch Arm (eigener Skin) und 3D-Handy. */
@Mixin(ItemInHandRenderer.class)
public abstract class HandMixin {
    @Shadow
    private void renderPlayerArm(PoseStack pose, SubmitNodeCollector out, int light,
                                 float equip, float swing, HumanoidArm arm) {}

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void taschenhandy$phone(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand,
                                    float swing, ItemStack stack, float equip, PoseStack pose,
                                    SubmitNodeCollector out, int light, CallbackInfo ci) {
        if (Handy.mode == Handy.Mode.CAMERA) {
            ci.cancel(); // beide Haende halten die Kamera
            if (hand != InteractionHand.MAIN_HAND) return;
            if (!player.isInvisible()) {
                for (HumanoidArm arm : HumanoidArm.values()) {
                    pose.pushPose();
                    renderPlayerArm(pose, out, light, 0f, 0f, arm);
                    pose.popPose();
                }
            }
            Phone3D.camera(pose, out, light);
            return;
        }
        // Haupthand bleibt wie sie ist, das Handy kommt in die andere Hand
        if (Handy.mode != Handy.Mode.SMALL || hand != InteractionHand.OFF_HAND) return;
        ci.cancel();
        HumanoidArm arm = player.getMainArm().getOpposite();
        if (!player.isInvisible()) {
            pose.pushPose();
            renderPlayerArm(pose, out, light, 0f, 0f, arm);
            pose.popPose();
        }
        Phone3D.firstPerson(pose, out, light, arm);
    }
}
