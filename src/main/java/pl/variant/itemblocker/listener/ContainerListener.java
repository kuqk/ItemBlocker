package pl.variant.itemblocker.listener;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import pl.variant.itemblocker.restriction.Enforcement;
import pl.variant.itemblocker.rule.Action;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Moving items into and out of containers such as chests, and hoppers moving items on their own.
 */
public final class ContainerListener implements Listener {

    private static final Set<InventoryType> PLAIN_STORAGE = EnumSet.of(
            InventoryType.CHEST,
            InventoryType.BARREL,
            InventoryType.HOPPER,
            InventoryType.DROPPER,
            InventoryType.DISPENSER,
            InventoryType.SHULKER_BOX
    );

    private final Enforcement enforcement;

    public ContainerListener(Enforcement enforcement) {
        this.enforcement = enforcement;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        // InventoryEvent#getInventory is the top inventory. InventoryView is not used because it
        // changed from a class to an interface in 1.21.
        Inventory top = event.getInventory();
        if (!(event.getWhoClicked() instanceof Player player) || !isContainer(top)) {
            return;
        }

        for (ItemStack item : movedItems(event, player, top)) {
            if (enforcement.denyItem(player, item, Action.INVENTORY, event)) {
                player.updateInventory();
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        Inventory top = event.getInventory();
        if (!(event.getWhoClicked() instanceof Player player) || !isContainer(top)) {
            return;
        }

        boolean intoContainer = event.getRawSlots().stream().anyMatch(rawSlot -> rawSlot < top.getSize());
        if (intoContainer) {
            enforcement.denyItem(player, event.getOldCursor(), Action.INVENTORY, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHopperMove(InventoryMoveItemEvent event) {
        if (event.getInitiator().getType() == InventoryType.DROPPER) {
            if (enforcement.restrictions().checkItem(event.getItem(), Action.DISPENSE, event.getSource().getLocation()).isPresent()) {
                event.setCancelled(true);
            }
            return;
        }
        Location location = event.getDestination().getLocation();
        if (location == null) {
            location = event.getSource().getLocation();
        }

        if (enforcement.restrictions().checkItem(event.getItem(), Action.HOPPER, location).isPresent()) {
            event.setCancelled(true);
            moveFirstAllowedItem(event.getSource(), event.getDestination(), location);
        }
    }

    /**
     * Hoppers only ever try the first item they find, so a blocked item at the front would stop every
     * item behind it. Instead, one item that is allowed is moved in its place.
     *
     * <p>Only plain storage is handled this way. Furnaces, brewing stands and similar blocks take and
     * give items through specific slots, which a simple move would not respect.
     */
    private void moveFirstAllowedItem(Inventory source, Inventory destination, Location location) {
        if (!PLAIN_STORAGE.contains(source.getType()) || !PLAIN_STORAGE.contains(destination.getType())) {
            return;
        }

        for (int slot = 0; slot < source.getSize(); slot++) {
            ItemStack item = source.getItem(slot);
            if (item == null || item.getType().isAir()
                    || (destination.getType() == InventoryType.SHULKER_BOX && item.getType().name().endsWith("SHULKER_BOX"))
                    || enforcement.restrictions().checkItem(item, Action.HOPPER, location).isPresent()) {
                continue;
            }

            ItemStack one = item.clone();
            one.setAmount(1);
            if (destination.addItem(one).isEmpty()) {
                if (item.getAmount() <= 1) {
                    source.setItem(slot, null);
                } else {
                    item.setAmount(item.getAmount() - 1);
                    source.setItem(slot, item);
                }
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHopperPickup(InventoryPickupItemEvent event) {
        Location location = event.getItem().getLocation();
        if (enforcement.restrictions().checkItem(event.getItem().getItemStack(), Action.HOPPER, location).isPresent()) {
            event.setCancelled(true);
        }
    }

    /**
     * Returns the items the click would move into or out of the container.
     */
    private static List<ItemStack> movedItems(InventoryClickEvent event, Player player, Inventory top) {
        PlayerInventory inventory = player.getInventory();
        List<ItemStack> items = new ArrayList<>();
        if (event.getClickedInventory() == top) {
            items.add(event.getCurrentItem());
            items.add(event.getCursor());
            if (event.getClick() == ClickType.NUMBER_KEY && event.getHotbarButton() >= 0) {
                items.add(inventory.getItem(event.getHotbarButton()));
            } else if (event.getClick() == ClickType.SWAP_OFFHAND) {
                items.add(inventory.getItemInOffHand());
            }
        } else if (event.isShiftClick()) {
            items.add(event.getCurrentItem());
        } else if (event.getClick() == ClickType.DOUBLE_CLICK) {
            items.add(event.getCursor());
        }
        return items;
    }

    private static boolean isContainer(Inventory top) {
        InventoryType type = top.getType();
        return type != InventoryType.CRAFTING && type != InventoryType.CREATIVE && type != InventoryType.PLAYER;
    }
}
