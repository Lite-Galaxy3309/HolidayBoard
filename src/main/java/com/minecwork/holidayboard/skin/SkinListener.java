package com.minecwork.holidayboard.skin;

import com.minecwork.holidayboard.HolidayBoardPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Applies resolved skins shortly after a player joins.
 *
 * <p>The delay matters: a profile change is only accepted once the login sequence has finished, so
 * the work is queued a few ticks into the session rather than from the join event itself. A second
 * pass is scheduled after that, because the client does not always refresh the tab list head from
 * the first profile packet.
 */
public final class SkinListener implements Listener {

    /** How many ticks after the join the first attempt runs. */
    private static final long FIRST_DELAY_TICKS = 5L;
    /** How many ticks after the first attempt the confirmation pass runs. */
    private static final long SECOND_DELAY_TICKS = 40L;

    private final HolidayBoardPlugin plugin;
    /** Guards against two login attempts racing for the same player. */
    private final Map<UUID, Boolean> inFlight = new ConcurrentHashMap<>();

    public SkinListener(HolidayBoardPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        SkinApplier applier = plugin.skinApplier();
        if (applier == null || !applier.enabled()) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> start(player), FIRST_DELAY_TICKS);
    }

    /** Starts a lookup for one player, used both on join and by the command. */
    public void start(Player player) {
        SkinApplier applier = plugin.skinApplier();
        if (applier == null || !applier.enabled() || !player.isOnline()) {
            return;
        }
        if (!applier.appliesTo(player)) {
            if (plugin.settings().debugSkins()) {
                plugin.getLogger().info("[debug] skin skipped for " + player.getName()
                        + " (disabled, online mode, or unusable name)");
            }
            return;
        }
        if (inFlight.putIfAbsent(player.getUniqueId(), Boolean.TRUE) != null) {
            return;
        }
        if (applier.hasExistingTexture(player)) {
            // Already carries a real skin, for example a premium player on an online mode server.
            inFlight.remove(player.getUniqueId());
            if (plugin.settings().debugSkins()) {
                plugin.getLogger().info("[debug] skin for " + player.getName() + " already present");
            }
            return;
        }
        applier.resolve(player, result -> {
            if (result.skin() != null && result.skin().isComplete()) {
                plugin.skinCache().put(player.getName(), result.skin());
                plugin.skinCache().save();
                // A second application a couple of seconds later works around the client keeping
                // the default head from the login packet.
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()) {
                        applier.apply(player, result.skin());
                    }
                }, SECOND_DELAY_TICKS);
            }
            if (plugin.settings().debugSkins()) {
                plugin.getLogger().info("[debug] skin " + player.getName() + " -> " + result.describe());
            }
            inFlight.remove(player.getUniqueId());
        });
    }
}
