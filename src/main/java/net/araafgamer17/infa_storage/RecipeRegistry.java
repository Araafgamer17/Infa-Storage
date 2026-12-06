package net.araafgamer17.infa_storage;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;

import java.util.Collections;
import java.util.Set;

public final class RecipeRegistry {

    private final InfaStoragePlugin plugin;

    public RecipeRegistry(InfaStoragePlugin plugin) {
        this.plugin = plugin;
    }

    public void registerAll() {
        NamespacedKey disk128Key = new NamespacedKey(plugin, "disk_128");
        NamespacedKey disk256Key = new NamespacedKey(plugin, "disk_256");
        NamespacedKey disk512Key = new NamespacedKey(plugin, "disk_512");

        plugin.getServer().removeRecipe(disk128Key);
        plugin.getServer().removeRecipe(disk256Key);
        plugin.getServer().removeRecipe(disk512Key);

        ItemStack silicon = plugin.createSiliconItem();
        ItemStack disk128 = plugin.createStorageDiskItem(128);
        ItemStack disk256 = plugin.createStorageDiskItem(256);
        ItemStack disk512 = plugin.createStorageDiskItem(512);

        ShapedRecipe r1 = new ShapedRecipe(disk128Key, disk128);
        r1.shape(" S ", "SCS", " S ");
        r1.setIngredient('S', new RecipeChoice.ExactChoice(silicon));
        r1.setIngredient('C', Material.COPPER_INGOT);
        plugin.getServer().addRecipe(r1);

        ShapelessRecipe r2 = new ShapelessRecipe(disk256Key, disk256);
        r2.addIngredient(new RecipeChoice.ExactChoice(disk128));
        r2.addIngredient(new RecipeChoice.ExactChoice(disk128));
        r2.addIngredient(Material.IRON_INGOT);
        plugin.getServer().addRecipe(r2);

        ShapelessRecipe r3 = new ShapelessRecipe(disk512Key, disk512);
        r3.addIngredient(new RecipeChoice.ExactChoice(disk256));
        r3.addIngredient(new RecipeChoice.ExactChoice(disk256));
        r3.addIngredient(Material.REDSTONE);
        plugin.getServer().addRecipe(r3);
    }

    public Set<NamespacedKey> getAllRecipeKeys() {
        return Collections.emptySet();
    }
}