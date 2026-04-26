// StackFlow
// Copyright (c) 2026 Blue Lobster / SeanCedric
// Licensed under the MIT License.
// Original source: https://github.com/SeanCedric/StackFlow

package net.sedric.stackflow.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import java.util.Locale;

final class StackDataHelper {
    private StackDataHelper() {
    }

    static ResourceLocation itemKey(Item item) {
        return item.builtInRegistryHolder().key().location();
    }

    static ResourceLocation itemKey(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        return itemKey(stack.getItem());
    }

    static String itemId(ItemStack stack) {
        ResourceLocation key = itemKey(stack);
        return key == null ? "" : key.toString();
    }

    static String itemPath(ItemStack stack) {
        ResourceLocation key = itemKey(stack);
        return key == null ? "" : key.getPath();
    }

    static String normalizedDisplayName(ItemStack stack) {
        if (stack.isEmpty()) {
            return "\uFFFF";
        }
        return stack.getHoverName().getString().trim().toLowerCase(Locale.ROOT);
    }

    static String potionId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return "minecraft:water";
        }

        String potionId = tag.getString("Potion");
        return potionId.isBlank() ? "minecraft:water" : potionId;
    }

    static int enchantmentSortWeight(ItemStack stack) {
        if (stack.isEmpty() || !stack.isEnchanted()) {
            return 0;
        }

        var enchantments = EnchantmentHelper.getEnchantments(stack);
        int totalLevels = enchantments.values().stream().mapToInt(Integer::intValue).sum();
        return totalLevels * 100 + enchantments.size();
    }

    static boolean sameItemData(ItemStack left, ItemStack right) {
        if (left.isEmpty() || right.isEmpty()) {
            return left.isEmpty() && right.isEmpty();
        }
        return ItemStack.isSameItemSameTags(left, right);
    }

    static boolean sameItemDataAndCount(ItemStack left, ItemStack right) {
        return sameItemData(left, right) && left.getCount() == right.getCount();
    }
}
