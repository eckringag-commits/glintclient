package nl.glintclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Colored boxes, like Minecraft's own F3 + B. The boxes are not bigger than the real ones, walls hide them and
 * invisible players stay invisible.
 */
public final class Hitboxes {
    public static int drawn;

    public static boolean shows(Entity e, Entity viewer) {
        if (e.isInvisible() || e == viewer && Minecraft.getInstance().options.getCameraType().isFirstPerson()) return false;
        if (e instanceof Player) return Modules.boxPlayers.on;
        return e instanceof LivingEntity ? Modules.boxMobs.on : Modules.boxOther.on;
    }

    static void render(PoseStack stack, VertexConsumer out, Vec3 camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        drawn = 0;
        double range = Modules.boxRange.get();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!shows(e, mc.player) || e.distanceToSqr(camera) > range * range) continue;
            Vec3 pos = e.getPosition(partial);
            AABB box = e.getBoundingBox().move(e.position().scale(-1));
            boolean target = mc.crosshairPickEntity == e;
            int rgb = target && Modules.boxTarget.on ? 0xFF3030 : Modules.boxRainbow.on
                    ? Colors.hsb(Colors.time() / 4 + e.getId() * 0.07, 0.8, 1) : Colors.hsb(Modules.boxHue.get() / 360, 0.85, 1);
            ShapeRenderer.renderShape(stack, out, Shapes.create(box), pos.x - camera.x, pos.y - camera.y, pos.z - camera.z,
                    0xFF000000 | rgb, Modules.boxWidth.f());
            drawn++;
        }
    }
}
