package de.taschenhandy.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.taschenhandy.Handy;
import de.taschenhandy.Phone3D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Handy in der Hand des eigenen Modells (F5-Ansichten). */
@Mixin(PlayerItemInHandLayer.class)
public class LayerMixin {
    @Inject(method = "submitArmWithItem(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;"
            + "Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V", at = @At("HEAD"), cancellable = true)
    private void taschenhandy$held(AvatarRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm,
                                   PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        boolean camera = Handy.mode == Handy.Mode.CAMERA;
        if (mc.player == null || state.id != mc.player.getId() || (!camera && Handy.mode != Handy.Mode.SMALL)) return;
        boolean phoneArm = arm != mc.player.getMainArm();
        if (!camera && !phoneArm) return; // Gegenstand in der Haupthand bleibt
        ci.cancel();
        if (camera && arm != HumanoidArm.RIGHT) return;
        Object model = ((PlayerItemInHandLayer<?, ?>) (Object) this).getParentModel();
        if (model instanceof PlayerModel player) {
            pose.pushPose();
            player.translateToHand(state, arm, pose);
            Phone3D.thirdPerson(pose, out, light, arm, camera);
            pose.popPose();
        }
    }
}
