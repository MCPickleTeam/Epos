package net.picklejar.epos.mixin;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.picklejar.epos.client.anim.EntityIdHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(HumanoidRenderState.class)
public abstract class HumanoidRenderStateMixin implements EntityIdHolder {
    @Unique
    private int epos$entityId = -1;

    @Override
    public int epos$entityId() {
        return epos$entityId;
    }

    @Override
    public void epos$setEntityId(int id) {
        epos$entityId = id;
    }
}
