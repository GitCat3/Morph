package me.ichun.mods.morph.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.ichun.mods.ichunutil.client.render.RenderHelper;
import me.ichun.mods.ichunutil.common.entity.EntityHelper;
import me.ichun.mods.morph.api.morph.MorphInfo;
import me.ichun.mods.morph.api.morph.MorphState;
import me.ichun.mods.morph.common.Morph;
import me.ichun.mods.morph.common.morph.MorphHandler;
import me.ichun.mods.morph.common.morph.MorphInfoImpl;
import me.ichun.mods.morph.common.util.MorphMath;
import me.ichun.mods.morph.mixin.EntityRendererAccessorMixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.model.geom.ModelPart;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@OnlyIn(Dist.CLIENT)
public class MorphRenderHandler
{
    private static float playerShadowSize = -1F;
    private static boolean changedShadowSize = false;

    public static ModelRendererCapture currentCapture = null; //Are we capturing ModelPart renders?

    public static boolean isRenderingMorph = false;
    public static boolean denyRenderNameplate = false;

    //TODO config that forces nameplate rendering when morphed
    //TODO test the nameplate for named mods, maybe add a config to rename the mob
    public static void renderMorphInfo(Player player, MorphInfoImpl info, PoseStack stack, MultiBufferSource buffer, int light, float partialTick)
    {
        isRenderingMorph = true;

        float morphProgress = info.getMorphProgress(partialTick);

        if(morphProgress < 1F) //still morphing
        {
            float skinProg = 1F;
            float transitionProgress = info.getTransitionProgressSine(partialTick);
            if(transitionProgress <= 0F)
            {
                LivingEntity entInstance = info.prevState.getEntityInstance(player.level(), player);
                UUID morphUniqueId = entInstance.getUUID();
                entInstance.setUUID(player.getUUID());
                MorphState.syncEntityWithPlayer(entInstance, player);
                renderLiving(info.prevState, entInstance, stack, buffer, light, partialTick);
                entInstance.setUUID(morphUniqueId);
                skinProg = MorphMath.sineifyProgress(morphProgress / 0.125F);
            }
            else if(transitionProgress >= 1F)
            {
                LivingEntity entInstance = info.nextState.getEntityInstance(player.level(), player);
                UUID morphUniqueId = entInstance.getUUID();
                entInstance.setUUID(player.getUUID());
                MorphState.syncEntityWithPlayer(entInstance, player);
                renderLiving(info.nextState, entInstance, stack, buffer, light, partialTick);
                entInstance.setUUID(morphUniqueId);
                skinProg = 1F - MorphMath.sineifyProgress((morphProgress - 0.875F) / 0.125F);
            }

            int overlay = OverlayTexture.NO_OVERLAY;
            renderTransitionState(player, info, stack, buffer, light, overlay, partialTick, transitionProgress, skinProg);
        }
        else //has completed morph
        {
            LivingEntity entInstance = info.nextState.getEntityInstance(player.level(), player);
            UUID morphUniqueId = entInstance.getUUID();
            entInstance.setUUID(player.getUUID());
            MorphState.syncEntityWithPlayer(entInstance, player);
            entInstance.setUUID(morphUniqueId);
            renderLiving(info.nextState, entInstance, stack, buffer, light, partialTick);
        }

        isRenderingMorph = false;
    }

    private static void renderLiving(MorphState state, LivingEntity living, PoseStack stack, MultiBufferSource buffer, int light, float partialTick) //also captures the shadow size
    {
        EntityRenderer<? super LivingEntity> livingRenderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(living);
        if(livingRenderer != null)
        {
            renderLiving(livingRenderer, living, stack, buffer, light, partialTick);
            if (living instanceof Mob && living.isBaby()) //Checked in EntityRenderDispatcher
            {
                state.renderedShadowSize = getShadowRadius(livingRenderer) * 0.5F;
            }
            else
            {
                state.renderedShadowSize = getShadowRadius(livingRenderer);
            }
        }
    }

    public static void renderLiving(EntityRenderer<? super LivingEntity> renderer, LivingEntity living, PoseStack stack, MultiBufferSource buffer, int light, float partialTick)
    {
        Minecraft mc = Minecraft.getInstance();
        float yaw = Mth.rotLerp(partialTick, living.yRotO, living.getYRot());
        stack.pushPose();
        if(living instanceof EnderDragon)
        {
            stack.mulPose(new org.joml.Quaternionf().rotationY((float)Math.PI));
        }
        renderer.render(living, yaw, partialTick, stack, buffer, light);
        stack.popPose();
    }

    public static void renderTransitionState(Player player, MorphInfoImpl info, PoseStack stack, MultiBufferSource buffer, int light, int overlay, float partialTick, float transitionProgress, float skinAlpha)
    {
        if(info.transitionState == null)
        {
            info.transitionState = new MorphTransitionState();
        }

        info.transitionState.renderTransitionState(player, info, stack, buffer, light, overlay, partialTick, transitionProgress, skinAlpha);
    }

    public static void restoreShadowSize(PlayerRenderer renderer)
    {
        if(playerShadowSize == -1F)
        {
            playerShadowSize = getShadowRadius(renderer);
        }

        if(changedShadowSize)
        {
            changedShadowSize = false;
            setShadowRadius(renderer, playerShadowSize);
        }
    }

    public static void setShadowSize(PlayerRenderer renderer, MorphInfo info, float partialTick)
    {
        float morphProgress = info.getMorphProgress(partialTick);
        if(morphProgress < 1F) //midmorph
        {
            float prevSize = info.prevState.renderedShadowSize;
            float nextSize = info.nextState.renderedShadowSize;

            setShadowRadius(renderer, prevSize + (nextSize - prevSize) * info.getTransitionProgressSine(partialTick));
        }
        else
        {
            setShadowRadius(renderer, info.nextState.renderedShadowSize);
        }

        changedShadowSize = true;
    }

    private static float getShadowRadius(EntityRenderer<?> renderer)
    {
        return ((EntityRendererAccessorMixin)(Object)renderer).morph$getShadowRadius();
    }

    private static void setShadowRadius(EntityRenderer<?> renderer, float radius)
    {
        ((EntityRendererAccessorMixin)(Object)renderer).morph$setShadowRadius(radius);
    }

    public static class MorphTransitionState
    {
        protected ModelRendererCapture prevModel;
        protected ModelRendererCapture nextModel;

        public void renderTransitionState(Player player, MorphInfo info, PoseStack stack, MultiBufferSource buffer, int light, int overlay, float partialTick, float transitionProgress, float skinAlpha)
        {
            denyRenderNameplate = transitionProgress > 0F && transitionProgress < 1F;

            currentCapture = prevModel = new ModelRendererCapture();
            renderLiving(info.prevState, info.prevState.getEntityInstance(player.level(), player), stack, buffer, light, partialTick);

            currentCapture = nextModel = new ModelRendererCapture();
            renderLiving(info.nextState, info.nextState.getEntityInstance(player.level(), player), stack, buffer, light, partialTick);

            currentCapture = null;
            denyRenderNameplate = false;

            ModelRendererCapture.renderInterpolated(prevModel, nextModel, stack, buffer, light, overlay, transitionProgress, skinAlpha);
        }
    }

    public static class ModelRendererCapture
    {
        private static final float MODEL_SCALE = 1F / 16F;

        public ArrayList<CaptureInfo> infos = new ArrayList<>();

        public void capture(ModelPart.Cube cube, PoseStack.Pose pose)
        {
            PoseStack.Pose poseCopy = new PoseStack().last();
            poseCopy.pose().set(pose.pose());
            poseCopy.normal().set(pose.normal());
            ArrayList<CapturedVertex> localVertices = new ArrayList<>();
            ModelRendererCapture previousCapture = currentCapture;
            currentCapture = null;
            try
            {
                cube.compile(new PoseStack().last(), new CapturingVertexConsumer(localVertices), 0, 0, 1F, 1F, 1F, 1F);
            }
            finally
            {
                currentCapture = previousCapture;
            }
            infos.add(new CaptureInfo(poseCopy, cube, localVertices));
        }

        public void render(PoseStack stack, MultiBufferSource buffer, int light, int overlay, float skinAlpha)
        {
            render(stack, buffer, light, overlay, skinAlpha, 0F);
        }

        public void render(PoseStack stack, MultiBufferSource buffer, int light, int overlay, float skinAlpha, float expand)
        {
            VertexConsumer vertexBuilder = buffer.getBuffer(RenderType.entityTranslucent(MorphHandler.INSTANCE.getMorphSkinTexture()));
            for(CaptureInfo info : infos)
            {
                if(expand > 0F)
                {
                    info.createAndRenderExpanded(stack, vertexBuilder, light, overlay, skinAlpha, expand);
                }
                else
                {
                    info.createAndRender(stack, vertexBuilder, light, overlay, skinAlpha);
                }
            }
        }

        public static void renderInterpolated(ModelRendererCapture previous, ModelRendererCapture next, PoseStack stack, MultiBufferSource buffer, int light, int overlay, float progress, float alpha)
        {
            VertexConsumer output = buffer.getBuffer(RenderType.entityTranslucent(MorphHandler.INSTANCE.getMorphSkinTexture()));
            int count = Math.max(previous.infos.size(), next.infos.size());
            if(previous.infos.isEmpty() || next.infos.isEmpty())
            {
                ModelRendererCapture present = previous.infos.isEmpty() ? next : previous;
                boolean collapsing = next.infos.isEmpty();
                renderCollapsed(present, output, progress, collapsing, alpha, light, overlay);
                return;
            }

            for(int i = 0; i < count; i++)
            {
                CaptureInfo previousInfo = i < previous.infos.size() ? previous.infos.get(i) : null;
                CaptureInfo nextInfo = i < next.infos.size() ? next.infos.get(i) : null;
                CaptureInfo fromInfo = previousInfo != null ? previousInfo : getNearestInfo(previous.infos, i);
                CaptureInfo toInfo = nextInfo != null ? nextInfo : getNearestInfo(next.infos, i);
                ArrayList<CapturedVertex> previousVertices = captureVertices(fromInfo, light, overlay);
                ArrayList<CapturedVertex> nextVertices = captureVertices(toInfo, light, overlay);

                float partAlpha = alpha;
                if(previousInfo == null)
                {
                    partAlpha *= progress;
                }
                else if(nextInfo == null)
                {
                    partAlpha *= 1F - progress;
                }

                if(previousVertices.size() != nextVertices.size())
                {
                    float previousAlpha = alpha * (1F - progress);
                    float nextAlpha = alpha * progress;
                    renderVertices(previousVertices, output, previousAlpha, overlay, light);
                    renderVertices(nextVertices, output, nextAlpha, overlay, light);
                    continue;
                }

                renderInterpolatedVertices(previousVertices, nextVertices, output, partAlpha, progress, overlay, light);
            }
        }

        private static void renderCollapsed(ModelRendererCapture capture, VertexConsumer output, float progress, boolean collapsing, float alpha, int light, int overlay)
        {
            float transitionOffset = collapsing ? progress : 1F - progress;
            float scaleXZ = 1F - (float)Math.sqrt(transitionOffset);
            float offsetProgress = transitionOffset * transitionOffset * transitionOffset;
            float scaleY = 1F - offsetProgress;
            int modelHeight = 0;
            for(CaptureInfo info : capture.infos)
            {
                modelHeight = Math.max(modelHeight, (int)Math.abs(info.cube.maxY - info.cube.minY));
            }
            float offsetY = 12F - (modelHeight * scaleY) - 18F * offsetProgress;
            for(CaptureInfo info : capture.infos)
            {
                ArrayList<CapturedVertex> vertices = info.localVertices;
                if(vertices.isEmpty())
                {
                    continue;
                }

                Vector3f offset = new Vector3f(0F, offsetY * MODEL_SCALE, 0F);
                Matrix4f pose = info.pose.pose();
                pose.transformDirection(offset);
                Matrix3f normalPose = info.pose.normal();
                float middleX = (info.cube.minX + info.cube.maxX) * 0.5F;
                float middleY = (info.cube.minY + info.cube.maxY) * 0.5F;
                float middleZ = (info.cube.minZ + info.cube.maxZ) * 0.5F;
                float sizeX = Math.abs(info.cube.maxX - info.cube.minX) * scaleXZ;
                float sizeY = Math.abs(info.cube.maxY - info.cube.minY) * scaleY;
                float sizeZ = Math.abs(info.cube.maxZ - info.cube.minZ) * scaleXZ;
                float minX = middleX - sizeX * 0.5F;
                float minY = info.cube.minY * scaleY;
                float minZ = middleZ - sizeZ * 0.5F;
                Vector3f local = new Vector3f();
                Vector3f transformed = new Vector3f();
                Vector3f normal = new Vector3f();
                for(CapturedVertex vertex : vertices)
                {
                    local.set((float)vertex.x, (float)vertex.y, (float)vertex.z);
                    float localX = getCollapsedCoordinate(local.x * 16F, middleX, minX, sizeX);
                    float localY = getCollapsedCoordinate(local.y * 16F, middleY, minY, sizeY);
                    float localZ = getCollapsedCoordinate(local.z * 16F, middleZ, minZ, sizeZ);
                    transformed.set(localX * MODEL_SCALE, localY * MODEL_SCALE, localZ * MODEL_SCALE);
                    pose.transformPosition(transformed);
                    normal.set(vertex.normalX, vertex.normalY, vertex.normalZ);
                    normalPose.transform(normal);
                    output.vertex(transformed.x + offset.x, transformed.y + offset.y, transformed.z + offset.z)
                            .color(vertex.red, vertex.green, vertex.blue, vertex.alpha * alpha)
                            .uv(lerp(vertex.u, 0F, transitionOffset), lerp(vertex.v, 0F, transitionOffset))
                            .overlayCoords(overlay)
                            .uv2(light)
                            .normal(normal.x, normal.y, normal.z)
                            .endVertex();
                }
            }
        }

        private static float getCollapsedCoordinate(float coordinate, float middle, float minimum, float size)
        {
            return coordinate > middle ? minimum + size : minimum;
        }

        private static CaptureInfo getNearestInfo(ArrayList<CaptureInfo> infos, int index)
        {
            return infos.isEmpty() ? null : infos.get(Math.min(index, infos.size() - 1));
        }

        private static void renderInterpolatedVertices(ArrayList<CapturedVertex> previous, ArrayList<CapturedVertex> next, VertexConsumer output, float alpha, float progress, int overlay, int light)
        {
            for(int vertexIndex = 0; vertexIndex < previous.size(); vertexIndex++)
            {
                CapturedVertex from = previous.get(vertexIndex);
                CapturedVertex to = next.get(vertexIndex);
                float normalX = lerp(from.normalX, to.normalX, progress);
                float normalY = lerp(from.normalY, to.normalY, progress);
                float normalZ = lerp(from.normalZ, to.normalZ, progress);
                float normalLength = (float)Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
                if(normalLength > 0F)
                {
                    normalX /= normalLength;
                    normalY /= normalLength;
                    normalZ /= normalLength;
                }
                output.vertex(lerp(from.x, to.x, progress), lerp(from.y, to.y, progress), lerp(from.z, to.z, progress))
                        .color(lerp(from.red, to.red, progress), lerp(from.green, to.green, progress), lerp(from.blue, to.blue, progress), alpha * lerp(from.alpha, to.alpha, progress))
                        .uv(lerp(from.u, to.u, progress), lerp(from.v, to.v, progress))
                        .overlayCoords(overlay)
                        .uv2(light)
                        .normal(normalX, normalY, normalZ)
                        .endVertex();
            }
        }

        private static ArrayList<CapturedVertex> captureVertices(CaptureInfo info, int light, int overlay)
        {
            ArrayList<CapturedVertex> vertices = new ArrayList<>();
            if(info != null)
            {
                info.cube.compile(info.pose, new CapturingVertexConsumer(vertices), light, overlay, 1F, 1F, 1F, 1F);
            }
            return vertices;
        }

        private static void renderVertices(ArrayList<CapturedVertex> vertices, VertexConsumer output, float alpha, int overlay, int light)
        {
            for(CapturedVertex vertex : vertices)
            {
                output.vertex(vertex.x, vertex.y, vertex.z)
                        .color(vertex.red, vertex.green, vertex.blue, vertex.alpha * alpha)
                        .uv(vertex.u, vertex.v)
                        .overlayCoords(overlay)
                        .uv2(light)
                        .normal(vertex.normalX, vertex.normalY, vertex.normalZ)
                        .endVertex();
            }
        }

        private static float lerp(float from, float to, float progress)
        {
            return from + (to - from) * progress;
        }

        private static double lerp(double from, double to, float progress)
        {
            return from + (to - from) * progress;
        }

        public static class CaptureInfo
        {
            public final PoseStack.Pose pose;
            public final ModelPart.Cube cube;
            private final ArrayList<CapturedVertex> localVertices;

            public CaptureInfo(PoseStack.Pose pose, ModelPart.Cube cube, ArrayList<CapturedVertex> localVertices) {
                this.pose = pose;
                this.cube = cube;
                this.localVertices = localVertices;
            }

            public void createAndRender(PoseStack stack, VertexConsumer buffer, int light, int overlay, float alpha)
            {
                PoseStack.Pose finalPose = new PoseStack().last();
                if(stack != null)
                {
                    finalPose.pose().set(stack.last().pose());
                    finalPose.normal().set(stack.last().normal());
                }
                finalPose.pose().mul(pose.pose());
                finalPose.normal().mul(pose.normal());
                cube.compile(finalPose, buffer, light, overlay, 1F, 1F, 1F, alpha);
            }

            public void createAndRenderExpanded(PoseStack stack, VertexConsumer buffer, int light, int overlay, float alpha, float expand)
            {
                PoseStack.Pose finalPose = new PoseStack().last();
                if(stack != null)
                {
                    finalPose.pose().set(stack.last().pose());
                    finalPose.normal().set(stack.last().normal());
                }
                finalPose.pose().mul(pose.pose());
                finalPose.normal().mul(pose.normal());

                float centerX = (cube.minX + cube.maxX) * 0.5F * MODEL_SCALE;
                float centerY = (cube.minY + cube.maxY) * 0.5F * MODEL_SCALE;
                float centerZ = (cube.minZ + cube.maxZ) * 0.5F * MODEL_SCALE;
                Vector3f pos = new Vector3f();
                Vector3f normal = new Vector3f();
                Matrix4f mat = finalPose.pose();
                Matrix3f normMat = finalPose.normal();
                for(CapturedVertex v : localVertices)
                {
                    float px = (float)v.x;
                    float py = (float)v.y;
                    float pz = (float)v.z;
                    px += px >= centerX ? expand : -expand;
                    py += py >= centerY ? expand : -expand;
                    pz += pz >= centerZ ? expand : -expand;
                    pos.set(px, py, pz);
                    mat.transformPosition(pos);
                    normal.set(v.normalX, v.normalY, v.normalZ);
                    normMat.transform(normal);
                    buffer.vertex(pos.x, pos.y, pos.z)
                            .color(v.red, v.green, v.blue, v.alpha * alpha)
                            .uv(v.u, v.v)
                            .overlayCoords(overlay)
                            .uv2(light)
                            .normal(normal.x, normal.y, normal.z)
                            .endVertex();
                }
            }
        }

        private static class CapturedVertex
        {
            private double x;
            private double y;
            private double z;
            private float red;
            private float green;
            private float blue;
            private float alpha;
            private float u;
            private float v;
            private float normalX;
            private float normalY;
            private float normalZ;
        }

        private static class CapturingVertexConsumer implements VertexConsumer
        {
            private final ArrayList<CapturedVertex> vertices;
            private CapturedVertex current;

            private CapturingVertexConsumer(ArrayList<CapturedVertex> vertices)
            {
                this.vertices = vertices;
            }

            @Override
            public VertexConsumer vertex(double x, double y, double z)
            {
                current = new CapturedVertex();
                current.x = x;
                current.y = y;
                current.z = z;
                return this;
            }

            @Override
            public VertexConsumer color(int red, int green, int blue, int alpha)
            {
                current.red = red / 255F;
                current.green = green / 255F;
                current.blue = blue / 255F;
                current.alpha = alpha / 255F;
                return this;
            }

            @Override
            public VertexConsumer uv(float u, float v)
            {
                current.u = u;
                current.v = v;
                return this;
            }

            @Override
            public VertexConsumer overlayCoords(int u, int v)
            {
                return this;
            }

            @Override
            public VertexConsumer uv2(int u, int v)
            {
                return this;
            }

            @Override
            public VertexConsumer normal(float x, float y, float z)
            {
                current.normalX = x;
                current.normalY = y;
                current.normalZ = z;
                return this;
            }

            @Override
            public void endVertex()
            {
                vertices.add(current);
            }

            @Override
            public void defaultColor(int red, int green, int blue, int alpha)
            {
            }

            @Override
            public void unsetDefaultColor()
            {
            }
        }
    }
}
