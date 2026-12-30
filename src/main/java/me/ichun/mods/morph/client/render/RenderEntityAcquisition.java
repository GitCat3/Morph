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
            double acqX = Mth.lerp(partialTicks, acquisition.xOld, acquisition.getX());
            double acqY = Mth.lerp(partialTicks, acquisition.yOld, acquisition.getY());
            double acqZ = Mth.lerp(partialTicks, acquisition.zOld, acquisition.getZ());
            double d0 = acquired.getX() - acqX + offset.x;
            double d1 = acquired.getY() - acqY + offset.y;
            double d2 = acquired.getZ() - acqZ + offset.z;

            int acquiredLight = minecraft.getEntityRenderDispatcher().getPackedLightCoords(acquired, partialTicks);
            float alpha = Mth.clamp((acquisition.age + partialTicks) / 10.0F, 0.0F, 1.0F);
            if(acquisition.acquiredCapture.infos.isEmpty())
            {
                MorphRenderHandler.currentCapture = acquisition.acquiredCapture;
                try
                {
                    MorphRenderHandler.renderLiving(renderer, acquired, new PoseStack(), buffer, acquiredLight, 0F);
                }
                finally
                {
                    MorphRenderHandler.currentCapture = null;
                }
                acquisition.maxRequiredTendrils = acquisition.acquiredCapture.infos.size();
            }

            if(acquisition.age < 10 && alpha < 1.0F)
            {
                stack.pushPose();
                stack.translate(d0, d1, d2);
                MorphRenderHandler.renderLiving(renderer, acquired, stack, buffer, acquiredLight, 0F);
                stack.popPose();
            }

            stack.pushPose();
            stack.translate(d0, d1, d2);
            acquisition.acquiredCapture.render(stack, buffer, light, OverlayTexture.NO_OVERLAY, alpha, 0.004F);
            stack.popPose();

            if(acquisition.age >= 10)
            {
                acquisition.breakApart(new Vec3(d0, d1, d2));
            }
        }

        if(acquisition.brokenApart)
        {
            VertexConsumer pieceBuffer = buffer.getBuffer(RenderType.entityTranslucent(getTextureLocation(acquisition)));
            int overlay = LivingEntityRenderer.getOverlayCoords(acquisition.livingOrigin, 0.0F);
            for(EntityAcquisition.FlyingPiece piece : acquisition.pieces)
            {
                piece.render(acquisition, stack, pieceBuffer, light, overlay, partialTicks);
            }
        }
    }

    @Override
    public boolean shouldRender(EntityAcquisition entity, Frustum camera, double camX, double camY, double camZ)
    {
        return super.shouldRender(entity, camera, camX, camY, camZ);
    }

    @Override
    public ResourceLocation getTextureLocation(EntityAcquisition entity)
    {
        return MorphHandler.INSTANCE.getMorphSkinTexture();
    }
}
