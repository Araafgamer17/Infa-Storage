package net.araafgamer17.infa_storage;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class StorageListener implements Listener {

    private final InfaStoragePlugin plugin;
    private final NetworkManager networkManager;

    public StorageListener(InfaStoragePlugin plugin, NetworkManager networkManager) {
        this.plugin = plugin;
        this.networkManager = networkManager;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tickSearchRange, 20L, 20L);
    }

    private void tickSearchRange() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            if (!networkManager.isAwaitingSearch(id)) continue;
            // Cancel if player has no nearby controller in range
            boolean nearAny = false;
            for (var world : Bukkit.getWorlds()) {
                if (!world.equals(player.getWorld())) continue;
                Location pLoc = player.getLocation();
                for (int dx = -6; dx <= 6 && !nearAny; dx++) {
                    for (int dy = -6; dy <= 6 && !nearAny; dy++) {
                        for (int dz = -6; dz <= 6; dz++) {
                            Location check = new Location(
                                world,
                                pLoc.getBlockX() + dx,
                                pLoc.getBlockY() + dy,
                                pLoc.getBlockZ() + dz
                            );
                            if (networkManager.getNetwork(check) != null && networkManager.isWithinRange(player, check)) {
                                nearAny = true;
                                break;
                            }
                        }
                    }
                }
            }
            if (!nearAny) {
                networkManager.consumeSearchInput(player, "cancel");
            }
        }
    }

    private boolean isControllerBlock(Block block) {
        if (block == null || block.getType() != Material.LODESTONE) return false;
        return networkManager.getNetwork(block.getLocation()) != null;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        ItemStack hand = event.getItemInHand();
        if (!hand.hasItemMeta()) return;
        String type = hand.getItemMeta().getPersistentDataContainer()
            .get(plugin.getItemTypeKey(), PersistentDataType.STRING);
        if (!"controller".equals(type)) return;

        Block placed = event.getBlockPlaced();
        placed.setType(Material.LODESTONE);
        Location loc = placed.getLocation();
        networkManager.createOrGetNetwork(loc);
        event.getPlayer().sendMessage(Component.text("Storage Controller online.", NamedTextColor.GREEN));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (!isControllerBlock(block)) return;

        event.setDropItems(false);
        Location loc = block.getLocation();
        NetworkManager.StorageNetwork net = networkManager.getNetwork(loc);
        if (net != null) {
            for (NetworkManager.DiskSlot slot : net.getDisks()) {
                ItemStack diskItem = networkManager.buildDiskItemFromSlot(slot);
                block.getWorld().dropItemNaturally(loc.clone().add(0.5, 0.5, 0.5), diskItem);
            }
            block.getWorld().dropItemNaturally(loc.clone().add(0.5, 0.5, 0.5), plugin.createControllerItem());
        }
        networkManager.removeNetwork(loc);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Block clicked = event.getClickedBlock();
        if (clicked == null || !isControllerBlock(clicked)) return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        Location loc = clicked.getLocation();
        if (!networkManager.isWithinRange(player, loc)) {
            player.sendMessage(Component.text(
                "Move within 4-5 blocks of the Storage Controller.",
                NamedTextColor.RED
            ));
            return;
        }
        networkManager.openGrid(player, loc);
    }

    @EventHandler(ignoreCancelled = true)
    public void onGridClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof NetworkManager.GridHolder holder)) return;

        event.setCancelled(true);
        Location loc = holder.getControllerLoc();
        if (!networkManager.isWithinRange(player, loc)) {
            player.closeInventory();
            player.sendMessage(Component.text("Moved out of range of Storage Controller.", NamedTextColor.RED));
            return;
        }

        NetworkManager.StorageNetwork net = networkManager.getNetwork(loc);
        if (net == null) return;

        int rawSlot = event.getRawSlot();
        int topSize = event.getView().getTopInventory().getSize();

        // Clicking top grid slots (0..53)
        if (rawSlot >= 0 && rawSlot < topSize) {
            if (rawSlot < 45) {
                ItemStack clicked = event.getCurrentItem();
                if (clicked == null || clicked.getType() == Material.AIR) return;

                // Reconstruct clean item without appended lore lines if needed
                ItemStack template = clicked.clone();
                template.editMeta(meta -> {
                    List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
                    if (lore.size() >= 2) {
                        lore.remove(lore.size() - 1);
                        lore.remove(lore.size() - 1);
                    }
                    meta.lore(lore.isEmpty() ? null : lore);
                });

                int want = event.isRightClick() ? 1 : Math.min(template.getMaxStackSize(), 64);
                ItemStack extracted = net.extract(template, want);
                if (extracted != null) {
                    HashMapOverflow(player, extracted);
                    networkManager.updateDisplay(loc, net);
                    networkManager.openGrid(player, loc);
                }
                return;
            }

            if (rawSlot == 45) {
                networkManager.setPage(player.getUniqueId(), networkManager.getPage(player.getUniqueId()) - 1);
                networkManager.openGrid(player, loc);
                return;
            }
            if (rawSlot == 47) {
                plugin.getCraftingTerminalManager().openCraftingMenu(player, loc, 0);
                return;
            }
            if (rawSlot == 48) {
                networkManager.openDiskMenu(player, loc);
                return;
            }
            if (rawSlot == 51) {
                if (event.getClick() == ClickType.RIGHT) {
                    networkManager.setSearchQuery(player.getUniqueId(), "");
                    networkManager.openGrid(player, loc);
                } else {
                    networkManager.startSearchPrompt(player, loc);
                }
                return;
            }
            if (rawSlot == 53) {
                networkManager.setPage(player.getUniqueId(), networkManager.getPage(player.getUniqueId()) + 1);
                networkManager.openGrid(player, loc);
            }
            return;
        }

        // Clicking player's bottom inventory while Grid is open -> deposit items (never eject disks from grid)
        ItemStack invItem = event.getCurrentItem();
        if (invItem == null || invItem.getType() == Material.AIR) return;

        String itemType = null;
        if (invItem.hasItemMeta()) {
            itemType = invItem.getItemMeta().getPersistentDataContainer()
                .get(plugin.getItemTypeKey(), PersistentDataType.STRING);
        }
        if (itemType != null && itemType.startsWith("disk_")) {
            player.sendMessage(Component.text(
                "Open the Disk Slots Menu (slot 48) to insert or remove disks.",
                NamedTextColor.YELLOW
            ));
            return;
        }

        int amountToMove = event.isShiftClick() ? invItem.getAmount() : Math.min(invItem.getAmount(), event.isRightClick() ? 1 : invItem.getAmount());
        int inserted = net.insert(invItem, amountToMove);
        if (inserted > 0) {
            int left = invItem.getAmount() - inserted;
            if (left <= 0) {
                event.setCurrentItem(null);
            } else {
                invItem.setAmount(left);
            }
            networkManager.updateDisplay(loc, net);
            networkManager.openGrid(player, loc);
        } else {
            player.sendMessage(Component.text("Not enough disk capacity in network.", NamedTextColor.RED));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDiskMenuClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof NetworkManager.DiskHolder holder)) return;

        event.setCancelled(true);
        Location loc = holder.getControllerLoc();
        if (!networkManager.isWithinRange(player, loc)) {
            player.closeInventory();
            player.sendMessage(Component.text("Moved out of range of Storage Controller.", NamedTextColor.RED));
            return;
        }

        NetworkManager.StorageNetwork net = networkManager.getNetwork(loc);
        if (net == null) return;

        int rawSlot = event.getRawSlot();
        int topSize = event.getView().getTopInventory().getSize();

        if (rawSlot >= 0 && rawSlot < topSize) {
            // Back to Grid button
            if (rawSlot == 22) {
                player.setItemOnCursor(null);
                networkManager.openGrid(player, loc);
                return;
            }

            // Hopper button (slot 26): move cursor disk into player inventory
            if (rawSlot == 26) {
                ItemStack cursor = event.getCursor();
                if (cursor == null || cursor.getType() == Material.AIR) {
                    player.sendMessage(Component.text(
                        "Click a disk in slots 1-10 first, then click the Hopper to place it in your inventory.",
                        NamedTextColor.YELLOW
                    ));
                    return;
                }
                player.setItemOnCursor(null);
                HashMapOverflow(player, cursor);
                player.sendMessage(Component.text("Moved disk to your inventory.", NamedTextColor.GREEN));
                networkManager.openDiskMenu(player, loc);
                return;
            }

            // Disk slots 0..9
            if (rawSlot >= 0 && rawSlot < NetworkManager.StorageNetwork.MAX_DISKS) {
                List<NetworkManager.DiskSlot> disks = net.getDisks();
                ItemStack cursor = event.getCursor();

                // Filled slot -> pick disk onto cursor
                if (rawSlot < disks.size()) {
                    if (cursor != null && cursor.getType() != Material.AIR) {
                        player.sendMessage(Component.text(
                            "Clear your cursor first (or click the Hopper in slot 26) before taking a disk.",
                            NamedTextColor.RED
                        ));
                        return;
                    }
                    NetworkManager.DiskSlot removed = net.removeDiskAt(rawSlot);
                    if (removed != null) {
                        player.setItemOnCursor(networkManager.buildDiskItemFromSlot(removed));
                        networkManager.updateDisplay(loc, net);
                        player.sendMessage(Component.text(
                            "Removed disk from Slot #" + (rawSlot + 1) + " (" + net.getDisks().size() + "/" + NetworkManager.StorageNetwork.MAX_DISKS + ").",
                            NamedTextColor.YELLOW
                        ));
                        networkManager.openDiskMenu(player, loc);
                    }
                    return;
                }

                // Empty slot -> if cursor holds a storage disk, insert it
                if (cursor != null && cursor.getType() != Material.AIR && cursor.hasItemMeta()) {
                    String type = cursor.getItemMeta().getPersistentDataContainer()
                        .get(plugin.getItemTypeKey(), PersistentDataType.STRING);
                    if (type != null && type.startsWith("disk_")) {
                        if (net.isFullOfDisks()) {
                            player.sendMessage(Component.text(
                                "Controller is full (" + NetworkManager.StorageNetwork.MAX_DISKS + "/" + NetworkManager.StorageNetwork.MAX_DISKS + " disks).",
                                NamedTextColor.RED
                            ));
                            return;
                        }
                        int cap = Integer.parseInt(type.substring(5));
                        NetworkManager.DiskSlot slotObj = networkManager.createSlotFromDiskItem(cursor, cap);
                        if (net.addDiskSlot(slotObj)) {
                            int left = cursor.getAmount() - 1;
                            player.setItemOnCursor(left <= 0 ? null : cursor.asQuantity(left));
                            networkManager.updateDisplay(loc, net);
                            player.sendMessage(Component.text(
                                "Inserted " + cap + " Disk (" + net.getDisks().size() + "/" + NetworkManager.StorageNetwork.MAX_DISKS + ").",
                                NamedTextColor.GREEN
                            ));
                            networkManager.openDiskMenu(player, loc);
                        }
                    }
                }
            }
            return;
        }

        // Clicking a storage disk in player's own inventory while in Disk Slots Menu -> insert into network
        ItemStack invItem = event.getCurrentItem();
        if (invItem == null || invItem.getType() == Material.AIR || !invItem.hasItemMeta()) return;
        String type = invItem.getItemMeta().getPersistentDataContainer()
            .get(plugin.getItemTypeKey(), PersistentDataType.STRING);
        if (type != null && type.startsWith("disk_")) {
            if (net.isFullOfDisks()) {
                player.sendMessage(Component.text(
                    "Controller is full (" + NetworkManager.StorageNetwork.MAX_DISKS + "/" + NetworkManager.StorageNetwork.MAX_DISKS + " disks).",
                    NamedTextColor.RED
                ));
                return;
            }
            int cap = Integer.parseInt(type.substring(5));
            NetworkManager.DiskSlot slotObj = networkManager.createSlotFromDiskItem(invItem, cap);
            if (net.addDiskSlot(slotObj)) {
                int left = invItem.getAmount() - 1;
                if (left <= 0) {
                    event.setCurrentItem(null);
                } else {
                    invItem.setAmount(left);
                }
                networkManager.updateDisplay(loc, net);
                player.sendMessage(Component.text(
                    "Inserted " + cap + " Disk (" + net.getDisks().size() + "/" + NetworkManager.StorageNetwork.MAX_DISKS + ").",
                    NamedTextColor.GREEN
                ));
                networkManager.openDiskMenu(player, loc);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof NetworkManager.GridHolder
            || event.getInventory().getHolder() instanceof NetworkManager.DiskHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onAsyncChat(AsyncChatEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        if (!networkManager.isAwaitingSearch(id)) return;
        event.setCancelled(true);
        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) {
                networkManager.consumeSearchInput(player, plain);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        networkManager.consumeSearchInput(event.getPlayer(), "cancel");
    }

    private void HashMapOverflow(Player player, ItemStack stack) {
        var overflow = player.getInventory().addItem(stack);
        for (ItemStack drop : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
    }
}