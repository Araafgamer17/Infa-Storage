package net.araafgamer17.infa_storage;

import com.mojang.brigadier.Command;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class InfaStoragePlugin extends JavaPlugin {

    private NamespacedKey itemTypeKey;
    private NetworkManager networkManager;

    @Override
    public void onEnable() {
        this.itemTypeKey = new NamespacedKey(this, "rs_item_type");
        this.networkManager = new NetworkManager(this);
        this.networkManager.loadNetworks();

        getServer().getPluginManager().registerEvents(new StorageListener(this, networkManager), this);

        this.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(
                Commands.literal("infastorage")
                    .requires(src -> src.getSender().hasPermission("infastorage.admin"))
                    .then(Commands.literal("give")
                        .executes(ctx -> {
                            if (ctx.getSource().getExecutor() instanceof Player player) {
                                player.getInventory().addItem(
                                    createControllerItem(),
                                    createStorageDiskItem(4096)
                                );
                                player.sendPlainMessage("Given Storage Controller and 4k Storage Disk.");
                            }
                            return Command.SINGLE_SUCCESS;
                        }))
                    .build()
            );
        });
    }

    @Override
    public void onDisable() {
        if (networkManager != null) {
            networkManager.saveNetworks();
        }
    }

    public NamespacedKey getItemTypeKey() {
        return itemTypeKey;
    }

    public ItemStack createControllerItem() {
        ItemStack item = ItemStack.of(Material.LODESTONE);
        item.editMeta(meta -> {
            meta.displayName(Component.text("Storage Controller", NamedTextColor.AQUA));
            meta.lore(List.of(Component.text("Place to create a digital storage network", NamedTextColor.GRAY)));
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "controller");
        });
        return item;
    }

    public ItemStack createStorageDiskItem(int capacity) {
        ItemStack item = ItemStack.of(Material.MUSIC_DISC_13);
        item.editMeta(meta -> {
            meta.displayName(Component.text(capacity + " Item Storage Disk", NamedTextColor.LIGHT_PURPLE));
            meta.lore(List.of(Component.text("Click inside a Controller Grid to expand capacity", NamedTextColor.GRAY)));
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "disk_" + capacity);
        });
        return item;
    }
}
