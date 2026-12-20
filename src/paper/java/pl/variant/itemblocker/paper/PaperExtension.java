package pl.variant.itemblocker.paper;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import pl.variant.itemblocker.platform.PlatformExtension;
import pl.variant.itemblocker.platform.PlayerScheduler;
import pl.variant.itemblocker.platform.RegionScheduler;
import pl.variant.itemblocker.restriction.ArmorEnforcer;

/**
 * Paper reports every armor change, including ones no other listener sees, such as equipping by a
 * plugin or a command. Blocked armor is taken off one tick later, on the player's own scheduler so
 * it also works on Folia.
 */
public final class PaperExtension implements PlatformExtension, Listener {

    private PlayerScheduler scheduler;
    private ArmorEnforcer armorEnforcer;

    @Override
    public void enable(Plugin plugin, ArmorEnforcer armorEnforcer) {
        this.scheduler = scheduler(plugin);
        this.armorEnforcer = armorEnforcer;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public PlayerScheduler scheduler(Plugin plugin) {
        return new PlayerScheduler() {
            @Override
            public void runNextTick(Player player, Runnable task) {
                player.getScheduler().run(plugin, scheduled -> task.run(), null);
            }

            @Override
            public void runForPlayer(Player player, Runnable task, Runnable retired) {
                if (player.getScheduler().run(plugin, scheduled -> task.run(), retired) == null) {
                    retired.run();
                }
            }
        };
    }

    @Override
    public RegionScheduler regionScheduler(Plugin plugin) {
        return (chunk, task) -> plugin.getServer().getRegionScheduler()
                .run(plugin, chunk.getWorld(), chunk.getX(), chunk.getZ(), scheduled -> task.run());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onArmorChange(PlayerArmorChangeEvent event) {
        Player player = event.getPlayer();
        if (!event.getNewItem().getType().isAir()) {
            scheduler.runNextTick(player, () -> armorEnforcer.removeBlockedArmor(player));
        }
    }
}
