<div align="center">

  <img src="https://raw.githubusercontent.com/Araafgamer17/Infa-Storage-Plugin/refs/heads/main/Project_logo.png" alt="Infa Storage Logo" width="220"/>

  # Infa Storage Plugin

  **Modern, zero-resource-pack digital storage networks for Paper 26.3.**

  [![PaperMC.io](https://shields.io)](https://papermc.io)
  

</div>

---

**Infa Storage** brings sleek, scalable digital storage to your Minecraft server without forcing players to download an external resource pack. By combining custom GUIs, smelting progression, and vanilla `TextDisplay`/`ItemDisplay` entities, it delivers a polished tech-mod feel using 100% server-side visuals.

## ✨ Features

- **Storage Controller & Grid GUI**: Place a Storage Controller and interact within 4–5 blocks to open a paginated 54-slot storage grid with item search, deposit, and extraction.
- **10-Disk Limit**: Each Storage Controller network holds up to 10 storage disks (`MAX_DISKS = 10`) and starts with 0 disks when newly created.
- **Shaped Crafting & Smelting Progression**:
  - Smelt or blast **Quartz** into **Silicon**.
  - Craft the **Storage Controller** and shaped disk tiers (`128`, `256`, `512`, `1024`, `2048`, and `4096`).
- **Enhanced Vanilla Visuals**: Uses base materials, enchantment glint, item display entities, and floating status text displays without relying on a custom resource pack.
- **Persistent Network Data**: Saves network state and disk contents to `networks.yml`.

## 🛠️ Building

Run from the project root in PowerShell:

```powershell
.\gradlew.bat clean build
```
