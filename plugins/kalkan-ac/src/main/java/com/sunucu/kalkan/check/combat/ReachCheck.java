package com.sunucu.kalkan.check.combat;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.data.PlayerData;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/** Göz konumundan hedefin hitbox'ına olan gerçek mesafeyi ölçer. */
public final class ReachCheck extends Check implements Listener {

    private final double tolerance;
    private final double pingComp;
    private final boolean cancel;

    public ReachCheck(KalkanAC plugin) {
        super(plugin, "Reach", "reach");
        this.tolerance = config.getDouble("tolerance", 0.35);
        this.pingComp = config.getDouble("ping-compensation-per-100ms", 0.10);
        this.cancel = config.getBoolean("cancel-hit", true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!shouldCheck(player)) return;

        Entity target = event.getEntity();
        Vector eye = player.getEyeLocation().toVector();
        double distance = distanceToBox(eye, target.getBoundingBox());

        AttributeInstance range = player.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        double max = (range != null ? range.getValue() : 3.0) + tolerance;
        max += Math.min(0.6, player.getPing() / 100.0 * pingComp);
        if (target instanceof Player targetPlayer) {
            PlayerData td = plugin.data().get(targetPlayer);
            max += Math.min(0.6, td.lastHorizontal * 1.5);
        } else {
            max += Math.min(0.6, target.getVelocity().length());
        }

        if (distance > max) {
            flag(player, Math.min(5, (distance - max) * 5 + 1), String.format("%.2f > %.2f", distance, max));
            if (cancel) event.setCancelled(true);
        }
    }

    static double distanceToBox(Vector point, BoundingBox box) {
        double dx = Math.max(Math.max(box.getMinX() - point.getX(), 0), point.getX() - box.getMaxX());
        double dy = Math.max(Math.max(box.getMinY() - point.getY(), 0), point.getY() - box.getMaxY());
        double dz = Math.max(Math.max(box.getMinZ() - point.getZ(), 0), point.getZ() - box.getMaxZ());
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
