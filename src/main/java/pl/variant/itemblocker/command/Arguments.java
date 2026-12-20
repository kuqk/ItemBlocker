package pl.variant.itemblocker.command;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import pl.variant.itemblocker.message.Message;
import pl.variant.itemblocker.message.Placeholder;
import pl.variant.itemblocker.platform.Compat;
import pl.variant.itemblocker.rule.Action;
import pl.variant.itemblocker.rule.EnchantmentMode;
import pl.variant.itemblocker.rule.ItemTypes;
import pl.variant.itemblocker.rule.Preset;
import pl.variant.itemblocker.rule.RegionScope;
import pl.variant.itemblocker.rule.RegistryKeys;
import pl.variant.itemblocker.rule.RuleBook;
import pl.variant.itemblocker.rule.WorldScope;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Turns command arguments into rule values, throwing {@link CommandException} for invalid input.
 */
final class Arguments {

    static final String HAND = "hand";
    static final String ALL = "all";
    static final String NONE = "none";

    private Arguments() {
    }

    /**
     * Resolves an item key, or {@value #HAND} for the item in the player's main hand.
     */
    static Material item(CommandContext context, String input) {
        if (input.equalsIgnoreCase(HAND)) {
            ItemStack held = context.requirePlayer().getInventory().getItemInMainHand();
            if (held.getType().isAir()) {
                throw new CommandException(Message.ERROR_EMPTY_HAND);
            }
            return held.getType();
        }

        return ItemTypes.parse(input)
                .orElseThrow(() -> new CommandException(Message.ERROR_UNKNOWN_ITEM, Placeholder.of("input", input)));
    }

    static Enchantment enchantment(String input) {
        return Optional.ofNullable(namespacedKey(input))
                .map(Registry.ENCHANTMENT::get)
                .orElseThrow(() -> new CommandException(Message.ERROR_UNKNOWN_ENCHANTMENT, Placeholder.of("input", input)));
    }

    // Registry.EFFECT only exists from 1.20.3 and PotionEffectType.getByKey from 1.18.
    static PotionEffectType effect(String input) {
        return Optional.ofNullable(namespacedKey(input))
                .map(Compat::effect)
                .orElseThrow(() -> new CommandException(Message.ERROR_UNKNOWN_POTION, Placeholder.of("input", input)));
    }

    /**
     * Resolves the preset named by the {@code in:} option, or the default preset.
     */
    static Preset preset(CommandContext context, Options options) {
        return preset(context, options.get(Options.PRESET).orElse(RuleBook.DEFAULT_PRESET));
    }

    /**
     * Returns the preset named by {@code in:}, or every preset if it is not given.
     */
    static List<Preset> presets(CommandContext context, Options options) {
        return options.get(Options.PRESET)
                .map(name -> List.of(preset(context, name)))
                .orElseGet(() -> context.rules().presets());
    }

    /**
     * Parses the {@code bypass:} option: a permission, or {@value #NONE} for no permission.
     */
    static String bypassPermission(String input) {
        return input.equalsIgnoreCase(NONE) ? null : input;
    }

    static Preset preset(CommandContext context, String name) {
        return context.rules().preset(name)
                .orElseThrow(() -> new CommandException(Message.ERROR_UNKNOWN_PRESET, Placeholder.of("preset", name)));
    }

    /**
     * Parses a comma separated list of actions, where {@value #ALL} means every action and
     * {@value #NONE} means none.
     */
    static Set<Action> actions(String input) {
        EnumSet<Action> actions = EnumSet.noneOf(Action.class);
        for (String key : entries(input)) {
            String trimmed = key.trim();
            if (trimmed.equalsIgnoreCase(ALL)) {
                actions.addAll(EnumSet.allOf(Action.class));
                continue;
            }
            if (trimmed.equalsIgnoreCase(Action.OBTAIN_KEYWORD)) {
                actions.addAll(Action.OBTAIN);
                continue;
            }
            if (trimmed.equalsIgnoreCase(NONE)) {
                continue;
            }

            actions.add(Action.fromKey(trimmed).orElseThrow(() -> new CommandException(
                    Message.ERROR_UNKNOWN_ACTION,
                    Placeholder.of("input", trimmed),
                    Placeholder.of("actions", Arrays.stream(Action.values()).map(Action::key).collect(Collectors.joining(", ")))
            )));
        }
        return actions;
    }

    /**
     * Parses a comma separated list of worlds, where {@value #ALL} means every world.
     */
    private static List<String> entries(String input) {
        List<String> entries = List.of(input.split(",", -1));
        if (entries.stream().anyMatch(String::isBlank)) {
            throw new CommandException(Message.ERROR_UNKNOWN_OPTION, Placeholder.of("input", input));
        }
        return entries;
    }

    static WorldScope worlds(String input) {
        return WorldScope.of(entries(input));
    }

    /**
     * Parses a comma separated list of WorldGuard regions, where {@value #ALL} means everywhere.
     */
    static RegionScope regions(String input) {
        return RegionScope.of(entries(input));
    }

    /**
     * Parses a limit: a whole number from 1, or {@value #NONE} for no limit, which is returned as 0.
     */
    static int limit(String input) {
        if (input.equalsIgnoreCase(NONE)) {
            return 0;
        }
        try {
            int limit = Integer.parseInt(input);
            if (limit >= 1) {
                return limit;
            }
        } catch (NumberFormatException ignored) {
            // Reported below together with values below one.
        }
        throw new CommandException(Message.ERROR_INVALID_LIMIT, Placeholder.of("input", input));
    }

    /**
     * Parses the {@code mode:} option of an enchantment limit; blocking if it is not given.
     */
    static EnchantmentMode mode(Options options) {
        return options.get(Options.MODE)
                .map(input -> EnchantmentMode.fromKey(input)
                        .orElseThrow(() -> new CommandException(Message.ERROR_UNKNOWN_MODE, Placeholder.of("input", input))))
                .orElse(EnchantmentMode.BLOCK);
    }

    static int level(Options options) {
        String input = options.get(Options.LEVEL).orElse("1");
        try {
            int level = Integer.parseInt(input);
            if (level >= 1) {
                return level;
            }
        } catch (NumberFormatException ignored) {
            // Reported below together with values below one.
        }
        throw new CommandException(Message.ERROR_INVALID_LEVEL, Placeholder.of("input", input));
    }

    private static NamespacedKey namespacedKey(String input) {
        String key = RegistryKeys.normalize(input);
        return NamespacedKey.fromString(key.contains(":") ? key : NamespacedKey.MINECRAFT + ":" + key);
    }
}
