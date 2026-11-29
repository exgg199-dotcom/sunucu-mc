package com.sunucu.kalkan.command;

import com.sunucu.kalkan.KalkanAC;
import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.data.PlayerData;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class KalkanCommand implements TabExecutor {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private final KalkanAC plugin;

    public KalkanCommand(KalkanAC plugin) {
        this.plugin = plugin;
    }

    private void send(CommandSender to, String msg) {
        to.sendMessage(LEGACY.deserialize(plugin.getConfig().getString("prefix", "") + msg));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String[] args) {
        if (args.length == 0) {
            send(sender, "&f/" + label + " alerts &7- uyarıları aç/kapat");
            send(sender, "&f/" + label + " info <oyuncu> &7- ihlal seviyeleri");
            send(sender, "&f/" + label + " reset <oyuncu> &7- ihlalleri sıfırla");
            send(sender, "&f/" + label + " checks &7- kontrol listesi");
            send(sender, "&f/" + label + " reload &7- ayarları yeniden yükle");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "alerts" -> {
                if (!(sender instanceof Player player)) {
                    send(sender, "&cSadece oyuncular.");
                    return true;
                }
                PlayerData data = plugin.data().get(player);
                data.alerts = !data.alerts;
                send(sender, "Uyarılar " + (data.alerts ? "&aaçık" : "&ckapalı"));
            }
            case "info", "reset" -> {
                if (args.length < 2) {
                    send(sender, "&cKullanım: /" + label + " " + args[0] + " <oyuncu>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    send(sender, "&cOyuncu çevrimiçi değil.");
                    return true;
                }
                PlayerData data = plugin.data().get(target);
                if (args[0].equalsIgnoreCase("reset")) {
                    data.resetViolations();
                    send(sender, "&a" + target.getName() + " ihlalleri sıfırlandı.");
                    return true;
                }
                send(sender, "&f" + target.getName() + " &7(ping " + target.getPing() + "ms, sürüm protokol "
                        + target.getProtocolVersion() + ")");
                if (data.violations().isEmpty()) {
                    send(sender, "&aTemiz - hiç ihlal yok.");
                } else {
                    for (Map.Entry<String, Double> e : data.violations().entrySet()) {
                        send(sender, " &8- &f" + e.getKey() + "&7: &c" + String.format("%.1f", e.getValue()));
                    }
                }
            }
            case "checks" -> {
                for (Check check : plugin.checks()) {
                    send(sender, " &8- &f" + check.name() + " " + (check.enabled() ? "&aaktif" : "&ckapalı"));
                }
            }
            case "reload" -> {
                plugin.reload();
                send(sender, "&aAyarlar yeniden yüklendi.");
            }
            default -> send(sender, "&cBilinmeyen alt komut.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                                      @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("alerts", "info", "reset", "checks", "reload")) {
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("info") || args[0].equalsIgnoreCase("reset"))) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) out.add(p.getName());
            }
        }
        return out;
    }
}
