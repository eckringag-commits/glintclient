package nl.glintclient.mixin;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import nl.glintclient.Skin3D;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public abstract class AvatarStateMixin implements Skin3D.Holder {
    @Unique
    private int glintclient$skinParts;

    @Override
    public int glintclient$parts() {
        return glintclient$skinParts;
    }

    @Override
    public void glintclient$parts(int parts) {
        glintclient$skinParts = parts;
    }
}
