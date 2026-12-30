package me.ichun.mods.morph.api.mob.nbt;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.HashSet;

public final class CompoundTagUtils
{
    private CompoundTagUtils() {}

    public static void copyInto(CompoundTag source, CompoundTag target)
    {
        for(String key : source.getAllKeys())
        {
            Tag value = source.get(key);
            if(value != null)
            {
                target.put(key, value.copy());
            }
        }
    }

    public static void clear(CompoundTag tag)
    {
        for(String key : new HashSet<>(tag.getAllKeys()))
        {
            tag.remove(key);
        }
    }
}
