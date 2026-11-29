package com.sunucu.kalkan.check.combat;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.data.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

/**
 * KillAura:
 * <ul>
 *     <li>Açı: oyuncu bakmadığı yöndeki bir hedefe vuruyorsa</li>
 *     <li>Multi: aynı tikte birden çok farklı hedefe doğrudan vuruş</li>
 * </ul>
 */
public final class KillAuraCheck extends Check implements Listener {

    private final double maxAngle;
    private final boolean multi;
    private final boolean cancel;

    public KillAuraCheck(KalkanAC plugin) {
        super(plugin, "KillAura", "killaura");
        this.maxAngle = config.getDouble("max-angle", 70);
        this.multi = config.getBoolean("multi-aura", true);
        this.cancel = config.getBoolean("cancel-hit", true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!shouldCheck(player)) return;

        PlayerData data = data(player);
        Entity target = event.getEntity();
        int tick = Bukkit.getCurrentTick();

        // Multi-aura
        if (multi && data.lastAttackTick == tick && data.lastTarget != null
                && !data.lastTarget.equals(target.getUniqueId())) {
            flag(player, 3, "aynı tikte çoklu hedef");
            if (cancel) event.setCancelled(true);
        }
        data.lastAttackTick = tick;
        data.lastTarget = target.getUniqueId();

        // Açı
        Vector eye = player.getEyeLocation().toVector();
        Vector center = target.getBoundingBox().getCenter();
        Vector toTarget = center.subtract(eye);
        double horizontal = Math.hypot(toTarget.getX(), toTarget.getZ());
        if (horizontal < 1.2 || toTarget.lengthSquared() < 1e-6) return; // çok yakında açı anlamsız

        double angle = Math.toDegrees(player.getEyeLocation().getDirection().angle(toTarget));
        if (plugin.debug()) {
            plugin.getLogger().info("[debug] aura yaw=" + player.getYaw() + " pitch=" + player.getPitch()
                    + " dir=" + player.getEyeLocation().getDirection() + " to=" + toTarget + " angle=" + angle);
        }
        // Vanilla istemci saldırı paketini o tikin dönüş paketinden ÖNCE yollar; hızlı bir
        // "flick" tek vuruşta büyük açı gösterebilir. Bu yüzden art arda şüpheli vuruş arıyoruz.
        if (angle > maxAngle) {
            if (data.incrementBuffer("aura-angle", 1) >= 2) {
                flag(player, Math.min(4, (angle - maxAngle) / 15 + 1), String.format("açı %.0f°", angle));
                if (cancel) event.setCancelled(true);
            }
        } else {
            data.decreaseBuffer("aura-angle", 0.5);
        }
    }
}
