package dev.meow.alchemy.client.gui;

import java.util.List;
import net.minecraft.client.renderer.Rect2i;

/** A screen that draws outside its frame (tabs on the left, the note on the right): recipe viewers keep clear of these. */
public interface ExtraAreas {
    List<Rect2i> extraAreas();
}
