package dev.anya.themenuworks.layout;

/** Viewport anchor. Offsets are signed reference-canvas units. */
public enum Anchor {
    TOP_LEFT(0, 0), TOP(.5, 0), TOP_RIGHT(1, 0),
    LEFT(0, .5), CENTER(.5, .5), RIGHT(1, .5),
    BOTTOM_LEFT(0, 1), BOTTOM(.5, 1), BOTTOM_RIGHT(1, 1);

    private final double xFactor;
    private final double yFactor;

    Anchor(double xFactor, double yFactor) {
        this.xFactor = xFactor;
        this.yFactor = yFactor;
    }

    public double xFactor() { return xFactor; }
    public double yFactor() { return yFactor; }
}
