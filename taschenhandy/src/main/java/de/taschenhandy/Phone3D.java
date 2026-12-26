package de.taschenhandy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/** Das Handy als 3D-Koerper in der Hand. 100 Einheiten = Bildschirmbreite, y nach unten. */
public final class Phone3D {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("taschenhandy", "textures/white.png");
    private static final int FULL = 0xF000F0;

    // Lage in der Hand, hier bei Bedarf nachjustieren
    private static final float X = 0.36f, Y = -0.20f, Z = -0.72f, SIZE = 0.0024f;

    private Phone3D() {}

    public static void firstPerson(PoseStack pose, SubmitNodeCollector out, int light, HumanoidArm arm) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.pushPose();
        pose.translate(side * X, Y, Z);
        pose.mulPose(Axis.YP.rotationDegrees(-10 * side));
        pose.mulPose(Axis.XP.rotationDegrees(-8));
        model(pose, out, light);
        pose.popPose();
    }

    /** Am Spielermodell, nach translateToHand (y zeigt den Arm entlang, -z nach vorne). */
    public static void thirdPerson(PoseStack pose, SubmitNodeCollector out, int light, HumanoidArm arm, boolean camera) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        if (camera && Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_FRONT) {
            // Selfie-Stick: Stange entlang des Arms, Halterung am Ende
            box(pose, out, -0.02f, 0.6f, -0.08f, 0.02f, 1.5f, -0.04f, 0xFF71717A, light);
            box(pose, out, -0.10f, 1.5f, -0.10f, 0.10f, 1.56f, -0.02f, 0xFF18181B, light);
            return;
        }
        pose.pushPose();
        pose.translate(camera ? side * 0.28f : side * -0.06f, 0.70f, -0.14f);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        if (camera) {
            pose.mulPose(Axis.ZP.rotationDegrees(90));
            // quer gehalten: Gehaeuse mit Linse
            pose.scale(SIZE, -SIZE, SIZE);
            pose.translate(-Phone.W / 2f, -Phone.H / 2f, 0);
            box(pose, out, -6, -6, -12, Phone.W + 6, Phone.H + 6, 0, 0xFF3F3F46, light);
            box(pose, out, 62, 6, -20, 92, 40, -12, 0xFF18181B, light);
            quad(pose, out, WHITE, 2, 2, Phone.W - 2, Phone.H - 2, 0.2f, 0xFF60A5FA, FULL);
        } else {
            model(pose, out, light);
        }
        pose.popPose();
    }

    /** Kamera quer vor den Augen: man schaut durch den Sucher in der Mitte. */
    public static void camera(PoseStack pose, SubmitNodeCollector out, int light) {
        pose.pushPose();
        pose.translate(0, -0.03f, -0.72f);
        float w = 0.56f, h = 0.31f, t = 0.045f;
        box(pose, out, -w, h - t, -0.03f, w, h, 0, 0xFF27272A, light);
        box(pose, out, -w, -h, -0.03f, w, -h + t, 0, 0xFF27272A, light);
        box(pose, out, -w, -h + t, -0.03f, -w + t, h - t, 0, 0xFF27272A, light);
        box(pose, out, w - 2 * t, -h + t, -0.03f, w, h - t, 0, 0xFF27272A, light);
        box(pose, out, w - 0.07f, -0.035f, 0, w - 0.02f, 0.035f, 0.01f, 0xFFFFFFFF, light); // Ausloeser
        box(pose, out, w - 0.2f, h, -0.02f, w - 0.1f, h + 0.015f, 0, 0xFF71717A, light);
        pose.popPose();
    }

    private static void model(PoseStack pose, SubmitNodeCollector out, int light) {
        pose.pushPose();
        pose.scale(SIZE, -SIZE, SIZE);
        pose.translate(-Phone.W / 2f, -Phone.H / 2f, 0);

        // Gehaeuse, Seitentaste
        box(pose, out, -6, -6, -12, Phone.W + 6, Phone.H + 6, 0, 0xFF3F3F46, light);
        box(pose, out, Phone.W + 6, 30, -9, Phone.W + 9, 62, -3, 0xFF71717A, light);
        // Kamera auf der Rueckseite
        box(pose, out, 62, 6, -16, 92, 40, -12, 0xFF18181B, light);
        // schwarzer Rand vorne
        quad(pose, out, WHITE, -4, -4, Phone.W + 4, Phone.H + 4, 0.1f, 0xFF09090B, FULL);

        Phone.draw(new Canvas() {
            float z = 0.2f; // jede Ebene minimal weiter vorne

            public void rect(int x, int y, int w, int h, int color) {
                quad(pose, out, WHITE, x, y, x + w, y + h, z += 0.04f, color, FULL);
            }

            public void text(String s, int x, int y, int color) {
                pose.pushPose();
                pose.translate(0, 0, z += 0.04f);
                out.submitText(pose, x, y, Component.literal(s).getVisualOrderText(), false,
                        Font.DisplayMode.NORMAL, FULL, color, 0, 0);
                pose.popPose();
            }

            public void image(Identifier id, int x, int y, int w, int h) {
                quad(pose, out, id, x, y, x + w, y + h, z += 0.04f, 0xFFFFFFFF, FULL);
            }
        });
        pose.popPose();
    }

    private static void quad(PoseStack pose, SubmitNodeCollector out, Identifier tex,
                             float x0, float y0, float x1, float y1, float z, int color, int light) {
        out.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(tex), (p, v) -> {
            vertex(v, p, x0, y0, z, 0, 0, color, light, 0, -1, 0);
            vertex(v, p, x0, y1, z, 0, 1, color, light, 0, -1, 0);
            vertex(v, p, x1, y1, z, 1, 1, color, light, 0, -1, 0);
            vertex(v, p, x1, y0, z, 1, 0, color, light, 0, -1, 0);
        });
    }

    private static void box(PoseStack pose, SubmitNodeCollector out,
                            float x0, float y0, float z0, float x1, float y1, float z1, int color, int light) {
        float[][][] faces = {
                {{x0, y0, z1}, {x0, y1, z1}, {x1, y1, z1}, {x1, y0, z1}, {0, 0, 1}},
                {{x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z0}, {0, 0, -1}},
                {{x0, y0, z0}, {x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}, {-1, 0, 0}},
                {{x1, y0, z1}, {x1, y1, z1}, {x1, y1, z0}, {x1, y0, z0}, {1, 0, 0}},
                {{x0, y0, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}, {0, -1, 0}},
                {{x0, y1, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {0, 1, 0}},
        };
        out.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(WHITE), (p, v) -> {
            for (float[][] f : faces) {
                for (int i = 0; i < 4; i++) {
                    vertex(v, p, f[i][0], f[i][1], f[i][2], 0, 0, color, light, f[4][0], f[4][1], f[4][2]);
                }
            }
        });
    }

    private static void vertex(VertexConsumer v, PoseStack.Pose p, float x, float y, float z,
                               float u, float w, int color, int light, float nx, float ny, float nz) {
        v.addVertex(p, x, y, z).setColor(color).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(p, nx, ny, nz);
    }
}
