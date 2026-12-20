package pl.variant.itemblocker.command;

import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemStack;
import pl.variant.itemblocker.message.Formats;
import pl.variant.itemblocker.message.Message;
import pl.variant.itemblocker.message.Placeholder;
import pl.variant.itemblocker.rule.FilterRule;
import pl.variant.itemblocker.rule.ItemLimit;
import pl.variant.itemblocker.rule.ItemRule;
import pl.variant.itemblocker.rule.LevelLimits;
import pl.variant.itemblocker.rule.Preset;
import pl.variant.itemblocker.rule.RegistryKeys;
import pl.variant.itemblocker.rule.WorldScope;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;

/**
 * {@code /ib show <item|hand>} and {@code /ib show enchantment|potion <name>}: which presets block
 * something, and how.
 */
final class ShowCommand implements Subcommand {

    private static final String USAGE = "show <item|hand|enchantment|potion> [name]";

    @Override
    public String name() {
        return "show";
    }

    @Override
    public boolean isAvailableTo(CommandSender sender) {
        return sender.hasPermission(Permissions.INFO);
    }

    @Override
    public List<Message> help() {
        return List.of(Message.HELP_SHOW);
    }

    @Override
    public void execute(CommandContext context) {
        context.requirePermission(Permissions.INFO);
        String subject = Optional.ofNullable(context.arg(0)).orElseThrow(() -> context.usage(USAGE));
        switch (subject.toLowerCase(Locale.ROOT)) {
            case BlockCommand.ENCHANTMENT -> {
                String key = RegistryKeys.of(Arguments.enchantment(requireName(context)));
                context.send(Message.SHOW_ENCHANTMENT_HEADER, Placeholder.enchantment("enchantment", key));
                showLevels(context, key, Preset::enchantments);
            }
            case BlockCommand.POTION -> {
                String key = RegistryKeys.of(Arguments.effect(requireName(context)));
                context.send(Message.SHOW_POTION_HEADER, Placeholder.effect("effect", key));
                showLevels(context, key, Preset::effects);
            }
            default -> {
                Material material = Arguments.item(context, subject);
                boolean any = showItem(context, material);
                if (subject.equalsIgnoreCase(Arguments.HAND)) {
                    any |= showFilters(context, context.requirePlayer().getInventory().getItemInMainHand());
                }
                if (!any) {
                    context.send(Message.SHOW_ITEM_EMPTY, Placeholder.item("item", material));
                }
            }
        }
    }

    /**
     * Lists the filters that match the item.
     *
     * @return whether any filter matched
     */
    private static boolean showFilters(CommandContext context, ItemStack item) {
        boolean any = false;
        for (Preset preset : context.rules().presets()) {
            for (Map.Entry<String, FilterRule> entry : preset.filters().entrySet()) {
                if (entry.getValue().filter().matches(item)) {
                    any = true;
                    context.send(Message.SHOW_FILTER_ENTRY,
                            Placeholder.of("preset", preset.name()),
                            Placeholder.of("filter", entry.getKey()),
                            Placeholder.of("actions", Formats.actions(context.messages(), entry.getValue().rule().actions())),
                            Placeholder.of("worlds", worlds(context, preset, entry.getValue().rule())));
                }
            }
        }
        return any;
    }

    /**
     * Shows the header and the item's rules and limits.
     *
     * @return whether any rule or limit was shown
     */
    private static String worlds(CommandContext context, Preset preset, ItemRule rule) {
        if (rule.scope().isAll()) {
            return Formats.worlds(context.messages(), preset.scope());
        }
        List<String> worlds = rule.scope().worlds().stream().filter(preset.scope()::includes).toList();
        return worlds.isEmpty() ? context.render(Message.WORD_NONE) : Formats.worlds(context.messages(), WorldScope.of(worlds));
    }

    private static boolean showItem(CommandContext context, Material material) {
        Placeholder item = Placeholder.item("item", material);
        context.send(Message.SHOW_ITEM_HEADER, item);

        boolean any = false;
        for (Preset preset : context.rules().presets()) {
            if (preset.allowed().contains(material)) {
                continue;
            }
            List<ItemRule> matchingRules = new ArrayList<>();
            preset.item(material).ifPresent(matchingRules::add);
            preset.groups().entrySet().stream()
                    .filter(entry -> entry.getKey().matches(material))
                    .map(Map.Entry::getValue)
                    .forEach(matchingRules::add);
            for (ItemRule rule : matchingRules) {
                any = true;
                context.send(Message.SHOW_ITEM_ENTRY,
                        Placeholder.of("preset", preset.name()),
                        Placeholder.of("actions", Formats.actions(context.messages(), rule.actions())),
                        Placeholder.of("worlds", worlds(context, preset, rule)));
            }
        }
        for (Preset preset : context.rules().presets()) {
            ItemLimit limit = preset.limit(material);
            if (!limit.isNone()) {
                any = true;
                context.send(Message.SHOW_LIMIT_ENTRY,
                        Placeholder.of("preset", preset.name()),
                        Placeholder.of("stack", Formats.limit(context.messages(), limit.stack())),
                        Placeholder.of("inventory", Formats.limit(context.messages(), limit.inventory())));
            }
        }
        return any;
    }

    private static void showLevels(CommandContext context, String key, Function<Preset, LevelLimits> limits) {
        boolean any = false;
        for (Preset preset : context.rules().presets()) {
            LevelLimits levels = limits.apply(preset);
            OptionalInt level = levels.minimumLevel(key);
            if (level.isPresent()) {
                any = true;
                context.send(Message.SHOW_LEVEL_ENTRY,
                        Placeholder.of("preset", preset.name()),
                        Placeholder.of("level", Formats.level(context.messages(), level.getAsInt(), levels.mode(key))),
                        Placeholder.of("worlds", Formats.worlds(context.messages(), preset.scope())));
            }
        }
        if (!any) {
            context.send(Message.SHOW_LEVEL_EMPTY);
        }
    }

    private static String requireName(CommandContext context) {
        return Optional.ofNullable(context.arg(1)).orElseThrow(() -> context.usage(USAGE));
    }

    @Override
    public List<String> complete(CommandContext context) {
        List<String> args = context.args();
        if (args.size() == 1) {
            return Completions.subjects(args.get(0));
        }
        if (args.size() == 2) {
            return switch (args.get(0).toLowerCase(Locale.ROOT)) {
                case BlockCommand.ENCHANTMENT -> Completions.enchantments(args.get(1));
                case BlockCommand.POTION -> Completions.effects(args.get(1));
                default -> List.of();
            };
        }
        return List.of();
    }
}
