package me.ichun.mods.morph.common.morph.save;

import me.ichun.mods.morph.api.morph.MorphVariant;
import net.minecraft.nbt.CompoundTag;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.UUID;

public class PlayerMorphData
{
    public UUID owner;
    public ArrayList<MorphVariant> morphs;

    public PlayerMorphData()
    {
        this.morphs = new ArrayList<>();
    }

    public PlayerMorphData(UUID owner)
    {
        this.owner = owner;

        //Add the player's default morph
        this.morphs = new ArrayList<>();
        MorphVariant variant = MorphVariant.createPlayerMorph(owner, false);
        variant.variants.get(0).identifier = MorphVariant.IDENTIFIER_DEFAULT_PLAYER_STATE;
        this.morphs.add(variant); //add the player as a morph, this should never be deleted.
    }

    public boolean containsVariant(MorphVariant variant)
    {
        for(MorphVariant morph : morphs)
        {
            if(morph.id.equals(variant.id))
            {
                return morph.containsVariant(variant);
            }
        }
        return false;
    }

    public MorphVariant addVariant(MorphVariant variant) //returns the morph it was added to.
    {
        for(MorphVariant morph : morphs)
        {
            if(morph.combineVariants(variant))
            {
                return morph;
            }
        }

        //it wasn't added, add it.
        MorphVariant varClone = MorphVariant.createFromNBT(variant.write(new CompoundTag()));

        varClone.variants.add(variant.thisVariant);
        varClone.thisVariant = null;

        morphs.add(varClone);
        return varClone;
    }

    public CompoundTag write(CompoundTag tag)
    {
        tag.putUUID("owner", owner);
        tag.putInt("morphCount", morphs.size());
        for(int i = 0; i < morphs.size(); i++)
        {
            tag.put("morph_" + i, morphs.get(i).write(new CompoundTag()));
        }

        return tag;
    }

    public void read(CompoundTag tag)
    {
        owner = tag.getUUID("owner");

        morphs.clear();
        int count = tag.getInt("morphCount");
        for(int i = 0; i < count; i++)
        {
            morphs.add(MorphVariant.createFromNBT(tag.getCompound("morph_" + i)));
        }
    }
}
