package me.ichun.mods.morph.client.render.hand;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import cpw.mods.modlauncher.api.INameMappingService;
import me.ichun.mods.morph.api.event.MorphLoadResourceEvent;
import me.ichun.mods.morph.api.morph.MorphInfo;
import me.ichun.mods.morph.api.morph.MorphState;
import me.ichun.mods.morph.client.render.MorphRenderHandler;
import me.ichun.mods.morph.common.Morph;
import me.ichun.mods.morph.common.morph.MorphHandler;
import me.ichun.mods.morph.common.resource.ResourceHandler;
import me.ichun.mods.morph.mixin.ModelPartAccessorMixin;
import me.ichun.mods.morph.mixin.QuadrupedModelAccessorMixin;
import me.ichun.mods.morph.mixin.WolfModelAccessorMixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class HandHandler
{
    private static final Gson GSON = new Gson();
    private static final Map<Class<?>, HandInfo> MODEL_HAND_INFO = new HashMap<>();

    public static HandHandler instance;

    public boolean renderHand(PlayerRenderer playerRenderer, PoseStack poseStack, MultiBufferSource buffer, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve)
    {
        Minecraft minecraft = Minecraft.getInstance();
        if(player != minecraft.player || minecraft.level == null || MorphRenderHandler.isRenderingMorph)
        {
            return false;
        }

        MorphInfo info = MorphHandler.INSTANCE.getMorphInfo(player);
        if(!info.isMorphed())
        {
            return false;
        }

        float partialTick = minecraft.getFrameTime();
        boolean leftHand = playerRenderer.getModel().rightArm != arm;
        HandAnchor handAnchor = new HandAnchor(arm.x, arm.y, arm.z, arm.yRot, arm.zRot);
        float morphProgress = info.getMorphProgress(partialTick);
        float transitionProgress = getHandTransitionProgress(info, partialTick);
        if(morphProgress < 1F)
        {
            if(transitionProgress > 0F && transitionProgress < 1F)
            {
                MorphRenderHandler.ModelRendererCapture previous = captureStateHand(info.prevState, player, handAnchor, leftHand, poseStack, buffer, light, partialTick);
                MorphRenderHandler.ModelRendererCapture next = captureStateHand(info.nextState, player, handAnchor, leftHand, poseStack, buffer, light, partialTick);
                if(previous != null && next != null && (!previous.infos.isEmpty() || !next.infos.isEmpty()))
                {
                    MorphRenderHandler.ModelRendererCapture.renderInterpolated(previous, next, poseStack, buffer, light, OverlayTexture.NO_OVERLAY, transitionProgress, 1F);
                    return true;
                }
            }

            MorphState state = transitionProgress >= 1F ? info.nextState : info.prevState;
            ResourceLocation texture = MorphHandler.INSTANCE.getMorphSkinTexture();
            if(renderStateHand(state.getEntityInstance(minecraft.level, player), handAnchor, leftHand, false, poseStack, buffer, light, partialTick, texture, 1F))
            {
                return true;
            }
            renderFallbackHand(arm, poseStack, buffer, light, texture);
            return true;
        }

        LivingEntity living = info.nextState.getEntityInstance(minecraft.level, player);
        EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(living);
        ResourceLocation texture = renderer != null ? renderer.getTextureLocation(living) : MorphHandler.INSTANCE.getMorphSkinTexture();
        if(renderStateHand(living, handAnchor, leftHand, isPlayerState(info.nextState), poseStack, buffer, light, partialTick, texture, 1F))
        {
            return true;
        }
        renderFallbackHand(arm, poseStack, buffer, light, texture);
        return true;
    }

    private static float getHandTransitionProgress(MorphInfo info, float partialTick)
    {
        if(info.morphingTime <= 20)
        {
            return info.getTransitionProgressSine(partialTick);
        }

        float progress = Mth.clamp((info.morphTime - 10F + partialTick) / (info.morphingTime - 20F), 0F, 1F);
        return (float)Math.sin(progress * Math.PI * 0.5D);
    }

    private static void renderFallbackHand(ModelPart playerArm, PoseStack poseStack, MultiBufferSource buffer, int light, ResourceLocation texture)
    {
        HandAnchor handAnchor = new HandAnchor(playerArm.x, playerArm.y, playerArm.z, playerArm.yRot, playerArm.zRot);
        renderParts(List.of(new HandPart(playerArm, null)), poseStack, buffer.getBuffer(RenderType.entityTranslucent(texture)), light, 1F, handAnchor);
    }

    private static boolean renderStateHand(LivingEntity living, HandAnchor handAnchor, boolean leftHand, boolean includePlayerSleeve, PoseStack poseStack, MultiBufferSource buffer, int light, float partialTick, ResourceLocation texture, float alpha)
    {
        EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(living);
        if(!(renderer instanceof LivingEntityRenderer<?, ?> livingRenderer))
        {
            return false;
        }

        EntityModel<?> model = livingRenderer.getModel();
        prepareModel(renderer, living, buffer, light, partialTick);
        List<HandPart> parts = getHandParts(model, leftHand, includePlayerSleeve);
        if(parts.isEmpty())
        {
            return true;
        }

        return renderParts(parts, poseStack, buffer.getBuffer(RenderType.entityTranslucent(texture)), light, alpha, handAnchor);
    }

    private static MorphRenderHandler.ModelRendererCapture captureStateHand(MorphState state, Player player, HandAnchor handAnchor, boolean leftHand, PoseStack poseStack, MultiBufferSource buffer, int light, float partialTick)
    {
        ClientLevel level = Minecraft.getInstance().level;
        if(level == null)
        {
            return null;
        }
        LivingEntity living = state.getEntityInstance(level, player);
        EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(living);
        if(!(renderer instanceof LivingEntityRenderer<?, ?> livingRenderer))
        {
            return null;
        }

        prepareModel(renderer, living, buffer, light, partialTick);
        List<HandPart> parts = getHandParts(livingRenderer.getModel(), leftHand, false);
        MorphRenderHandler.ModelRendererCapture capture = new MorphRenderHandler.ModelRendererCapture();
        if(parts.isEmpty())
        {
            return capture;
        }

        MorphRenderHandler.ModelRendererCapture previousCapture = MorphRenderHandler.currentCapture;
        MorphRenderHandler.currentCapture = capture;
        try
        {
            renderParts(parts, poseStack, buffer.getBuffer(RenderType.entityTranslucent(MorphHandler.INSTANCE.getMorphSkinTexture())), light, 1F, handAnchor);
        }
        finally
        {
            MorphRenderHandler.currentCapture = previousCapture;
        }
        return capture;
    }

    private static void prepareModel(EntityRenderer<? super LivingEntity> renderer, LivingEntity living, MultiBufferSource buffer, int light, float partialTick)
    {
        PoseStack offscreenStack = new PoseStack();
        offscreenStack.translate(0D, -500D, 0D);
        boolean wasRenderingMorph = MorphRenderHandler.isRenderingMorph;
        MorphRenderHandler.isRenderingMorph = true;
        try
        {
            MorphRenderHandler.renderLiving(renderer, living, offscreenStack, buffer, light, partialTick);
        }
        finally
        {
            MorphRenderHandler.isRenderingMorph = wasRenderingMorph;
        }
    }

    private static List<HandPart> getHandParts(EntityModel<?> model, boolean leftHand, boolean includePlayerSleeve)
    {
        if(model instanceof QuadrupedModel<?> quadrupedModel)
        {
            QuadrupedModelAccessorMixin accessor = (QuadrupedModelAccessorMixin)(Object)quadrupedModel;
            return List.of(new HandPart(leftHand ? accessor.morph$getLeftFrontLeg() : accessor.morph$getRightFrontLeg(), null));
        }
        if(model instanceof WolfModel<?> wolfModel)
        {
            WolfModelAccessorMixin accessor = (WolfModelAccessorMixin)(Object)wolfModel;
            return List.of(new HandPart(leftHand ? accessor.morph$getLeftFrontLeg() : accessor.morph$getRightFrontLeg(), null));
        }
        if(model instanceof PlayerModel<?> playerModel)
        {
            ArrayList<HandPart> parts = new ArrayList<>(2);
            parts.add(new HandPart(leftHand ? playerModel.leftArm : playerModel.rightArm, null));
            if(includePlayerSleeve)
            {
                parts.add(new HandPart(leftHand ? playerModel.leftSleeve : playerModel.rightSleeve, null));
            }
            return parts;
        }

        HandInfo info = getHandInfo(model.getClass());
        if(info != null)
        {
            List<HandPart> parts = info.getParts(model, leftHand);
            if(!parts.isEmpty())
            {
                return parts;
            }
        }

        ModelPart frontLeg = getNamedModelPart(model, leftHand ? "leftFrontLeg" : "rightFrontLeg");
        if(frontLeg != null)
        {
            return List.of(new HandPart(frontLeg, null));
        }
        ModelPart arm = getNamedModelPart(model, leftHand ? "leftArm" : "rightArm");
        if(arm != null)
        {
            return List.of(new HandPart(arm, null));
        }

        ArrayList<HandPart> parts = new ArrayList<>(2);
        if(model instanceof HumanoidModel<?> humanoidModel)
        {
            parts.add(new HandPart(leftHand ? humanoidModel.leftArm : humanoidModel.rightArm, null));
        }
        return parts;
    }

    private static ModelPart getNamedModelPart(EntityModel<?> model, String fieldName)
    {
        Field field = findField(model.getClass(), fieldName);
        if(field == null)
        {
            return null;
        }
        try
        {
            return (ModelPart)field.get(model);
        }
        catch(IllegalAccessException | ClassCastException e)
        {
            Morph.LOGGER.warn("Could not resolve hand model field {} in {}", fieldName, model.getClass().getName(), e);
            return null;
        }
    }

    private record HandAnchor(float x, float y, float z, float yRot, float zRot)
    {
    }

    private static boolean isPlayerState(MorphState state)
    {
        return state != null && state.variant.id.equals(BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.PLAYER));
    }

    private static HandInfo getHandInfo(Class<?> modelClass)
    {
        Class<?> current = modelClass;
        while(current != null && current != EntityModel.class)
        {
            HandInfo info = MODEL_HAND_INFO.get(current);
            if(info != null)
            {
                return info;
            }
            current = current.getSuperclass();
        }
        return null;
    }

    private static boolean renderParts(List<HandPart> parts, PoseStack poseStack, VertexConsumer buffer, int light, float alpha, HandAnchor handAnchor)
    {
        boolean rendered = false;
        for(HandPart handPart : parts)
        {
            ModelPart part = handPart.resolve();
            if(part == null || !part.visible)
            {
                continue;
            }

            float xRot = part.xRot;
            float yRot = part.yRot;
            float zRot = part.zRot;
            float x = part.x;
            float y = part.y;
            float z = part.z;
            part.xRot = 0F;
            if(handAnchor != null)
            {
                part.x = handAnchor.x;
                part.y = handAnchor.y;
                part.z = handAnchor.z;
                part.yRot = handAnchor.yRot;
                part.zRot = handAnchor.zRot;
            }
            else
            {
                part.yRot = 0F;
                part.zRot = 0F;
            }
            poseStack.pushPose();
            try
            {
                part.translateAndRotate(poseStack);
                applyPlacementCorrectors(handPart.placementCorrectors, poseStack);
                rendered |= renderPartContents(part, poseStack, buffer, light, alpha);
            }
            finally
            {
                poseStack.popPose();
                part.xRot = xRot;
                part.yRot = yRot;
                part.zRot = zRot;
                part.x = x;
                part.y = y;
                part.z = z;
            }
        }
        return rendered;
    }

    private static boolean renderPartContents(ModelPart part, PoseStack poseStack, VertexConsumer buffer, int light, float alpha)
    {
        ModelPartAccessorMixin accessor = (ModelPartAccessorMixin)(Object)part;
        boolean rendered = false;
        if(!part.skipDraw)
        {
            for(ModelPart.Cube cube : accessor.morph$getCubes())
            {
                cube.compile(poseStack.last(), buffer, light, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, alpha);
                rendered = true;
            }
        }
        for(ModelPart child : accessor.morph$getChildren().values())
        {
            if(child.visible)
            {
                poseStack.pushPose();
                child.translateAndRotate(poseStack);
                rendered |= renderPartContents(child, poseStack, buffer, light, alpha);
                poseStack.popPose();
            }
        }
        return rendered;
    }

    private static void applyPlacementCorrectors(PlacementCorrector[] correctors, PoseStack poseStack)
    {
        if(correctors == null)
        {
            return;
        }
        for(PlacementCorrector corrector : correctors)
        {
            if(corrector.type == null || corrector.axis == null || corrector.amount == null)
            {
                continue;
            }
            float amount = corrector.amount.floatValue();
            switch(corrector.type)
            {
                case "scale" -> {
                    float x = corrector.axis.equals("all") || corrector.axis.equals("x") ? amount : 1F;
                    float y = corrector.axis.equals("all") || corrector.axis.equals("y") ? amount : 1F;
                    float z = corrector.axis.equals("all") || corrector.axis.equals("z") ? amount : 1F;
                    poseStack.scale(x, y, z);
                }
                case "translate" -> {
                    double x = corrector.axis.equals("x") ? amount : 0D;
                    double y = corrector.axis.equals("y") ? amount : 0D;
                    double z = corrector.axis.equals("z") ? amount : 0D;
                    poseStack.translate(x, y, z);
                }
                case "rotate" -> {
                    if(corrector.axis.equals("x"))
                    {
                        poseStack.mulPose(Axis.XP.rotationDegrees(amount));
                    }
                    else if(corrector.axis.equals("y"))
                    {
                        poseStack.mulPose(Axis.YP.rotationDegrees(amount));
                    }
                    else if(corrector.axis.equals("z"))
                    {
                        poseStack.mulPose(Axis.ZP.rotationDegrees(amount));
                    }
                }
            }
        }
    }

    public static void setState(boolean allowed)
    {
        if(allowed && instance == null)
        {
            instance = new HandHandler();
        }
        else if(!allowed && instance != null)
        {
            instance = null;
        }
    }

    public static void loadHandInfos()
    {
        MODEL_HAND_INFO.clear();
        Path handDirectory = ResourceHandler.getMorphDir().resolve("hand");
        try
        {
            Files.createDirectories(handDirectory);
            try(Stream<Path> files = Files.walk(handDirectory))
            {
                files.filter(path -> path.toString().endsWith(".json")).forEach(path -> loadHandInfo(path));
            }
        }
        catch(IOException e)
        {
            Morph.LOGGER.error("Error loading hand info files", e);
        }
        Morph.LOGGER.info("Loaded {} Hand Info(s)", MODEL_HAND_INFO.size());
        MinecraftForge.EVENT_BUS.post(new MorphLoadResourceEvent(MorphLoadResourceEvent.Type.HAND));
    }

    private static void loadHandInfo(Path path)
    {
        try
        {
            HandInfo info = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), HandInfo.class);
            if(info == null || !info.setup())
            {
                Morph.LOGGER.warn("Ignoring invalid hand info file: {}", path);
                return;
            }
            HandInfo previous = MODEL_HAND_INFO.putIfAbsent(info.modelClass, info);
            if(previous != null)
            {
                Morph.LOGGER.warn("Hand Info for {} already exists: {}", info.modelClass.getName(), path);
            }
        }
        catch(IOException | JsonParseException | IllegalStateException e)
        {
            Morph.LOGGER.error("Error reading hand info file: {}", path, e);
        }
    }

    private static Class<?> resolveModelClass(String className) throws ClassNotFoundException
    {
        try
        {
            return Class.forName(className);
        }
        catch(ClassNotFoundException ignored)
        {
            String simpleName = className.substring(className.lastIndexOf('.') + 1);
            if(simpleName.equals("BipedModel"))
            {
                return HumanoidModel.class;
            }
            if(simpleName.equals("SnowManModel"))
            {
                return Class.forName("net.minecraft.client.model.SnowGolemModel");
            }
            if(className.startsWith("net.minecraft.client.renderer.entity.model."))
            {
                return Class.forName("net.minecraft.client.model." + simpleName);
            }
            throw ignored;
        }
    }

    private static Field findField(Class<?> modelClass, String fieldName)
    {
        String mappedName = ObfuscationReflectionHelper.remapName(INameMappingService.Domain.FIELD, fieldName);
        String legacyName = switch(fieldName)
        {
            case "field_178723_h" -> "rightArm";
            case "field_178724_i" -> "leftArm";
            case "field_178732_b" -> "rightSleeve";
            case "field_178734_a" -> "leftSleeve";
            case "field_78144_f" -> "leftFrontLeg";
            case "field_78147_e" -> "rightFrontLeg";
            case "field_78179_f" -> "leftFrontLeg";
            case "field_78182_e" -> "rightFrontLeg";
            case "field_78115_e" -> "leftArm";
            case "field_78130_g" -> "leftFrontLeg";
            case "field_78129_f" -> "rightFrontLeg";
            case "field_217123_l" -> "leftFrontLeg";
            case "field_217122_k" -> "rightFrontLeg";
            case "field_78127_b" -> "tentacles";
            case "field_228264_h_" -> "leftFrontLeg";
            case "field_228265_i_" -> "rightFrontLeg";
            case "field_191224_h" -> "leftArm";
            case "field_191223_g" -> "rightArm";
            case "field_78174_d" -> "leftArm";
            case "field_78177_c" -> "rightArm";
            case "field_228278_i_" -> "leftFrontLeg";
            case "field_228277_h_" -> "rightFrontLeg";
            case "field_78160_c" -> "leftFrontLeg";
            case "field_78157_d" -> "rightFrontLeg";
            case "field_178692_f" -> "leftFrontLeg";
            case "field_178693_g" -> "rightFrontLeg";
            case "field_217174_j" -> "leftFrontLeg";
            case "field_217173_i" -> "rightFrontLeg";
            case "field_78192_d" -> "leftArm";
            case "field_78193_e" -> "rightArm";
            case "field_78211_k" -> "leftFrontLeg";
            case "field_78210_j" -> "rightFrontLeg";
            case "field_78201_b" -> "tentacles";
            case "field_239119_b_" -> "leftLeg";
            case "field_239118_a_" -> "rightLeg";
            case "field_78188_e" -> "leftLeg";
            case "field_78187_d" -> "rightLeg";
            default -> fieldName;
        };
        String[] candidates = mappedName.equals(legacyName) ? new String[] { legacyName, fieldName } : new String[] { mappedName, legacyName, fieldName };
        Class<?> current = modelClass;
        while(current != null && current != Object.class)
        {
            for(String candidate : candidates)
            {
                try
                {
                    Field field = current.getDeclaredField(candidate);
                    field.setAccessible(true);
                    return field;
                }
                catch(NoSuchFieldException ignored)
                {
                }
            }
            current = current.getSuperclass();
        }
        return null;
    }

    private static final class HandInfo
    {
        private String forClass;
        private HandPart[] leftHandParts;
        private HandPart[] rightHandParts;
        private Class<?> modelClass;

        private boolean setup()
        {
            try
            {
                modelClass = resolveModelClass(forClass);
                if(!EntityModel.class.isAssignableFrom(modelClass))
                {
                    return false;
                }
                for(HandPart part : getPartArray(leftHandParts))
                {
                    if(!part.setup(modelClass))
                    {
                        return false;
                    }
                }
                for(HandPart part : getPartArray(rightHandParts))
                {
                    if(!part.setup(modelClass))
                    {
                        return false;
                    }
                }
                return true;
            }
            catch(ClassNotFoundException | NullPointerException e)
            {
                Morph.LOGGER.warn("Could not find model class for hand info {}", forClass);
                return false;
            }
        }

        private List<HandPart> getParts(EntityModel<?> model, boolean leftHand)
        {
            HandPart[] parts = leftHand ? leftHandParts : rightHandParts;
            ArrayList<HandPart> resolved = new ArrayList<>();
            for(HandPart part : getPartArray(parts))
            {
                part.model = model;
                if(part.resolve() != null)
                {
                    resolved.add(part);
                }
            }
            return resolved;
        }
    }

    private static HandPart[] getPartArray(HandPart[] parts)
    {
        return parts == null ? new HandPart[0] : parts;
    }

    private static final class HandPart
    {
        private String fieldName;
        private PlacementCorrector[] placementCorrectors;
        private transient Field field;
        private transient int[] indices = new int[0];
        private transient EntityModel<?> model;

        private HandPart()
        {
        }

        private HandPart(ModelPart part, PlacementCorrector[] correctors)
        {
            this.fieldName = "";
            this.placementCorrectors = correctors;
            this.model = null;
            this.resolvedPart = part;
        }

        private transient ModelPart resolvedPart;

        private boolean setup(Class<?> modelClass)
        {
            if(fieldName == null)
            {
                return false;
            }
            int bracket = fieldName.indexOf('[');
            String name = bracket < 0 ? fieldName : fieldName.substring(0, bracket);
            field = findField(modelClass, name);
            if(field == null)
            {
                Morph.LOGGER.warn("Could not find hand model field {} in {}", fieldName, modelClass.getName());
                return false;
            }
            ArrayList<Integer> fieldIndices = new ArrayList<>();
            int nextIndex = bracket;
            while(nextIndex >= 0)
            {
                int end = fieldName.indexOf(']', nextIndex);
                if(end < 0)
                {
                    return false;
                }
                try
                {
                    fieldIndices.add(Integer.parseInt(fieldName.substring(nextIndex + 1, end)));
                }
                catch(NumberFormatException e)
                {
                    return false;
                }
                nextIndex = fieldName.indexOf('[', end);
            }
            indices = fieldIndices.stream().mapToInt(Integer::intValue).toArray();
            return true;
        }

        private ModelPart resolve()
        {
            if(resolvedPart != null)
            {
                return resolvedPart;
            }
            if(field == null || model == null)
            {
                return null;
            }
            try
            {
                Object value = field.get(model);
                for(int index : indices)
                {
                    value = value.getClass().isArray() ? Array.get(value, index) : ((List<?>)value).get(index);
                }
                return value instanceof ModelPart part ? part : null;
            }
            catch(IllegalAccessException | IndexOutOfBoundsException | NullPointerException e)
            {
                Morph.LOGGER.warn("Could not resolve hand model part {}", fieldName, e);
                return null;
            }
        }
    }

    private static final class PlacementCorrector
    {
        private String type;
        private String axis;
        private Double amount;
    }
}
