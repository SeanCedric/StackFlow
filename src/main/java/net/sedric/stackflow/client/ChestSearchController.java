// StackFlow
// Copyright (c) 2026 Blue Lobster / SeanCedric
// Licensed under the MIT License.
// Original source: https://github.com/SeanCedric/StackFlow

package net.sedric.stackflow.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.sedric.stackflow.StackFlowMod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = StackFlowMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ChestSearchController {
    private static final int CHEST_GUI_WIDTH = 176;
    private static final int SEARCH_BOX_WIDTH = 48;
    private static final int SEARCH_BOX_HEIGHT = 14;
    private static final int SEARCH_BOX_MARGIN = 6;
    private static final int BUTTON_HEIGHT = 14;
    private static final int MODE_BUTTON_WIDTH = 38;
    private static final int DUMP_BUTTON_WIDTH = 36;
    private static final int SORT_BUTTON_WIDTH = 28;
    private static final int BUTTON_SPACING = 4;
    private static final int TOOLTIP_DELAY_TICKS = 48;
    private static final Map<Screen, ChestScreenState> SCREEN_STATES = new WeakHashMap<>();
    private static final Set<Integer> LOCKED_PLAYER_SLOTS = new HashSet<>();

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
                state.searchBox().setValue("");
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
            sortContainer(containerScreen.getMenu(), getContainerSlotCount(containerScreen.getMenu()), state.sortMode(), state.lockedChestSlots());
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
            moveInventoryMatchesIntoContainer(containerScreen.getMenu(), state.sortMode(), Screen.hasShiftDown(), state.lockedChestSlots());
            event.setCanceled(true);
            return;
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
        if (state == null) {
            return;
        }

        if (isInventoryLockToggleClick(event.getButton())) {
            int clickedSlotIndex = findSlotIndexAt(containerScreen, event.getMouseX(), event.getMouseY());
            if (isContainerSlot(containerScreen.getMenu(), clickedSlotIndex)) {
                state.toggleChestSlotLock(clickedSlotIndex);
                event.setCanceled(true);
                return;
            }

            if (isPlayerInventorySlot(containerScreen.getMenu(), clickedSlotIndex)) {
                toggleInventorySlotLock(containerScreen.getMenu(), clickedSlotIndex);
                event.setCanceled(true);
                return;
            }
        }

        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return;
        }

        if (isInside(event.getMouseX(), event.getMouseY(), state.modeButtonX(), state.controlY(), MODE_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            state.pressModeButton(1.0F);
            state.toggleSortMode();
            event.setCanceled(true);
            return;
        }

        if (isInside(event.getMouseX(), event.getMouseY(), state.dumpButtonX(), state.controlY(), DUMP_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            state.pressDumpButton(1.0F);
            moveInventoryMatchesIntoContainer(containerScreen.getMenu(), state.sortMode(), Screen.hasShiftDown(), state.lockedChestSlots());
            event.setCanceled(true);
            return;
        }

        if (isInside(event.getMouseX(), event.getMouseY(), state.sortButtonX(), state.controlY(), SORT_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            state.pressSortButton(1.0F);
            sortContainer(containerScreen.getMenu(), getContainerSlotCount(containerScreen.getMenu()), state.sortMode(), state.lockedChestSlots());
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
        ButtonHoverTarget hoveredButton = hoveredButton(state, event.getMouseX(), event.getMouseY());
        state.updateHoveredButton(hoveredButton);
        boolean includeHotbarInDump = hoveredButton == ButtonHoverTarget.DUMP && Screen.hasShiftDown();
        boolean showDumpPreview = state.shouldShowTooltip(ButtonHoverTarget.DUMP, TOOLTIP_DELAY_TICKS);
        renderDumpPreview(
                event.getGuiGraphics(),
                containerScreen,
                containerScreen.getMenu(),
                showDumpPreview,
                includeHotbarInDump
        );
        renderModeButton(event.getGuiGraphics(), Minecraft.getInstance().font, state, event.getMouseX(), event.getMouseY());
        renderDumpButton(event.getGuiGraphics(), Minecraft.getInstance().font, state, event.getMouseX(), event.getMouseY());
        renderSortButton(event.getGuiGraphics(), Minecraft.getInstance().font, state, event.getMouseX(), event.getMouseY());
        renderSearchFilter(
                event.getGuiGraphics(),
                containerScreen,
                containerScreen.getMenu(),
                getContainerSlotCount(containerScreen.getMenu()),
                state.searchBox().getValue()
        );
        renderSearchPlaceholder(event.getGuiGraphics(), Minecraft.getInstance().font, state.searchBox());
        renderLockedSlots(event.getGuiGraphics(), containerScreen, containerScreen.getMenu());
        renderButtonTooltip(event.getGuiGraphics(), Minecraft.getInstance().font, state, hoveredButton, event.getMouseX(), event.getMouseY(), includeHotbarInDump);
    }

    @SubscribeEvent
    public static void onScreenClose(ScreenEvent.Closing event) {
        SCREEN_STATES.remove(event.getScreen());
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
        searchBox.setHint(Component.empty());
        searchBox.setMaxLength(50);
        searchBox.setCanLoseFocus(true);
        searchBox.setBordered(true);

        int sortButtonX = containerScreen.getGuiLeft() + CHEST_GUI_WIDTH - SORT_BUTTON_WIDTH - SEARCH_BOX_MARGIN;
        int dumpButtonX = sortButtonX - BUTTON_SPACING - DUMP_BUTTON_WIDTH;
        int modeButtonX = dumpButtonX - BUTTON_SPACING - MODE_BUTTON_WIDTH;

        return new ChestScreenState(searchBox, controlY, modeButtonX, dumpButtonX, sortButtonX, SortMode.DATABASE);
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

    private static void renderDumpButton(GuiGraphics guiGraphics, Font font, ChestScreenState state, double mouseX, double mouseY) {
        renderButton(
                guiGraphics,
                font,
                state.dumpButtonX(),
                state.controlY(),
                DUMP_BUTTON_WIDTH,
                BUTTON_HEIGHT,
                "Dump",
                state.dumpButtonAnimation(),
                isInside(mouseX, mouseY, state.dumpButtonX(), state.controlY(), DUMP_BUTTON_WIDTH, BUTTON_HEIGHT)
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
            if (!inContainer) {
                continue;
            }
            boolean matches = matchesQuery(slot.getItem(), query);

            if (matches) {
                int outlineColor = 0xCCF2E7A0;
                guiGraphics.fill(left - 1, top - 1, left + 17, top, outlineColor);
                guiGraphics.fill(left - 1, top + 16, left + 17, top + 17, outlineColor);
                guiGraphics.fill(left - 1, top, left, top + 16, outlineColor);
                guiGraphics.fill(left + 16, top, left + 17, top + 16, outlineColor);
                continue;
            }

            guiGraphics.fill(left, top, left + 16, top + 16, 0xAA111111);
        }
    }

    private static void renderDumpPreview(
            GuiGraphics guiGraphics,
            AbstractContainerScreen<?> containerScreen,
            AbstractContainerMenu menu,
            boolean dumpButtonHovered,
            boolean includeHotbar
    ) {
        if (!dumpButtonHovered) {
            return;
        }

        int inventoryStart = getPlayerMainInventoryStart(menu);
        int mainInventoryEnd = getPlayerMainInventoryEnd(menu);
        int inventoryEnd = menu.slots.size();
        boolean containerEmpty = isContainerCompletelyEmpty(menu);
        for (int i = inventoryStart; i < inventoryEnd; i++) {
            Slot slot = menu.slots.get(i);
            int left = containerScreen.getGuiLeft() + slot.x;
            int top = containerScreen.getGuiTop() + slot.y;
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) {
                continue;
            }
            boolean slotIncluded = includeHotbar || i < mainInventoryEnd;
            boolean moves = slotIncluded
                    && !isLockedPlayerSlot(menu, i)
                    && (containerEmpty || containerHasMatchingStack(menu, stack));

            if (moves) {
                int outlineColor = 0xCC8CE6A5;
                guiGraphics.fill(left - 1, top - 1, left + 17, top, outlineColor);
                guiGraphics.fill(left - 1, top + 16, left + 17, top + 17, outlineColor);
                guiGraphics.fill(left - 1, top, left, top + 16, outlineColor);
                guiGraphics.fill(left + 16, top, left + 17, top + 16, outlineColor);
            } else {
                guiGraphics.fill(left, top, left + 16, top + 16, 0x66111111);
            }
        }
    }

    private static void renderLockedSlots(
            GuiGraphics guiGraphics,
            AbstractContainerScreen<?> containerScreen,
            AbstractContainerMenu menu
    ) {
        ChestScreenState state = SCREEN_STATES.get(containerScreen);
        for (int i = 0; i < menu.slots.size(); i++) {
            boolean locked = isPlayerInventorySlot(menu, i)
                    ? isLockedPlayerSlot(menu, i)
                    : state != null && state.isLockedChestSlot(i);
            if (!locked) {
                continue;
            }

            Slot slot = menu.slots.get(i);
            int left = containerScreen.getGuiLeft() + slot.x;
            int top = containerScreen.getGuiTop() + slot.y;
            renderLockBadge(guiGraphics, left, top);
        }
    }

    private static void renderLockBadge(GuiGraphics guiGraphics, int slotLeft, int slotTop) {
        int accent = 0xE6D94A4A;
        guiGraphics.fill(slotLeft - 1, slotTop - 1, slotLeft + 17, slotTop, accent);
        guiGraphics.fill(slotLeft - 1, slotTop + 16, slotLeft + 17, slotTop + 17, accent);
        guiGraphics.fill(slotLeft - 1, slotTop, slotLeft, slotTop + 16, accent);
        guiGraphics.fill(slotLeft + 16, slotTop, slotLeft + 17, slotTop + 16, accent);
    }

    private static void renderSearchPlaceholder(GuiGraphics guiGraphics, Font font, EditBox searchBox) {
        if (searchBox.isFocused() || !searchBox.getValue().isEmpty()) {
            return;
        }

        float scale = 0.85F;
        float inverseScale = 1.0F / scale;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(scale, scale, 1.0F);
        guiGraphics.drawString(
                font,
                "Search...",
                Math.round((searchBox.getX() + 4) * inverseScale),
                Math.round((searchBox.getY() + 4) * inverseScale),
                0x7FA0A0A0,
                false
        );
        guiGraphics.pose().popPose();
    }

    private static void renderButtonTooltip(
            GuiGraphics guiGraphics,
            Font font,
            ChestScreenState state,
            ButtonHoverTarget hoveredButton,
            double mouseX,
            double mouseY,
            boolean includeHotbarInDump
    ) {
        if (!state.shouldShowTooltip(hoveredButton, TOOLTIP_DELAY_TICKS)) {
            return;
        }

        Component tooltip = null;
        if (hoveredButton == ButtonHoverTarget.SORT) {
            tooltip = Component.literal("Sort chest contents");
        } else if (hoveredButton == ButtonHoverTarget.DUMP) {
            tooltip = Component.literal(includeHotbarInDump
                    ? "Move same items into the chest (including hotbar)"
                    : "Move same items into the chest");
        } else if (hoveredButton == ButtonHoverTarget.MODE) {
            tooltip = Component.literal("Switch between grouped and alphabetical sorting");
        }

        if (tooltip != null) {
            guiGraphics.renderTooltip(font, tooltip, (int) mouseX, (int) mouseY);
        }
    }

    private static void sortContainer(AbstractContainerMenu menu, int containerSlotCount, SortMode sortMode, Set<Integer> lockedChestSlots) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode == null || minecraft.player == null) {
            return;
        }

        if (sortMode == SortMode.DATABASE) {
            ItemClassificationDatabase.reload();
        }

        compactContainerStacks(menu, containerSlotCount, minecraft, lockedChestSlots);

        List<Integer> unlockedSlots = new ArrayList<>(containerSlotCount);
        for (int i = 0; i < containerSlotCount; i++) {
            if (!lockedChestSlots.contains(i)) {
                unlockedSlots.add(i);
            }
        }

        if (unlockedSlots.size() < 2) {
            return;
        }

        List<SortEntry> currentEntries = new ArrayList<>(unlockedSlots.size());
        for (int i = 0; i < unlockedSlots.size(); i++) {
            int slotIndex = unlockedSlots.get(i);
            currentEntries.add(new SortEntry(slotIndex, i, menu.slots.get(slotIndex).getItem().copy()));
        }

        List<SortEntry> sortedEntries = new ArrayList<>(currentEntries);
        sortedEntries.sort(sortMode.entryComparator());

        for (int i = 0; i < unlockedSlots.size(); i++) {
            SortEntry expected = sortedEntries.get(i);
            if (currentEntries.get(i) == expected) {
                continue;
            }

            int swapIndex = findMatchingEntry(currentEntries, expected, i + 1);
            if (swapIndex < 0) {
                return;
            }

            swapSlots(menu, unlockedSlots.get(i), unlockedSlots.get(swapIndex), minecraft);
            Collections.swap(currentEntries, i, swapIndex);
        }
    }

    private static void compactContainerStacks(AbstractContainerMenu menu, int containerSlotCount, Minecraft minecraft, Set<Integer> lockedChestSlots) {
        for (int targetIndex = 0; targetIndex < containerSlotCount; targetIndex++) {
            if (lockedChestSlots.contains(targetIndex)) {
                continue;
            }

            ItemStack targetStack = menu.slots.get(targetIndex).getItem();
            if (targetStack.isEmpty() || targetStack.getCount() >= targetStack.getMaxStackSize()) {
                continue;
            }

            for (int sourceIndex = targetIndex + 1; sourceIndex < containerSlotCount; sourceIndex++) {
                if (lockedChestSlots.contains(sourceIndex)) {
                    continue;
                }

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

    private static void moveInventoryMatchesIntoContainer(AbstractContainerMenu menu, SortMode sortMode, boolean includeHotbar, Set<Integer> lockedChestSlots) {
        int inventoryStart = getPlayerMainInventoryStart(menu);
        int inventoryEnd = getPlayerInventoryEnd(menu, includeHotbar);
        boolean containerEmpty = isContainerCompletelyEmpty(menu);
        List<Integer> sourceSlots = new ArrayList<>();
        for (int i = inventoryStart; i < inventoryEnd; i++) {
            ItemStack slotStack = menu.slots.get(i).getItem();
            if (slotStack.isEmpty() || isLockedPlayerSlot(menu, i)) {
                continue;
            }

            if (containerEmpty || containerHasMatchingStack(menu, slotStack)) {
                sourceSlots.add(i);
            }
        }

        if (quickMovePlanned(menu, sourceSlots)) {
            sortContainer(menu, getContainerSlotCount(menu), sortMode, lockedChestSlots);
        }
    }

    private static boolean quickMovePlanned(AbstractContainerMenu menu, List<Integer> sourceSlots) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode == null || minecraft.player == null || sourceSlots.isEmpty()) {
            return false;
        }

        int destinationStart = destinationRangeStart(menu, sourceSlots.get(0));
        int destinationEnd = destinationRangeEnd(menu, sourceSlots.get(0));
        List<Integer> orderedSlots = planQuickMoveOrder(menu, sourceSlots, destinationStart, destinationEnd);
        boolean movedAny = false;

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

            movedAny = true;
        }

        return movedAny;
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

    private static int getPlayerInventoryEnd(AbstractContainerMenu menu, boolean includeHotbar) {
        return includeHotbar ? menu.slots.size() : getPlayerMainInventoryEnd(menu);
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

    private static boolean isContainerCompletelyEmpty(AbstractContainerMenu menu) {
        int containerSlotCount = getContainerSlotCount(menu);
        for (int i = 0; i < containerSlotCount; i++) {
            if (!menu.slots.get(i).getItem().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static boolean isCatchAllQuery(String query) {
        return "*".equals(query);
    }

    private static boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private static boolean isInventoryLockToggleClick(int button) {
        return button == GLFW.GLFW_MOUSE_BUTTON_LEFT && isAltDown();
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

    private static boolean isAltDown() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getWindow() == null) {
            return false;
        }

        long window = minecraft.getWindow().getWindow();
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_ALT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_ALT) == GLFW.GLFW_PRESS;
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

    private static boolean isPlayerInventorySlot(AbstractContainerMenu menu, int slotIndex) {
        return slotIndex >= getContainerSlotCount(menu) && slotIndex < menu.slots.size();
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

    private static void toggleInventorySlotLock(AbstractContainerMenu menu, int slotIndex) {
        int playerSlot = playerSlotIndex(menu, slotIndex);
        if (playerSlot < 0) {
            return;
        }

        if (!LOCKED_PLAYER_SLOTS.add(playerSlot)) {
            LOCKED_PLAYER_SLOTS.remove(playerSlot);
        }
    }

    private static boolean isLockedPlayerSlot(AbstractContainerMenu menu, int slotIndex) {
        int playerSlot = playerSlotIndex(menu, slotIndex);
        return playerSlot >= 0 && LOCKED_PLAYER_SLOTS.contains(playerSlot);
    }

    private static int playerSlotIndex(AbstractContainerMenu menu, int slotIndex) {
        if (!isPlayerInventorySlot(menu, slotIndex)) {
            return -1;
        }
        return slotIndex - getContainerSlotCount(menu);
    }

    private static ButtonHoverTarget hoveredButton(ChestScreenState state, double mouseX, double mouseY) {
        if (isInside(mouseX, mouseY, state.sortButtonX(), state.controlY(), SORT_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            return ButtonHoverTarget.SORT;
        }
        if (isInside(mouseX, mouseY, state.dumpButtonX(), state.controlY(), DUMP_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            return ButtonHoverTarget.DUMP;
        }
        if (isInside(mouseX, mouseY, state.modeButtonX(), state.controlY(), MODE_BUTTON_WIDTH, BUTTON_HEIGHT)) {
            return ButtonHoverTarget.MODE;
        }
        return ButtonHoverTarget.NONE;
    }

    private static final class ChestScreenState {
        private final EditBox searchBox;
        private final int controlY;
        private final int modeButtonX;
        private final int dumpButtonX;
        private final int sortButtonX;
        private SortMode sortMode;
        private float modeButtonAnimation;
        private float dumpButtonAnimation;
        private float sortButtonAnimation;
        private ButtonHoverTarget hoveredButton = ButtonHoverTarget.NONE;
        private int hoveredButtonTicks;
        private final Set<Integer> lockedChestSlots = new HashSet<>();

        private ChestScreenState(
                EditBox searchBox,
                int controlY,
                int modeButtonX,
                int dumpButtonX,
                int sortButtonX,
                SortMode sortMode
        ) {
            this.searchBox = searchBox;
            this.controlY = controlY;
            this.modeButtonX = modeButtonX;
            this.dumpButtonX = dumpButtonX;
            this.sortButtonX = sortButtonX;
            this.sortMode = sortMode;
        }

        private EditBox searchBox() {
            return searchBox;
        }

        private int controlY() {
            return controlY;
        }

        private int modeButtonX() {
            return modeButtonX;
        }

        private int dumpButtonX() {
            return dumpButtonX;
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

        private void pressModeButton(float strength) {
            modeButtonAnimation = Math.max(modeButtonAnimation, strength);
        }

        private void pressDumpButton(float strength) {
            dumpButtonAnimation = Math.max(dumpButtonAnimation, strength);
        }

        private void pressSortButton(float strength) {
            sortButtonAnimation = Math.max(sortButtonAnimation, strength);
        }

        private float modeButtonAnimation() {
            return modeButtonAnimation;
        }

        private float dumpButtonAnimation() {
            return dumpButtonAnimation;
        }

        private float sortButtonAnimation() {
            return sortButtonAnimation;
        }

        private void tickVisuals() {
            modeButtonAnimation = decayAnimation(modeButtonAnimation);
            dumpButtonAnimation = decayAnimation(dumpButtonAnimation);
            sortButtonAnimation = decayAnimation(sortButtonAnimation);
        }

        private void updateHoveredButton(ButtonHoverTarget hoveredButton) {
            if (this.hoveredButton == hoveredButton) {
                hoveredButtonTicks++;
                return;
            }

            this.hoveredButton = hoveredButton;
            hoveredButtonTicks = hoveredButton == ButtonHoverTarget.NONE ? 0 : 1;
        }

        private boolean shouldShowTooltip(ButtonHoverTarget hoveredButton, int delayTicks) {
            return hoveredButton != ButtonHoverTarget.NONE
                    && this.hoveredButton == hoveredButton
                    && hoveredButtonTicks >= delayTicks;
        }

        private void toggleChestSlotLock(int slotIndex) {
            if (!lockedChestSlots.add(slotIndex)) {
                lockedChestSlots.remove(slotIndex);
            }
        }

        private boolean isLockedChestSlot(int slotIndex) {
            return lockedChestSlots.contains(slotIndex);
        }

        private Set<Integer> lockedChestSlots() {
            return lockedChestSlots;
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

    private enum ButtonHoverTarget {
        NONE,
        MODE,
        DUMP,
        SORT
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
}
