package dev.anya.themenuworks.client;

import dev.anya.themenuworks.importer.UnyieldingImport;
import dev.anya.themenuworks.layout.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Direct manipulation editor. All gestures operate in the same anchored viewport as the title. */
public final class EditorScreen extends Screen {
    private enum Tool { MOVE, ROTATE }
    private final ClientRuntime runtime;
    private final UndoHistory history = new UndoHistory(64);
    private Layout draft;
    private String selected;
    private Tool tool = Tool.MOVE;
    private boolean snap = true, preview, dirty, busy;
    private String message = "Click to select · drag to move · corners resize · R rotates";
    private Map<String, Resolved> positions = Map.of();
    private AssetBatch pending;
    private SceneTextures textures;
    private long textureStart;
    private int safeTop, toolbarBottom, toolbarX, toolbarY, dragHandle = -1;
    private double canvasScale = 1, canvasX, canvasY;
    private double startMouseX, startMouseY, startRotation;
    private Resolved dragResolved;
    private boolean dragging, gestureRecorded;

    EditorScreen(ClientRuntime runtime, Layout layout) {
        super(Component.literal("Menu Works layout editor"));
        this.runtime = runtime; this.draft = layout;
        if (layout.phase == Phase.BOOTSTRAP) message = runtime.bootstrapStatus();
        history.reset(layout);
        requestAssets();
    }
    Layout draft() { return draft; }
    String selectedId() { return selected; }
    Map<String, Resolved> positions() { return positions; }
    boolean preview() { return preview; }
    boolean assetsReady() { return pending==null && textures!=null && textures.ready(); }
    double[] screenPoint(double x, double y) { return new double[]{canvasX + x * canvasScale, canvasY + y * canvasScale}; }
    private double logicalX(double x) { return (x - canvasX) / canvasScale; }
    private double logicalY(double y) { return (y - canvasY) / canvasScale; }

    @Override protected void init() {
        safeTop = OwnControlSafeArea.topInset();
        if (preview) {
            toolbarBottom = 0; canvasScale = 1; canvasX = 0; canvasY = 0;
            positions = LayoutGeometry.resolve(draft, width, height);
            return;
        }
        toolbarX = 5; toolbarY = safeTop + 18;
        toolButton("Move", 39, () -> { tool = Tool.MOVE; rebuildWidgets(); }, "Drag the selected element (G)");
        toolButton("Rotate", 44, () -> { tool = Tool.ROTATE; rebuildWidgets(); }, "Drag around its centre (R). Shift: 15° steps");
        toolButton(snap ? "Snap on" : "Snap off", 52, () -> { snap = !snap; rebuildWidgets(); }, "Snap movement to a four-unit grid (S)");
        toolButton("Undo", 38, this::undo, "Undo (Ctrl+Z). Redo: Ctrl+Y");
        toolButton("Preview", 50, this::togglePreview, "Preview without editing guides (P). Escape returns");
        toolButton("Save", 36, this::save, draft.phase == Phase.BOOTSTRAP ? "Save for next launch (Ctrl+S)" : "Validate, save and apply (Ctrl+S)");
        toolButton("Add", 32, () -> minecraft.setScreen(new ChoiceScreen("Add element", draft.phase == Phase.TITLE ? List.of("Image / GIF", "Text", "Button", "Rectangle") : List.of("Image / GIF", "Text", "Progress", "Rectangle", "Status"), this::addElement)), "Add a new element");
        toolButton("More", 37, this::more, "Choose screen, layers, duplicate, delete, demonstration, help");
        toolbarBottom = toolbarY + 21;
        canvasScale = Math.max(.1, Math.min((width - 12.0) / width, (height - toolbarBottom - 44.0) / height));
        canvasX = (width - width * canvasScale) / 2;
        canvasY = toolbarBottom + 3;
        positions = LayoutGeometry.resolve(draft, width, height);
        Element current = current();
        if (current != null) {
            int y = height - 37;
            addSmall("Details", 5, y, 49, () -> minecraft.setScreen(new DetailsScreen(current.id)));
            addSmall("Anchor", 58, y, 48, () -> minecraft.setScreen(new AnchorScreen()));
            addSmall(current.locked ? "Unlock" : "Lock", 110, y, 46, () -> change(e -> e.locked = !e.locked));
            addSmall(current.keepAspect ? "Ratio on" : "Ratio off", 160, y, 58, () -> change(e -> e.keepAspect = !e.keepAspect));
        }
    }
    private void toolButton(String label, int size, Runnable action, String tip) {
        if (toolbarX + size > width - 4) { toolbarX = 5; toolbarY += 21; }
        Button b = addSmall(label, toolbarX, toolbarY, size, action);
        b.setTooltip(Tooltip.create(Component.literal(tip)));
        toolbarX += size + 3;
    }
    private Button addSmall(String label, int x, int y, int w, Runnable action) {
        Button b = Button.builder(Component.literal(label), ignored -> { if (!busy) action.run(); }).bounds(x, y, w, 18).build();
        addRenderableWidget(b); return b;
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0xFF101322);
        positions = LayoutGeometry.resolve(draft, width, height);
        g.pose().pushPose();
        try {
            g.pose().translate(canvasX, canvasY, 0); g.pose().scale((float) canvasScale, (float) canvasScale, 1);
            SceneRenderer.backdrop(g, width, height);
            SceneRenderer.backgrounds(g, draft, positions, textures);
            if (!preview && snap) {
                double step = 20 * LayoutGeometry.scale(width, height);
                for (double x = step; x < width; x += step) g.vLine((int)x, 0, height, 0x144DDDDD);
                for (double y = step; y < height; y += step) g.hLine(0, width, (int)y, 0x144DDDDD);
            }
            if(draft.phase != Phase.TITLE) LoadingVisuals.foreground(g, draft, positions, textures, .42f, "Preview example - 42%");
            else {
                SceneRenderer.foregrounds(g, draft, positions, textures);
                for (Element e : draft.elements) if (e.kind == Kind.BUTTON) SceneRenderer.draw(g, e, positions.get(e.id), textures, false, true);
            }
        } finally { g.pose().popPose(); }
        if (preview) {
            g.fill(4, safeTop + 4, Math.min(width - 4, 214), safeTop + 18, 0xB5101322);
            g.drawString(font, draft.phase == Phase.TITLE ? "Preview · Escape to edit" : "Preview example · Escape to edit", 8, safeTop + 7, 0xFFE6E2F8, false);
            return;
        }
        Resolved r = positions.get(selected);
        if (r != null && r.visible()) {
            double[] p = screenPoint(r.bounds().x(), r.bounds().y());
            g.renderOutline((int)p[0], (int)p[1], (int)Math.ceil(r.bounds().width()*canvasScale), (int)Math.ceil(r.bounds().height()*canvasScale), 0xFFF5CDFF);
            for (int i = 0; i < 4; i++) {
                double[] h = handlePoint(i);
                g.fill((int)h[0]-3, (int)h[1]-3, (int)h[0]+4, (int)h[1]+4, 0xFFF2DAFF);
            }
            Element e = current();
            double ax = e.anchor.xFactor() * width, ay = e.anchor.yFactor() * height;
            double[] anchor = screenPoint(ax, ay);
            g.fill((int)anchor[0]-3, (int)anchor[1]-3, (int)anchor[0]+4, (int)anchor[1]+4, 0xFF82DBDC);
        }
        g.fill(0, 0, width, toolbarBottom, 0xF31A1D31);
        g.fill(0, height - 40, width, height, 0xF31A1D31);
        String phaseLabel = switch (draft.phase) { case TITLE -> "Menu Works"; case RESOURCE_LOAD -> "Loading"; case BOOTSTRAP -> "Bootstrap"; };
        String heading = phaseLabel + " · " + (tool == Tool.ROTATE ? "Rotate" : "Move") + (dirty ? " · unsaved" : "");
        g.drawString(font, heading, 6, safeTop + 5, 0xFFE6DCF8, false);
        super.render(g, mx, my, delta);
        String footer = current() == null ? message : current().id + " · " + current().anchor.name().toLowerCase(Locale.ROOT).replace('_', ' ') + (current().locked ? " · locked" : "");
        if (busy || message.startsWith("Could") || message.startsWith("Saved") || message.startsWith("Asset")) footer = message;
        g.drawString(font, font.plainSubstrByWidth(footer, width - 10), 5, height - 13, 0xFFBAC5E8, false);
        if (LayoutGeometry.controlsOverlap(draft, width, height)) g.drawString(font, "Controls overlap: move them apart before saving", 6, toolbarBottom + 4, 0xFFFFAEAE, true);
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float d) { }

    @Override public void tick() {
        try {
            if (pending != null && pending.ready.isDone()) {
                pending.ready.join(); textures = new SceneTextures(pending); pending = null;
                textureStart = System.nanoTime();
            }
            if (textures != null) {
                if (textures.ready()) textures.animate();
                else if (System.nanoTime() - textureStart > 8_000_000_000L) throw new IllegalStateException("Texture preparation timed out");
                else textures.prepareStep();
            }
        } catch (RuntimeException error) {
            closeAssets(); message = "Asset failed: choose a valid local image. Save keeps vanilla usable.";
        }
    }
    private void requestAssets() {
        closeAssets(); pending = new AssetBatch(runtime.loader, draft);
    }
    private void closeAssets() {
        if (textures != null) { textures.close(); textures = null; }
        if (pending != null) { pending.close(); pending = null; }
    }
    private Element current() { return selected == null ? null : draft.element(selected); }
    private void record() { history.record(draft); dirty = true; }
    private void change(Consumer<Element> edit) {
        if (current() == null) return; record(); edit.accept(current()); rebuildWidgets();
    }
    private void undo() { draft = history.undo(draft); dirty = true; requestAssets(); rebuildWidgets(); }
    private void redo() { draft = history.redo(draft); dirty = true; requestAssets(); rebuildWidgets(); }

    double[] handlePoint(int corner) {
        Resolved r = positions.get(selected);
        if (r == null) return new double[]{-1000, -1000};
        double x = (corner == 0 || corner == 3 ? -1 : 1) * r.width() / 2;
        double y = (corner < 2 ? -1 : 1) * r.height() / 2;
        double a = Math.toRadians(r.rotation());
        return screenPoint(r.centerX() + x*Math.cos(a)-y*Math.sin(a), r.centerY()+x*Math.sin(a)+y*Math.cos(a));
    }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (preview) return true;
        if (super.mouseClicked(mx, my, button)) return true;
        if (busy || button != 0 || my < toolbarBottom || my > height-40) return false;
        double x = logicalX(mx), y = logicalY(my);
        dragHandle = -1;
        if (current() != null && !current().locked) for (int i=0;i<4;i++) {
            double[] p=handlePoint(i); if (Math.hypot(mx-p[0],my-p[1]) < 7) { dragHandle=i; break; }
        }
        if (dragHandle < 0) {
            String previousSelection=selected;
            selected = null;
            for (int i=draft.elements.size()-1;i>=0;i--) {
                Element e=draft.elements.get(i); Resolved r=positions.get(e.id);
                if (r!=null && r.contains(x,y) && !e.background) { selected=e.id; break; }
            }
            if(selected==null && previousSelection!=null) {
                Element previous=draft.element(previousSelection);Resolved previousBounds=positions.get(previousSelection);
                if(previous!=null && previous.background && !previous.locked && previousBounds!=null && previousBounds.contains(x,y))selected=previousSelection;
            }
            if (selected == null) { rebuildWidgets(); return true; }
        }
        Element e=current();
        if (e!=null && !e.locked) {
            dragging=true;gestureRecorded=false; dragResolved=positions.get(e.id);
            startMouseX=x; startMouseY=y; startRotation=e.rotation;
        }
        rebuildWidgets(); clearFocus();
        return true;
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy) {
        if (!dragging || current()==null || busy || preview) return super.mouseDragged(mx,my,button,dx,dy);
        Element e=current(); double x=logicalX(mx),y=logicalY(my);
        if(!gestureRecorded){if(Math.hypot(x-startMouseX,y-startMouseY)<.01)return true;record();gestureRecorded=true;}
        if (dragHandle>=0) {
            double a=Math.toRadians(-dragResolved.rotation());
            double rx=(x-dragResolved.centerX())*Math.cos(a)-(y-dragResolved.centerY())*Math.sin(a);
            double ry=(x-dragResolved.centerX())*Math.sin(a)+(y-dragResolved.centerY())*Math.cos(a);
            int signX=dragHandle==0||dragHandle==3?-1:1,signY=dragHandle<2?-1:1;
            double fixedX=-signX*dragResolved.width()/2,fixedY=-signY*dragResolved.height()/2;
            double nw=Math.max(4,signX*(rx-fixedX)), nh=Math.max(4,signY*(ry-fixedY));
            if(e.keepAspect && !hasAltDown()) { double f=Math.max(nw/dragResolved.width(),nh/dragResolved.height()); nw=dragResolved.width()*f;nh=dragResolved.height()*f; }
            if(hasAltDown()) e.keepAspect=false;
            LayoutGeometry.resizeTo(e,nw,nh,width,height);
            nw=e.width*LayoutGeometry.scale(width,height);nh=e.height*LayoutGeometry.scale(width,height);
            double cx=fixedX+signX*nw/2,cy=fixedY+signY*nh/2,positive=Math.toRadians(dragResolved.rotation());
            double centerX=dragResolved.centerX()+cx*Math.cos(positive)-cy*Math.sin(positive);
            double centerY=dragResolved.centerY()+cx*Math.sin(positive)+cy*Math.cos(positive);
            LayoutGeometry.moveTo(e,LayoutGeometry.resolve(e,width,height),centerX,centerY,width,height);
        } else if(tool==Tool.ROTATE) {
            double a0=Math.atan2(startMouseY-dragResolved.centerY(),startMouseX-dragResolved.centerX());
            double a1=Math.atan2(y-dragResolved.centerY(),x-dragResolved.centerX());
            e.rotation=startRotation+Math.toDegrees(a1-a0);
            if(hasShiftDown()) e.rotation=Math.rint(e.rotation/15)*15;
            e.rotation=((e.rotation%360)+360)%360;
        } else {
            double nx=dragResolved.centerX()+x-startMouseX,ny=dragResolved.centerY()+y-startMouseY;
            LayoutGeometry.moveTo(e,dragResolved,nx,ny,width,height);
            if(snap && !hasAltDown()) { e.x=Math.rint(e.x/4)*4;e.y=Math.rint(e.y/4)*4; }
        }
        positions=LayoutGeometry.resolve(draft,width,height);
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        boolean was=dragging;dragging=false;dragHandle=-1;
        return was || super.mouseReleased(x,y,button);
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(preview) { if(key==GLFW.GLFW_KEY_ESCAPE || key==GLFW.GLFW_KEY_P) togglePreview();return true; }
        if(busy) return true;
        boolean ctrl=(mods&GLFW.GLFW_MOD_CONTROL)!=0;
        if(ctrl && key==GLFW.GLFW_KEY_S) { save();return true; }
        if(ctrl && key==GLFW.GLFW_KEY_Z) { if((mods&GLFW.GLFW_MOD_SHIFT)!=0) redo();else undo();return true; }
        if(ctrl && key==GLFW.GLFW_KEY_Y) { redo();return true; }
        if(key==GLFW.GLFW_KEY_R) { tool=tool==Tool.ROTATE?Tool.MOVE:Tool.ROTATE;rebuildWidgets();return true; }
        if(key==GLFW.GLFW_KEY_G) {tool=Tool.MOVE;rebuildWidgets();return true;}
        if(key==GLFW.GLFW_KEY_S) {snap=!snap;rebuildWidgets();return true;}
        if(key==GLFW.GLFW_KEY_P) {togglePreview();return true;}
        if(key==GLFW.GLFW_KEY_TAB && ctrl) {cycleSelection();return true;}
        if(current()!=null && getFocused()==null && !current().locked) {
            int step=(mods&GLFW.GLFW_MOD_SHIFT)!=0?10:1;
            if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT||key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_DOWN) {
                record();int sign=(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_UP)?-1:1;
                if(tool==Tool.ROTATE)current().rotation=(current().rotation+sign*((mods&GLFW.GLFW_MOD_SHIFT)!=0?15:1)+360)%360;
                else if((mods&GLFW.GLFW_MOD_ALT)!=0){
                    Element e=current();double factor=Math.max(.1,(e.width+sign*step)/e.width),scale=LayoutGeometry.scale(width,height);
                    LayoutGeometry.resizeTo(e,e.width*factor*scale,e.height*factor*scale,width,height);
                }
                else {current().x+=key==GLFW.GLFW_KEY_LEFT?-step:key==GLFW.GLFW_KEY_RIGHT?step:0;
                    current().y+=key==GLFW.GLFW_KEY_UP?-step:key==GLFW.GLFW_KEY_DOWN?step:0;}return true;
            }
        }
        return super.keyPressed(key,scan,mods);
    }
    private void cycleSelection() {
        if(draft.elements.isEmpty()) {selected=null;return;}
        int i=-1;for(int j=0;j<draft.elements.size();j++)if(draft.elements.get(j).id.equals(selected)){i=j;break;}
        selected=draft.elements.get((i+1)%draft.elements.size()).id;rebuildWidgets();clearFocus();
    }
    private void togglePreview() { preview=!preview;rebuildWidgets(); }
    private void save() {
        if(pending!=null || textures==null || !textures.ready()) { message="Could not save: wait for valid images to finish loading."; return; }
        try {
            LayoutIO.validate(draft);
            if(LayoutGeometry.controlsOverlap(draft,width,height))throw new IllegalArgumentException("Controls overlap; move them apart first");
        }catch(IllegalArgumentException e){message="Could not save: "+e.getMessage();return;}
        if(runtime.fancyMenuPresent() && draft.phase != Phase.BOOTSTRAP) {
            minecraft.setScreen(new ConfirmScreen(yes->{
                if(yes)doSave();else minecraft.setScreen(this);
            },Component.literal(draft.phase == Phase.TITLE ? "Use this title screen?" : "Use this resource loading screen?"),Component.literal(draft.phase == Phase.TITLE ? "FancyMenu is installed. This enables Menu Works for the title only. Keep FancyMenu for its other screens; its global music setting is unchanged." : "This enables Menu Works for resource loading. The bootstrap window and existing music settings stay as configured. Keep the Drippy components installed.")));
        }else doSave();
    }
    private void doSave() {
        busy=true;message="Saving layout…";Layout snapshot=draft.copy();
        runtime.save(snapshot).whenComplete((v,error)->minecraft.execute(()->{
            busy=false;
            if(error!=null){message="Could not save: "+rootMessage(error);minecraft.setScreen(this);return;}
            dirty=false;
            if(snapshot.phase == Phase.BOOTSTRAP) {
                runtime.applySaved(snapshot);
                message=runtime.bootstrapStatus();
                minecraft.setScreen(this);
            } else {
                closeAssets();runtime.applySaved(snapshot);
            }
        }));
    }
    @Override public void onClose() {
        if(preview){togglePreview();return;}
        if(dirty)minecraft.setScreen(new ConfirmScreen(discard->{if(discard){closeAssets();runtime.returnToTitle();}else minecraft.setScreen(this);},Component.literal("Discard unsaved changes?"),Component.literal("Your saved menu will stay as it was.")));
        else {closeAssets();runtime.returnToTitle();}
    }
    private static String rootMessage(Throwable e) {while(e.getCause()!=null)e=e.getCause();return Objects.toString(e.getMessage(),e.getClass().getSimpleName());}

    private void addElement(int kind) {
        record();Element e=new Element();e.id="element_"+UUID.randomUUID().toString().substring(0,8);
        e.kind=switch(kind){case 1->Kind.TEXT;case 2->draft.phase == Phase.TITLE ? Kind.BUTTON : Kind.PROGRESS;case 3->Kind.RECT;case 4->Kind.STATUS;default->Kind.IMAGE;};
        if(e.kind==Kind.IMAGE)e.asset="builtin:orbit.gif";
        if(e.kind==Kind.TEXT){e.text="Your text";e.width=140;e.height=20;}
        if(e.kind==Kind.BUTTON){e.text="Options";e.action="options";e.width=120;e.height=22;e.keepAspect=false;}
        if(e.kind==Kind.RECT){e.color=0xFF756291;e.width=100;e.height=50;}
        if(e.kind.isIndicator()){e.width=e.kind==Kind.STATUS?240:200;e.height=16;e.keepAspect=false;}
        draft.elements.add(e);selected=e.id;requestAssets();minecraft.setScreen(this);
    }
    private void more() {
        String phaseTool=switch(draft.phase){case TITLE->"Import Unyielding";case RESOURCE_LOAD->"Use native loading this session";case BOOTSTRAP->"Bootstrap setup";};
        List<String> labels=List.of("Choose screen", "Layers / select", "Duplicate selection", "Delete selection", "Bring forward", "Send backward", phaseTool, "Use demonstration", "Help");
        minecraft.setScreen(new ChoiceScreen("Menu tools",labels,i->{
            switch(i){
                case 0 -> choosePhase();
                case 1 -> layers();
                case 2 -> {if(current()!=null){record();Element e=current().copy();e.id="element_"+UUID.randomUUID().toString().substring(0,8);e.x+=12;e.y+=12;draft.elements.add(e);selected=e.id;}minecraft.setScreen(this);}
                case 3 -> {if(current()!=null){record();draft.elements.remove(current());selected=null;}minecraft.setScreen(this);}
                case 4,5 -> {if(current()!=null){record();int from=draft.elements.indexOf(current()),to=Math.max(0,Math.min(draft.elements.size()-1,from+(i==4?1:-1)));Collections.swap(draft.elements,from,to);}minecraft.setScreen(this);}
                case 6 -> {
                    switch(draft.phase){
                        case TITLE -> importUnyielding();
                        case RESOURCE_LOAD -> {runtime.loadingScenes.useNative();minecraft.setScreen(this);}
                        case BOOTSTRAP -> minecraft.setScreen(new BootstrapInfoScreen());
                    }
                }
                case 7 -> {record();draft=Layout.demo(draft.phase);selected=null;requestAssets();minecraft.setScreen(this);}
                case 8 -> minecraft.setScreen(new HelpScreen());
                default -> minecraft.setScreen(this);
            }
        }));
    }
    private void choosePhase() {
        List<Phase> phases=List.of(Phase.TITLE,Phase.RESOURCE_LOAD,Phase.BOOTSTRAP);
        minecraft.setScreen(new ChoiceScreen("Edit screen",List.of("Title screen","Resource loading","Early bootstrap"),i->switchEditor(phases.get(i))));
    }
    private void switchEditor(Phase phase) {
        if(phase == draft.phase){minecraft.setScreen(this);return;}
        Runnable change = () -> {closeAssets();runtime.openEditor(phase);};
        if(dirty) minecraft.setScreen(new ConfirmScreen(discard->{if(discard)change.run();else minecraft.setScreen(this);},Component.literal("Discard unsaved changes?"),Component.literal("The other editor has a separate saved layout.")));
        else change.run();
    }
    private void layers() {
        List<String> ids=draft.elements.stream().map(e->e.id).toList();
        minecraft.setScreen(new ChoiceScreen("Layers (last is in front)",ids,i->{selected=ids.get(i);minecraft.setScreen(this);clearFocus();}));
    }
    private void importUnyielding() {
        minecraft.setScreen(new ConfirmScreen(yes->{
            minecraft.setScreen(this);if(!yes)return;
            busy=true;message="Checking the installed Unyielding layout…";
            runtime.background(()->{try{return UnyieldingImport.importFrom(minecraft.gameDirectory.toPath(),runtime.assetsRoot);}catch(Exception e){throw new CompletionException(e);}})
                    .whenComplete((layout,error)->minecraft.execute(()->{
                        busy=false;if(error!=null){message="Could not import: "+rootMessage(error);return;}
                        record();draft=layout;selected=null;message="Imported known Unyielding title. Preview, then Save.";requestAssets();rebuildWidgets();
                    }));
        },Component.literal("Import installed Unyielding title?"),Component.literal("Copies the verified local title images into Menu Works. Your FancyMenu files and music settings are left intact. Review before saving.")));
    }

    private final class ChoiceScreen extends Screen {
        final List<String> choices;final Consumer<Integer> choose;final Screen back;int offset;
        ChoiceScreen(String name,List<String> choices,Consumer<Integer> choose){this(name,choices,choose,EditorScreen.this);}
        ChoiceScreen(String name,List<String> choices,Consumer<Integer> choose,Screen back){super(Component.literal(name));this.choices=choices;this.choose=choose;this.back=back;}
        @Override protected void init(){
            int rows=Math.max(1,(height-80)/23),w=Math.min(260,width-24);
            for(int i=offset;i<Math.min(choices.size(),offset+rows);i++){final int index=i;addRenderableWidget(Button.builder(Component.literal(choices.get(i)),b->choose.accept(index)).bounds((width-w)/2,32+(i-offset)*23,w,20).build());}
            if(offset>0)addRenderableWidget(Button.builder(Component.literal("Previous"),b->{offset=Math.max(0,offset-rows);rebuildWidgets();}).bounds(12,height-45,74,18).build());
            if(offset+rows<choices.size())addRenderableWidget(Button.builder(Component.literal("Next"),b->{offset+=rows;rebuildWidgets();}).bounds(width-86,height-45,74,18).build());
            addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(width/2-35,height-23,70,18).build());
        }
        @Override public void render(GuiGraphics g,int x,int y,float d){SceneRenderer.backdrop(g,width,height);g.drawCenteredString(font,title,width/2,12,0xFFEAE4FF);super.render(g,x,y,d);}
        @Override public void renderBackground(GuiGraphics g,int x,int y,float d){}
        @Override public void onClose(){minecraft.setScreen(back);}
    }
    private final class AnchorScreen extends Screen {
        AnchorScreen(){super(Component.literal("Anchor to the window"));}
        @Override protected void init(){
            Anchor[] anchors=Anchor.values();int bw=Math.min(87,(width-24)/3),start=width/2-bw*3/2;
            for(int i=0;i<anchors.length;i++){Anchor anchor=anchors[i];addRenderableWidget(Button.builder(Component.literal(anchor.name().toLowerCase(Locale.ROOT).replace('_',' ')),b->{record();LayoutGeometry.reanchor(current(),anchor,width,height);minecraft.setScreen(EditorScreen.this);}).bounds(start+i%3*bw,45+i/3*25,bw-3,22).build());}
            addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(width/2-35,height-30,70,20).build());
        }
        @Override public void render(GuiGraphics g,int x,int y,float d){SceneRenderer.backdrop(g,width,height);g.drawCenteredString(font,title,width/2,14,0xFFE7DDFF);g.drawCenteredString(font,"Changing anchor keeps this position",width/2,29,0xFFBBC8E2);super.render(g,x,y,d);}
        @Override public void renderBackground(GuiGraphics g,int x,int y,float d){}
        @Override public void onClose(){minecraft.setScreen(EditorScreen.this);}
    }
    private final class DetailsScreen extends Screen {
        final String id;EditBox label,path,action;String error="";int browseGeneration;
        DetailsScreen(String id){super(Component.literal("Element details"));this.id=id;}
        @Override protected void init(){
            Element e=draft.element(id);int w=Math.min(280,width-24),x=(width-w)/2;
            String keepLabel=label==null?e.text:label.getValue(),keepPath=path==null?e.asset:path.getValue(),keepAction=action==null?e.action:action.getValue();
            label=new EditBox(font,x,43,w,20,Component.literal("Text"));label.setMaxLength(256);label.setValue(keepLabel);addRenderableWidget(label);
            path=new EditBox(font,x,83,w-66,20,Component.literal("Asset relative path"));path.setMaxLength(512);path.setValue(keepPath);addRenderableWidget(path);
            Button browse=addRenderableWidget(Button.builder(Component.literal("Browse"),b->browseAssets()).bounds(x+w-62,83,62,20).build());
            label.active=!e.kind.isIndicator();path.active=!e.kind.isIndicator();browse.active=!e.kind.isIndicator();
            action=new EditBox(font,x,123,w-66,20,Component.literal("Button action"));action.setMaxLength(2048);action.setValue(keepAction);addRenderableWidget(action);action.active=e.kind==Kind.BUTTON;
            Button actionChoice=addRenderableWidget(Button.builder(Component.literal("Choose"),b->{
                List<String> actions=List.of("singleplayer","multiplayer","realms","mods","options","quit","language","accessibility");
                String keptLabel=label.getValue(),keptPath=path.getValue();
                minecraft.setScreen(new ChoiceScreen("Button action",actions,i->{minecraft.setScreen(this);action.setValue(actions.get(i));label.setValue(keptLabel);path.setValue(keptPath);},this));
            }).bounds(x+w-62,123,62,20).build());actionChoice.active=e.kind==Kind.BUTTON;
            addRenderableWidget(Button.builder(Component.literal("Apply"),b->{
                Layout proposed=draft.copy();Element edited=proposed.element(id);edited.text=label.getValue();edited.asset=path.getValue().trim();edited.action=action.getValue().trim();
                try{LayoutIO.validate(proposed);record();draft=proposed;requestAssets();minecraft.setScreen(EditorScreen.this);}catch(IllegalArgumentException ex){error=ex.getMessage();}
            }).bounds(width/2-76,height-28,72,20).build());
            addRenderableWidget(Button.builder(Component.literal("Cancel"),b->onClose()).bounds(width/2+4,height-28,72,20).build());
            setInitialFocus(label);
        }
        private void browseAssets(){
            if(busy)return;
            busy=true;
            int generation=++browseGeneration;
            runtime.background(()->{
                try{Files.createDirectories(runtime.assetsRoot);try(var paths=Files.walk(runtime.assetsRoot,3)){
                    return paths.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).limit(96).map(p->runtime.assetsRoot.relativize(p).toString().replace('\\','/')).filter(p->p.toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g|gif)$")).sorted().toList();
                }}catch(Exception ex){throw new CompletionException(ex);}
            }).whenComplete((paths,ex)->minecraft.execute(()->{
                busy=false;if(minecraft.screen!=this || generation!=browseGeneration)return;
                if(ex!=null){error=rootMessage(ex);return;}
                if(paths.isEmpty()){error="Put PNG/GIF/JPEG files in config/themenuworks/assets";return;}
                String keptLabel=label.getValue(),keptAction=action.getValue();
                minecraft.setScreen(new ChoiceScreen("Local images",paths,i->{minecraft.setScreen(this);path.setValue(paths.get(i));label.setValue(keptLabel);action.setValue(keptAction);},this));
            }));
        }
        @Override public void render(GuiGraphics g,int x,int y,float d){
            SceneRenderer.backdrop(g,width,height);int sx=(width-Math.min(280,width-24))/2;
            g.drawCenteredString(font,title,width/2,12,0xFFE6E1FA);
            g.drawString(font,"Text",sx,31,0xFFBBC7DF,false);g.drawString(font,"Image / GIF (relative to assets)",sx,71,0xFFBBC7DF,false);g.drawString(font,"Action (buttons only)",sx,111,0xFFBBC7DF,false);
            String detail=error.isEmpty() && draft.element(id).kind.isIndicator() ? "Live startup data; preview uses an example" : error;
            g.drawString(font,font.plainSubstrByWidth(detail,width-24),12,153,0xFFFFB6BD,false);super.render(g,x,y,d);
        }
        @Override public void renderBackground(GuiGraphics g,int x,int y,float d){}
        @Override public void onClose(){browseGeneration++;busy=false;minecraft.setScreen(EditorScreen.this);}
    }
    private final class BootstrapInfoScreen extends Screen {
        BootstrapInfoScreen(){super(Component.literal("Bootstrap setup"));}
        @Override protected void init(){addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(width/2-40,height-27,80,20).build());}
        @Override public void render(GuiGraphics g,int x,int y,float d){
            SceneRenderer.backdrop(g,width,height);g.drawCenteredString(font,title,width/2,12,0xFFE8DEF6);
            String[] lines={"Save applies on the next game launch.","Select the early provider in config/fml.toml:","earlyWindowProvider = \"menuworks_early\"","The editor does not change that selection.","For the stock window, choose \"fmlearlywindow\".","Title and resource loading save separately."};
            for(int i=0;i<lines.length;i++)g.drawString(font,font.plainSubstrByWidth(lines[i],width-24),12,35+i*17,0xFFCBD3EA,false);
            super.render(g,x,y,d);
        }
        @Override public void renderBackground(GuiGraphics g,int x,int y,float d){}
        @Override public void onClose(){minecraft.setScreen(EditorScreen.this);}
    }
    private final class HelpScreen extends Screen {
        HelpScreen(){super(Component.literal("Editor controls"));}
        @Override protected void init(){addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(width/2-40,height-27,80,20).build());}
        @Override public void render(GuiGraphics g,int x,int y,float d){
            SceneRenderer.backdrop(g,width,height);g.drawCenteredString(font,title,width/2,12,0xFFE8DEF6);
            String[] lines={"Click selects. Drag moves. Corners resize.","R: rotate · arrows rotate · Shift: 15°","G: move · S: snap · Alt+arrows: resize","Alt while dragging: free movement/ratio","Arrow keys: nudge · Shift: 10 units","Ctrl+Z: undo · Ctrl+Y: redo · Ctrl+S: save","Ctrl+Tab: next layer · Tab: controls","P: preview · Escape: return / close","Images live in config/themenuworks/assets","F8: editor from title · F6: vanilla title"};
            for(int i=0;i<lines.length;i++)g.drawString(font,font.plainSubstrByWidth(lines[i],width-24),12,34+i*15,0xFFCBD3EA,false);
            super.render(g,x,y,d);
        }
        @Override public void renderBackground(GuiGraphics g,int x,int y,float d){}
        @Override public void onClose(){minecraft.setScreen(EditorScreen.this);}
    }
}
