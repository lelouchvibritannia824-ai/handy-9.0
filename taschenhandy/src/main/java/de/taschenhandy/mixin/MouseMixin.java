package de.taschenhandy.mixin;

import de.taschenhandy.Handy;
import de.taschenhandy.Phone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void taschenhandy$scroll(long window, double x, double y, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || y == 0) return;
        // mit Schleichen wechselt das Rad wie gewohnt die Schnellleiste
        if (Handy.mode == Handy.Mode.SMALL && !mc.options.keyShift.isDown()) Phone.scroll(y > 0 ? -1 : 1);
        else if (Handy.mode == Handy.Mode.CAMERA) Handy.zoom(y);
        else return;
        ci.cancel();
    }
}
