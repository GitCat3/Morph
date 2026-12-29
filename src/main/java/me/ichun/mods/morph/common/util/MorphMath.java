package me.ichun.mods.morph.common.util;

public final class MorphMath
{
    private MorphMath()
    {
    }

    public static float sineifyProgress(float progress)
    {
        return (float)((1D - Math.cos(progress * Math.PI)) * 0.5D);
    }
}
