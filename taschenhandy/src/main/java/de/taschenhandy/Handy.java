package de.taschenhandy;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/** Zustand des Handys: zu, klein (in der Hand), gross (Mitte) oder Kamera. */
public final class Handy {
    public enum Mode { CLOSED, SMALL, BIG, CAMERA }

    public static Mode mode = Mode.CLOSED;
    public static float zoom = 1f;
    private static CameraType before = CameraType.FIRST_PERSON;
    private static int shot;
    private static boolean hudBefore;

    private Handy() {}

    /** Z: zu -> klein -> gross -> zu */
    public static void cycle(Minecraft mc) {
        switch (mode) {
            case CLOSED -> mode = Mode.SMALL;
            case SMALL -> openBig(mc);
            case BIG -> { mode = Mode.CLOSED; mc.setScreen(null); }
            case CAMERA -> stopCamera(mc);
        }
    }

    public static void openBig(Minecraft mc) {
        mode = Mode.BIG;
        mc.setScreen(new PhoneScreen());
    }

    public static void startCamera(Minecraft mc) {
        before = mc.options.getCameraType();
        zoom = 1f;
        mode = Mode.CAMERA;
        mc.setScreen(null);
    }

    public static void stopCamera(Minecraft mc) {
        if (shot > 0) mc.options.hideGui = hudBefore;
        shot = 0;
        mc.options.setCameraType(before);
        zoom = 1f;
        mode = Mode.SMALL;
    }

    public static void zoom(double step) {
        zoom = (float) Math.max(1, Math.min(8, zoom * (step > 0 ? 1.25 : 0.8)));
    }

    public static void takePhoto(Minecraft mc) {
        if (shot > 0) return;
        hudBefore = mc.options.hideGui;
        mc.options.hideGui = true;
        shot = 4; // ein paar Ticks warten, bis ein Bild ohne HUD gezeichnet ist
    }

    public static void tick(Minecraft mc) {
        if (shot > 0 && --shot == 0) {
            Photos.capture(mc);
            mc.options.hideGui = hudBefore;
        }
    }
}
