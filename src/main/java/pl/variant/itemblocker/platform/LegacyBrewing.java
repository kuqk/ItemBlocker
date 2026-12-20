package pl.variant.itemblocker.platform;

import org.bukkit.Material;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;

import java.util.ArrayList;
import java.util.List;

final class LegacyBrewing {

    private LegacyBrewing() {
    }

    static List<ItemStack> results(BrewerInventory inventory) {
        ItemStack ingredient = inventory.getIngredient();
        if (ingredient == null) {
            return List.of();
        }
        List<ItemStack> results = new ArrayList<>();
        for (int slot = 0; slot < 3; slot++) {
            ItemStack bottle = inventory.getItem(slot);
            if (bottle != null && bottle.getItemMeta() instanceof PotionMeta meta) {
                ItemStack result = brew(bottle, meta, ingredient.getType());
                if (result != null) {
                    results.add(result);
                }
            }
        }
        return results;
    }

    private static ItemStack brew(ItemStack bottle, PotionMeta meta, Material ingredient) {
        ItemStack result = bottle.clone();
        if (ingredient == Material.GUNPOWDER && bottle.getType() == Material.POTION) {
            result.setType(Material.SPLASH_POTION);
            return result;
        }
        if (ingredient == Material.DRAGON_BREATH && bottle.getType() == Material.SPLASH_POTION) {
            result.setType(Material.LINGERING_POTION);
            return result;
        }
        try {
            Object data = PotionMeta.class.getMethod("getBasePotionData").invoke(meta);
            Class<?> dataClass = data.getClass();
            Enum<?> type = (Enum<?>) dataClass.getMethod("getType").invoke(data);
            Class<?> types = type.getDeclaringClass();
            boolean extended = (boolean) dataClass.getMethod("isExtended").invoke(data);
            boolean upgraded = (boolean) dataClass.getMethod("isUpgraded").invoke(data);
            String next = recipe(type.name(), ingredient, extended, upgraded);
            if (next == null) {
                return null;
            }
            Object target = types.getField(next).get(null);
            boolean longer = (extended || ingredient == Material.REDSTONE) && (boolean) types.getMethod("isExtendable").invoke(target);
            boolean stronger = (upgraded || ingredient == Material.GLOWSTONE_DUST) && (boolean) types.getMethod("isUpgradeable").invoke(target);
            if (target == type && longer == extended && stronger == upgraded) {
                return null;
            }
            Object updated = dataClass.getConstructor(types, boolean.class, boolean.class).newInstance(target, longer, stronger);
            PotionMeta.class.getMethod("setBasePotionData", dataClass).invoke(meta, updated);
            result.setItemMeta(meta);
            return result;
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot determine the brewing result on Spigot 1.17", failure);
        }
    }

    static String recipe(String base, Material ingredient, boolean extended, boolean upgraded) {
        if (base.equals("WATER")) {
            return switch (ingredient) {
                case NETHER_WART -> "AWKWARD";
                case FERMENTED_SPIDER_EYE -> "WEAKNESS";
                case GLOWSTONE_DUST -> "THICK";
                case REDSTONE, GLISTERING_MELON_SLICE, GHAST_TEAR, RABBIT_FOOT, BLAZE_POWDER,
                        SPIDER_EYE, SUGAR, MAGMA_CREAM -> "MUNDANE";
                default -> null;
            };
        }
        if (base.equals("AWKWARD")) {
            return switch (ingredient) {
                case BLAZE_POWDER -> "STRENGTH";
                case SUGAR -> "SPEED";
                case RABBIT_FOOT -> "JUMP";
                case SPIDER_EYE -> "POISON";
                case TURTLE_HELMET -> "TURTLE_MASTER";
                case GOLDEN_CARROT -> "NIGHT_VISION";
                case PUFFERFISH -> "WATER_BREATHING";
                case MAGMA_CREAM -> "FIRE_RESISTANCE";
                case GLISTERING_MELON_SLICE -> "INSTANT_HEAL";
                case GHAST_TEAR -> "REGEN";
                case PHANTOM_MEMBRANE -> "SLOW_FALLING";
                default -> null;
            };
        }
        if (ingredient == Material.FERMENTED_SPIDER_EYE) {
            return switch (base) {
                case "JUMP", "SPEED" -> upgraded ? null : "SLOWNESS";
                case "POISON", "INSTANT_HEAL" -> "INSTANT_DAMAGE";
                case "NIGHT_VISION" -> "INVISIBILITY";
                default -> null;
            };
        }
        return !extended && !upgraded && (ingredient == Material.REDSTONE || ingredient == Material.GLOWSTONE_DUST)
                ? base : null;
    }
}
