package com.blueprintaddon.command;

import com.blueprintaddon.naming.BlueprintNameEntry;
import com.blueprintaddon.naming.BlueprintNameHelper;
import com.blueprintaddon.naming.BlueprintNameRegistry;
import com.blueprintaddon.network.AddonNetwork;
import com.kuzhi.buildingblueprint.BlueprintNetwork;
import com.kuzhi.buildingblueprint.BlueprintStyle;
import com.kuzhi.buildingblueprint.BuildingBlueprintItem;
import com.kuzhi.buildingblueprint.BuildingBlueprintMod;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;

public final class BlueprintNameCommand {
    private BlueprintNameCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("blueprintname")
                        .then(Commands.literal("info")
                                .executes(BlueprintNameCommand::info))
                        .then(Commands.literal("set")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("displayName", StringArgumentType.greedyString())
                                        .executes(BlueprintNameCommand::setAutoKey)))
                        .then(Commands.literal("setkey")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("translationKey", StringArgumentType.word())
                                        .then(Commands.argument("displayName", StringArgumentType.greedyString())
                                                .executes(BlueprintNameCommand::setExplicitKey))))
                        .then(Commands.literal("clear")
                                .requires(source -> source.hasPermission(2))
                                .executes(BlueprintNameCommand::clear))
                        .then(Commands.literal("export")
                                .requires(source -> source.hasPermission(2))
                                .executes(BlueprintNameCommand::exportLang))
        );
    }

    private static int info(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ItemStack stack = findHeldBlueprint(player);
        if (stack.isEmpty()) {
            context.getSource().sendFailure(Component.translatable("message.building_blueprint_addon.command.hold_blueprint"));
            return 0;
        }

        String blueprintId = BuildingBlueprintItem.hasBlueprint(stack) ? BuildingBlueprintItem.getBlueprintId(stack) : "";
        BlueprintStyle style = BuildingBlueprintItem.getStyle(stack);
        int level = BuildingBlueprintItem.getLevelNumber(stack);
        BlueprintNameEntry entry = BlueprintNameHelper.getNameEntry(stack);
        if (entry.isEmpty() && !blueprintId.isEmpty()) {
            entry = BlueprintNameRegistry.getCachedNameEntry(blueprintId);
        }
        String key = entry.hasKey() ? entry.nameKey() : BlueprintNameHelper.primaryAutoTranslationKey(blueprintId, style, level);
        String name = entry.hasDisplayName() ? entry.displayName() : "-";

        context.getSource().sendSuccess(
                () -> Component.translatable(
                        "message.building_blueprint_addon.command.info",
                        blueprintId.isEmpty() ? "-" : blueprintId,
                        key,
                        name
                ).withStyle(ChatFormatting.AQUA),
                false
        );
        return 1;
    }

    private static int setAutoKey(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ItemStack stack = findHeldBlueprint(player);
        if (stack.isEmpty()) {
            context.getSource().sendFailure(Component.translatable("message.building_blueprint_addon.command.hold_blueprint"));
            return 0;
        }

        String displayName = BlueprintNameHelper.normalizeText(StringArgumentType.getString(context, "displayName"));
        if (displayName.isEmpty()) {
            context.getSource().sendFailure(Component.translatable("message.building_blueprint_addon.command.empty_name"));
            return 0;
        }

        String blueprintId = BuildingBlueprintItem.hasBlueprint(stack) ? BuildingBlueprintItem.getBlueprintId(stack) : "";
        BlueprintStyle style = BuildingBlueprintItem.getStyle(stack);
        int level = BuildingBlueprintItem.getLevelNumber(stack);
        BlueprintNameEntry entry = BlueprintNameHelper.createGeneratedEntry(blueprintId, style, level, displayName);

        applyAndSync(player, stack, entry);

        context.getSource().sendSuccess(
                () -> Component.translatable(
                        "message.building_blueprint_addon.command.set_success",
                        entry.nameKey(),
                        entry.displayName()
                ).withStyle(ChatFormatting.GREEN),
                false
        );
        return 1;
    }

    private static int setExplicitKey(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ItemStack stack = findHeldBlueprint(player);
        if (stack.isEmpty()) {
            context.getSource().sendFailure(Component.translatable("message.building_blueprint_addon.command.hold_blueprint"));
            return 0;
        }

        String key = BlueprintNameHelper.normalizeText(StringArgumentType.getString(context, "translationKey"));
        String displayName = BlueprintNameHelper.normalizeText(StringArgumentType.getString(context, "displayName"));
        if (key.isEmpty() || displayName.isEmpty()) {
            context.getSource().sendFailure(Component.translatable("message.building_blueprint_addon.command.empty_name"));
            return 0;
        }

        BlueprintNameEntry entry = new BlueprintNameEntry(key, displayName);
        applyAndSync(player, stack, entry);

        context.getSource().sendSuccess(
                () -> Component.translatable(
                        "message.building_blueprint_addon.command.set_success",
                        entry.nameKey(),
                        entry.displayName()
                ).withStyle(ChatFormatting.GREEN),
                false
        );
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ItemStack stack = findHeldBlueprint(player);
        if (stack.isEmpty()) {
            context.getSource().sendFailure(Component.translatable("message.building_blueprint_addon.command.hold_blueprint"));
            return 0;
        }

        applyAndSync(player, stack, BlueprintNameEntry.EMPTY);

        context.getSource().sendSuccess(
                () -> Component.translatable("message.building_blueprint_addon.command.clear_success")
                        .withStyle(ChatFormatting.GREEN),
                false
        );
        return 1;
    }

    private static int exportLang(CommandContext<CommandSourceStack> context) {
        int count = BlueprintNameRegistry.exportGeneratedLangFile();
        if (count < 0) {
            context.getSource().sendFailure(Component.translatable("message.building_blueprint_addon.command.export_failed"));
            return 0;
        }
        String path = BlueprintNameRegistry.generatedLangFile().toString();
        context.getSource().sendSuccess(
                () -> Component.translatable("message.building_blueprint_addon.command.export_success", count, path)
                        .withStyle(ChatFormatting.GREEN),
                false
        );
        return 1;
    }

    private static void applyAndSync(ServerPlayer player, ItemStack stack, BlueprintNameEntry entry) {
        BlueprintNameHelper.setNameEntry(stack, entry);
        if (BuildingBlueprintItem.hasBlueprint(stack)) {
            String blueprintId = BuildingBlueprintItem.getBlueprintId(stack);
            Path file = BlueprintNameRegistry.blueprintFile(blueprintId);
            if (Files.isRegularFile(file)) {
                BlueprintNameRegistry.writeNameEntryToFile(file, entry);
                if (player.getServer() != null) {
                    AddonNetwork.broadcastBlueprintNames(player.getServer());
                } else {
                    AddonNetwork.syncBlueprintNames(player);
                }
                BlueprintNetwork.refreshCreativeTabs(player);
            }
        }
        player.inventoryMenu.broadcastFullState();
    }

    private static ItemStack findHeldBlueprint(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (main.is(BuildingBlueprintMod.BUILDING_BLUEPRINT.get())) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        return off.is(BuildingBlueprintMod.BUILDING_BLUEPRINT.get()) ? off : ItemStack.EMPTY;
    }
}
