package net.araafgamer17.infa_storage;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;

import java.util.List;

public final class RecipeRegistry {

    private final InfaStoragePlugin plugin;

    public RecipeRegistry(InfaStoragePlugin plugin) {
        this.plugin = plugin;
    }

    public void registerAll() {
        registerSiliconSmelting();
        registerDiskRecipe();
        registerControllerRecipe();
    }

    private void registerSiliconSmelting() {
        NamespacedKey key = new NamespacedKey(plugin, "silicon_from_quartz");
        Bukkit.removeRecipe(key);
        FurnaceRecipe recipe = new FurnaceRecipe(
            key,
            plugin.createSiliconItem(),
            new RecipeChoice.MaterialChoice(Material.QUARTZ),
            0.2f,
            200
        );
        Bukkit.addRecipe(recipe);
    }

    private void registerDiskRecipe() {
        NamespacedKey key = new NamespacedKey(plugin, "disk_4096_recipe");
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, plugin.createStorageDiskItem(4096));
        recipe.shape("RSR", "SGS", "RSR");
        recipe.setIngredient('R', Material.REDSTONE);
        recipe.setIngredient('S', new RecipeChoice.ExactChoice(List.of(plugin.createSiliconItem())));
        recipe.setIngredient('G', Material.GLASS);
        Bukkit.addRecipe(recipe);
    }

    private void registerControllerRecipe() {
        NamespacedKey key = new NamespacedKey(plugin, "controller_recipe");
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, plugin.createControllerItem());
        recipe.shape("IDI", "DRD", "IDI");
        recipe.setIngredient('I', Material.IRON_INGOT);
        recipe.setIngredient('D', Material.DIAMOND);
        recipe.setIngredient('R', Material.REDSTONE);
        Bukkit.addRecipe(recipe);
    }
}