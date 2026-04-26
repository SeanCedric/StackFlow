// StackFlow
// Copyright (c) 2026 Blue Lobster / SeanCedric
// Licensed under the MIT License.
// Original source: https://github.com/SeanCedric/StackFlow

package net.sedric.stackflow.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.WeakHashMap;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.sedric.stackflow.StackFlowMod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = StackFlowMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ChestSearchController {
    private static final int CHEST_GUI_WIDTH = 176;
    private static final int SEARCH_BOX_WIDTH = 48;
    private static final int SEARCH_BOX_HEIGHT = 14;
    private static final int SEARCH_BOX_MARGIN = 6;
    private static final int BUTTON_HEIGHT = 14;
    private static final int MUSIC_BUTTON_WIDTH = 14;
    private static final int VOLUME_BUTTON_WIDTH = 18;
    private static final int MODE_BUTTON_WIDTH = 38;
    private static final int SORT_BUTTON_WIDTH = 28;
    private static final int BUTTON_SPACING = 4;
    private static final Map<Screen, ChestScreenState> SCREEN_STATES = new WeakHashMap<>();
    private static final ResourceLocation CHEST_LOOP_SOUND_ID = ResourceLocation.fromNamespaceAndPath(StackFlowMod.MOD_ID, "minecraft_club_loopable");
    private static final SoundEvent CHEST_LOOP_SOUND = SoundEvent.createVariableRangeEvent(CHEST_LOOP_SOUND_ID);
    private static final Path CLIENT_SETTINGS_FILE = FMLPaths.CONFIGDIR.get().resolve("stackflow").resolve("client-ui.properties");
    private static final float[] MUSIC_VOLUMES = {0.04F, 0.08F, 0.12F};
    private static boolean musicEnabled;
    private static int musicVolumeIndex;
    private static Screen activeSoundScreen;
    private static ContainerLoopSound activeContainerSound;

    static {
        loadClientSettings();
    }

    private ChestSearchController() {
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }
        if (!supportsSearch(containerScreen.getMenu())) {
            return;
        }

        ensureContainerLoop(event.getScreen(), containerScreen.getMenu());
        ChestScreenState state = createState(containerScreen);
        SCREEN_STATES.put(event.getScreen(), state);
        event.addListener(state.searchBox());
    }

    @SubscribeEvent
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }
        if (!supportsSearch(containerScreen.getMenu())) {
            return;
        }

        ChestScreenState state = SCREEN_STATES.get(event.getScreen());
        if (state == null) {
            return;
        }

        if (!state.searchBox().isFocused() && isSearchShortcut(event.getKeyCode(), event.getModifiers())) {
            state.searchBox().setFocused(true);
            event.setCanceled(true);
            return;
        }

        if (state.searchBox().isFocused()) {
            if (matchesKeyMapping(StackFlowKeyMappings.MOVE_SEARCH_MATCHES, event.getKeyCode(), event.getScanCode())) {
                quickMoveMatches(containerScreen.getMenu(), state.searchBox().getValue());
                event.setCanceled(true);
                return;
            }

            if (event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE) {
                state.searchBox().setFocused(false);
                event.setCanceled(true);
                return;
            }

            if (state.searchBox().keyPressed(event.getKeyCode(), event.getScanCode(), event.getModifiers())) {
                event.setCanceled(true);
                return;
            }

            if (Minecraft.getInstance().options.keyInventory.matches(event.getKeyCode(), event.getScanCode())) {
                event.setCanceled(true);
            }
            return;
        }

        if (matchesKeyMapping(StackFlowKeyMappings.SORT_CONTAINER, event.getKeyCode(), event.getScanCode())) {
            sortContainer(containerScreen.getMenu(), getContainerSlotCount(containerScreen.getMenu()), state.sortMode());
            event.setCanceled(true);
            return;
        }

        if (matchesKeyMapping(StackFlowKeyMappings.CYCLE_SORT_MODE, event.getKeyCode(), event.getScanCode())) {
            state.toggleSortMode();
            event.setCanceled(true);
            return;
        }

        if (matchesKeyMapping(StackFlowKeyMappings.MOVE_SEARCH_MATCHES, event.getKeyCode(), event.getScanCode())) {
            quickMoveMatches(containerScreen.getMenu(), state.searchBox().getValue());
            event.setCanceled(true);
            return;
        }

        if (matchesKeyMapping(StackFlowKeyMappings.MOVE_ALL_OF_SAME, event.getKeyCode(), event.getScanCode())) {
            if (Screen.hasShiftDown()) {
                moveInventoryMatchesIntoContainer(containerScreen.getMenu());
                event.setCanceled(true);
                return;
            }

            int hoveredSlotIndex = findSlotIndexAt(containerScreen, currentMouseX(), currentMouseY());
            if (hoveredSlotIndex >= 0) {
                ItemStack hoveredStack = containerScreen.getMenu().slots.get(hoveredSlotIndex).getItem();
                if (!hoveredStack.isEmpty()) {
                    moveAllOfSameItem(containerScreen.getMenu(), hoveredSlotIndex, hoveredStack);
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onCharacterTyped(ScreenEvent.CharacterTyped.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?>)) {
            return;
        }

        ChestScreenState state = SCREEN_STATES.get(event.getScreen());
        if (state == null || !state.searchBox().isFocused()) {
            return;
        }

        if (state.searchBox().charTyped(event.getCodePoint(), event.getModifiers())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMouseClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }
        if (!supportsSearch(containerScreen.getMenu())) {
            return;
        }

        ChestScreenState state = SCREEN_STATES.get(event.getScreen());
        if (state == null || event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return;
        }

        if (isInside(event.getMouseX(), event.getMouseY(), state.musicButtonX(), state.controlY(), MUSIC_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            state.pressMusicButton(1.0F);
            toggleMusic(event.getScreen(), containerScreen.getMenu());
            event.setCanceled(true);
            return;
        }

        if (isInside(event.getMouseX(), event.getMouseY(), state.volumeButtonX(), state.controlY(), VOLUME_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            state.pressVolumeButton(1.0F);
            cycleMusicVolume();
            event.setCanceled(true);
            return;
        }

        if (isInside(event.getMouseX(), event.getMouseY(), state.modeButtonX(), state.controlY(), MODE_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            state.pressModeButton(1.0F);
            state.toggleSortMode();
            event.setCanceled(true);
            return;
        }

        if (isInside(event.getMouseX(), event.getMouseY(), state.sortButtonX(), state.controlY(), SORT_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            state.pressSortButton(1.0F);
            sortContainer(containerScreen.getMenu(), getContainerSlotCount(containerScreen.getMenu()), state.sortMode());
            event.setCanceled(true);
            return;
        }

        if (isMoveAllModifierDown()) {
            int clickedSlotIndex = findSlotIndexAt(containerScreen, event.getMouseX(), event.getMouseY());
            if (clickedSlotIndex >= 0) {
                ItemStack clickedStack = containerScreen.getMenu().slots.get(clickedSlotIndex).getItem();
                if (!clickedStack.isEmpty()) {
                    moveAllOfSameItem(containerScreen.getMenu(), clickedSlotIndex, clickedStack);
                    event.setCanceled(true);
                    return;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }
        if (!supportsSearch(containerScreen.getMenu())) {
            return;
        }

        ChestScreenState state = SCREEN_STATES.get(event.getScreen());
        if (state == null) {
            return;
        }

        state.tickVisuals();
        renderMusicButton(event.getGuiGraphics(), Minecraft.getInstance().font, state, event.getMouseX(), event.getMouseY());
        renderVolumeButton(event.getGuiGraphics(), Minecraft.getInstance().font, state, event.getMouseX(), event.getMouseY());
        renderModeButton(event.getGuiGraphics(), Minecraft.getInstance().font, state, event.getMouseX(), event.getMouseY());
        renderSortButton(event.getGuiGraphics(), Minecraft.getInstance().font, state, event.getMouseX(), event.getMouseY());
        renderSearchFilter(
                event.getGuiGraphics(),
                containerScreen,
                containerScreen.getMenu(),
                getContainerSlotCount(containerScreen.getMenu()),
                state.searchBox().getValue()
        );
    }

    @SubscribeEvent
    public static void onScreenClose(ScreenEvent.Closing event) {
        stopContainerLoop(event.getScreen());
        SCREEN_STATES.remove(event.getScreen());
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (!(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }
        if (!supportsSearch(containerScreen.getMenu())) {
            return;
        }

        ItemClassificationDatabase.SortMetadata metadata = ItemClassificationDatabase.metadataFor(event.getItemStack());
        if (event.getItemStack().isEmpty()) {
            return;
        }

        event.getToolTip().add(Component.literal("StackFlow").withStyle(ChatFormatting.DARK_GRAY));
        event.getToolTip().add(Component.literal(
                "tab: " + metadata.tab() + " | family: " + metadata.family()
        ).withStyle(ChatFormatting.GRAY));
        event.getToolTip().add(Component.literal(
                "priority: " + metadata.sortPriority()
        ).withStyle(ChatFormatting.GRAY));
        event.getToolTip().add(Component.literal(
                "sortKey: " + metadata.sortKey()
        ).withStyle(ChatFormatting.DARK_GRAY));

        if (!metadata.tags().isEmpty()) {
            event.getToolTip().add(Component.literal(
                    "tags: " + String.join(", ", metadata.tags())
            ).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static ChestScreenState createState(AbstractContainerScreen<?> containerScreen) {
        int controlY = Math.max(2, containerScreen.getGuiTop() - SEARCH_BOX_HEIGHT - 2);
        int searchX = containerScreen.getGuiLeft() + SEARCH_BOX_MARGIN;
        EditBox searchBox = new EditBox(
                Minecraft.getInstance().font,
                searchX,
                controlY,
                SEARCH_BOX_WIDTH,
                SEARCH_BOX_HEIGHT,
                Component.literal("Search...")
        );
        searchBox.setHint(Component.literal("Search..."));
        searchBox.setMaxLength(50);
        searchBox.setCanLoseFocus(true);
        searchBox.setBordered(true);

        int sortButtonX = containerScreen.getGuiLeft() + CHEST_GUI_WIDTH - SORT_BUTTON_WIDTH - SEARCH_BOX_MARGIN;
        int modeButtonX = sortButtonX - BUTTON_SPACING - MODE_BUTTON_WIDTH;
        int volumeButtonX = modeButtonX - BUTTON_SPACING - VOLUME_BUTTON_WIDTH;
        int musicButtonX = volumeButtonX - BUTTON_SPACING - MUSIC_BUTTON_WIDTH;

        return new ChestScreenState(searchBox, controlY, musicButtonX, volumeButtonX, modeButtonX, sortButtonX, SortMode.DATABASE);
    }

    private static void ensureContainerLoop(Screen screen, AbstractContainerMenu menu) {
        if (!musicEnabled || !supportsSearch(menu)) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getSoundManager() == null) {
            return;
        }

        if (activeSoundScreen == screen && activeContainerSound != null && !activeContainerSound.isStopped()) {
            return;
        }

        stopContainerLoop(activeSoundScreen);
        activeSoundScreen = screen;
        activeContainerSound = new ContainerLoopSound();
        minecraft.getSoundManager().play(activeContainerSound);
    }

    private static void toggleMusic(Screen screen, AbstractContainerMenu menu) {
        musicEnabled = !musicEnabled;
        saveClientSettings();
        if (!musicEnabled) {
            stopContainerLoop(activeSoundScreen);
            return;
        }
        ensureContainerLoop(screen, menu);
    }

    private static void cycleMusicVolume() {
        musicVolumeIndex = (musicVolumeIndex + 1) % MUSIC_VOLUMES.length;
        saveClientSettings();
        if (activeContainerSound != null) {
            activeContainerSound.setVolumeLevel(currentMusicVolume());
        }
    }

    private static void stopContainerLoop(Screen screen) {
        if (screen == null || activeSoundScreen != screen || activeContainerSound == null) {
            return;
        }

        activeContainerSound.stopPlaying();
        activeContainerSound = null;
        activeSoundScreen = null;
    }

    private static void renderMusicButton(GuiGraphics guiGraphics, Font font, ChestScreenState state, double mouseX, double mouseY) {
        renderButton(
                guiGraphics,
                font,
                state.musicButtonX(),
                state.controlY(),
                MUSIC_BUTTON_WIDTH,
                BUTTON_HEIGHT,
                musicEnabled ? "M" : "X",
                state.musicButtonAnimation(),
                isInside(mouseX, mouseY, state.musicButtonX(), state.controlY(), MUSIC_BUTTON_WIDTH, BUTTON_HEIGHT)
        );
    }

    private static void renderVolumeButton(GuiGraphics guiGraphics, Font font, ChestScreenState state, double mouseX, double mouseY) {
        renderButton(
                guiGraphics,
                font,
                state.volumeButtonX(),
                state.controlY(),
                VOLUME_BUTTON_WIDTH,
                BUTTON_HEIGHT,
                "V" + (musicVolumeIndex + 1),
                state.volumeButtonAnimation(),
                isInside(mouseX, mouseY, state.volumeButtonX(), state.controlY(), VOLUME_BUTTON_WIDTH, BUTTON_HEIGHT)
        );
    }

    private static void renderModeButton(GuiGraphics guiGraphics, Font font, ChestScreenState state, double mouseX, double mouseY) {
        renderButton(
                guiGraphics,
                font,
                state.modeButtonX(),
                state.controlY(),
                MODE_BUTTON_WIDTH,
                BUTTON_HEIGHT,
                state.sortMode() == SortMode.DATABASE ? "GROUP" : "A/Z",
                state.modeButtonAnimation(),
                isInside(mouseX, mouseY, state.modeButtonX(), state.controlY(), MODE_BUTTON_WIDTH, BUTTON_HEIGHT)
        );
    }

    private static void renderSortButton(GuiGraphics guiGraphics, Font font, ChestScreenState state, double mouseX, double mouseY) {
        renderButton(
                guiGraphics,
                font,
                state.sortButtonX(),
                state.controlY(),
                SORT_BUTTON_WIDTH,
                BUTTON_HEIGHT,
                "Sort",
                state.sortButtonAnimation(),
                isInside(mouseX, mouseY, state.sortButtonX(), state.controlY(), SORT_BUTTON_WIDTH, BUTTON_HEIGHT)
        );
    }

    private static void renderButton(
            GuiGraphics guiGraphics,
            Font font,
            int x,
            int y,
            int width,
            int height,
            String label,
            float pressAnimation,
            boolean hovered
    ) {
        boolean pressed = pressAnimation > 0.02F;
        float hoverMix = hovered ? 1.0F : 0.0F;
        int borderColor = pressed ? 0xFF1A1A1A : blendColor(0xFF2D2D2D, 0xFF3A3A3A, hoverMix);
        int fillColor = pressed ? blendColor(0xFF505050, 0xFF434343, pressAnimation) : blendColor(0xFF5A5A5A, 0xFF6A6A6A, hoverMix);
        int textColor = blendColor(0xFFFFFFFF, 0xFFE0E0E0, pressAnimation);
        int inset = Math.round(1.0F - pressAnimation);
        int textOffset = Math.round(pressAnimation * 1.6F);

        guiGraphics.fill(x, y, x + width, y + height, borderColor);
        guiGraphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, fillColor);
        if (!pressed) {
            guiGraphics.fill(x + 1, y + 1, x + width - 1, y + 2, blendColor(0x30FFFFFF, 0x12FFFFFF, hoverMix));
        }

        int textX = x + (width - font.width(label)) / 2;
        int textY = y + (height - 8) / 2 + inset + textOffset;
        guiGraphics.drawString(font, label, textX + inset, textY, textColor, false);
    }

    private static void renderSearchFilter(
            GuiGraphics guiGraphics,
            AbstractContainerScreen<?> containerScreen,
            AbstractContainerMenu menu,
            int containerSlotCount,
            String rawQuery
    ) {
        String query = normalize(rawQuery);
        if (query.isEmpty()) {
            return;
        }

        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int left = containerScreen.getGuiLeft() + slot.x;
            int top = containerScreen.getGuiTop() + slot.y;
            boolean inContainer = i < containerSlotCount;
            boolean matches = matchesQuery(slot.getItem(), query);

            if (matches) {
                int outlineColor = inContainer ? 0xCCF2E7A0 : 0xAA8CC6FF;
                guiGraphics.fill(left - 1, top - 1, left + 17, top, outlineColor);
                guiGraphics.fill(left - 1, top + 16, left + 17, top + 17, outlineColor);
                guiGraphics.fill(left - 1, top, left, top + 16, outlineColor);
                guiGraphics.fill(left + 16, top, left + 17, top + 16, outlineColor);
                continue;
            }

            if (inContainer) {
                guiGraphics.fill(left, top, left + 16, top + 16, 0xAA111111);
            } else {
                guiGraphics.fill(left, top, left + 16, top + 16, 0x55111111);
            }
        }
    }

    private static void sortContainer(AbstractContainerMenu menu, int containerSlotCount, SortMode sortMode) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode == null || minecraft.player == null) {
            return;
        }

        if (sortMode == SortMode.DATABASE) {
            ItemClassificationDatabase.reload();
        }

        compactContainerStacks(menu, containerSlotCount, minecraft);

        List<SortEntry> currentEntries = new ArrayList<>(containerSlotCount);
        for (int i = 0; i < containerSlotCount; i++) {
            currentEntries.add(new SortEntry(i, i, menu.slots.get(i).getItem().copy()));
        }
        List<SortEntry> sortedEntries = new ArrayList<>(currentEntries);
        sortedEntries.sort(sortMode.entryComparator());

        for (int i = 0; i < containerSlotCount; i++) {
            SortEntry expected = sortedEntries.get(i);
            if (currentEntries.get(i) == expected) {
                continue;
            }

            int swapIndex = findMatchingEntry(currentEntries, expected, i + 1);
            if (swapIndex < 0) {
                return;
            }

            swapSlots(menu, i, swapIndex, minecraft);
            Collections.swap(currentEntries, i, swapIndex);
        }
    }

    private static void compactContainerStacks(AbstractContainerMenu menu, int containerSlotCount, Minecraft minecraft) {
        for (int targetIndex = 0; targetIndex < containerSlotCount; targetIndex++) {
            ItemStack targetStack = menu.slots.get(targetIndex).getItem();
            if (targetStack.isEmpty() || targetStack.getCount() >= targetStack.getMaxStackSize()) {
                continue;
            }

            for (int sourceIndex = targetIndex + 1; sourceIndex < containerSlotCount; sourceIndex++) {
                ItemStack sourceStack = menu.slots.get(sourceIndex).getItem();
                if (sourceStack.isEmpty() || !StackDataHelper.sameItemData(targetStack, sourceStack)) {
                    continue;
                }

                mergeSlots(menu, sourceIndex, targetIndex, minecraft);
                targetStack = menu.slots.get(targetIndex).getItem();
                if (targetStack.isEmpty() || targetStack.getCount() >= targetStack.getMaxStackSize()) {
                    break;
                }
            }
        }
    }

    private static void mergeSlots(AbstractContainerMenu menu, int sourceIndex, int targetIndex, Minecraft minecraft) {
        minecraft.gameMode.handleInventoryMouseClick(menu.containerId, sourceIndex, 0, ClickType.PICKUP, minecraft.player);
        minecraft.gameMode.handleInventoryMouseClick(menu.containerId, targetIndex, 0, ClickType.PICKUP, minecraft.player);
        minecraft.gameMode.handleInventoryMouseClick(menu.containerId, sourceIndex, 0, ClickType.PICKUP, minecraft.player);
    }

    private static void swapSlots(AbstractContainerMenu menu, int firstIndex, int secondIndex, Minecraft minecraft) {
        minecraft.gameMode.handleInventoryMouseClick(menu.containerId, secondIndex, 0, ClickType.PICKUP, minecraft.player);
        minecraft.gameMode.handleInventoryMouseClick(menu.containerId, firstIndex, 0, ClickType.PICKUP, minecraft.player);
        minecraft.gameMode.handleInventoryMouseClick(menu.containerId, secondIndex, 0, ClickType.PICKUP, minecraft.player);
    }

    private static int findMatchingEntry(List<SortEntry> entries, SortEntry expected, int startIndex) {
        for (int i = startIndex; i < entries.size(); i++) {
            if (entries.get(i) == expected) {
                return i;
            }
        }
        return -1;
    }

    private static boolean matchesQuery(ItemStack stack, String query) {
        if (stack.isEmpty()) {
            return false;
        }
        if (isCatchAllQuery(query)) {
            return true;
        }

        if (normalize(stack.getHoverName().getString()).contains(query)) {
            return true;
        }

        String itemId = normalize(StackDataHelper.itemId(stack));
        if (itemId.contains(query)) {
            return true;
        }

        ItemClassificationDatabase.SortMetadata metadata = ItemClassificationDatabase.metadataFor(stack);
        if (normalize(metadata.tab()).contains(query)
                || normalize(metadata.family()).contains(query)
                || normalize(metadata.sortKey()).contains(query)) {
            return true;
        }

        for (String tag : metadata.tags()) {
            if (normalize(tag).contains(query)) {
                return true;
            }
        }

        return false;
    }

    private static void quickMoveMatches(AbstractContainerMenu menu, String rawQuery) {
        String query = normalize(rawQuery);
        if (query.isEmpty() && !isCatchAllQuery(query)) {
            return;
        }

        int containerSlotCount = getContainerSlotCount(menu);
        List<Integer> sourceSlots = new ArrayList<>();
        for (int i = 0; i < containerSlotCount; i++) {
            Slot slot = menu.slots.get(i);
            if (!matchesQuery(slot.getItem(), query)) {
                continue;
            }

            sourceSlots.add(i);
        }

        quickMovePlanned(menu, sourceSlots);
    }

    private static void moveAllOfSameItem(AbstractContainerMenu menu, int sourceSlotIndex, ItemStack sourceStack) {
        if (sourceStack.isEmpty()) {
            return;
        }

        int sourceRangeStart = sourceRangeStart(menu, sourceSlotIndex);
        int sourceRangeEnd = sourceRangeEnd(menu, sourceSlotIndex);
        List<Integer> sourceSlots = new ArrayList<>();
        for (int i = sourceRangeStart; i < sourceRangeEnd; i++) {
            ItemStack slotStack = menu.slots.get(i).getItem();
            if (StackDataHelper.sameItemData(slotStack, sourceStack)) {
                sourceSlots.add(i);
            }
        }

        quickMovePlanned(menu, sourceSlots);
    }

    private static void moveInventoryMatchesIntoContainer(AbstractContainerMenu menu) {
        int inventoryStart = getPlayerMainInventoryStart(menu);
        int inventoryEnd = getPlayerMainInventoryEnd(menu);
        List<Integer> sourceSlots = new ArrayList<>();
        for (int i = inventoryStart; i < inventoryEnd; i++) {
            ItemStack slotStack = menu.slots.get(i).getItem();
            if (slotStack.isEmpty()) {
                continue;
            }

            if (containerHasMatchingStack(menu, slotStack)) {
                sourceSlots.add(i);
            }
        }

        quickMovePlanned(menu, sourceSlots);
    }

    private static void quickMovePlanned(AbstractContainerMenu menu, List<Integer> sourceSlots) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode == null || minecraft.player == null || sourceSlots.isEmpty()) {
            return;
        }

        int destinationStart = destinationRangeStart(menu, sourceSlots.get(0));
        int destinationEnd = destinationRangeEnd(menu, sourceSlots.get(0));
        List<Integer> orderedSlots = planQuickMoveOrder(menu, sourceSlots, destinationStart, destinationEnd);

        for (int slotIndex : orderedSlots) {
            ItemStack before = menu.slots.get(slotIndex).getItem().copy();
            if (before.isEmpty()) {
                continue;
            }

            minecraft.gameMode.handleInventoryMouseClick(
                    menu.containerId,
                    slotIndex,
                    0,
                    ClickType.QUICK_MOVE,
                    minecraft.player
            );

            ItemStack after = menu.slots.get(slotIndex).getItem();
            if (StackDataHelper.sameItemDataAndCount(before, after)) {
                continue;
            }
        }
    }

    private static List<Integer> planQuickMoveOrder(
            AbstractContainerMenu menu,
            List<Integer> sourceSlots,
            int destinationStart,
            int destinationEnd
    ) {
        List<ItemStack> simulatedDestination = snapshotStacks(menu, destinationStart, destinationEnd);
        List<Integer> remainingSlots = new ArrayList<>(sourceSlots);
        List<Integer> orderedSlots = new ArrayList<>(sourceSlots.size());

        while (!remainingSlots.isEmpty()) {
            int bestListIndex = 0;
            MovePlanScore bestScore = scoreQuickMove(menu.slots.get(remainingSlots.get(0)).getItem(), simulatedDestination);

            for (int i = 1; i < remainingSlots.size(); i++) {
                MovePlanScore candidateScore = scoreQuickMove(menu.slots.get(remainingSlots.get(i)).getItem(), simulatedDestination);
                if (candidateScore.compareTo(bestScore) < 0) {
                    bestScore = candidateScore;
                    bestListIndex = i;
                }
            }

            int chosenSlot = remainingSlots.remove(bestListIndex);
            ItemStack chosenStack = menu.slots.get(chosenSlot).getItem().copy();
            orderedSlots.add(chosenSlot);
            simulateQuickMoveIntoDestination(chosenStack, simulatedDestination);
        }

        return orderedSlots;
    }

    private static MovePlanScore scoreQuickMove(ItemStack sourceStack, List<ItemStack> simulatedDestination) {
        if (sourceStack.isEmpty()) {
            return new MovePlanScore(1, Integer.MAX_VALUE, Integer.MAX_VALUE, registryNameKey(sourceStack));
        }

        int mergeCapacity = 0;
        for (ItemStack destinationStack : simulatedDestination) {
            if (destinationStack.isEmpty()) {
                continue;
            }
            if (StackDataHelper.sameItemData(destinationStack, sourceStack)) {
                mergeCapacity += Math.max(0, destinationStack.getMaxStackSize() - destinationStack.getCount());
            }
        }

        int mergePriority = mergeCapacity > 0 ? 0 : 1;
        int spillAfterMerge = Math.max(0, sourceStack.getCount() - mergeCapacity);
        return new MovePlanScore(mergePriority, spillAfterMerge, sourceStack.getCount(), registryNameKey(sourceStack));
    }

    private static void simulateQuickMoveIntoDestination(ItemStack sourceStack, List<ItemStack> simulatedDestination) {
        if (sourceStack.isEmpty()) {
            return;
        }

        int remaining = sourceStack.getCount();
        for (ItemStack destinationStack : simulatedDestination) {
            if (!StackDataHelper.sameItemData(destinationStack, sourceStack)) {
                continue;
            }

            int space = Math.max(0, destinationStack.getMaxStackSize() - destinationStack.getCount());
            if (space <= 0) {
                continue;
            }

            int moved = Math.min(space, remaining);
            destinationStack.grow(moved);
            remaining -= moved;
            if (remaining == 0) {
                return;
            }
        }

        for (int i = 0; i < simulatedDestination.size() && remaining > 0; i++) {
            ItemStack destinationStack = simulatedDestination.get(i);
            if (!destinationStack.isEmpty()) {
                continue;
            }

            int moved = Math.min(sourceStack.getMaxStackSize(), remaining);
            ItemStack newStack = sourceStack.copy();
            newStack.setCount(moved);
            simulatedDestination.set(i, newStack);
            remaining -= moved;
        }
    }

    private static List<ItemStack> snapshotStacks(AbstractContainerMenu menu, int startInclusive, int endExclusive) {
        List<ItemStack> stacks = new ArrayList<>(Math.max(0, endExclusive - startInclusive));
        for (int i = startInclusive; i < endExclusive; i++) {
            stacks.add(menu.slots.get(i).getItem().copy());
        }
        return stacks;
    }

    private static int findSlotIndexAt(AbstractContainerScreen<?> containerScreen, double mouseX, double mouseY) {
        for (int i = 0; i < containerScreen.getMenu().slots.size(); i++) {
            Slot slot = containerScreen.getMenu().slots.get(i);
            int left = containerScreen.getGuiLeft() + slot.x;
            int top = containerScreen.getGuiTop() + slot.y;
            if (isInside(mouseX, mouseY, left, top, 16, 16)) {
                return i;
            }
        }
        return -1;
    }

    private static int sourceRangeStart(AbstractContainerMenu menu, int sourceSlotIndex) {
        return isContainerSlot(menu, sourceSlotIndex) ? 0 : getContainerSlotCount(menu);
    }

    private static int sourceRangeEnd(AbstractContainerMenu menu, int sourceSlotIndex) {
        return isContainerSlot(menu, sourceSlotIndex) ? getContainerSlotCount(menu) : menu.slots.size();
    }

    private static int destinationRangeStart(AbstractContainerMenu menu, int sourceSlotIndex) {
        return isContainerSlot(menu, sourceSlotIndex) ? getContainerSlotCount(menu) : 0;
    }

    private static int destinationRangeEnd(AbstractContainerMenu menu, int sourceSlotIndex) {
        return isContainerSlot(menu, sourceSlotIndex) ? menu.slots.size() : getContainerSlotCount(menu);
    }

    private static boolean isContainerSlot(AbstractContainerMenu menu, int slotIndex) {
        return slotIndex >= 0 && slotIndex < getContainerSlotCount(menu);
    }

    private static int getPlayerMainInventoryStart(AbstractContainerMenu menu) {
        return getContainerSlotCount(menu);
    }

    private static int getPlayerMainInventoryEnd(AbstractContainerMenu menu) {
        return Math.max(getPlayerMainInventoryStart(menu), menu.slots.size() - 9);
    }

    private static boolean containerHasMatchingStack(AbstractContainerMenu menu, ItemStack targetStack) {
        int containerSlotCount = getContainerSlotCount(menu);
        for (int i = 0; i < containerSlotCount; i++) {
            if (StackDataHelper.sameItemData(menu.slots.get(i).getItem(), targetStack)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCatchAllQuery(String query) {
        return "*".equals(query);
    }

    private static boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private static boolean isSearchShortcut(int keyCode, int modifiers) {
        boolean controlDown = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean superDown = (modifiers & GLFW.GLFW_MOD_SUPER) != 0;
        return keyCode == GLFW.GLFW_KEY_F && (controlDown || superDown || modifiers == 0);
    }

    private static boolean matchesKeyMapping(net.minecraft.client.KeyMapping keyMapping, int keyCode, int scanCode) {
        return keyMapping.matches(keyCode, scanCode);
    }

    private static double currentMouseX() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.mouseHandler.xpos() * minecraft.getWindow().getGuiScaledWidth() / minecraft.getWindow().getScreenWidth();
    }

    private static double currentMouseY() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.mouseHandler.ypos() * minecraft.getWindow().getGuiScaledHeight() / minecraft.getWindow().getScreenHeight();
    }

    private static boolean isMoveAllModifierDown() {
        if (Screen.hasControlDown()) {
            return true;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getWindow() == null) {
            return false;
        }

        long window = minecraft.getWindow().getWindow();
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SUPER) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SUPER) == GLFW.GLFW_PRESS;
    }

    private static boolean supportsSearch(AbstractContainerMenu menu) {
        return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu;
    }

    private static int getContainerSlotCount(AbstractContainerMenu menu) {
        if (menu instanceof ChestMenu chestMenu) {
            return chestMenu.getRowCount() * 9;
        }
        if (menu instanceof ShulkerBoxMenu) {
            return 27;
        }
        return 0;
    }

    private static boolean isEmptyStack(ItemStack stack) {
        return stack.isEmpty();
    }

    private static String itemNameKey(ItemStack stack) {
        return StackDataHelper.normalizedDisplayName(stack);
    }

    private static String registryNameKey(ItemStack stack) {
        if (stack.isEmpty()) {
            return "\uFFFF";
        }
        ResourceLocation key = StackDataHelper.itemKey(stack);
        return key == null ? "\uFFFF" : key.toString();
    }

    private static String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static final class ChestScreenState {
        private final EditBox searchBox;
        private final int controlY;
        private final int musicButtonX;
        private final int volumeButtonX;
        private final int modeButtonX;
        private final int sortButtonX;
        private SortMode sortMode;
        private float musicButtonAnimation;
        private float volumeButtonAnimation;
        private float modeButtonAnimation;
        private float sortButtonAnimation;

        private ChestScreenState(
                EditBox searchBox,
                int controlY,
                int musicButtonX,
                int volumeButtonX,
                int modeButtonX,
                int sortButtonX,
                SortMode sortMode
        ) {
            this.searchBox = searchBox;
            this.controlY = controlY;
            this.musicButtonX = musicButtonX;
            this.volumeButtonX = volumeButtonX;
            this.modeButtonX = modeButtonX;
            this.sortButtonX = sortButtonX;
            this.sortMode = sortMode;
        }

        private EditBox searchBox() {
            return searchBox;
        }

        private int controlY() {
            return controlY;
        }

        private int musicButtonX() {
            return musicButtonX;
        }

        private int volumeButtonX() {
            return volumeButtonX;
        }

        private int modeButtonX() {
            return modeButtonX;
        }

        private int sortButtonX() {
            return sortButtonX;
        }

        private SortMode sortMode() {
            return sortMode;
        }

        private void toggleSortMode() {
            sortMode = sortMode == SortMode.DATABASE ? SortMode.ALPHABETICAL : SortMode.DATABASE;
        }

        private void pressMusicButton(float strength) {
            musicButtonAnimation = Math.max(musicButtonAnimation, strength);
        }

        private void pressVolumeButton(float strength) {
            volumeButtonAnimation = Math.max(volumeButtonAnimation, strength);
        }

        private void pressModeButton(float strength) {
            modeButtonAnimation = Math.max(modeButtonAnimation, strength);
        }

        private void pressSortButton(float strength) {
            sortButtonAnimation = Math.max(sortButtonAnimation, strength);
        }

        private float musicButtonAnimation() {
            return musicButtonAnimation;
        }

        private float volumeButtonAnimation() {
            return volumeButtonAnimation;
        }

        private float modeButtonAnimation() {
            return modeButtonAnimation;
        }

        private float sortButtonAnimation() {
            return sortButtonAnimation;
        }

        private void tickVisuals() {
            musicButtonAnimation = decayAnimation(musicButtonAnimation);
            volumeButtonAnimation = decayAnimation(volumeButtonAnimation);
            modeButtonAnimation = decayAnimation(modeButtonAnimation);
            sortButtonAnimation = decayAnimation(sortButtonAnimation);
        }
    }

    private record SortEntry(int slotIndex, int originalOrder, ItemStack stack) {
    }

    private record MovePlanScore(int mergePriority, int spillAfterMerge, int stackCount, String tieBreaker) implements Comparable<MovePlanScore> {
        @Override
        public int compareTo(MovePlanScore other) {
            int byMergePriority = Integer.compare(mergePriority, other.mergePriority);
            if (byMergePriority != 0) {
                return byMergePriority;
            }

            int bySpill = Integer.compare(spillAfterMerge, other.spillAfterMerge);
            if (bySpill != 0) {
                return bySpill;
            }

            int byCount = Integer.compare(stackCount, other.stackCount);
            if (byCount != 0) {
                return byCount;
            }

            return tieBreaker.compareTo(other.tieBreaker);
        }
    }

    private enum SortMode {
        DATABASE(Comparator
                .comparing(ChestSearchController::isEmptyStack)
                .thenComparingInt(stack -> tabSortRank(ItemClassificationDatabase.metadataFor(stack).tab()))
                .thenComparing(stack -> ItemClassificationDatabase.metadataFor(stack).tab())
                .thenComparing(stack -> ItemClassificationDatabase.metadataFor(stack).family())
                .thenComparingInt(stack -> ItemClassificationDatabase.metadataFor(stack).sortPriority())
                .thenComparing(PotionSortHelper::sortKey)
                .thenComparing(stack -> ItemClassificationDatabase.metadataFor(stack).name())
                .thenComparing(stack -> ItemClassificationDatabase.metadataFor(stack).sortKey())
                .thenComparing(Comparator.comparingInt(StackDataHelper::enchantmentSortWeight).reversed())),
        ALPHABETICAL(Comparator
                .comparing(ChestSearchController::isEmptyStack)
                .thenComparing(ChestSearchController::itemNameKey)
                .thenComparing(ChestSearchController::registryNameKey)
                .thenComparing(Comparator.comparingInt(StackDataHelper::enchantmentSortWeight).reversed()));

        private final Comparator<ItemStack> comparator;

        SortMode(Comparator<ItemStack> comparator) {
            this.comparator = comparator;
        }

        private Comparator<SortEntry> entryComparator() {
            return Comparator
                    .comparing(SortEntry::stack, comparator)
                    .thenComparingInt(SortEntry::originalOrder);
        }
    }

    private static int tabSortRank(String tab) {
        return switch (tab) {
            case "building" -> 10;
            case "wood" -> 20;
            case "decoration" -> 30;
            case "materials" -> 40;
            case "natural" -> 50;
            case "food" -> 60;
            case "farming" -> 70;
            case "redstone" -> 80;
            case "utility" -> 90;
            case "tools" -> 100;
            case "combat" -> 110;
            case "armor" -> 120;
            case "transport" -> 130;
            case "brewing" -> 140;
            case "technical" -> 150;
            case "mob_drops" -> 160;
            case "mobs" -> 170;
            default -> 999;
        };
    }

    private static float decayAnimation(float value) {
        if (value <= 0.02F) {
            return 0.0F;
        }
        return value * 0.82F;
    }

    private static float currentMusicVolume() {
        return MUSIC_VOLUMES[Math.max(0, Math.min(MUSIC_VOLUMES.length - 1, musicVolumeIndex))];
    }

    private static void loadClientSettings() {
        musicEnabled = true;
        musicVolumeIndex = 0;

        if (!Files.exists(CLIENT_SETTINGS_FILE)) {
            return;
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(CLIENT_SETTINGS_FILE)) {
            properties.load(input);
            musicEnabled = Boolean.parseBoolean(properties.getProperty("musicEnabled", "true"));
            musicVolumeIndex = Integer.parseInt(properties.getProperty("musicVolumeIndex", "0"));
            musicVolumeIndex = Math.max(0, Math.min(MUSIC_VOLUMES.length - 1, musicVolumeIndex));
        } catch (IOException | NumberFormatException ignored) {
            musicEnabled = true;
            musicVolumeIndex = 0;
        }
    }

    private static void saveClientSettings() {
        Properties properties = new Properties();
        properties.setProperty("musicEnabled", Boolean.toString(musicEnabled));
        properties.setProperty("musicVolumeIndex", Integer.toString(musicVolumeIndex));

        try {
            Files.createDirectories(CLIENT_SETTINGS_FILE.getParent());
            try (OutputStream output = Files.newOutputStream(CLIENT_SETTINGS_FILE)) {
                properties.store(output, "StackFlow client UI settings");
            }
        } catch (IOException ignored) {
        }
    }

    private static int blendColor(int start, int end, float t) {
        float mix = Math.max(0.0F, Math.min(1.0F, t));
        int a = blendChannel((start >>> 24) & 0xFF, (end >>> 24) & 0xFF, mix);
        int r = blendChannel((start >>> 16) & 0xFF, (end >>> 16) & 0xFF, mix);
        int g = blendChannel((start >>> 8) & 0xFF, (end >>> 8) & 0xFF, mix);
        int b = blendChannel(start & 0xFF, end & 0xFF, mix);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int blendChannel(int start, int end, float t) {
        return Math.round(start + (end - start) * t);
    }

    private static final class ContainerLoopSound extends AbstractTickableSoundInstance {
        private boolean stopped;

        private ContainerLoopSound() {
            super(CHEST_LOOP_SOUND, SoundSource.MASTER, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.volume = currentMusicVolume();
            this.pitch = 1.0F;
            this.x = 0;
            this.y = 0;
            this.z = 0;
        }

        @Override
        public void tick() {
            if (stopped) {
                stop();
            }
        }

        private void stopPlaying() {
            this.stopped = true;
        }

        private void setVolumeLevel(float volume) {
            this.volume = volume;
        }

        @Override
        public boolean isStopped() {
            return stopped;
        }
    }
}
