package net.araafgamer17.infa_storage;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;

import java.util.ArrayList;
import java.util.List;

public final class RecipeRegistry {

    private final InfaStoragePlugin plugin;
    private final List<NamespacedKey> recipeKeys = new ArrayList<>();

    public RecipeRegistry(InfaStoragePlugin plugin) {
        this.plugin = plugin;
    }

    public void registerAll() {
        recipeKeys.clear();
        registerSiliconSmelting();
        registerControllerRecipe();
        registerTieredDiskRecipe("disk_128_recipe", 128, Material.COPPER_INGOT);
        registerTieredDiskRecipe("disk_256_recipe", 256, Material.IRON_INGOT);
        registerTieredDiskRecipe("disk_512_recipe", 512, Material.REDSTONE);
        registerTieredDiskRecipe("disk_1024_recipe", 1024, Material.GOLD_INGOT);
        registerTieredDiskRecipe("disk_2048_recipe", 2048, Material.DIAMOND);
        registerNetherite4096SmithingRecipe();
    }

    public List<NamespacedKey> getAllRecipeKeys() {
        return List.copyOf(recipeKeys);
    }

    private NamespacedKey track(String name) {
        NamespacedKey key = new NamespacedKey(plugin, name);
        Bukkit.removeRecipe(key);
        recipeKeys.add(key);
        return key;
    }

    private void registerSiliconSmelting() {
        NamespacedKey key = track("silicon_from_quartz");
        FurnaceRecipe recipe = new FurnaceRecipe(
            key,
            plugin.createSiliconItem(),
            new RecipeChoice.MaterialChoice(Material.QUARTZ),
            0.2f,
            200
        );
        Bukkit.addRecipe(recipe);
    }

    private void registerControllerRecipe() {
        NamespacedKey key = track("controller_recipe");
        ShapedRecipe recipe = new ShapedRecipe(key, plugin.createControllerItem());
        recipe.shape("IDI", "DRD", "IDI");
        recipe.setIngredient('I', Material.IRON_INGOT);
        recipe.setIngredient('D', Material.DIAMOND);
        recipe.setIngredient('R', Material.REDSTONE);
        Bukkit.addRecipe(recipe);
    }

    private void registerTieredDiskRecipe(String recipeId, int capacity, Material coreMaterial) {
        NamespacedKey key = track(recipeId);
        ShapedRecipe recipe = new ShapedRecipe(key, plugin.createStorageDiskItem(capacity));
        recipe.shape("RCR", "CGC", "RCR");
        recipe.setIngredient('R', Material.REDSTONE);
        recipe.setIngredient('C', coreMaterial);
        recipe.setIngredient('G', Material.GLASS);
        Bukkit.addRecipe(recipe);
    }

    private void registerNetherite4096SmithingRecipe() {
        NamespacedKey key = track("disk_4096_netherite_smithing");
        SmithingTransformRecipe recipe = new SmithingTransformRecipe(
            key,
            plugin.createStorageDiskItem(4096),
            new RecipeChoice.MaterialChoice(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
            new RecipeChoice.ExactChoice(List.of(plugin.createStorageDiskItem(2048))),
            new RecipeChoice.MaterialChoice(Material.NETHERITE_INGOT),
            true
        );
        Bukkit.addRecipe(recipe);
    }
}