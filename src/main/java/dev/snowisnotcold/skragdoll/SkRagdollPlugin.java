package dev.snowisnotcold.skragdoll;

import ch.njol.skript.Skript;
import ch.njol.skript.SkriptAddon;
import ch.njol.skript.classes.ClassInfo;
import ch.njol.skript.classes.Changer;
import ch.njol.skript.classes.Changer.ChangeMode;
import ch.njol.skript.registrations.Classes;
import com.jme3.bullet.objects.PhysicsBody;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.logging.Level;

public final class SkRagdollPlugin extends JavaPlugin {

    private SkRagdollManager manager;

    @Override
    public void onEnable() {
        LogQuiet.apply();
        if (!loadNative()) {
            getLogger().severe("Could not load the bundled Bullet native library; disabling.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        // Loaded once per server start: skins are cached to disk so a fixed roster never
        // re-hits Mojang's API beyond this point (see SkinCache).
        SkinCache.load(this);

        saveDefaultConfig();
        Ragdoll.load(getConfig().getConfigurationSection("ragdoll"));

        // Ragdoll bodies are few and short-lived; never let Bullet put them to sleep mid-joint-solve.
        PhysicsBody.setDeactivationEnabled(false);

        manager = new SkRagdollManager();
        Bukkit.getScheduler().runTaskTimer(this, manager::tick, 1L, 1L);
        PackVisibility.register(this, manager);

        // So Skript's own "delete {_ragdoll}" works on the handle stored by "as %-object%".
        Classes.registerClass(new ClassInfo<>(Ragdoll.class, "ragdoll")
            .user("ragdolls?")
            .name("Ragdoll")
            .changer(new Changer<Ragdoll>() {
                @Override
                public Class<?>[] acceptChange(ChangeMode mode) {
                    return mode == ChangeMode.DELETE ? new Class<?>[0] : null;
                }

                @Override
                public void change(Ragdoll[] ragdolls, Object[] delta, ChangeMode mode) {
                    if (mode == ChangeMode.DELETE) {
                        for (Ragdoll r : ragdolls) {
                            manager.forget(r);
                            r.remove();
                        }
                    }
                }
            }));

        SkriptAddon addon = Skript.registerAddon(this);
        // Must happen synchronously here: Skript (a hard dependency, so already enabled by now)
        // only accepts syntax registration during the plugin-init phase - deferring this to a
        // scheduled task misses that window and silently drops every effect we register.
        try {
            addon.loadClasses("dev.snowisnotcold.skragdoll", "elements");
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Failed to register Skript syntax", ex);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            Ragdoll.load(getConfig().getConfigurationSection("ragdoll"));
            sender.sendMessage("SkRagdoll config reloaded.");
            return true;
        }
        sender.sendMessage("Usage: /skragdoll reload");
        return true;
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.shutdown();
        }
    }

    public SkRagdollManager manager() {
        return manager;
    }

    private boolean loadNative() {
        try {
            getDataFolder().mkdirs();
            File file = new File(getDataFolder(), "libbulletjme.so");
            try (InputStream in = getResource("libbulletjme.so")) {
                Files.copy(Objects.requireNonNull(in), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            System.load(file.getAbsolutePath());
            return true;
        } catch (Throwable t) {
            getLogger().severe("Native load failed: " + t);
            return false;
        }
    }
}
