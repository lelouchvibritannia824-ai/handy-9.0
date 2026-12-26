package de.taschenhandy.mixin;

import de.taschenhandy.Handy;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Beim Selfie sitzt die Kamera nah am Ende des Sticks. */
@Mixin(Camera.class)
public class SelfieMixin {
    @Inject(method = "getMaxZoom", at = @At("RETURN"), cancellable = true, require = 0)
    private void taschenhandy$selfie(float wanted, CallbackInfoReturnable<Float> cir) {
        if (Handy.mode == Handy.Mode.CAMERA
                && Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_FRONT) {
            cir.setReturnValue(Math.min(cir.getReturnValueF(), 2.2f));
        }
    }
}
