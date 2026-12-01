package dev.anya.themenuworks.verification;

import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.NativeImage;
import cpw.mods.niofs.union.UnionFileSystem;
import dev.anya.themenuworks.MenuWorks;
import dev.anya.themenuworks.client.ClientRuntime;
import dev.anya.themenuworks.client.EditorScreen;
import dev.anya.themenuworks.client.LoadingScenes;
import dev.anya.themenuworks.client.WorksTitleScreen;
import dev.anya.themenuworks.layout.*;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.ImmediateWindowHandler;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforgespi.earlywindow.ImmediateWindowProvider;
import org.lwjgl.glfw.GLFW;

import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.zip.*;

/** Ephemeral hosted test observer in its own module/package. Never included in the product JAR. */
@Mod(value="themenuworks_acceptance", dist=Dist.CLIENT)
public final class ProductionAcceptance {
    private static final Map<String,Object> REPORT = new LinkedHashMap<>();
    private static final List<Map<String,Object>> CHECKS = new ArrayList<>();
    private static final Map<Long,Map<String,Object>> SESSIONS = new LinkedHashMap<>();
    private static final List<Map<String,Object>> CAPTURES = new ArrayList<>();
    private static final List<Map<String,Object>> TITLE_VISUALS = new ArrayList<>();
    private static final List<Map<String,Object>> LOADING_OPACITY_VISUALS = new ArrayList<>();
    private static Path output;
    private static String scenario;
    private static volatile Throwable observerFailure;
    private static volatile boolean hookInstalled;
    private static long ticks, phaseTick, firstTickNanos, lastSession, sessionBeforeReload, saveCompleteTick;
    private static int stage;
    private static boolean finished;
    private static CompletableFuture<Void> reload;
    private static Layout expectedBootstrap;
    private static String titleBefore, loadingBefore;
    private static EditorScreen bootstrapEditor;
    private static String fixtureId;
    private static Element originalFixture, movedFixture, beforeResize;
    private static Map<String,String> otherFilesBefore;
    private static ImmediateWindowProvider initialProvider;
    private static long initializedAtTitle, earlyFramesAtTitle;
    private static WorksTitleScreen observedTitle;
    private static long titleFirstRenderedTick;
    private static int consecutiveTitleFrames;

    public ProductionAcceptance() throws Exception {
        require("true".equals(System.getenv("GITHUB_ACTIONS")), "Production observer is hosted-only");
        require(Boolean.getBoolean("themenuworks.ci"), "Loading observation requires the hosted CI hook property");
        scenario = System.getProperty("themenuworks.production.scenario");
        require(Set.of("normal","restart","missing","corrupt","bad-layout","stock-control").contains(scenario), "Unknown scenario");
        Path workspace=Path.of(System.getenv("GITHUB_WORKSPACE")).toRealPath();
        output=Path.of(System.getProperty("themenuworks.evidence.dir")).toAbsolutePath().normalize();
        require(output.startsWith(workspace.resolve("run-production")), "Evidence path outside hosted fixtures");
        Files.createDirectories(output);
        REPORT.put("scenario", scenario); REPORT.put("startedUtc", Instant.now().toString());
        REPORT.put("execution", "Production forgeclient; exact unchanged distributable JAR plus separate CI-only observer; no source folders");
        REPORT.put("checks", CHECKS); REPORT.put("captures",CAPTURES); REPORT.put("titleVisuals",TITLE_VISUALS);
        REPORT.put("loadingOpacityVisuals",LOADING_OPACITY_VISUALS);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::screenRendered);
        Thread observerInstaller=new Thread(()->{
            long deadline=System.nanoTime()+10_000_000_000L;
            while (!hookInstalled && System.nanoTime()<deadline) {
                try {
                    ClientRuntime runtime=ClientRuntime.INSTANCE;
                    if(runtime!=null) {
                        LoadingScenes service=(LoadingScenes) field(ClientRuntime.class,"loadingScenes").get(runtime);
                        field(LoadingScenes.class,"observer").set(service,ProductionAcceptance.class.getMethod("observe",LoadingScenes.class,Object.class,float.class,boolean.class,boolean.class));
                        field(LoadingScenes.class,"observerChecked").setBoolean(service,true);
                        hookInstalled=true;
                        break;
                    }
                    Thread.sleep(5);
                } catch(Throwable error) { observerFailure=error;break; }
            }
            if(!hookInstalled&&observerFailure==null)observerFailure=new IllegalStateException("Loading observer attachment timed out");
        },"Menu Works hosted observation attachment");
        observerInstaller.setDaemon(true); observerInstaller.start();
    }

    public static void observe(LoadingScenes service,Object overlay,float progress,boolean custom,boolean done) {
        if(!hookInstalled)return;
        try {
            long id=((Number)service.diagnostics().get("sessionId")).longValue();
            lastSession=id;
            Map<String,Object> session=SESSIONS.computeIfAbsent(id,k->{
                Map<String,Object> row=new LinkedHashMap<>();row.put("sessionId",id);row.put("frames",0);row.put("customFrames",0);
                row.put("doneFrames",0);row.put("minProgress",1f);row.put("maxProgress",0f);row.put("preTickFrames",0);row.put("customFramesBeforeDone",0);
                row.put("overlayClass",overlay.getClass().getName());return row;
            });
            int count=((Number)session.get("frames")).intValue()+1;
            require(count<=24000 && SESSIONS.size()<=8,"Observer frame bound exceeded");
            session.put("frames",count);
            if(ticks==0)session.put("preTickFrames",((Number)session.get("preTickFrames")).intValue()+1);
            require(Float.isFinite(progress)&&progress>=0&&progress<=1,"Invalid live progress");
            session.put("minProgress",Math.min(((Number)session.get("minProgress")).floatValue(),progress));
            session.put("maxProgress",Math.max(((Number)session.get("maxProgress")).floatValue(),progress));
            int customs=((Number)session.get("customFrames")).intValue()+(custom?1:0);
            session.put("customFrames",customs);
            if(custom&&!done)session.put("customFramesBeforeDone",((Number)session.get("customFramesBeforeDone")).intValue()+1);
            int dones=((Number)session.get("doneFrames")).intValue()+(done?1:0);session.put("doneFrames",dones);
            session.put("lastDiagnostics",service.diagnostics());
            String phase=id==1?"cold-resource":"reload-resource-"+id;
            if(custom&&(customs==1||customs==3))captureLoading(service,id,phase,customs==1?"custom-first":"custom-settled",progress,custom,done);
            if(done&&dones==1)captureLoading(service,id,phase,"done",progress,custom,done);
        } catch(Throwable error){observerFailure=error;}
    }

    private void screenRendered(ScreenEvent.Render.Post event) {
        if(finished)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.getOverlay()!=null||event.getScreen()!=mc.screen||!(mc.screen instanceof WorksTitleScreen title)) {
            resetTitleRendering();return;
        }
        if(observedTitle!=title) {
            observedTitle=title;titleFirstRenderedTick=ticks;consecutiveTitleFrames=0;
        }
        consecutiveTitleFrames++;
    }

    private static void resetTitleRendering() {
        observedTitle=null;titleFirstRenderedTick=0;consecutiveTitleFrames=0;
    }

    private static boolean titleSettled(Minecraft mc) {
        if(mc.getOverlay()!=null||!(mc.screen instanceof WorksTitleScreen)||observedTitle!=mc.screen) {
            resetTitleRendering();return false;
        }
        // Screen replacement can happen during a tick while the framebuffer still
        // contains the previous overlay. Require actual completed screen renders.
        return consecutiveTitleFrames>=3&&ticks-titleFirstRenderedTick>=3;
    }

    private void tick(ClientTickEvent.Post event) {
        if(finished)return;
        ticks++; if(firstTickNanos==0)firstTickNanos=System.nanoTime();
        try {
            require(System.nanoTime()-firstTickNanos<100_000_000_000L,"Production acceptance timed out");
            if(observerFailure!=null)throw new IllegalStateException("Loading observer failed",observerFailure);
            Minecraft mc=Minecraft.getInstance(); ClientRuntime runtime=ClientRuntime.INSTANCE;
            if(mc.getOverlay()!=null||!(mc.screen instanceof WorksTitleScreen))resetTitleRendering();
            if(stage==0) {
                if(!titleSettled(mc)||ticks-phaseTick<8)return;
                verifyIdentity(); verifyBootstrap(); verifyLoadingSession(1);
                captureVisibleTitle("title-after-cold.png");
                check("packaged-cold-title","Settled custom title after actual provider handoff, with original animation visible in framebuffer pixels");
                if(scenario.equals("normal")) { runtime.openBootstrapEditor();enter(1); }
                else {
                    if(scenario.equals("restart")) {
                        String wanted=Files.readString(output.getParent().getParent().resolve("normal/evidence/expected-bootstrap.sha256")).trim();
                        require(wanted.equals(sha(LayoutIO.toJson(runtime.bootstrapLayout()).getBytes(StandardCharsets.UTF_8))),"Bootstrap persistence mismatch after new JVM");
                        check("bootstrap-restart-persistence","Saved early layout is identical after a new process cold launch");
                    }
                    enter(4);
                }
            } else if(stage==1) {
                if(!(mc.screen instanceof EditorScreen editor)||ticks-phaseTick<6)return;
                if(!(boolean)method(EditorScreen.class,"assetsReady").invoke(editor))return;
                bootstrapEditor=editor;
                Layout draft=(Layout)field(EditorScreen.class,"draft").get(editor);
                require(draft.phase==Phase.BOOTSTRAP,"Shared editor opened wrong phase");
                Element orbit=draft.elements.stream().filter(e->e.kind==Kind.IMAGE&&e.asset.equals("builtin:orbit.gif")).findFirst().orElseThrow();
                fixtureId=orbit.id;originalFixture=orbit.copy();
                Resolved r=LayoutGeometry.resolve(draft,editor.width,editor.height).get(orbit.id);
                double[] p=(double[])method(EditorScreen.class,"screenPoint",double.class,double.class).invoke(editor,r.centerX(),r.centerY());
                editor.mouseClicked(p[0],p[1],0);editor.mouseReleased(p[0],p[1],0);
                require(orbit.id.equals(field(EditorScreen.class,"selected").get(editor)),"Bootstrap canvas selection failed");
                double old=orbit.x;
                editor.keyPressed(GLFW.GLFW_KEY_LEFT,0,0);
                require(Math.abs(orbit.x-(old-1))<.0001,"Bootstrap keyboard move did not update anchor offset");
                editor.keyPressed(GLFW.GLFW_KEY_Z,0,GLFW.GLFW_MOD_CONTROL);
                sameTransform(originalFixture,editorDraft().element(fixtureId),"Bootstrap keyboard undo failed");
                check("bootstrap-editor-keyboard","Canvas selection, arrow nudge and Ctrl+Z used the real editor handlers");enter(8);
            } else if(stage==8) {
                if(ticks-phaseTick<3)return;
                require(mc.screen==bootstrapEditor,"Bootstrap editor changed before move");
                capture("bootstrap-editor-selected.png");
                Resolved r=LayoutGeometry.resolve(editorDraft(),bootstrapEditor.width,bootstrapEditor.height).get(fixtureId);
                double scale=LayoutGeometry.scale(bootstrapEditor.width,bootstrapEditor.height);
                drag(bootstrapEditor,screenPoint(r.centerX(),r.centerY()),screenPoint(r.centerX()-20*scale,r.centerY()-12*scale));
                movedFixture=editorDraft().element(fixtureId).copy();
                require(Math.abs(movedFixture.x-originalFixture.x)>1&&Math.abs(movedFixture.y-originalFixture.y)>1,"Bootstrap pointer move did not change both offsets");
                check("bootstrap-editor-move","Pointer drag moved the selected anchored fixture");enter(9);
            } else if(stage==9) {
                if(ticks-phaseTick<3)return;
                require(mc.screen==bootstrapEditor,"Bootstrap editor changed before rotation");
                Resolved r=LayoutGeometry.resolve(editorDraft(),bootstrapEditor.width,bootstrapEditor.height).get(fixtureId);
                double radius=Math.min(r.width(),r.height())*.25;
                bootstrapEditor.keyPressed(GLFW.GLFW_KEY_R,0,0);
                drag(bootstrapEditor,screenPoint(r.centerX()+radius,r.centerY()),screenPoint(r.centerX()+radius*Math.sqrt(.5),r.centerY()+radius*Math.sqrt(.5)));
                bootstrapEditor.keyPressed(GLFW.GLFW_KEY_R,0,0);
                beforeResize=editorDraft().element(fixtureId).copy();
                require(Math.abs(beforeResize.rotation-movedFixture.rotation)>10,"Bootstrap R tool and pointer gesture did not rotate");
                check("bootstrap-editor-rotate","R selected rotation and a pointer gesture changed the angle");enter(10);
            } else if(stage==10) {
                if(ticks-phaseTick<3)return;
                require(mc.screen==bootstrapEditor,"Bootstrap editor changed before resize");
                Resolved r=LayoutGeometry.resolve(editorDraft(),bootstrapEditor.width,bootstrapEditor.height).get(fixtureId);
                double[] center=screenPoint(r.centerX(),r.centerY());
                double[] handle=(double[])method(EditorScreen.class,"handlePoint",int.class).invoke(bootstrapEditor,2);
                double[] end={center[0]+(handle[0]-center[0])*1.2,center[1]+(handle[1]-center[1])*1.2};
                drag(bootstrapEditor,handle,end);
                Element resized=editorDraft().element(fixtureId).copy();
                require(resized.width>beforeResize.width*1.05&&resized.height>beforeResize.height*1.05,"Bootstrap resize handle did not grow the fixture");
                require(Math.abs(resized.width/resized.height-beforeResize.width/beforeResize.height)<.0001,"Bootstrap resize changed aspect ratio");
                bootstrapEditor.keyPressed(GLFW.GLFW_KEY_Z,0,GLFW.GLFW_MOD_CONTROL);
                sameTransform(beforeResize,editorDraft().element(fixtureId),"Bootstrap undo did not restore the pre-resize transform");
                bootstrapEditor.keyPressed(GLFW.GLFW_KEY_Y,0,GLFW.GLFW_MOD_CONTROL);
                sameTransform(resized,editorDraft().element(fixtureId),"Bootstrap redo did not restore the resized transform");
                LayoutIO.validate(editorDraft());
                titleBefore=LayoutIO.toJson(runtime.layout());
                LoadingScenes loading=(LoadingScenes)field(ClientRuntime.class,"loadingScenes").get(runtime);
                loadingBefore=LayoutIO.toJson(loading.layout());expectedBootstrap=editorDraft().copy();otherFilesBefore=otherPhaseFiles(mc);
                check("bootstrap-editor-resize-undo","Rotated corner resize preserved shape; Ctrl+Z and Ctrl+Y restored both transforms");enter(2);
            } else if(stage==2) {
                if(ticks-phaseTick<6)return;
                require(mc.screen==bootstrapEditor,"Bootstrap editor changed before Save");
                if(!(boolean)method(EditorScreen.class,"assetsReady").invoke(bootstrapEditor))return;
                capture("bootstrap-editor-edited.png");press("Save");enter(3);
            } else if(stage==3) {
                if(ticks-phaseTick<6)return;
                require(mc.screen==bootstrapEditor,"Bootstrap Save unexpectedly changed screen");
                EditorScreen editor=bootstrapEditor;
                String saveMessage=(String)field(EditorScreen.class,"message").get(editor);
                require(!saveMessage.startsWith("Could not save:"),saveMessage);
                if(field(EditorScreen.class,"busy").getBoolean(editor)||field(EditorScreen.class,"dirty").getBoolean(editor))return;
                if(saveCompleteTick==0){saveCompleteTick=ticks;return;}
                if(ticks-saveCompleteTick<3)return;
                require(saveMessage.startsWith("Saved")&&saveMessage.contains("next launch"),"Bootstrap Save must explain next-launch semantics");
                require(LayoutIO.toJson(expectedBootstrap).equals(LayoutIO.toJson(runtime.bootstrapLayout())),"Bootstrap Save cache differs");
                var disk=new LayoutIO(mc.gameDirectory.toPath().resolve("config/themenuworks"),Phase.BOOTSTRAP).load();
                require(disk.valid()&&LayoutIO.toJson(disk.layout()).equals(LayoutIO.toJson(expectedBootstrap)),"Bootstrap Save disk mismatch");
                require(titleBefore.equals(LayoutIO.toJson(runtime.layout())),"Bootstrap Save changed title");
                LoadingScenes loading=(LoadingScenes)field(ClientRuntime.class,"loadingScenes").get(runtime);
                require(loadingBefore.equals(LayoutIO.toJson(loading.layout())),"Bootstrap Save changed resource layout");
                require(otherFilesBefore.equals(otherPhaseFiles(mc)),"Bootstrap Save changed another phase file or the early-provider selection");
                Files.writeString(output.resolve("expected-bootstrap.sha256"),sha(LayoutIO.toJson(expectedBootstrap).getBytes(StandardCharsets.UTF_8))+"\n");
                check("bootstrap-editor-save","Real shared editor selected/nudged/saved BOOTSTRAP; other phase layouts unchanged");
                capture("bootstrap-editor-saved.png");editor.onClose();enter(4);
            } else if(stage==4) {
                if(!titleSettled(mc)||!runtime.ready()||ticks-phaseTick<6)return;
                require(mc.screen.getClass().getSimpleName().equals("WorksTitleScreen"),"Title not restored before reload");
                sessionBeforeReload=lastSession;REPORT.put("sessionBeforeReload",lastSession);reload=mc.reloadResourcePacks();enter(5);
            } else if(stage==5) {
                if(!reload.isDone()||!titleSettled(mc)||ticks-phaseTick<6)return;
                reload.join();verifyLoadingSession(lastSession);require(lastSession>sessionBeforeReload,"No distinct real reload observed");
                require(mc.screen.getClass().getSimpleName().equals("WorksTitleScreen"),"Title missing after reload");
                captureVisibleTitle("title-after-reload.png");
                check("packaged-real-reload","Actual reload completed and settled custom title visibly retained the original corner animation");
                press("Options");enter(6);
            } else if(stage==6) {
                if(ticks-phaseTick<6)return;
                require(mc.screen.getClass().getSimpleName().equals("OptionsScreen"),"Native Options action failed");
                check("packaged-title-options","Native Options opened after the real reload");capture("native-options.png");runtime.returnToTitle();enter(7);
            } else if(stage==7) {
                if(ticks-phaseTick<6||!runtime.ready()||!titleSettled(mc))return;
                captureVisibleTitle("title-after-options.png");
                check("packaged-title-return","Returning from native Options restored the settled title with visible original animation");
                verifyBootstrap(); REPORT.put("status","PASS");REPORT.put("finishedUtc",Instant.now().toString());
                REPORT.put("loadingSessions",SESSIONS.values()); REPORT.put("clientTicks",ticks);
                writeReport();finished=true;System.out.println("[MenuWorksAcceptance] PASS "+scenario);press("Quit Game");
            }
        } catch(Throwable failure) {
            finished=true;REPORT.put("status","FAIL");REPORT.put("stage",stage);REPORT.put("failure",failure.toString());
            StringWriter trace=new StringWriter();failure.printStackTrace(new PrintWriter(trace));REPORT.put("stackTrace",trace.toString());
            REPORT.put("loadingSessions",SESSIONS.values());
            try {capture("failure.png");writeReport();}catch(Throwable ignored){}
            failure.printStackTrace();System.exit(1);
        }
    }

    private static void verifyIdentity() throws Exception {
        require(FMLLoader.isProduction(),"Development launcher cannot establish packaged runtime");
        require(FMLLoader.launcherHandlerName().equals("forgeclient"),"Wrong production launch target");
        require(SharedConstants.getCurrentVersion().getName().equals("1.21.1"),"Wrong Minecraft version");
        String neo=ModList.get().getModContainerById("neoforge").orElseThrow().getModInfo().getVersion().toString();
        require(neo.equals("21.1.249"),"Wrong NeoForge "+neo);
        Path product=Path.of(System.getProperty("themenuworks.expectedJar")).toRealPath();
        String hash=sha(Files.readAllBytes(product));require(hash.equals(System.getProperty("themenuworks.expectedSha256")),"Product JAR bytes changed");
        ImmediateWindowProvider provider=provider();
        REPORT.put("jarSha256",hash);REPORT.put("jarBytes",Files.size(product));REPORT.put("jar",product.getFileName().toString());
        REPORT.put("minecraft","1.21.1");REPORT.put("neoforge",neo);REPORT.put("java",System.getProperty("java.version"));
        REPORT.put("production",true);REPORT.put("launchTarget",FMLLoader.launcherHandlerName());
        REPORT.put("mainCodeSource",MenuWorks.class.getProtectionDomain().getCodeSource().getLocation().toString());
        REPORT.put("providerCodeSource",provider.getClass().getProtectionDomain().getCodeSource().getLocation().toString());
        Path installed=physicalArchive(LayoutIO.class);
        require(installed.getParent().equals(Minecraft.getInstance().gameDirectory.toPath().toRealPath().resolve("mods").toRealPath()),"Loaded product is outside this fixture's mods directory");
        require(sha(Files.readAllBytes(installed)).equals(hash),"Loaded product archive differs from the distributable SHA-256");
        for(Class<?> gameClass:List.of(MenuWorks.class,ClientRuntime.class,EditorScreen.class,LoadingScenes.class)) {
            require(Files.isSameFile(installed,physicalArchive(gameClass)),"Game class came from another archive: "+gameClass.getName());
        }
        if(!scenario.equals("stock-control"))require(Files.isSameFile(installed,physicalArchive(provider.getClass())),"Provider came from another archive");
        REPORT.put("loadedPhysicalArchive",installed.toString());
        try(ZipFile outer=new ZipFile(product.toFile())) {
            require(classBytesEqual(outer,LayoutIO.class),"Shared core differs from exact product archive");
            if(!scenario.equals("stock-control"))require(classBytesEqual(outer,provider.getClass()),"Provider differs from exact product archive");
            ZipEntry gameEntry=outer.getEntry("META-INF/themenuworks/game.jar");
            require(gameEntry!=null&&!gameEntry.isDirectory(),"Embedded normal client archive is missing");
            byte[] expectedInner;
            try(var in=outer.getInputStream(gameEntry)){expectedInner=in.readAllBytes();}
            Path loadedInner=moduleArchive(MenuWorks.class);
            require(Arrays.equals(expectedInner,Files.readAllBytes(loadedInner)),"Loaded GAME archive differs from the embedded client archive");
            REPORT.put("embeddedClientSha256",sha(expectedInner));REPORT.put("loadedGameArchive",loadedInner.toUri().toString());
            Map<String,Class<?>> gameClasses=new LinkedHashMap<>();
            for(Class<?> cls:List.of(MenuWorks.class,ClientRuntime.class,EditorScreen.class,LoadingScenes.class))gameClasses.put(cls.getName().replace('.','/')+".class",cls);
            try(ZipInputStream inner=new ZipInputStream(new ByteArrayInputStream(expectedInner))) {
                for(ZipEntry e;(e=inner.getNextEntry())!=null;) {
                    Class<?> cls=gameClasses.remove(e.getName());
                    if(cls!=null)require(Arrays.equals(inner.readAllBytes(),classBytes(cls)),"Loaded class resource differs from embedded JAR: "+cls.getName());
                }
                require(gameClasses.isEmpty(),"Embedded normal mod classes missing: "+gameClasses.keySet());
            }
        }
        check("packaged-origin","Production launcher, physical provider/core/mod origins and complete embedded GAME archive match the distributable SHA-256");
    }
    private static void verifyBootstrap() throws Exception {
        ImmediateWindowProvider actual=provider();REPORT.put("actualProviderName",actual.name());REPORT.put("actualProviderClass",actual.getClass().getName());
        if(initialProvider==null)initialProvider=actual;
        else require(initialProvider==actual,"The selected early provider changed during resource reload");
        boolean ours=actual.name().equals("menuworks_early")&&actual.getClass().getName().equals("dev.anya.themenuworks.bootstrap.BootstrapWindow");
        REPORT.put("customProviderGate",ours);
        if(scenario.equals("stock-control")) {
            require(!ours&&actual.name().equals("fmlearlywindow"),"Stock negative control unexpectedly selected custom provider");
            if(stage==0)check("stock-negative-control","Stock provider is explicitly rejected by the custom-provider gate");return;
        }
        require(ours,"Actual custom provider was not selected (requested-name logs are insufficient)");
        Map<?,?> diagnostic=(Map<?,?>)actual.getClass().getMethod("diagnostics").invoke(actual);REPORT.put("bootstrapDiagnostics",diagnostic);
        boolean failed=Boolean.TRUE.equals(diagnostic.get("failed"));long frames=((Number)diagnostic.get("customEarlyFrames")).longValue();
        require(Boolean.TRUE.equals(diagnostic.get("initialized"))&&Boolean.TRUE.equals(diagnostic.get("handedOff")),"Early provider never completed its real window handoff");
        long initialization=((Number)diagnostic.get("initializedEpochMillis")).longValue();
        if(stage==0){initializedAtTitle=initialization;earlyFramesAtTitle=frames;}
        else require(initialization==initializedAtTitle&&frames==earlyFramesAtTitle,"Resource reload re-ran early bootstrap rendering");
        if(Set.of("missing","corrupt","bad-layout").contains(scenario)) {
            require(failed&&frames==0,"Bootstrap failure did not retain exclusively native early rendering");
            if(stage==0)check("bootstrap-native-fallback","Selected real provider rejected bad custom inputs and cold boot remained functional");
        } else {
            require(!failed&&frames>=3,"Custom early scene did not render before handoff: "+diagnostic);
            long firstCustom=((Number)diagnostic.get("firstCustomEpochMillis")).longValue();
            long handoffStarted=((Number)diagnostic.get("handoffStartedEpochMillis")).longValue();
            require(firstCustom>=initialization&&firstCustom<=handoffStarted&&handoffStarted>0,"Custom frame timestamp is not in the early bootstrap phase");
            if(stage==0)check("actual-early-provider","Selected provider rendered original early scene before the real game-window handoff");
        }
    }
    private static void verifyLoadingSession(long id) {
        Map<String,Object> s=SESSIONS.get(id);require(hookInstalled&&s!=null,"No actual loading session observed");
        require(((Number)s.get("customFrames")).intValue()>0&&((Number)s.get("doneFrames")).intValue()>0,"Actual later loading did not render/complete");
        require(((Number)s.get("frames")).intValue()>=2,"Actual loading lacks multiple observations");
        if(id==1)require(((Number)s.get("preTickFrames")).intValue()>0,"Cold resource loading was not observed before client ticks");
        else require(Boolean.TRUE.equals(s.get("opaqueReloadVerified")),"Reload lacks a verified opaque in-progress frame over the title");
        Map<?,?> diagnostics=(Map<?,?>)s.get("lastDiagnostics");
        require(!Boolean.TRUE.equals(diagnostics.get("failed"))&&!Boolean.TRUE.equals(diagnostics.get("reloadUnsuccessful")),"Resource loading ended with a failure");
    }
    private static ImmediateWindowProvider provider() throws Exception {return (ImmediateWindowProvider)field(ImmediateWindowHandler.class,"provider").get(null);}
    private static boolean classBytesEqual(ZipFile zip,Class<?> cls)throws Exception {
        ZipEntry e=zip.getEntry(cls.getName().replace('.','/')+".class");if(e==null)return false;
        try(var in=zip.getInputStream(e)){return Arrays.equals(in.readAllBytes(),classBytes(cls));}
    }
    private static Path moduleLocation(Class<?> cls)throws Exception {
        Module module=cls.getModule();
        require(module.isNamed()&&module.getLayer()!=null,"Class is not in a resolved production module: "+cls.getName());
        var resolved=module.getLayer().configuration().findModule(module.getName()).orElseThrow();
        return Path.of(resolved.reference().location().orElseThrow());
    }
    private static Path moduleArchive(Class<?> cls)throws Exception {
        Path path=moduleLocation(cls);
        for(int depth=0;depth<8;depth++){
            if(Files.isRegularFile(path))return path;
            require(path.getFileSystem() instanceof UnionFileSystem,"Module location is not a JAR: "+path);
            path=((UnionFileSystem)path.getFileSystem()).getPrimaryPath();
        }
        throw new IllegalStateException("Module archive nesting exceeds the inspection bound");
    }
    private static Path physicalArchive(Class<?> cls)throws Exception {
        Path path=moduleLocation(cls);
        for(int depth=0;depth<8;depth++){
            if(!(path.getFileSystem() instanceof UnionFileSystem union)){
                path=path.toRealPath();require(Files.isRegularFile(path),"Loaded module is a class directory, not an archive: "+path);return path;
            }
            path=union.getPrimaryPath();
        }
        throw new IllegalStateException("Physical archive nesting exceeds the inspection bound");
    }
    private static Layout editorDraft()throws Exception{return (Layout)field(EditorScreen.class,"draft").get(bootstrapEditor);}
    private static double[] screenPoint(double x,double y)throws Exception{return (double[])method(EditorScreen.class,"screenPoint",double.class,double.class).invoke(bootstrapEditor,x,y);}
    private static void drag(EditorScreen editor,double[] start,double[] end){editor.mouseClicked(start[0],start[1],0);editor.mouseDragged(end[0],end[1],0,end[0]-start[0],end[1]-start[1]);editor.mouseReleased(end[0],end[1],0);}
    private static void sameTransform(Element expected,Element actual,String message){require(expected.anchor==actual.anchor&&Math.abs(expected.x-actual.x)<.0001&&Math.abs(expected.y-actual.y)<.0001&&Math.abs(expected.width-actual.width)<.0001&&Math.abs(expected.height-actual.height)<.0001&&Math.abs(expected.rotation-actual.rotation)<.0001,message);}
    private static Map<String,String> otherPhaseFiles(Minecraft mc)throws Exception {
        Map<String,String> result=new LinkedHashMap<>();Path config=mc.gameDirectory.toPath().resolve("config");
        for(String file:List.of("themenuworks/layout.json","themenuworks/layout.last-good.json","themenuworks/loading-layout.json","themenuworks/loading-layout.last-good.json","fml.toml")){
            Path path=config.resolve(file);result.put(file,Files.exists(path)?sha(Files.readAllBytes(path)):"missing");
        }
        return result;
    }
    private static void captureVisibleTitle(String name)throws Exception {
        Minecraft mc=Minecraft.getInstance();
        require(titleSettled(mc),"Title capture requested before completed visible renders");
        WorksTitleScreen title=(WorksTitleScreen)mc.screen;
        Layout scene=(Layout)field(WorksTitleScreen.class,"layout").get(title);
        Element orbit=scene.elements.stream().filter(e->e.kind==Kind.IMAGE&&e.visible&&e.asset.equals("builtin:orbit.gif")).findFirst().orElseThrow();
        Map<?,?> positions=(Map<?,?>)field(WorksTitleScreen.class,"positions").get(title);
        Resolved r=(Resolved)positions.get(orbit.id);
        require(r!=null&&r.visible(),"Original title animation is not resolved visibly");
        require(r.bounds().x()>=0&&r.bounds().y()>=0&&r.bounds().right()<=title.width+0.01&&r.bounds().bottom()<=title.height+0.01,
                "Original title animation resolved outside the viewport");
        try(NativeImage pixels=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            // Preserve the exact inspected framebuffer even when its pixel gate fails.
            pixels.writeToFile(output.resolve(name));
            double sx=(double)pixels.getWidth()/title.width,sy=(double)pixels.getHeight()/title.height;
            int left=Math.max(0,(int)Math.floor(r.bounds().x()*sx));
            int top=Math.max(0,(int)Math.floor(r.bounds().y()*sy));
            int right=Math.min(pixels.getWidth(),(int)Math.ceil(r.bounds().right()*sx));
            int bottom=Math.min(pixels.getHeight(),(int)Math.ceil(r.bounds().bottom()*sy));
            double angle=Math.toRadians(-r.rotation()),cos=Math.cos(angle),sin=Math.sin(angle);
            int lavender=0,cyan=0,sampled=0;
            for(int y=top;y<bottom;y++)for(int x=left;x<right;x++) {
                double dx=(x+0.5)/sx-r.centerX(),dy=(y+0.5)/sy-r.centerY();
                double localX=dx*cos-dy*sin,localY=dx*sin+dy*cos;
                // Inspect the interior, excluding the placeholder outline and
                // nearby chrome. These hues come from our original fixture palette;
                // the dark title gradient cannot satisfy either bright-color gate.
                if(Math.abs(localX)>r.width()*0.36||Math.abs(localY)>r.height()*0.36)continue;
                sampled++;
                int rgba=pixels.getPixelRGBA(x,y),red=rgba&255,green=(rgba>>>8)&255,blue=(rgba>>>16)&255;
                if(red>=160&&red<=215&&green>=130&&green<=195&&blue>=210&&blue>red+20&&blue>green+30)lavender++;
                if(red>=125&&red<=190&&green>=190&&blue>=200&&green>red+25&&blue>red+30)cyan++;
            }
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("file",name);row.put("fixtureId",orbit.id);row.put("renderedFrames",consecutiveTitleFrames);
            row.put("settledTicks",ticks-titleFirstRenderedTick);row.put("framebufferWidth",pixels.getWidth());row.put("framebufferHeight",pixels.getHeight());
            row.put("guiWidth",title.width);row.put("guiHeight",title.height);row.put("resolved",r);
            row.put("pixelBounds",Map.of("left",left,"top",top,"right",right,"bottom",bottom));
            row.put("sampledInteriorPixels",sampled);row.put("lavenderPixels",lavender);row.put("cyanPixels",cyan);
            row.put("brightFixturePixels",lavender+cyan);row.put("minimumBrightFixturePixels",10);
            row.put("status",lavender+cyan>=10?"PASS":"FAIL");TITLE_VISUALS.add(row);
            require(lavender+cyan>=10,"Original corner animation is absent from the settled title framebuffer: "+name+" (bright fixture pixels="+(lavender+cyan)+")");
        }
    }
    private static void captureLoading(LoadingScenes service,long id,String phase,String suffix,float progress,boolean custom,boolean done)throws IOException {
        String name=phase+"-"+suffix+".png";
        try(NativeImage pixels=Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            pixels.writeToFile(output.resolve(name));
            if(id>1&&custom&&!done&&suffix.equals("custom-settled"))verifyOpaqueReloadPixels(pixels,id,name);
        }
        Map<String,Object> c=new LinkedHashMap<>();c.put("file",name);c.put("phase",phase);c.put("sessionId",id);
        c.put("actualProgress",progress);c.put("customRendered",custom);c.put("reloadDone",done);
        c.put("beforeFirstClientTick",ticks==0);c.put("renderedStatus",service.diagnostics().get("renderedStatus"));CAPTURES.add(c);
    }
    private static void verifyOpaqueReloadPixels(NativeImage pixels,long sessionId,String file) {
        Minecraft mc=Minecraft.getInstance();
        require(mc.screen instanceof WorksTitleScreen,"In-progress reload is not over the expected title");
        double sx=(double)pixels.getWidth()/mc.screen.width,sy=(double)pixels.getHeight()/mc.screen.height;
        List<Map<String,Object>> regions=new ArrayList<>();int totalBright=0;
        for(var child:mc.screen.children())if(child instanceof AbstractButton button) {
            String label=button.getMessage().getString();
            if(!Set.of("Edit","Vanilla").contains(label))continue;
            require(button.visible&&button.getY()<=24,"Expected title chrome is not in a top corner");
            int left=Math.max(0,(int)Math.floor(button.getX()*sx)),top=Math.max(0,(int)Math.floor(button.getY()*sy));
            int right=Math.min(pixels.getWidth(),(int)Math.ceil((button.getX()+button.getWidth())*sx));
            int bottom=Math.min(pixels.getHeight(),(int)Math.ceil((button.getY()+button.getHeight())*sy));
            int bright=0;
            for(int y=top;y<bottom;y++)for(int x=left;x<right;x++) {
                int rgba=pixels.getPixelRGBA(x,y),red=rgba&255,green=(rgba>>>8)&255,blue=(rgba>>>16)&255;
                if(Math.max(red,Math.max(green,blue))>100)bright++;
            }
            Map<String,Object> region=new LinkedHashMap<>();region.put("underlyingLabel",label);
            region.put("left",left);region.put("top",top);region.put("right",right);region.put("bottom",bottom);
            region.put("brightForegroundPixels",bright);regions.add(region);totalBright+=bright;
        }
        require(regions.size()==2,"The opacity probe did not find both title corner labels");
        // The untouched RESOURCE_LOAD demonstration has only dark background in
        // these two corner rectangles. Sampling its third custom frame before
        // ReloadInstance completion must not retain any underlying title chrome.
        Map<String,Object> row=new LinkedHashMap<>();row.put("file",file);row.put("sessionId",sessionId);
        row.put("customFrame",3);row.put("reloadDone",false);row.put("regions",regions);
        row.put("brightForegroundPixels",totalBright);row.put("maximumBrightForegroundPixels",8);
        row.put("status",totalBright<=8?"PASS":"FAIL");LOADING_OPACITY_VISUALS.add(row);
        SESSIONS.get(sessionId).put("opaqueReloadVerified",totalBright<=8);
        require(totalBright<=8,"Opaque in-progress resource loading leaked title chrome into the captured framebuffer (bright pixels="+totalBright+")");
    }
    private static byte[] classBytes(Class<?> cls)throws Exception {try(var in=cls.getResourceAsStream("/"+cls.getName().replace('.','/')+".class")){return Objects.requireNonNull(in).readAllBytes();}}
    private static Field field(Class<?> owner,String name)throws Exception{Field f=owner.getDeclaredField(name);f.setAccessible(true);return f;}
    private static Method method(Class<?> owner,String name,Class<?>...types)throws Exception{Method m=owner.getDeclaredMethod(name,types);m.setAccessible(true);return m;}
    private static void press(String prefix){for(var c:Minecraft.getInstance().screen.children())if(c instanceof AbstractButton b&&b.getMessage().getString().startsWith(prefix)){require(b.active&&b.visible,"Button unavailable: "+prefix);b.onPress();return;}throw new IllegalStateException("Button missing: "+prefix);}
    private static void capture(String name)throws IOException {try(NativeImage image=Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())){image.writeToFile(output.resolve(name));}}
    private static String sha(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    private static void writeReport()throws IOException{Files.writeString(output.resolve("production-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(REPORT)+"\n");}
    private static void check(String name,String evidence){CHECKS.add(Map.of("name",name,"status","PASS","evidence",evidence));}
    private static void enter(int next){stage=next;phaseTick=ticks;}
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
}
