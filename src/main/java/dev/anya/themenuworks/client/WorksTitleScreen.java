package dev.anya.themenuworks.client;

import dev.anya.themenuworks.layout.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public final class WorksTitleScreen extends Screen {
    final ClientRuntime runtime;
    final Layout layout;
    Map<String, Resolved> positions = Map.of();
    private MenuActions actions;

    WorksTitleScreen(ClientRuntime runtime) {
        super(Component.literal("The Menu Works"));
        this.runtime = runtime;
        this.layout = runtime.layout().copy();
    }
    @Override protected void init() {
        chrome.clear();
        positions = LayoutGeometry.resolve(layout, width, height);
        actions = new MenuActions(minecraft, width, height);
        if (!actions.hasRequiredActions()) {
            runtime.fail("The vanilla title actions are unavailable. Keeping vanilla controls.", null);
            return;
        }
        if (LayoutGeometry.buttonsOverlap(layout, width, height)) {
            runtime.fail("Buttons overlap at this window size. Edit the layout or use vanilla.", null);
            return;
        }
        for (Element e : layout.elements) if (e.kind == Kind.BUTTON && e.visible) {
            Resolved r = positions.get(e.id);
            if (r.visible()) addRenderableWidget(new ElementButton(e, r));
        }
        addChrome("Edit", 43, runtime::openEditor, false);
        addChrome("Vanilla", 51, runtime::showVanilla, false);
        if (actions.enabled("language")) addChrome("Language", 61, () -> actions.invoke("language", this), true);
        if (actions.enabled("accessibility")) addChrome("Access", 47, () -> actions.invoke("accessibility", this), true);
    }
    private final List<Rect> chrome = new ArrayList<>();
    private void addChrome(String label, int w, Runnable action, boolean bottomFirst) {
        int top = OwnControlSafeArea.topInset() + 5;
        int[] ys = bottomFirst ? new int[]{height-19, top} : new int[]{top, height-19};
        for (int y : ys) for (int x : new int[]{width-w-5, 5, width/2-w/2, width/2-w-6, width/2+6}) {
            Rect candidate = new Rect(x, y, w, 14);
            boolean occupied = chrome.stream().anyMatch(candidate::intersects)
                    || layout.elements.stream().filter(e -> !e.background && e.visible).map(e -> positions.get(e.id))
                    .filter(Objects::nonNull).filter(Resolved::visible).anyMatch(r -> candidate.intersects(r.bounds()));
            if (!occupied) {
                chrome.add(candidate);
                addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x,y,w,14).build());
                return;
            }
        }
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        try {
            SceneRenderer.backdrop(g, width, height);
            SceneRenderer.decorations(g, layout, positions, runtime.textures());
            super.render(g, mouseX, mouseY, partialTick);
        } catch (RuntimeException error) { runtime.fail("Menu rendering failed; vanilla is available.", error); }
    }
    @Override public void renderBackground(GuiGraphics g, int x, int y, float partialTick) { }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_F8) { runtime.openEditor(); return true; }
        if (key == GLFW.GLFW_KEY_F6) { runtime.showVanilla(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    final class ElementButton extends AbstractButton {
        final Element element;
        final Resolved resolved;
        ElementButton(Element element, Resolved r) {
            super((int) r.bounds().x(), (int) r.bounds().y(), Math.max(1, (int) Math.ceil(r.bounds().width())),
                    Math.max(1, (int) Math.ceil(r.bounds().height())), Component.literal(element.text.isBlank() && element.action.startsWith("url:") ? (element.action.startsWith("url:https://discord.com/")?"Discord":"Open link") : element.text));
            this.element = element; this.resolved = r;
            active = actions.enabled(element.action);
            if (element.text.isBlank()) setTooltip(Tooltip.create(getMessage()));
        }
        @Override public void onPress() { actions.invoke(element.action, WorksTitleScreen.this); }
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
        @Override protected boolean clicked(double x, double y) { return active && visible && resolved.contains(x, y); }
        @Override public boolean isMouseOver(double x, double y) { return visible && resolved.contains(x, y); }
        @Override protected void renderWidget(GuiGraphics g, int x, int y, float delta) {
            SceneRenderer.draw(g, element, resolved, runtime.textures(), isHoveredOrFocused(), active);
        }
    }
}
