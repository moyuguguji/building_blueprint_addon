# Building Blueprint Addon

[中文](#中文简介) | [English](#english)

---

## 中文简介

适用于 **Minecraft 1.21.1 (NeoForge 21.1.267)** 的 **[Building Blueprint](https://modrinth.com/mod/building-blueprint)**（[CurseForge](https://www.curseforge.com/minecraft/mc-mods/building-blueprint)）附属模组。

### 主要功能
- **防止覆盖已有方块**：放置蓝图时保护现有方块，避免误覆盖已建好的结构。
- **自定义蓝图翻译键名称**：支持通过翻译键（translation keys）为蓝图自定义显示名称。

### 依赖
- `Minecraft 1.21.1`
- `NeoForge >= 21.1.267`
- `Building Blueprint`

### 构建方式
```powershell
.\gradlew.bat build
```

> 本地编译前请将 `building_blueprint-neoforge-1.21.1-1.0.2.jar` 放入 `libs/` 目录。

### 许可证
本项目采用 [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/) 协议开源，详见 [LICENSE](LICENSE)。

---

## English

An addon mod for **[Building Blueprint](https://modrinth.com/mod/building-blueprint)** ([CurseForge](https://www.curseforge.com/minecraft/mc-mods/building-blueprint)) on **Minecraft 1.21.1 (NeoForge 21.1.267)**.

### Key Features
- **Prevent Overwriting Existing Blocks**: Protects already-placed blocks when placing blueprints.
- **Custom Blueprint Names**: Supports custom blueprint display names via translation keys.

### Dependencies
- `Minecraft 1.21.1`
- `NeoForge >= 21.1.267`
- `Building Blueprint`

### Build & Run
```powershell
.\gradlew.bat build
```

> Place `building_blueprint-neoforge-1.21.1-1.0.2.jar` in `libs/` before building locally.

### License
Licensed under [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/). See [LICENSE](LICENSE) for details.
