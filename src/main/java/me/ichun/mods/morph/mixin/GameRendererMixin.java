package me.ichun.mods.morph.mixin;

import me.ichun.mods.morph.api.morph.MorphInfo;
import me.ichun.mods.morph.common.morph.MorphHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(net.minecraft.client.renderer.GameRenderer.class)
public abstract class GameRendererMixin
{
    @ModifyArg(
            method = "bobHurt",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V",
                    ordinal = 0
            ),
            index = 0
    )
    private Quaternionf morph$removeDeathViewRoll(Quaternionf rotation)
    {
        return isMorphing() ? new Quaternionf() : rotation;
    }

    @ModifyArg(
            method = "bobHurt",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V",
                    ordinal = 2
            ),
            index = 0
    )
    private Quaternionf morph$removeHurtViewRoll(Quaternionf rotation)
    {
        return isMorphing() ? new Quaternionf() : rotation;
    }

    @ModifyArg(
            method = "bobView",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V",
                    ordinal = 0
            ),
            index = 0
    )
    private Quaternionf morph$removeTransitionViewRoll(Quaternionf rotation)
    {
        return isMorphing() ? new Quaternionf() : rotation;
    }

    private static boolean isMorphing()
    {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if(player == null || minecraft.getCameraEntity() != player)
        {
            return false;
        }

        MorphInfo info = MorphHandler.INSTANCE.getMorphInfo(player);
        return info.isMorphed() && info.getMorphProgress(1F) < 1F;
    }
}
