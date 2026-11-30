package dev.anya.themenuworks.layout;

public record Rect(double x, double y, double width, double height) {
    public double right() { return x + width; }
    public double bottom() { return y + height; }
    public double centerX() { return x + width / 2; }
    public double centerY() { return y + height / 2; }

    public boolean contains(double pointX, double pointY) {
        return pointX >= x && pointX <= right() && pointY >= y && pointY <= bottom();
    }

    public boolean contains(Rect other) {
        return other.x >= x - 1e-7 && other.y >= y - 1e-7
                && other.right() <= right() + 1e-7 && other.bottom() <= bottom() + 1e-7;
    }

    /** Touching edges do not overlap. */
    public boolean intersects(Rect other) {
        return x < other.right() - 1e-7 && right() > other.x + 1e-7
                && y < other.bottom() - 1e-7 && bottom() > other.y + 1e-7;
    }

    public Rect expanded(double amount) {
        return new Rect(x - amount, y - amount, width + 2 * amount, height + 2 * amount);
    }
}
