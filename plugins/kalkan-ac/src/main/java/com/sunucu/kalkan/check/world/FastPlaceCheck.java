package com.sunucu.kalkan.check.world;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.data.PlayerData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

import java.util.Deque;

/** Saniyede koyulan blok sayısını sınırlar (scaffold / fastplace). */
public final class FastPlaceCheck extends Check implements Listener {

    private final int maxPerSecond;

    public FastPlaceCheck(KalkanAC plugin) {
        super(plugin, "FastPlace", "fastplace");
        this.maxPerSecond = config.getInt("max-per-second", 14);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (!shouldCheck(player)) return;

        PlayerData data = data(player);
        long now = System.currentTimeMillis();
        Deque<Long> places = data.places;
        places.addLast(now);
        while (!places.isEmpty() && now - places.peekFirst() > 1000) places.removeFirst();

        if (places.size() > maxPerSecond) {
            flag(player, 1, places.size() + " blok/sn");
            event.setCancelled(true);
        }
    }
}
