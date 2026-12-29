package me.ichun.mods.morph.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityRenderer.class)
public interface EntityRendererAccessorMixin
{
    @Accessor("shadowRadius")
    float morph$getShadowRadius();

    @Accessor("shadowRadius")
    void morph$setShadowRadius(float radius);
}
