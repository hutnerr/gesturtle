package com.gesturtle.ui.components;

/**
 * The corner radius scale, for the few shapes that are rounded in Java
 * rather than CSS: clip rectangles that round a picture's own corners.
 *
 * style.css uses the same steps (see its header). CSS can't read these, so
 * the two are kept in step by hand; the point of having names here is that a
 * new clip picks a step instead of a number that is nearly but not quite one,
 * which is how the app ended up with corners of 6, 8, 9, 11, 12 and 16.
 */
public final class Radius {
    /** Cards, tiles, dialogs, panels. */
    public static final double SURFACE = 14;
    /** Buttons, inputs, segmented tracks. */
    public static final double CONTROL = 10;
    /** Shapes inside a surface or control: segments, cells, a thumbnail inside its tile. */
    public static final double INNER = 7;

    private Radius() {
    }

    /** Rectangle arcs are diameters, so a clip with this radius takes twice it. */
    public static double arc(double radius) {
        return radius * 2;
    }
}
