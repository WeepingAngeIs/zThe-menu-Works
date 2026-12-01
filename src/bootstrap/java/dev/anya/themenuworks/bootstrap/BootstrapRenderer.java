package dev.anya.themenuworks.bootstrap;

import dev.anya.themenuworks.assets.DecodedAsset;
import dev.anya.themenuworks.layout.Element;
import dev.anya.themenuworks.layout.Kind;
import dev.anya.themenuworks.layout.Layout;
import dev.anya.themenuworks.layout.LayoutGeometry;
import dev.anya.themenuworks.layout.Resolved;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.lwjgl.opengl.GL32C.*;

/**
 * Original shader/rectangle renderer for the early SERVICE layer. It draws a complete scene into
 * its own framebuffer before committing to FML's already-rendered native framebuffer.
 * No Minecraft classes, third-party font, Drippy renderer, or audio engine are involved.
 */
final class BootstrapRenderer implements AutoCloseable {
    private static final int MAX_FRAMEBUFFER_PIXELS = 4 * 1024 * 1024;
    private static final long MAX_TEXTURE_BYTES = 64L * 1024 * 1024;
    private static final int VERTEX_FLOATS = 8;
    private static final int BUFFER_FLOATS = 6 * VERTEX_FLOATS * 512;
    private static final long STEP_NANOS = 3_000_000L;
    private final Layout layout;
    private final Map<String, Texture> textures = new LinkedHashMap<>();
    private final long animationStarted = System.nanoTime();
    private FloatBuffer vertices;
    private int program, vao, vbo, whiteTexture, framebuffer, framebufferTexture;
    private int inverseSizeUniform, samplerUniform;
    private int targetWidth, targetHeight, batchTexture;
    private long stagingBytes, allocatedTextureBytes, maxStepNanos;
    private boolean closed;

    BootstrapRenderer(Layout layout, Map<String, DecodedAsset> assets) {
        this.layout = layout;
        long total = 0;
        for (Map.Entry<String, DecodedAsset> entry : assets.entrySet()) {
            DecodedAsset asset = entry.getValue();
            long bytes = 4L * asset.width() * asset.height();
            total = Math.addExact(total, bytes);
            if (total > MAX_TEXTURE_BYTES) throw new IllegalArgumentException("Bootstrap texture budget exceeded");
            textures.put(entry.getKey(), new Texture(asset));
        }
    }

    boolean ready() {
        return !closed && textures.values().stream().allMatch(texture -> texture.uploadedFrame >= 0);
    }

    long nativePixelBytes() { return stagingBytes + (vertices == null ? 0 : 4L * BUFFER_FLOATS); }
    long gpuBytes() {
        return allocatedTextureBytes + 4L * targetWidth * targetHeight
                + (vbo == 0 ? 0 : 4L * BUFFER_FLOATS) + (whiteTexture == 0 ? 0 : 4);
    }
    long maxStepNanos() { return maxStepNanos; }
    int animationFrame() {
        Texture texture = textures.get("builtin:orbit.gif");
        return texture == null ? -1 : texture.uploadedFrame;
    }

    /** GL calls and texture uploads remain on the current FML/Minecraft render-context thread. */
    boolean draw(int width, int height, float progress, boolean determinate, String status, int alpha) {
        if (closed) return false;
        long started = System.nanoTime();
        try (GlState previous = new GlState()) {
            ensureGl(width, height);
            long deadline = started + STEP_NANOS;
            long elapsed = Math.max(0, (started - animationStarted) / 1_000_000L);
            for (Texture texture : textures.values()) {
                if (System.nanoTime() >= deadline) break;
                int wanted = texture.uploadedFrame < 0 ? 0 : texture.asset.frameIndex(elapsed);
                if (wanted != texture.uploadedFrame || texture.cursor != 0) texture.prepare(wanted, deadline);
            }
            if (!ready()) return false;
            if (LayoutGeometry.controlsOverlap(layout, width, height)) {
                throw new IllegalArgumentException("Bootstrap indicators overlap");
            }

            int nativeTarget = previous.drawFramebuffer;
            if (nativeTarget == 0) throw new IllegalStateException("Native bootstrap framebuffer is not active");
            glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
            glViewport(0, 0, width, height);
            glDisable(GL_SCISSOR_TEST);
            glDisable(GL_DEPTH_TEST);
            glDisable(GL_CULL_FACE);
            glColorMask(true, true, true, true);
            glEnable(GL_BLEND);
            glBlendEquationSeparate(GL_FUNC_ADD, GL_FUNC_ADD);
            glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            glUseProgram(program);
            glUniform2f(inverseSizeUniform, 2.0f / width, 2.0f / height);
            glUniform1i(samplerUniform, 0);
            glActiveTexture(GL_TEXTURE0);
            if (previous.hasSamplers) GL33C.glBindSampler(0, 0);
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            vertices.clear();
            batchTexture = 0;

            // Complete opaque base, independent of any file-backed background.
            plainQuad(0, 0, width, height, 0xFF102435, 0xFF1C1838, whiteTexture);
            // A small original accent remains behind the editable content.
            double unit = LayoutGeometry.scale(width, height);
            plainQuad(0, 0, width, Math.max(2, 3 * unit), 0xFF8FE0D2, 0xFF8FE0D2, whiteTexture);

            Map<String, Resolved> positions = LayoutGeometry.resolve(layout, width, height);
            int decorativeBudget = 512;
            for (boolean background : new boolean[]{true, false}) {
                for (Element element : layout.elements) {
                    if (element.background != background || element.kind.isProtected()) continue;
                    Resolved resolved = positions.get(element.id);
                    if (!drawable(resolved)) continue;
                    if (element.kind == Kind.RECT) {
                        elementQuad(element, resolved, -element.width / 2, -element.height / 2,
                                element.width, element.height, element.color, whiteTexture);
                    }
                    if (!element.asset.isBlank() && (element.kind == Kind.IMAGE || element.kind == Kind.RECT)) {
                        Texture texture = textures.get(element.asset);
                        if (texture == null || texture.uploadedFrame < 0) {
                            throw new IllegalStateException("Bootstrap texture is not ready");
                        }
                        double imageWidth = element.width, imageHeight = element.height;
                        if (element.keepAspect) {
                            double fit = Math.min(imageWidth / texture.asset.width(), imageHeight / texture.asset.height());
                            imageWidth = texture.asset.width() * fit;
                            imageHeight = texture.asset.height() * fit;
                        }
                        elementQuad(element, resolved, -imageWidth / 2, -imageHeight / 2,
                                imageWidth, imageHeight, 0xFFFFFFFF, texture.id);
                    }
                    if (element.kind == Kind.TEXT) {
                        decorativeBudget -= text(element, resolved, element.text, decorativeBudget);
                    }
                }
            }
            int statusBudget = 256;
            for (Element element : layout.elements) {
                if (!element.kind.isIndicator()) continue;
                Resolved resolved = positions.get(element.id);
                if (!drawable(resolved)) continue;
                if (element.kind == Kind.PROGRESS) progress(element, resolved, progress, determinate);
                else statusBudget -= text(element, resolved, status, statusBudget);
            }
            flush();

            // Native overlay fading is a whole-frame alpha, independent of decorative overdraw.
            glDisable(GL_BLEND);
            glColorMask(false, false, false, true);
            int opacity = Math.max(0, Math.min(255, alpha));
            plainQuad(0, 0, width, height, opacity << 24, opacity << 24, whiteTexture);
            flush();
            glColorMask(true, true, true, true);
            checkGl("offscreen scene");

            // Nothing has touched the native frame before this final complete-frame commit.
            glBindFramebuffer(GL_READ_FRAMEBUFFER, framebuffer);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, nativeTarget);
            glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_NEAREST);
            checkGl("scene commit");
            return opacity > 0;
        } finally {
            maxStepNanos = Math.max(maxStepNanos, System.nanoTime() - started);
        }
    }

    private void ensureGl(int width, int height) {
        if (width < 1 || height < 1 || width > 4096 || height > 4096
                || (long) width * height > MAX_FRAMEBUFFER_PIXELS) {
            throw new IllegalArgumentException("Bootstrap framebuffer exceeds its pixel budget");
        }
        glActiveTexture(GL_TEXTURE0);
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
        glPixelStorei(GL_UNPACK_ROW_LENGTH, 0);
        glPixelStorei(GL_UNPACK_SKIP_ROWS, 0);
        glPixelStorei(GL_UNPACK_SKIP_PIXELS, 0);
        if (program == 0) {
            program = createProgram();
            inverseSizeUniform = glGetUniformLocation(program, "uPixelsToClip");
            samplerUniform = glGetUniformLocation(program, "uImage");
            if (inverseSizeUniform < 0 || samplerUniform < 0) throw new IllegalStateException("Missing bootstrap shader uniforms");
            vertices = MemoryUtil.memAllocFloat(BUFFER_FLOATS);
            vao = glGenVertexArrays();
            vbo = glGenBuffers();
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            glBufferData(GL_ARRAY_BUFFER, 4L * BUFFER_FLOATS, GL_STREAM_DRAW);
            glEnableVertexAttribArray(0);
            glEnableVertexAttribArray(1);
            glEnableVertexAttribArray(2);
            glVertexAttribPointer(0, 2, GL_FLOAT, false, 4 * VERTEX_FLOATS, 0L);
            glVertexAttribPointer(1, 2, GL_FLOAT, false, 4 * VERTEX_FLOATS, 8L);
            glVertexAttribPointer(2, 4, GL_FLOAT, false, 4 * VERTEX_FLOATS, 16L);
            whiteTexture = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, whiteTexture);
            textureParameters();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer white = stack.malloc(4);
                white.putInt(-1).flip();
                glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, white);
            }
        }
        if (targetWidth != width || targetHeight != height) {
            if (framebuffer != 0) glDeleteFramebuffers(framebuffer);
            if (framebufferTexture != 0) glDeleteTextures(framebufferTexture);
            framebuffer = glGenFramebuffers();
            framebufferTexture = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, framebufferTexture);
            textureParameters();
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
            glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, framebufferTexture, 0);
            if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) {
                throw new IllegalStateException("Bootstrap framebuffer is incomplete");
            }
            targetWidth = width;
            targetHeight = height;
        }
        checkGl("renderer preparation");
    }

    private static void textureParameters() {
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    }

    private static boolean drawable(Resolved resolved) {
        return resolved != null && resolved.visible() && resolved.width() > 0 && resolved.height() > 0;
    }

    private void progress(Element element, Resolved resolved, float progress, boolean determinate) {
        double left = -element.width / 2, top = -element.height / 2;
        elementQuad(element, resolved, left, top, element.width, element.height, 0xFF91B5C2, whiteTexture);
        elementQuad(element, resolved, left + 1, top + 1, element.width - 2, element.height - 2, 0xFF1A2A3F, whiteTexture);
        if (determinate && Float.isFinite(progress)) {
            double fraction = Math.max(0, Math.min(1, progress));
            double filled = (element.width - 4) * fraction;
            if (filled > 0) elementQuad(element, resolved, left + 2, top + 2, filled, element.height - 4,
                    element.color, whiteTexture);
        }
        // An absent/zero-step FML meter stays empty. No simulated overall launch percentage.
    }

    private int text(Element element, Resolved resolved, String source, int budget) {
        if (budget <= 0) return 0;
        String value = BootstrapGlyphs.textForGlyphs(source, Math.min(128, budget));
        if (value.isEmpty()) return 0;
        double bitmapWidth = value.length() * 6.0 - 1;
        double pixel = Math.min(Math.max(1, element.width - 4) / bitmapWidth,
                Math.max(1, element.height - 2) / 7.0);
        double left = -bitmapWidth * pixel / 2;
        double top = -7 * pixel / 2;
        for (int index = 0; index < value.length(); index++) {
            int[] glyph = BootstrapGlyphs.GLYPHS.get(value.charAt(index));
            for (int row = 0; row < 7; row++) {
                int column = 0;
                while (column < 5) {
                    while (column < 5 && (glyph[row] & (1 << (4 - column))) == 0) column++;
                    int first = column;
                    while (column < 5 && (glyph[row] & (1 << (4 - column))) != 0) column++;
                    if (column > first) {
                        elementQuad(element, resolved, left + (index * 6 + first) * pixel,
                                top + row * pixel, (column - first) * pixel, pixel, element.color, whiteTexture);
                    }
                }
            }
        }
        return value.length();
    }

    private void elementQuad(Element element, Resolved resolved, double x, double y,
                             double width, double height, int color, int texture) {
        double radians = Math.toRadians(resolved.rotation());
        double cosine = Math.cos(radians), sine = Math.sin(radians);
        double scaleX = resolved.width() / element.width, scaleY = resolved.height() / element.height;
        double x0 = x * scaleX, x1 = (x + width) * scaleX;
        double y0 = y * scaleY, y1 = (y + height) * scaleY;
        double cx = resolved.centerX(), cy = resolved.centerY();
        quad(cx + x0 * cosine - y0 * sine, cy + x0 * sine + y0 * cosine,
                cx + x1 * cosine - y0 * sine, cy + x1 * sine + y0 * cosine,
                cx + x1 * cosine - y1 * sine, cy + x1 * sine + y1 * cosine,
                cx + x0 * cosine - y1 * sine, cy + x0 * sine + y1 * cosine,
                color, color, texture);
    }

    private void plainQuad(double x, double y, double width, double height, int top, int bottom, int texture) {
        quad(x, y, x + width, y, x + width, y + height, x, y + height, top, bottom, texture);
    }

    private void quad(double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy,
                      int topColor, int bottomColor, int texture) {
        if (batchTexture != texture || vertices.remaining() < VERTEX_FLOATS * 6) flush();
        batchTexture = texture;
        vertex(ax, ay, 0, 0, topColor);
        vertex(bx, by, 1, 0, topColor);
        vertex(cx, cy, 1, 1, bottomColor);
        vertex(ax, ay, 0, 0, topColor);
        vertex(cx, cy, 1, 1, bottomColor);
        vertex(dx, dy, 0, 1, bottomColor);
    }

    private void vertex(double x, double y, float u, float v, int color) {
        vertices.put((float) x).put((float) y).put(u).put(v)
                .put(((color >>> 16) & 255) / 255f).put(((color >>> 8) & 255) / 255f)
                .put((color & 255) / 255f).put((color >>> 24) / 255f);
    }

    private void flush() {
        if (vertices == null || vertices.position() == 0) return;
        int count = vertices.position() / VERTEX_FLOATS;
        vertices.flip();
        glBindTexture(GL_TEXTURE_2D, batchTexture);
        glBufferSubData(GL_ARRAY_BUFFER, 0L, vertices);
        glDrawArrays(GL_TRIANGLES, 0, count);
        vertices.clear();
    }

    private static int createProgram() {
        int vertex = 0, fragment = 0, result = 0;
        try {
            vertex = compile(GL_VERTEX_SHADER, """
                    #version 150 core
                    in vec2 aPoint;
                    in vec2 aUv;
                    in vec4 aTint;
                    uniform vec2 uPixelsToClip;
                    out vec2 vUv;
                    out vec4 vTint;
                    void main() {
                        vec2 corner = aPoint * uPixelsToClip + vec2(-1.0, -1.0);
                        gl_Position = vec4(corner.x, corner.y, 0.0, 1.0);
                        vUv = aUv;
                        vTint = aTint;
                    }
                    """);
            fragment = compile(GL_FRAGMENT_SHADER, """
                    #version 150 core
                    uniform sampler2D uImage;
                    in vec2 vUv;
                    in vec4 vTint;
                    out vec4 outputPixel;
                    void main() {
                        outputPixel = texture(uImage, vUv) * vTint;
                    }
                    """);
            result = glCreateProgram();
            glAttachShader(result, vertex);
            glAttachShader(result, fragment);
            glBindAttribLocation(result, 0, "aPoint");
            glBindAttribLocation(result, 1, "aUv");
            glBindAttribLocation(result, 2, "aTint");
            glLinkProgram(result);
            if (glGetProgrami(result, GL_LINK_STATUS) != GL_TRUE) {
                throw new IllegalStateException("Bootstrap shader link failed");
            }
            return result;
        } catch (RuntimeException | Error failure) {
            if (result != 0) glDeleteProgram(result);
            throw failure;
        } finally {
            if (vertex != 0) glDeleteShader(vertex);
            if (fragment != 0) glDeleteShader(fragment);
        }
    }

    private static int compile(int type, String source) {
        int shader = glCreateShader(type);
        glShaderSource(shader, source);
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) != GL_TRUE) {
            glDeleteShader(shader);
            throw new IllegalStateException("Bootstrap shader compilation failed");
        }
        return shader;
    }

    private static void checkGl(String stage) {
        int error = glGetError();
        if (error != GL_NO_ERROR) throw new IllegalStateException("Bootstrap GL failure in " + stage + ": " + error);
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        try (GlState ignored = new GlState()) {
            for (Texture texture : textures.values()) texture.close();
            textures.clear();
            if (framebuffer != 0) glDeleteFramebuffers(framebuffer);
            if (framebufferTexture != 0) glDeleteTextures(framebufferTexture);
            if (whiteTexture != 0) glDeleteTextures(whiteTexture);
            if (vbo != 0) glDeleteBuffers(vbo);
            if (vao != 0) glDeleteVertexArrays(vao);
            if (program != 0) glDeleteProgram(program);
        } finally {
            if (vertices != null) MemoryUtil.memFree(vertices);
            vertices = null;
            framebuffer = framebufferTexture = whiteTexture = vbo = vao = program = 0;
            targetWidth = targetHeight = 0;
            stagingBytes = allocatedTextureBytes = 0;
        }
    }

    private final class Texture implements AutoCloseable {
        final DecodedAsset asset;
        ByteBuffer staging;
        int id, uploadedFrame = -1, targetFrame, cursor;
        Texture(DecodedAsset asset) { this.asset = asset; }

        void prepare(int wanted, long deadline) {
            if (staging == null) {
                int bytes = Math.multiplyExact(Math.multiplyExact(asset.width(), asset.height()), 4);
                if (stagingBytes + bytes > MAX_TEXTURE_BYTES) throw new IllegalStateException("Bootstrap staging budget exceeded");
                staging = MemoryUtil.memAlloc(bytes);
                stagingBytes += bytes;
                id = glGenTextures();
                glBindTexture(GL_TEXTURE_2D, id);
                textureParameters();
                glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, asset.width(), asset.height(), 0,
                        GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
                allocatedTextureBytes += bytes;
            }
            if (cursor == 0) targetFrame = wanted;
            int[] pixels = asset.frame(targetFrame).pixels();
            int end = Math.min(pixels.length, cursor + 131072);
            for (; cursor < end; cursor++) {
                int color = pixels[cursor];
                int offset = cursor * 4;
                staging.put(offset, (byte) (color >>> 16));
                staging.put(offset + 1, (byte) (color >>> 8));
                staging.put(offset + 2, (byte) color);
                staging.put(offset + 3, (byte) (color >>> 24));
                if ((cursor & 2047) == 2047 && System.nanoTime() >= deadline) { cursor++; break; }
            }
            if (cursor == pixels.length) {
                staging.position(0).limit(staging.capacity());
                glBindTexture(GL_TEXTURE_2D, id);
                glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, asset.width(), asset.height(),
                        GL_RGBA, GL_UNSIGNED_BYTE, staging);
                uploadedFrame = targetFrame;
                cursor = 0;
            }
        }

        @Override public void close() {
            if (id != 0) glDeleteTextures(id);
            if (staging != null) MemoryUtil.memFree(staging);
            id = 0;
            staging = null;
        }
    }

    /** Save all GL state changed here so FML and the later game overlay retain their own state. */
    private static final class GlState implements AutoCloseable {
        final int program = glGetInteger(GL_CURRENT_PROGRAM);
        final int vao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        final int arrayBuffer = glGetInteger(GL_ARRAY_BUFFER_BINDING);
        final int unpackBuffer = glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        final int readFramebuffer = glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        final int drawFramebuffer = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        final int activeTexture = glGetInteger(GL_ACTIVE_TEXTURE);
        final int activeBinding = glGetInteger(GL_TEXTURE_BINDING_2D);
        final int textureZero;
        final boolean hasSamplers = GL.getCapabilities().OpenGL33;
        final int samplerZero;
        final int unpackAlignment = glGetInteger(GL_UNPACK_ALIGNMENT);
        final int unpackRowLength = glGetInteger(GL_UNPACK_ROW_LENGTH);
        final int unpackSkipRows = glGetInteger(GL_UNPACK_SKIP_ROWS);
        final int unpackSkipPixels = glGetInteger(GL_UNPACK_SKIP_PIXELS);
        final boolean blend = glIsEnabled(GL_BLEND), depth = glIsEnabled(GL_DEPTH_TEST);
        final boolean cull = glIsEnabled(GL_CULL_FACE), scissor = glIsEnabled(GL_SCISSOR_TEST);
        final int blendSrcRgb = glGetInteger(GL_BLEND_SRC_RGB), blendDstRgb = glGetInteger(GL_BLEND_DST_RGB);
        final int blendSrcAlpha = glGetInteger(GL_BLEND_SRC_ALPHA), blendDstAlpha = glGetInteger(GL_BLEND_DST_ALPHA);
        final int blendEquationRgb = glGetInteger(GL_BLEND_EQUATION_RGB), blendEquationAlpha = glGetInteger(GL_BLEND_EQUATION_ALPHA);
        final int[] viewport = new int[4];
        final boolean[] colorMask = new boolean[4];

        GlState() {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer values = stack.mallocInt(4);
                glGetIntegerv(GL_VIEWPORT, values);
                for (int index = 0; index < 4; index++) viewport[index] = values.get(index);
                ByteBuffer mask = stack.malloc(4);
                glGetBooleanv(GL_COLOR_WRITEMASK, mask);
                for (int index = 0; index < 4; index++) colorMask[index] = mask.get(index) != 0;
            }
            glActiveTexture(GL_TEXTURE0);
            textureZero = glGetInteger(GL_TEXTURE_BINDING_2D);
            samplerZero = hasSamplers ? glGetInteger(GL33C.GL_SAMPLER_BINDING) : 0;
            glActiveTexture(activeTexture);
        }

        @Override public void close() {
            glUseProgram(program);
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, arrayBuffer);
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER, unpackBuffer);
            glBindFramebuffer(GL_READ_FRAMEBUFFER, readFramebuffer);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            glColorMask(colorMask[0], colorMask[1], colorMask[2], colorMask[3]);
            enabled(GL_BLEND, blend);
            enabled(GL_DEPTH_TEST, depth);
            enabled(GL_CULL_FACE, cull);
            enabled(GL_SCISSOR_TEST, scissor);
            glBlendEquationSeparate(blendEquationRgb, blendEquationAlpha);
            glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
            glPixelStorei(GL_UNPACK_ALIGNMENT, unpackAlignment);
            glPixelStorei(GL_UNPACK_ROW_LENGTH, unpackRowLength);
            glPixelStorei(GL_UNPACK_SKIP_ROWS, unpackSkipRows);
            glPixelStorei(GL_UNPACK_SKIP_PIXELS, unpackSkipPixels);
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, textureZero);
            if (hasSamplers) GL33C.glBindSampler(0, samplerZero);
            glActiveTexture(activeTexture);
            glBindTexture(GL_TEXTURE_2D, activeBinding);
        }

        private static void enabled(int capability, boolean value) {
            if (value) glEnable(capability);
            else glDisable(capability);
        }
    }
}
