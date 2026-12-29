package me.ichun.mods.morph.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.ichun.mods.morph.client.render.MorphRenderHandler;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPart.Cube.class)
public abstract class ModelPartCubeMixin
{
    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void captureCube(PoseStack.Pose pose, VertexConsumer buffer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha, CallbackInfo ci)
    {
        if(MorphRenderHandler.currentCapture != null)
        {
            MorphRenderHandler.currentCapture.capture((ModelPart.Cube)(Object)this, pose);
            ci.cancel();
        }
    }
}
