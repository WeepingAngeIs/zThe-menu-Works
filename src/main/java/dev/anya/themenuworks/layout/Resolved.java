package dev.anya.themenuworks.layout;

/** Resolved dimensions are GUI units, before drawing the element around its own centre. */
public record Resolved(double centerX, double centerY, double width, double height,
                       double rotation, Rect bounds, boolean visible) {
    public boolean contains(double x, double y) {
        if (!visible || !bounds.contains(x, y)) return false;
        double radians = Math.toRadians(-rotation);
        double dx = x - centerX;
        double dy = y - centerY;
        double localX = dx * Math.cos(radians) - dy * Math.sin(radians);
        double localY = dx * Math.sin(radians) + dy * Math.cos(radians);
        return Math.abs(localX) <= width / 2 + 1e-7 && Math.abs(localY) <= height / 2 + 1e-7;
    }

    public Resolved hidden() {
        return new Resolved(centerX, centerY, width, height, rotation, bounds, false);
    }
}
