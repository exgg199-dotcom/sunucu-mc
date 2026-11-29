package com.sunucu.kalkan.check.movement;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.data.PlayerData;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;

/**
 * Yatay hız kontrolü. Sunucunun bildiği hareket hızı niteliğini (iksirler, Soul Speed, koşma dahil)
 * temel alır; buz, tavan-zıplama ve zıplama anı için tolerans ekler.
 */
public final class SpeedCheck extends Check {

    /** Koşarken MOVEMENT_SPEED niteliğinin vanilla değeri (0.1 * 1.3). */
    private static final double SPRINT_ATTRIBUTE = 0.13;

    private final double tolerance;
    private final double bufferLimit;
    private final boolean setback;

    public SpeedCheck(KalkanAC plugin) {
        super(plugin, "Speed", "speed");
        this.tolerance = config.getDouble("tolerance", 0.03);
        this.bufferLimit = config.getDouble("buffer", 4);
        this.setback = config.getBoolean("setback", true);
    }

    public void handle(PlayerMoveEvent event, Player player, PlayerData data, MoveContext ctx) {
        if (!shouldCheck(player)) return;
        if (player.isFlying() || player.isGliding() || player.isRiptiding()) return;
        if (PlayerData.since(data.lastVelocity, 1500) || PlayerData.since(data.lastFlying, 2000)) return;
        if (PlayerData.since(data.lastSpecialMedium, 500)) return;

        double dy = ctx.deltaY();
        if (dy > 0.2) data.lastJumpMove = data.moveCount;
        long sinceJump = data.moveCount - data.lastJumpMove;

        double limit;
        if (sinceJump <= 2) {
            limit = 0.62;           // zıplama / basamak çıkma anı (sprint-jump ivmesi)
        } else if (data.airTicks == 0 && data.groundTicks > 5 && Math.abs(dy) < 0.01) {
            limit = 0.30;           // düz zeminde koşma (iniş momentumu söndükten sonra)
        } else {
            limit = 0.40;           // havada / iniş sonrası
        }

        AttributeInstance attr = player.getAttribute(Attribute.MOVEMENT_SPEED);
        double attrValue = attr != null ? attr.getValue() : 0.1;
        limit *= Math.max(1.0, attrValue / SPRINT_ATTRIBUTE);

        if (ctx.onIce() || PlayerData.since(data.lastIce, 1500)) limit *= 2.4;
        if (ctx.blockAbove()) limit *= 1.6;
        if (ctx.bounce() || PlayerData.since(data.lastBounceBlock, 1000)) limit *= 1.4;
        if (ctx.highPing()) limit *= 1.15;
        limit += tolerance;

        double speed = ctx.horizontal();
        if (speed > limit) {
            double buffer = data.incrementBuffer("speed", 1);
            if (buffer > bufferLimit) {
                flag(player, Math.min(5, (speed - limit) * 10 + 1),
                        String.format("%.3f > %.3f", speed, limit));
                if (setback) setback(event, data);
            }
        } else {
            data.decreaseBuffer("speed", 0.05);
        }
    }

    static void setback(PlayerMoveEvent event, PlayerData data) {
        if (data.lastSafeLocation != null && data.lastSafeLocation.getWorld() == event.getFrom().getWorld()) {
            org.bukkit.Location safe = data.lastSafeLocation.clone();
            safe.setYaw(event.getTo().getYaw());
            safe.setPitch(event.getTo().getPitch());
            event.setTo(safe);
        } else {
            event.setCancelled(true);
        }
    }
}
