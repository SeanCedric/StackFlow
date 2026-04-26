// StackFlow
// Copyright (c) 2026 Blue Lobster / SeanCedric
// Licensed under the MIT License.
// Original source: https://github.com/SeanCedric/StackFlow

package net.sedric.stackflow.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class StackFlowKeyMappings {
    private static final String CATEGORY = "key.categories.stackflow.chest";

    public static final KeyMapping SORT_CONTAINER = new KeyMapping(
            "key.stackflow.sort_container",
            KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_S,
            CATEGORY
    );

    public static final KeyMapping CYCLE_SORT_MODE = new KeyMapping(
            "key.stackflow.cycle_sort_mode",
            KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_C,
            CATEGORY
    );

    public static final KeyMapping MOVE_SEARCH_MATCHES = new KeyMapping(
            "key.stackflow.move_search_matches",
            KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_ENTER,
            CATEGORY
    );

    public static final KeyMapping MOVE_ALL_OF_SAME = new KeyMapping(
            "key.stackflow.move_all_of_same",
            KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_M,
            CATEGORY
    );

    private StackFlowKeyMappings() {
    }

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(SORT_CONTAINER);
        event.register(CYCLE_SORT_MODE);
        event.register(MOVE_SEARCH_MATCHES);
        event.register(MOVE_ALL_OF_SAME);
    }
}
