package me.ichun.mods.morph.mixin;

import me.ichun.mods.morph.api.morph.MorphInfo;
import me.ichun.mods.morph.common.morph.MorphHandler;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin
{
    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    private float eyeHeight;

    @Shadow
    private float eyeHeightOld;

    @Inject(method = "setup", at = @At("RETURN"))
    private void morph$interpolateCameraEyeHeight(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo ci)
    {
        Minecraft minecraft = Minecraft.getInstance();
        if(entity != minecraft.player || !(entity instanceof Player player) || player.isSleeping())
        {
            return;
        }

        MorphInfo info = MorphHandler.INSTANCE.getMorphInfo(player);
        if(!info.isMorphed())
        {
            return;
        }

        float smoothedEyeHeight = Mth.lerp(partialTick, eyeHeightOld, eyeHeight);
        double correction = info.getMorphEyeHeight(partialTick) - smoothedEyeHeight;
        Vec3 cameraPosition = ((Camera)(Object)this).getPosition();
        setPosition(new Vec3(cameraPosition.x, cameraPosition.y + correction, cameraPosition.z));
    }
}
