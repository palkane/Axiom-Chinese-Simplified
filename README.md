# Axiom-Chinese-Simplified

Axiom 简体中文汉化包，基于 [DD-Mantodea/Axiom-Chinese-Simplified](https://github.com/DD-Mantodea/Axiom-Chinese-Simplified) 适配更新。保留原作者署名及 MIT 许可证。

## 支持版本

| 组件 | 本分支适配版本 |
| --- | --- |
| Axiom | **6.0.5，MC26.1 构建** |
| Minecraft | **26.1，Fabric** |
| VaultPatcher | **1.5.3-fix**，文件名 `vaultpatcher-all-1.5.3-fix.jar` |

VaultPatcher 在 [Modrinth](https://modrinth.com/mod/vault-patcher) 的发布版本名为 `1.5.3-hotfix`，对应文件名为 `1.5.3-fix`。本分支不再使用上游旧说明中的 Axiom 5.2.1 / VaultPatcher 1.4.6 组合；不要将此类补丁用于其他 Axiom 版本或其他 Minecraft 映射。

**验证状态：离线兼容检查通过，尚未进行 Minecraft 客户端实测。**

## 安装与升级

1. 关闭 Minecraft，备份实例中的 `config/axiom/translations.zip`、`config/vaultpatcher_asm/config.json`、`vaultpatcher/modules/axiom.json` 和 `vaultpatcher/patch/com/moulberry/axiom`。
2. 在该实例的 `mods` 中安装对应版本的 Axiom、Fabric API 和 VaultPatcher；不要同时安装多个 VaultPatcher JAR。
3. **旧汉化包升级必须先停用 `vaultpatcher/patch/com/moulberry/axiom/editor/windows/operations/AnimatedRebuildWindow.class`**：移出补丁目录或改为 `.class.disabled`。覆盖解压不会清除这个旧文件，它会调用旧版 ImGui API。本版本改用 JSON 翻译动画重建窗口，不再替换该类。
4. 下载本仓库，将其中的 `config` 和 `vaultpatcher` 文件夹合并到实际游戏实例根目录，与 `mods` 同级。启用版本隔离时，放入对应版本目录。`tools` 不是游戏运行所需文件。
5. 如果已经为其他模组配置 VaultPatcher，不要直接覆盖它的配置文件。保留已有设置，在 `modules` 数组中加入 `"axiom"`，并设置 `"class_patch": true`。本仓库附带的是单独使用 Axiom 汉化的配置；`mods` 不是 1.5.3-fix 的有效模块字段。
6. 启动游戏，将语言设置为简体中文 `zh_cn`。VaultPatcher 的 `default_language` 不会自动修改 Minecraft 的语言选项。

本版本从本地 `translations.zip` 加载语言，不再自动下载官方翻译覆盖本地内容。若此文件缺失，需重新安装本包。

## 更新内容

- 修正 VaultPatcher 的 `modules`、`class_patch` 和 `load_all_modules` 配置。
- 基于 Axiom 6.0.5 MC26.1 重新生成翻译加载器补丁，保留原版解析器和正式 Minecraft 类名，仅调整后台翻译加载流程并移除闲置的私有网络方法。
- 动画重建窗口使用 18 条字符串替换，保留 6.0.5 的 ImGui API 和操作逻辑；不再包含旧类补丁添加的悬停说明。
- 为迁移到 `ScriptBrushPresets` 的 7 个预设名称补上翻译，移除会误改空格的替换规则。
- 补齐 32 个语言键，修正 2 处占位符；其余既有译文及另外 21 种语言保持不变。

## 验证结果

使用官方 `vaultpatcher-all-1.5.3-fix.jar` 实际执行配置读取、模块解析、类补丁加载和字符串转换：

- 40 个目标类、794 个方法通过 ASM 基础栈与类型检查。
- 命中 433 处普通字符串、15 处拼接字符串，其中动画重建 18 处、迁移的脚本预设 7 处。
- Axiom 6.0.5 英文文件中的 1,234 个语言键均有非空中文值，格式占位符检查通过。这不代表所有硬编码文字均已翻译。
- 新加载器保留其余原版方法，不含旧 `net.minecraft.class_*` 引用或网络调用。

尚未验证 Fabric 启动、原生 ImGui 显示和游戏内语言切换。遇到问题时，请附上实际组件版本及脱敏后的 `logs/latest.log`。

## 重建

`tools` 包含补丁生成源码、翻译增补及离线检查。需要 JDK 25、Python 3，以及脚本列出的本地 Gradle 缓存依赖。将自行获取的两个目标 JAR 放到仓库根目录，修改前先备份：

```powershell
python tools/update_translations.py
powershell -NoProfile -ExecutionPolicy Bypass -File tools/build-and-test.ps1
python tools/package_release.py
```

可使用 `build-and-test.ps1 -GradleCache <目录>` 指定缓存位置；脚本不会自动下载依赖。

- 验证用 Axiom JAR SHA-256：`ceeecb6193f16ec0e58a1e9974a94ad4a83f443e4853f5c2e411a4d4add6f288`。
- 官方 VaultPatcher JAR SHA-1：`168c8263a6cb290677cca56defe495cbca03a6c2`。

## 许可与致谢

原汉化模块署名 Mantodea，仓库 MIT 许可证中的版权署名为 Li Xiao，详见 [LICENSE](LICENSE)。

Axiom 主体的 JAR 声明 `All Rights Reserved`；开源的 `AxiomClientAPI` 是 MIT 许可的扩展接口，不代表 Axiom 主体开源。VaultPatcher 使用 GPL-3.0，本次未修改其源码或二进制文件。本仓库不包含完整模组 JAR；第三方代码和衍生类补丁仍须遵守相应作者的许可，不因本仓库的许可证而改变。
