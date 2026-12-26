package de.taschenhandy;

import net.minecraft.resources.Identifier;

/** Zeichenflaeche des Handys (100 x 176), einmal in 2D und einmal in 3D umgesetzt. */
public interface Canvas {
    void rect(int x, int y, int w, int h, int color);
    void text(String text, int x, int y, int color);
    void image(Identifier id, int x, int y, int w, int h);
}
