package com.blueprintaddon.naming;

import com.blueprintaddon.AddonConfig;
import com.blueprintaddon.BuildingBlueprintAddon;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.kuzhi.buildingblueprint.BlueprintStyle;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public final class BlueprintNameRegistry {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<String, BlueprintNameEntry> SYNCED_ENTRIES = new ConcurrentHashMap<>();
    private static final Map<String, LocalFileCacheEntry> LOCAL_FILE_CACHE = new ConcurrentHashMap<>();
    private static final ThreadLocal<BlueprintNameEntry> PENDING_SAVE_ENTRY = new ThreadLocal<>();

    private BlueprintNameRegistry() {
    }

    public static void setPendingSaveEntry(@Nullable BlueprintNameEntry entry) {
        if (entry == null || entry.isEmpty()) {
            PENDING_SAVE_ENTRY.remove();
        } else {
            PENDING_SAVE_ENTRY.set(entry);
        }
    }

    public static BlueprintNameEntry getPendingSaveEntry() {
        BlueprintNameEntry entry = PENDING_SAVE_ENTRY.get();
        return entry == null ? BlueprintNameEntry.EMPTY : entry;
    }

    public static void clearPendingSaveEntry() {
        PENDING_SAVE_ENTRY.remove();
    }

    public static void replaceSyncedCache(Map<String, BlueprintNameEntry> entries) {
        SYNCED_ENTRIES.clear();
        SYNCED_ENTRIES.putAll(entries);
        LOCAL_FILE_CACHE.clear();
    }

    public static BlueprintNameEntry getCachedNameEntry(String blueprintId) {
        if (blueprintId == null || blueprintId.isBlank()) {
            return BlueprintNameEntry.EMPTY;
        }
        String normalizedId = normalizeBlueprintId(blueprintId);
        BlueprintNameEntry synced = SYNCED_ENTRIES.get(normalizedId);
        if (synced != null && !synced.isEmpty()) {
            return synced;
        }
        return readLocalCachedEntry(normalizedId);
    }

    private static BlueprintNameEntry readLocalCachedEntry(String normalizedId) {
        Path file = blueprintFile(normalizedId);
        if (!Files.isRegularFile(file)) {
            LOCAL_FILE_CACHE.remove(normalizedId);
            return BlueprintNameEntry.EMPTY;
        }
        try {
            long modified = Files.getLastModifiedTime(file).toMillis();
            LocalFileCacheEntry cached = LOCAL_FILE_CACHE.get(normalizedId);
            if (cached != null && cached.modified() == modified) {
                return cached.entry();
            }
            BlueprintNameEntry entry = readNameEntryFromFile(file);
            LOCAL_FILE_CACHE.put(normalizedId, new LocalFileCacheEntry(modified, entry));
            return entry;
        } catch (IOException e) {
            return BlueprintNameEntry.EMPTY;
        }
    }

    public static BlueprintNameEntry readNameEntryFromFile(Path file) {
        if (!Files.isRegularFile(file)) {
            return BlueprintNameEntry.EMPTY;
        }
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            return BlueprintNameHelper.getNameEntry(root);
        } catch (Exception e) {
            return BlueprintNameEntry.EMPTY;
        }
    }

    public static boolean writeNameEntryToFile(Path file, @Nullable BlueprintNameEntry entry) {
        if (!Files.isRegularFile(file)) {
            return false;
        }
        BlueprintNameEntry safeEntry = entry == null ? BlueprintNameEntry.EMPTY : entry;
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            root.remove(BlueprintNameHelper.TRANSLATION_KEY_ALIAS);
            root.remove(BlueprintNameHelper.DISPLAY_NAME_ALIAS);
            if (safeEntry.hasKey()) {
                root.putString(BlueprintNameHelper.NAME_KEY_TAG, safeEntry.nameKey());
            } else {
                root.remove(BlueprintNameHelper.NAME_KEY_TAG);
            }
            if (safeEntry.hasDisplayName()) {
                root.putString(BlueprintNameHelper.DISPLAY_NAME_TAG, safeEntry.displayName());
            } else {
                root.remove(BlueprintNameHelper.DISPLAY_NAME_TAG);
            }
            NbtIo.writeCompressed(root, file);
            LOCAL_FILE_CACHE.clear();
            exportGeneratedLangFileIfEnabled();
            return true;
        } catch (Exception e) {
            BuildingBlueprintAddon.LOGGER.error("Failed to write blueprint name metadata to {}", file, e);
            return false;
        }
    }

    public static void applyFileNameToStack(Path file, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        BlueprintNameEntry entry = readNameEntryFromFile(file);
        if (!entry.isEmpty()) {
            BlueprintNameHelper.setNameEntry(stack, entry);
        }
    }

    public static Map<String, BlueprintNameEntry> collectAllFileNameEntries() {
        Map<String, BlueprintNameEntry> result = new LinkedHashMap<>();
        Path dir = blueprintsDirectory();
        if (!Files.isDirectory(dir)) {
            return result;
        }
        try (Stream<Path> stream = Files.walk(dir)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".nbt"))
                    .forEach(file -> {
                        BlueprintNameEntry entry = readNameEntryFromFile(file);
                        if (!entry.isEmpty()) {
                            String id = blueprintIdFromFile(file);
                            if (!id.isEmpty()) {
                                result.put(id, entry);
                            }
                        }
                    });
        } catch (IOException e) {
            BuildingBlueprintAddon.LOGGER.warn("Failed to scan blueprint files for name metadata", e);
        }
        return result;
    }

    public static Path generatedLangFile() {
        return FMLPaths.CONFIGDIR.get().resolve("building_blueprint").resolve("generated_lang.json");
    }

    public static void exportGeneratedLangFileIfEnabled() {
        if (AddonConfig.EXPORT_GENERATED_LANG_FILE.get()) {
            exportGeneratedLangFile();
        }
    }

    public static int exportGeneratedLangFile() {
        Map<String, BlueprintNameEntry> allEntries = collectAllFileNameEntries();
        Map<String, String> langMap = new TreeMap<>();
        for (Map.Entry<String, BlueprintNameEntry> mapEntry : allEntries.entrySet()) {
            BlueprintNameEntry nameEntry = mapEntry.getValue();
            if (nameEntry.hasKey() && nameEntry.hasDisplayName()) {
                langMap.put(nameEntry.nameKey(), nameEntry.displayName());
            } else if (nameEntry.hasDisplayName()) {
                String fallbackKey = "blueprint.building_blueprint." + BlueprintNameHelper.sanitizeBlueprintIdToDots(mapEntry.getKey());
                langMap.put(fallbackKey, nameEntry.displayName());
            }
        }

        Path langFile = generatedLangFile();
        try {
            Files.createDirectories(langFile.getParent());
            Files.writeString(langFile, GSON.toJson(langMap) + System.lineSeparator(), StandardCharsets.UTF_8);
            return langMap.size();
        } catch (IOException e) {
            BuildingBlueprintAddon.LOGGER.warn("Failed to export generated blueprint lang file {}", langFile, e);
            return -1;
        }
    }

    public static String generatedBlueprintId(BlueprintStyle style, int levelNumber) {
        int safeLevel = Math.max(1, Math.min(99, levelNumber));
        return style.id() + "/" + style.id() + safeLevel;
    }

    public static Path blueprintsDirectory() {
        return FMLPaths.CONFIGDIR.get().resolve("building_blueprint").resolve("blueprints");
    }

    public static Path blueprintFile(String blueprintId) {
        String normalized = blueprintId.replace('\\', '/');
        String[] rawParts = normalized.split("/+");
        Path path = blueprintsDirectory();
        String lastPart = "";

        for (String rawPart : rawParts) {
            if (!rawPart.isBlank()) {
                lastPart = rawPart.replaceAll("\\.nbt$", "").replaceAll("[^a-zA-Z0-9_-]", "_");
                if (!lastPart.isBlank()) {
                    path = path.resolve(lastPart);
                }
            }
        }

        if (lastPart.isBlank()) {
            path = path.resolve("blueprint");
        }

        return path.resolveSibling(path.getFileName() + ".nbt");
    }

    public static String blueprintIdFromFile(Path file) {
        Path relative = blueprintsDirectory().relativize(file);
        String id = relative.toString().replace('\\', '/');
        return id.endsWith(".nbt") ? id.substring(0, id.length() - 4) : id;
    }

    private static String normalizeBlueprintId(String blueprintId) {
        String normalized = blueprintId.replace('\\', '/').trim();
        return normalized.endsWith(".nbt") ? normalized.substring(0, normalized.length() - 4) : normalized;
    }

    private record LocalFileCacheEntry(long modified, BlueprintNameEntry entry) {
    }
}
