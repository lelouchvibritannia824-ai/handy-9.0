package de.taschenhandy;

import javazoom.jl.decoder.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;
import java.util.List;

/** Schallplatten ueber Minecraft, eigene MP3s ueber JLayer. Laeuft auch bei geschlossenem Handy. */
public final class Music {
    public static final String[] DISCS = {"13", "cat", "blocks", "chirp", "far", "mall", "mellohi", "stal", "strad", "ward",
            "11", "wait", "otherside", "5", "pigstep", "relic", "creator", "creator_music_box", "precipice", "tears", "lava_chicken"};
    public static String playing = "";
    private static SoundInstance disc;
    private static volatile int song;
    private static volatile float volume = 1;

    private Music() {}

    private static Path dir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("handy_musik");
    }

    public static List<Path> files() {
        try (var s = Files.list(Files.createDirectories(dir()))) {
            return s.filter(p -> p.toString().toLowerCase().endsWith(".mp3")).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    public static void add(List<Path> dropped) {
        int n = 0;
        for (Path p : dropped) {
            if (!p.toString().toLowerCase().endsWith(".mp3")) continue;
            try {
                Files.copy(p, Files.createDirectories(dir()).resolve(p.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
                n++;
            } catch (IOException e) {
                System.err.println("Taschenhandy: " + e);
            }
        }
        Net.note = n + L.t(" MP3 hinzugefuegt", " MP3 added");
    }

    public static void stop() {
        song++;
        if (disc != null) Minecraft.getInstance().getSoundManager().stop(disc);
        disc = null;
        playing = "";
    }

    public static void disc(String name) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        mc.getMusicManager().stopPlaying();
        var sound = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft", "music_disc." + name));
        disc = SimpleSoundInstance.forUI(sound, 1f, 1f);
        mc.getSoundManager().play(disc);
        playing = name;
    }

    public static void tick(Minecraft mc) {
        volume = mc.options.getSoundSourceVolume(SoundSource.MASTER) * mc.options.getSoundSourceVolume(SoundSource.RECORDS);
    }

    public static void mp3(Path file) {
        stop();
        Minecraft.getInstance().getMusicManager().stopPlaying();
        playing = file.getFileName().toString();
        int mine = song;
        Thread t = new Thread(() -> {
            SourceDataLine line = null;
            try (InputStream in = new BufferedInputStream(Files.newInputStream(file))) {
                Bitstream stream = new Bitstream(in);
                Decoder decoder = new Decoder();
                Header header;
                while (mine == song && (header = stream.readFrame()) != null) {
                    SampleBuffer out = (SampleBuffer) decoder.decodeFrame(header, stream);
                    if (line == null) {
                        AudioFormat format = new AudioFormat(out.getSampleFrequency(), 16, out.getChannelCount(), true, false);
                        line = AudioSystem.getSourceDataLine(format);
                        line.open(format);
                        line.start();
                    }
                    byte[] pcm = new byte[out.getBufferLength() * 2];
                    for (int i = 0; i < out.getBufferLength(); i++) {
                        int v = (int) (out.getBuffer()[i] * volume);
                        pcm[2 * i] = (byte) v;
                        pcm[2 * i + 1] = (byte) (v >> 8);
                    }
                    line.write(pcm, 0, pcm.length);
                    stream.closeFrame();
                }
            } catch (Exception e) {
                System.err.println("Taschenhandy: MP3: " + e);
            } finally {
                if (line != null) line.close();
            }
        }, "handy-mp3");
        t.setDaemon(true);
        t.start();
    }
}
