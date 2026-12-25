package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The picture next to the settings. It shows the option under your mouse, or else the chosen one. Cosmetics are
 * shown on yourself, turning around; this also works while the module is off.
 */
public final class Preview {
    static final int WIDTH = 126;
    static final int PICTURE = 126;
    static final int HEIGHT = PICTURE + 16;

    /** The option under the mouse. */
    static Setting.Choice hoverChoice;
    static String hoverOption;

    private static AvatarRenderState state;
    private static Module module;
    /** True while the player in the menu is being drawn, so the styles come from the mouse. */
    private static boolean drawing;

    private static final Map<String, Identifier> SKIES = new HashMap<>();
    private static CompletableFuture<NativeImage> job;
    private static String jobKey;
    private static int skyNumber;

    /** The setting that the picture is about, or null when a module has no picture. */
    static Setting.Choice subject(Module m) {
        if (m == Modules.WINGS) return Modules.wingStyle;
        if (m == Modules.CAPE) return Modules.capeStyle;
        if (m == Modules.BACKBLING) return hoverChoice == Modules.blingColor ? Modules.blingColor : Modules.blingStyle;
        if (m == Modules.HALO) return hoverChoice == Modules.haloShape ? Modules.haloShape : Modules.haloStyle;
        if (m == Modules.AURA) return hoverChoice == Modules.auraColor ? Modules.auraColor
                : hoverChoice == Modules.auraCircle || Modules.auraStyle.is("Magic Circle") && hoverChoice != Modules.auraStyle
                ? Modules.auraCircle : Modules.auraStyle;
        if (m == Modules.JUMP) return hoverChoice == Modules.jumpColor ? Modules.jumpColor : Modules.jumpStyle;
        if (m == Modules.KNIFE) return hoverChoice == Modules.knifeFinish ? Modules.knifeFinish : Modules.knifeStyle;
        if (m == Modules.SKINS) return Modules.skinStyle;
        if (m == Modules.SKIN_3D) return Modules.skinWho;
        if (m == Modules.SKY) return Modules.skyStyle;
        if (m == Modules.HAZE) return Modules.hazeColor;
        if (m == Modules.LAMPS) return Modules.lampStyle;
        if (m == Modules.WAYPOINTS) return Modules.wpArrowStyle;
        return null;
    }

    private static String option(Setting.Choice c) {
        return c == hoverChoice && hoverOption != null ? hoverOption : c.get();
    }

    /** What a cosmetic has to look like right now: in the picture or on yourself in the world. */
    static String pick(Setting.Choice c) {
        if (!drawing) return c.get();
        // Looking at circles only makes sense when there is a circle.
        if (c == Modules.auraStyle && (module == Modules.JUMP || hoverChoice == Modules.auraCircle)) return "Magic Circle";
        if (module == Modules.JUMP) {
            if (c == Modules.auraColor) return option(Modules.jumpColor);
            if (c == Modules.auraCircle) c = Modules.jumpStyle;
        }
        String chosen = option(c);
        // Every second another one.
        return chosen.equals("Random") ? Circles.NAMES.get((int) Colors.time() % Circles.NAMES.size()) : chosen;
    }

    static boolean busy() {
        return drawing;
    }

    static boolean is(EntityRenderState s) {
        return s == state && s != null;
    }

    static boolean shows(EntityRenderState s, Module m) {
        return is(s) && (module == m || module == Modules.JUMP && m == Modules.AURA);
    }

    static void drawing(EntityRenderState s) {
        drawing = is(s);
    }

    static void draw(GuiGraphics g, Font font, Module m, int x, int y, double scale) {
        Setting.Choice subject = subject(m);
        if (subject == null) return;
        String option = option(subject);
        g.fill(x, y, x + WIDTH, y + PICTURE, 0xFF20242E);
        String text = option;
        if (m == Modules.SKY) {
            Identifier sky = sky(option);
            if (sky == null) text = "Loading...";
            else g.blit(sky, x, y, x + WIDTH, y + PICTURE, 0, 1, 0, 1);
        } else if (m == Modules.KNIFE) {
            Knives.picture(g, x, y, PICTURE, option(Modules.knifeStyle), option(Modules.knifeFinish));
            text = option(Modules.knifeStyle) + ", " + option(Modules.knifeFinish);
        } else if (m == Modules.HAZE) {
            haze(g, x, y);
        } else if (m == Modules.LAMPS || m == Modules.WAYPOINTS) {
            String file = option.toLowerCase(Locale.ROOT).replace(" ", "");
            g.blit(Identifier.fromNamespaceAndPath("glintclient", "textures/preview/" + file + ".png"),
                    x, y, x + WIDTH, y + PICTURE, 0, 1, 0, 1);
        } else {
            if (m == Modules.SKIN_3D) text = "Your skin";
            for (int i = 0; i < PICTURE; i++) {
                g.fill(x, y + i, x + WIDTH, y + i + 1, 0xFF000000 | Colors.lerp(0x3A4660, 0x14161E, (double) i / PICTURE));
            }
            if (!player(g, m, x, y, scale)) text = "Loading...";
        }
        g.fill(x, y + PICTURE, x + WIDTH, y + HEIGHT, 0xFF1A1A1A);
        while (font.width(text) > WIDTH - 8) text = text.substring(0, text.length() - 1);
        g.drawCenteredString(font, text, x + WIDTH / 2, y + PICTURE + 4, 0xFFFFFFFF);
    }

    private static boolean player(GuiGraphics g, Module m, int x, int y, double scale) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        EntityRenderState made = mc.getEntityRenderDispatcher().extractEntity(mc.player, 1);
        if (!(made instanceof AvatarRenderState s)) return false;
        state = s;
        module = m;
        s.lightCoords = Wings.FULL;
        s.shadowPieces.clear();
        s.outlineColor = 0;
        s.nameTag = null;
        s.scoreText = null;
        s.isInvisible = false;
        s.isInvisibleToPlayer = false;
        s.displayFireAnimation = false;
        s.hasRedOverlay = false;
        s.pose = Pose.STANDING;
        s.isCrouching = false;
        s.isFallFlying = false;
        s.isVisuallySwimming = false;
        s.isPassenger = false;
        s.isAutoSpinAttack = false;
        s.swimAmount = 0;
        s.walkAnimationSpeed = 0;
        s.bedOrientation = null;
        s.deathTime = 0;
        s.yRot = 0;
        s.xRot = 0;
        s.capeFlap = 0;
        s.capeLean = 4;
        s.capeLean2 = 0;
        // Nothing in front of the cape or the wings.
        s.chestEquipment = ItemStack.EMPTY;
        s.boundingBoxWidth /= s.scale;
        s.boundingBoxHeight = 1.8f;
        s.scale = 1;
        // In 3D as well, because that is how these look best.
        if ((m == Modules.SKIN_3D || m == Modules.SKINS) && !Modules.SKIN_3D.enabled) Skin3D.prepare(s, true);
        boolean circle = m == Modules.JUMP || m == Modules.AURA && (hoverChoice == Modules.auraCircle
                || option(Modules.auraStyle).equals("Magic Circle"));
        double time = Colors.time();
        boolean back = m == Modules.WINGS || m == Modules.CAPE || m == Modules.BACKBLING;
        // From behind for things on your back, all the way round for the rest.
        s.bodyRot = (float) (back ? 32 * Math.sin(time * 0.8) : time * 40 % 360);

        PlayerSkin skin = s.skin;
        ClientAsset.Texture cape = null;
        boolean ready = true;
        if (m == Modules.CAPE) {
            cape = Capes.get(option(Modules.capeStyle));
            ready = cape != null;
        }
        if (m == Modules.SKINS) skin = Skins.dress(skin, option(Modules.skinStyle));
        s.skin = new PlayerSkin(skin.body(), cape, null, skin.model(), skin.secure());
        s.showCape = true;

        float zoom = 40;
        float up = 0.0625f;
        if (m == Modules.WINGS) zoom = (float) Math.min(44, 47 / Math.max(1, Modules.wingSize.get() * Modules.wingWidth.get()));
        else if (circle) {
            // Seen from above, so the drawing is easy to see.
            zoom = (float) Math.min(48, 48 / Math.max(1, Modules.auraSize.get()));
            up = -0.35f;
        } else if (m == Modules.AURA) zoom = (float) Math.min(44, 42 / Math.max(1, Modules.auraSize.get()));
        else if (m == Modules.HALO) {
            // Closer, on the head.
            zoom = (float) (78 / Math.max(1, Modules.haloSize.get()));
            up = 0.72f;
        } else if (m == Modules.SKIN_3D || m == Modules.SKINS) {
            zoom = 56;
            up = 0;
        } else {
            zoom = 62;
            up = 0.1f;
        }
        // The game draws players in real menu pixels, not in those of our own smaller menu.
        g.submitEntityRenderState(s, (float) (zoom * scale), new Vector3f(0, s.boundingBoxHeight / 2 + up, 0),
                new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(circle ? -42 : m == Modules.AURA ? -14 : -4)), new Quaternionf(),
                (int) Math.round(x * scale), (int) Math.round(y * scale),
                (int) Math.round((x + WIDTH) * scale), (int) Math.round((y + PICTURE) * scale));
        return ready;
    }

    /** Small pictures of skies are made one by one, on another thread. */
    private static Identifier sky(String name) {
        String key = Skies.key(name);
        if (job != null && job.isDone()) {
            try {
                NativeImage image = job.join();
                Identifier id = Identifier.fromNamespaceAndPath("glintclient", "sky_preview/" + skyNumber++);
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "glintclient_sky_preview", image));
                // Your own mix changes all the time; only the last one is kept.
                String start = jobKey.substring(0, jobKey.indexOf('|') + 1);
                SKIES.entrySet().removeIf(e -> {
                    if (!e.getKey().startsWith(start)) return false;
                    Minecraft.getInstance().getTextureManager().release(e.getValue());
                    return true;
                });
                SKIES.put(jobKey, id);
            } catch (RuntimeException e) {
                SKIES.put(jobKey, Identifier.fromNamespaceAndPath("glintclient", "textures/preview/none.png"));
            }
            job = null;
        }
        Identifier ready = SKIES.get(key);
        if (ready != null) return ready;
        if (job == null) {
            jobKey = key;
            job = Skies.thumbnail(name);
        }
        // While you drag a slider the previous mix stays visible.
        String start = key.substring(0, key.indexOf('|') + 1);
        return SKIES.entrySet().stream().filter(e -> e.getKey().startsWith(start)).map(Map.Entry::getValue).findFirst().orElse(null);
    }

    /** A little landscape with hills that disappear in the haze. */
    private static void haze(GuiGraphics g, int x, int y) {
        int haze = Haze.color(option(Modules.hazeColor));
        double strength = Modules.hazeStrength.get() / 100;
        double near = 1 - (Modules.hazeDistance.get() - Modules.hazeDistance.min) / (Modules.hazeDistance.max - Modules.hazeDistance.min);
        for (int i = 0; i < PICTURE; i += 2) {
            g.fill(x, y + i, x + WIDTH, y + i + 2, 0xFF000000 | Colors.lerp(0x78A8FF, haze, strength * Math.min(1, 0.55 + 0.6 * i / PICTURE)));
        }
        for (int layer = 0; layer < 5; layer++) {
            double far = 1 - layer / 4.0;
            int color = 0xFF000000 | Colors.lerp(layer % 2 == 0 ? 0x4E8A38 : 0x437A30, haze, strength * Math.clamp(far * (0.6 + near), 0, 1));
            for (int i = 0; i < WIDTH; i += 2) {
                double hill = Math.sin(i * (0.045 + 0.012 * layer) + layer * 2.1) * (9 - layer) + Math.sin(i * 0.11 + layer) * 2.5;
                int top = (int) (PICTURE * (0.46 + 0.125 * layer) + hill);
                g.fill(x + i, y + Math.min(top, PICTURE), x + i + 2, y + PICTURE, color);
            }
        }
    }
}
