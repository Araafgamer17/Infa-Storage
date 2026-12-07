package net.araafgamer17.infa_storage;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class RecipeRegistry {

    private final InfaStoragePlugin plugin;
    private final List<NamespacedKey> recipeKeys;

    public RecipeRegistry(InfaStoragePlugin plugin) {
        this.plugin = plugin;
        this.recipeKeys = List.of(
            new NamespacedKey(plugin, "silicon_furnace"),
            new NamespacedKey(plugin, "silicon_blasting"),
            new NamespacedKey(plugin, "controller"),
            new NamespacedKey(plugin, "disk_128"),
            new NamespacedKey(plugin, "disk_256"),
            new NamespacedKey(plugin, "disk_512"),
            new NamespacedKey(plugin, "disk_1024"),
            new NamespacedKey(plugin, "disk_2048"),
            new NamespacedKey(plugin, "disk_4096"),
            new NamespacedKey(plugin, "disk_4096_upgrade")
        );
    }

    public void registerAll() {
        for (NamespacedKey key : recipeKeys) {
            plugin.getServer().removeRecipe(key);
        }

        ItemStack silicon = plugin.createSiliconItem();
        ItemStack controller = plugin.createControllerItem();
        ItemStack disk128 = plugin.createStorageDiskItem(128);
        ItemStack disk256 = plugin.createStorageDiskItem(256);
        ItemStack disk512 = plugin.createStorageDiskItem(512);
        ItemStack disk1024 = plugin.createStorageDiskItem(1024);
        ItemStack disk2048 = plugin.createStorageDiskItem(2048);
        ItemStack disk4096 = plugin.createStorageDiskItem(4096);

        // Silicon from Quartz (Furnace & Blast Furnace)
        FurnaceRecipe furnaceSilicon = new FurnaceRecipe(
            recipeKeys.get(0),
            silicon,
            Material.QUARTZ,
            0.35f,
            200
        );
        plugin.getServer().addRecipe(furnaceSilicon);

        BlastingRecipe blastSilicon = new BlastingRecipe(
            recipeKeys.get(1),
            silicon,
            Material.QUARTZ,
            0.35f,
            100
        );
        plugin.getServer().addRecipe(blastSilicon);

        // Storage Controller (Shaped)
        ShapedRecipe controllerRecipe = new ShapedRecipe(recipeKeys.get(2), controller);
        controllerRecipe.shape(
            "IRI",
            "SLS",
            "IRI"
        );
        controllerRecipe.setIngredient('I', Material.IRON_INGOT);
        controllerRecipe.setIngredient('R', Material.REDSTONE);
        controllerRecipe.setIngredient('S', new RecipeChoice.ExactChoice(silicon));
        controllerRecipe.setIngredient('L', Material.LODESTONE);
        plugin.getServer().addRecipe(controllerRecipe);

        // 128 Disk (Shaped)
        ShapedRecipe r128 = new ShapedRecipe(recipeKeys.get(3), disk128);
        r128.shape(
            "SCS",
            "CRC",
            "SCS"
        );
        r128.setIngredient('S', new RecipeChoice.ExactChoice(silicon));
        r128.setIngredient('C', Material.COPPER_INGOT);
        r128.setIngredient('R', Material.REDSTONE);
        plugin.getServer().addRecipe(r128);

        // 256 Disk (Shaped using a 128 disk + Iron + Redstone)
        ShapedRecipe r256 = new ShapedRecipe(recipeKeys.get(4), disk256);
        r256.shape(
            "IDI",
            "RIR",
            "IDI"
        );
        r256.setIngredient('I', Material.IRON_INGOT);
        r256.setIngredient('R', Material.REDSTONE);
        r256.setIngredient('D', new RecipeChoice.ExactChoice(disk128));
        plugin.getServer().addRecipe(r256);

        // 512 Disk (Shaped using a 256 disk + Gold + Redstone)
        ShapedRecipe r512 = new ShapedRecipe(recipeKeys.get(5), disk512);
        r512.shape(
            "RDR",
            "GRG",
            "RDR"
        );
        r512.setIngredient('R', Material.REDSTONE);
        r512.setIngredient('G', Material.GOLD_INGOT);
        r512.setIngredient('D', new RecipeChoice.ExactChoice(disk256));
        plugin.getServer().addRecipe(r512);

        // 1024 Disk (Shaped using a 512 disk + Gold + Quartz)
        ShapedRecipe r1024 = new ShapedRecipe(recipeKeys.get(6), disk1024);
        r1024.shape(
            "GDG",
            "QGQ",
            "GDG"
        );
        r1024.setIngredient('G', Material.GOLD_INGOT);
        r1024.setIngredient('Q', Material.QUARTZ);
        r1024.setIngredient('D', new RecipeChoice.ExactChoice(disk512));
        plugin.getServer().addRecipe(r1024);

        // 2048 Disk (Shaped using a 1024 disk + Diamond + Redstone)
        ShapedRecipe r2048 = new ShapedRecipe(recipeKeys.get(7), disk2048);
        r2048.shape(
            "DCD",
            "RDR",
            "DCD"
        );
        r2048.setIngredient('D', Material.DIAMOND);
        r2048.setIngredient('R', Material.REDSTONE);
        r2048.setIngredient('C', new RecipeChoice.ExactChoice(disk1024));
        plugin.getServer().addRecipe(r2048);

        // 4096 Disk (Shaped using a 2048 disk + Netherite Ingot + Diamond)
        ShapedRecipe r4096 = new ShapedRecipe(recipeKeys.get(8), disk4096);
        r4096.shape(
            "NCN",
            "DND",
            "NCN"
        );
        r4096.setIngredient('N', Material.NETHERITE_INGOT);
        r4096.setIngredient('D', Material.DIAMOND);
        r4096.setIngredient('C', new RecipeChoice.ExactChoice(disk2048));
        plugin.getServer().addRecipe(r4096);

        // 2048 -> 4096 Disk upgrade via Smithing Table
        SmithingTransformRecipe diskUpgrade = new SmithingTransformRecipe(
            recipeKeys.get(9),
            disk4096,
            new RecipeChoice.MaterialChoice(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
            new RecipeChoice.ExactChoice(disk2048),
            new RecipeChoice.MaterialChoice(Material.NETHERITE_INGOT)
        );
        plugin.getServer().addRecipe(diskUpgrade);
    }

    public Set<NamespacedKey> getAllRecipeKeys() {
        return new HashSet<>(recipeKeys);
    }
}
