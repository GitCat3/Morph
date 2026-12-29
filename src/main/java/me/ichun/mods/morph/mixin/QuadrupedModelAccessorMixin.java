package me.ichun.mods.morph.mixin;

import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(QuadrupedModel.class)
public interface QuadrupedModelAccessorMixin
{
    @Accessor("leftFrontLeg")
    ModelPart morph$getLeftFrontLeg();

    @Accessor("rightFrontLeg")
    ModelPart morph$getRightFrontLeg();
}
