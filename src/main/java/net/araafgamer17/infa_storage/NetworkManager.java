package net.araafgamer17.infa_storage;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class NetworkManager {

    private final InfaStoragePlugin plugin;
    private final Map<String, StorageNetwork> networks = new HashMap<>();
    private final File saveFile;

    public NetworkManager(InfaStoragePlugin plugin) {
        this.plugin = plugin;
        this.saveFile = new File(plugin.getDataFolder(), "networks.yml");
    }

    public String toKey(Location loc) {
        return loc.getWorld().getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }

    public StorageNetwork createOrGetNetwork(Location loc) {
        return networks.computeIfAbsent(toKey(loc), k -> new StorageNetwork(4096));
    }

    public StorageNetwork getNetwork(Location loc) {
        return networks.get(toKey(loc));
    }

    public void removeNetwork(Location loc) {
        networks.remove(toKey(loc));
    }

    public void openGrid(Player player, Location controllerLoc) {
        StorageNetwork net = getNetwork(controllerLoc);
        if (net == null) return;

        GridHolder holder = new GridHolder(controllerLoc);
        Inventory gui = Bukkit.createInventory(holder, 54, Component.text(
            "Storage Grid (" + net.getTotalStored() + "/" + net.getCapacity() + ")"
        ));
        holder.setInventory(gui);

        int slot = 0;
        for (Map.Entry<ItemStack, Integer> entry : net.getItems().entrySet()) {
            if (slot >= 45) break;
            ItemStack display = entry.getKey().clone();
            int count = entry.getValue();
            display.setAmount(Math.min(display.getMaxStackSize(), count));
            display.editMeta(meta -> {
                List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
                lore.add(Component.text("Stored: " + count, NamedTextColor.GREEN));
                lore.add(Component.text("Left-click: Take stack | Right-click: Take 1", NamedTextColor.YELLOW));
                meta.lore(lore);
            });
            gui.setItem(slot++, display);
        }

        ItemStack filler = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE);
        filler.editMeta(m -> m.displayName(Component.empty()));
        for (int i = 45; i < 54; i++) {
            gui.setItem(i, filler);
        }

        ItemStack info = ItemStack.of(Material.NETHER_STAR);
        info.editMeta(m -> {
            m.displayName(Component.text("Network Status", NamedTextColor.AQUA));
            m.lore(List.of(
                Component.text("Used: " + net.getTotalStored() + " / " + net.getCapacity() + " items", NamedTextColor.GRAY),
                Component.text("Click items in your inventory to deposit", NamedTextColor.YELLOW),
                Component.text("Click with a Storage Disk to expand capacity", NamedTextColor.LIGHT_PURPLE)
            ));
        });
        gui.setItem(49, info);

        player.openInventory(gui);
    }

    public void saveNetworks() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create plugin data folder.");
        }
        YamlConfiguration config = new YamlConfiguration();
        for (Map.Entry<String, StorageNetwork> entry : networks.entrySet()) {
            String path = "networks." + entry.getKey();
            StorageNetwork net = entry.getValue();
            config.set(path + ".capacity", net.getCapacity());
            int idx = 0;
            for (Map.Entry<ItemStack, Integer> itemEntry : net.getItems().entrySet()) {
                config.set(path + ".items." + idx + ".stack", itemEntry.getKey());
                config.set(path + ".items." + idx + ".count", itemEntry.getValue());
                idx++;
            }
        }
        try {
            config.save(saveFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save networks.yml: " + e.getMessage());
        }
    }

    public void loadNetworks() {
        if (!saveFile.exists()) return;
        YamlConfiguration config = YamlConfiguration.loadConfiguration(saveFile);
        var section = config.getConfigurationSection("networks");
        if (section == null) return;

        for (String key : section.getKeys(false)) {
            int capacity = section.getInt(key + ".capacity", 4096);
            StorageNetwork net = new StorageNetwork(capacity);
            var itemsSec = section.getConfigurationSection(key + ".items");
            if (itemsSec != null) {
                for (String idx : itemsSec.getKeys(false)) {
                    ItemStack stack = itemsSec.getItemStack(idx + ".stack");
                    int count = itemsSec.getInt(idx + ".count");
                    if (stack != null && count > 0) {
                        net.insert(stack, count);
                    }
                }
            }
            networks.put(key, net);
        }
    }

    public static final class StorageNetwork {
        private int capacity;
        private final Map<ItemStack, Integer> items = new LinkedHashMap<>();

        public StorageNetwork(int capacity) {
            this.capacity = capacity;
        }

        public int getCapacity() { return capacity; }
        public void addCapacity(int extra) { this.capacity += extra; }
        public Map<ItemStack, Integer> getItems() { return items; }

        public int getTotalStored() {
            return items.values().stream().mapToInt(Integer::intValue).sum();
        }

        public int insert(ItemStack template, int amount) {
            int space = capacity - getTotalStored();
            int toAdd = Math.min(space, amount);
            if (toAdd <= 0) return 0;

            ItemStack key = template.asOne();
            items.merge(key, toAdd, Integer::sum);
            return toAdd;
        }

        public ItemStack extract(ItemStack template, int amount) {
            ItemStack key = template.asOne();
            Integer current = items.get(key);
            if (current == null || current <= 0) return null;

            int toTake = Math.min(current, amount);
            if (current - toTake <= 0) {
                items.remove(key);
            } else {
                items.put(key, current - toTake);
            }
            ItemStack result = key.clone();
            result.setAmount(toTake);
            return result;
        }
    }

    public static final class GridHolder implements InventoryHolder {
        private final Location controllerLoc;
        private Inventory inventory;

        public GridHolder(Location controllerLoc) { this.controllerLoc = controllerLoc; }
        public Location getControllerLoc() { return controllerLoc; }
        public void setInventory(Inventory inventory) { this.inventory = inventory; }
        @Override public Inventory getInventory() { return inventory; }
    }
}