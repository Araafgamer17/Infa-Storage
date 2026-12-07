# Infa Storage Plugin

A Paper 26.3 storage network plugin using enhanced vanilla visuals (custom names, lore, enchantment glint, and `TextDisplay`/`ItemDisplay` entities) with no external resource pack required.

## Features

- **Storage Controller & Grid GUI**: Place a Storage Controller and interact within 4–5 blocks to open a paginated 54-slot storage grid with item search, deposit, and extraction.
- **10-Disk Limit**: Each Storage Controller network holds up to 10 storage disks (`MAX_DISKS = 10`) and starts with 0 disks when newly created.
- **Shaped Crafting & Smelting Progression**:
  - Smelt or blast **Quartz** into **Silicon**.
  - Craft the **Storage Controller** and shaped disk tiers (`128`, `256`, `512`, `1024`, `2048`, and `4096`).
- **Enhanced Vanilla Visuals**: Uses base materials, enchantment glint, item display entities, and floating status text displays without relying on a custom resource pack.
- **Persistent Network Data**: Saves network state and disk contents to `networks.yml`.

## Building

Run from the project root in PowerShell:

```powershell
.\gradlew.bat clean build
Copy-Item ".\build\libs\Infa-Storage-1.0.1.jar" ".\server\plugins\Infa-Storage-1.0.1.jar" -Force

```

