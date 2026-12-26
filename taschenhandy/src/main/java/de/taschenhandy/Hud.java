package de.taschenhandy;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Locale;

public final class Hud {
    private Hud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        int w = g.guiWidth(), h = g.guiHeight();
        if (Handy.mode == Handy.Mode.CAMERA) {
            // In F5 gibt es kein 3D-Gehaeuse: Bildausschnitt als Rahmen anzeigen
            if (!mc.options.getCameraType().isFirstPerson()) {
                int[] f = Photos.frame(w, h);
                g.fill(f[0] - 2, f[1] - 2, f[0] + f[2] + 2, f[1], 0xFFFFFFFF);
                g.fill(f[0] - 2, f[1] + f[3], f[0] + f[2] + 2, f[1] + f[3] + 2, 0xFFFFFFFF);
                g.fill(f[0] - 2, f[1], f[0], f[1] + f[3], 0xFFFFFFFF);
                g.fill(f[0] + f[2], f[1], f[0] + f[2] + 2, f[1] + f[3], 0xFFFFFFFF);
            }
            // Sucherecken
            for (int x : new int[]{20, w - 50}) g.fill(x, 20, x + 30, 22, 0xFFFFFFFF);
            for (int x : new int[]{20, w - 50}) g.fill(x, h - 52, x + 30, h - 50, 0xFFFFFFFF);
            for (int x : new int[]{20, w - 22}) g.fill(x, 20, x + 2, 50, 0xFFFFFFFF);
            for (int x : new int[]{20, w - 22}) g.fill(x, h - 80, x + 2, h - 50, 0xFFFFFFFF);
            g.drawCenteredString(mc.font, String.format(Locale.GERMANY, L.t("%.1fx  Mitte: Foto  Rad: Zoom  F5  Z: zurueck", "%.1fx  Middle: photo  Wheel: zoom  F5  Z: back"),
                    Handy.zoom), w / 2, 8, 0xFFFFFFFF);
        } else if (Handy.mode == Handy.Mode.CLOSED && Net.call != null && Net.call.incoming()) {
            g.drawCenteredString(mc.font, L.t("Anruf von ", "Call from ") + Net.call.name() + L.t(" - Z druecken", " - press Z"), w / 2, 12, 0xFFFDE047);
        }
    }
}
