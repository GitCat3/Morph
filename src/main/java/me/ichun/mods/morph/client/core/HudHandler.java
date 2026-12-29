package me.ichun.mods.morph.client.core;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.systems.RenderSystem;
import me.ichun.mods.ichunutil.client.gui.mouse.MouseHelper;
import me.ichun.mods.ichunutil.client.key.KeyListener;
import me.ichun.mods.ichunutil.client.render.NativeImageTexture;
import me.ichun.mods.ichunutil.client.render.RenderHelper;
import me.ichun.mods.ichunutil.common.entity.EntityHelper;
import me.ichun.mods.ichunutil.common.iChunUtil;
import me.ichun.mods.morph.api.morph.MorphInfo;
import me.ichun.mods.morph.api.morph.MorphState;
import me.ichun.mods.morph.api.morph.MorphVariant;
import me.ichun.mods.morph.api.mob.trait.Trait;
import me.ichun.mods.morph.common.Morph;
import me.ichun.mods.morph.common.morph.MorphHandler;
import me.ichun.mods.morph.common.morph.save.PlayerMorphData;
import me.ichun.mods.morph.common.packet.PacketMorphInput;
import me.ichun.mods.morph.common.util.MorphMath;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.GameRenderer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.GraphicsStatus;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

import java.awt.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;

@OnlyIn(Dist.CLIENT)
public class HudHandler
{
    public static final ResourceLocation TEX_QS_FAVOURITE = new ResourceLocation("morph", "textures/gui/fav.png");
    public static final ResourceLocation TEX_QS_SELECTED = new ResourceLocation("morph", "textures/gui/gui_selected.png");
    public static final ResourceLocation TEX_QS_UNSELECTED = new ResourceLocation("morph", "textures/gui/gui_unselected.png");
    public static final ResourceLocation TEX_QS_UNSELECTED_SIDE = new ResourceLocation("morph", "textures/gui/gui_unselected_side.png");

    private static final PoseStack LIGHT_STACK = Util.make(new PoseStack(), stack -> stack.translate(1D, -1D, 0D));

    private final Minecraft mc;

    //selector stuff
    private static final int SHOW_SELECTOR_TIME = 8;
    private static final int INDEX_TIME = 4;

    public boolean showSelector = false;
    public int showTime = 0;

    public int indexChangeTime = 0;
    public double lastIndexVert = 0D;
    public double lastIndexHori = 0D;

    public int indexVert = 0;
    public int indexHori = 0;

    //radial stuff
    private static final int RADIAL_TIME = 3;

    public boolean showRadial = false;
    public int radialTime = 0;

    public RadialMode radialMode = null;

    public ArrayList<MorphVariant> radialFavourites = null;

    //key listeners
    public boolean keyEscDown;
    public boolean keyEnterDown;
    public boolean keyDeleteDown;

    public boolean keyDirUp;
    public boolean keyDirDown;
    public boolean keyDirLeft;
    public boolean keyDirRight;

    public HashMap<MorphVariant, MorphState> morphStates = new HashMap<>();

    public HudHandler(Minecraft mc, PlayerMorphData morphData)
    {
        this.mc = mc;
    }

    public void handleInput(KeyListener keyBind, boolean isReleased)
    {
        if(mc.player == null) // ???what
        {
            return;
        }

        if(keyBind == KeyBinds.keySelectorUp || keyBind == KeyBinds.keySelectorDown || keyBind == KeyBinds.keySelectorLeft || keyBind == KeyBinds.keySelectorRight || keyBind == KeyBinds.keyFavourite)
        {
            handleMorphInput(keyBind, isReleased);
        }
    }

    private void handleMorphInput(KeyListener keyBind, boolean isReleased)
    {
        if(MorphHandler.INSTANCE.canShowMorphSelector(mc.player))
        {
            if(keyBind == KeyBinds.keySelectorDown || keyBind == KeyBinds.keySelectorUp || keyBind == KeyBinds.keySelectorLeft || keyBind == KeyBinds.keySelectorRight)
            {
                if(showSelector)
                {
                    shiftIndexSelector(keyBind == KeyBinds.keySelectorDown || keyBind == KeyBinds.keySelectorRight, keyBind == KeyBinds.keySelectorLeft || keyBind == KeyBinds.keySelectorRight);
                }
                else
                {
                    showSelector = true;

                    setIndicesToCurrentMorph();

                    //reset the keydowns
                    keyEscDown = false;
                    keyEnterDown = false;
                }
            }
            else if(keyBind == KeyBinds.keyFavourite)
            {
                if(showSelector)
                {
                    if(isReleased)
                    {
                        toggleFavourite();
                    }
                }
                else if(!isReleased)
                {
                    //open radial menu
                    if(!showRadial)
                    {
                        gatherFavourites();

                        showRadial = true;
                        radialTime = 0;
                        radialMode = RadialMode.FAVOURITE;

                        mc.mouseHandler.releaseMouse();
                    }
                }
                else if(radialMode == RadialMode.FAVOURITE)
                {
                    //confirm radial menu selection
                    confirmRadial();
                }
            }
        }
        else if(!(keyBind == KeyBinds.keyFavourite && isReleased)) //favourite triggers twice
        {
        }
    }

    public void setIndicesToCurrentMorph()
    {
        PlayerMorphData morphData = getMorphData();

        indexVert = indexHori = 0; //the player default morph should always be first.

        MorphInfo info = MorphHandler.INSTANCE.getMorphInfo(mc.player);
        if(info.isMorphed())
        {
            MorphVariant currentMorph = info.nextState.variant;
            for(int i = 0; i < morphData.morphs.size(); i++)
            {
                MorphVariant variant = morphData.morphs.get(i);
                if(variant.id.equals(currentMorph.id))
                {
                    indexVert = i;

                    for(int i1 = 0; i1 < variant.variants.size(); i1++)
                    {
                        MorphVariant.Variant morphVariant = variant.variants.get(i1);
                        if(morphVariant.identifier.equals(currentMorph.thisVariant.identifier))
                        {
                            indexHori = i1;
                            lastIndexHori = variant.variants.size() - 1;
                            break;
                        }
                    }

                    break;
                }
            }
        }

        lastIndexVert = indexVert;
        indexChangeTime = 0;
    }

    public void updateMorphs()
    {
        if(shouldRenderSelector())
        {
            validateIndices();
        }
    }

    private void tick()
    {
        //selector stuff
        if(showSelector)
        {
            showTime++;
            if(showTime > SHOW_SELECTOR_TIME)
            {
                showTime = SHOW_SELECTOR_TIME;
            }
        }
        else
        {
            showTime--;
            if(showTime < 0)
            {
                showTime = 0;
            }
        }

        indexChangeTime++;
        if(indexChangeTime > INDEX_TIME)
        {
            indexChangeTime = INDEX_TIME;
            lastIndexVert = indexVert;
            lastIndexHori = indexHori;
        }

        //radial stuff
        if(showRadial)
        {
            radialTime++;
            if(radialTime > RADIAL_TIME)
            {
                radialTime = RADIAL_TIME;
            }

            //TODO can radial menus show during selector? (later edit: yes, to select abilities)
        }

        updateKeyListeners();
    }

    private void updateKeyListeners()
    {
        boolean isEnterDown = InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_ENTER) || InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_KP_ENTER);
        boolean isEscDown = InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_ESCAPE);
        boolean isDeleteDown = InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_DELETE) || InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_KP_DECIMAL);

        boolean isDirUp = InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_UP);
        boolean isDirDown = InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_DOWN);
        boolean isDirLeft = InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_LEFT);
        boolean isDirRight = InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_RIGHT);

        if(showSelector || showRadial)
        {
            if(!keyEnterDown && isEnterDown)
            {
                if(showSelector)
                {
                    confirmSelector();
                }
                else
                {
                    confirmRadial();
                }
            }

            if(mc.screen != null || !keyEscDown && isEscDown)
            {
                if(showSelector)
                {
                    closeSelector();
                }
                else
                {
                    closeRadial();
                }
            }

            if(showSelector) //Only selector
            {
                if(!keyDeleteDown && isDeleteDown)
                {
                    deleteSelector();
                }

                if(!keyDirUp && isDirUp)
                {
                    shiftIndexSelector(false, false);
                }

                if(!keyDirDown && isDirDown)
                {
                    shiftIndexSelector(true, false);
                }

                if(!keyDirLeft && isDirLeft)
                {
                    shiftIndexSelector(false, true);
                }

                if(!keyDirRight && isDirRight)
                {
                    shiftIndexSelector(true, true);
                }
            }
        }
        keyEnterDown = isEnterDown;
        keyEscDown = isEscDown;
        keyDeleteDown = isDeleteDown;

        keyDirUp = isDirUp;
        keyDirDown = isDirDown;
        keyDirLeft = isDirLeft;
        keyDirRight = isDirRight;
    }

    private void confirmSelector()
    {
        MorphInfo info = MorphHandler.INSTANCE.getMorphInfo(mc.player);
        MorphVariant.Variant variant = getMorphData().morphs.get(indexVert).variants.get(indexHori);

        if(!info.isCurrentlyThisVariant(variant)) //if we're already morphed to this, don't morph to this.
        {
            Morph.channel.sendToServer(new PacketMorphInput(variant.identifier, false, false, false));
        }

        closeSelector();
    }

    private void deleteSelector()
    {
        if(MorphHandler.INSTANCE.getMorphModeName().equals("classic"))
        {
            MorphInfo info = MorphHandler.INSTANCE.getMorphInfo(mc.player);
            MorphVariant.Variant variant = getMorphData().morphs.get(indexVert).variants.get(indexHori);

            if(!info.isCurrentlyThisVariant(variant) && !variant.identifier.equals(MorphVariant.IDENTIFIER_DEFAULT_PLAYER_STATE)) //if we're already morphed to this, don't delete it. Also don't delete our default morph
            {
                Morph.channel.sendToServer(new PacketMorphInput(variant.identifier, false, false, true));
            }
        }
    }

    private void closeSelector()
    {
        showSelector = false;

        if(mc.screen instanceof PauseScreen)
        {
            mc.setScreen(null);
        }

        //makes the horizontal slider slide back in
        PlayerMorphData morphData = getMorphData();
        indexHori = morphData.morphs.get(indexVert).variants.size() - 1;
        indexChangeTime = 0;
    }

    private void confirmRadial()
    {
        if(isMouseOutsideRadialDeadZone(mc.getWindow()))
        {
            if(radialMode == RadialMode.FAVOURITE)
            {
                //morph to the selected Morph
                MorphInfo info = MorphHandler.INSTANCE.getMorphInfo(mc.player);
                MorphVariant variant = radialFavourites.get(MouseHelper.getSelectedIndex(radialFavourites.size()));

                if(!info.isCurrentlyThisVariant(variant.thisVariant)) //if we're already morphed to this, don't morph to this.
                {
                    Morph.channel.sendToServer(new PacketMorphInput(variant.thisVariant.identifier, false, false, false));
                }

                radialFavourites = null; //enjoy, GC.
            }
        }
        closeRadial();
    }

    private void closeRadial()
    {
        showRadial = false;
        radialMode = null;

        if(mc.screen instanceof PauseScreen)
        {
            mc.setScreen(null);
        }

        mc.mouseHandler.grabMouse();
    }

    private void toggleFavourite()
    {
        MorphVariant.Variant variant = getMorphData().morphs.get(indexVert).variants.get(indexHori);
        if(!variant.identifier.equals(MorphVariant.IDENTIFIER_DEFAULT_PLAYER_STATE)) //you can't favourite your personal variant
        {
            variant.isFavourite = !variant.isFavourite;

            Morph.channel.sendToServer(new PacketMorphInput(variant.identifier, true, variant.isFavourite, false));
        }
    }

    private void gatherFavourites()
    {
        radialFavourites = new ArrayList<>();
        radialFavourites.add(MorphVariant.createPlayerMorph(mc.player.getGameProfile().getId(), true));
        radialFavourites.get(0).thisVariant.identifier = MorphVariant.IDENTIFIER_DEFAULT_PLAYER_STATE;

        PlayerMorphData morphData = getMorphData();
        for(MorphVariant morph : morphData.morphs)
        {
            if(morph.hasFavourite())
            {
                for(MorphVariant.Variant variant : morph.variants)
                {
                    if(variant.isFavourite)
                    {
                        radialFavourites.add(morph.getAsVariant(variant));
                    }
                }
            }
        }
    }

    private void shiftIndexSelector(boolean isDown, boolean isHori)
    {
        PlayerMorphData morphData = getMorphData();
        if(isDown)
        {
            if(isHori) //adjust horizontally
            {
                lastIndexHori = (lastIndexHori + (indexHori - lastIndexHori) * (MorphMath.sineifyProgress(Mth.clamp((float)indexChangeTime / INDEX_TIME, 0F, 1F))));

                indexHori++;
                if(indexHori >= morphData.morphs.get(indexVert).variants.size())
                {
                    indexHori = 0;
                }
            }
            else
            {
                lastIndexVert = (lastIndexVert + (indexVert - lastIndexVert) * (MorphMath.sineifyProgress(Mth.clamp((float)indexChangeTime / INDEX_TIME, 0F, 1F))));

                indexVert++;
                if(indexVert >= morphData.morphs.size())
                {
                    indexVert = 0;
                }

                if(morphData.morphs.size() > 1)
                {
                    lastIndexHori = morphData.morphs.get(indexVert).variants.size() - 1;
                    indexHori = 0;//reset the hori index
                }
            }
        }
        else
        {
            if(isHori) //adjust horizontally
            {
                lastIndexHori = (lastIndexHori + (indexHori - lastIndexHori) * (MorphMath.sineifyProgress(Mth.clamp((float)indexChangeTime / INDEX_TIME, 0F, 1F))));

                indexHori--;
                if(indexHori < 0)
                {
                    indexHori = morphData.morphs.get(indexVert).variants.size() - 1;
                }
            }
            else
            {
                lastIndexVert = (lastIndexVert + (indexVert - lastIndexVert) * (MorphMath.sineifyProgress(Mth.clamp((float)indexChangeTime / INDEX_TIME, 0F, 1F))));

                indexVert--;
                if(indexVert < 0)
                {
                    indexVert = morphData.morphs.size() - 1;
                }

                if(morphData.morphs.size() > 1)
                {
                    lastIndexHori = morphData.morphs.get(indexVert).variants.size() - 1;
                    indexHori = 0;//reset the hori index
                }
            }
        }
        indexChangeTime = 0;
    }

    private void validateIndices()
    {
        PlayerMorphData morphData = getMorphData();
        if(indexVert >= morphData.morphs.size())
        {
            indexVert = 0;

            lastIndexHori = morphData.morphs.get(indexVert).variants.size() - 1;
            indexHori = 0;//reset the hori index
        }
        else if(indexVert < 0)
        {
            indexVert = morphData.morphs.size() - 1;

            lastIndexHori = morphData.morphs.get(indexVert).variants.size() - 1;
            indexHori = 0;//reset the hori index
        }

        if(indexHori >= morphData.morphs.get(indexVert).variants.size())
        {
            indexHori = 0;
        }
        else if(indexHori < 0)
        {
            indexHori = morphData.morphs.get(indexVert).variants.size() - 1;
        }

    }

    private void drawSelector(net.minecraft.client.gui.GuiGraphics graphics, float partialTick, Window window)
    {
        PlayerMorphData morphData = getMorphData();
        if(morphData == null || morphData.morphs.isEmpty())
        {
            return;
        }

        float size = Math.max(1F, (float)(50D * Morph.configClient.selectorScale));
        float showProgress = MorphMath.sineifyProgress(Mth.clamp((showTime + (showSelector ? partialTick : -partialTick)) / SHOW_SELECTOR_TIME, 0F, 1F));
        float indexProgress = MorphMath.sineifyProgress(Mth.clamp((indexChangeTime + partialTick) / INDEX_TIME, 0F, 1F));
        float verticalIndex = (float)(lastIndexVert + (indexVert - lastIndexVert) * indexProgress);
        float horizontalIndex = (float)(lastIndexHori + (indexHori - lastIndexHori) * indexProgress);
        float left = -size * (1F - showProgress);
        int top = Morph.configClient.selectorDistanceFromTop;
        int first = Math.max(0, indexVert - (int)Math.ceil(top / size) - 1);
        int last = Math.min(morphData.morphs.size(), indexVert + (int)Math.ceil((window.getGuiScaledHeight() - top) / size) + 1);
        MorphVariant currentMorph = getCurrentMorph();
        Player player = mc.player;

        for(int i = first; i < last; i++)
        {
            MorphVariant morph = morphData.morphs.get(i);
            float y = top + (i - verticalIndex) * size;
            if(i == indexVert)
            {
                for(int j = Math.max(0, indexHori - 1); j < morph.variants.size(); j++)
                {
                    MorphVariant.Variant selected = morph.variants.get(j);
                    MorphVariant variant = morph.getAsVariant(selected);
                    MorphState state = morphStates.computeIfAbsent(variant, v -> new MorphState(v, player));
                    state.variant.thisVariant.isFavourite = selected.isFavourite;
                    LivingEntity living = state.getEntityInstance(mc.level, player);

                    float x = left + (j - horizontalIndex) * size;
                    ResourceLocation background = j < morph.variants.size() - 1 ? TEX_QS_UNSELECTED_SIDE : TEX_QS_UNSELECTED;
                    graphics.blit(background, (int)x, (int)y, (int)size, (int)size, 0F, 0F, 64, 64, 64, 64);
                    if(j == indexHori)
                    {
                        graphics.blit(TEX_QS_SELECTED, (int)x, (int)y, (int)size, (int)size, 0F, 0F, 64, 64, 64, 64);
                    }
                    renderMorphEntity(graphics, living, x + size / 2F, y + size * 0.72F, getEntityPreviewScale(living, size));
                    drawTraitIcons(graphics, state, x, y, size);

                    if(j == 0 && morph.hasFavourite() || selected.isFavourite)
                    {
                        drawFavouriteIcon(graphics, x + 1F, y + size * 0.13F, size, selected.isFavourite);
                    }

                    if(j == morph.variants.size() - 1)
                    {
                        MorphVariant chosen = morph.getAsVariant(morph.variants.get(indexHori));
                        MorphState chosenState = morphStates.computeIfAbsent(chosen, v -> new MorphState(v, player));
                        LivingEntity selectedLiving = chosenState.getEntityInstance(mc.level, player);
                        Component name = getMorphName(variant, selectedLiving);
                        int color = chosen.equals(currentMorph) ? ChatFormatting.GOLD.getColor() : ChatFormatting.YELLOW.getColor();
                        int textX = Math.min((int)(x + size + 5F), window.getGuiScaledWidth() - mc.font.width(name) - 2);
                        graphics.drawString(mc.font, name, Math.max(2, textX), (int)(y + (size - mc.font.lineHeight) / 2F), color);
                    }
                }
            }
            else
            {
                MorphVariant.Variant firstVariant = morph.variants.get(0);
                MorphVariant variant = morph.getAsVariant(firstVariant);
                MorphState state = morphStates.computeIfAbsent(variant, v -> new MorphState(v, player));
                state.variant.thisVariant.isFavourite = firstVariant.isFavourite;
                LivingEntity living = state.getEntityInstance(mc.level, player);

                float scale = getEntityPreviewScale(living, size);
                if(i == Math.round(lastIndexVert))
                {
                    scale *= indexProgress;
                }
                graphics.blit(TEX_QS_UNSELECTED, (int)left, (int)y, (int)size, (int)size, 0F, 0F, 64, 64, 64, 64);
                renderMorphEntity(graphics, living, left + size / 2F, y + size * 0.72F, scale);
                drawTraitIcons(graphics, state, left, y, size);

                if(morph.hasFavourite())
                {
                    drawFavouriteIcon(graphics, left + 1F, y + size * 0.13F, size, false);
                }

                Component name = getMorphName(variant, living);
                int color = morph.id.equals(currentMorph.id) && morph.containsVariant(currentMorph) ? ChatFormatting.GOLD.getColor() : 0xFFFFFF;
                graphics.drawString(mc.font, name, (int)(left + size + 5F), (int)(y + (size - mc.font.lineHeight) / 2F), color);
            }
        }
    }

    private void drawTraitIcons(net.minecraft.client.gui.GuiGraphics graphics, MorphState state, float x, float y, float size)
    {
        int iconSize = Math.max(6, Math.round(size * 0.18F));
        int iconIndex = 0;
        for(Trait<?> trait : state.traits)
        {
            if(trait == null || trait.isHidden())
            {
                continue;
            }
            ResourceLocation icon = trait.texIcon();
            if(icon == null)
            {
                continue;
            }

            int iconX = (int)(x + size - (iconIndex + 1) * (iconSize + 1F));
            int iconY = (int)(y + size - iconSize - 1F);
            graphics.blit(icon, iconX, iconY, iconSize, iconSize, 0F, 0F, 16, 16, 16, 16);
            if(++iconIndex == 4)
            {
                break;
            }
        }
    }

    private void drawFavouriteIcon(net.minecraft.client.gui.GuiGraphics graphics, float x, float y, float size, boolean favourite)
    {
        int iconSize = Math.max(1, Math.round(size * 0.15F));
        RenderSystem.setShaderColor(favourite ? 1F : 0F, 1F, 1F, 1F);
        graphics.blit(TEX_QS_FAVOURITE, (int)x, (int)y, iconSize, iconSize, 0F, 0F, 16, 16, 16, 16);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    private void drawRadial(net.minecraft.client.gui.GuiGraphics graphics, float partialTick, Window window)
    {
        if(radialFavourites == null || radialFavourites.isEmpty())
        {
            return;
        }

        int centerX = window.getGuiScaledWidth() / 2;
        int centerY = window.getGuiScaledHeight() / 2;
        float radius = (float)(Math.min(window.getGuiScaledWidth(), window.getGuiScaledHeight()) * Morph.configClient.radialScale / 2D);
        float progress = MorphMath.sineifyProgress(Mth.clamp((radialTime + partialTick) / RADIAL_TIME, 0F, 1F));
        float drawRadius = radius * progress;
        float deadZone = drawRadius * 0.55F;
        drawRadialCircle(graphics, centerX, centerY, (int)drawRadius, (int)deadZone);
        graphics.drawCenteredString(mc.font, Component.translatable(radialMode == RadialMode.FAVOURITE ? "morph.key.favourite" : "morph.key.ability"), centerX, centerY - mc.font.lineHeight / 2, 0xFFFFFF);

        MorphVariant currentMorph = getCurrentMorph();
        int selectedIndex = isMouseOutsideRadialDeadZone(window) ? MouseHelper.getSelectedIndex(radialFavourites.size()) : -1;
        for(int i = 0; i < radialFavourites.size(); i++)
        {
            MorphVariant variant = radialFavourites.get(i);
            MorphState state = morphStates.computeIfAbsent(variant, v -> new MorphState(v, mc.player));
            LivingEntity living = state.getEntityInstance(mc.level, mc.player);
            double angle = Math.toRadians(90D + 360D * i / radialFavourites.size());
            int x = (int)(centerX - Math.cos(angle) * drawRadius * 0.775D);
            int y = (int)(centerY - Math.sin(angle) * drawRadius * 0.775D);
            boolean selected = i == selectedIndex;
            if(selected)
            {
                graphics.fill(x - 18, y - 18, x + 18, y + 18, 0x80606060);
            }

            float size = getEntityPreviewScale(living, Math.min(radius * 0.55F, 48F)) * progress;
            if(selected)
            {
                size *= 1.2F;
            }
            renderMorphEntity(graphics, living, x, y, size);

            Component name = getMorphName(variant, living);
            int color = variant.thisVariant.identifier.equals(currentMorph.thisVariant.identifier) ? ChatFormatting.GOLD.getColor() : selected ? ChatFormatting.YELLOW.getColor() : 0xFFFFFF;
            graphics.drawCenteredString(mc.font, name, x, y + (int)(radius * 0.19F), color);
        }
    }

    private void drawRadialCircle(net.minecraft.client.gui.GuiGraphics graphics, int centerX, int centerY, int radius, int deadZone)
    {
        if(radius <= 0)
        {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder builder = tessellator.getBuilder();
        builder.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f matrix = graphics.pose().last().pose();
        int slices = 100;
        for(int i = 0; i <= slices; i++)
        {
            double angle = Math.PI * 2D * i / slices;
            float cosine = (float)Math.cos(angle);
            float sine = (float)Math.sin(angle);
            builder.vertex(matrix, centerX + cosine * radius, centerY + sine * radius, 0F).color(0, 0, 0, 150).endVertex();
            builder.vertex(matrix, centerX + cosine * deadZone, centerY + sine * deadZone, 0F).color(0, 0, 0, 150).endVertex();
        }
        BufferUploader.drawWithShader(builder.end());
    }

    private float getEntityPreviewScale(LivingEntity living, float size)
    {
        EntityDimensions dimensions = living.getDimensions(Pose.STANDING);
        float entitySize = Math.max(dimensions.width, dimensions.height) / 1.95F;
        return 0.5F * (1F / Math.max(1F, entitySize)) * (size / 50F);
    }

    private void renderMorphEntity(net.minecraft.client.gui.GuiGraphics graphics, LivingEntity living, float x, float y, float scale)
    {
        if(scale <= 0F)
        {
            return;
        }
        int size = Mth.clamp((int)(35F * scale), 1, 60);
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, (int)x, (int)y, size, x - 25F, y - 25F, living);
    }

    private Component getMorphName(MorphVariant variant, LivingEntity living)
    {
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(variant.id);
        if(type == null)
        {
            return Component.translatable("morph.morph.type.unknown");
        }
        Component name = type.getDescription();
        if(living != null && !living.getName().equals(name))
        {
            return living.getName().copy().withStyle(ChatFormatting.ITALIC);
        }
        return name;
    }

    private MorphVariant getCurrentMorph()
    {
        MorphInfo info = MorphHandler.INSTANCE.getMorphInfo(mc.player);
        if(info.isMorphed())
        {
            return info.nextState.variant;
        }
        MorphVariant currentMorph = MorphVariant.createPlayerMorph(mc.player.getGameProfile().getId(), true);
        currentMorph.thisVariant.identifier = MorphVariant.IDENTIFIER_DEFAULT_PLAYER_STATE;
        return currentMorph;
    }

    private boolean isMouseOutsideRadialDeadZone(Window window)
    {
        double diameter = Math.min(window.getGuiScaledWidth(), window.getGuiScaledHeight()) * Morph.configClient.radialScale;
        double deadZoneBorder = diameter / 2D * 0.55F;

        return MouseHelper.getMouseDistanceFromCenter(window) > deadZoneBorder;
    }

    private boolean shouldRenderSelector()
    {
        return showSelector || showTime > 0;
    }

    public void clean()
    {
        morphStates.clear();
    }

    public void destroy()
    {
        //TODO required??
    }

    //helper func
    private PlayerMorphData getMorphData()
    {
        return Morph.eventHandlerClient.morphData;
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event)
    {
        if(event.phase == TickEvent.Phase.START)
        {
            if((showSelector || showRadial) && mc.screen instanceof PauseScreen)
            {
                mc.setScreen(null);

                if(showSelector)
                {
                    closeSelector();
                }
                else
                {
                    closeRadial();
                }
            }
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event)
    {
        if(event.phase == TickEvent.Phase.END && mc.player != null)
        {
            tick();
        }
    }

    @SubscribeEvent
    public void onIngameGuiPre(RenderGuiOverlayEvent.Pre event)
    {
        if(event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) && showRadial)
        {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onIngameGuiPost(RenderGuiOverlayEvent.Post event)
    {
        if(event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) //we render our selector here
        {
            if(shouldRenderSelector())
            {
                drawSelector(event.getGuiGraphics(), event.getPartialTick(), event.getWindow());
            }
            if(showRadial)
            {
                drawRadial(event.getGuiGraphics(), event.getPartialTick(), event.getWindow());
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(LevelEvent.Unload event)
    {
        if(event.getLevel().isClientSide())
        {
            clean();
        }
    }

    @SubscribeEvent
    public void onRawMouseInput(InputEvent.MouseButton.Pre event)
    {
        if(Morph.configClient.selectorAllowMouseControl && event.getAction() == GLFW.GLFW_PRESS)
        {
            if(showSelector)
            {
                event.setCanceled(true);

                if(event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT)
                {
                    confirmSelector();
                }
                else if(event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT)
                {
                    closeSelector();
                }
                else if(event.getButton() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE)
                {
                    toggleFavourite();
                }
            }
            else if(showRadial)
            {
                event.setCanceled(true);

                if(event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT)
                {
                    confirmRadial();
                }
                else if(event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT || event.getButton() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE)
                {
                    closeRadial();
                }
            }
        }
    }

    @SubscribeEvent
    public void onMouseScroll(InputEvent.MouseScrollingEvent event)
    {
        if(Morph.configClient.selectorAllowMouseControl && showSelector && event.getScrollDelta() != 0)
        {
            event.setCanceled(true);

            shiftIndexSelector(event.getScrollDelta() < 0, Screen.hasShiftDown());
        }
    }

    public enum RadialMode
    {
        FAVOURITE
    }
}
