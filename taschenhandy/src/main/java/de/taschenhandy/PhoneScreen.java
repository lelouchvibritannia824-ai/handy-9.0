package de.taschenhandy;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/** Das grosse Handy in der Mitte, mit Mauszeiger bedienbar. */
public class PhoneScreen extends Screen {
    private EditBox text, code;
    private Phone.View built;
    private boolean builtLinked;
    private float scale = 1;
    private int left, top;

    public PhoneScreen() {
        super(Component.literal("Taschenhandy"));
    }

    @Override
    protected void init() {
        scale = Math.min(1.5f, (height - 60) / (float) (Phone.H + 8));
        left = Math.round((width - Phone.W * scale) / 2);
        top = 6;
        built = Phone.view;
        builtLinked = Net.linked();
        text = code = null;
        if (Phone.view == Phone.View.CHAT) {
            text = field(400, Phone.first_);
        } else if (Phone.view == Phone.View.LINK && !Net.linked()) {
            text = field(200, Phone.first_);
            code = field(72, Phone.second);
        }
    }

    /** Unsichtbar: nimmt nur die Tasten an, gezeichnet wird das Feld auf dem Handy. */
    private EditBox field(int max, String value) {
        EditBox box = new EditBox(font, -1000, -1000, 180, 16, Component.empty());
        box.setMaxLength(max);
        box.setValue(value);
        addWidget(box);
        return box;
    }

    public void focus(int n) {
        if (built != Phone.view) rebuildWidgets();
        setFocused(n == 2 ? code : text);
    }

    public void clear() {
        if (text != null) text.setValue("");
    }

    @Override
    public void onFilesDrop(java.util.List<java.nio.file.Path> files) {
        Music.add(files);
    }

    @Override
    public void removed() {
        Phone.focus = 0;
        super.removed();
    }

    /** Solange getippt wird, laeuft man nicht. */
    public boolean isTyping() {
        return text != null && text.isFocused() || code != null && code.isFocused();
    }

    private void sync() {
        if (text != null) Phone.first_ = text.getValue();
        if (code != null) Phone.second = code.getValue();
        Phone.focus = text != null && text.isFocused() ? 1 : code != null && code.isFocused() ? 2 : 0;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (isTyping() && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            sync();
            Phone.submit();
            if (Phone.view == Phone.View.CHAT) text.setValue("");
            return true;
        }
        if (!isTyping() && TaschenhandyClient.open.matches(event)) {
            Handy.cycle(minecraft);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double x = (event.x() - left) / scale, y = (event.y() - top) / scale;
            for (Phone.Hit h : Phone.hits()) {
                if (x >= h.x() && x < h.x() + h.w() && y >= h.y() && y < h.y() + h.h()) {
                    setFocused(null);
                    h.action().run();
                    return true;
                }
            }
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        setFocused(null);
        return false;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
        for (int i = 0; i < Phone.hits().size(); i++) {
            Phone.Hit h = Phone.hits().get(i);
            if (x >= h.x() && x < h.x() + h.w() && y >= h.y() && y < h.y() + h.h()) Phone.selected = i;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) Phone.scroll(scrollY > 0 ? -1 : 1);
        return true;
    }

    @Override
    public void onClose() { // Esc: zurueck zum kleinen Handy
        Handy.mode = Handy.Mode.SMALL;
        super.onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (built != Phone.view || builtLinked != Net.linked()) rebuildWidgets();
        g.pose().pushMatrix();
        g.pose().translate(left, top);
        g.pose().scale(scale, scale);
        g.fill(-5, -5, Phone.W + 5, Phone.H + 5, 0xFF52525B);
        g.fill(-4, -4, Phone.W + 4, Phone.H + 4, 0xFF09090B);
        sync();
        Phone.draw(new Canvas() {
            public void rect(int x, int y, int w, int h, int color) { g.fill(x, y, x + w, y + h, color); }
            public void text(String s, int x, int y, int color) { g.drawString(font, s, x, y, color, false); }
            public void image(Identifier id, int x, int y, int w, int h) {
                g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, w, h, w, h);
            }
        });
        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
