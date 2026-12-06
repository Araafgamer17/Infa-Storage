package net.araafgamer17.infa_storage;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.SmithItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class StorageListener implements Listener {

    private final InfaStoragePlugin plugin;
    private final NetworkManager networkManager;
    private final Map<UUID, Location> lastOpenedController = new ConcurrentHashMap<>();

    public StorageListener(InfaStoragePlugin plugin, NetworkManager networkManager) {
        this.plugin = plugin;
        this.networkManager = networkManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (plugin.getRecipeRegistry() != null) {
            player.discoverRecipes(plugin.getRecipeRegistry().getAllRecipeKeys());
        }
    }

    @EventHandler
    public void onSmith(SmithItemEvent event) {
        ItemStack base = event.getInventory().getInputEquipment();
        if (base == null || !base.hasItemMeta()) return;
        String type = base.getItemMeta().getPersistentDataContainer()
            .get(plugin.getItemTypeKey(), PersistentDataType.STRING);
        if (!"disk_2048".equals(type)) return;

        NetworkManager.DiskSlot slot = networkManager.createSlotFromDiskItem(base, 2048);
        NetworkManager.DiskSlot upgraded = new NetworkManager.DiskSlot(4096);
        upgraded.getItems().putAll(slot.getItems());

        ItemStack result = networkManager.buildDiskItemFromSlot(upgraded);
        event.getInventory().setResult(result);
        event.setResult(SmithItemEvent.Result.ALLOW);
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        ItemStack hand = event.getItemInHand();
        if (!hand.hasItemMeta()) return;
        String type = hand.getItemMeta().getPersistentDataContainer()
            .get(plugin.getItemTypeKey(), PersistentDataType.STRING);

        if ("controller".equals(type)) {
            var net = networkManager.createOrGetNetwork(event.getBlock().getLocation());
            plugin.getTextureHook().spawnControllerVisual(event.getBlock().getLocation(), plugin.createControllerItem());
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

            plugin.getTextureHook().clearDisplaysNear(block.getLocation());
            networkManager.removeNetwork(block.getLocation());
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        if (event.getPlayer().isSneaking()) return;

        Location loc = event.getClickedBlock().getLocation();
        var net = networkManager.getNetwork(loc);
        if (net != null) {
            event.setCancelled(true);
            if (!networkManager.isWithinRange(event.getPlayer(), loc)) {
                event.getPlayer().sendPlainMessage("Move within 4-5 blocks of the Storage Controller to open.");
                return;
            }
            lastOpenedController.put(event.getPlayer().getUniqueId(), loc);
            networkManager.openGrid(event.getPlayer(), loc);
        }
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!networkManager.isAwaitingSearch(player.getUniqueId())) return;

        event.setCancelled(true);
        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        Location controllerLoc = lastOpenedController.get(player.getUniqueId());

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (controllerLoc == null || !networkManager.isWithinRange(player, controllerLoc)) {
                networkManager.consumeSearchInput(player, "cancel");
                player.sendPlainMessage("Search cancelled: move within 4-5 blocks of the controller.");
                return;
            }
            networkManager.consumeSearchInput(player, plain);
            if (networkManager.getNetwork(controllerLoc) != null) {
                networkManager.openGrid(player, controllerLoc);
            }
        });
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

        if (!networkManager.isWithinRange(player, holder.getControllerLoc())) {
            player.closeInventory();
            player.sendPlainMessage("Move within 4-5 blocks of the Storage Controller.");
            return;
        }

        lastOpenedController.put(player.getUniqueId(), holder.getControllerLoc());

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

        int rawSlot = event.getRawSlot();

        if (rawSlot == 45) {
            int cur = networkManager.getPage(player.getUniqueId());
            if (cur > 0) {
                networkManager.setPage(player.getUniqueId(), cur - 1);
                networkManager.openGrid(player, holder.getControllerLoc());
            }
            return;
        }

        if (rawSlot == 51) {
            if (event.isRightClick()) {
                networkManager.setSearchQuery(player.getUniqueId(), "");
                networkManager.openGrid(player, holder.getControllerLoc());
            } else {
                networkManager.startSearchPrompt(player, holder.getControllerLoc());
            }
            return;
        }

        if (rawSlot == 52) {
            int cur = networkManager.getPage(player.getUniqueId());
            networkManager.setPage(player.getUniqueId(), cur + 1);
            networkManager.openGrid(player, holder.getControllerLoc());
            return;
        }

        if (rawSlot == 53) {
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

        if (rawSlot < 45) {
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