package me.ichun.mods.morph.common;

import me.ichun.mods.ichunutil.common.network.PacketChannel;
import me.ichun.mods.ichunutil.common.iChunUtil;
import me.ichun.mods.ichunutil.loader.forge.PacketChannelForge;
import me.ichun.mods.morph.api.MorphApi;
import me.ichun.mods.morph.api.mob.MobData;
import me.ichun.mods.morph.api.mob.trait.Trait;
import me.ichun.mods.morph.api.morph.MorphInfo;
import me.ichun.mods.morph.client.config.ConfigClient;
import me.ichun.mods.morph.client.core.EventHandlerClient;
import me.ichun.mods.morph.client.core.KeyBinds;
import me.ichun.mods.morph.client.entity.EntityAcquisition;
import me.ichun.mods.morph.client.render.RenderEntityAcquisition;
import me.ichun.mods.morph.common.config.ConfigServer;
import me.ichun.mods.morph.common.core.EventHandlerServer;
import me.ichun.mods.morph.common.mob.MobDataHandler;
import me.ichun.mods.morph.common.mob.TraitHandler;
import me.ichun.mods.morph.common.morph.MorphHandler;
import me.ichun.mods.morph.common.packet.*;
import me.ichun.mods.morph.common.resource.ResourceHandler;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.network.chat.Component;
import me.ichun.mods.ichunutil.client.gui.config.WorkspaceConfigs;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.*;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.function.BiConsumer;

@Mod(Morph.MOD_ID)
public class Morph
{
    public static final String MOD_NAME = "Morph";
    public static final String MOD_ID = "morph";
    public static final int PROTOCOL = 2; //Network protocol

    public static final Logger LOGGER = LogManager.getLogger();

    public static ConfigServer configServer;
    public static ConfigClient configClient;

    public static EventHandlerClient eventHandlerClient;
    public static EventHandlerServer eventHandlerServer;

    public static PacketChannel channel;

    public Morph()
    {
        if(!ResourceHandler.setupEnv())
        {
            LOGGER.fatal("Error initialising Morph Resource Handler! Terminating init.");
            return;
        }

        configServer = iChunUtil.d().registerConfig(new ConfigServer());

        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();

        Sounds.REGISTRY.register(bus);

        bus.addListener(this::onCommonSetup);
        bus.addListener(this::processIMC);
        bus.addListener(this::finishLoading);

        MinecraftForge.EVENT_BUS.register(eventHandlerServer = new EventHandlerServer());

        MorphApi.setApiImpl(MorphHandler.INSTANCE);

        channel = new PacketChannelForge(new ResourceLocation(MOD_ID, "channel"), PROTOCOL,
                PacketPlayerData.class,
                PacketRequestMorphInfo.class,
                PacketMorphInfo.class,
                PacketUpdateMorph.class,
                PacketMorphInput.class,
                PacketAcquisition.class,
                PacketInvalidateClientHealth.class,
                PacketOpenGenerator.class
        );

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            configClient = iChunUtil.d().registerConfig(new ConfigClient());

            EntityTypes.REGISTRY.register(bus);
            bus.addListener(this::onRegisterKeyMappings);
            bus.addListener(this::onRegisterRenderers);

            MinecraftForge.EVENT_BUS.register(eventHandlerClient = new EventHandlerClient());
            ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new ConfigScreenHandler.ConfigScreenFactory(WorkspaceConfigs::new));

        });
    }

    private void onCommonSetup(FMLCommonSetupEvent event)
    {
    }

    @OnlyIn(Dist.CLIENT)
    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event)
    {
        KeyBinds.init(event);
    }

    @OnlyIn(Dist.CLIENT)
    private void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event)
    {
        event.registerEntityRenderer(EntityTypes.ACQUISITION.get(), RenderEntityAcquisition::new);
    }

    private void processIMC(InterModProcessEvent event)
    {
        //Register mod trait.
        event.getIMCStream(m -> m.equalsIgnoreCase("trait")).forEach(msg -> {
            Object o = msg.getMessageSupplier().get();
            if(o instanceof Class)
            {
                Class clz = (Class)o;
                if(Trait.class.isAssignableFrom(clz))
                {
                    try
                    {
                        Trait t = (Trait)clz.newInstance();
                        if(t.type != null && !t.type.isEmpty())
                        {
                            TraitHandler.registerTrait(t.type, clz);
                            LOGGER.info("IMC: Registering trait type {} from mod {}", t.type, msg.getSenderModId());
                        }
                        else
                        {
                            LOGGER.warn("IMC: Invalid trait type from {}", msg.getSenderModId());
                        }
                    }
                    catch(InstantiationException | IllegalAccessException e)
                    {
                        LOGGER.error("IMC: Error retrieving trait type from {}", msg.getSenderModId());
                        e.printStackTrace();
                    }
                }
                else
                {
                    LOGGER.warn("IMC: Non-Trait class type trait from {}", msg.getSenderModId());
                }
            }
            else
            {
                LOGGER.warn("IMC: Non-class type trait from {}", msg.getSenderModId());
            }
        });

        //Register mod mob data
        event.getIMCStream(m -> m.equalsIgnoreCase("mob")).forEach(msg -> {
            Object o = msg.getMessageSupplier().get();
            if(o instanceof MobData)
            {
                MobData data = (MobData)o;
                if(data.forEntity != null && !data.forEntity.isEmpty())
                {
                    ResourceLocation rl = new ResourceLocation(data.forEntity);

                    MobDataHandler.registerMobData(rl, data);

                    LOGGER.info("IMC: Registering MobData for {} from mod {}", rl.toString(), msg.getSenderModId());
                }
                else
                {
                    LOGGER.warn("IMC: Invalid MobData forEntity from {}", msg.getSenderModId());
                }
            }
            else
            {
                LOGGER.warn("IMC: Non-MobData object from {}", msg.getSenderModId());
            }
        });

        //Register mod morph synchers
        event.getIMCStream(m -> m.equalsIgnoreCase("morphSync")).forEach(msg -> {
            Object o = msg.getMessageSupplier().get();
            if(o instanceof BiConsumer)
            {
                BiConsumer consumer = (BiConsumer)o;

                MorphHandler.INSTANCE.getModPlayerMorphSyncConsumers().add(consumer);

                LOGGER.info("IMC: Registering morph sync BiConsumer from mod {}", msg.getSenderModId());
            }
            else
            {
                LOGGER.warn("IMC: Non-BiConsumer morph sync object from {}", msg.getSenderModId());
            }
        });

        //Register third party mob NBT tag setters
        event.getIMCStream(m -> m.equalsIgnoreCase("variantNbtSetter")).forEach(msg -> {
            Object o = msg.getMessageSupplier().get();
            if(o instanceof BiConsumer)
            {
                BiConsumer consumer = (BiConsumer)o;

                MorphHandler.INSTANCE.getVariantNbtTagSetters().add(consumer);

                LOGGER.info("IMC: Registering variant NBT setter BiConsumer from mod {}", msg.getSenderModId());
            }
            else
            {
                LOGGER.warn("IMC: Non-BiConsumer NBT setter object from {}", msg.getSenderModId());
            }
        });

        //Register third party mob NBT tag readers
        event.getIMCStream(m -> m.equalsIgnoreCase("variantNbtReader")).forEach(msg -> {
            Object o = msg.getMessageSupplier().get();
            if(o instanceof BiConsumer)
            {
                BiConsumer consumer = (BiConsumer)o;

                MorphHandler.INSTANCE.getVariantNbtTagReaders().add(consumer);

                LOGGER.info("IMC: Registering variant NBT reader BiConsumer from mod {}", msg.getSenderModId());
            }
            else
            {
                LOGGER.warn("IMC: Non-BiConsumer NBT reader object from {}", msg.getSenderModId());
            }
        });
    }

    private void finishLoading(FMLLoadCompleteEvent event)
    {
        ResourceHandler.loadResources();
    }

    public static class Sounds
    {
        private static final DeferredRegister<SoundEvent> REGISTRY = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MOD_ID); //.setRegistryName(new ResourceLocation("torched", "rpt") ??

        public static final RegistryObject<SoundEvent> MORPH = REGISTRY.register("morph", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("morph", "morph")));
    }

    public static class EntityTypes
    {
        public static final DeferredRegister<EntityType<?>> REGISTRY = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
        public static final RegistryObject<EntityType<EntityAcquisition>> ACQUISITION = REGISTRY.register("acquisition", () ->
                EntityType.Builder.of(EntityAcquisition::new, MobCategory.MISC)
                        .sized(0.1F, 0.1F)
                        .noSave()
                        .noSummon()
                        .fireImmune()
                        .build("morph:acquisition"));
    }
}
