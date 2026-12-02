package dev.anya.themenuworks.audioverification;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.ImmediateWindowHandler;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.openal.AL10;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

/** Hosted instrumentation only. No imports from, or writes into, either product's engine. */
@Mod(value = "themenuworks_audio_acceptance", dist = Dist.CLIENT)
public final class AudioAcceptance {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String WORKS = "dev.anya.themenuworks.client.WorksTitleScreen";
    private static final String EDITOR = "dev.anya.themenuworks.client.EditorScreen";
    private static final String CRMP = "dev.anya.crmp.client.ClientRuntime";
    private static final String GLOBAL = "de.keksuccino.fancymenu.customization.global.GlobalCustomizationHandler";
    private static final String PRODUCT_HASH = "d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404";
    private static final String MUSIC_HASH = "ff450e9f8a81cb6d1fb080cf37f179e2d3b4b193ce4ff6efe0888cde248b2c04";
    private static final Map<String, Object> REPORT = new LinkedHashMap<>();
    private static final List<Map<String, Object>> CHECKS = new ArrayList<>(), CAPTURES = new ArrayList<>(), RECORDINGS = new ArrayList<>();
    private static final List<Map<String, Object>> EVENTS = Collections.synchronizedList(new ArrayList<>());
    private static final List<Map<String, Object>> SAMPLES = Collections.synchronizedList(new ArrayList<>());
    private static final Map<Integer, SoundInstance> CHANNELS = new ConcurrentHashMap<>();
    private static final Map<SoundInstance, Boolean> CANCELLED = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final AtomicBoolean SAMPLE_PENDING = new AtomicBoolean();
    private static volatile Executor soundExecutor;
    private static volatile Throwable observationFailure;
    private static volatile Map<String, Object> latestSample = Map.of();
    private static volatile Object fancyAudio;
    private static volatile int ticks, stage;
    private static boolean active, finished, product, dual, reloadCaptured;
    private static Path output;
    private static String scenario, pendingSample;
    private static int nextAfterSample, stageTick, frames, firstScreenTick, reloadFrames;
    private static Screen lastScreen;
    private static long startedNanos, continuityStarts, startsBeforeReload, customFramesBeforeReload;
    private static CompletableFuture<Void> reload;
    private static Map<String, Object> recording;

    public AudioAcceptance() throws Exception {
        require("true".equals(System.getenv("GITHUB_ACTIONS")), "Hosted observer only");
        scenario = System.getProperty("themenuworks.audio.scenario", "");
        require(Set.of("baseline-dual", "menuworks-single-owner", "menuworks-dual").contains(scenario), "Unknown scenario");
        product = !scenario.equals("baseline-dual"); dual = !scenario.equals("menuworks-single-owner");
        output = Path.of(System.getProperty("themenuworks.audio.output")).toAbsolutePath().normalize();
        require(output.startsWith(Path.of(System.getenv("GITHUB_WORKSPACE")).resolve("run-audio")), "Output escaped disposable fixture");
        Files.createDirectories(output);
        REPORT.put("scenario", scenario); REPORT.put("runId", System.getenv("GITHUB_RUN_ID"));
        REPORT.put("harnessCommit", System.getenv("GITHUB_SHA")); REPORT.put("startedUtc", Instant.now().toString());
        REPORT.put("menuWorksProductSha256", product ? PRODUCT_HASH : "absent baseline");
        REPORT.put("musicProductSha256", MUSIC_HASH); REPORT.put("checks", CHECKS); REPORT.put("captures", CAPTURES);
        REPORT.put("recordings", RECORDINGS); REPORT.put("audioDriver", System.getenv("ALSOFT_DRIVERS"));
        require("pulse".equals(System.getenv("ALSOFT_DRIVERS")), "Null driver cannot prove output audio");
        require(Runtime.version().feature() == 21, "Java version mismatch");
        Map<String, String> versions = new LinkedHashMap<>();
        for (String id : List.of("minecraft", "neoforge", "crmp", "fancymenu", "drippyloadingscreen", "konkrete", "melody"))
            versions.put(id, ModList.get().getModContainerById(id).orElseThrow().getModInfo().getVersion().toString());
        require(versions.equals(Map.of("minecraft", "1.21.1", "neoforge", "21.1.249", "crmp", "0.1.0-beta.2",
                "fancymenu", "3.9.12", "drippyloadingscreen", "3.1.5", "konkrete", "1.9.9", "melody", "1.0.10")), "Dependency version mismatch: " + versions);
        REPORT.put("versions", versions);
        Path music = ModList.get().getModFileById("crmp").getFile().getFilePath();
        require(Files.size(music) == 950141 && hash(music).equals(MUSIC_HASH), "Loaded music binary is not the approved beta.2");
        require(ModList.get().isLoaded("themenuworks") == product, "Wrong product presence");
        if (product) require(hash(Path.of(System.getProperty("themenuworks.audio.product"))).equals(PRODUCT_HASH), "Menu Works bytes changed");
        Object provider = field(ImmediateWindowHandler.class, "provider").get(null);
        REPORT.put("selectedProviderClass", provider.getClass().getName());
        require(provider.getClass().getName().equals(product ? "dev.anya.themenuworks.bootstrap.BootstrapWindow" :
                "de.keksuccino.drippyloadingscreen.earlywindow.window.DrippyEarlyWindowProvider"), "Unexpected actual selected provider");
        check("exact-packaged-runtime", "Java 21, Minecraft 1.21.1, NeoForge 21.1.249 and frozen binaries verified in production forgeclient");
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::sound);
        NeoForge.EVENT_BUS.addListener(this::streaming);
        NeoForge.EVENT_BUS.addListener(this::staticSound);
        active = true;
    }

    private void sound(PlaySoundEvent event) {
        SoundInstance sound = event.getOriginalSound();
        if (sound.getSource() != SoundSource.MUSIC) return;
        CANCELLED.put(sound, event.getSound() == null);
        Map<String, Object> row = describe(sound); row.put("kind", "PlaySoundEvent");
        row.put("cancelled", event.getSound() == null); addEvent(row);
    }
    private void streaming(PlayStreamingSourceEvent event) { sourceStarted(event); }
    private void staticSound(PlaySoundSourceEvent event) { sourceStarted(event); }
    private static void sourceStarted(net.neoforged.neoforge.client.event.sound.SoundEvent.SoundSourceEvent event) {
        try {
            soundExecutor = (Executor) field(event.getEngine().getClass(), "executor").get(event.getEngine());
            int source = field(Channel.class, "source").getInt(event.getChannel());
            SoundInstance sound = event.getSound(); CHANNELS.remove(source);
            if (sound.getSource() != SoundSource.MUSIC) return;
            CHANNELS.put(source, sound);
            Map<String, Object> row = describe(sound); row.put("kind", event.getClass().getSimpleName());
            row.put("sourceId", source); row.put("resolvedSound", sound.getSound().getLocation().toString()); addEvent(row);
            require(sound.getSound().getLocation().getNamespace().equals("menuworks_audio"), "Non-fixture music reached a live source");
        } catch (Throwable failure) { observationFailure = failure; }
    }
    private static void addEvent(Map<String, Object> row) {
        row.put("epochMillis", System.currentTimeMillis()); row.put("tick", ticks); row.put("stage", stage);
        if (EVENTS.size() < 4096) EVENTS.add(row); else observationFailure = new IllegalStateException("Event capacity exceeded");
    }
    private static Map<String, Object> describe(SoundInstance sound) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sound", sound.getLocation().toString()); result.put("class", sound.getClass().getName());
        return result;
    }
    private static void requestSample() throws Exception {
        fancyAudio = field(Class.forName(GLOBAL), "currentMenuMusic").get(null);
        if (soundExecutor == null || !SAMPLE_PENDING.compareAndSet(false, true)) return;
        soundExecutor.execute(() -> {
            try {
                List<Map<String, Object>> playing = new ArrayList<>();
                for (var entry : CHANNELS.entrySet()) {
                    Map<String, Object> row = alSource(entry.getKey());
                    if (!row.isEmpty()) { row.putAll(describe(entry.getValue())); row.put("owner", "Minecraft SoundManager"); playing.add(row); }
                }
                Object fancy = fancyAudio;
                if (fancy != null) {
                    int id = ((Number) fancy.getClass().getMethod("getALSource").invoke(fancy)).intValue();
                    Map<String, Object> row = alSource(id);
                    if (!row.isEmpty()) { row.put("owner", "FancyMenu direct OpenAL"); row.put("class", fancy.getClass().getName()); playing.add(row); }
                }
                Map<String, Object> sample = new LinkedHashMap<>(); sample.put("epochMillis", System.currentTimeMillis());
                sample.put("tick", ticks); sample.put("stage", stage); sample.put("playing", playing);
                sample.put("thread", Thread.currentThread().getName()); latestSample = sample;
                if (SAMPLES.size() < 16000) SAMPLES.add(sample); else throw new IllegalStateException("Sample capacity exceeded");
            } catch (Throwable failure) { observationFailure = failure; }
            finally { SAMPLE_PENDING.set(false); }
        });
    }
    private static Map<String, Object> alSource(int source) {
        if (source < 0 || !AL10.alIsSource(source)) return new LinkedHashMap<>();
        int state = AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE); float gain = AL10.alGetSourcef(source, AL10.AL_GAIN);
        Map<String, Object> row = new LinkedHashMap<>();
        if (state == AL10.AL_PLAYING && gain > 0.000001f) { row.put("sourceId", source); row.put("state", state); row.put("gain", gain); }
        return row;
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished) return;
        ticks++; if (startedNanos == 0) startedNanos = System.nanoTime();
        try {
            require(System.nanoTime() - startedNanos < 180_000_000_000L, "Audio UI acceptance timed out at stage " + stage);
            if (observationFailure != null) throw new IllegalStateException("Audio observation failed", observationFailure);
            requestSample();
            Minecraft mc = Minecraft.getInstance();
            if (pendingSample != null) {
                Path ack = output.resolve(pendingSample + ".ack.json");
                if (!Files.isRegularFile(ack)) return;
                require(Files.size(ack) < 32768, "Oversized recording acknowledgement");
                var receipt = JsonParser.parseString(Files.readString(ack)).getAsJsonObject();
                require(receipt.get("status").getAsString().equals("CAPTURED"), "Host audio capture failed");
                recording.put("after", diagnostics()); recording.put("afterAudio", latestSample);
                recording.put("ack", receipt); RECORDINGS.add(recording); pendingSample = null;
                enter(nextAfterSample); return;
            }
            if (stage == 0) {
                if (!(mc.screen instanceof TitleScreen) || !settled(150) || !voice() || !fancyReady()) return;
                REPORT.put("firstAudibleControlTick", ticks);
                require(Boolean.TRUE.equals(Class.forName(GLOBAL).getMethod("hasCustomMenuMusicTracks").invoke(null)) == dual, "FancyMenu track configuration was not applied");
                sample("native-title", product ? 10 : 90);
            } else if (stage == 10) {
                continuityStarts = count("starts");
                require(key(GLFW.GLFW_KEY_F8), "Registered F8 editor path was not handled"); enter(11);
            } else if (stage == 11) {
                if (!editorReady() || !settled(10)) return;
                sample("title-editor", 12);
            } else if (stage == 12) { require(key(GLFW.GLFW_KEY_P), "Preview key not handled"); enter(13);
            } else if (stage == 13) {
                if (!settled(10)) return; sample("editor-preview", 14);
            } else if (stage == 14) { key(GLFW.GLFW_KEY_P); press("Save"); enter(15);
            } else if (stage == 15) {
                if (!(mc.screen instanceof ConfirmScreen) || !settled(5)) return;
                require(mc.screen.getTitle().getString().equals("Use this title screen?"), "Wrong title opt-in"); press("Yes"); enter(16);
            } else if (stage == 16) {
                if (!screen(WORKS) || !settled(40) || !voice()) return;
                require(count("starts") == continuityStarts, "Editor/title opt-in interrupted or restarted CRMP music");
                check("real-title-entry-and-continuity", "Registered F8, P preview, Save and native Yes enabled the title; CRMP voice start count unchanged");
                sample("custom-title", 17);
            } else if (stage == 17) { press("Options"); enter(18);
            } else if (stage == 18) {
                if (!mc.screen.getClass().getSimpleName().equals("OptionsScreen") || !settled(10)) return;
                sample("native-options", 19);
            } else if (stage == 19) { press("Done"); enter(20);
            } else if (stage == 20) {
                if (!screen(WORKS) || !settled(10)) return;
                require(count("starts") == continuityStarts, "Native Options round trip restarted CRMP music");
                key(GLFW.GLFW_KEY_F8); enter(21);
            } else if (stage == 21) { if (!editorReady() || !settled(5)) return; press("More"); enter(22);
            } else if (stage == 22) { if (!settled(5)) return; press("Choose screen"); enter(23);
            } else if (stage == 23) { if (!settled(5)) return; press("Resource loading"); enter(24);
            } else if (stage == 24) { if (!editorReady() || !settled(5)) return; capture("resource-editor.png", "Resource phase editor; music observed separately"); press("Save"); enter(25);
            } else if (stage == 25) {
                if (!(mc.screen instanceof ConfirmScreen) || !settled(5)) return;
                require(mc.screen.getTitle().getString().equals("Use this resource loading screen?"), "Wrong loading opt-in"); press("Yes"); enter(30);
            } else if (stage == 30) {
                if (!screen(WORKS) || !settled(20) || !voice()) return;
                startsBeforeReload = count("starts"); customFramesBeforeReload = ((Number) loadingDiagnostics().get("customFrames")).longValue();
                CHANNELS.clear(); reload = mc.reloadResourcePacks(); enter(31);
            } else if (stage == 31) {
                if (!reload.isDone() || !screen(WORKS) || !settled(150) || !voice() || !fancyReady()) return;
                reload.join(); require(reloadFrames > 0 && reloadCaptured, "Actual reload lacked a final-frame capture");
                require(((Number) loadingDiagnostics().get("customFrames")).longValue() > customFramesBeforeReload, "Preserved later overlay did not render");
                require(count("starts") > startsBeforeReload, "CRMP did not resume after actual sound-engine reload");
                check("actual-reload-audio-recovery", "Actual reload future completed; unchanged later overlay rendered; CRMP resumed on the real audio engine");
                sample("after-resource-reload", 40);
            } else if (stage == 40) {
                // The preceding recording acknowledgement just entered this
                // stage. Let ordinary frames settle before probing or sampling.
                if (!settled(3) || !voice() || !fancyReady()) return;
                SoundInstance probe = SimpleSoundInstance.forMusic(SoundEvent.createVariableRangeEvent(ResourceLocation.parse("minecraft:music.menu")));
                long before = count("suppressedVanilla"); mc.getSoundManager().play(probe);
                require(count("suppressedVanilla") == before + 1 && Boolean.TRUE.equals(CANCELLED.get(probe)) && !mc.getSoundManager().isActive(probe), "Vanilla music suppression failed");
                check("vanilla-negative-control", "Safe 997 Hz vanilla-menu override was cancelled by CRMP before a playing source");
                sample("vanilla-suppressed", 41);
            } else if (stage == 41) { require(key(GLFW.GLFW_KEY_F6), "F6 vanilla return not handled"); enter(42);
            } else if (stage == 42) {
                if (!(mc.screen instanceof TitleScreen) || !settled(20) || !voice()) return;
                sample("vanilla-fallback", 90);
            } else if (stage == 90) {
                check("ui-audio-observation-complete", "Original screenshots and sink recordings belong to this process; no private asset or world was loaded");
                finished = true; REPORT.put("status", "PASS"); REPORT.put("clientTicks", ticks);
                REPORT.put("finishedUtc", Instant.now().toString()); REPORT.put("finalDiagnostics", diagnostics());
                REPORT.put("scope", "UI and audio fixture acceptance; coexistence classification is determined from captured PCM, not screenshot appearance");
                writeReport(); press("Quit Game"); System.out.println("[MenuWorksAudio] PASS " + scenario);
            }
        } catch (Throwable failure) { fail(failure); }
    }

    public static void afterFrame(Object renderedOverlay) {
        if (!active || finished) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (renderedOverlay != null || mc.getOverlay() != null) { lastScreen = null; frames = 0; }
            else if (mc.screen == lastScreen) frames++;
            else { lastScreen = mc.screen; frames = 1; firstScreenTick = ticks; }
            if (stage == 31 && renderedOverlay != null) {
                reloadFrames++;
                Map<String, Object> diagnostics = loadingDiagnostics();
                if (!reloadCaptured && ((Number) diagnostics.get("customFrames")).longValue() > customFramesBeforeReload) {
                    capture("actual-resource-reload.png", "After actual GameRenderer.render returned; unchanged Menu Works later overlay over installed Drippy");
                    REPORT.put("reloadCaptureDiagnostics", diagnostics); REPORT.put("reloadOverlayClass", renderedOverlay.getClass().getName());
                    reloadCaptured = true;
                }
            }
        } catch (Throwable failure) { observationFailure = failure; }
    }
    private static boolean settled(int minimum) { return Minecraft.getInstance().getOverlay() == null && Minecraft.getInstance().screen == lastScreen && frames >= 3 && ticks - firstScreenTick >= minimum && ticks - stageTick >= 3; }
    private static boolean screen(String name) { return Minecraft.getInstance().screen != null && Minecraft.getInstance().screen.getClass().getName().equals(name); }
    private static boolean editorReady() throws Exception {
        if (!screen(EDITOR)) return false;
        var method = Minecraft.getInstance().screen.getClass().getDeclaredMethod("assetsReady"); method.setAccessible(true);
        return Boolean.TRUE.equals(method.invoke(Minecraft.getInstance().screen));
    }
    private static void enter(int next) { stage = next; stageTick = ticks; }
    private static boolean voice() throws Exception { Map<String, Object> d = diagnostics(); return Boolean.TRUE.equals(d.get("voicePlaying")) && "crmp:menu".equals(d.get("sound")) && !Boolean.TRUE.equals(d.get("resourcesChanging")); }
    private static boolean fancyReady() {
        if (!dual) return true;
        Object stamp = latestSample.get("epochMillis");
        if (!(stamp instanceof Number time) || System.currentTimeMillis() - time.longValue() > 500) return false;
        Object playing = latestSample.get("playing");
        return playing instanceof List<?> list && list.stream().anyMatch(item -> item instanceof Map<?, ?> row && "FancyMenu direct OpenAL".equals(row.get("owner")));
    }
    private static long count(String key) throws Exception { return ((Number) diagnostics().get(key)).longValue(); }
    @SuppressWarnings("unchecked") private static Map<String, Object> diagnostics() throws Exception { return new LinkedHashMap<>((Map<String, Object>) Class.forName(CRMP).getMethod("diagnostics").invoke(null)); }
    @SuppressWarnings("unchecked") private static Map<String, Object> loadingDiagnostics() throws Exception {
        Object runtime = Class.forName("dev.anya.themenuworks.client.ClientRuntime").getField("INSTANCE").get(null);
        Object service = field(runtime.getClass(), "loadingScenes").get(runtime);
        return new LinkedHashMap<>((Map<String, Object>) service.getClass().getMethod("diagnostics").invoke(service));
    }
    private static void sample(String name, int next) throws Exception {
        require(settled(3) && voice(), "Recording requested before a settled audible menu");
        capture(name + ".png", "Actual UI context; sound evidence is the accompanying private-sink PCM capture");
        recording = new LinkedHashMap<>(); recording.put("name", name); recording.put("before", diagnostics());
        recording.put("beforeAudio", latestSample); recording.put("screenClass", Minecraft.getInstance().screen.getClass().getName());
        pendingSample = name; nextAfterSample = next;
        atomic(output.resolve("capture-request.json"), Map.of("name", name, "epochMillis", System.currentTimeMillis(), "scenario", scenario, "expectedFancyTone", dual, "crmpToneHz", 440, "fancyToneHz", 660, "vanillaProbeHz", 997));
    }
    private static void capture(String file, String scope) throws Exception {
        try (NativeImage image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) { image.writeToFile(output.resolve(file)); }
        CAPTURES.add(Map.of("file", file, "epochMillis", System.currentTimeMillis(), "tick", ticks, "stage", stage, "scope", scope, "screenClass", Minecraft.getInstance().screen == null ? "null" : Minecraft.getInstance().screen.getClass().getName()));
    }
    private static void press(String label) {
        Screen screen = Minecraft.getInstance().screen;
        for (var child : screen.children()) if (child instanceof AbstractButton button && (button.getMessage().getString().equals(label) || button.getMessage().getString().equals(label + "..."))) {
            require(button.visible && button.active, "Unavailable button: " + label);
            double x = button.getX() + button.getWidth() / 2d, y = button.getY() + button.getHeight() / 2d;
            require(screen.mouseClicked(x, y, 0), "Actual screen mouse handler rejected " + label); screen.mouseReleased(x, y, 0); return;
        }
        throw new IllegalStateException("Expected visible button missing: " + label);
    }
    private static boolean key(int key) {
        Screen screen = Minecraft.getInstance().screen;
        ScreenEvent.KeyPressed.Pre pre = new ScreenEvent.KeyPressed.Pre(screen, key, 0, 0); NeoForge.EVENT_BUS.post(pre);
        if (pre.isCanceled() || screen.keyPressed(key, 0, 0)) return true;
        ScreenEvent.KeyPressed.Post post = new ScreenEvent.KeyPressed.Post(screen, key, 0, 0); NeoForge.EVENT_BUS.post(post); return post.isCanceled();
    }
    private static Field field(Class<?> type, String name) throws Exception {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; } catch (NoSuchFieldException ignored) { }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }
    private static String hash(Path path) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private static void check(String id, String detail) { CHECKS.add(Map.of("id", id, "detail", detail, "tick", ticks, "status", "PASS")); }
    private static void atomic(Path path, Object value) throws Exception {
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp"); Files.writeString(temporary, JSON.toJson(value) + "\n");
        Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
    private static void writeReport() throws Exception {
        atomic(output.resolve("observer-result.json"), REPORT);
        synchronized (EVENTS) { atomic(output.resolve("sound-events.json"), EVENTS); }
        synchronized (SAMPLES) { atomic(output.resolve("channel-samples.json"), SAMPLES); }
    }
    private static void fail(Throwable failure) {
        finished = true; REPORT.put("status", "FAIL"); REPORT.put("failedStage", stage); REPORT.put("error", failure.toString());
        try { REPORT.put("finalDiagnostics", diagnostics()); writeReport(); } catch (Exception ignored) { }
        failure.printStackTrace(); Minecraft.getInstance().stop();
    }
}
