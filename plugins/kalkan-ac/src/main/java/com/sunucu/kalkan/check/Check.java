package com.sunucu.kalkan.check;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.data.PlayerData;
import org.bukkit.GameMode;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.entity.Player;

/** Tüm kontrollerin ortak tabanı. */
public abstract class Check {

    protected final KalkanAC plugin;
    private final String name;
    private final String configKey;
    protected final ConfigurationSection config;

    protected Check(KalkanAC plugin, String name, String configKey) {
        this.plugin = plugin;
        this.name = name;
        this.configKey = configKey;
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("checks." + configKey);
        this.config = section != null ? section : new MemoryConfiguration();
    }

    public String name() {
        return name;
    }

    public String configKey() {
        return configKey;
    }

    public boolean enabled() {
        return config.getBoolean("enabled", true);
    }

    /** Kontrolün bu oyuncuya uygulanıp uygulanmayacağı. */
    protected boolean shouldCheck(Player player) {
        if (!enabled()) return false;
        if (player.hasPermission("kalkan.bypass")) return false;
        GameMode mode = player.getGameMode();
        return mode != GameMode.CREATIVE && mode != GameMode.SPECTATOR;
    }

    protected PlayerData data(Player player) {
        return plugin.data().get(player);
    }

    /**
     * Bir ihlal kaydeder.
     *
     * @param vl     eklenecek ihlal puanı
     * @param detail uyarıda gösterilecek kısa açıklama
     */
    protected void flag(Player player, double vl, String detail) {
        plugin.violations().handle(player, this, vl, detail);
    }
}
