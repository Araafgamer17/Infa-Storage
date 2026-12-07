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
    private NamespacedKey diskDataKey;
    private NetworkManager networkManager;
    private CraftingTerminalManager craftingTerminalManager;
    private TextureHook textureHook;
    private RecipeRegistry recipeRegistry;

    @Override
    public void onEnable() {
        this.itemTypeKey = new NamespacedKey(this, "rs_item_type");
        this.diskDataKey = new NamespacedKey(this, "disk_payload");
        this.textureHook = new TextureHook(this);
        this.networkManager = new NetworkManager(this);
        this.craftingTerminalManager = new CraftingTerminalManager(this, this.networkManager);
        this.networkManager.loadNetworks();

        this.recipeRegistry = new RecipeRegistry(this);
        this.recipeRegistry.registerAll();

        // IMPORTANT: both listeners must be registered, or their @EventHandler methods never fire.
        getServer().getPluginManager().registerEvents(new StorageListener(this, networkManager), this);
        getServer().getPluginManager().registerEvents(this.craftingTerminalManager, this);

        this.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(
                Commands.literal("infastorage")
                    .requires(src -> src.getSender().hasPermission("infastorage.admin"))
                    .then(Commands.literal("give")
                        .executes(ctx -> {
                            if (ctx.getSource().getExecutor() instanceof Player player) {
                                player.getInventory().addItem(
                                    createControllerItem(),
                                    createStorageDiskItem(128),
                                    createStorageDiskItem(256),
                                    createStorageDiskItem(512),
                                    createStorageDiskItem(1024),
                                    createStorageDiskItem(2048),
                                    createStorageDiskItem(4096),
                                    createSiliconItem()
                                );
                                player.sendMessage(Component.text(
                                    "Given Storage Controller, all disk tiers, and Silicon.",
                                    NamedTextColor.GREEN
                                ));
                            }
                            return Command.SINGLE_SUCCESS;
                        }))
                    .then(Commands.literal("reload")
                        .executes(ctx -> {
                            recipeRegistry.registerAll();
                            ctx.getSource().getSender().sendMessage(Component.text(
                                "Infa-Storage recipes reloaded.", NamedTextColor.GREEN
                            ));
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

    public NamespacedKey getDiskDataKey() {
        return diskDataKey;
    }

    public TextureHook getTextureHook() {
        return textureHook;
    }

    public RecipeRegistry getRecipeRegistry() {
        return recipeRegistry;
    }

    public ItemStack createSiliconItem() {
        ItemStack item = ItemStack.of(Material.DRIED_KELP);
        item.editMeta(meta -> {
            meta.displayName(Component.text("Silicon", NamedTextColor.DARK_GRAY));
            meta.lore(List.of(Component.text("Smelted from Quartz; used in storage components", NamedTextColor.GRAY)));
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "silicon");
        });
        textureHook.applyItemVisual(item, "silicon");
        return item;
    }

    public ItemStack createControllerItem() {
        ItemStack item = ItemStack.of(Material.LODESTONE);
        item.editMeta(meta -> {
            meta.displayName(Component.text("Storage Controller", NamedTextColor.AQUA));
            meta.lore(List.of(Component.text("Place to create a digital storage network", NamedTextColor.GRAY)));
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "controller");
        });
        textureHook.applyItemVisual(item, "controller");
        return item;
    }

    public ItemStack createStorageDiskItem(int capacity) {
        Material baseMat = switch (capacity) {
            case 128 -> Material.COPPER_INGOT;
            case 256 -> Material.IRON_INGOT;
            case 512 -> Material.REDSTONE;
            case 1024 -> Material.GOLD_INGOT;
            case 2048 -> Material.DIAMOND;
            case 4096 -> Material.NETHERITE_INGOT;
            default -> Material.MUSIC_DISC_13;
        };

        ItemStack item = ItemStack.of(baseMat);
        item.editMeta(meta -> {
            meta.displayName(Component.text(capacity + " Item Storage Disk", NamedTextColor.LIGHT_PURPLE));
            meta.lore(List.of(
                Component.text("Capacity: " + capacity + " items", NamedTextColor.GRAY),
                Component.text("Stored: 0 / " + capacity, NamedTextColor.GREEN),
                Component.text("Click inside a Controller Grid to insert disk", NamedTextColor.YELLOW)
            ));
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "disk_" + capacity);
        });
        textureHook.applyItemVisual(item, "disk_" + capacity);
        return item;
    }

    public CraftingTerminalManager getCraftingTerminalManager() {
        return craftingTerminalManager;
    }
}
