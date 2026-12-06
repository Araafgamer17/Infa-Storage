package net.araafgamer17.infa_storage;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class TextureHook {

    private final InfaStoragePlugin plugin;

    public TextureHook(InfaStoragePlugin plugin) {
        this.plugin = plugin;
    }

    public void applyItemVisual(ItemStack item, String visualId) {
        if (item == null) return;
        NamespacedKey key = new NamespacedKey(plugin, "visual_id");
        item.editMeta(meta -> meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, visualId));
    }

    public String getVisualId(ItemMeta meta) {
        if (meta == null) return null;
        NamespacedKey key = new NamespacedKey(plugin, "visual_id");
        return meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    public TextDisplay spawnOrUpdateStatusDisplay(Location blockLoc, Component text) {
        if (blockLoc == null || blockLoc.getWorld() == null) return null;
        Location above = blockLoc.clone().add(0.5, 1.35, 0.5);
        for (TextDisplay existing : above.getWorld().getEntitiesByClass(TextDisplay.class)) {
            if (existing.getLocation().distanceSquared(above) < 0.25) {
                existing.text(text);
                return existing;
            }
        }
        return above.getWorld().spawn(above, TextDisplay.class, display -> {
            display.text(text);
            display.setBillboard(Display.Billboard.CENTER);
            display.setSeeThrough(false);
        });
    }

    public ItemDisplay spawnDiskPreview(Location blockLoc, ItemStack diskItem) {
        if (blockLoc == null || blockLoc.getWorld() == null) return null;
        Location at = blockLoc.clone().add(0.5, 0.75, 0.5);
        return at.getWorld().spawn(at, ItemDisplay.class, display -> {
            display.setItemStack(diskItem);
            display.setBillboard(Display.Billboard.FIXED);
        });
    }

    public void clearDisplaysNear(Location blockLoc) {
        if (blockLoc == null || blockLoc.getWorld() == null) return;
        Location center = blockLoc.clone().add(0.5, 1.0, 0.5);
        center.getWorld().getEntitiesByClass(TextDisplay.class).stream()
            .filter(e -> e.getLocation().distanceSquared(center) < 2.25)
            .forEach(TextDisplay::remove);
        center.getWorld().getEntitiesByClass(ItemDisplay.class).stream()
            .filter(e -> e.getLocation().distanceSquared(center) < 2.25)
            .forEach(ItemDisplay::remove);
    }
}