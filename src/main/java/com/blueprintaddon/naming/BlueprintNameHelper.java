package com.blueprintaddon.naming;

import com.kuzhi.buildingblueprint.BlueprintItemData;
import com.kuzhi.buildingblueprint.BlueprintStyle;
import com.kuzhi.buildingblueprint.BuildingBlueprintItem;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class BlueprintNameHelper {
    public static final String NAME_KEY_TAG = "NameKey";
    public static final String TRANSLATION_KEY_ALIAS = "TranslationKey";
    public static final String DISPLAY_NAME_TAG = "CustomName";
    public static final String DISPLAY_NAME_ALIAS = "DisplayName";

    private BlueprintNameHelper() {
    }

    public static String normalizeText(@Nullable String raw) {
        return raw == null ? "" : raw.trim();
    }

    public static BlueprintNameEntry getNameEntry(ItemStack stack) {
        return getNameEntry(BlueprintItemData.copy(stack));
    }

    public static BlueprintNameEntry getNameEntry(CompoundTag tag) {
        String key = "";
        if (tag.contains(NAME_KEY_TAG)) {
            key = normalizeText(tag.getString(NAME_KEY_TAG));
        }
        if (key.isEmpty() && tag.contains(TRANSLATION_KEY_ALIAS)) {
            key = normalizeText(tag.getString(TRANSLATION_KEY_ALIAS));
        }

        String displayName = "";
        if (tag.contains(DISPLAY_NAME_TAG)) {
            displayName = normalizeText(tag.getString(DISPLAY_NAME_TAG));
        }
        if (displayName.isEmpty() && tag.contains(DISPLAY_NAME_ALIAS)) {
            displayName = normalizeText(tag.getString(DISPLAY_NAME_ALIAS));
        }

        return new BlueprintNameEntry(key, displayName);
    }

    public static void setNameEntry(ItemStack stack, BlueprintNameEntry entry) {
        BlueprintItemData.update(stack, tag -> {
            tag.remove(TRANSLATION_KEY_ALIAS);
            tag.remove(DISPLAY_NAME_ALIAS);
            if (entry.hasKey()) {
                tag.putString(NAME_KEY_TAG, entry.nameKey());
            } else {
                tag.remove(NAME_KEY_TAG);
            }
            if (entry.hasDisplayName()) {
                tag.putString(DISPLAY_NAME_TAG, entry.displayName());
            } else {
                tag.remove(DISPLAY_NAME_TAG);
            }
        });
    }

    public static BlueprintNameEntry createGeneratedEntry(
            String blueprintId,
            BlueprintStyle style,
            int levelNumber,
            @Nullable String displayName
    ) {
        String cleanName = normalizeText(displayName);
        if (cleanName.isEmpty()) {
            return BlueprintNameEntry.EMPTY;
        }
        String generatedKey = primaryAutoTranslationKey(blueprintId, style, levelNumber);
        return new BlueprintNameEntry(generatedKey, cleanName);
    }

    public static String sanitizeBlueprintIdToDots(String blueprintId) {
        String normalized = blueprintId.replace('\\', '/').trim();
        if (normalized.endsWith(".nbt")) {
            normalized = normalized.substring(0, normalized.length() - 4);
        }
        String[] parts = normalized.split("/+");
        List<String> cleaned = new ArrayList<>();
        for (String part : parts) {
            if (!part.isBlank()) {
                String safe = part.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
                if (!safe.isBlank()) {
                    cleaned.add(safe);
                }
            }
        }
        return String.join(".", cleaned);
    }

    public static String primaryAutoTranslationKey(String blueprintId, BlueprintStyle style, int levelNumber) {
        if (blueprintId != null && !blueprintId.isBlank()) {
            String dotId = sanitizeBlueprintIdToDots(blueprintId);
            if (!dotId.isEmpty()) {
                return "blueprint.building_blueprint." + dotId;
            }
        }
        int safeLevel = Math.max(1, Math.min(99, levelNumber));
        return "blueprint.building_blueprint." + style.id() + ".level_" + safeLevel;
    }

    public static List<String> autoTranslationKeys(String blueprintId, BlueprintStyle style, int levelNumber) {
        Set<String> keys = new LinkedHashSet<>();
        int safeLevel = Math.max(1, Math.min(99, levelNumber));

        if (blueprintId != null && !blueprintId.isBlank()) {
            String rawId = blueprintId.replace('\\', '/').trim();
            if (rawId.endsWith(".nbt")) {
                rawId = rawId.substring(0, rawId.length() - 4);
            }
            String dotId = sanitizeBlueprintIdToDots(rawId);
            if (!dotId.isEmpty()) {
                keys.add("blueprint.building_blueprint." + dotId);
                keys.add("item.building_blueprint.building_blueprint." + dotId);
            }
            if (!rawId.isEmpty()) {
                keys.add("blueprint.building_blueprint." + rawId);
                keys.add("blueprint.building_blueprint." + rawId.toLowerCase(Locale.ROOT));
            }
        }

        keys.add("blueprint.building_blueprint." + style.id() + ".level_" + safeLevel);
        keys.add("blueprint.building_blueprint." + style.id() + "." + safeLevel);
        return List.copyOf(keys);
    }

    public static Component buildNameComponent(BlueprintNameEntry entry, String fallbackAutoKey) {
        if (entry.hasKey() && entry.hasDisplayName()) {
            return Component.translatableWithFallback(entry.nameKey(), entry.displayName());
        }
        if (entry.hasDisplayName()) {
            return Component.translatableWithFallback(fallbackAutoKey, entry.displayName());
        }
        return Component.translatable(entry.nameKey());
    }

    public static String resolveDisplayedTranslationKey(ItemStack stack) {
        BlueprintNameEntry stackEntry = getNameEntry(stack);
        if (stackEntry.hasKey()) {
            return stackEntry.nameKey();
        }
        if (BuildingBlueprintItem.hasBlueprint(stack)) {
            String blueprintId = BuildingBlueprintItem.getBlueprintId(stack);
            BlueprintNameEntry cachedEntry = BlueprintNameRegistry.getCachedNameEntry(blueprintId);
            if (cachedEntry.hasKey()) {
                return cachedEntry.nameKey();
            }
            BlueprintStyle style = BuildingBlueprintItem.getStyle(stack);
            int levelNumber = BuildingBlueprintItem.getLevelNumber(stack);
            return primaryAutoTranslationKey(blueprintId, style, levelNumber);
        }
        return "";
    }

    @Nullable
    public static Component resolveItemName(ItemStack stack) {
        BlueprintStyle style = BuildingBlueprintItem.getStyle(stack);
        int levelNumber = BuildingBlueprintItem.getLevelNumber(stack);
        String blueprintId = BuildingBlueprintItem.hasBlueprint(stack) ? BuildingBlueprintItem.getBlueprintId(stack) : "";
        String autoKey = primaryAutoTranslationKey(blueprintId, style, levelNumber);

        BlueprintNameEntry itemEntry = getNameEntry(stack);
        if (!itemEntry.isEmpty()) {
            return buildNameComponent(itemEntry, autoKey);
        }

        Language language = Language.getInstance();

        if (!blueprintId.isEmpty()) {
            BlueprintNameEntry cachedEntry = BlueprintNameRegistry.getCachedNameEntry(blueprintId);
            if (!cachedEntry.isEmpty()) {
                return buildNameComponent(cachedEntry, autoKey);
            }

            for (String candidate : autoTranslationKeys(blueprintId, style, levelNumber)) {
                if (language.has(candidate)) {
                    return Component.translatable(candidate);
                }
            }
        } else {
            String sampleKey = "blueprint.building_blueprint.sample." + style.id();
            if (language.has(sampleKey)) {
                return Component.translatable(sampleKey);
            }
        }

        return null;
    }

    public static Component resolveLibraryEntryName(String blueprintId, BlueprintStyle style, int levelNumber) {
        String autoKey = primaryAutoTranslationKey(blueprintId, style, levelNumber);
        BlueprintNameEntry cachedEntry = BlueprintNameRegistry.getCachedNameEntry(blueprintId);
        if (!cachedEntry.isEmpty()) {
            return buildNameComponent(cachedEntry, autoKey);
        }

        Language language = Language.getInstance();
        for (String candidate : autoTranslationKeys(blueprintId, style, levelNumber)) {
            if (language.has(candidate)) {
                return Component.translatable(candidate);
            }
        }

        return style.displayName();
    }
}
