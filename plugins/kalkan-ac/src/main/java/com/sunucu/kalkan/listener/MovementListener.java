package com.sunucu.kalkan.listener;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.movement.FlyCheck;
import com.sunucu.kalkan.check.movement.MoveContext;
import com.sunucu.kalkan.check.movement.NoFallCheck;
import com.sunucu.kalkan.check.movement.SpeedCheck;
import com.sunucu.kalkan.data.PlayerData;
import com.sunucu.kalkan.util.MoveUtil;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

/** Hareket paketlerini tek noktada işleyip hareket kontrollerine dağıtır. */
public final class MovementListener implements Listener {

    private final KalkanAC plugin;
    private final SpeedCheck speed;
    private final FlyCheck fly;
    private final NoFallCheck noFall;
    private final int highPing;

    public MovementListener(KalkanAC plugin, SpeedCheck speed, FlyCheck fly, NoFallCheck noFall) {
        this.plugin = plugin;
        this.speed = speed;
        this.fly = fly;
        this.noFall = noFall;
        this.highPing = plugin.getConfig().getInt("lag.high-ping-ms", 250);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getWorld() != to.getWorld()) return;

        double dx = to.getX() - from.getX();
        double dy = to.getY() - from.getY();
        double dz = to.getZ() - from.getZ();
        if (dx == 0 && dy == 0 && dz == 0) return; // sadece kafa çevirme

        PlayerData data = plugin.data().get(player);
        data.moveCount++;
        long now = System.currentTimeMillis();

        boolean nearGround = MoveUtil.isNearGround(player, to, 0.6);
        boolean fromNearGround = MoveUtil.isNearGround(player, from, 0.6);
        boolean special = MoveUtil.inSpecialMedium(player, to);
        boolean ice = MoveUtil.onIce(player, to);
        boolean bounce = MoveUtil.onBounceBlock(player, to);
        boolean above = MoveUtil.blockAbove(player, to);

        if (special) data.lastSpecialMedium = now;
        if (ice) data.lastIce = now;
        if (bounce) data.lastBounceBlock = now;
        if (player.isFlying() || player.isGliding() || player.isRiptiding()) data.lastFlying = now;

        MoveContext ctx = new MoveContext(from, to, dy, Math.hypot(dx, dz), nearGround, fromNearGround,
                special, ice, bounce, above, player.getPing() > highPing);

        // Hava/yer sayaçları
        if (nearGround) {
            data.airTicks = 0;
            data.groundTicks++;
            data.ascendTicks = 0;
            data.hoverTicks = 0;
        } else {
            data.airTicks++;
            data.groundTicks = 0;
        }

        boolean exempt = data.isMovementExempt() || player.isInsideVehicle();
        if (plugin.debug()) {
            plugin.getLogger().info("[debug] " + player.getName() + " dy=" + String.format("%.3f", dy)
                    + " h=" + String.format("%.3f", ctx.horizontal()) + " air=" + data.airTicks + " ground=" + nearGround
                    + " special=" + special + " exempt=" + exempt + " vel=" + PlayerData.since(data.lastVelocity, 1500)
                    + " fly=" + PlayerData.since(data.lastFlying, 2000) + " bounce=" + PlayerData.since(data.lastBounceBlock, 3000)
                    + " sm=" + PlayerData.since(data.lastSpecialMedium, 600));
        }
        if (!exempt) {
            speed.handle(event, player, data, ctx);
            if (!event.isCancelled()) fly.handle(event, player, data, ctx);
            if (!event.isCancelled()) noFall.handle(event, player, data, ctx);
        }

        // Güvenli konumu, sadece gerçekten yerde ve kontrollerden geçtiyse güncelle
        if (!event.isCancelled() && nearGround && fromNearGround && data.groundTicks > 2 && !special) {
            data.lastSafeLocation = to.clone();
        }
        data.lastDeltaY = dy;
        data.lastHorizontal = ctx.horizontal();
    }
}
