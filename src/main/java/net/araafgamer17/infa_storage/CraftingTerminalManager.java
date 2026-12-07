package net.araafgamer17.infa_storage;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

public final class CraftingTerminalManager implements Listener {

    private static final int RECIPES_PER_PAGE = 45;

    private final InfaStoragePlugin plugin;
    private final NetworkManager networkManager;
    private final Map<UUID, String> searchQueries = new HashMap<>();
    private final Set<UUID> awaitingSearch = new HashSet<>();

    public CraftingTerminalManager(InfaStoragePlugin plugin, NetworkManager networkManager) {
        this.plugin = plugin;
        this.networkManager = networkManager;
    }

    public String getSearchQuery(UUID playerId) {
        return searchQueries.getOrDefault(playerId, "");
    }

    public void setSearchQuery(UUID playerId, String query) {
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            searchQueries.remove(playerId);
        } else {
            searchQueries.put(playerId, trimmed.toLowerCase(Locale.ROOT));
        }
    }

    public void startSearch(Player player, Location controllerLoc) {
        if (!networkManager.isWithinRange(player, controllerLoc)) {
            player.sendMessage(Component.text("Too far from Storage Controller.", NamedTextColor.RED));
            return;
        }
        awaitingSearch.add(player.getUniqueId());
        player.closeInventory();
        player.sendMessage(Component.text(
            "Type a recipe search term in chat (or 'clear' / 'cancel'):",
            NamedTextColor.AQUA
        ));
    }

    @EventHandler
    public void onChatSearch(AsyncChatEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        if (!awaitingSearch.remove(id)) return;
        event.setCancelled(true);

        String msg = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) return;

            if (msg.equalsIgnoreCase("cancel")) {
                player.sendMessage(Component.text("Crafting search cancelled.", NamedTextColor.GRAY));
            } else if (msg.equalsIgnoreCase("clear")) {
                setSearchQuery(id, "");
                player.sendMessage(Component.text("Crafting search cleared.", NamedTextColor.YELLOW));
            } else {
                setSearchQuery(id, msg);
                player.sendMessage(Component.text("Filtering recipes by: \"" + msg + "\"", NamedTextColor.GREEN));
            }

            for (String key : getActiveControllerKeys()) {
                String[] parts = key.split(":");
                if (parts.length == 4) {
                    var world = Bukkit.getWorld(parts[0]);
                    if (world != null) {
                        Location loc = new Location(
                            world,
                            Integer.parseInt(parts[1]),
                            Integer.parseInt(parts[2]),
                            Integer.parseInt(parts[3])
                        );
                        if (networkManager.getNetwork(loc) != null && networkManager.isWithinRange(player, loc)) {
                            openCraftingMenu(player, loc, 0);
                            return;
                        }
                    }
                }
            }
        });
    }

    private Collection<String> getActiveControllerKeys() {
        return List.of();
    }

    private List<Recipe> collectRecipes(NetworkManager.StorageNetwork net, String query) {
        List<Recipe> all = new ArrayList<>();
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe r = it.next();
            if (r instanceof ShapedRecipe || r instanceof ShapelessRecipe) {
                if (matchesRecipeFilter(r.getResult(), query)) {
                    all.add(r);
                }
            }
        }

        all.sort((a, b) -> {
            boolean aOwn = isPluginResult(a.getResult());
            boolean bOwn = isPluginResult(b.getResult());
            if (aOwn != bOwn) return aOwn ? -1 : 1;

            int aCraftable = maxCraftable(net, a);
            int bCraftable = maxCraftable(net, b);
            boolean aCan = aCraftable > 0;
            boolean bCan = bCraftable > 0;
            if (aCan != bCan) return aCan ? -1 : 1;
            if (aCan && aCraftable != bCraftable) return Integer.compare(bCraftable, aCraftable);

            return displayNameOf(a.getResult()).compareToIgnoreCase(displayNameOf(b.getResult()));
        });
        return all;
    }

    private boolean matchesRecipeFilter(ItemStack result, String query) {
        if (query == null || query.isBlank()) return true;
        String mat = result.getType().name().replace('_', ' ').toLowerCase(Locale.ROOT);
        if (mat.contains(query)) return true;
        return displayNameOf(result).toLowerCase(Locale.ROOT).contains(query);
    }

    private boolean isPluginResult(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return false;
        return stack.getItemMeta().getPersistentDataContainer().has(new org.bukkit.NamespacedKey(plugin, "visual_id"), PersistentDataType.STRING);
    }

    private String displayNameOf(ItemStack stack) {
        if (stack.hasItemMeta() && stack.getItemMeta().hasDisplayName()) {
            return PlainTextComponentSerializer.plainText().serialize(stack.getItemMeta().displayName());
        }
        String raw = stack.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    public void openCraftingMenu(Player player, Location controllerLoc, int page) {
        NetworkManager.StorageNetwork net = networkManager.getNetwork(controllerLoc);
        if (net == null) return;

        if (!networkManager.isWithinRange(player, controllerLoc)) {
            player.sendMessage(Component.text("Move within 4-5 blocks of the Storage Controller.", NamedTextColor.RED));
            return;
        }

        String filter = getSearchQuery(player.getUniqueId());
        List<Recipe> recipes = collectRecipes(net, filter);
        int totalPages = Math.max(1, (int) Math.ceil((double) recipes.size() / RECIPES_PER_PAGE));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));

        String suffix = filter.isEmpty() ? "" : " [" + filter + "]";
        TerminalHolder holder = new TerminalHolder(controllerLoc, safePage, recipes);
        Inventory gui = Bukkit.createInventory(
            holder,
            54,
            Component.text("Crafting Terminal P" + (safePage + 1) + "/" + totalPages + suffix)
        );
        holder.setInventory(gui);

        int start = safePage * RECIPES_PER_PAGE;
        int end = Math.min(recipes.size(), start + RECIPES_PER_PAGE);
        int slot = 0;
        for (int i = start; i < end; i++) {
            Recipe r = recipes.get(i);
            int num = i + 1;
            int craftable = maxCraftable(net, r);
            ItemStack icon = r.getResult().clone();
            icon.setAmount(Math.max(1, Math.min(icon.getMaxStackSize(), icon.getAmount())));
            icon.editMeta(meta -> {
                List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
                lore.add(Component.text(
                    "#" + num + " | Can craft: " + craftable + "x",
                    craftable > 0 ? NamedTextColor.GREEN : NamedTextColor.RED
                ));
                Map<String, Integer> reqs = getRequiredCounts(r);
                Map<String, Integer> available = getAvailableCounts(net);
                for (Map.Entry<String, Integer> req : reqs.entrySet()) {
                    int have = available.getOrDefault(req.getKey(), 0);
                    int need = req.getValue();
                    lore.add(Component.text(
                        "  - " + formatKey(req.getKey()) + ": " + have + "/" + need,
                        have >= need ? NamedTextColor.GREEN : NamedTextColor.RED
                    ));
                }
                lore.add(Component.text("Click: Craft 1 | Shift-click: Craft up to 8", NamedTextColor.YELLOW));
                meta.lore(lore);
            });
            gui.setItem(slot++, icon);
        }

        ItemStack filler = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE);
        filler.editMeta(m -> m.displayName(Component.empty()));
        for (int i = 45; i < 54; i++) {
            gui.setItem(i, filler);
        }

        ItemStack prev = ItemStack.of(Material.ARROW);
        prev.editMeta(m -> m.displayName(Component.text("Previous Page", NamedTextColor.YELLOW)));
        gui.setItem(45, prev);

        ItemStack back = ItemStack.of(Material.CHEST);
        back.editMeta(m -> m.displayName(Component.text("Back to Storage Grid", NamedTextColor.GREEN)));
        gui.setItem(49, back);

        ItemStack search = ItemStack.of(Material.COMPASS);
        search.editMeta(m -> {
            m.displayName(Component.text("Search Recipes", NamedTextColor.GOLD));
            m.lore(List.of(
                Component.text("Filter: " + (filter.isEmpty() ? "None" : filter), NamedTextColor.AQUA),
                Component.text("Left-click: Search | Right-click: Clear", NamedTextColor.YELLOW)
            ));
        });
        gui.setItem(51, search);

        ItemStack next = ItemStack.of(Material.ARROW);
        next.editMeta(m -> m.displayName(Component.text("Next Page", NamedTextColor.YELLOW)));
        gui.setItem(53, next);

        player.openInventory(gui);
    }

    @EventHandler
    public void onCraftingClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof TerminalHolder holder)) return;

        event.setCancelled(true);
        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= 54) return;

        Location loc = holder.getControllerLoc();
        if (!networkManager.isWithinRange(player, loc)) {
            player.closeInventory();
            player.sendMessage(Component.text("Moved out of range of Storage Controller.", NamedTextColor.RED));
            return;
        }

        if (rawSlot == 45) {
            openCraftingMenu(player, loc, holder.getPage() - 1);
            return;
        }
        if (rawSlot == 53) {
            openCraftingMenu(player, loc, holder.getPage() + 1);
            return;
        }
        if (rawSlot == 49) {
            networkManager.openGrid(player, loc);
            return;
        }
        if (rawSlot == 51) {
            if (event.getClick() == ClickType.RIGHT) {
                setSearchQuery(player.getUniqueId(), "");
                openCraftingMenu(player, loc, 0);
            } else {
                startSearch(player, loc);
            }
            return;
        }

        int recipeIndex = holder.getPage() * RECIPES_PER_PAGE + rawSlot;
        if (recipeIndex < 0 || recipeIndex >= holder.getRecipes().size()) return;

        Recipe recipe = holder.getRecipes().get(recipeIndex);
        NetworkManager.StorageNetwork net = networkManager.getNetwork(loc);
        if (net == null) return;

        int max = maxCraftable(net, recipe);
        if (max <= 0) {
            player.sendMessage(Component.text("Not enough materials in network to craft this item.", NamedTextColor.RED));
            return;
        }

        int requested = event.isShiftClick() ? 8 : 1;
        int batches = Math.min(requested, max);
        int crafted = 0;

        for (int b = 0; b < batches; b++) {
            if (!consumeIngredients(net, recipe)) break;
            crafted++;
            ItemStack out = recipe.getResult().clone();
            out.setAmount(Math.max(1, out.getAmount()));
            HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(out);
            for (ItemStack drop : overflow.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }

        if (crafted > 0) {
            networkManager.updateDisplay(loc, net);
            player.sendMessage(Component.text(
                "Crafted " + crafted + "x " + displayNameOf(recipe.getResult()) + ".",
                NamedTextColor.GREEN
            ));
            openCraftingMenu(player, loc, holder.getPage());
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof TerminalHolder) {
            // Keep pagination/search state in memory
        }
    }

    private int maxCraftable(NetworkManager.StorageNetwork net, Recipe recipe) {
        Map<String, Integer> reqs = getRequiredCounts(recipe);
        if (reqs.isEmpty()) return 0;
        Map<String, Integer> available = getAvailableCounts(net);
        int min = Integer.MAX_VALUE;
        for (Map.Entry<String, Integer> e : reqs.entrySet()) {
            int have = available.getOrDefault(e.getKey(), 0);
            min = Math.min(min, have / e.getValue());
        }
        return min == Integer.MAX_VALUE ? 0 : min;
    }

    private boolean consumeIngredients(NetworkManager.StorageNetwork net, Recipe recipe) {
        Map<String, Integer> reqs = getRequiredCounts(recipe);
        Map<String, Integer> available = getAvailableCounts(net);
        for (Map.Entry<String, Integer> e : reqs.entrySet()) {
            if (available.getOrDefault(e.getKey(), 0) < e.getValue()) return false;
        }

        for (Map.Entry<String, Integer> e : reqs.entrySet()) {
            String key = e.getKey();
            int need = e.getValue();
            List<Map.Entry<ItemStack, Integer>> snapshot = new ArrayList<>(net.getItems().entrySet());
            for (Map.Entry<ItemStack, Integer> entry : snapshot) {
                if (need <= 0) break;
                if (itemKey(entry.getKey()).equals(key)) {
                    int take = Math.min(need, entry.getValue());
                    ItemStack extracted = net.extract(entry.getKey(), take);
                    if (extracted != null) {
                        need -= extracted.getAmount();
                    }
                }
            }
            if (need > 0) return false;
        }
        return true;
    }

    private Map<String, Integer> getAvailableCounts(NetworkManager.StorageNetwork net) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Map.Entry<ItemStack, Integer> e : net.getItems().entrySet()) {
            counts.merge(itemKey(e.getKey()), e.getValue(), Integer::sum);
        }
        return counts;
    }

    private Map<String, Integer> getRequiredCounts(Recipe recipe) {
        Map<String, Integer> reqs = new LinkedHashMap<>();
        if (recipe instanceof ShapedRecipe shaped) {
            for (String row : shaped.getShape()) {
                for (char c : row.toCharArray()) {
                    if (c == ' ') continue;
                    RecipeChoice choice = shaped.getChoiceMap().get(c);
                    String k = choiceKey(choice);
                    if (k != null) reqs.merge(k, 1, Integer::sum);
                }
            }
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            for (RecipeChoice choice : shapeless.getChoiceList()) {
                String k = choiceKey(choice);
                if (k != null) reqs.merge(k, 1, Integer::sum);
            }
        }
        return reqs;
    }

    private String choiceKey(RecipeChoice choice) {
        if (choice == null) return null;
        if (choice instanceof RecipeChoice.ExactChoice exact && !exact.getChoices().isEmpty()) {
            return itemKey(exact.getChoices().get(0));
        }
        if (choice instanceof RecipeChoice.MaterialChoice matChoice && !matChoice.getChoices().isEmpty()) {
            return "MAT:" + matChoice.getChoices().get(0).name();
        }
        return null;
    }

    private String itemKey(ItemStack stack) {
        if (stack != null && stack.hasItemMeta()) {
            String vid = stack.getItemMeta().getPersistentDataContainer().get(new org.bukkit.NamespacedKey(plugin, "visual_id"), PersistentDataType.STRING);
            if (vid != null && !vid.isBlank()) {
                return "VID:" + vid;
            }
        }
        return "MAT:" + (stack == null ? Material.AIR.name() : stack.getType().name());
    }

    private String formatKey(String key) {
        if (key.startsWith("VID:")) return key.substring(4).replace('_', ' ');
        if (key.startsWith("MAT:")) return key.substring(4).toLowerCase(Locale.ROOT).replace('_', ' ');
        return key;
    }

    public static final class TerminalHolder implements InventoryHolder {
        private final Location controllerLoc;
        private final int page;
        private final List<Recipe> recipes;
        private Inventory inventory;

        public TerminalHolder(Location controllerLoc, int page, List<Recipe> recipes) {
            this.controllerLoc = controllerLoc;
            this.page = page;
            this.recipes = recipes;
        }

        public Location getControllerLoc() { return controllerLoc; }
        public int getPage() { return page; }
        public List<Recipe> getRecipes() { return recipes; }
        public void setInventory(Inventory inventory) { this.inventory = inventory; }
        @Override public Inventory getInventory() { return inventory; }
    }
}

