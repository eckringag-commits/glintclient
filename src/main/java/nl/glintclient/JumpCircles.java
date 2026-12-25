package nl.glintclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A drawing of light that stays on the ground where you jumped, grows a little and slowly fades away. */
public final class JumpCircles {
    private record Circle(Vec3 pos, double born, String design, boolean aura) {
    }

    private static final List<Circle> ALL = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static Level level;
    private static boolean onGround = true;
    private static double groundY;
    /** How visible the circle under your own feet is; it goes away in the air and returns when you land. */
    private static double feet = 1;

    public static int count() {
        return ALL.size();
    }

    static double feet() {
        return feet;
    }

    static List<String> designs() {
        List<String> all = new ArrayList<>(Circles.NAMES);
        all.add("Random");
        return all;
    }

    public static void tick(LocalPlayer p) {
        if (level != p.level()) {
            level = p.level();
            ALL.clear();
            onGround = p.onGround();
        }
        double now = Colors.time();
        // The clock starts again after a long time; nothing may stay forever then.
        ALL.removeIf(c -> now - c.born > duration() || now < c.born);
        boolean aura = Modules.AURA.enabled && Modules.auraStyle.is("Magic Circle");
        boolean free = p.getAbilities().flying || p.isFallFlying() || p.isInWater() || p.isPassenger();
        boolean ground = p.onGround();
        boolean jumped = onGround && !ground && !free && p.getDeltaMovement().y > 0.1;
        boolean landed = !onGround && ground && Modules.jumpLand.on;
        if (jumped || landed) {
            Vec3 at = new Vec3(jumped ? p.xo : p.getX(), jumped ? groundY : p.getY(), jumped ? p.zo : p.getZ());
            // The aura leaves its own circle behind, unless you chose something for jumping.
            if (Modules.JUMP.enabled) add(at, Modules.jumpStyle.get(), false);
            else if (aura && jumped) add(at, Modules.auraCircle.get(), true);
        }
        if (jumped) feet = 0;
        else feet = Math.clamp(feet + (ground || free ? 0.12 : -0.25), 0, 1);
        onGround = ground;
        if (ground) groundY = p.getY();
    }

    private static void add(Vec3 at, String design, boolean aura) {
        if (design.equals("Random")) design = Circles.NAMES.get(RANDOM.nextInt(Circles.NAMES.size()));
        if (ALL.size() >= 10) ALL.remove(0);
        ALL.add(new Circle(at, Colors.time(), design, aura));
    }

    private static double duration() {
        return Modules.jumpTime.get();
    }

    static void render(PoseStack stack, VertexConsumer out, Vec3 camera) {
        double now = Colors.time();
        for (Circle c : ALL) {
            double t = Math.clamp((now - c.born) / duration(), 0, 1);
            double soft = 1 - Math.pow(1 - t, 3);
            double alpha = Math.pow(1 - t, 1.3);
            double size = c.aura ? 1.15 * Modules.auraSize.get() * (1 + 0.3 * soft)
                    : Modules.jumpSize.get() * (Modules.jumpGrow.on ? 0.55 + 0.45 * soft : 1);
            double speed = c.aura ? Modules.auraSpeed.get() : Modules.jumpSpeed.get();
            Circles.Tint tint = c.aura ? (p, a) -> Extras.auraColor(p, a * alpha)
                    : (p, a) -> Colors.alpha(Extras.palette(Modules.jumpColor.get(), Modules.jumpHue.get(), p), a * alpha);
            stack.pushPose();
            stack.translate(c.pos.x - camera.x, c.pos.y - camera.y + 0.02, c.pos.z - camera.z);
            // Drawings use the space of player models, where up is down.
            stack.scale(1, -1, 1);
            Circles.draw(new Wings.Pen(stack.last(), out, Wings.FULL, false), c.design, 0, size, now * speed, tint);
            stack.popPose();
        }
    }
}
