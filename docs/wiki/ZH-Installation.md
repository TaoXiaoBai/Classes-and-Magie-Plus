# 安装、构建和旧服升级

[中文首页](ZH-Home.md) · [命令与权限](ZH-Commands.md) · [分支差异](ZH-Differences.md)

## 从源码构建

本分支只支持 Paper 26.3。`build.gradle.kts` 要求 Java 25 工具链和 `--release 25`；这是编译要求，不是对其他运行时的测试结论。用仓库的 Gradle Wrapper（Windows 将 `./gradlew` 换成 `gradlew.bat`）：

```sh
./gradlew shadowJar --no-daemon "-PpaperVersion=26.3.build.+" -PreleaseVersion=1.12.0-plus6-cam1
```

- `paperVersion` 省略时是 `26.1.2.build.+`，不是本分支支持的版本。`+` 是动态版本，复现构建请另记实际解析的构建号。版本参数只改标识；要复现这个构建应检出 `f6bd44c`。默认版本是 `1.0.0-SNAPSHOT`。
- 编译时解析 Paper API、PlaceholderAPI 2.11.6、Mythic-Dist 5.12.1；若 Lumine 仓库不可达，可另传 `-PmythicJar=<本地jar路径>`。Shadow 打入并重定位 UniItem；不要安装 `-plain.jar`。
- 停服后把 `build/libs/Classes_and_Magie-1.12.0-plus6-cam1.jar` 放入 `plugins/`。勿同时安装上游同名包。描述符另声明 SQLite JDBC 3.46.1.3，部署环境需能解析该库。

## 首次启用中文

全新目录没有配置时按英文初始化。想用中文模板，可在首次启动前将源码 `src/main/resources/lang/zh/config.yml` **完整复制**到 `plugins/Classes_and_Magie/config.yml`。中文新目录使用 `classes/`、`jobs/`、`display/`、`data/` 等英文名。仅在旧文件中写 `language: zh` 不会同步模块开关，也不会翻译已有文件。

没有声明硬依赖插件。PlaceholderAPI 用于占位符，Vault 用于经济相关功能，MythicMobs 用于对应怪物和技能；CraftEngine、ExecutableItems、ItemsAdder、Oraxen、Nexo、MMOItems 是可选物品集成。中文 `jobs/forge.yml` 选择 `jobs-plugin` 时要安装 Jobs Reborn 并核对工种名；不用它时先决定改用内置副业、开放给所有人，还是停用品质锻造。

## 旧服先在副本升级

1. 停服备份旧 jar、整份插件目录和数据存储。保留原目录名及玩家数据，另起空目录生成同语言模板作对照。旧配置没有语言键时按法文兼容。
2. 成套比对 `classes/classes.yml`、`classes/skilltree.yml`、`display/messages.yml`，再合并 `config.yml`、`jobs/forge.yml` 与 HUD 设置。检查技能 ID、同栏依赖、进阶条件、树节点；旧进阶条件不会自动变成新规则。
3. 为本服接入试炼。正常进阶要求当前基础职业匹配、达到 20 级、通过资格有效，且该路线恰有两条要求：等级 20 与 `town_trial_<基础职业ID>` 计数 1。不要用空条件绕过。插件不含试炼脚本或地图。
4. 在副本用已加载的在线测试角色走一遍：确认未授权不能进阶 → 控制台按下方格式授予 → 等保存完成 → 查看 `%cykclasses_trial_passed%`（需 PlaceholderAPI）→ 选择本系路线 → 确认不能重复使用。也应检查撤销、旧角色技能栏、重连、死亡保包与冷却。

```text
class admin trial grant <玩家名> <基础职业ID>
class admin trial revoke <玩家名> <基础职业ID>
```

该接口限有 `cykclasses.admin` 的玩家或控制台；授予要求尚未进阶。命令反馈“已提交保存”不等于已通过。撤销资格不是撤销已经选定的路线。若迁移不符合预期，停服后配套恢复旧包、配置与数据。
