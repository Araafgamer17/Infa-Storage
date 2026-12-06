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
    private final NamespacedKey siliconKey;
    private final NamespacedKey diskKey;
    private final NamespacedKey controllerKey;

    public RecipeRegistry(InfaStoragePlugin plugin) {
        this.plugin = plugin;
        this.siliconKey = new NamespacedKey(plugin, "silicon_from_quartz");
        this.diskKey = new NamespacedKey(plugin, "disk_4096_recipe");
        this.controllerKey = new NamespacedKey(plugin, "controller_recipe");
    }

    public void registerAll() {
        registerSiliconSmelting();
        registerDiskRecipe();
        registerControllerRecipe();
    }

    public List<NamespacedKey> getAllRecipeKeys() {
        return List.of(siliconKey, diskKey, controllerKey);
    }

    private void registerSiliconSmelting() {
        Bukkit.removeRecipe(siliconKey);
        FurnaceRecipe recipe = new FurnaceRecipe(
            siliconKey,
            plugin.createSiliconItem(),
            new RecipeChoice.MaterialChoice(Material.QUARTZ),
            0.2f,
            200
        );
        Bukkit.addRecipe(recipe);
    }

    private void registerDiskRecipe() {
        Bukkit.removeRecipe(diskKey);
        ShapedRecipe recipe = new ShapedRecipe(diskKey, plugin.createStorageDiskItem(4096));
        recipe.shape("RSR", "SGS", "RSR");
        recipe.setIngredient('R', Material.REDSTONE);
        recipe.setIngredient('S', new RecipeChoice.ExactChoice(List.of(plugin.createSiliconItem())));
        recipe.setIngredient('G', Material.GLASS);
        Bukkit.addRecipe(recipe);
    }

    private void registerControllerRecipe() {
        Bukkit.removeRecipe(controllerKey);
        ShapedRecipe recipe = new ShapedRecipe(controllerKey, plugin.createControllerItem());
        recipe.shape("IDI", "DRD", "IDI");
        recipe.setIngredient('I', Material.IRON_INGOT);
        recipe.setIngredient('D', Material.DIAMOND);
        recipe.setIngredient('R', Material.REDSTONE);
        Bukkit.addRecipe(recipe);
    }
}