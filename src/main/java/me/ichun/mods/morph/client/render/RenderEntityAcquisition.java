package me.ichun.mods.morph.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.ichun.mods.morph.client.entity.EntityAcquisition;
import me.ichun.mods.morph.common.Morph;
import me.ichun.mods.morph.common.morph.MorphHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class RenderEntityAcquisition extends EntityRenderer<EntityAcquisition>
{
    public RenderEntityAcquisition(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(EntityAcquisition acquisition, float entityYaw, float partialTicks, PoseStack stack, MultiBufferSource buffer, int light)
    {
        Minecraft minecraft = Minecraft.getInstance();
        LivingEntity acquired = acquisition.livingAcquired;
        if(acquired != null && acquisition.acquiredCapture != null)
        {
            EntityRenderer<? super LivingEntity> renderer = minecraft.getEntityRenderDispatcher().getRenderer(acquired);
            Vec3 offset = renderer.getRenderOffset(acquired, partialTicks);
            double d0 = Mth.lerp(partialTicks, acquired.xOld - acquisition.xOld, acquired.getX() - acquisition.getX()) + offset.x;
            double d1 = Mth.lerp(partialTicks, acquired.yOld - acquisition.yOld, acquired.getY() - acquisition.getY()) + offset.y;
            double d2 = Mth.lerp(partialTicks, acquired.zOld - acquisition.zOld, acquired.getZ() - acquisition.getZ()) + offset.z;

            int acquiredLight = minecraft.getEntityRenderDispatcher().getPackedLightCoords(acquired, partialTicks);
            if(acquisition.age <= 10)
            {
                stack.pushPose();
                stack.translate(d0, d1, d2);
                MorphRenderHandler.renderLiving(renderer, acquired, stack, buffer, acquiredLight, partialTicks);
                stack.popPose();

                acquisition.acquiredCapture.infos.clear();
                MorphRenderHandler.currentCapture = acquisition.acquiredCapture;
                try
                {
                    MorphRenderHandler.renderLiving(renderer, acquired, new PoseStack(), buffer, acquiredLight, partialTicks);
                }
                finally
                {
                    MorphRenderHandler.currentCapture = null;
                }
                acquisition.maxRequiredTendrils = acquisition.acquiredCapture.infos.size();
            }

            float alpha = Mth.clamp((acquisition.age + partialTicks) / 10.0F, 0.0F, 1.0F);
            stack.pushPose();
            stack.translate(d0, d1, d2);
            acquisition.acquiredCapture.render(stack, buffer, light, OverlayTexture.NO_OVERLAY, alpha);
            stack.popPose();
        }

        VertexConsumer tendrilBuffer = buffer.getBuffer(RenderType.entityTranslucent(getTextureLocation(acquisition)));
        int overlay = LivingEntityRenderer.getOverlayCoords(acquisition.livingOrigin, 0.0F);
        for(EntityAcquisition.Tendril tendril : acquisition.tendrils)
        {
            if(!tendril.isDone())
            {
                tendril.renderSegments(acquisition, stack, tendrilBuffer, light, overlay, partialTicks);
                tendril.renderCapture(acquisition, stack, tendrilBuffer, light, overlay, partialTicks);
            }
        }
    }

    @Override
    public boolean shouldRender(EntityAcquisition entity, Frustum camera, double camX, double camY, double camZ)
    {
        entity.syncWithOriginPosition();
        return super.shouldRender(entity, camera, camX, camY, camZ);
    }

    @Override
    public ResourceLocation getTextureLocation(EntityAcquisition entity)
    {
        return MorphHandler.INSTANCE.getMorphSkinTexture();
    }
}
