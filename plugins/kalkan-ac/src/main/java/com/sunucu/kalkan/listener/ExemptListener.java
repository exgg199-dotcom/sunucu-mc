package com.sunucu.kalkan.listener;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.data.PlayerData;
import io.papermc.paper.event.block.BlockBreakProgressUpdateEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.event.vehicle.VehicleExitEvent;
import org.bukkit.Bukkit;
import org.bukkit.event.block.Action;

/**
 * Yanlış pozitifleri önlemek için oyuncuyu geçici olarak muaf tutan olayları dinler
 * (ışınlanma, knockback, elytra, araçtan inme ...).
 */
public final class ExemptListener implements Listener {

    private final KalkanAC plugin;

    public ExemptListener(KalkanAC plugin) {
        this.plugin = plugin;
    }

    private PlayerData data(Player player) {
        return plugin.data().get(player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        PlayerData d = data(event.getPlayer());
        d.exemptMovement(3000);
        d.lastSafeLocation = event.getPlayer().getLocation();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.data().remove(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        PlayerData d = data(event.getPlayer());
        d.exemptMovement(1500);
        d.lastSafeLocation = event.getTo();
        d.airTicks = 0;
        d.ascendTicks = 0;
        d.hoverTicks = 0;
        d.lastDeltaY = 0;
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        PlayerData d = data(event.getPlayer());
        d.exemptMovement(2500);
        d.lastSafeLocation = event.getRespawnLocation();
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        PlayerData d = data(event.getPlayer());
        d.exemptMovement(2500);
        d.lastSafeLocation = event.getPlayer().getLocation();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVelocity(PlayerVelocityEvent event) {
        if (plugin.debug()) plugin.getLogger().info("[debug] velocity " + event.getVelocity());
        data(event.getPlayer()).lastVelocity = System.currentTimeMillis();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (plugin.debug()) plugin.getLogger().info("[debug] damage " + event.getCause());
            data(player).lastVelocity = System.currentTimeMillis();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGlide(EntityToggleGlideEvent event) {
        if (event.getEntity() instanceof Player player) {
            data(player).lastFlying = System.currentTimeMillis();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        data(event.getPlayer()).lastFlying = System.currentTimeMillis();
    }

    @EventHandler
    public void onRiptide(PlayerRiptideEvent event) {
        data(event.getPlayer()).lastVelocity = System.currentTimeMillis() + 1500;
    }

    @EventHandler
    public void onBedLeave(PlayerBedLeaveEvent event) {
        data(event.getPlayer()).exemptMovement(1000);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVehicleExit(VehicleExitEvent event) {
        if (event.getExited() instanceof Player player) {
            data(player).exemptMovement(1500);
        }
    }

    // --- Kazma takibi (AutoClicker kazarken sallanan kolu tıklama saymasın diye) ---

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDigStart(BlockDamageEvent event) {
        PlayerData d = data(event.getPlayer());
        d.lastDig = System.currentTimeMillis();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDigProgress(BlockBreakProgressUpdateEvent event) {
        if (event.getEntity() instanceof Player player) {
            data(player).lastDig = System.currentTimeMillis();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDigAbort(BlockDamageAbortEvent event) {
        data(event.getPlayer()).lastDig = System.currentTimeMillis();
    }

    // --- Sağ tık takibi (blok koyarken sallanan kol tıklama sayılmasın) ---

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        Action a = event.getAction();
        if (a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK) {
            data(event.getPlayer()).lastRightClickTick = Bukkit.getCurrentTick();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlace(BlockPlaceEvent event) {
        data(event.getPlayer()).lastRightClickTick = Bukkit.getCurrentTick();
    }
}
