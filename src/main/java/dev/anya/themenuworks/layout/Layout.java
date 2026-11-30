package dev.anya.themenuworks.layout;

import java.util.ArrayList;
import java.util.List;

/** Versioned layout document. The demonstration is deliberately not labelled as Unyielding. */
public final class Layout {
    public static final int CURRENT_VERSION = 1;
    public int version = CURRENT_VERSION;
    public String name = "Demonstration layout";
    public List<Element> elements = new ArrayList<>();

    public Layout copy() {
        Layout copy = new Layout();
        copy.version = version;
        copy.name = name;
        copy.elements = new ArrayList<>(elements.size());
        for (Element element : elements) copy.elements.add(element.copy());
        return copy;
    }

    public Element element(String id) {
        for (Element element : elements) if (element.id.equals(id)) return element;
        return null;
    }

    public static Layout demo() {
        Layout result = new Layout();

        Element panel = new Element();
        panel.id = "demo_background";
        panel.kind = Kind.RECT;
        panel.background = true;
        panel.locked = true;
        panel.width = 640;
        panel.height = 360;
        panel.color = 0xFF12182B;
        result.elements.add(panel);

        Element title = new Element();
        title.id = "demo_title";
        title.kind = Kind.TEXT;
        title.anchor = Anchor.TOP;
        title.y = 48;
        title.width = 260;
        title.height = 24;
        title.text = "The Menu Works";
        title.color = 0xFFE3D9FF;
        result.elements.add(title);

        Element caption = new Element();
        caption.id = "demo_label";
        caption.kind = Kind.TEXT;
        caption.anchor = Anchor.TOP;
        caption.y = 78;
        caption.width = 280;
        caption.height = 14;
        caption.text = "Demonstration layout - your assets go here";
        caption.color = 0xFFB7BED9;
        result.elements.add(caption);

        String[] actions = {"singleplayer", "multiplayer", "realms", "mods", "options", "quit"};
        String[] labels = {"Singleplayer", "Multiplayer", "Minecraft Realms", "Mods", "Options", "Quit Game"};
        for (int index = 0; index < actions.length; index++) {
            Element button = new Element();
            button.id = "button_" + actions[index];
            button.kind = Kind.BUTTON;
            button.x = 0;
            button.y = -40 + index * 24;
            button.width = 200;
            button.height = 20;
            button.text = labels[index];
            button.action = actions[index];
            button.keepAspect = false;
            result.elements.add(button);
        }

        Element orbit = new Element();
        orbit.id = "demo_orbit";
        orbit.kind = Kind.IMAGE;
        orbit.anchor = Anchor.BOTTOM_RIGHT;
        orbit.x = -16;
        orbit.y = -16;
        orbit.width = 72;
        orbit.height = 72;
        orbit.asset = "builtin:orbit.gif";
        result.elements.add(orbit);
        return result;
    }
}
