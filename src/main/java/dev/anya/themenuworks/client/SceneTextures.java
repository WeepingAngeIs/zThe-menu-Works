package dev.anya.themenuworks.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.anya.themenuworks.assets.DecodedAsset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Render-thread-owned textures. Exactly one native/GPU image per asset, reused for animation. */
final class SceneTextures implements AutoCloseable {
    private final AssetBatch batch;
    private final Map<String, Texture> textures = new LinkedHashMap<>();
    private final long started = System.nanoTime();
    private boolean closed;
    private long maxStepNanos;

    SceneTextures(AssetBatch batch) {
        this.batch = batch;
        batch.decoded.forEach((name, asset) -> textures.put(name, new Texture(asset)));
    }

    boolean ready() { return !closed && textures.values().stream().allMatch(t -> t.location != null); }
    long decodedBytes() { return textures.values().stream().mapToLong(t -> t.asset.residentBytes()).sum(); }
    long maxStepNanos() { return maxStepNanos; }
    int uploadedFrame(String ref) { Texture t=textures.get(ref);return t==null?-1:t.frame; }
    long nativePixelBytes() { return textures.values().stream().filter(t->t.pixels!=null).mapToLong(t->4L*t.asset.width()*t.asset.height()).sum(); }

    void prepareStep() {
        long start = System.nanoTime();
        for (Texture texture : textures.values()) {
            if (texture.location == null) {
                texture.writeFrame(0, start + 3_000_000L);
                break;
            }
        }
        maxStepNanos = Math.max(maxStepNanos, System.nanoTime() - start);
    }

    ResourceLocation location(String ref) {
        Texture t = textures.get(ref);
        if (t == null || t.location == null) return null;
        return t.location;
    }
    DecodedAsset asset(String ref) { Texture t = textures.get(ref); return t == null ? null : t.asset; }

    void animate() {
        long start = System.nanoTime();
        long elapsed = (start - started) / 1_000_000L;
        // One shared work budget; never expand a GIF into one GPU texture per frame.
        for (Texture t : textures.values()) {
            if (System.nanoTime() - start > 3_000_000L) break;
            int frame = t.asset.frameIndex(elapsed);
            if (frame != t.frame || t.cursor != 0) t.writeFrame(frame, start + 3_000_000L);
        }
        maxStepNanos = Math.max(maxStepNanos, System.nanoTime() - start);
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        textures.values().forEach(Texture::close);
        textures.clear();
        batch.close();
    }

    private static final class Texture {
        final DecodedAsset asset;
        NativeImage pixels;
        DynamicTexture dynamic;
        ResourceLocation location;
        int frame = -1, targetFrame, cursor;
        Texture(DecodedAsset asset) { this.asset = asset; }

        void writeFrame(int wanted, long deadline) {
            if (pixels == null) pixels = new NativeImage(asset.width(), asset.height(), false);
            if (cursor == 0) targetFrame = wanted;
            int[] source = asset.frame(targetFrame).pixels();
            int end = Math.min(source.length, cursor + 131072);
            for (; cursor < end; cursor++) {
                int argb = source[cursor];
                pixels.setPixelRGBA(cursor % asset.width(), cursor / asset.width(),
                        (argb & 0xFF00FF00) | ((argb & 255) << 16) | ((argb >>> 16) & 255));
                if ((cursor & 2047) == 2047 && System.nanoTime() >= deadline) { cursor++; break; }
            }
            if (cursor == source.length) {
                if (dynamic == null) {
                    dynamic = new DynamicTexture(pixels);
                    location = Minecraft.getInstance().getTextureManager().register("themenuworks", dynamic);
                } else dynamic.upload();
                frame = targetFrame;
                cursor = 0;
            }
        }
        void close() {
            if (location != null) Minecraft.getInstance().getTextureManager().release(location);
            else if (pixels != null) pixels.close();
            pixels = null; dynamic = null; location = null;
        }
    }
}
