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
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

public final class TextureHook {

    private final InfaStoragePlugin plugin;

    public TextureHook(InfaStoragePlugin plugin) {
        this.plugin = plugin;
    }

    public void applyItemVisual(ItemStack item, String visualId) {
        if (item == null) return;
        NamespacedKey visualKey = new NamespacedKey(plugin, "visual_id");
        NamespacedKey modelKey = new NamespacedKey("infastorage", visualId);
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(visualKey, PersistentDataType.STRING, visualId);
            meta.setItemModel(modelKey);
        });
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

    public ItemDisplay spawnControllerVisual(Location blockLoc, ItemStack controllerItem) {
        if (blockLoc == null || blockLoc.getWorld() == null || controllerItem == null) return null;
        Location center = blockLoc.clone().add(0.5, 0.5, 0.5);
        for (ItemDisplay existing : center.getWorld().getEntitiesByClass(ItemDisplay.class)) {
            if (existing.getLocation().distanceSquared(center) < 0.25) {
                existing.setItemStack(controllerItem);
                return existing;
            }
        }
        return center.getWorld().spawn(center, ItemDisplay.class, display -> {
            display.setItemStack(controllerItem);
            display.setBillboard(Display.Billboard.FIXED);
            display.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f),
                new AxisAngle4f(),
                new Vector3f(1.01f, 1.01f, 1.01f),
                new AxisAngle4f()
            ));
        });
    }

    public ItemDisplay spawnDiskPreview(Location blockLoc, ItemStack diskItem) {
        if (blockLoc == null || blockLoc.getWorld() == null || diskItem == null) return null;
        Location at = blockLoc.clone().add(0.5, 0.72, 0.5);
        for (ItemDisplay existing : at.getWorld().getEntitiesByClass(ItemDisplay.class)) {
            if (existing.getLocation().distanceSquared(at) < 0.25) {
                existing.setItemStack(diskItem);
                return existing;
            }
        }
        return at.getWorld().spawn(at, ItemDisplay.class, display -> {
            display.setItemStack(diskItem);
            display.setBillboard(Display.Billboard.FIXED);
            display.setTransformation(new Transformation(
                new Vector3f(0f, 0.35f, 0f),
                new AxisAngle4f(),
                new Vector3f(0.45f, 0.45f, 0.45f),
                new AxisAngle4f()
            ));
        });
    }

    public void clearDisplaysNear(Location blockLoc) {
        if (blockLoc == null || blockLoc.getWorld() == null) return;
        Location center = blockLoc.clone().add(0.5, 0.75, 0.5);
        center.getWorld().getEntitiesByClass(TextDisplay.class).stream()
            .filter(e -> e.getLocation().distanceSquared(center) < 2.25)
            .forEach(TextDisplay::remove);
        center.getWorld().getEntitiesByClass(ItemDisplay.class).stream()
            .filter(e -> e.getLocation().distanceSquared(center) < 2.25)
            .forEach(ItemDisplay::remove);
    }
}