package pl.variant.itemblocker.platform;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.function.Consumer;

/**
 * Runs work for a player on the next tick, on the thread that owns the player.
 */
@FunctionalInterface
public interface PlayerScheduler {

    void runNextTick(Player player, Runnable task);

    default void runForPlayers(Collection<? extends Player> players, Consumer<Player> task, Runnable retired) {
        players.forEach(player -> runForPlayer(player, () -> task.accept(player), retired));
    }

    default void runForPlayer(Player player, Runnable task, Runnable retired) {
        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else {
            runNextTick(player, task);
        }
    }

    /**
     * Uses the Bukkit scheduler, which runs everything on the main thread. Folia has no main thread,
     * so Paper servers use the player's own scheduler instead.
     */
    static PlayerScheduler bukkit(Plugin plugin) {
        return new PlayerScheduler() {
            @Override
            public void runNextTick(Player player, Runnable task) {
                plugin.getServer().getScheduler().runTask(plugin, task);
            }

            @Override
            public void runForPlayers(Collection<? extends Player> players, Consumer<Player> task, Runnable retired) {
                plugin.getServer().getScheduler().runTask(plugin, () -> players.forEach(task));
            }
        };
    }
}
