package dev.anya.themenuworks.layout;

/** Human-editable Gson model. All positions and sizes use a 640 by 360 reference canvas. */
public final class Element {
    public String id = "element";
    public Kind kind = Kind.IMAGE;
    public Anchor anchor = Anchor.CENTER;
    public double x;
    public double y;
    public double width = 64;
    public double height = 64;
    public double rotation;
    public boolean visible = true;
    public boolean locked;
    public boolean keepAspect = true;
    /** A background draws behind buttons and is exempt from decorative collision fitting. */
    public boolean background;
    public String asset = "";
    public String hoverAsset = "";
    public String text = "";
    public String action = "";
    /** Straight ARGB; -1 is opaque white. */
    public int color = 0xFFFFFFFF;

    public Element copy() {
        Element copy = new Element();
        copy.id = id;
        copy.kind = kind;
        copy.anchor = anchor;
        copy.x = x;
        copy.y = y;
        copy.width = width;
        copy.height = height;
        copy.rotation = rotation;
        copy.visible = visible;
        copy.locked = locked;
        copy.keepAspect = keepAspect;
        copy.background = background;
        copy.asset = asset;
        copy.hoverAsset = hoverAsset;
        copy.text = text;
        copy.action = action;
        copy.color = color;
        return copy;
    }
}
