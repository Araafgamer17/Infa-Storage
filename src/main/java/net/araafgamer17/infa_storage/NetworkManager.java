package net.araafgamer17.infa_storage;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.Comparator;

public final class NetworkManager {

    private static final int ITEMS_PER_PAGE = 45;
    private static final double MAX_INTERACTION_RANGE = 5.0;

    private final InfaStoragePlugin plugin;
    private final Map<String, StorageNetwork> networks = new HashMap<>();
    private final Map<UUID, Integer> playerPages = new HashMap<>();
    private final Map<UUID, String> playerSearches = new HashMap<>();
    private final Set<UUID> awaitingSearchInput = new HashSet<>();
    private final File saveFile;

    public NetworkManager(InfaStoragePlugin plugin) {
        this.plugin = plugin;
        this.saveFile = new File(plugin.getDataFolder(), "networks.yml");
    }

    public String toKey(Location loc) {
        return loc.getWorld().getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }

    public boolean isWithinRange(Player player, Location controllerLoc) {
        if (player == null || controllerLoc == null || controllerLoc.getWorld() == null) return false;
        if (!player.getWorld().equals(controllerLoc.getWorld())) return false;
        Location center = controllerLoc.clone().add(0.5, 0.5, 0.5);
        return player.getLocation().distance(center) <= MAX_INTERACTION_RANGE;
    }

    public StorageNetwork createOrGetNetwork(Location loc) {
        StorageNetwork net = networks.computeIfAbsent(toKey(loc), k -> new StorageNetwork());
        updateDisplay(loc, net);
        return net;
    }

    public StorageNetwork getNetwork(Location loc) {
        return networks.get(toKey(loc));
    }

    public void removeNetwork(Location loc) {
        networks.remove(toKey(loc));
        plugin.getTextureHook().clearDisplaysNear(loc);
    }

    public int getPage(UUID playerId) {
        return playerPages.getOrDefault(playerId, 0);
    }

    public void setPage(UUID playerId, int page) {
        playerPages.put(playerId, Math.max(0, page));
    }

    public String getSearchQuery(UUID playerId) {
        return playerSearches.getOrDefault(playerId, "");
    }

    public void setSearchQuery(UUID playerId, String query) {
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            playerSearches.remove(playerId);
        } else {
            playerSearches.put(playerId, trimmed.toLowerCase(Locale.ROOT));
        }
        playerPages.put(playerId, 0);
    }

    public void startSearchPrompt(Player player, Location controllerLoc) {
        if (!isWithinRange(player, controllerLoc)) {
            player.sendMessage(Component.text(
                "Too far from Storage Controller (must be within 4-5 blocks).",
                NamedTextColor.RED
            ));
            return;
        }
        awaitingSearchInput.add(player.getUniqueId());
        player.closeInventory();
        player.sendMessage(Component.text(
            "Type a search term in chat within 5 blocks (or type 'clear' / 'cancel'):",
            NamedTextColor.AQUA
        ));
    }

    public boolean consumeSearchInput(Player player, String message) {
        UUID id = player.getUniqueId();
        if (!awaitingSearchInput.remove(id)) {
            return false;
        }
        String msg = message == null ? "" : message.trim();
        if (msg.equalsIgnoreCase("cancel")) {
            player.sendMessage(Component.text("Search cancelled.", NamedTextColor.GRAY));
        } else if (msg.equalsIgnoreCase("clear")) {
            setSearchQuery(id, "");
            player.sendMessage(Component.text("Search filter cleared.", NamedTextColor.YELLOW));
        } else {
            setSearchQuery(id, msg);
            player.sendMessage(Component.text("Filtering grid by: \"" + msg + "\"", NamedTextColor.GREEN));
        }
        return true;
    }

    public boolean isAwaitingSearch(UUID playerId) {
        return awaitingSearchInput.contains(playerId);
    }

    /**
     * Called once per second by StorageListener's scheduler. Auto-cancels any
     * pending search prompt for a player who has wandered out of range of the
     * controller they were searching, so they aren't left silently "stuck"
     * waiting for chat input.
     */
    public void tickSearchRangeCheck(Map<UUID, Location> lastOpenedController) {
        if (awaitingSearchInput.isEmpty()) return;
        Iterator<UUID> it = awaitingSearchInput.iterator();
        while (it.hasNext()) {
            UUID id = it.next();
            Player p = Bukkit.getPlayer(id);
            Location loc = lastOpenedController.get(id);
            if (p == null || loc == null || !isWithinRange(p, loc)) {
                it.remove();
                if (p != null) {
                    p.sendMessage(Component.text(
                        "Search cancelled: you moved too far from the Storage Controller.",
                        NamedTextColor.RED
                    ));
                }
            }
        }
    }

    public void updateDisplay(Location controllerLoc, StorageNetwork net) {
        if (controllerLoc == null || controllerLoc.getWorld() == null || net == null) return;
        plugin.getTextureHook().spawnControllerVisual(controllerLoc, plugin.createControllerItem());
        plugin.getTextureHook().spawnOrUpdateStatusDisplay(
            controllerLoc,
            Component.text(
                "Disks: " + net.getDisks().size() + "/" + StorageNetwork.MAX_DISKS
                    + " | Items: " + net.getTotalStored() + "/" + net.getCapacity(),
                NamedTextColor.AQUA
            )
        );
    }

    public ItemStack buildDiskItemFromSlot(DiskSlot slot) {
        ItemStack diskItem = plugin.createStorageDiskItem(slot.getCapacity());
        YamlConfiguration payload = new YamlConfiguration();
        payload.set("capacity", slot.getCapacity());
        int idx = 0;
        for (Map.Entry<ItemStack, Integer> entry : slot.getItems().entrySet()) {
            payload.set("items." + idx + ".stack", entry.getKey());
            payload.set("items." + idx + ".count", entry.getValue());
            idx++;
        }
        String serialized = payload.saveToString();

        diskItem.editMeta(meta -> {
            meta.getPersistentDataContainer().set(
                plugin.getDiskDataKey(),
                PersistentDataType.STRING,
                serialized
            );
            meta.lore(List.of(
                Component.text("Capacity: " + slot.getCapacity() + " items", NamedTextColor.GRAY),
                Component.text("Stored: " + slot.getStoredCount() + " / " + slot.getCapacity(), NamedTextColor.GREEN),
                Component.text("Click inside a Controller Grid to insert disk", NamedTextColor.YELLOW)
            ));
        });
        return diskItem;
    }

    public DiskSlot createSlotFromDiskItem(ItemStack diskItem, int fallbackCapacity) {
        DiskSlot slot = new DiskSlot(fallbackCapacity);
        if (diskItem == null || !diskItem.hasItemMeta()) return slot;

        String raw = diskItem.getItemMeta().getPersistentDataContainer()
            .get(plugin.getDiskDataKey(), PersistentDataType.STRING);
        if (raw == null || raw.isBlank()) return slot;

        YamlConfiguration payload = new YamlConfiguration();
        try {
            payload.loadFromString(raw);
        } catch (Exception ignored) {
            return slot;
        }

        int cap = payload.getInt("capacity", fallbackCapacity);
        DiskSlot loaded = new DiskSlot(cap);
        var itemsSec = payload.getConfigurationSection("items");
        if (itemsSec != null) {
            for (String idx : itemsSec.getKeys(false)) {
                ItemStack stack = itemsSec.getItemStack(idx + ".stack");
                int count = itemsSec.getInt(idx + ".count");
                if (stack != null && count > 0) {
                    loaded.getItems().put(stack.asOne(), count);
                }
            }
        }
        return loaded;
    }

    private boolean matchesFilter(ItemStack stack, String query) {
        if (query == null || query.isBlank()) return true;
        String matName = stack.getType().name().replace('_', ' ').toLowerCase(Locale.ROOT);
        if (matName.contains(query)) return true;

        if (stack.hasItemMeta() && stack.getItemMeta().hasDisplayName()) {
            String customName = PlainTextComponentSerializer.plainText()
                .serialize(stack.getItemMeta().displayName())
                .toLowerCase(Locale.ROOT);
            if (customName.contains(query)) return true;
        }
        return false;
    }

    public void openGrid(Player player, Location controllerLoc) {
        StorageNetwork net = getNetwork(controllerLoc);
        if (net == null) return;

        if (!isWithinRange(player, controllerLoc)) {
            player.sendMessage(Component.text(
                "Move within 4-5 blocks of the Storage Controller to use the grid.",
                NamedTextColor.RED
            ));
            return;
        }

        updateDisplay(controllerLoc, net);

        String filter = getSearchQuery(player.getUniqueId());
        List<Map.Entry<ItemStack, Integer>> filtered = net.getItems().entrySet().stream()
            .filter(e -> matchesFilter(e.getKey(), filter)).sorted(Comparator.comparingInt((Map.Entry<ItemStack, Integer> e) -> e.getValue()).reversed())
            .toList();

        int totalPages = Math.max(1, (int) Math.ceil((double) filtered.size() / ITEMS_PER_PAGE));
        int currentPage = Math.min(getPage(player.getUniqueId()), totalPages - 1);
        setPage(player.getUniqueId(), currentPage);

        String titleFilter = filter.isEmpty() ? "" : " [" + filter + "]";
        GridHolder holder = new GridHolder(controllerLoc);
        Inventory gui = Bukkit.createInventory(holder, 54, Component.text(
            "Grid (" + net.getTotalStored() + "/" + net.getCapacity() + ") P" + (currentPage + 1) + "/" + totalPages + titleFilter
        ));
        holder.setInventory(gui);

        int startIndex = currentPage * ITEMS_PER_PAGE;
        int endIndex = Math.min(filtered.size(), startIndex + ITEMS_PER_PAGE);

        int slot = 0;
        for (int i = startIndex; i < endIndex; i++) {
            Map.Entry<ItemStack, Integer> entry = filtered.get(i);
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

        ItemStack prevBtn = ItemStack.of(Material.ARROW);
        prevBtn.editMeta(m -> {
            m.displayName(Component.text("Previous Page", NamedTextColor.YELLOW));
            m.lore(List.of(Component.text("Page " + (currentPage + 1) + " of " + totalPages, NamedTextColor.GRAY)));
        });
        gui.setItem(45, prevBtn);

        ItemStack craftBtn = ItemStack.of(Material.CRAFTING_TABLE);
        craftBtn.editMeta(m -> {
            m.displayName(Component.text("Crafting Menu", NamedTextColor.GREEN));
            m.lore(List.of(
                Component.text("Open numbered crafting terminal", NamedTextColor.GRAY),
                Component.text("Craft items using network materials", NamedTextColor.YELLOW)
            ));
        });
        gui.setItem(47, craftBtn);

        ItemStack diskMenuBtn = ItemStack.of(Material.ENDER_CHEST);
        diskMenuBtn.editMeta(m -> {
            m.displayName(Component.text("Disk Slots Menu", NamedTextColor.AQUA));
            m.lore(List.of(
                Component.text("View slots: " + net.getDisks().size() + "/" + StorageNetwork.MAX_DISKS, NamedTextColor.GRAY),
                Component.text("Click to inspect disk capacity & slots", NamedTextColor.YELLOW)
            ));
        });
        gui.setItem(48, diskMenuBtn);

        ItemStack info = ItemStack.of(Material.NETHER_STAR);
        info.editMeta(m -> {
            m.displayName(Component.text("Network Status", NamedTextColor.AQUA));
            m.lore(List.of(
                Component.text("Used: " + net.getTotalStored() + " / " + net.getCapacity() + " items", NamedTextColor.GRAY),
                Component.text(
                    "Disks: " + net.getDisks().size() + "/" + StorageNetwork.MAX_DISKS + " | Energy: " + net.getEnergy(),
                    NamedTextColor.GOLD
                ),
                Component.text("Click items in your inventory to deposit", NamedTextColor.YELLOW),
                Component.text("Click with a Storage Disk to insert disk (max 10)", NamedTextColor.LIGHT_PURPLE)
            ));
        });
        gui.setItem(49, info);

        ItemStack searchBtn = ItemStack.of(Material.COMPASS);
        searchBtn.editMeta(m -> {
            m.displayName(Component.text("Search Items", NamedTextColor.GOLD));
            m.lore(List.of(
                Component.text("Filter: " + (filter.isEmpty() ? "None" : filter), NamedTextColor.AQUA),
                Component.text("Left-click: Type search (within 5m)", NamedTextColor.YELLOW),
                Component.text("Right-click: Clear search filter", NamedTextColor.GRAY)
            ));
        });
        gui.setItem(51, searchBtn);

        ItemStack nextBtn = ItemStack.of(Material.ARROW);
        nextBtn.editMeta(m -> {
            m.displayName(Component.text("Next Page", NamedTextColor.YELLOW));
            m.lore(List.of(Component.text("Page " + (currentPage + 1) + " of " + totalPages, NamedTextColor.GRAY)));
        });
        gui.setItem(53, nextBtn);

        

        player.openInventory(gui);
    }

    /**
     * Disk Slots Menu. Workflow:
     *  - Click a filled disk slot (0-9) to pick that disk up onto your cursor
     *    (it is removed from the network the moment you pick it up).
     *  - Click the Hopper button (slot 26) while holding a disk on your
     *    cursor to confirm ejecting it straight into your inventory.
     *  - Click an empty slot (0-9) with a disk from YOUR inventory to insert it.
     *  - Click "Back to Storage Grid" (slot 22) to return.
     */
    public void openDiskMenu(Player player, Location controllerLoc) {
        StorageNetwork net = getNetwork(controllerLoc);
        if (net == null) return;

        if (!isWithinRange(player, controllerLoc)) {
            player.sendMessage(Component.text(
                "Move within 4-5 blocks of the Storage Controller.",
                NamedTextColor.RED
            ));
            return;
        }

        DiskHolder holder = new DiskHolder(controllerLoc);
        Inventory gui = Bukkit.createInventory(
            holder,
            27,
            Component.text("Controller Disks (" + net.getDisks().size() + "/" + StorageNetwork.MAX_DISKS + ")")
        );
        holder.setInventory(gui);

        ItemStack pane = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE);
        pane.editMeta(m -> m.displayName(Component.empty()));
        for (int i = 0; i < 27; i++) {
            gui.setItem(i, pane);
        }

        List<DiskSlot> disks = net.getDisks();
        for (int i = 0; i < StorageNetwork.MAX_DISKS; i++) {
            final int slotNum = i + 1;
            if (i < disks.size()) {
                DiskSlot ds = disks.get(i);
                ItemStack icon = plugin.createStorageDiskItem(ds.getCapacity());
                icon.editMeta(m -> {
                    m.displayName(Component.text("Slot #" + slotNum + " - " + ds.getCapacity() + " Disk", NamedTextColor.AQUA));
                    m.lore(List.of(
                        Component.text("Stored: " + ds.getStoredCount() + " / " + ds.getCapacity(), NamedTextColor.GREEN),
                        Component.text("Click to pick up this disk", NamedTextColor.YELLOW),
                        Component.text("Then click the Hopper to eject to inventory", NamedTextColor.YELLOW)
                    ));
                });
                gui.setItem(i, icon);
            } else {
                ItemStack emptySlot = ItemStack.of(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
                emptySlot.editMeta(m -> {
                    m.displayName(Component.text("Slot #" + slotNum + " - Empty", NamedTextColor.GRAY));
                    m.lore(List.of(Component.text("Click a Storage Disk in your inventory to insert", NamedTextColor.YELLOW)));
                });
                gui.setItem(i, emptySlot);
            }
        }

        ItemStack back = ItemStack.of(Material.CHEST);
        back.editMeta(m -> m.displayName(Component.text("Back to Storage Grid", NamedTextColor.GREEN)));
        gui.setItem(22, back);

        ItemStack hopper = ItemStack.of(Material.HOPPER);
        hopper.editMeta(m -> {
            m.displayName(Component.text("Eject Held Disk", NamedTextColor.RED));
            m.lore(List.of(
                Component.text("Pick up a disk above, then click here", NamedTextColor.GRAY),
                Component.text("to move it into your inventory.", NamedTextColor.GRAY)
            ));
        });
        gui.setItem(26, hopper);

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
            config.set(path + ".energy", net.getEnergy());

            List<DiskSlot> disks = net.getDisks();
            int limit = Math.min(disks.size(), StorageNetwork.MAX_DISKS);
            for (int d = 0; d < limit; d++) {
                DiskSlot disk = disks.get(d);
                String diskPath = path + ".disks." + d;
                config.set(diskPath + ".capacity", disk.getCapacity());
                int idx = 0;
                for (Map.Entry<ItemStack, Integer> itemEntry : disk.getItems().entrySet()) {
                    config.set(diskPath + ".items." + idx + ".stack", itemEntry.getKey());
                    config.set(diskPath + ".items." + idx + ".count", itemEntry.getValue());
                    idx++;
                }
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
            StorageNetwork net = new StorageNetwork();
            net.getDisks().clear();
            net.setEnergy(section.getInt(key + ".energy", 10000));

            var disksSec = section.getConfigurationSection(key + ".disks");
            if (disksSec != null) {
                for (String dKey : disksSec.getKeys(false)) {
                    if (net.isFullOfDisks()) break;
                    int capacity = disksSec.getInt(dKey + ".capacity", 4096);
                    DiskSlot disk = new DiskSlot(capacity);
                    var itemsSec = disksSec.getConfigurationSection(dKey + ".items");
                    if (itemsSec != null) {
                        for (String idx : itemsSec.getKeys(false)) {
                            ItemStack stack = itemsSec.getItemStack(idx + ".stack");
                            int count = itemsSec.getInt(idx + ".count");
                            if (stack != null && count > 0) {
                                disk.getItems().put(stack.asOne(), count);
                            }
                        }
                    }
                    net.addDiskSlot(disk);
                }
            }

            networks.put(key, net);
        }
    }

    public static final class DiskSlot {
        private final int capacity;
        private final Map<ItemStack, Integer> items = new LinkedHashMap<>();

        public DiskSlot(int capacity) {
            this.capacity = capacity;
        }

        public int getCapacity() { return capacity; }
        public Map<ItemStack, Integer> getItems() { return items; }

        public int getStoredCount() {
            return items.values().stream().mapToInt(Integer::intValue).sum();
        }

        public int getFreeSpace() {
            return Math.max(0, capacity - getStoredCount());
        }
    }

    public static final class StorageNetwork {
        public static final int MAX_DISKS = 10;
        private final List<DiskSlot> disks = new ArrayList<>();
        private int energy = 10000;

        public StorageNetwork() {
        }

        public List<DiskSlot> getDisks() { return disks; }

        public boolean isFullOfDisks() {
            return disks.size() >= MAX_DISKS;
        }

        public boolean addDiskSlot(DiskSlot slot) {
            if (slot == null || isFullOfDisks()) return false;
            disks.add(slot);
            return true;
        }

        public DiskSlot removeLastDisk() {
            if (disks.isEmpty()) return null;
            return disks.remove(disks.size() - 1);
        }

        public DiskSlot removeDiskAt(int index) {
            if (index < 0 || index >= disks.size()) return null;
            return disks.remove(index);
        }

        public int getEnergy() { return energy; }
        public void setEnergy(int energy) { this.energy = Math.max(0, energy); }

        public int getCapacity() {
            return disks.stream().mapToInt(DiskSlot::getCapacity).sum();
        }

        public int getTotalStored() {
            return disks.stream().mapToInt(DiskSlot::getStoredCount).sum();
        }

        public Map<ItemStack, Integer> getItems() {
            Map<ItemStack, Integer> merged = new LinkedHashMap<>();
            for (DiskSlot disk : disks) {
                disk.getItems().forEach((k, v) -> merged.merge(k, v, Integer::sum));
            }
            return merged;
        }

        public int insert(ItemStack template, int amount) {
            int remaining = amount;
            int insertedTotal = 0;
            ItemStack key = template.asOne();

            for (DiskSlot disk : disks) {
                if (remaining <= 0) break;
                int space = disk.getFreeSpace();
                if (space <= 0) continue;
                int toAdd = Math.min(space, remaining);
                disk.getItems().merge(key, toAdd, Integer::sum);
                remaining -= toAdd;
                insertedTotal += toAdd;
            }
            return insertedTotal;
        }

        public ItemStack extract(ItemStack template, int amount) {
            ItemStack key = template.asOne();
            int needed = amount;
            int takenTotal = 0;

            for (DiskSlot disk : disks) {
                if (needed <= 0) break;
                Integer current = disk.getItems().get(key);
                if (current == null || current <= 0) continue;

                int toTake = Math.min(current, needed);
                if (current - toTake <= 0) {
                    disk.getItems().remove(key);
                } else {
                    disk.getItems().put(key, current - toTake);
                }
                needed -= toTake;
                takenTotal += toTake;
            }

            if (takenTotal <= 0) return null;
            ItemStack result = key.clone();
            result.setAmount(takenTotal);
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

    public static final class DiskHolder implements InventoryHolder {
        private final Location controllerLoc;
        private Inventory inventory;

        public DiskHolder(Location controllerLoc) { this.controllerLoc = controllerLoc; }
        public Location getControllerLoc() { return controllerLoc; }
        public void setInventory(Inventory inventory) { this.inventory = inventory; }
        @Override public Inventory getInventory() { return inventory; }
    }
}


