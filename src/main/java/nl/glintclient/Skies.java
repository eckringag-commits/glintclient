package nl.glintclient;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Custom skies. A sky is one image with the six sides of a box in 3 columns and 2 rows,
 * the same layout that OptiFine sky packs use.
 */
public final class Skies {
    private static final int FACE = 512;
    private static final List<String> BUILT_IN = List.of("Galaxy", "Starry Night", "Aurora", "Sunset", "Vaporwave",
            "Blood Moon", "Cotton Candy", "Emerald Nebula", "Deep Space", "Custom Colors", "Purple Sky", "Pink Sky",
            "Blue Sky", "Green Sky", "Red Sky", "Golden Sky", "Teal Sky", "Black Sky");

    /** Where a sky image lives: a normal file, or a file inside a zip. */
    private record Source(Path file, String entry, boolean fromPack) {
    }

    private static final class SkyTexture extends DynamicTexture {
        SkyTexture(NativeImage image) {
            super(() -> "glintclient_sky", image);
            this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
        }
    }

    private static volatile Map<String, Source> found = Map.of();
    private static volatile List<String> names = BUILT_IN;
    private static CompletableFuture<NativeImage> loading;
    /** The style that was last requested, and the one that is on screen. */
    private static String requested;
    private static String loaded;
    private static String loadedKey;
    private static SkyTexture texture;
    private static GpuBuffer cube;
    private static double angle;
    private static long lastFrame;
    /** Shown in the menu when a sky could not be loaded. */
    public static volatile String error;

    public static List<String> names() {
        return names;
    }

    public static String loaded() {
        return loaded;
    }

    public static Path folder() {
        return Config.dir().resolve("skies");
    }

    public static void openFolder() {
        try {
            Files.createDirectories(folder());
            Util.getPlatform().openPath(folder());
        } catch (IOException e) {
            Config.warn("skies folder", e);
        }
    }

    // ---- Finding skies ----

    public static void scan() {
        requested = null;
        CompletableFuture.runAsync(() -> {
            Map<String, Source> result = new LinkedHashMap<>();
            try {
                Files.createDirectories(folder());
            } catch (IOException e) {
                Config.warn("skies folder", e);
            }
            for (Path file : list(folder())) {
                String name = file.getFileName().toString();
                if (isImage(name)) result.put(name.substring(0, name.lastIndexOf('.')), new Source(file, null, false));
                else scanPack(file, result);
            }
            for (Path file : list(FabricLoader.getInstance().getGameDir().resolve("resourcepacks"))) {
                scanPack(file, result);
            }
            List<String> all = new ArrayList<>(BUILT_IN);
            result.keySet().removeAll(BUILT_IN);
            all.addAll(result.keySet());
            found = result;
            names = List.copyOf(all);
        });
    }

    private static List<Path> list(Path dir) {
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> files = Files.list(dir)) {
            return files.sorted().toList();
        } catch (IOException e) {
            Config.warn(dir.toString(), e);
            return List.of();
        }
    }

    private static boolean isImage(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg");
    }

    private static void scanPack(Path pack, Map<String, Source> result) {
        String name = pack.getFileName().toString();
        try {
            if (Files.isDirectory(pack)) {
                scanRoot(pack, name, pack, false, result);
            } else if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                try (FileSystem zip = FileSystems.newFileSystem(pack)) {
                    scanRoot(zip.getPath("/"), name.substring(0, name.length() - 4), pack, true, result);
                }
            }
        } catch (IOException | RuntimeException e) {
            Config.warn(name, e);
        }
    }

    private static void scanRoot(Path root, String name, Path pack, boolean zip, Map<String, Source> result)
            throws IOException {
        for (String mod : new String[] {"optifine", "mcpatcher"}) {
            Path sky = root.resolve("assets/minecraft/" + mod + "/sky");
            if (!Files.isDirectory(sky)) continue;
            try (Stream<Path> files = Files.walk(sky, 3)) {
                for (Path p : files.filter(f -> isImage(f.getFileName().toString())).sorted().toList()) {
                    String file = p.getFileName().toString();
                    String label = name.replaceAll("\u00a7.", "") + "/" + file.substring(0, file.lastIndexOf('.'));
                    result.putIfAbsent(label, zip ? new Source(pack, p.toString(), true) : new Source(p, null, true));
                }
            }
        }
    }

    // ---- Loading ----

    public static void tick() {
        if (loading != null && loading.isDone()) {
            try {
                NativeImage image = loading.join();
                if (texture != null) texture.close();
                texture = new SkyTexture(image);
                loadedKey = requested;
                loaded = requested.substring(0, requested.indexOf('|'));
                error = null;
            } catch (RuntimeException e) {
                Throwable cause = e.getCause() == null ? e : e.getCause();
                error = "Could not load this sky: " + cause.getMessage();
                System.err.println("[Glint Client] " + error);
            }
            loading = null;
        }
        String wanted = Modules.skyStyle.get();
        String key = key(wanted);
        if (!Modules.SKY.enabled || loading != null || key.equals(requested)) return;
        requested = key;
        if (key.equals(loadedKey)) return;
        Source source = found.get(wanted);
        loading = CompletableFuture.supplyAsync(() -> source == null ? paint(wanted) : read(source));
    }

    /** The name of a sky with everything that changes its picture. */
    static String key(String name) {
        if (!name.equals("Custom Colors")) return name + '|';
        return name + '|' + Modules.skyTop.get() + " " + Modules.skyHorizon.get() + " " + Modules.skyVivid.get() + " " + Modules.skyStars.on;
    }

    /** A small picture for the menu: the view towards the sunset, a little upwards. */
    static CompletableFuture<NativeImage> thumbnail(String name) {
        Source source = found.get(name);
        return CompletableFuture.supplyAsync(() -> {
            int size = 160;
            NativeImage out = new NativeImage(size, size, false);
            BufferedImage image = null;
            try {
                if (source != null) image = open(source);
            } catch (IOException e) {
                throw new IllegalStateException(e.getMessage(), e);
            }
            Painter painter = image == null ? painter(name) : null;
            double yaw = painter != null && List.of("Galaxy", "Aurora", "Emerald Nebula", "Deep Space").contains(name) ? brightest(painter) : 0;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int color;
                    if (image == null) {
                        color = painter.color(view((double) x / size, (double) y / size, yaw));
                    } else if (image.getWidth() * 2 == image.getHeight() * 3) {
                        // One of the sides around you.
                        int side = image.getWidth() / 3;
                        color = image.getRGB(side + x * side / size, side + y * side / size);
                    } else {
                        color = image.getRGB(x * image.getWidth() / size, y * image.getHeight() / size);
                    }
                    out.setPixel(x, y, 0xFF000000 | color);
                }
            }
            return out;
        });
    }

    private static Vector3f view(double x, double y, double yaw) {
        return new Vector3f(-1, (float) (1.05 - 1.1 * y), (float) (0.55 - 1.1 * x)).normalize().rotateY((float) yaw);
    }

    /** The side of the sky where most is going on. */
    private static double brightest(Painter painter) {
        double best = -1;
        double yaw = 0;
        for (int i = 0; i < 12; i++) {
            double light = 0;
            for (int n = 0; n < 256; n++) {
                int c = painter.color(view((n % 16 + 0.5) / 16, (n / 16 + 0.5) / 16, i * Math.PI / 6));
                light += (c >> 16 & 255) + (c >> 8 & 255) + (c & 255);
            }
            if (light > best) {
                best = light;
                yaw = i * Math.PI / 6;
            }
        }
        return yaw;
    }

    private static BufferedImage open(Source source) throws IOException {
        if (source.entry == null) return read(source.file);
        try (FileSystem zip = FileSystems.newFileSystem(source.file)) {
            return read(zip.getPath(source.entry));
        }
    }

    private static NativeImage read(Source source) {
        try {
            BufferedImage image = open(source);
            int w = image.getWidth();
            int h = image.getHeight();
            boolean box = w * 2 == h * 3;
            if (!box && source.fromPack) throw new IOException("not a 3:2 sky image (" + w + "x" + h + ")");
            return box ? copy(image) : panorama(image);
        } catch (IOException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    private static BufferedImage read(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path)) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) throw new IOException("not a readable image");
            return image;
        }
    }

    private static NativeImage copy(BufferedImage image) {
        // Very large packs are scaled down to keep memory use reasonable.
        int shrink = Math.max(1, (int) Math.ceil(image.getWidth() / 6144.0));
        int w = image.getWidth() / shrink;
        int h = image.getHeight() / shrink;
        NativeImage out = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) out.setPixel(x, y, image.getRGB(x * shrink, y * shrink));
        }
        return out;
    }

    /** Wraps any other picture (ideally a 360 degree panorama) around the sky. */
    private static NativeImage panorama(BufferedImage image) {
        return cube(d -> {
            double u = Math.atan2(d.z, d.x) / (Math.PI * 2) + 0.5;
            double v = Math.acos(Math.clamp(d.y, -1f, 1f)) / Math.PI;
            return image.getRGB(Math.min((int) (u * image.getWidth()), image.getWidth() - 1),
                    Math.min((int) (v * image.getHeight()), image.getHeight() - 1));
        });
    }

    private interface Painter {
        int color(Vector3f direction);
    }

    private static NativeImage cube(Painter painter) {
        NativeImage image = new NativeImage(FACE * 3, FACE * 2, false);
        for (int side = 0; side < 6; side++) {
            Matrix4f matrix = side(side);
            for (int y = 0; y < FACE; y++) {
                for (int x = 0; x < FACE; x++) {
                    Vector3f d = new Vector3f((x + 0.5f) / FACE * 2 - 1, -1, (y + 0.5f) / FACE * 2 - 1);
                    matrix.transformDirection(d).normalize();
                    image.setPixel(side % 3 * FACE + x, side / 3 * FACE + y, 0xFF000000 | painter.color(d));
                }
            }
        }
        return image;
    }

    /** Rotation of each side in the OptiFine layout: below, above, then around you. */
    private static Matrix4f side(int side) {
        float quarter = (float) (Math.PI / 2);
        Matrix4f m = new Matrix4f().rotateX(quarter).rotateZ(-quarter);
        return switch (side) {
            case 0 -> m.rotateX(-quarter);
            case 1 -> m.rotateX(quarter);
            case 2 -> m.rotateZ(quarter * 2);
            case 3 -> m.rotateZ(quarter * 3);
            case 5 -> m.rotateZ(quarter);
            default -> m;
        };
    }

    // ---- Built-in skies ----

    private static NativeImage paint(String name) {
        return cube(painter(name));
    }

    private static Painter painter(String name) {
        double vivid = Modules.skyVivid.get() / 100;
        int top = Colors.hsb(Modules.skyTop.get() / 360, vivid, 0.45);
        int horizon = Colors.hsb(Modules.skyHorizon.get() / 360, vivid * 0.8, 1);
        boolean stars = Modules.skyStars.on;
        return d -> switch (name) {
            case "Starry Night" -> add(gradient(d.y, 0x1B2A5C, 0x0A1030, 0x03050F), stars(d, 0.35));
            case "Aurora" -> add(add(gradient(d.y, 0x0A2A3A, 0x061028, 0x02040C), stars(d, 0.2)), aurora(d));
            case "Sunset" -> add(sun(d, gradient(d.y, 0xFF8A4A, 0xC04A88, 0x2A1E5C), 0xFFE0A0, 0.10),
                    clouds(d, 0xFF9A70, 0.45));
            case "Vaporwave" -> add(sun(d, gradient(d.y, 0xFF6AC8, 0x7A3AD0, 0x1A0A50), 0xFFD060, 0.28), stars(d, 0.12));
            case "Blood Moon" -> add(add(sun(d, gradient(d.y, 0x5A0A10, 0x25040A, 0x080104), 0xFF3A2A, 0.14),
                    stars(d, 0.12)), clouds(d, 0x601018, 0.4));
            case "Cotton Candy" -> add(gradient(d.y, 0xFFC0E0, 0xB0B8FF, 0x78B0F0), clouds(d, 0x503848, 0.9));
            case "Emerald Nebula" -> nebula(d, 0x021008, 0x10B060, 0x40FFD0);
            case "Custom Colors" -> {
                int color = gradient(d.y, horizon, Colors.lerp(horizon, top, 0.55), top);
                yield stars ? add(color, stars(d, 0.15 * Math.clamp(d.y * 3, 0, 1))) : color;
            }
            case "Purple Sky" -> gradient(d.y, 0xE0B0FF, 0x9A50E8, 0x3A1488);
            case "Pink Sky" -> gradient(d.y, 0xFFD8EC, 0xFF90C8, 0xC04090);
            case "Blue Sky" -> gradient(d.y, 0xB0E0FF, 0x4098FF, 0x1040B0);
            case "Green Sky" -> gradient(d.y, 0xD0FFD0, 0x50D080, 0x0A6040);
            case "Red Sky" -> gradient(d.y, 0xFFB090, 0xE03030, 0x500818);
            case "Golden Sky" -> gradient(d.y, 0xFFF4C0, 0xFFC040, 0xC06810);
            case "Teal Sky" -> gradient(d.y, 0xC8FFF4, 0x30C8C0, 0x085868);
            case "Black Sky" -> gradient(d.y, 0x202028, 0x0A0A10, 0x000000);
            case "Deep Space" -> nebula(d, 0x010106, 0x101C50, 0x305090);
            default -> nebula(d, 0x06031A, 0x6A20C8, 0xFF50B0);
        };
    }

    private static int gradient(float y, int horizon, int middle, int top) {
        double t = Math.clamp(y, 0f, 1f);
        return t < 0.35 ? Colors.lerp(horizon, middle, t / 0.35) : Colors.lerp(middle, top, (t - 0.35) / 0.65);
    }

    private static int nebula(Vector3f d, int dark, int a, int b) {
        double n = fbm(d.x * 2 + 5, d.y * 2, d.z * 2);
        double m = fbm(d.x * 3.5 - 9, d.y * 3.5 + 4, d.z * 3.5);
        // A brighter band across the sky, like the Milky Way.
        double band = Math.exp(-Math.pow((d.x * 0.5 + d.y * 0.75 - d.z * 0.35) * 2.6, 2));
        double cloud = Math.clamp((n - 0.35) * 2.2, 0, 1) * (0.35 + 0.65 * band);
        int color = add(dark, Colors.lerp(0, Colors.lerp(a, b, Math.clamp((m - 0.3) * 2, 0, 1)), cloud));
        return add(color, stars(d, 0.25 + band * 0.4));
    }

    private static int aurora(Vector3f d) {
        if (d.y < 0.02) return 0;
        double x = d.x / (d.y + 0.35);
        double z = d.z / (d.y + 0.35);
        double curtain = Math.abs(Math.sin(x * 1.6 + 2.2 * fbm(x * 0.7, z * 0.7, 3)));
        double light = Math.pow(1 - curtain, 3) * Math.min(1, d.y * 4) * (0.4 + fbm(x * 5, z * 0.8, 9));
        return Colors.lerp(0, Colors.lerp(0x20FF90, 0xA040FF, Math.clamp(d.y * 1.3, 0, 1)), Math.clamp(light, 0, 1));
    }

    private static int clouds(Vector3f d, int color, double amount) {
        if (d.y < 0) return 0;
        double n = fbm(d.x * 3 / (d.y + 0.3), 7, d.z * 3 / (d.y + 0.3));
        return Colors.lerp(0, color, Math.clamp((n - 0.45) * 3, 0, 1) * amount * Math.min(1, d.y * 5));
    }

    private static int sun(Vector3f d, int sky, int color, double size) {
        Vector3f at = new Vector3f(-0.95f, 0.3f, 0).normalize();
        double distance = Math.acos(Math.clamp(d.dot(at), -1f, 1f));
        double disc = Math.clamp((size - distance) * 80, 0, 1);
        double glow = 0.55 * Math.exp(-Math.max(0, distance - size) * 5);
        return Colors.lerp(add(sky, Colors.lerp(0, color, glow)), color, disc);
    }

    /** At most one star per cell; the box is divided in cells per side. */
    private static int stars(Vector3f d, double density) {
        double ax = Math.abs(d.x);
        double ay = Math.abs(d.y);
        double az = Math.abs(d.z);
        double u;
        double v;
        int face;
        if (ax >= ay && ax >= az) {
            face = d.x > 0 ? 0 : 1;
            u = d.y / ax;
            v = d.z / ax;
        } else if (ay >= az) {
            face = d.y > 0 ? 2 : 3;
            u = d.x / ay;
            v = d.z / ay;
        } else {
            face = d.z > 0 ? 4 : 5;
            u = d.x / az;
            v = d.y / az;
        }
        double cells = 40;
        double cu = (u + 1) / 2 * cells;
        double cv = (v + 1) / 2 * cells;
        int iu = (int) cu;
        int iv = (int) cv;
        if (hash(iu, iv, face) > density) return 0;
        double du = cu - iu - (0.2 + 0.6 * hash(iu, iv, face + 10));
        double dv = cv - iv - (0.2 + 0.6 * hash(iu, iv, face + 20));
        double bright = hash(iu, iv, face + 30);
        double light = Math.exp(-(du * du + dv * dv) / (0.002 + 0.008 * bright * bright)) * (0.4 + 0.6 * bright);
        return Colors.lerp(0, Colors.lerp(0xB0C8FF, 0xFFF0D8, hash(iu, iv, face + 40)), light);
    }

    private static int add(int a, int b) {
        int r = Math.min(255, (a >> 16 & 255) + (b >> 16 & 255));
        int g = Math.min(255, (a >> 8 & 255) + (b >> 8 & 255));
        int bl = Math.min(255, (a & 255) + (b & 255));
        return r << 16 | g << 8 | bl;
    }

    private static double fbm(double x, double y, double z) {
        double sum = 0;
        double size = 0.5;
        for (int i = 0; i < 5; i++) {
            sum += size * noise(x, y, z);
            x = x * 2 + 17;
            y = y * 2 + 31;
            z = z * 2 + 47;
            size /= 2;
        }
        return sum;
    }

    private static double noise(double x, double y, double z) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int iz = (int) Math.floor(z);
        double fx = smooth(x - ix);
        double fy = smooth(y - iy);
        double fz = smooth(z - iz);
        double result = 0;
        for (int i = 0; i < 8; i++) {
            int a = i & 1;
            int b = i >> 1 & 1;
            int c = i >> 2;
            result += hash(ix + a, iy + b, iz + c)
                    * (a == 1 ? fx : 1 - fx) * (b == 1 ? fy : 1 - fy) * (c == 1 ? fz : 1 - fz);
        }
        return result;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1440662683;
        h = (h ^ h >>> 13) * 1274126177;
        h = (h ^ h >>> 16) * 1103515245;
        return ((h ^ h >>> 15) & 0xFFFFFF) / (double) 0x1000000;
    }

    // ---- Drawing ----

    public static boolean active() {
        return Modules.SKY.enabled && texture != null;
    }

    private static GpuBuffer buildCube() {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(
                24 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            // A little inward, so the neighbouring side does not bleed in at the seams.
            float e = 0.5f / FACE;
            for (int i = 0; i < 6; i++) {
                Matrix4f m = side(i);
                float u0 = (i % 3 + e) / 3f;
                float u1 = (i % 3 + 1 - e) / 3f;
                float v0 = (i / 3 + e) / 2f;
                float v1 = (i / 3 + 1 - e) / 2f;
                builder.addVertex(m, -100, -100, -100).setUv(u0, v0).setColor(-1);
                builder.addVertex(m, -100, -100, 100).setUv(u0, v1).setColor(-1);
                builder.addVertex(m, 100, -100, 100).setUv(u1, v1).setColor(-1);
                builder.addVertex(m, 100, -100, -100).setUv(u1, v0).setColor(-1);
            }
            try (MeshData mesh = builder.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> "glintclient_sky_box",
                        GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, mesh.vertexBuffer());
            }
        }
    }

    public static void render() {
        if (!active()) return;
        if (cube == null) cube = buildCube();
        long now = System.nanoTime();
        double seconds = Math.min((now - lastFrame) / 1e9, 0.1);
        lastFrame = now;
        angle = (angle + seconds * Modules.skyRotation.get() * 0.01) % (Math.PI * 2);

        Minecraft mc = Minecraft.getInstance();
        float light = Modules.skyBrightness.f() / 100;
        GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTransform(
                new Matrix4f(RenderSystem.getModelViewMatrix()).rotateY((float) angle),
                new Vector4f(light, light, light, 1), new Vector3f(), new Matrix4f());
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer indexBuffer = indices.getBuffer(36);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "glintclient_sky", mc.getMainRenderTarget().getColorTextureView(), OptionalInt.empty(),
                mc.getMainRenderTarget().getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderPipelines.END_SKY);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transform);
            pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
            pass.setVertexBuffer(0, cube);
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(0, 0, 36, 1);
        }
    }
}
