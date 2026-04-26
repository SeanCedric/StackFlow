// StackFlow
// Copyright (c) 2026 Blue Lobster / SeanCedric
// Licensed under the MIT License.
// Original source: https://github.com/SeanCedric/StackFlow

package net.sedric.stackflow.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;
import net.sedric.stackflow.StackFlowMod;

public final class ItemClassificationDatabase {
    private static final Gson GSON = new GsonBuilder().create();
    private static final String DEFAULT_RESOURCE = "/stackflow/vanilla-items-classified.json";
    private static final Path CLASSIFIED_FILE = FMLPaths.CONFIGDIR.get()
            .resolve(StackFlowMod.MOD_ID)
            .resolve("vanilla-items-classified.json");
    private static final Path CLASSIFIED_HASH_FILE = FMLPaths.CONFIGDIR.get()
            .resolve(StackFlowMod.MOD_ID)
            .resolve("vanilla-items-classified.sha256");
    private static Map<String, ClassifiedItem> cache = new HashMap<>();

    private ItemClassificationDatabase() {
    }

    public static void reload() {
        cache = load();
    }

    public static SortMetadata metadataFor(ItemStack stack) {
        if (cache.isEmpty()) {
            cache = load();
        }

        if (stack.isEmpty()) {
            return new SortMetadata("", "~~~~", "~~~~", Integer.MAX_VALUE, "~~~~", "~~~~", List.of());
        }

        String id = StackDataHelper.itemId(stack);
        ClassifiedItem item = cache.get(id);
        if (item == null) {
            return new SortMetadata(id, "zz_modded", "zz_misc", Integer.MAX_VALUE, StackDataHelper.normalizedDisplayName(stack), id, List.of());
        }

        return new SortMetadata(
                item.id,
                safe(item.tab),
                safe(item.family),
                item.sortPriority,
                StackDataHelper.normalizedDisplayName(stack),
                safe(item.sortKey),
                item.tags == null ? List.of() : List.copyOf(item.tags)
        );
    }

    private static Map<String, ClassifiedItem> load() {
        Map<String, ClassifiedItem> itemsById = new LinkedHashMap<>();
        ensureDefaultFileExists();
        if (!Files.exists(CLASSIFIED_FILE)) {
            return itemsById;
        }

        try (Reader reader = Files.newBufferedReader(CLASSIFIED_FILE)) {
            ClassifiedPayload payload = GSON.fromJson(reader, ClassifiedPayload.class);
            if (payload == null || payload.items == null) {
                return itemsById;
            }

            for (ClassifiedItem item : payload.items) {
                if (item != null && item.id != null && !item.id.isBlank()) {
                    itemsById.put(item.id, item);
                }
            }
        } catch (IOException exception) {
            StackFlowMod.LOGGER.error("Failed to read {}", CLASSIFIED_FILE, exception);
        }

        return itemsById;
    }

    private static void ensureDefaultFileExists() {
        try {
            Files.createDirectories(CLASSIFIED_FILE.getParent());
            byte[] bundledBytes = readBundledResource();
            if (bundledBytes == null) {
                return;
            }

            String bundledHash = sha256(bundledBytes);
            String currentHash = readCurrentHash();
            if (Files.exists(CLASSIFIED_FILE) && bundledHash.equals(currentHash)) {
                return;
            }

            Files.write(CLASSIFIED_FILE, bundledBytes);
            Files.writeString(CLASSIFIED_HASH_FILE, bundledHash);
        } catch (IOException exception) {
            StackFlowMod.LOGGER.error("Failed to sync default classification file {}", CLASSIFIED_FILE, exception);
        }
    }

    private static byte[] readBundledResource() throws IOException {
        try (InputStream inputStream = ItemClassificationDatabase.class.getResourceAsStream(DEFAULT_RESOURCE)) {
            if (inputStream == null) {
                StackFlowMod.LOGGER.warn("Missing bundled classification resource {}", DEFAULT_RESOURCE);
                return null;
            }
            return inputStream.readAllBytes();
        }
    }

    private static String readCurrentHash() throws IOException {
        if (!Files.exists(CLASSIFIED_HASH_FILE)) {
            return "";
        }
        return Files.readString(CLASSIFIED_HASH_FILE).trim();
    }

    private static String sha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(data));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Missing SHA-256 support", exception);
        }
    }

    private static String safe(String value) {
        return value == null || value.isBlank() ? "zz_misc" : value;
    }

    private static final class ClassifiedPayload {
        private List<ClassifiedItem> items;
    }

    private static final class ClassifiedItem {
        private String id;
        private String tab;
        private String family;
        private int sortPriority;
        private String sortKey;
        private List<String> tags;
    }

    public record SortMetadata(
            String id,
            String tab,
            String family,
            int sortPriority,
            String name,
            String sortKey,
            List<String> tags
    ) {
    }
}
