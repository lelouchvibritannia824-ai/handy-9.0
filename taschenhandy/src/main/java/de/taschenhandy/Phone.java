package de.taschenhandy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.world.level.Level;

import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Apps und Layout. Kleines und grosses Handy zeigen genau dasselbe. */
public final class Phone {
    public enum View { HOME, CONTACTS, CHATS, CHAT, PLACE, GALLERY, PHOTO, LINK, SETTINGS, SEND, MUSIC }

    public record Hit(int x, int y, int w, int h, Runnable action) {}
    private record Row(String label, int color, Runnable action) {}

    public static final int W = 100, H = 176;
    private static final int GRAY = 0xFF334155, GREEN = 0xFF16A34A, RED = 0xFFDC2626, BLUE = 0xFF2563EB;
    private static final String[] APPS_DE = {"Kontakte", "Chats", "Kamera", "Galerie", "Ort", "Konto", "Einstellungen", "Musik"};
    private static final String[] APPS_EN = {"Contacts", "Chats", "Camera", "Gallery", "Place", "Account", "Settings", "Music"};
    private static final int[] APP_COLORS = {0xFF2563EB, 0xFF16A34A, 0xFF52525B, 0xFFD97706, 0xFFE11D48, 0xFF4F46E5, 0xFF64748B, 0xFF9333EA};

    /** Eingaben im grossen Handy, gezeichnet direkt auf dem Bildschirm. */
    public static String first_ = "", second = "";
    public static int focus;

    public static View view = View.HOME;
    public static int selected;
    private static int first;
    private static String peer = "";
    private static Path photo;
    private static View photoBack = View.GALLERY;
    private static int nav;
    private static final List<Hit> PICS = new ArrayList<>();
    private static final String WEB = "https://lelouchvibritannia824-ai.github.io/handy-/";
    private static final List<Hit> HITS = new ArrayList<>();

    private Phone() {}

    public static List<Hit> hits() { return HITS; }
    public static boolean typing() { return view == View.CHAT || view == View.LINK; }

    public static void open(View next) {
        view = next;
        selected = 0;
        first = 0;
        first_ = next == View.LINK ? Net.url() : "";
        second = "";
        focus = 0;
        Net.note = "";
    }

    public static void scroll(int step) {
        selected = Math.max(0, Math.min(nav - 1, selected + step));
    }

    public static void click() {
        if (selected >= 0 && selected < HITS.size()) HITS.get(selected).action().run();
    }

    public static void submit() {
        if (view == View.CHAT && !first_.isBlank()) Net.send(peer, first_.trim());
        if (view == View.LINK && !first_.isBlank() && !second.isBlank()) Net.link(first_, second);
    }

    /** Eingabefeld antippen: grosses Handy oeffnen und Feld aktivieren. */
    private static void focusField(int n) {
        Minecraft mc = Minecraft.getInstance();
        if (Handy.mode == Handy.Mode.SMALL) Handy.openBig(mc);
        if (mc.screen instanceof PhoneScreen s) s.focus(n);
    }

    private static Row field(int n, String value, String hint) {
        var font = Minecraft.getInstance().font;
        String text = focus == n ? value + "_" : value.isEmpty() ? hint : value;
        while (font.width(text) > W - 14) text = text.substring(1); // Ende zeigen
        return new Row(text, 0xFF020617, () -> focusField(n));
    }

    private static void sendLocation(String to) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player.blockPosition();
        var dim = mc.level.dimension();
        String world = dim == Level.NETHER ? "Nether" : dim == Level.END ? "End" : L.t("Oberwelt", "Overworld");
        peer = to;
        Net.send(to, L.t("Ich bin bei ", "I am at ") + p.getX() + " " + p.getY() + " " + p.getZ() + " (" + world + ")");
        open(View.CHAT);
    }

    private static void openCall(String url) {
        if (url.startsWith("https://discord.com/channels/")) {
            Minecraft mc = Minecraft.getInstance();
            ConfirmLinkScreen.confirmLinkNow(mc.screen, url);
        }
    }

    private static List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        switch (view) {
            case CONTACTS, CHATS, PLACE, SEND -> {
                for (Net.Contact c : Net.contacts) {
                    if (view == View.CHATS && Net.history(c.id()).isEmpty()) continue;
                    String label = (Net.unread(c.id()) ? "* " : "") + c.name();
                    rows.add(new Row(label, GRAY, () -> {
                        if (view == View.PLACE) sendLocation(c.id());
                        else if (view == View.SEND) { peer = c.id(); Net.sendImage(peer, photo); open(View.CHAT); Net.note = L.t("Foto wird gesendet", "Sending photo"); }
                        else { peer = c.id(); open(View.CHAT); }
                    }));
                }
            }
            case CHAT -> {
                rows.add(field(1, first_, L.t("Nachricht...", "Message...")));
                rows.add(new Row("#send", GREEN, () -> {
                    submit();
                    first_ = "";
                    if (Minecraft.getInstance().screen instanceof PhoneScreen s) s.clear();
                }));
                rows.add(new Row("#place", 0xFFE11D48, () -> sendLocation(peer)));
                rows.add(new Row("#call", BLUE, () -> Net.startCall(peer)));
            }
            case SETTINGS -> {
                rows.add(new Row((Net.english() ? "" : "> ") + "Deutsch", GRAY, () -> Net.setEnglish(false)));
                rows.add(new Row((Net.english() ? "> " : "") + "English", GRAY, () -> Net.setEnglish(true)));
                rows.add(new Row(L.t("Website oeffnen", "Open website"), BLUE,
                        () -> ConfirmLinkScreen.confirmLinkNow(Minecraft.getInstance().screen, WEB)));
            }
            case GALLERY -> {
                for (Path p : Photos.list()) rows.add(new Row("", GRAY, () -> { photo = p; photoBack = View.GALLERY; open(View.PHOTO); }));
            }
            case MUSIC -> {
                rows.add(new Row(L.t("Stopp", "Stop"), RED, Music::stop));
                for (Path p : Music.files()) {
                    String n = p.getFileName().toString();
                    rows.add(new Row((Music.playing.equals(n) ? "> " : "") + n, GREEN, () -> Music.mp3(p)));
                }
                for (String n : Music.DISCS)
                    rows.add(new Row((Music.playing.equals(n) ? "> " : "") + n.replace('_', ' '), GRAY, () -> Music.disc(n)));
            }
            case PHOTO -> {
                rows.add(new Row(L.t("Senden", "Send"), GREEN, () -> open(View.SEND)));
                rows.add(new Row(L.t("Loeschen", "Delete"), RED, () -> {
                    Photos.delete(photo);
                    open(View.GALLERY);
                }));
            }
            case LINK -> {
                if (Net.linked()) rows.add(new Row(L.t("Trennen", "Disconnect"), RED, Net::unlink));
                else {
                    rows.add(field(1, first_, L.t("E-Mail...", "Email...")));
                    rows.add(field(2, "*".repeat(second.length()), L.t("Passwort...", "Password...")));
                    rows.add(new Row(L.t("Verbinden", "Connect"), GREEN, Phone::submit));
                }
            }
            default -> {}
        }
        if (view != View.HOME) {
            View back = view == View.CHAT ? View.CHATS : view == View.PHOTO ? photoBack : view == View.SEND ? View.PHOTO : View.HOME;
            rows.add(new Row(L.t("< Zurueck", "< Back"), 0xFF1E293B, () -> open(back)));
        }
        return rows;
    }

    private static String fit(String s, int max) {
        var font = Minecraft.getInstance().font;
        return font.width(s) <= max ? s : font.plainSubstrByWidth(s, max - 6) + "..";
    }

    private static void center(Canvas c, String s, int y, int color) {
        s = fit(s, W - 8);
        c.text(s, (W - Minecraft.getInstance().font.width(s)) / 2, y, color);
    }

    private static void button(Canvas c, Row row, int x, int y, int w) {
        if (HITS.size() == selected) c.rect(x - 1, y - 1, w + 2, 15, 0xFFFFFFFF);
        c.rect(x, y, w, 13, row.color());
        int white = 0xFFFFFFFF, m = x + w / 2;
        boolean person = (view == View.CONTACTS || view == View.CHATS || view == View.PLACE || view == View.SEND)
                && !row.label().startsWith("<") && Net.call == null;
        switch (row.label()) {
            case "#send" -> { // Papierflieger
                for (int i = 0; i < 5; i++) c.rect(m - 5 + i * 2, y + 2 + i, 2, 9 - i * 2, white);
            }
            case "#place" -> {
                c.rect(m - 3, y + 2, 7, 5, white);
                c.rect(m - 1, y + 7, 3, 4, white);
                c.rect(m - 1, y + 3, 3, 3, row.color());
            }
            case "#call" -> { // Hoerer
                c.rect(m - 5, y + 2, 4, 4, white);
                c.rect(m - 3, y + 5, 3, 3, white);
                c.rect(m - 1, y + 7, 3, 3, white);
                c.rect(m + 1, y + 8, 4, 4, white);
            }
            default -> {
                if (person) {
                    String initial = row.label().replace("* ", "");
                    c.rect(x + 1, y + 1, 11, 11, row.label().startsWith("* ") ? 0xFFEF4444 : 0xFF6366F1);
                    if (!initial.isEmpty()) c.text(initial.substring(0, 1).toUpperCase(), x + 4, y + 3, white);
                    c.text(fit(initial, w - 18), x + 15, y + 3, white);
                } else c.text(fit(row.label(), w - 6), x + 3, y + 3, white);
            }
        }
        HITS.add(new Hit(x, y, w, 13, row.action()));
    }

    public static void draw(Canvas c) {
        HITS.clear();
        PICS.clear();
        nav = -1;
        for (int i = 0; i < 11; i++) c.rect(0, i * 16, W, 16, 0xFF0F172A + i * 0x030207);
        c.rect(0, 0, W, 14, 0xFF312E81);
        c.rect(34, 2, 32, 8, 0xFF000000);
        c.text(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), 3, 3, 0xFFFFFFFF);
        c.rect(84, 4, 12, 6, Net.linked() ? 0xFF4ADE80 : 0xFF71717A);

        Net.Call call = Net.call;
        if (call != null) {
            center(c, call.incoming() ? L.t("Anruf von", "Call from") : call.accepted() ? L.t("Im Gespraech", "In call") : L.t("Rufe an...", "Calling..."), 40, 0xFFA5B4FC);
            center(c, call.name(), 54, 0xFFFFFFFF);
            if (call.incoming()) {
                button(c, new Row(L.t("Annehmen", "Accept"), GREEN, () -> { Net.answer(true); openCall(call.url()); }), 14, 100, 72);
                button(c, new Row(L.t("Ablehnen", "Decline"), RED, () -> Net.answer(false)), 14, 120, 72);
            } else {
                button(c, new Row(L.t("Beitreten", "Join"), BLUE, () -> openCall(call.url())), 14, 100, 72);
                button(c, new Row(L.t("Auflegen", "Hang up"), RED, () -> Net.answer(false)), 14, 120, 72);
                if (call.accepted()) button(c, new Row(L.t("Ausblenden", "Hide"), GRAY, () -> Net.call = null), 14, 140, 72);
            }
        } else if (view == View.HOME) {
            var font = Minecraft.getInstance().font;
            for (int i = 0; i < APP_COLORS.length; i++) {
                int x = 12 + (i % 2) * 50, y = 17 + (i / 2) * 39, app = i;
                String label = Net.english() ? APPS_EN[i] : APPS_DE[i];
                if (HITS.size() == selected) c.rect(x - 2, y - 2, 30, 30, 0xFFFFFFFF);
                c.rect(x, y, 26, 26, APP_COLORS[i]);
                symbol(c, i, x, y);
                c.text(label, x + 13 - font.width(label) / 2, y + 29, 0xFFFFFFFF);
                if (i == 1 && Net.anyUnread()) c.rect(x + 21, y - 2, 7, 7, 0xFFEF4444);
                HITS.add(new Hit(x, y, 26, 37, () -> openApp(app)));
            }
        } else {
            body(c);
        }
        if (nav < 0) nav = HITS.size();
        if (selected >= HITS.size()) selected = Math.max(0, HITS.size() - 1);
    }

    private static void openApp(int app) {
        if (app == 2) Handy.startCamera(Minecraft.getInstance());
        else if (!Net.linked() && app != 3 && app != 6 && app != 7) open(View.LINK);
        else open(new View[]{View.CONTACTS, View.CHATS, View.HOME, View.GALLERY, View.PLACE, View.LINK, View.SETTINGS, View.MUSIC}[app]);
    }

    private static void body(Canvas c) {
        String title = switch (view) {
            case CONTACTS -> L.t("Kontakte", "Contacts");
            case CHATS -> "Chats";
            case PLACE -> L.t("Ort senden an", "Send place to");
            case GALLERY -> L.t("Galerie", "Gallery");
            case SEND -> L.t("Foto senden an", "Send photo to");
            case PHOTO -> L.t("Foto", "Photo");
            case SETTINGS -> L.t("Sprache", "Language");
            case LINK -> L.t("Konto", "Account");
            case MUSIC -> L.t("Musik (MP3 reinziehen)", "Music (drop MP3)");
            default -> Net.name(peer);
        };
        c.text(fit(title, W - 8), 4, 18, 0xFFFFFFFF);
        List<Row> rows = rows();
        int visible = view == View.CHAT ? 4 : 7;
        int top = view == View.CHAT ? 104 : view == View.PHOTO ? 120 : view == View.LINK ? 96 : 30;

        if (view == View.CHAT) {
            Net.markRead(peer);
            messages(c);
        } else if (view == View.PHOTO) {
            picture(c, photo, 4, 32, 92, 84);
        } else if (view == View.LINK) {
            String[] lines = Net.linked()
                    ? new String[]{L.t("Verbunden als", "Connected as"), Net.ownName()}
                    : new String[]{L.t("Anmelden mit", "Sign in with"), L.t("deinem Konto", "your account"), L.t("von der Website", "from the website")};
            for (int i = 0; i < lines.length; i++) center(c, lines[i], 40 + i * 12, 0xFFA5B4FC);
        }

        if (view == View.CHAT && rows.size() == 5) {
            button(c, rows.get(0), 4, 112, W - 8);
            for (int i = 1; i < 4; i++) button(c, rows.get(i), 4 + (i - 1) * 32, 130, 28);
            button(c, rows.get(4), 4, 150, W - 8);
        } else if (view == View.GALLERY) {
            gallery(c, rows);
        } else {
            // Ausschnitt nur verschieben, wenn die Auswahl ihn verlaesst
            first = Math.min(first, selected);
            first = Math.max(first, selected - visible + 1);
            first = Math.max(0, Math.min(first, rows.size() - visible));
            for (int i = 0; i < first; i++) HITS.add(new Hit(0, 0, 0, 0, rows.get(i).action()));
            for (int i = first; i < Math.min(rows.size(), first + visible); i++) {
                button(c, rows.get(i), 4, top + (i - first) * 16, W - 8);
            }
            for (int i = first + visible; i < rows.size(); i++) HITS.add(new Hit(0, 0, 0, 0, rows.get(i).action()));
        }
        nav = HITS.size();
        HITS.addAll(PICS); // nur mit der Maus anklickbar
        if (!Net.note.isEmpty()) c.text(fit(Net.note, W - 6), 3, H - 9, 0xFFFDE047);
    }

    private static void picture(Canvas c, Path file, int x, int y, int w, int h) {
        var t = Photos.texture(file);
        if (t == null) { c.rect(x, y, w, h, GRAY); return; }
        int pw = w, ph = Math.max(1, w * t.height() / t.width());
        if (ph > h) { ph = h; pw = Math.max(1, h * t.width() / t.height()); }
        c.image(t.id(), x + (w - pw) / 2, y + (h - ph) / 2, pw, ph);
    }

    /** Vorschaubilder in drei Spalten, darunter "Zurueck". */
    private static void gallery(Canvas c, List<Row> rows) {
        int count = rows.size() - 1, row = Math.min(selected, Math.max(0, count - 1)) / 3;
        first = Math.max(Math.min(first, row), row - 3);
        for (int i = 0; i < count; i++) {
            int x = 4 + (i % 3) * 31, y = 30 + (i / 3 - first) * 30;
            boolean seen = i / 3 >= first && i / 3 < first + 4;
            if (seen) {
                if (HITS.size() == selected) c.rect(x - 1, y - 1, 32, 30, 0xFFFFFFFF);
                c.rect(x, y, 30, 28, 0xFF020617);
                picture(c, Photos.list().get(i), x, y, 30, 28);
            }
            HITS.add(seen ? new Hit(x, y, 30, 28, rows.get(i).action()) : new Hit(0, 0, 0, 0, rows.get(i).action()));
        }
        button(c, rows.get(count), 4, 154, W - 8);
    }

    /** Sprechblasen von unten nach oben, eigene rechts. */
    private static void messages(Canvas c) {
        var font = Minecraft.getInstance().font;
        List<Net.Msg> history = Net.history(peer);
        int y = 109;
        for (int i = history.size() - 1; i >= 0; i--) {
            Net.Msg m = history.get(i);
            List<String> lines = new ArrayList<>();
            String rest = m.text().replace('\n', ' ');
            while (!rest.isEmpty() && lines.size() < 4) {
                String part = font.plainSubstrByWidth(rest, 74);
                if (part.isEmpty()) break;
                int space = part.lastIndexOf(' ');
                if (part.length() < rest.length() && space > 0) part = part.substring(0, space);
                lines.add(part);
                rest = rest.substring(part.length()).stripLeading();
            }
            if (m.image() != null) {
                y -= 36;
                if (y < 28) return;
                int px = m.mine() ? W - 50 : 4;
                Path file = Photos.file(m.image());
                c.rect(px, y, 46, 34, m.mine() ? GREEN : GRAY);
                picture(c, file, px + 2, y + 2, 42, 30);
                PICS.add(new Hit(px, y, 46, 34, () -> { photo = file; photoBack = View.CHAT; open(View.PHOTO); }));
                continue;
            }
            int h = lines.size() * 9 + 3;
            y -= h + 2;
            if (y < 28) return;
            int w = lines.stream().mapToInt(font::width).max().orElse(0) + 6;
            int x = m.mine() ? W - 4 - w : 4;
            c.rect(x, y, w, h, m.mine() ? GREEN : GRAY);
            for (int l = 0; l < lines.size(); l++) c.text(lines.get(l), x + 3, y + 2 + l * 9, 0xFFFFFFFF);
        }
    }

    private static void symbol(Canvas c, int app, int x, int y) {
        int w = 0xFFFFFFFF, b = APP_COLORS[app];
        switch (app) {
            case 0 -> { c.rect(x + 9, y + 5, 8, 8, w); c.rect(x + 6, y + 15, 14, 7, w); }
            case 1 -> { c.rect(x + 5, y + 6, 16, 11, w); c.rect(x + 8, y + 17, 3, 3, w); }
            case 2 -> { c.rect(x + 4, y + 8, 18, 13, w); c.rect(x + 8, y + 5, 6, 3, w); c.rect(x + 9, y + 11, 8, 8, b); }
            case 3 -> { c.rect(x + 5, y + 5, 16, 16, w); c.rect(x + 7, y + 13, 12, 5, b); c.rect(x + 15, y + 7, 3, 3, b); }
            case 4 -> { c.rect(x + 8, y + 4, 10, 10, w); c.rect(x + 11, y + 14, 4, 7, w); c.rect(x + 11, y + 7, 4, 4, b); }
            case 5 -> { c.rect(x + 6, y + 8, 14, 10, w); c.rect(x + 8, y + 11, 3, 3, b); c.rect(x + 15, y + 11, 3, 3, b); }
            default -> { c.rect(x + 7, y + 7, 12, 12, w); c.rect(x + 11, y + 4, 4, 18, w); c.rect(x + 4, y + 11, 18, 4, w); c.rect(x + 11, y + 11, 4, 4, b); }
        }
    }
}
