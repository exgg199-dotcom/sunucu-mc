package com.sunucu.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class SunucuCore extends JavaPlugin implements Listener {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final int SLOT_SMP = 11;
    private static final int SLOT_SKYBLOCK = 15;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        hookAuthMe();
    }

    private static Component color(String s) {
        return LEGACY.deserialize(s);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Bu komut sadece oyuncular içindir.");
            return true;
        }
        switch (command.getName().toLowerCase()) {
            case "smp" -> goSmp(player);
            case "skyblock" -> goSkyblock(player);
            case "menu" -> player.openInventory(new ModeMenu().getInventory());
            default -> {
                return false;
            }
        }
        return true;
    }

    private void goSmp(Player player) {
        World world = Bukkit.getWorld(getConfig().getString("smp-world", "world"));
        if (world == null) world = Bukkit.getWorlds().getFirst();
        player.teleportAsync(world.getSpawnLocation().add(0.5, 0, 0.5));
        player.sendMessage(color("&aSMP dünyasına ışınlanıyorsun..."));
    }

    private void goSkyblock(Player player) {
        if (Bukkit.getPluginManager().getPlugin("BentoBox") == null) {
            player.sendMessage(color("&cSkyblock şu anda kapalı (BentoBox yüklü değil)."));
            return;
        }
        player.performCommand(getConfig().getString("skyblock-command", "island go"));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        for (String line : getConfig().getStringList("welcome")) {
            player.sendMessage(color(line.replace("%player%", player.getName())));
        }
        claimOwnerIfFirst(player);
    }

    /**
     * Sunucuya giren ilk oyuncu sahip olur ve OP alır. Bu yalnızca bir kez olur:
     * sahip adı config.yml'ye yazılır ve özellik kendini kapatır.
     */
    private void claimOwnerIfFirst(Player player) {
        String owner = getConfig().getString("first-join-op.owner", "");
        if (owner == null || owner.isBlank()) {
            if (!getConfig().getBoolean("first-join-op.enabled", true)) return;
            getConfig().set("first-join-op.owner", player.getName());
            getConfig().set("first-join-op.enabled", false);
            saveConfig();
            getLogger().warning("Ilk giren oyuncu " + player.getName() + " sunucu sahibi olarak kaydedildi.");
            owner = player.getName();
            getServer().getScheduler().runTaskLater(this, () -> player.sendMessage(color(
                    "&6&l★ &eSunucuya ilk giren sensin, &6sunucu sahibi &esensin! "
                            + (authMeHooked ? "&f/register <şifre> <şifre> &eyazınca &aOP &everilecek."
                                            : "&aOP &everildi."))), 40L);
        }
        // AuthMe yoksa doğrudan OP ver; varsa şifreyle giriş yapınca (AuthMe LoginEvent) verilir.
        // (AuthMe giriş öncesi OP'yi geçici olarak alıp girişte geri yüklediği için beklemek gerekir.)
        if (!authMeHooked && owner.equalsIgnoreCase(player.getName())) giveOwnerOp(player);
    }

    private void giveOwnerOp(Player player) {
        String owner = getConfig().getString("first-join-op.owner", "");
        if (owner == null || !owner.equalsIgnoreCase(player.getName()) || player.isOp()) return;
        player.setOp(true);
        getLogger().warning("Sunucu sahibi " + player.getName() + " OP yapildi.");
        player.sendMessage(color("&a&l✔ &aSunucu sahibi olarak OP verildi!"));
    }

    private boolean authMeHooked;

    /** AuthMe'ye derleme bağımlılığı olmadan LoginEvent'ini dinler. */
    @SuppressWarnings("unchecked")
    private void hookAuthMe() {
        if (getServer().getPluginManager().getPlugin("AuthMe") == null) return;
        for (String name : new String[]{"fr.xephi.authme.events.LoginEvent", "fr.xephi.authme.events.RegisterEvent"}) {
            try {
                Class<? extends org.bukkit.event.Event> type =
                        (Class<? extends org.bukkit.event.Event>) Class.forName(name);
                java.lang.reflect.Method getPlayer = type.getMethod("getPlayer");
                getServer().getPluginManager().registerEvent(type, this, org.bukkit.event.EventPriority.MONITOR,
                        (listener, event) -> {
                            if (!type.isInstance(event)) return;
                            try {
                                Player p = (Player) getPlayer.invoke(event);
                                // AuthMe limbo durumunu geri yükledikten sonra çalışsın
                                getServer().getScheduler().runTaskLater(this, () -> giveOwnerOp(p), 10L);
                            } catch (ReflectiveOperationException ignored) {
                            }
                        }, this);
                authMeHooked = true;
            } catch (ReflectiveOperationException e) {
                getLogger().warning(name + " bulunamadi.");
            }
        }
        if (authMeHooked) {
            getLogger().info("AuthMe bulundu: sunucu sahibi şifreyle giriş yapınca OP alacak.");
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ModeMenu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getRawSlot() == SLOT_SMP) {
            player.closeInventory();
            goSmp(player);
        } else if (event.getRawSlot() == SLOT_SKYBLOCK) {
            player.closeInventory();
            goSkyblock(player);
        }
    }

    /** Basit mod seçim menüsü. */
    private static final class ModeMenu implements InventoryHolder {
        private final Inventory inventory;

        ModeMenu() {
            inventory = Bukkit.createInventory(this, 27, color("&8Mod Seç"));
            ItemStack filler = item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
            for (int i = 0; i < 27; i++) inventory.setItem(i, filler);
            inventory.setItem(SLOT_SMP, item(Material.GRASS_BLOCK, "&a&lSMP",
                    List.of("&7Arkadaşlarınla survival oyna", "&eTıkla ve ışınlan")));
            inventory.setItem(SLOT_SKYBLOCK, item(Material.OAK_SAPLING, "&b&lSKYBLOCK",
                    List.of("&7Gökyüzünde kendi adanı kur", "&eTıkla ve ışınlan")));
        }

        private static ItemStack item(Material material, String name, List<String> lore) {
            ItemStack stack = new ItemStack(material);
            ItemMeta meta = stack.getItemMeta();
            meta.displayName(color(name));
            meta.lore(lore.stream().map(SunucuCore::color).toList());
            stack.setItemMeta(meta);
            return stack;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }
}
