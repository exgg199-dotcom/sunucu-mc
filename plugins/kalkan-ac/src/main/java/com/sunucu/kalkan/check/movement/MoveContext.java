package com.sunucu.kalkan.check.movement;

import org.bukkit.Location;

/** Tek bir hareket paketi için önceden hesaplanmış bilgiler. */
public record MoveContext(
        Location from,
        Location to,
        double deltaY,
        double horizontal,
        boolean nearGround,
        boolean fromNearGround,
        boolean specialMedium,
        boolean onIce,
        boolean bounce,
        boolean blockAbove,
        boolean highPing
) {
}
