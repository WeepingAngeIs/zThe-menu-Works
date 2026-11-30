package dev.anya.themenuworks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.neoforge.client.gui.ModListScreen;
import java.util.*;

/** Reuses Minecraft's callbacks and account eligibility checks, including the multiplayer warning. */
final class MenuActions {
    private final TitleScreen original;
    private final Map<String, Button> buttons = new HashMap<>();
    MenuActions(Minecraft mc, int width, int height) {
        original = new TitleScreen();
        original.init(mc, width, height);
        for (var child : original.children()) if (child instanceof Button button && button.getMessage().getContents() instanceof TranslatableContents text) {
            String action = switch (text.getKey()) {
                case "menu.singleplayer" -> "singleplayer";
                case "menu.multiplayer" -> "multiplayer";
                case "menu.online" -> "realms";
                case "menu.options" -> "options";
                case "menu.quit" -> "quit";
                case "options.language", "narrator.button.language" -> "language";
                case "options.accessibility", "narrator.button.accessibility" -> "accessibility";
                default -> "";
            };
            if (!action.isBlank()) buttons.put(action, button);
        }
    }
    boolean enabled(String action) {
        if (action.equals("mods") || action.startsWith("url:https://")) return true;
        return buttons.containsKey(action) && buttons.get(action).active;
    }
    boolean hasRequiredActions() {
        return buttons.keySet().containsAll(Set.of("singleplayer", "multiplayer", "options", "quit"));
    }
    void invoke(String action, Screen parent) {
        if (!enabled(action)) return;
        if (action.equals("mods")) Minecraft.getInstance().setScreen(new ModListScreen(parent));
        else if (action.startsWith("url:https://")) ConfirmLinkScreen.confirmLinkNow(parent, action.substring(4), false);
        else buttons.get(action).onPress();
    }
}
