package dev.anya.themenuworks.layout;

import java.util.ArrayList;
import java.util.List;

/** Versioned layout document. The demonstration is deliberately not labelled as Unyielding. */
public final class Layout {
    public static final int CURRENT_VERSION = 2;
    public int version = CURRENT_VERSION;
    public Phase phase = Phase.TITLE;
    public String name = "Demonstration layout";
    public List<Element> elements = new ArrayList<>();

    public Layout copy() {
        Layout copy = new Layout();
        copy.version = version;
        copy.phase = phase;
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

    public static Layout demo(Phase phase) {
        if (phase == null) throw new IllegalArgumentException("Layout phase is required");
        return switch (phase) {
            case TITLE -> demo();
            case RESOURCE_LOAD -> resourceLoadingDemo();
            case BOOTSTRAP -> bootstrapDemo();
        };
    }

    /** Early startup uses the same anchored model and original art, with live provider indicators. */
    public static Layout bootstrapDemo() {
        Layout result = resourceLoadingDemo();
        result.phase = Phase.BOOTSTRAP;
        result.name = "Early bootstrap demonstration";
        for (Element element : result.elements) {
            element.id = "bootstrap_" + element.id.substring("loading_".length());
        }
        result.element("bootstrap_title").text = "MENU WORKS EARLY";
        result.element("bootstrap_demo_label").text = "Early bootstrap demonstration";
        return result;
    }

    /** A genuine loading scene binds its indicators to runtime state; no progress is persisted. */
    public static Layout resourceLoadingDemo() {
        Layout result = new Layout();
        result.phase = Phase.RESOURCE_LOAD;
        result.name = "Resource loading demonstration";

        Element background = new Element();
        background.id = "loading_background";
        background.kind = Kind.RECT;
        background.background = true;
        background.locked = true;
        background.width = 640;
        background.height = 360;
        background.color = 0xFF12182B;
        result.elements.add(background);

        Element title = new Element();
        title.id = "loading_title";
        title.kind = Kind.TEXT;
        title.anchor = Anchor.TOP;
        title.y = 58;
        title.width = 280;
        title.height = 28;
        title.text = "The Menu Works";
        title.color = 0xFFE3D9FF;
        result.elements.add(title);

        Element label = new Element();
        label.id = "loading_demo_label";
        label.kind = Kind.TEXT;
        label.anchor = Anchor.TOP;
        label.y = 92;
        label.width = 280;
        label.height = 16;
        label.text = "Resource loading demonstration";
        label.color = 0xFFB7BED9;
        result.elements.add(label);

        Element progress = new Element();
        progress.id = "loading_progress";
        progress.kind = Kind.PROGRESS;
        progress.width = 280;
        progress.height = 16;
        progress.y = 12;
        progress.keepAspect = false;
        progress.color = 0xFFBBA1EA;
        result.elements.add(progress);

        Element status = new Element();
        status.id = "loading_status";
        status.kind = Kind.STATUS;
        status.width = 300;
        status.height = 18;
        status.y = 42;
        status.keepAspect = false;
        status.color = 0xFFD8E1F7;
        result.elements.add(status);

        Element orbit = new Element();
        orbit.id = "loading_orbit";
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
