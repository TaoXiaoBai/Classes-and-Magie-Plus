# 命令、权限与占位符

简体中文 · [English](EN-Commands.md)

`<参数>` 必填，`[参数]` 可省略，`|` 表示任选其一。输入命令时不用打括号。切换语言不会改变命令名。本分支用 `/cast` 施法、`/metier` 查看生活职业、`/class tree` 和 `/class stats` 加点，避免与其他插件的同名命令冲突。

## 玩家命令

中文预设默认关闭种族、特质、弱点、内置生活职业、宝石、套装、物品限制、任务和称号。相关玩法须服主开启对应模块。锻造默认对接 Jobs Reborn，不会自动接管宝石的职业判定。

| 命令 | 用途 |
|---|---|
| `/class` · `/class help` · `/class info [玩家]` | 打开菜单、查看帮助、查询自己或在线玩家的职业和属性 |
| `/class choose <职业>` · `/class subclass [进阶职业]` | 选择基础职业、查看或选择进阶职业。进阶须达到 20 级并通过当前职业的试炼。配置必须恰好包含 `LEVEL 20` 和 `COUNTER town_trial_<基础职业ID> 1` 两项 |
| `/class reset` | 打开重置确认页，确认前先看清会失去哪些进度 |
| `/class skills` · `/class bar` | 查看[技能表](ZH-Skills.md)或编辑技能栏 |
| `/class bar set <槽位> <技能ID>` · `/class bar clear <槽位>` | 装备或移除技能；槽位为 1–8，已有技能换位时与目标槽交换 |
| `/class bar apply <槽1> … <槽8>` | 一次提交完整的八格配置，每个空格用一个 `-` 表示。校验失败时整栏不变 |
| `/cast <技能ID或槽位>` | 只能施放已装备的技能。如 `/cast 1` 施放第一格的技能，不是列表第一项 |
| `/class tree [reset]` · `/class tree invest <树ID> <节点ID>` | 查看、重置技能树或投入一个等级；也可用 `/skilltree` |
| `/class stats [reset]` · `/class stats add <属性ID> <1\|5>` | 查看、重置属性或加点；也可用 `/cstats` |
| `/race` · `/traits [reroll]` · `/weaknesses [reroll]` | 查看种族、特质、弱点；后两项可按配置重抽 |
| `/metier` | 查看生活职业、配方、等级和专精 |
| `/party create` · `/party invite <玩家>` · `/party accept` · `/party deny` | 建队、邀请、接受或拒绝邀请 |
| `/party info` · `/party leave` · `/party kick <玩家>` · `/party lead <玩家>` · `/party disband` | 查看队伍、离队、踢人、转让队长或解散 |
| `/gc [消息]` · `/global [消息]` | 不带消息时切换频道，带消息时单次发送 |
| `/quests` · `/quests start\|abandon\|track <任务ID>` · `/quests tracker` · `/quests tutorial` | 查看日志、接取、放弃或追踪任务，切换追踪面板、查看教程 |
| `/titles` · `/titles equip <称号ID>` · `/titles unequip` | 查看、佩戴或卸下称号 |

技能栏只接受已解锁且不重复的技能，前置技能也要一起装备。死亡、战斗锁定（10 秒）或活动锁定期间不能改栏。更换一组互相依赖的技能时，建议用 `apply` 一次提交。

## 管理命令

下表各行前加 `/class admin`。指定玩家时使用在线玩家的完整名字。试炼命令仅接受有权限的玩家或控制台。

| 子命令 | 用途 |
|---|---|
| `setlevel <玩家> <等级>` · `addxp <玩家> <经验>` · `mana <玩家>` | 设置战斗等级、增加经验或回满法力并清除冷却 |
| `setclass <玩家> <职业或进阶职业>` · `reset <玩家>` | 指定或重置职业 |
| `trial grant\|revoke <玩家> <基础职业ID>` | 记录或撤销当前职业的试炼通过状态。授予要求至少 20 级且尚未进阶；撤销不会回退已有进阶 |
| `barlock <玩家> on [原因]` · `barlock <玩家> off` | 禁止编辑技能栏，重连后仍有效；解锁时也会清理临时技能状态 |
| `setrace <玩家> <种族>` · `resetrace <玩家>` · `resettraits <玩家>` · `weakness <玩家> reset\|add\|remove [ID]` | 设置或重置种族、特质、弱点 |
| `setjob <玩家> [生活职业]` · `jobxp <玩家> <经验>` · `setjoblevel <玩家> <等级>` · `resetspec <玩家>` | 管理生活职业、经验、等级和专精 |
| `addpoints <玩家> skills\|stats <数量>` · `resettree <玩家>` · `resetstats <玩家>` | 增加技能点或属性点、重置技能树或属性 |
| `kit <玩家> [职业]` · `forge <玩家> <品质>` · `releaseunique <ID>` | 补发套装、锻造主手物品、释放唯一装备名额（旧副本失效） |
| `gem <玩家> <宝石ID> [数量] [切割品质] [纯度]` | 不填品质发原石；填品质须先填数量，纯度默认 100。史诗红宝石示例：`gem Alex rubis 1 EPIQUE 80` |
| `gear <玩家> <位置> <操作> [数值或品质]` | 见下方装备操作 |
| `quest <玩家> start\|complete\|reset <ID>` · `quest <玩家> resetall` | 开始、完成（含奖励）、重置单个或全部任务 |
| `title <玩家> give\|take <ID>` · `title <玩家> reset` · `title release <ID>` | 授予、收回、重置称号或释放唯一称号 |
| `reload` | 重载配置 |

装备位置可填 `hand`、`offhand`、`head`、`chest`、`legs`、`feet` 或背包索引（快捷栏 0–8，背包 9–35）。`forge <品质>` 署名，`loot <品质>` 不署名；`reroll` 重洗非唯一装备的随机属性，保留品质、孔位和宝石；`socket` 成功时消耗副手一颗匹配的成品宝石。`plus <数值>` 设置名称后缀，`req <层级>` 设置属性和宝石生效所需的权限层级，填 0 可移除对应设置。`refresh` 刷新描述，`stats` 重算玩家属性（仍需填写位置）。

## 权限与占位符

`cykclasses.use`、`cykclasses.reset` 默认授予所有人；`cykclasses.admin` 默认仅授予 OP。`cykclasses.bypass.items`、`cykclasses.bypass.jobs`、`cykclasses.chat.spy` 默认均不授予。

安装 PlaceholderAPI 后，`%cykclasses_trial_passed%` 显示试炼通过状态，`%cykclasses_bar_can_edit%` 和 `%cykclasses_bar_reason%` 用于判断能否改栏及原因。`%cykclasses_bar_1_id%` 查第一格的技能，`%cykclasses_skill_1_slot%` 查列表第一项所在的槽位（0 表示未装备）。更多示例见[英文命令与 API](EN-Commands.md)。
