package pl.variant.itemblocker.restriction;

import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.junit.jupiter.api.Test;
import pl.variant.itemblocker.api.ItemBlockerApi;
import pl.variant.itemblocker.rule.Action;
import pl.variant.itemblocker.testing.PluginTest;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackedItemsTest extends PluginTest {

    @Test
    void aShulkerBoxWithABlockedItemInsideIsBlockedWhenMoved() {
        block(Material.TNT, Action.PICKUP, Action.INVENTORY, Action.HOPPER);
        ItemStack box = shulkerBoxWith(new ItemStack(Material.TNT));
        RestrictionService restrictions = plugin.enforcement().restrictions();

        Denial denial = restrictions.checkItem(player, box, Action.PICKUP).orElseThrow();

        assertEquals("TNT", denial.placeholders().get(0).value());
        assertTrue(restrictions.checkItem(player, box, Action.INVENTORY).isPresent());
        assertTrue(restrictions.checkItem(box, Action.HOPPER, null).isPresent());
    }

    @Test
    void packedItemsDoNotCountForActionsThatDoNotMoveTheBox() {
        block(Material.TNT, Action.PLACE, Action.USE);
        ItemStack box = shulkerBoxWith(new ItemStack(Material.TNT));
        RestrictionService restrictions = plugin.enforcement().restrictions();

        assertTrue(restrictions.checkItem(player, box, Action.PLACE).isEmpty());
        assertTrue(restrictions.checkItem(player, box, Action.USE).isEmpty());
    }

    @Test
    void aShulkerBoxWithOnlyAllowedItemsCanBeMoved() {
        block(Material.TNT, Action.PICKUP);

        assertTrue(plugin.enforcement().restrictions()
                .checkItem(player, shulkerBoxWith(new ItemStack(Material.STONE, 64)), Action.PICKUP).isEmpty());
    }

    @Test
    void aBundleWithABlockedItemInsideIsBlockedWhenMoved() {
        block(Material.TNT, Action.INVENTORY);
        ItemStack bundle = new ItemStack(Material.BUNDLE);
        BundleMeta meta = (BundleMeta) bundle.getItemMeta();
        meta.setItems(List.of(new ItemStack(Material.TNT)));
        bundle.setItemMeta(meta);

        assertTrue(plugin.enforcement().restrictions().checkItem(player, bundle, Action.INVENTORY).isPresent());
    }

    @Test
    void personalRestrictionsApplyToDeepBundlesAndPlayerScans() {
        var rule = ItemBlockerApi.get().blockTemporarily(player, Material.TNT, Set.of(Action.PICKUP), "Event");
        ItemStack packed = nested(new ItemStack(Material.TNT));
        RestrictionService restrictions = plugin.enforcement().restrictions();
        assertTrue(restrictions.checkItem(player, packed, Action.PICKUP).isPresent());
        assertTrue(restrictions.checkHeld(packed, Set.of(Action.PICKUP), player.getLocation(), player).isPresent());
        assertTrue(restrictions.checkHeld(packed, Set.of(Action.PICKUP), player.getLocation(), null).isEmpty());
        rule.remove();
        assertTrue(restrictions.checkItem(player, packed, Action.PICKUP).isEmpty());
    }

    @Test
    void deepBundlesCannotHideBlockedEnchantments() {
        blockEnchantment("sharpness", 5);
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 5);
        assertTrue(plugin.enforcement().restrictions().checkEnchantedItem(player, nested(sword)).isPresent());
    }

    private static ItemStack nested(ItemStack item) {
        for (int i = 0; i < 5; i++) {
            ItemStack bundle = new ItemStack(Material.BUNDLE);
            BundleMeta meta = (BundleMeta) bundle.getItemMeta();
            meta.setItems(List.of(item));
            bundle.setItemMeta(meta);
            item = bundle;
        }
        return item;
    }

    private static ItemStack shulkerBoxWith(ItemStack inside) {
        ItemStack box = new ItemStack(Material.SHULKER_BOX);
        BlockStateMeta meta = (BlockStateMeta) box.getItemMeta();
        ShulkerBox state = (ShulkerBox) meta.getBlockState();
        state.getInventory().addItem(inside);
        meta.setBlockState(state);
        box.setItemMeta(meta);
        return box;
    }
}
