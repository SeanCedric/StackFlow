// StackFlow
// Copyright (c) 2026 Blue Lobster / SeanCedric
// Licensed under the MIT License.
// Original source: https://github.com/SeanCedric/StackFlow

package net.sedric.stackflow.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;
import net.sedric.stackflow.StackFlowMod;

public final class ItemRuleExporter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path CONFIG_DIR = FMLPaths.CONFIGDIR.get().resolve(StackFlowMod.MOD_ID);
    private static final Path GENERATED_FILE = CONFIG_DIR.resolve("vanilla-items.generated.json");
    private static final Path VERSIONED_GENERATED_FILE = CONFIG_DIR.resolve("vanilla-items.generated.mc" + StackFlowMod.MINECRAFT_BASELINE_VERSION + ".json");
    private static final Path RULES_FILE = CONFIG_DIR.resolve("item-sort-rules.json");

    private ItemRuleExporter() {
    }

    public static void exportIfNeeded() {
        try {
            Files.createDirectories(CONFIG_DIR);
            List<ItemEntry> items = collectVanillaItems();
            writeGeneratedFile(items);
            createRulesFileIfMissing(items);
        } catch (IOException exception) {
            StackFlowMod.LOGGER.error("Failed to export StackFlow item files", exception);
        }
    }

    private static List<ItemEntry> collectVanillaItems() {
        List<ItemEntry> entries = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (id == null || !"minecraft".equals(id.getNamespace()) || "air".equals(id.getPath())) {
                continue;
            }

            ItemStack defaultStack = item.getDefaultInstance();
            entries.add(new ItemEntry(
                    id.toString(),
                    id.getNamespace(),
                    id.getPath(),
                    item.getDescription().getString(),
                    item.getClass().getName(),
                    item.getMaxStackSize(defaultStack),
                    defaultStack.isStackable(),
                    defaultStack.isDamageableItem(),
                    defaultStack.isDamaged(),
                    defaultStack.isEdible(),
                    item.isFireResistant(),
                    item.getRarity(defaultStack).name(),
                    collectTags(item),
                    new ArrayList<>(),
                    "",
                    "",
                    0,
                    defaultAttributes()
            ));
        }

        entries.sort(Comparator.comparing(ItemEntry::id));
        return entries;
    }

    private static void writeGeneratedFile(List<ItemEntry> items) throws IOException {
        ExportPayload payload = new ExportPayload(
                "Minecraft " + StackFlowMod.MINECRAFT_BASELINE_VERSION + " vanilla item reference for StackFlow",
                "Generated automatically for the StackFlow " + StackFlowMod.MINECRAFT_BASELINE_VERSION
                        + " baseline. Safe to regenerate. Versioned copies can be kept later for " + StackFlowMod.MINECRAFT_VERSION_SERIES + " support.",
                StackFlowMod.MINECRAFT_BASELINE_VERSION,
                items
        );

        try (Writer writer = Files.newBufferedWriter(GENERATED_FILE)) {
            GSON.toJson(payload, writer);
        }

        try (Writer writer = Files.newBufferedWriter(VERSIONED_GENERATED_FILE)) {
            GSON.toJson(payload, writer);
        }
    }

    private static void createRulesFileIfMissing(List<ItemEntry> items) throws IOException {
        if (Files.exists(RULES_FILE)) {
            return;
        }

        RulesPayload payload = new RulesPayload(
                "Edit this file to define your own sorting metrics. This file is not overwritten once created.",
                "Baseline: Minecraft " + StackFlowMod.MINECRAFT_BASELINE_VERSION
                        + ". Examples: tab, family, weight, color, material, sort_key",
                StackFlowMod.MINECRAFT_BASELINE_VERSION,
                items
        );

        try (Writer writer = Files.newBufferedWriter(RULES_FILE)) {
            GSON.toJson(payload, writer);
        }
    }

    public static RulesPayload readRulesFile() throws IOException {
        try (Reader reader = Files.newBufferedReader(RULES_FILE)) {
            return GSON.fromJson(reader, RulesPayload.class);
        }
    }

    public record ExportPayload(String title, String note, String minecraftVersion, List<ItemEntry> items) {
    }

    public record RulesPayload(String title, String guidance, String minecraftVersion, List<ItemEntry> items) {
    }

    public record ItemEntry(
            String id,
            String namespace,
            String path,
            String name,
            String className,
            int maxStackSize,
            boolean stackable,
            boolean damageable,
            boolean damagedByDefault,
            boolean edible,
            boolean fireResistant,
            String rarity,
            List<String> tags,
            List<String> creativeTabs,
            String tab,
            String family,
            int weight,
            Map<String, String> attributes
    ) {
    }

    private static List<String> collectTags(Item item) {
        List<String> tags = new ArrayList<>();
        item.builtInRegistryHolder().tags().forEach(tagKey -> tags.add(tagKey.location().toString()));
        tags.sort(String::compareTo);
        return tags;
    }

    private static Map<String, String> defaultAttributes() {
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("generatedForMinecraft", StackFlowMod.MINECRAFT_BASELINE_VERSION);
        attributes.put("versionSeries", StackFlowMod.MINECRAFT_VERSION_SERIES);
        return attributes;
    }
}
