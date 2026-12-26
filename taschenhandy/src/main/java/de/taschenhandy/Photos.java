package de.taschenhandy;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/** Fotos in .minecraft/screenshots/handy */
public final class Photos {
    private static List<Path> cache;

    private Photos() {}

    private static Path dir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots").resolve("handy");
    }

    public static List<Path> list() {
        if (cache != null) return cache;
        cache = new ArrayList<>();
        if (Files.isDirectory(dir())) {
            try (Stream<Path> s = Files.list(dir())) {
                s.filter(p -> p.toString().endsWith(".png"))
                        .sorted(Comparator.reverseOrder()).forEach(cache::add);
            } catch (IOException e) {
                System.err.println("Taschenhandy: " + e);
            }
        }
        return cache;
    }

    public static void capture(Minecraft mc) {
        String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS")) + ".png";
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> CompletableFuture.runAsync(() -> {
            boolean ok = true;
            int[] f = frame(image.getWidth(), image.getHeight());
            try (image; NativeImage cut = new NativeImage(f[2], f[3], false)) {
                image.resizeSubRectTo(f[0], f[1], f[2], f[3], cut);
                Files.createDirectories(dir());
                cut.writeToFile(dir().resolve(name));
            } catch (IOException e) {
                ok = false;
                System.err.println("Taschenhandy: " + e);
            }
            String text = ok ? L.t("Foto gespeichert", "Photo saved") : L.t("Foto konnte nicht gespeichert werden", "Could not save photo");
            mc.execute(() -> {
                cache = null;
                if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
            });
        }));
    }

    /** Inneres des Kamerarahmens {x, y, Breite, Hoehe}, passend zu Phone3D.camera. */
    public static int[] frame(int screenW, int screenH) {
        int w = Math.min(screenW, Math.round(0.977f * screenH)), h = Math.max(1, Math.round(0.526f * screenH));
        int x = Math.max(0, Math.min(screenW - w, Math.round(screenW / 2f - 0.022f * screenH - w / 2f)));
        int y = Math.max(0, Math.min(screenH - h, Math.round(0.53f * screenH - h / 2f)));
        return new int[]{x, y, w, h};
    }

    /** Verkleinert auf hoechstens 1280 Pixel Breite und gibt die PNG-Bytes zurueck. */
    public static byte[] small(Path photo) throws IOException {
        try (InputStream in = Files.newInputStream(photo); NativeImage image = NativeImage.read(in)) {
            if (image.getWidth() <= 1280) return Files.readAllBytes(photo);
            int h = Math.max(1, image.getHeight() * 1280 / image.getWidth());
            Path temp = Files.createTempFile("handy", ".png");
            try (NativeImage out = new NativeImage(1280, h, false)) {
                image.resizeSubRectTo(0, 0, image.getWidth(), image.getHeight(), out);
                out.writeToFile(temp);
                return Files.readAllBytes(temp);
            } finally {
                Files.deleteIfExists(temp);
            }
        }
    }

    public static String stamp(long time) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(time), ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS")) + ".png";
    }

    /** Empfangene Bilder kommen in die Galerie, eigene gesendete nach chat/. */
    public static String localName(boolean mine, String remote, long time) {
        return mine ? "chat/" + remote.substring(remote.lastIndexOf('/') + 1) : stamp(time);
    }

    public static void receive(byte[] png, String name) throws IOException {
        Path file = dir().resolve(name);
        Files.createDirectories(file.getParent());
        Files.write(file, png);
        cache = null;
    }

    public static Path file(String name) { return dir().resolve(name); }

    public record Tex(Identifier id, int width, int height) {}
    private static final Map<Path, Tex> TEXTURES = new LinkedHashMap<>(16, 0.75f, true);
    private static int counter;

    /** Verkleinerte Textur zum Anzeigen, null wenn die Datei fehlt. */
    public static Tex texture(Path photo) {
        Tex tex = TEXTURES.get(photo);
        if (tex != null || !Files.exists(photo)) return tex;
        try (InputStream in = Files.newInputStream(photo); NativeImage image = NativeImage.read(in)) {
            int w = Math.min(384, image.getWidth()), h = Math.max(1, image.getHeight() * w / image.getWidth());
            NativeImage thumb = new NativeImage(w, h, false);
            image.resizeSubRectTo(0, 0, image.getWidth(), image.getHeight(), thumb);
            Identifier id = Identifier.fromNamespaceAndPath("taschenhandy", "photo/" + counter++);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "taschenhandy_photo", thumb));
            tex = new Tex(id, w, h);
            TEXTURES.put(photo, tex);
            if (TEXTURES.size() > 60) {
                var oldest = TEXTURES.values().iterator();
                Minecraft.getInstance().getTextureManager().release(oldest.next().id());
                oldest.remove();
            }
            return tex;
        } catch (IOException e) {
            return null;
        }
    }

    public static void delete(Path photo) {
        try {
            Files.deleteIfExists(photo);
        } catch (IOException e) {
            System.err.println("Taschenhandy: " + e);
        }
        Tex tex = TEXTURES.remove(photo);
        if (tex != null) Minecraft.getInstance().getTextureManager().release(tex.id());
        cache = null;
    }
}
