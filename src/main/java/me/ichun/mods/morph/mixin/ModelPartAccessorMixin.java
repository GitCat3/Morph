package me.ichun.mods.morph.mixin;

import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;

@Mixin(ModelPart.class)
public interface ModelPartAccessorMixin
{
    @Accessor("cubes")
    List<ModelPart.Cube> morph$getCubes();

    @Accessor("children")
    Map<String, ModelPart> morph$getChildren();
}
