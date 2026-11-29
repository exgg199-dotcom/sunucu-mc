package com.sunucu.kalkan.check.movement;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.data.PlayerData;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.potion.PotionEffectType;

/**
 * NoFall: istemci havadayken "yerdeyim" diye yalan söyleyerek düşme hasarını iptal eder.
 * Sunucu tarafı blok kontrolüyle bu yalanı yakalar ve düşüş bitince hasarı kendisi uygular.
 */
public final class NoFallCheck extends Check {

    private final double bufferLimit;

    public NoFallCheck(KalkanAC plugin) {
        super(plugin, "NoFall", "nofall");
        this.bufferLimit = config.getDouble("buffer", 4);
    }

    @SuppressWarnings("deprecation") // isOnGround istemcinin iddiasıdır - tam olarak bunu doğruluyoruz
    public void handle(PlayerMoveEvent event, Player player, PlayerData data, MoveContext ctx) {
        if (!shouldCheck(player)) return;

        boolean exempt = player.getAllowFlight() || player.isGliding() || player.isRiptiding()
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)
                || player.hasPotionEffect(PotionEffectType.LEVITATION)
                || PlayerData.since(data.lastFlying, 2000)
                || PlayerData.since(data.lastSpecialMedium, 500)
                || ctx.specialMedium();

        if (exempt) {
            data.trackedFall = 0;
            data.spoofedThisFall = false;
            return;
        }

        double dy = ctx.deltaY();
        if (!ctx.nearGround()) {
            if (dy < 0) data.trackedFall -= dy;

            if (player.isOnGround() && dy < -0.1 && data.airTicks > 2) {
                double buffer = data.incrementBuffer("nofall", 1);
                if (buffer > bufferLimit && !data.spoofedThisFall) {
                    // Düşüş başına tek ihlal - lag kaynaklı tekil hatalar hemen ceza getirmesin
                    flag(player, 5, String.format("sahte zemin, düşüş %.1f", data.trackedFall));
                    data.spoofedThisFall = true;
                }
            } else {
                data.decreaseBuffer("nofall", 0.25);
            }
            return;
        }

        // Yere indi: sahte zemin tespit edildiyse hasarı kendimiz uygula
        if (data.spoofedThisFall && data.trackedFall > 3.5 && !ctx.bounce()) {
            double damage = Math.floor(data.trackedFall - 3.0);
            if (damage > 0) player.damage(damage);
        }
        data.trackedFall = 0;
        data.spoofedThisFall = false;
        data.resetBuffer("nofall");
    }
}
