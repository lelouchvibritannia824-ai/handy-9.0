package de.taschenhandy;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.BiConsumer;

/** Verbindung zu Supabase (dieselben Konten wie die Website). Zustand nur im Client-Thread aendern. */
public final class Net {
    public record Contact(String id, String name) {}
    public record Msg(String peer, String text, boolean mine, long time, String image) {}
    public record Call(String id, String name, String url, boolean incoming, boolean accepted, long since) {}

    private static final String BASE = "https://jdvkrlyotmawkcqnbtzm.supabase.co";
    private static final String KEY = "sb_publishable_zmNbloepmZ1e21XF3Sdogg_Vw2z0xNl";
    private static final long KEEP = 30L * 24 * 60 * 60 * 1000;
    private static final Gson GSON = new Gson();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private static class Data {
        String refresh = "", id = "", name = "";
        boolean english;
        long seq;
        List<Msg> messages = new ArrayList<>();
        Set<String> unread = new HashSet<>();
        Map<String, Long> pending = new HashMap<>(); // Fotos, die noch geladen werden muessen
    }

    private static Data data = new Data();
    private static String access = "";
    private static long expires;
    public static List<Contact> contacts = new ArrayList<>();
    public static Call call;
    public static String note = "";
    private static boolean syncing;
    private static final Set<String> loading = new HashSet<>();
    private static int ticks;

    private Net() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("taschenhandy-web.json");
    }

    public static void load() {
        try {
            if (Files.exists(file())) {
                Data d = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Data.class);
                if (d != null) data = d;
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("Taschenhandy: Laden fehlgeschlagen: " + e);
        }
        purge();
    }

    private static void save() {
        try {
            Files.writeString(file(), GSON.toJson(data), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("Taschenhandy: Speichern fehlgeschlagen: " + e);
        }
    }

    private static void purge() {
        if (data.messages.removeIf(m -> m.time() < System.currentTimeMillis() - KEEP)) save();
    }

    public static boolean english() { return data.english; }
    public static void setEnglish(boolean english) { data.english = english; save(); }
    public static boolean linked() { return !data.refresh.isEmpty(); }
    public static String ownName() { return data.name; }
    public static String url() { return ""; }
    public static boolean unread(String id) { return data.unread.contains(id); }
    public static boolean anyUnread() { return !data.unread.isEmpty(); }
    public static void markRead(String id) { if (data.unread.remove(id)) save(); }

    public static List<Msg> history(String peer) {
        return data.messages.stream().filter(m -> m.peer().equals(peer)).toList();
    }

    public static String name(String id) {
        return contacts.stream().filter(c -> c.id().equals(id)).map(Contact::name).findFirst().orElse(L.t("Unbekannt", "Unknown"));
    }

    /** Antwort kommt im Client-Thread an, Status 0 = nicht erreichbar. */
    private static void http(String path, byte[] body, String type, BiConsumer<Integer, byte[]> done) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(BASE + path)).timeout(Duration.ofSeconds(30))
                .header("apikey", KEY);
        if (!access.isEmpty()) b.header("Authorization", "Bearer " + access);
        if (body != null) b.header("Content-Type", type).POST(HttpRequest.BodyPublishers.ofByteArray(body));
        HTTP.sendAsync(b.build(), HttpResponse.BodyHandlers.ofByteArray()).whenComplete((res, err) ->
                Minecraft.getInstance().execute(() -> {
                    try {
                        done.accept(err != null ? 0 : res.statusCode(), err != null ? new byte[0] : res.body());
                    } catch (RuntimeException e) {
                        syncing = false;
                        note = L.t("Ungueltige Antwort", "Invalid reply");
                        System.err.println("Taschenhandy: " + e);
                    }
                }));
    }

    private static void json(String path, JsonObject body, BiConsumer<Integer, JsonElement> done) {
        http(path, body == null ? null : body.toString().getBytes(StandardCharsets.UTF_8), "application/json", (status, bytes) -> {
            String text = new String(bytes, StandardCharsets.UTF_8);
            done.accept(status, text.isBlank() ? new JsonObject() : JsonParser.parseString(text));
        });
    }

    private static void session(JsonObject o) {
        access = o.get("access_token").getAsString();
        data.refresh = o.get("refresh_token").getAsString();
        data.id = o.getAsJsonObject("user").get("id").getAsString();
        expires = System.currentTimeMillis() + o.get("expires_in").getAsLong() * 1000;
        save();
    }

    private static void reset() {
        boolean english = data.english;
        data = new Data();
        data.english = english;
        access = "";
        expires = 0;
        syncing = false;
        contacts = new ArrayList<>();
        call = null;
        loading.clear();
    }

    /** Anmelden mit E-Mail und Passwort. Das Passwort wird nicht gespeichert. */
    public static void link(String email, String password) {
        reset();
        JsonObject body = new JsonObject();
        body.addProperty("email", email.trim());
        body.addProperty("password", password);
        note = L.t("Melde an...", "Signing in...");
        json("/auth/v1/token?grant_type=password", body, (status, res) -> {
            if (status == 200) {
                session(res.getAsJsonObject());
                note = L.t("Verbunden", "Connected");
                ticks = 0;
            } else note = status == 0 ? L.t("Server nicht erreichbar", "Server unreachable")
                    : L.t("E-Mail/Passwort falsch", "Wrong email/password");
        });
    }

    public static void unlink() {
        reset();
        save();
    }

    public static void send(String to, String text) {
        JsonObject body = new JsonObject();
        body.addProperty("receiver", to);
        body.addProperty("body", text);
        note = L.t("Sende...", "Sending...");
        json("/rest/v1/messages", body, (status, res) -> {
            note = status == 201 ? "" : L.t("Nicht gesendet: ", "Not sent: ") + status;
            ticks = 0;
        });
    }

    public static void sendImage(String to, Path photo) {
        byte[] png;
        try {
            png = Photos.small(photo);
        } catch (IOException e) {
            note = L.t("Foto nicht gesendet", "Photo not sent");
            return;
        }
        String path = data.id + "/" + to + "/" + UUID.randomUUID() + ".png";
        http("/storage/v1/object/fotos/" + path, png, "image/png", (status, res) -> {
            if (status != 200) {
                note = L.t("Foto nicht gesendet: ", "Photo not sent: ") + status;
                return;
            }
            JsonObject body = new JsonObject();
            body.addProperty("receiver", to);
            body.addProperty("image", path);
            json("/rest/v1/messages", body, (s, r) -> {
                note = s == 201 ? "" : L.t("Foto nicht gesendet: ", "Photo not sent: ") + s;
                ticks = 0;
            });
        });
    }

    public static void startCall(String to) {
        note = L.t("Anrufe: auf der Website", "Calls: use the website");
    }

    public static void answer(boolean accept) {
        call = null;
    }

    public static void tick(Minecraft mc) {
        if (++ticks % 1200 == 0) purge();
        if (!linked() || syncing || ticks % 60 != 1) return;
        syncing = true;
        Data session = data;
        if (System.currentTimeMillis() > expires - 60_000) {
            refresh(session);
            return;
        }
        json("/rest/v1/profiles?select=id,name", null, (s1, profiles) -> {
            if (session != data) return;
            if (s1 != 200) { failed(s1); return; }
            json("/rest/v1/friends?select=a,b,ok", null, (s2, friends) -> {
                if (session != data) return;
                if (s2 != 200) { failed(s2); return; }
                contacts(profiles, friends);
                json("/rest/v1/messages?select=*&order=id&limit=200&id=gt." + data.seq, null, (s3, messages) -> {
                    if (session != data) return;
                    if (s3 != 200) { failed(s3); return; }
                    boolean first = data.seq == 0;
                    for (JsonElement e : messages.getAsJsonArray()) message(mc, e.getAsJsonObject(), first);
                    if (!messages.getAsJsonArray().isEmpty()) save();
                    downloads(mc);
                    syncing = false;
                });
            });
        });
    }

    private static void failed(int status) {
        syncing = false;
        if (status == 401) expires = 0;
        note = status == 0 ? L.t("Server nicht erreichbar", "Server unreachable") : L.t("Fehler ", "Error ") + status;
    }

    private static void refresh(Data session) {
        JsonObject body = new JsonObject();
        body.addProperty("refresh_token", data.refresh);
        access = "";
        json("/auth/v1/token?grant_type=refresh_token", body, (status, res) -> {
            if (session != data) return;
            syncing = false;
            if (status == 200) session(res.getAsJsonObject());
            else if (status == 400 || status == 401) {
                unlink();
                note = L.t("Bitte neu anmelden", "Please sign in again");
            }
        });
    }

    private static void contacts(JsonElement profiles, JsonElement friends) {
        Map<String, String> names = new HashMap<>();
        for (JsonElement e : profiles.getAsJsonArray()) {
            JsonObject o = e.getAsJsonObject();
            names.put(o.get("id").getAsString(), o.get("name").getAsString());
        }
        List<Contact> list = new ArrayList<>();
        for (JsonElement e : friends.getAsJsonArray()) {
            JsonObject o = e.getAsJsonObject();
            if (!o.get("ok").getAsBoolean()) continue;
            String a = o.get("a").getAsString();
            String other = a.equals(data.id) ? o.get("b").getAsString() : a;
            list.add(new Contact(other, names.getOrDefault(other, "?")));
        }
        list.sort(Comparator.comparing(Contact::name, String.CASE_INSENSITIVE_ORDER));
        contacts = list;
        data.name = names.getOrDefault(data.id, "");
    }

    private static void message(Minecraft mc, JsonObject o, boolean first) {
        data.seq = Math.max(data.seq, o.get("id").getAsLong());
        boolean mine = o.get("sender").getAsString().equals(data.id);
        String peer = o.get(mine ? "receiver" : "sender").getAsString();
        long time = OffsetDateTime.parse(o.get("created_at").getAsString()).toInstant().toEpochMilli();
        if (time < System.currentTimeMillis() - KEEP) return;
        boolean image = !o.get("image").isJsonNull();
        data.messages.add(new Msg(peer, image ? "[Foto]" : o.get("body").isJsonNull() ? "" : o.get("body").getAsString(), mine, time,
                image ? Photos.localName(mine, o.get("image").getAsString(), time) : null));
        if (image) data.pending.put(o.get("image").getAsString(), time);
        if (mine) return;
        if (!first) {
            data.unread.add(peer);
            toast(mc, L.t("Handy: neue Nachricht von ", "Phone: new message from ") + name(peer));
        }
    }

    /** Fehlgeschlagene Downloads werden beim naechsten Abgleich wiederholt. */
    private static void downloads(Minecraft mc) {
        Data session = data;
        data.pending.forEach((path, time) -> {
            if (!path.matches("[0-9a-f-]+/[0-9a-f-]+/[0-9a-f-]+\\.png") || !loading.add(path)) return;
            http("/storage/v1/object/authenticated/fotos/" + path, null, null, (status, bytes) -> {
                loading.remove(path);
                if (session != data || status != 200) return;
                try {
                    boolean mine = path.startsWith(data.id + "/");
                    Photos.receive(bytes, Photos.localName(mine, path, time));
                    data.pending.remove(path);
                    save();
                    if (!mine) toast(mc, L.t("Neues Foto in der Galerie", "New photo in gallery"));
                } catch (IOException e) {
                    System.err.println("Taschenhandy: " + e);
                }
            });
        });
    }

    private static void toast(Minecraft mc, String text) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }
}
