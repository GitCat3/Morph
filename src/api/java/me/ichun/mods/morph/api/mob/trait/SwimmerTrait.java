package me.ichun.mods.morph.api.mob.trait;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;

public class SwimmerTrait extends Trait<SwimmerTrait>
        implements IEventBusRequired
{
    public Float swimMultiplier;
    public Float landMultiplier;
    public Boolean doNotAffectFog;

    public transient float lastStrength = 0F;
    public transient float lastSwimMul = 1F;
    public transient boolean doNotRemoveAttribute;

    public SwimmerTrait()
    {
        type = "traitSwimmer";
    }

    @Override
    public void addHooks()
    {
        if(!(doNotAffectFog != null && doNotAffectFog))
        {
            super.addHooks();
        }

        if(swimMultiplier == null)
        {
            swimMultiplier = 1F;
        }

        if(landMultiplier == null)
        {
            landMultiplier = 1F;
        }
    }

    @Override
    public void removeHooks()
    {
        super.removeHooks();

        if(!doNotRemoveAttribute)
        {
            setSwimAttribute(1F);
        }
    }

    @Override
    public void tick(float strength)
    {
        lastStrength = strength;

        if(swimMultiplier != 0F)
        {
            if(player.isInWaterOrBubble())
            {
                setSwimAttribute(1F + ((swimMultiplier - 1F) * strength));
            }
        }

        if(landMultiplier != 0F)
        {
            if(!player.isInWaterOrBubble() && player.onGround())
            {
                multiplyMotion(1F + ((landMultiplier - 1F) * strength));
            }
        }
    }

    @Override
    public void transitionalTick(SwimmerTrait prevTrait, float transitionProgress)
    {
        prevTrait.doNotRemoveAttribute = true;

        float swimMul = Mth.lerp(transitionProgress, prevTrait.swimMultiplier, swimMultiplier);
        if(swimMul != 0F)
        {
            if(player.isInWaterOrBubble())
            {
                setSwimAttribute(swimMul);
            }
        }

        float landMul = Mth.lerp(transitionProgress, prevTrait.landMultiplier, landMultiplier);
        if(landMul != 0F)
        {
            if(!player.isInWaterOrBubble() && player.onGround())
            {
                multiplyMotion(landMul);
            }
        }
    }

    public void setSwimAttribute(float mul)
    {
        if(player.level().isClientSide)
        {
            return;
        }

        final AttributeInstance playerAttribute = player.getAttribute(ForgeMod.SWIM_SPEED.get());
        if(playerAttribute != null)
        {
            if(lastSwimMul != mul)
            {
                lastSwimMul = mul;

                UUID uuid = UUID.nameUUIDFromBytes("MorphAttr:traitSwimmer".getBytes(java.nio.charset.StandardCharsets.UTF_8));

                //you can't reapply the same modifier, so lets remove it
                playerAttribute.removePermanentModifier(uuid);

                if(mul != 1F)
                {
                    playerAttribute.addPermanentModifier(new AttributeModifier(uuid, "MorphAttributeModifier:traitSwimmer", mul, AttributeModifier.Operation.MULTIPLY_TOTAL));
                }
            }
        }
    }

    public void multiplyMotion(float mul)
    {
        player.setDeltaMovement(player.getDeltaMovement().multiply(mul, mul, mul));
    }

    @Override
    public boolean canTransitionTo(Trait<?> trait)
    {
        if(trait instanceof SwimmerTrait)
        {
            return doNotAffectFog == ((SwimmerTrait)trait).doNotAffectFog;
        }
        return false;
    }

    @Override
    public SwimmerTrait copy()
    {
        SwimmerTrait trait = new SwimmerTrait();
        trait.swimMultiplier = this.swimMultiplier;
        trait.landMultiplier = this.landMultiplier;
        trait.doNotAffectFog = this.doNotAffectFog;
        return trait;
    }

    @OnlyIn(Dist.CLIENT)
    @SubscribeEvent
    public void onRenderFog(ViewportEvent.RenderFog event)
    {
        if(event.getCamera().getEntity() == player)
        {
            net.minecraft.world.level.material.FogType fluid = event.getCamera().getFluidInCamera();
            if(fluid == net.minecraft.world.level.material.FogType.WATER)
            {
                float farPlane = event.getFarPlaneDistance();
                if(player instanceof LocalPlayer localPlayer)
                {
                    farPlane += localPlayer.getWaterVision() * 96.0F;
                }
                event.setFarPlaneDistance(farPlane * (1F + 0.5F * lastStrength));
            }
            else if(landMultiplier < 1F && fluid != net.minecraft.world.level.material.FogType.LAVA)
            {
                float farPlane = event.getFarPlaneDistance();
                event.setFarPlaneDistance(Mth.lerp(lastStrength, farPlane, Math.max(farPlane - 16.0F, 32.0F) * landMultiplier));
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    @SubscribeEvent
    public void onFogColor(ViewportEvent.ComputeFogColor event)
    {
        if(event.getCamera().getEntity() == player)
        {
            if(event.getCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.WATER)
            {
                float multi = 1F + 4F * lastStrength;
                event.setRed(event.getRed() * multi);
                event.setBlue(event.getBlue() * multi);
                event.setGreen(event.getGreen() * multi);
            }
        }
    }
}
