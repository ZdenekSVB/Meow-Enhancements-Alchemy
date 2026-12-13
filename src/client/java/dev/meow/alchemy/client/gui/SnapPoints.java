package dev.meow.alchemy.client.gui;

import java.util.List;

/**
 * Places on a screen that are clicked but are not slots or widgets (tabs, plan sockets, drawn buttons, book rows).
 * Controlify stops its virtual cursor on them like on slots (POP P8-A); each point is {x, y} in screen pixels.
 */
public interface SnapPoints {
    List<int[]> snapPoints();

    /** The tabs drawn by {@link StoneGui} on the left of a screen. */
    static void tabs(List<int[]> points, int leftPos, int topPos, int count) {
        int x = leftPos - StoneGui.tabWidth(leftPos) / 2 - 1;
        for (int i = 0; i < count; i++) points.add(new int[] {x, StoneGui.tabY(topPos, i) + StoneGui.TAB_H / 2});
    }
}
