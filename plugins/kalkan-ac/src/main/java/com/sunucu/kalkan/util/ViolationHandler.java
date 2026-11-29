package com.sunucu.kalkan.util;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.data.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Level;

/** İhlalleri toplar, yetkililere uyarı yollar, log tutar ve cezaları uygular. */
public final class ViolationHandler {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final KalkanAC plugin;
    private BufferedWriter logWriter;
    private String prefix;
    private String format;
    private long cooldown;

    public ViolationHandler(KalkanAC plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        close();
        prefix = plugin.getConfig().getString("prefix", "&8[&cKalkan&8] &7");
        format = plugin.getConfig().getString("alerts.format",
                "&c%player% &7şüpheli: &f%check% &8(&e%detail%&8) &7VL: &c%vl%");
        cooldown = plugin.getConfig().getLong("alerts.cooldown-ms", 1000);
        if (plugin.getConfig().getBoolean("alerts.log-to-file", true)) {
            try {
                Path dir = plugin.getDataFolder().toPath();
                Files.createDirectories(dir);
                logWriter = Files.newBufferedWriter(dir.resolve("violations.log"), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING, "violations.log açılamadı", e);
            }
        }
    }

    public void handle(Player player, Check check, double amount, String detail) {
        PlayerData data = plugin.data().get(player);
        double vl = data.addViolation(check.name(), amount);
        String vlText = String.format("%.1f", vl);

        if (data.canAlert(check.name(), cooldown)) {
            Component msg = LEGACY.deserialize(prefix + format
                    .replace("%player%", player.getName())
                    .replace("%check%", check.name())
                    .replace("%detail%", detail)
                    .replace("%vl%", vlText));
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (staff.hasPermission("kalkan.alerts") && plugin.data().get(staff).alerts) {
                    staff.sendMessage(msg);
                }
            }
            plugin.getComponentLogger().info(msg);
        }
        log(player, check, detail, vlText);

        double punishVl = plugin.getConfig().getDouble("checks." + check.configKey() + ".punish-vl", -1);
        if (punishVl > 0 && vl >= punishVl) {
            String command = plugin.getConfig().getString("checks." + check.configKey() + ".punish-command", "");
            data.resetViolations();
            if (command != null && !command.isBlank()) {
                String finalCmd = command
                        .replace("%player%", player.getName())
                        .replace("%check%", check.name())
                        .replace("%vl%", vlText);
                log(player, check, "CEZA: " + finalCmd, vlText);
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), finalCmd);
            }
        }
    }

    private void log(Player player, Check check, String detail, String vl) {
        if (logWriter == null) return;
        try {
            logWriter.write("[" + LocalDateTime.now().format(TIME) + "] " + player.getName() + " (" + player.getUniqueId()
                    + ") " + check.name() + " vl=" + vl + " ping=" + player.getPing() + " | " + detail);
            logWriter.newLine();
            logWriter.flush();
        } catch (IOException ignored) {
        }
    }

    public void close() {
        if (logWriter != null) {
            try {
                logWriter.close();
            } catch (IOException ignored) {
            }
            logWriter = null;
        }
    }
}
