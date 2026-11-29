package com.sunucu.kalkan.check.movement;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.data.PlayerData;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Uçma kontrolü. Üç alt kontrol:
 * <ul>
 *     <li>Yükselme: havada vanilla zıplamanın izin verdiğinden uzun süre yukarı çıkma</li>
 *     <li>Süzülme: havada dikey hız ~0 kalarak asılı durma</li>
 *     <li>Yerçekimi: düşüş hızının vanilla yerçekimi formülüne uymaması (glide hileleri)</li>
 * </ul>
 */
public final class FlyCheck extends Check {

    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.98;

    private final int maxHoverTicks;
    private final double bufferLimit;
    private final boolean setback;

    public FlyCheck(KalkanAC plugin) {
        super(plugin, "Fly", "fly");
        this.maxHoverTicks = config.getInt("max-hover-ticks", 5);
        this.bufferLimit = config.getDouble("buffer", 3);
        this.setback = config.getBoolean("setback", true);
    }

    public void handle(PlayerMoveEvent event, Player player, PlayerData data, MoveContext ctx) {
        if (!shouldCheck(player)) return;
        if (player.getAllowFlight() || player.isFlying() || player.isGliding() || player.isRiptiding()) return;
        if (player.hasPotionEffect(PotionEffectType.LEVITATION)) return;
        if (PlayerData.since(data.lastVelocity, 1500) || PlayerData.since(data.lastFlying, 2000)) return;
        if (PlayerData.since(data.lastBounceBlock, 3000) || PlayerData.since(data.lastSpecialMedium, 600)) return;
        if (ctx.nearGround() || ctx.specialMedium()) return;

        double dy = ctx.deltaY();
        int jumpAmp = amplifier(player, PotionEffectType.JUMP_BOOST);

        // 1) Yükselme
        if (dy > 0) {
            data.ascendTicks++;
            int maxAscend = 8 + (jumpAmp >= 0 ? 3 * (jumpAmp + 1) : 0);
            if (data.ascendTicks > maxAscend) {
                flag(player, 2, "yükselme " + data.ascendTicks + " tik");
                punish(event, data);
                return;
            }
            double maxJump = 0.42 + (jumpAmp >= 0 ? 0.1 * (jumpAmp + 1) : 0) + 0.05;
            if (data.airTicks >= 2 && dy > maxJump && !ctx.blockAbove()) {
                flag(player, 2, String.format("dikey %.3f", dy));
                punish(event, data);
                return;
            }
        } else {
            data.ascendTicks = 0;
        }

        // 2) Süzülme
        if (data.airTicks > 2 && Math.abs(dy) < 0.03) {
            data.hoverTicks++;
            if (data.hoverTicks > maxHoverTicks) {
                flag(player, 1.5, "süzülme " + data.hoverTicks + " tik");
                punish(event, data);
                return;
            }
        } else {
            data.hoverTicks = 0;
        }

        // 3) Yerçekimi tahmini
        if (data.airTicks > 3 && !ctx.blockAbove() && !player.hasPotionEffect(PotionEffectType.SLOW_FALLING)) {
            double predicted = (data.lastDeltaY - GRAVITY) * DRAG;
            double diff = dy - predicted;
            double limit = ctx.highPing() ? 0.08 : 0.05;
            if (diff > limit) {
                double buffer = data.incrementBuffer("fly-gravity", 1);
                if (buffer > bufferLimit) {
                    flag(player, 1, String.format("yerçekimi +%.3f", diff));
                    punish(event, data);
                }
            } else {
                data.decreaseBuffer("fly-gravity", 0.1);
            }
        }
    }

    private void punish(PlayerMoveEvent event, PlayerData data) {
        if (setback) SpeedCheck.setback(event, data);
        data.ascendTicks = 0;
        data.hoverTicks = 0;
        data.resetBuffer("fly-gravity");
    }

    private static int amplifier(Player player, PotionEffectType type) {
        PotionEffect effect = player.getPotionEffect(type);
        return effect == null ? -1 : effect.getAmplifier();
    }
}
