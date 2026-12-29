package me.ichun.mods.morph.mixin;

import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WolfModel.class)
public interface WolfModelAccessorMixin
{
    @Accessor("leftFrontLeg")
    ModelPart morph$getLeftFrontLeg();

    @Accessor("rightFrontLeg")
    ModelPart morph$getRightFrontLeg();
}
