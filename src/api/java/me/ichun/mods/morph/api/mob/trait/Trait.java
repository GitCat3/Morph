package me.ichun.mods.morph.api.mob.trait;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.loading.FMLEnvironment;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;

public abstract class Trait<T extends Trait> implements Comparable<T>
{
    @Nonnull
    public String type;
    public String upgradeFor; //TODO make upgrades
    public Double purchaseCost;
    public Boolean hidden;

    public transient Player player;
    public transient ArrayList<Trait<?>> stateTraits;
    @Nullable
    public transient LivingEntity livingInstance;

    //also used to set default values if not set in the JSON
    public void addHooks()
    {
        if(this instanceof IEventBusRequired)
        {
            MinecraftForge.EVENT_BUS.register(this);
        }
    }

    public void removeHooks()
    {
        if(this instanceof IEventBusRequired)
        {
            MinecraftForge.EVENT_BUS.unregister(this);
        }
    }

    public abstract void tick(float strength); //Strength ranges 0 - 1F

    public void transitionalTick(T prevTrait, float transitionProgress)
    {
        this.tick(1F); // by default, no transitional state, just tick at max strength
    }

    public void doTick(float strength)
    {
        this.tick(strength);
    }

    public void doTransitionalTick(T prevTrait, float transitionProgress)
    {
        this.transitionalTick(prevTrait, transitionProgress);
    }

    public boolean canTransitionTo(Trait<?> trait)
    {
        return this.getClass().equals(trait.getClass());
    }

    public abstract T copy();

    //IN-GAME INFO
    public String getTranslationKeyRoot()
    {
        return translationKeyRootOverride() == null ? "morph.trait." + type : translationKeyRootOverride();
    }

    private String translationKeyRootOverride() //we use <key>.name/desc/<field>.name/<field>.desc. If left null, defaults to Morph's prefix "morph.trait.<type>"
    {
        return null;
    }

    public boolean isHidden()
    {
        return hidden != null && hidden;
    }

    public ResourceLocation texIcon()
    {
        if(type == null)
        {
            return null;
        }

        String icon = switch(type)
        {
            case "traitFallNegate", "abilitySlowFall" -> "fall_negate";
            case "traitFloat" -> "float";
            case "traitHostile" -> "hostile";
            case "traitImmunityFire" -> "fire_immunity";
            case "traitSink" -> "sink";
            case "traitWaterSensitivity" -> "water_allergy";
            case "traitIntimidate" -> "fear";
            case "traitStepHeight" -> "step";
            case "traitSwimmer" -> "swim";
            case "traitSunburn" -> "sunburn";
            case "abilityClimb" -> "climb";
            case "abilityFlight", "abilityFlightFlap" -> "fly";
            case "traitEffectResistance" -> getEffectResistanceIcon();
            default -> null;
        };
        return icon == null ? null : new ResourceLocation("morph", "textures/icon/" + icon + ".png");
    }

    @Nullable
    private String getEffectResistanceIcon()
    {
        if(this instanceof EffectResistanceTrait resistance)
        {
            return switch(resistance.effectId == null ? "" : resistance.effectId)
            {
                case "minecraft:poison" -> "poison_resistance";
                case "minecraft:wither" -> "wither_resistance";
                default -> null;
            };
        }
        return null;
    }
    //END IN-GAME INFO

    public boolean isAbility()
    {
        return false;
    }

    @Override
    public int compareTo(T o)
    {
        if(!this.isAbility() && o.isAbility())
        {
            //we're before
            return -1;
        }
        else if(this.isAbility() && !o.isAbility())
        {
            //we're after
            return 1;
        }
        else if(FMLEnvironment.dist.isClient())
        {
            return compareTranslatedName(o);
        }
        return type.compareTo(o.type);
    }

    @OnlyIn(Dist.CLIENT)
    private int compareTranslatedName(T o)
    {
        return I18n.get(getTranslationKeyRoot() + ".name").compareTo(I18n.get(o.getTranslationKeyRoot() + ".name"));
    }
}
