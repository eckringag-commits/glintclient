package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.Items;

/** The second layer of a skin (hair, hat, jacket, sleeves) as real blocks that stick out. */
public final class Skin3D extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Remembers per drawn player which parts are blocks now. */
    public interface Holder {
        int glintclient$parts();

        void glintclient$parts(int parts);
    }

    private static final int HAT = 0;
    private static final int JACKET = 1;
    private static final int RIGHT_ARM = 2;
    private static final int LEFT_ARM = 3;
    private static final int RIGHT_LEG = 4;
    private static final int LEFT_LEG = 5;

    /** Corners in sixteenths of a block, the direction and the pixel of the skin; 15 numbers per face. */
    private record Mesh(float[][] parts, float hat, float rest) {
    }

    private static final Map<String, Mesh> MADE = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Mesh> eldest) {
            return size() > 150;
        }
    };
    private static final Mesh NONE = new Mesh(new float[6][], 0, 0);
    private static final float[][] NORMALS = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};

    public Skin3D(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    /** Hides the flat layer where the blocks come. */
    public static void prepare(AvatarRenderState state) {
        prepare(state, false);
    }

    /** @param picture for the menu, also when the module is off */
    static void prepare(AvatarRenderState state, boolean picture) {
        Holder holder = (Holder) state;
        holder.glintclient$parts(0);
        if (!Modules.SKIN_3D.enabled && !picture || state.isInvisible || state.isSpectator || state.skin == null) return;
        if (state.distanceToCameraSq > 32 * 32 || Modules.skinWho.is("Only me") && !Wings.own(state)) return;
        Mesh mesh = mesh(state);
        if (mesh == NONE) return;
        boolean body = state.chestEquipment.isEmpty() || state.chestEquipment.is(Items.ELYTRA);
        int parts = 0;
        // Armor goes over it, so there the flat layer stays.
        if (state.showHat && Modules.skinHat.on && state.headEquipment.isEmpty()) parts |= 1 << HAT;
        if (Modules.skinBody.on && body && state.legsEquipment.isEmpty() && state.showJacket) parts |= 1 << JACKET;
        if (Modules.skinBody.on && body && state.showRightSleeve) parts |= 1 << RIGHT_ARM;
        if (Modules.skinBody.on && body && state.showLeftSleeve) parts |= 1 << LEFT_ARM;
        boolean legs = Modules.skinLegs.on && state.legsEquipment.isEmpty() && state.feetEquipment.isEmpty();
        if (legs && state.showRightPants) parts |= 1 << RIGHT_LEG;
        if (legs && state.showLeftPants) parts |= 1 << LEFT_LEG;
        if ((parts & 1 << HAT) != 0) state.showHat = false;
        if ((parts & 1 << JACKET) != 0) state.showJacket = false;
        if ((parts & 1 << RIGHT_ARM) != 0) state.showRightSleeve = false;
        if ((parts & 1 << LEFT_ARM) != 0) state.showLeftSleeve = false;
        if ((parts & 1 << RIGHT_LEG) != 0) state.showRightPants = false;
        if ((parts & 1 << LEFT_LEG) != 0) state.showLeftPants = false;
        holder.glintclient$parts(parts);
    }

    @Override
    public void submit(PoseStack stack, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        int parts = ((Holder) state).glintclient$parts();
        if (parts == 0 || state.isInvisible) return;
        Mesh mesh = mesh(state);
        if (mesh == NONE) return;
        PlayerModel model = getParentModel();
        ModelPart[] bones = {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
        Identifier skin = state.skin.body().texturePath();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        for (int i = 0; i < 6; i++) {
            float[] faces = mesh.parts[i];
            if ((parts & 1 << i) == 0 || faces == null || faces.length == 0) continue;
            stack.pushPose();
            bones[i].translateAndRotate(stack);
            out.submitCustomGeometry(stack, RenderTypes.entityCutoutNoCull(skin), (pose, vc) -> {
                for (int f = 0; f < faces.length; f += 15) {
                    float[] n = NORMALS[(int) faces[f + 12]];
                    for (int k = 0; k < 12; k += 3) {
                        vc.addVertex(pose, faces[f + k] / 16, faces[f + k + 1] / 16, faces[f + k + 2] / 16).setColor(-1)
                                .setUv(faces[f + 13], faces[f + 14]).setOverlay(overlay).setLight(light).setNormal(pose, n[0], n[1], n[2]);
                    }
                }
            });
            stack.popPose();
        }
    }

    /** How many faces the blocks of a player have; used by the automatic test. */
    public static int faces(AvatarRenderState state) {
        int n = 0;
        for (float[] part : mesh(state).parts) n += part == null ? 0 : part.length / 15;
        return n;
    }

    private static Mesh mesh(AvatarRenderState state) {
        Identifier id = state.skin.body().texturePath();
        boolean slim = state.skin.model() == PlayerModelType.SLIM;
        float hat = Modules.skinDepth.f();
        String key = id + (slim ? "|slim" : "|wide");
        Mesh old = MADE.get(key);
        if (old != null && (old == NONE || old.hat == hat)) return old;
        Mesh made = NONE;
        var texture = Minecraft.getInstance().getTextureManager().getTexture(id);
        try {
            if (texture instanceof DynamicTexture d) {
                // Not there yet: try again with the next frame.
                if (d.getPixels() == null) return NONE;
                made = build(d.getPixels(), slim, hat);
            } else {
                try (InputStream in = Minecraft.getInstance().getResourceManager().open(id); NativeImage image = NativeImage.read(in)) {
                    made = build(image, slim, hat);
                }
            }
        } catch (IOException | RuntimeException e) {
            Config.warn("3D skin", e);
        }
        MADE.put(key, made);
        return made;
    }

    private static Mesh build(NativeImage image, boolean slim, float hat) {
        if (image.getWidth() < 64 || image.getHeight() != image.getWidth()) return NONE;
        float rest = hat * 0.62f;
        int arm = slim ? 3 : 4;
        return new Mesh(new float[][] {
            part(image, 32, 0, 8, 8, 8, -4, -8, -4, hat),
            part(image, 16, 32, 8, 12, 4, -4, 0, -2, rest),
            part(image, 40, 32, arm, 12, 4, slim ? -2 : -3, -2, -2, rest),
            part(image, 48, 48, arm, 12, 4, -1, -2, -2, rest),
            part(image, 0, 32, 4, 12, 4, -2, 0, -2, rest),
            part(image, 0, 48, 4, 12, 4, -2, 0, -2, rest)}, hat, rest);
    }

    /** One box of the skin. Every pixel on a side becomes a block of the given thickness. */
    private static float[] part(NativeImage image, int u, int v, int w, int h, int d, float ox, float oy, float oz, float deep) {
        int[] size = {w, h, d};
        float[] from = {ox, oy, oz};
        // pixel[side][a][b]: place on the skin, or -1 when empty; a and b are the other two axes in the order x, y, z.
        int[][][] pixel = new int[6][][];
        for (int side = 0; side < 6; side++) {
            int axis = side / 2;
            int first = axis == 0 ? 1 : 0;
            int second = axis == 2 ? 1 : 2;
            pixel[side] = new int[size[first]][size[second]];
            for (int a = 0; a < size[first]; a++) {
                for (int b = 0; b < size[second]; b++) {
                    int px;
                    int py;
                    switch (side) {
                        case 0 -> { px = u + d - 1 - b; py = v + d + a; }
                        case 1 -> { px = u + d + w + b; py = v + d + a; }
                        case 2 -> { px = u + d + a; py = v + d - 1 - b; }
                        case 3 -> { px = u + d + w + a; py = v + d - 1 - b; }
                        case 4 -> { px = u + d + a; py = v + d + b; }
                        default -> { px = u + 2 * d + w + w - 1 - a; py = v + d + b; }
                    }
                    pixel[side][a][b] = solid(image, px, py) ? py * 64 + px : -1;
                }
            }
        }
        java.util.ArrayList<float[]> faces = new java.util.ArrayList<>();
        for (int side = 0; side < 6; side++) {
            int axis = side / 2;
            int first = axis == 0 ? 1 : 0;
            int second = axis == 2 ? 1 : 2;
            boolean high = side % 2 == 1;
            float inner = from[axis] + (high ? size[axis] : 0);
            float outer = inner + (high ? deep : -deep);
            for (int a = 0; a < size[first]; a++) {
                for (int b = 0; b < size[second]; b++) {
                    int p = pixel[side][a][b];
                    if (p < 0) continue;
                    float tu = (p % 64 + 0.5f) / 64;
                    float tv = (p / 64 + 0.5f) / 64;
                    // The blocks are spread a little, so they also fill the corners.
                    float a0 = edge(from[first], size[first], deep, a);
                    float a1 = edge(from[first], size[first], deep, a + 1);
                    float b0 = edge(from[second], size[second], deep, b);
                    float b1 = edge(from[second], size[second], deep, b + 1);
                    faces.add(face(axis, first, second, new float[][] {{outer, a0, b0}, {outer, a1, b0}, {outer, a1, b1}, {outer, a0, b1}}, side, tu, tv));
                    if (empty(pixel, size, side, first, second, a - 1, b)) {
                        faces.add(face(axis, first, second, new float[][] {{inner, a0, b0}, {outer, a0, b0}, {outer, a0, b1}, {inner, a0, b1}}, first * 2, tu, tv));
                    }
                    if (empty(pixel, size, side, first, second, a + 1, b)) {
                        faces.add(face(axis, first, second, new float[][] {{inner, a1, b0}, {outer, a1, b0}, {outer, a1, b1}, {inner, a1, b1}}, first * 2 + 1, tu, tv));
                    }
                    if (empty(pixel, size, side, first, second, a, b - 1)) {
                        faces.add(face(axis, first, second, new float[][] {{inner, a0, b0}, {outer, a0, b0}, {outer, a1, b0}, {inner, a1, b0}}, second * 2, tu, tv));
                    }
                    if (empty(pixel, size, side, first, second, a, b + 1)) {
                        faces.add(face(axis, first, second, new float[][] {{inner, a0, b1}, {outer, a0, b1}, {outer, a1, b1}, {inner, a1, b1}}, second * 2 + 1, tu, tv));
                    }
                }
            }
        }
        float[] all = new float[faces.size() * 15];
        for (int i = 0; i < faces.size(); i++) System.arraycopy(faces.get(i), 0, all, i * 15, 15);
        return all;
    }

    private static float edge(float from, int size, float deep, int i) {
        return from - deep + i * (size + 2 * deep) / size;
    }

    private static boolean solid(NativeImage image, int x, int y) {
        int scale = image.getWidth() / 64;
        return (image.getPixel(x * scale + scale / 2, y * scale + scale / 2) >>> 24) > 25;
    }

    /** Whether there is no block next to this one; past an edge that is the block around the corner. */
    private static boolean empty(int[][][] pixel, int[] size, int side, int first, int second, int a, int b) {
        if (a >= 0 && b >= 0 && a < size[first] && b < size[second]) return pixel[side][a][b] < 0;
        int axis = side / 2;
        boolean overFirst = a < 0 || a >= size[first];
        int to = overFirst ? first : second;
        int next = to * 2 + ((overFirst ? a : b) < 0 ? 0 : 1);
        int[] cell = new int[3];
        cell[first] = a;
        cell[second] = b;
        cell[axis] = side % 2 == 1 ? size[axis] - 1 : 0;
        return pixel[next][cell[to == 0 ? 1 : 0]][cell[to == 2 ? 1 : 2]] < 0;
    }

    private static float[] face(int axis, int first, int second, float[][] corners, int normal, float u, float v) {
        float[] f = new float[15];
        for (int i = 0; i < 4; i++) {
            f[i * 3 + axis] = corners[i][0];
            f[i * 3 + first] = corners[i][1];
            f[i * 3 + second] = corners[i][2];
        }
        f[12] = normal;
        f[13] = u;
        f[14] = v;
        return f;
    }
}
