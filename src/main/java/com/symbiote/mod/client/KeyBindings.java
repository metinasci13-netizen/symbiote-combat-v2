package com.symbiote.mod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.symbiote.mod.SymbioteMod;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = SymbioteMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class KeyBindings {
    public static final String CATEGORY = "key.categories.symbiotemod";

    public static final KeyMapping KEY_SURGE = new KeyMapping(
        "key.symbiotemod.surge",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_G,
        CATEGORY
    );

    public static final KeyMapping KEY_PUNCH_HEAVY = new KeyMapping(
        "key.symbiotemod.punch_heavy",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_R,
        CATEGORY
    );

    public static final KeyMapping KEY_STRIKE = new KeyMapping(
        "key.symbiotemod.strike",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_C,
        CATEGORY
    );

    public static final KeyMapping KEY_GRAB = new KeyMapping(
        "key.symbiotemod.grab",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_V,
        CATEGORY
    );

    public static final KeyMapping KEY_SLAM = new KeyMapping(
        "key.symbiotemod.slam",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_B,
        CATEGORY
    );

    public static final KeyMapping KEY_YANK = new KeyMapping(
        "key.symbiotemod.yank",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_Z,
        CATEGORY
    );

    public static final KeyMapping KEY_TEMPEST = new KeyMapping(
        "key.symbiotemod.tempest",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_X,
        CATEGORY
    );

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_SURGE);
        event.register(KEY_PUNCH_HEAVY);
        event.register(KEY_STRIKE);
        event.register(KEY_GRAB);
        event.register(KEY_SLAM);
        event.register(KEY_YANK);
        event.register(KEY_TEMPEST);
    }
}
