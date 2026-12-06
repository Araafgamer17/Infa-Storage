package net.araafgamer17.infa_storage;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class StorageListener implements Listener {

    private final InfaStoragePlugin plugin;
    private final NetworkManager networkManager;

    public StorageListener(InfaStoragePlugin plugin, NetworkManager networkManager) {
        this.plugin = plugin;
        this.networkManager = networkManager;
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        ItemStack hand = event.getItemInHand();
        if (!hand.hasItemMeta()) return;
        String type = hand.getItemMeta().getPersistentDataContainer()
            .get(plugin.getItemTypeKey(), PersistentDataType.STRING);

        if ("controller".equals(type)) {
            var net = networkManager.createOrGetNetwork(event.getBlock().getLocation());
            event.getPlayer().sendPlainMessage(
                "Storage Controller online (" + net.getCapacity() + " capacity, " + net.getDisks().size() + " disk)."
            );
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        var net = networkManager.getNetwork(block.getLocation());
        if (net != null) {
            event.setDropItems(false);
            block.getWorld().dropItemNaturally(block.getLocation(), plugin.createControllerItem());

            for (var disk : net.getDisks()) {
                ItemStack diskDrop = networkManager.buildDiskItemFromSlot(disk);
                block.getWorld().dropItemNaturally(block.getLocation(), diskDrop);
            }

            networkManager.removeNetwork(block.getLocation());
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        if (event.getPlayer().isSneaking()) return;

        var net = networkManager.getNetwork(event.getClickedBlock().getLocation());
        if (net != null) {
            event.setCancelled(true);
            networkManager.openGrid(event.getPlayer(), event.getClickedBlock().getLocation());
        }
    }

    @EventHandler
    public void onGridClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof NetworkManager.GridHolder holder)) return;
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;
        var net = networkManager.getNetwork(holder.getControllerLoc());
        if (net == null) {
            player.closeInventory();
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;

        if (event.getClickedInventory() == player.getInventory()) {
            String type = clicked.hasItemMeta()
                ? clicked.getItemMeta().getPersistentDataContainer().get(plugin.getItemTypeKey(), PersistentDataType.STRING)
                : null;

            if (type != null && type.startsWith("disk_")) {
                int cap = Integer.parseInt(type.substring(5));
                NetworkManager.DiskSlot slot = networkManager.createSlotFromDiskItem(clicked, cap);
                net.addDiskSlot(slot);
                clicked.setAmount(clicked.getAmount() - 1);
                networkManager.updateDisplay(holder.getControllerLoc(), net);
                player.sendPlainMessage("Inserted " + cap + " Storage Disk (" + slot.getStoredCount() + " items inside).");
                networkManager.openGrid(player, holder.getControllerLoc());
                return;
            }

            int inserted = net.insert(clicked, clicked.getAmount());
            if (inserted > 0) {
                clicked.setAmount(clicked.getAmount() - inserted);
                networkManager.updateDisplay(holder.getControllerLoc(), net);
                networkManager.openGrid(player, holder.getControllerLoc());
            }
            return;
        }

        if (event.getRawSlot() == 53) {
            NetworkManager.DiskSlot removed = net.removeLastDisk();
            if (removed == null) {
                player.sendPlainMessage("No disks installed in this controller.");
                return;
            }
            ItemStack ejectedDisk = networkManager.buildDiskItemFromSlot(removed);
            var leftovers = player.getInventory().addItem(ejectedDisk);
            leftovers.values().forEach(rem ->
                player.getWorld().dropItemNaturally(holder.getControllerLoc().clone().add(0.5, 1.0, 0.5), rem)
            );
            networkManager.updateDisplay(holder.getControllerLoc(), net);
            player.sendPlainMessage("Removed disk (" + removed.getStoredCount() + " items stored inside).");
            networkManager.openGrid(player, holder.getControllerLoc());
            return;
        }

        if (event.getRawSlot() < 45) {
            ItemStack cleanKey = clicked.clone();
            cleanKey.editMeta(meta -> {
                if (meta.hasLore()) {
                    List<Component> lore = new ArrayList<>(meta.lore());
                    if (lore.size() >= 2) {
                        lore.remove(lore.size() - 1);
                        lore.remove(lore.size() - 1);
                    }
                    meta.lore(lore.isEmpty() ? null : lore);
                }
            });

            int request = event.isRightClick() ? 1 : cleanKey.getMaxStackSize();
            ItemStack extracted = net.extract(cleanKey, request);
            if (extracted != null) {
                var leftovers = player.getInventory().addItem(extracted);
                leftovers.values().forEach(rem -> net.insert(rem, rem.getAmount()));
                networkManager.updateDisplay(holder.getControllerLoc(), net);
                networkManager.openGrid(player, holder.getControllerLoc());
            }
        }
    }
}