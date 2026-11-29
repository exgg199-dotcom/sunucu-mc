package com.sunucu.kalkan.check.combat;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.data.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;

import java.util.Deque;

/**
 * AutoClicker: sol tık kol sallama paketlerinden saniyedeki tıklamayı (CPS) ve
 * tıklama aralıklarının ne kadar "robotik" düzgünlükte olduğunu ölçer.
 */
public final class AutoClickerCheck extends Check implements Listener {

    private static final int SAMPLE = 20;

    private final int maxCps;
    private final double minDeviation;

    public AutoClickerCheck(KalkanAC plugin) {
        super(plugin, "AutoClicker", "autoclicker");
        this.maxCps = config.getInt("max-cps", 22);
        this.minDeviation = config.getDouble("min-deviation-ms", 6.0);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player player = event.getPlayer();
        if (!shouldCheck(player)) return;

        PlayerData data = data(player);
        long now = System.currentTimeMillis();
        // Kazarken ya da sağ tıklarken kol sallanır - bunlar tıklama değil
        if (PlayerData.since(data.lastDig, 300)) return;
        if (Bukkit.getCurrentTick() - data.lastRightClickTick <= 1) return;

        Deque<Long> clicks = data.clicks;
        clicks.addLast(now);
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.removeFirst();

        int cps = clicks.size();
        // Saniyede en fazla bir kez değerlendir: anlık hızlanmalar (jitter/butterfly click) hemen ceza getirmesin
        if (cps > maxCps && now - data.lastCpsFlag >= 1000) {
            data.lastCpsFlag = now;
            flag(player, Math.min(5, (cps - maxCps) * 0.5 + 1), cps + " CPS");
        }

        // Düzenlilik analizi
        long interval = now - data.lastClick;
        data.lastClick = now;
        if (interval <= 0 || interval > 250) return;
        Deque<Long> intervals = data.clickIntervals;
        intervals.addLast(interval);
        if (intervals.size() < SAMPLE) return;

        double mean = intervals.stream().mapToLong(Long::longValue).average().orElse(0);
        double variance = intervals.stream().mapToDouble(i -> (i - mean) * (i - mean)).sum() / intervals.size();
        double deviation = Math.sqrt(variance);
        intervals.clear();

        if (mean < 100 && deviation < minDeviation) {
            flag(player, 3, String.format("düzenli tıklama σ=%.1fms ort=%.0fms", deviation, mean));
        }
    }
}
