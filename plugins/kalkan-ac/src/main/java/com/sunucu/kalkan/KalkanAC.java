package com.sunucu.kalkan;

import com.sunucu.kalkan.check.Check;
import com.sunucu.kalkan.check.combat.AutoClickerCheck;
import com.sunucu.kalkan.check.combat.KillAuraCheck;
import com.sunucu.kalkan.check.combat.ReachCheck;
import com.sunucu.kalkan.check.movement.FlyCheck;
import com.sunucu.kalkan.check.movement.NoFallCheck;
import com.sunucu.kalkan.check.movement.SpeedCheck;
import com.sunucu.kalkan.check.world.FastBreakCheck;
import com.sunucu.kalkan.check.world.FastPlaceCheck;
import com.sunucu.kalkan.command.KalkanCommand;
import com.sunucu.kalkan.data.DataManager;
import com.sunucu.kalkan.listener.ExemptListener;
import com.sunucu.kalkan.listener.MovementListener;
import com.sunucu.kalkan.util.ViolationHandler;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class KalkanAC extends JavaPlugin {

    private DataManager dataManager;
    private ViolationHandler violationHandler;
    private final List<Check> checks = new ArrayList<>();
    private BukkitTask decayTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        dataManager = new DataManager();
        violationHandler = new ViolationHandler(this);

        loadChecks();

        PluginCommand cmd = getCommand("kalkan");
        if (cmd != null) {
            KalkanCommand executor = new KalkanCommand(this);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        getLogger().info("KalkanAC aktif - " + checks.size() + " kontrol yüklendi.");
    }

    @Override
    public void onDisable() {
        if (decayTask != null) decayTask.cancel();
        violationHandler.close();
    }

    /** Kontrolleri ve dinleyicileri (yeniden) kaydeder. /kalkan reload da bunu kullanır. */
    public void loadChecks() {
        HandlerList.unregisterAll(this);
        if (decayTask != null) decayTask.cancel();
        checks.clear();

        SpeedCheck speed = new SpeedCheck(this);
        FlyCheck fly = new FlyCheck(this);
        NoFallCheck noFall = new NoFallCheck(this);

        checks.add(speed);
        checks.add(fly);
        checks.add(noFall);
        checks.add(new ReachCheck(this));
        checks.add(new KillAuraCheck(this));
        checks.add(new AutoClickerCheck(this));
        checks.add(new FastPlaceCheck(this));
        checks.add(new FastBreakCheck(this));

        getServer().getPluginManager().registerEvents(new ExemptListener(this), this);
        getServer().getPluginManager().registerEvents(new MovementListener(this, speed, fly, noFall), this);
        for (Check check : checks) {
            if (check instanceof Listener listener) {
                getServer().getPluginManager().registerEvents(listener, this);
            }
        }

        long interval = Math.max(1, getConfig().getLong("decay.interval-seconds", 20)) * 20L;
        double amount = getConfig().getDouble("decay.amount", 1.0);
        decayTask = getServer().getScheduler().runTaskTimer(this,
                () -> dataManager.all().forEach(d -> d.decay(amount)), interval, interval);
    }

    public void reload() {
        reloadConfig();
        violationHandler.reload();
        loadChecks();
    }

    /** config.yml -> debug: true ise ayrıntılı hareket/saldırı logları yazılır (ayar yapmak için). */
    public boolean debug() {
        return getConfig().getBoolean("debug", false);
    }

    public DataManager data() {
        return dataManager;
    }

    public ViolationHandler violations() {
        return violationHandler;
    }

    public List<Check> checks() {
        return Collections.unmodifiableList(checks);
    }
}
