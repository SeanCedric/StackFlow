// StackFlow
// Copyright (c) 2026 Blue Lobster / SeanCedric
// Licensed under the MIT License.
// Original source: https://github.com/SeanCedric/StackFlow

package net.sedric.stackflow.client;

import java.util.List;
import java.util.Locale;
import net.minecraft.world.item.ItemStack;

final class PotionSortHelper {
    private static final List<String> EFFECT_ORDER = List.of(
            "healing",
            "regeneration",
            "strength",
            "swiftness",
            "fire_resistance",
            "water_breathing",
            "night_vision",
            "invisibility",
            "leaping",
            "slow_falling",
            "turtle_master",
            "poison",
            "weakness",
            "harming",
            "slowness"
    );

    private PotionSortHelper() {
    }

    static PotionSortKey sortKey(ItemStack stack) {
        if (stack.isEmpty()) {
            return PotionSortKey.DEFAULT;
        }

        String itemPath = StackDataHelper.itemPath(stack);
        if (!isPotionContainer(itemPath)) {
            return PotionSortKey.DEFAULT;
        }

        String potionId = StackDataHelper.potionId(stack);
        String potionPath = pathPart(potionId);
        int containerRank = containerRank(itemPath);
        int variantRank = variantRank(potionPath);
        String effectId = normalizeEffectId(potionPath);

        if ("water".equals(effectId)) {
            return new PotionSortKey(0, 0, effectId, containerRank, variantRank);
        }
        if ("awkward".equals(effectId)) {
            return new PotionSortKey(1, 0, effectId, containerRank, variantRank);
        }
        if ("mundane".equals(effectId)) {
            return new PotionSortKey(2, 0, effectId, containerRank, variantRank);
        }
        if ("thick".equals(effectId)) {
            return new PotionSortKey(3, 0, effectId, containerRank, variantRank);
        }

        int effectRank = EFFECT_ORDER.indexOf(effectId);
        if (effectRank >= 0) {
            return new PotionSortKey(10, effectRank, effectId, containerRank, variantRank);
        }

        return new PotionSortKey(20, 999, effectId, containerRank, variantRank);
    }

    private static boolean isPotionContainer(String itemPath) {
        return "potion".equals(itemPath)
                || "splash_potion".equals(itemPath)
                || "lingering_potion".equals(itemPath);
    }

    private static String pathPart(String namespacedId) {
        int separator = namespacedId.indexOf(':');
        if (separator < 0 || separator == namespacedId.length() - 1) {
            return namespacedId.toLowerCase(Locale.ROOT);
        }
        return namespacedId.substring(separator + 1).toLowerCase(Locale.ROOT);
    }

    private static int containerRank(String itemPath) {
        return switch (itemPath) {
            case "potion" -> 0;
            case "splash_potion" -> 1;
            case "lingering_potion" -> 2;
            default -> 999;
        };
    }

    private static int variantRank(String potionPath) {
        if (potionPath.startsWith("long_")) {
            return 1;
        }
        if (potionPath.startsWith("strong_")) {
            return 2;
        }
        return 0;
    }

    private static String normalizeEffectId(String potionPath) {
        if (potionPath.startsWith("long_")) {
            return potionPath.substring("long_".length());
        }
        if (potionPath.startsWith("strong_")) {
            return potionPath.substring("strong_".length());
        }
        return potionPath;
    }

    static final class PotionSortKey implements Comparable<PotionSortKey> {
        private static final PotionSortKey DEFAULT = new PotionSortKey(999, 999, "\uFFFF", 999, 999);

        private final int groupRank;
        private final int effectRank;
        private final String effectId;
        private final int containerRank;
        private final int variantRank;

        private PotionSortKey(int groupRank, int effectRank, String effectId, int containerRank, int variantRank) {
            this.groupRank = groupRank;
            this.effectRank = effectRank;
            this.effectId = effectId;
            this.containerRank = containerRank;
            this.variantRank = variantRank;
        }

        @Override
        public int compareTo(PotionSortKey other) {
            int result = Integer.compare(groupRank, other.groupRank);
            if (result != 0) {
                return result;
            }

            result = Integer.compare(effectRank, other.effectRank);
            if (result != 0) {
                return result;
            }

            result = effectId.compareTo(other.effectId);
            if (result != 0) {
                return result;
            }

            result = Integer.compare(containerRank, other.containerRank);
            if (result != 0) {
                return result;
            }

            return Integer.compare(variantRank, other.variantRank);
        }
    }
}
