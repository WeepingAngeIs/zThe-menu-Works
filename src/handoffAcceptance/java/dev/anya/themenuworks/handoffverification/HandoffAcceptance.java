package dev.anya.themenuworks.handoffverification;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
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
@Mod(value = "themenuworks_handoff_acceptance", dist = Dist.CLIENT)
public final class HandoffAcceptance {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String WORKS = "dev.anya.themenuworks.client.WorksTitleScreen";
    private static final String EDITOR = "dev.anya.themenuworks.client.EditorScreen";
    private static final String CRMP = "dev.anya.crmp.client.ClientRuntime";
    private static final String GLOBAL = "de.keksuccino.fancymenu.customization.global.GlobalCustomizationHandler";
    private static final String PRODUCT_HASH = "d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404";
    private static final String MUSIC_HASH = "a35dbe21cc479a8783d5bffcbc52b24e850c4623d5948df02dbac782d8905e80";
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
    private static volatile boolean ownershipStarted;
    private static SoundInstance external;
    private static volatile String firstPostHandoffSound = "";
    private static volatile boolean recordPostHandoff;
    private static boolean active, finished, product, dual, reloadCaptured;
    private static Path output;
    private static String scenario, pendingSample;
    private static int nextAfterSample, stageTick, frames, firstScreenTick, reloadFrames;
    private static Screen lastScreen;
    private static long startedNanos, continuityStarts, startsBeforeReload, customFramesBeforeReload;
    private static CompletableFuture<Void> reload;
    private static Map<String, Object> recording;

    public HandoffAcceptance() throws Exception {
        require("true".equals(System.getenv("GITHUB_ACTIONS")), "Hosted observer only");
        scenario = System.getProperty("themenuworks.handoff.scenario", "");
        require(Set.of("beta3-menu-world-handoff").contains(scenario), "Unknown scenario");
        product = true; dual = false;
        output = Path.of(System.getProperty("themenuworks.handoff.output")).toAbsolutePath().normalize();
        require(output.startsWith(Path.of(System.getenv("GITHUB_WORKSPACE")).resolve("run-handoff")), "Output escaped disposable fixture");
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
        require(versions.equals(Map.of("minecraft", "1.21.1", "neoforge", "21.1.249", "crmp", "0.1.0-beta.3",
                "fancymenu", "3.9.12", "drippyloadingscreen", "3.1.5", "konkrete", "1.9.9", "melody", "1.0.10")), "Dependency version mismatch: " + versions);
        REPORT.put("versions", versions);
        Path music = ModList.get().getModFileById("crmp").getFile().getFilePath();
        require(Files.size(music) == 950191 && hash(music).equals(MUSIC_HASH), "Loaded music binary is not the approved beta.3");
        require(ModList.get().isLoaded("themenuworks") == product, "Wrong product presence");
        if (product) require(hash(Path.of(System.getProperty("themenuworks.handoff.product"))).equals(PRODUCT_HASH), "Menu Works bytes changed");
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
            if (sound.getClass().getName().equals("dev.anya.crmp.client.MusicVoice")) {
                ownershipStarted = true;
                if (recordPostHandoff && firstPostHandoffSound.isEmpty()) firstPostHandoffSound = sound.getLocation().toString();
            }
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
                sample.put("thread", Thread.currentThread().getName()); sample.put("ownershipStarted", ownershipStarted); latestSample = sample;
                require(playing.size() <= 1, "Overlapping actual music sources: " + playing);
                if (ownershipStarted) require(playing.stream().noneMatch(row -> String.valueOf(row.get("sound")).startsWith("minecraft:")), "Vanilla music after CRMP took ownership");
                require(playing.stream().noneMatch(row -> "FancyMenu direct OpenAL".equals(row.get("owner"))), "Unexpected FancyMenu music in single-owner fixture");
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
            require(System.nanoTime() - startedNanos < 300_000_000_000L, "Audio UI acceptance timed out at stage " + stage);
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
                if (!screen(WORKS) || !settled(100) || !voice("crmp:menu") || !sourcePlaying("crmp:menu")) return;
                require(Boolean.FALSE.equals(Class.forName(GLOBAL).getMethod("hasCustomMenuMusicTracks").invoke(null)), "FancyMenu single-owner fixture was not applied");
                sample("menu-start", 440, "crmp:menu", 10);
            } else if (stage == 10) { press("Multiplayer"); enter(11);
            } else if (stage == 11) {
                if (!settled(10)) return;
                require(mc.screen.getClass().getSimpleName().equals("JoinMultiplayerScreen"), "Title action did not open native multiplayer screen");
                capture("multiplayer-entry.png", "Actual custom title Multiplayer action and native server list");
                press("Direct Connection"); enter(12);
            } else if (stage == 12) {
                if (!settled(5)) return;
                require(mc.screen.getClass().getSimpleName().equals("DirectJoinServerScreen"), "Native Direct Connection screen missing");
                EditBox input = null;
                for (var child : mc.screen.children()) if (child instanceof EditBox box) { input = box; break; }
                require(input != null, "Address input missing");
                input.setValue(""); mc.screen.setFocused(input);
                for (char c : "127.0.0.1:25565".toCharArray()) require(mc.screen.charTyped(c, 0), "Native address input rejected text");
                capture("direct-connection.png", "Native address field contains only the disposable loopback server");
                press("Join Server"); enter(13);
            } else if (stage == 13) {
                if (mc.level == null || mc.player == null || mc.screen != null || !settled(80) || !voice("crmp:explore") || !sourcePlaying("crmp:explore")) return;
                require(mc.level.getDayTime() % 24000 < 13000, "Fixture did not start during day");
                check("actual-title-to-world", "Custom Multiplayer, native Direct Connection and Join Server connected to a disposable NeoForge server");
                sample("world-day", 550, "crmp:explore", 20);
            } else if (stage == 20) {
                external = SimpleSoundInstance.forMusic(SoundEvent.createVariableRangeEvent(ResourceLocation.parse("menuworks_audio:external")));
                mc.getSoundManager().play(external); enter(21);
            } else if (stage == 21) {
                if (!settled(10) || !mc.getSoundManager().isActive(external) || !sourcePlaying("menuworks_audio:external")) return;
                require(!Boolean.TRUE.equals(diagnostics().get("voicePlaying")), "CRMP did not yield to actual external MUSIC source");
                recordPostHandoff = true;
                atomic(output.resolve("server-request.json"), Map.of("action", "night"));
                sample("external-handoff", 880, "menuworks_audio:external", 22);
            } else if (stage == 22) {
                if (!Files.isRegularFile(output.resolve("server-night.ack.json"))) return;
                require(mc.level != null && mc.level.getDayTime() % 24000 >= 13000, "Server context change did not reach the client");
                if (!voice("crmp:night") || !sourcePlaying("crmp:night") || !settled(10)) return;
                require(!mc.getSoundManager().isActive(external), "External fixture still active when CRMP resumed");
                require(firstPostHandoffSound.equals("crmp:night"), "Stale first returning ambient track: " + firstPostHandoffSound);
                check("fresh-context-handoff", "Original 880 Hz external MUSIC naturally ended; first returning CRMP source used current nighttime context with no old daytime restart");
                sample("world-night", 770, "crmp:night", 30);
            } else if (stage == 30) { mc.pauseGame(false); enter(32);
            } else if (stage == 32) {
                if (!settled(5)) return;
                require(mc.screen.getClass().getSimpleName().equals("PauseScreen"), "Native pause entry point missing");
                capture("pause-disconnect.png", "Actual native pause menu before Disconnect");
                press("Disconnect"); enter(33);
            } else if (stage == 33) {
                if (mc.level != null || mc.getOverlay() != null || !settled(10)) return;
                if (mc.screen instanceof TitleScreen) return; // Allow the product's ordinary next-tick replacement.
                if (!screen(WORKS)) { require(key(GLFW.GLFW_KEY_ESCAPE), "Server list Back was not handled"); return; }
                if (!voice("crmp:menu") || !sourcePlaying("crmp:menu")) return;
                require(mc.player == null && !mc.getSoundManager().isActive(external), "World or external sound survived disconnect");
                check("actual-return-to-custom-title", "Native pause Disconnect and server-list Back returned to WorksTitleScreen with independent menu music");
                sample("menu-return", 440, "crmp:menu", 34);
            } else if (stage == 34) {
                startsBeforeReload = count("starts"); customFramesBeforeReload = ((Number) loadingDiagnostics().get("customFrames")).longValue();
                CHANNELS.clear(); reload = mc.reloadResourcePacks(); enter(31);
            } else if (stage == 31) {
                if (!reload.isDone() || !screen(WORKS) || !settled(100) || !voice("crmp:menu") || !sourcePlaying("crmp:menu")) return;
                reload.join(); require(reloadFrames > 0 && reloadCaptured, "Actual reload lacked a final-frame capture");
                require(((Number) loadingDiagnostics().get("customFrames")).longValue() > customFramesBeforeReload, "Preserved later overlay did not render");
                require(count("starts") > startsBeforeReload, "Beta.3 did not resume after actual sound-engine reload");
                check("beta3-reload-integration", "Unchanged later overlay rendered; exact beta.3 resumed on the real output engine");
                sample("after-reload", 440, "crmp:menu", 40);
            } else if (stage == 40) {
                if (!settled(3) || !voice("crmp:menu")) return;
                SoundInstance probe = SimpleSoundInstance.forMusic(SoundEvent.createVariableRangeEvent(ResourceLocation.parse("minecraft:music.menu")));
                long before = count("suppressedVanilla"); mc.getSoundManager().play(probe);
                require(count("suppressedVanilla") == before + 1 && Boolean.TRUE.equals(CANCELLED.get(probe)) && !mc.getSoundManager().isActive(probe), "Vanilla music suppression failed");
                sample("vanilla-suppressed", 440, "crmp:menu", 90);
            } else if (stage == 90) {
                check("beta3-coexistence-complete", "Real world connection, synthetic external handoff, native disconnect and reload completed with original PCM and screenshots");
                finished = true; REPORT.put("status", "PASS"); REPORT.put("clientTicks", ticks);
                REPORT.put("finishedUtc", Instant.now().toString()); REPORT.put("finalDiagnostics", diagnostics());
                REPORT.put("firstPostHandoffSound", firstPostHandoffSound);
                REPORT.put("scope", "Exact packaged pair with original loading mods, disposable world and synthetic external MUSIC; not another Cobblemon battle test");
                writeReport(); press("Quit Game"); System.out.println("[MenuWorksHandoff] PASS " + scenario);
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
    private static boolean voice(String sound) throws Exception {
        Map<String, Object> d = diagnostics();
        return Boolean.TRUE.equals(d.get("voicePlaying")) && sound.equals(d.get("sound")) && !Boolean.TRUE.equals(d.get("resourcesChanging"));
    }
    private static boolean sourcePlaying(String sound) {
        Object stamp = latestSample.get("epochMillis");
        if (!(stamp instanceof Number time) || System.currentTimeMillis() - time.longValue() > 500) return false;
        Object playing = latestSample.get("playing");
        return playing instanceof List<?> list && list.size() == 1 && list.get(0) instanceof Map<?, ?> row && sound.equals(row.get("sound"));
    }
    private static long count(String key) throws Exception { return ((Number) diagnostics().get(key)).longValue(); }
    @SuppressWarnings("unchecked") private static Map<String, Object> diagnostics() throws Exception { return new LinkedHashMap<>((Map<String, Object>) Class.forName(CRMP).getMethod("diagnostics").invoke(null)); }
    @SuppressWarnings("unchecked") private static Map<String, Object> loadingDiagnostics() throws Exception {
        Object runtime = Class.forName("dev.anya.themenuworks.client.ClientRuntime").getField("INSTANCE").get(null);
        Object service = field(runtime.getClass(), "loadingScenes").get(runtime);
        return new LinkedHashMap<>((Map<String, Object>) service.getClass().getMethod("diagnostics").invoke(service));
    }
    private static void sample(String name, int frequency, String sound, int next) throws Exception {
        require(settled(3) && sourcePlaying(sound), "Recording requested before a settled actual source: " + sound);
        capture(name + ".png", "Actual in-game context; original sink PCM and channel observations establish audio behavior");
        recording = new LinkedHashMap<>(); recording.put("name", name); recording.put("before", diagnostics());
        recording.put("beforeAudio", latestSample); recording.put("screenClass", screenClass());
        pendingSample = name; nextAfterSample = next;
        atomic(output.resolve("capture-request.json"), Map.of("name", name, "epochMillis", System.currentTimeMillis(), "scenario", scenario,
                "expectedToneHz", frequency, "expectedSound", sound));
    }
    private static String screenClass() { return Minecraft.getInstance().screen == null ? "world" : Minecraft.getInstance().screen.getClass().getName(); }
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
        try { capture("failure-context.png", "Original failure context; this is not passing evidence"); REPORT.put("finalDiagnostics", diagnostics()); writeReport(); } catch (Exception ignored) { }
        failure.printStackTrace(); Minecraft.getInstance().stop();
    }
}
