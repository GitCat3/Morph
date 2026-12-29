package me.ichun.mods.morph.client.core;

import me.ichun.mods.ichunutil.common.iChunUtil;
import me.ichun.mods.ichunutil.client.key.KeyListener;
import me.ichun.mods.morph.common.Morph;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

@OnlyIn(Dist.CLIENT)
public final class KeyBinds
{
    public static KeyListener keySelectorUp;
    public static KeyListener keySelectorDown;
    public static KeyListener keySelectorLeft;
    public static KeyListener keySelectorRight;
    public static KeyListener keyFavourite;

    public static void init(RegisterKeyMappingsEvent event)
    {
        keySelectorUp = register(event, new KeyMapping("morph.key.selectorUp", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_LEFT_BRACKET), "key.categories.morph"), true, null);
        keySelectorDown = register(event, new KeyMapping("morph.key.selectorDown", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_RIGHT_BRACKET), "key.categories.morph"), true, null);
        keySelectorLeft = register(event, new KeyMapping("morph.key.selectorLeft", KeyConflictContext.IN_GAME, KeyModifier.SHIFT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_BRACKET, "key.categories.morph"), true, null);
        keySelectorRight = register(event, new KeyMapping("morph.key.selectorRight", KeyConflictContext.IN_GAME, KeyModifier.SHIFT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, "key.categories.morph"), true, null);
        keyFavourite = register(event, new KeyMapping("morph.key.favourite", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT), "key.categories.morph"), false, keyBind -> Morph.eventHandlerClient.handleInput(keyBind, true));

        iChunUtil.eC().registerClientTickEndListener(mc -> {
            keySelectorUp.tick(mc);
            keySelectorDown.tick(mc);
            keySelectorLeft.tick(mc);
            keySelectorRight.tick(mc);
            keyFavourite.tick(mc);
        });
    }

    private static KeyListener register(RegisterKeyMappingsEvent event, KeyMapping mapping, boolean holdable, java.util.function.Consumer<KeyListener> release)
    {
        event.register(mapping);
        KeyListener listener = new KeyListener(mapping, keyBind -> Morph.eventHandlerClient.handleInput(keyBind, false), release);
        if(holdable)
        {
            listener.setHoldable();
        }
        return listener;
    }

}
