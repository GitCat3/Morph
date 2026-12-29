package me.ichun.mods.morph.client.config;

import me.ichun.mods.ichunutil.common.config.ConfigBase;
import me.ichun.mods.ichunutil.common.config.annotations.CategoryDivider;
import me.ichun.mods.ichunutil.common.config.annotations.Prop;
import me.ichun.mods.ichunutil.client.gui.bns.constraint.Constraint;
import me.ichun.mods.ichunutil.client.gui.bns.window.view.element.ElementButton;
import me.ichun.mods.ichunutil.client.gui.bns.window.view.element.ElementList;
import me.ichun.mods.morph.common.Morph;
import me.ichun.mods.morph.client.render.hand.HandHandler;
import me.ichun.mods.morph.common.resource.ResourceHandler;
import net.minecraft.client.resources.language.I18n;
import net.minecraftforge.fml.ModLoadingContext;

import javax.annotation.Nonnull;
import java.io.IOException;

public class ConfigClient extends ConfigBase
{
    @CategoryDivider(name = "clientOnly")
    @Prop(min = 0)
    public int selectorDistanceFromTop = 30;

    @Prop(min = 0, max = 30)
    public double selectorScale = 1D;

    public boolean selectorAllowMouseControl = true;

    @Prop(min = 0D, max = 1D)
    public double radialScale = 0.75D;

    @Prop(min = 0, max = 1)
    public int acquisitionPlayAnimation = 1; //0 = no, 1 = morph

    @Prop(min = 3, max = 100)
    public int acquisitionTendrilMaxChild = 10; //also estimated ticks to get to entity at max

    @Prop(min = 0, max = 100)
    public int acquisitionTendrilPartOpacity = 5;


    public boolean morphDisableRidingPlayerRenderInFirstPerson = true;

    public boolean morphAllowHandOverride = true;

    @Prop(min = 0, max = 2, guiElementOverride = "Morph:reloadResources")
    public int guiMinecraftStyle = 2;

    public ConfigClient()
    {
        super(ModLoadingContext.get().getActiveContainer().getModId() + "-client.toml");
    }

    @Nonnull
    @Override
    public String getModId()
    {
        return Morph.MOD_ID;
    }

    @Nonnull
    @Override
    public String getConfigName()
    {
        return Morph.MOD_NAME;
    }

    @Override
    public ConfigBase.Type getConfigType()
    {
        return ConfigBase.Type.CLIENT;
    }

    @Override
    public void onConfigLoaded()
    {
        super.onConfigLoaded();
        HandHandler.setState(morphAllowHandOverride);
    }

    @Override
    public void registerGuiElementOverrides()
    {
        super.registerGuiElementOverrides();
        guiElementOverrides.put("Morph:reloadResources", (entry, item) -> {
            ElementButton<?> reload = new ElementButton<>(item, "config.morph.resources.reload.btn", button -> ResourceHandler.reloadAllResources());
            reload.setTooltip(I18n.get("config.morph.resources.reload.desc"));
            reload.setSize(80, 14);
            reload.setConstraint(new Constraint(reload).top(item, Constraint.Property.Type.TOP, 3).bottom(item, Constraint.Property.Type.BOTTOM, 3).right(item, Constraint.Property.Type.RIGHT, 8));
            item.addElement(reload);

            ElementButton<?> reextract = new ElementButton<>(item, "config.morph.resources.reload.reextract", button -> {
                try
                {
                    ResourceHandler.extractFiles(ResourceHandler.getMorphDir().resolve(ResourceHandler.MOB_SUPPORT_VERSION + ".extracted"));
                    ResourceHandler.reloadAllResources();
                }
                catch(IOException e)
                {
                    Morph.LOGGER.error("Failed to re-extract Morph support resources", e);
                }
            });
            reextract.setTooltip(I18n.get("config.morph.resources.reload.reextract.desc"));
            reextract.setSize(80, 14);
            reextract.setConstraint(new Constraint(reextract).top(item, Constraint.Property.Type.TOP, 3).bottom(item, Constraint.Property.Type.BOTTOM, 3).right(reload, Constraint.Property.Type.LEFT, 4));
            item.addElement(reextract);
            return false;
        });
    }
}
