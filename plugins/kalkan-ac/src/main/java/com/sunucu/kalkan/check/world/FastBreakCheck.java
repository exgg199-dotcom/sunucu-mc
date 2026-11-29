package com.sunucu.kalkan.check.world;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.data.PlayerData;
import com.sunucu.kalkan.util.MoveUtil;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;

/**
 * FastBreak / Nuker: bloğu kazmaya başladığı tik ile kırdığı tik arasındaki süreyi,
 * sunucunun hesapladığı kırma hızıyla (alet, büyü, Haste, Mining Fatigue dahil) karşılaştırır.
 */
public final class FastBreakCheck extends Check implements Listener {

    private final double minRatio;

    public FastBreakCheck(KalkanAC plugin) {
        super(plugin, "FastBreak", "fastbreak");
        this.minRatio = config.getDouble("min-ratio", 0.70);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(BlockDamageEvent event) {
        PlayerData data = data(event.getPlayer());
        data.digBlockKey = event.getBlock().getBlockKey();
        data.digStartTick = event.getInstaBreak() ? -1 : Bukkit.getCurrentTick();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (!shouldCheck(player)) return;

        Block block = event.getBlock();
        PlayerData data = data(player);
        if (data.digBlockKey != block.getBlockKey() || data.digStartTick < 0) return;

        float speed = block.getBreakSpeed(player);
        if (speed <= 0 || speed >= 1) return; // kırılamaz veya anında kırılır

        // getBreakSpeed oyuncunun ŞU ANKİ durumuna bakar (havada/suda x5 yavaş). Kazmanın çoğu yerde
        // yapılmış olabileceği için bu cezaları geri alıp oyuncu lehine hesaplıyoruz.
        boolean onGround = MoveUtil.isNearGround(player, player.getLocation(), 0.1);
        if (!onGround) speed *= 5;
        if (player.isInWater()) speed *= 5;

        int expected = (int) Math.ceil(1.0 / Math.min(1.0, speed));
        int elapsed = Bukkit.getCurrentTick() - data.digStartTick + 1;
        if (elapsed < expected * minRatio) {
            flag(player, Math.min(5, (expected - elapsed) / 4.0 + 1),
                    elapsed + "/" + expected + " tik " + block.getType().name().toLowerCase());
            event.setCancelled(true);
        }
        data.digBlockKey = Long.MIN_VALUE;
    }
}
