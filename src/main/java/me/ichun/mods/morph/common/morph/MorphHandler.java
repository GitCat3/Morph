package me.ichun.mods.morph.common.morph;

import com.google.common.base.Splitter;
import com.mojang.authlib.GameProfile;
import me.ichun.mods.ichunutil.common.config.ConfigBase;
import me.ichun.mods.morph.api.IApi;
import me.ichun.mods.morph.api.event.MorphEvent;
import me.ichun.mods.morph.api.mob.MobData;
import me.ichun.mods.morph.api.mob.nbt.NbtModifier;
import me.ichun.mods.morph.api.mob.trait.Trait;
import me.ichun.mods.morph.api.mob.trait.ability.Ability;
import me.ichun.mods.morph.api.morph.AttributeConfig;
import me.ichun.mods.morph.api.morph.MorphInfo;
import me.ichun.mods.morph.api.morph.MorphState;
import me.ichun.mods.morph.api.morph.MorphVariant;
import me.ichun.mods.morph.common.Morph;
import me.ichun.mods.morph.common.mob.MobDataHandler;
import me.ichun.mods.morph.common.mob.TraitHandler;
import me.ichun.mods.morph.common.mode.MorphMode;
import me.ichun.mods.morph.common.mode.MorphModeType;
import me.ichun.mods.morph.common.mode.ClassicMode;
import me.ichun.mods.morph.common.morph.nbt.NbtHandler;
import me.ichun.mods.morph.common.morph.save.MorphSavedData;
import me.ichun.mods.morph.common.morph.save.PlayerMorphData;
import me.ichun.mods.morph.common.packet.PacketAcquisition;
import me.ichun.mods.morph.common.packet.PacketMorphInfo;
import me.ichun.mods.morph.common.packet.PacketUpdateMorph;
import me.ichun.mods.morph.mixin.AbstractHorseAccessorMixin;
import me.ichun.mods.morph.mixin.LlamaInvokerMixin;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WoolCarpetBlock;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MorphHandler implements IApi
{
    public static final Splitter ON_SEMI_COLON = Splitter.on(";").trimResults().omitEmptyStrings();
    private static final ResourceLocation TEX_MORPH_SKIN = new ResourceLocation("morph", "textures/skin/morphskin.png"); //call the getter.

    private static final ArrayList<BiConsumer<LivingEntity, CompoundTag>> VARIANT_SPECIAL_TAG_SETTERS = Util.make(new ArrayList<>(), list -> {
        list.add((living, tag) -> {
            if(living instanceof AgeableMob) //ForcedAge is only called when eating, useless for keeping a mob a baby.
            {
                tag.putInt("Age", living.isBaby() ? -24000 : 0);
            }
        });
        list.add((living, tag) -> {
            if(living instanceof Panda)
            {
                Panda panda = (Panda)living;

                if(!panda.getMainGene().isRecessive()) //if main gene not recessive
                {
                    tag.putString("HiddenGene", "normal");
                }
                else if(panda.getMainGene() != panda.getHiddenGene())//main gene is recessive, check hidden gene, if not equal, panda is normal
                {
                    tag.putString("MainGene", "normal");
                    tag.putString("HiddenGene", "normal");
                }
            }
        });
        list.add((living, tag) -> {
            if(living instanceof WitherBoss)
            {
                int i = ((WitherBoss)living).getInvulnerableTicks();
                tag.putInt("Invul", i > 0 && (i > 80 || i / 5 % 2 != 1) ? 100000000 : 0);
            }
        });
        list.add((living, tag) -> {
            if(living instanceof NeutralMob)
            {
                tag.putInt("AngerTime", ((NeutralMob)living).isAngry() ? 100000000 : 0);
            }
        });
    });

    private static final ArrayList<BiConsumer<LivingEntity, CompoundTag>> VARIANT_SPECIAL_TAG_READERS = Util.make(new ArrayList<>(), list -> {
        list.add((living, tag) -> {
            if(living.level().isClientSide && living instanceof EnderDragon)
            {
                ((EnderDragon)living).getPhaseManager().setPhase(EnderDragonPhase.HOLDING_PATTERN);
            }
        });
        list.add((living, tag) -> {
            if(living instanceof NeutralMob)
            {
                ((NeutralMob)living).setRemainingPersistentAngerTime(tag.getInt("AngerTime"));
            }
        });
        list.add((living, tag) -> {
            if(living instanceof Llama llama)
            {
                SimpleContainer inventory = ((AbstractHorseAccessorMixin)(Object)llama).morph$getInventory();
                llama.setChest(!inventory.getItem(0).isEmpty());
                Block carpet = Block.byItem(inventory.getItem(1).getItem());
                ((LlamaInvokerMixin)(Object)llama).morph$setSwag(carpet instanceof WoolCarpetBlock woolCarpet ? woolCarpet.getColor() : null);
            }
        });
    });

    private static final ArrayList<BiConsumer<LivingEntity, Player>> PLAYER_MORPH_SYNC_FUNCTIONS = Util.make(new ArrayList<>(), list -> {
        list.add((living, player) -> {
            if(Morph.configServer.silentMorphs)
            {
                living.setSilent(true);
            }
        });
        list.add((living, player) -> {
            if(living instanceof AgeableMob)
            {
                ((AgeableMob)living).setAge(living.isBaby() ? -24000 : 0);
            }
        });
        list.add((living, player) -> {
            if(living instanceof Mob)
            {
                Mob mob = (Mob)living;
                mob.setLeftHanded(player.getMainArm() == HumanoidArm.LEFT);
                mob.setAggressive(player.isUsingItem());
            }
        });
        list.add((living, player) -> {
            if(living instanceof NeutralMob)
            {
                ((NeutralMob)living).setRemainingPersistentAngerTime(((NeutralMob)living).isAngry() ? 1000 : 0);
            }
        });
    });

    private MorphMode currentMode = new ClassicMode();
    private MorphSavedData saveData;

    public void handleMurderEvent(ServerPlayer player, LivingEntity living)
    {
        currentMode.handleMurderEvent(player, living);
    }

    public void setMorphMode(MorphModeType type)
    {
        currentMode = type.createMode();
    }

    public void setSaveData(MorphSavedData data)
    {
        saveData = data;
    }

    public MorphSavedData getSaveData()
    {
        return saveData;
    }

    public PlayerMorphData getPlayerMorphData(Player player)
    {
        if(player.level().isClientSide)
        {
            return Morph.eventHandlerClient.morphData;
        }
        return saveData.playerMorphs.computeIfAbsent(player.getGameProfile().getId(), k -> new PlayerMorphData(player.getGameProfile().getId()));
    }

    //API overrides
    public static final MorphHandler INSTANCE = new MorphHandler();

    @Nonnull
    @Override
    public GameProfile getGameProfile(UUID uuid, String name)
    {
        if(uuid != null && FMLEnvironment.dist.isClient())
        {
            Minecraft minecraft = Minecraft.getInstance();
            if(minecraft.getConnection() != null)
            {
                PlayerInfo playerInfo = minecraft.getConnection().getPlayerInfo(uuid);
                if(playerInfo != null)
                {
                    return playerInfo.getProfile();
                }
            }
        }

        if(uuid != null)
        {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if(server != null)
            {
                GameProfile profile = server.getProfileCache().get(uuid).orElse(null);
                if(profile != null)
                {
                    return profile;
                }
            }
        }

        return new GameProfile(uuid, name != null ? name : uuid != null ? uuid.toString() : null);
    }

    @Override
    public String getMorphModeName()
    {
        return currentMode != null ? currentMode.getModeName() : IApi.super.getMorphModeName();
    }

    @Override
    public void spawnAnimation(Player player, LivingEntity living, boolean isMorphAcquisition)
    {
        Morph.channel.sendToTracking(new PacketAcquisition(player.getId(), living.getId(), isMorphAcquisition), player);
    }

    //Morph overrides
    @Override
    @Nonnull
    public MorphInfo getMorphInfo(Player player)
    {
        return player.getCapability(MorphInfo.CAPABILITY_INSTANCE).orElse(new MorphInfoImpl(player)); //if the player entity has no morph capabilities, just send a dummy morph info
    }

    @Override
    public boolean canShowMorphSelector(Player player)
    {
        return currentMode != null ? currentMode.canShowMorphSelector(player) : IApi.super.canShowMorphSelector(player);
    }

    @Override
    public boolean canMorph(Player player)
    {
        return currentMode != null && currentMode.canMorph(player);
    }

    @Override
    public boolean canAcquireMorph(Player player, LivingEntity living)
    {
        return currentMode != null ? currentMode.canAcquireMorph(player, living, createVariant(living)) : IApi.super.canAcquireMorph(player, living);
    }

    @Override
    @Nullable
    public MorphVariant createVariant(LivingEntity living)
    {
        boolean isPlayer = living instanceof Player;
        if(isPlayer)
        {
            MorphInfo morphInfo = getMorphInfo((Player)living);
            if(morphInfo.isMorphed())
            {
                if(morphInfo.getMorphProgress(1F) < 1F) //mid morph, no variant!
                {
                    return null;
                }

                living = morphInfo.getActiveMorphEntity(); //set the living into the morph the player is playing as right now.
            }
        }

        for(Pattern p : Morph.configServer.disabledMobsID)
        {
            Matcher m = p.matcher(BuiltInRegistries.ENTITY_TYPE.getKey(living.getType()).toString());
            if(m.matches())
            {
                return null;
            }
        }

        MobData data = MobDataHandler.getMobData(living);
        if(data != null && data.disableAcquiringMorph != null && data.disableAcquiringMorph)
        {
            return null;
        }

        isPlayer = living instanceof Player;
        MorphVariant variant = new MorphVariant(BuiltInRegistries.ENTITY_TYPE.getKey(living.getType()));

        if(isPlayer)
        {
            variant.thisVariant = new MorphVariant.Variant();
            variant.thisVariant.playerUUID = ((Player)living).getGameProfile().getId();
        }
        else
        {
            CompoundTag tag = new CompoundTag();//TODO glint effect for ability??

            //Remove the item from the mob first as it affects their attributes
            EnumMap<EquipmentSlot, ItemStack> livingItems = new EnumMap<>(EquipmentSlot.class);
            for(EquipmentSlot value : EquipmentSlot.values())
            {
                ItemStack item = living.getItemBySlot(value);
                if(item != ItemStack.EMPTY)
                {
                    livingItems.put(value, item);
                    living.setItemSlot(value, ItemStack.EMPTY);
                }
            }
            //Write the supported attributes to our Morph NBT
            variant.writeSupportedAttributes(living);

            //Replace the mob's items
            livingItems.forEach(living::setItemSlot);

            //write the default info
            MorphVariant.writeDefaults(living, tag);

            living.saveWithoutId(tag);
            //we have the default info

            //time to apply the NBT modifiers
            NbtModifier nbtModifier = NbtHandler.getModifierFor(living);
            nbtModifier.apply(tag);

            writeSpecialTags(living, tag);

            //Clean empty tags
            NbtHandler.removeEmptyCompoundTags(tag);

            variant.setLiving(tag);

            variant.thisVariant = new MorphVariant.Variant();
        }

        return variant;
    }

    private void writeSpecialTags(LivingEntity living, CompoundTag tag)
    {
        for(BiConsumer<LivingEntity, CompoundTag> consumer : VARIANT_SPECIAL_TAG_SETTERS)
        {
            consumer.accept(living, tag);
        }
    }

    @Override
    public boolean acquireMorph(ServerPlayer player, MorphVariant variant)
    {
        PlayerMorphData playerMorphData = MorphHandler.INSTANCE.getPlayerMorphData(player);
        if(!playerMorphData.containsVariant(variant))
        {
            for(Pattern p : Morph.configServer.disabledMobsID)
            {
                Matcher m = p.matcher(variant.id.toString());
                if(m.matches())
                {
                    return false;
                }
            }

            if(MinecraftForge.EVENT_BUS.post(new MorphEvent.Acquire(player, variant))) return false;

            MorphVariant parentVariant = playerMorphData.addVariant(variant);

            Morph.channel.sendTo(new PacketUpdateMorph(parentVariant.write(new CompoundTag())), player);

            saveData.setDirty();

            return true;
        }
        return false;
    }

    @Override
    public boolean morphTo(ServerPlayer player, MorphVariant variant)
    {
        MorphInfo info = MorphHandler.INSTANCE.getMorphInfo(player);

        if(MinecraftForge.EVENT_BUS.post(new MorphEvent.Morph(player, variant))) return false;

        info.setNextState(new MorphState(variant, player), Math.max(1, currentMode.getMorphingDuration(player)));

        Morph.channel.sendToTracking(new PacketMorphInfo(player.getId(), info.write(new CompoundTag())), player);

        return true;
    }

    @Override
    public boolean demorph(ServerPlayer player)
    {
        MorphVariant variant = MorphVariant.createPlayerMorph(player.getGameProfile().getId(), true);
        variant.thisVariant.identifier = MorphVariant.IDENTIFIER_DEFAULT_PLAYER_STATE;
        return morphTo(player, variant);
    }

    @Override
    public Map<ResourceLocation, AttributeConfig> getSupportedAttributes()
    {
        return Morph.configServer.supportedAttributesMap;
    }

    @Nullable
    @Override
    public LivingEntity getActiveMorphEntity(Player player)
    {
        return getMorphInfo(player).getActiveMorphEntity();
    }

    @Override
    public boolean isEntityAMorph(LivingEntity living)
    {
        return living != null && living.getPersistentData().contains(MorphVariant.NBT_PLAYER_ID);
    }

    @Nullable
    @Override
    public UUID getUuidOfPlayerForMorph(LivingEntity living)
    {
        return living != null && living.getPersistentData().contains(MorphVariant.NBT_PLAYER_ID) ? living.getPersistentData().getUUID(MorphVariant.NBT_PLAYER_ID) : null;
    }

    @Nonnull
    @Override
    public ResourceLocation getMorphSkinTexture()
    {
        return TEX_MORPH_SKIN;
    }

    @Override
    public List<BiConsumer<LivingEntity, Player>> getModPlayerMorphSyncConsumers()
    {
        return PLAYER_MORPH_SYNC_FUNCTIONS;
    }

    @Override
    public List<BiConsumer<LivingEntity, CompoundTag>> getVariantNbtTagSetters()
    {
        return VARIANT_SPECIAL_TAG_SETTERS;
    }

    @Override
    public List<BiConsumer<LivingEntity, CompoundTag>> getVariantNbtTagReaders()
    {
        return VARIANT_SPECIAL_TAG_READERS;
    }

    @Override
    public void registerMobData(@Nonnull ResourceLocation rl, @Nonnull MobData data)
    {
        MobDataHandler.registerMobData(rl, data);
    }

    @Override
    public void registerTrait(@Nonnull String type, @Nonnull Class<? extends Trait> clz)
    {
        TraitHandler.registerTrait(type, clz);
    }

    @Override
    public ArrayList<Trait<?>> getTraitsForVariant(MorphVariant variant, Player player)
    {
        return currentMode != null ? currentMode.getTraitsForVariant(player, variant) : IApi.super.getTraitsForVariant(variant, player);
    }

    @Override
    public boolean canUseAbility(Player player, Ability<?> ability)
    {
        return currentMode != null ? currentMode.canUseAbility(player, ability) : IApi.super.canUseAbility(player, ability);
    }

    public boolean isPlayerAllowed(@Nonnull Player player, @Nonnull ConfigBase.FilterType type, @Nonnull List<String> names)
    {
        return (type == ConfigBase.FilterType.ALLOW) == names.contains(player.getGameProfile().getName());
    }
}
