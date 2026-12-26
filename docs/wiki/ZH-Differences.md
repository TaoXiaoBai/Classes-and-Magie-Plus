# 与上游的差异

[中文首页](ZH-Home.md) · [构建与迁移](ZH-Installation.md) · [职业路线](ZH-Classes.md)

基线是 Cykalos 的 [Classes and Magie v1.12.0](https://github.com/Cykalos/Classes_and_Magie/tree/698171b)，沿用 GPL-3.0-only。以下是本分支 [f6bd44c](https://github.com/TaoXiaoBai/Classes-and-Magie-Plus/tree/f6bd44c) 的行为，不是上游承诺。

| 关注点 | Plus 中的变化 |
|---|---|
| 选职业 | 保留五系十路，正常进阶统一为 20 级及本系试炼资格；试炼流程在仓外，插件负责验证、保存和消费资格。 |
| 技能 | 原 36 个 ID 加 20 个基础技能与 29 个进阶技能。技能库不等于八格技能栏。旧档无栏时迁移；已手动取下的旧技能不会因重新登录自动装回。 |
| 成长 | 支持自助投点和进度占位符。重置职业要确认，也清空分配的属性。中文模板降低每级生命成长和部分属性增益，便于搭配 AuraSkills。 |
| 组队与地城 | 支持离线宽限及锁定规则。经验按首个匹配的怪物标签折算后分队，中文模板的 `town_dun_easy` 为 0.5 倍。 |
| 操作 | `/cast`、`/class stats`、`/class tree`、`/metier` 分别代替易冲突的 `/skill`、`/stats`、`/tree`、`/job`；不注册 `/jobs`。死亡时按最终保包规则恢复快捷栏。 |
| 锻造 | `crafter-source` 可用 `cam`、`jobs-plugin`、`anyone`；Jobs Reborn 路径按 `level-scale` 换算。支持保留 Mythic 物品名与说明、强化后缀、阶位要求和重铸。空孔与原石缺省文本改从语言消息读取，不代表宝石默认启用。 |

## 中文模板不是所有服务器的默认值

启用技能树、属性、队伍和锻造，关闭种族、特质、缺陷、内置副业、宝石、礼包、物品限制、任务及称号。不强制选职业，不接管聊天格式。`casting.ignore-while-sneaking` 可让潜行 + F 留给菜单；`hud.only-while-casting` 可避免常驻法力条盖住其他动作栏。详见[英文锻造页](EN-Forge.md)和[宝石页](EN-Gems-and-jewelcrafting.md)。

## 维护时哪些接口不能随意改名？

外部脚本可以通过命令和 PlaceholderAPI 读取进度，并订阅 `fr.cykalos.cykclasses.api.event.SkillCastSuccessEvent`。它表示一次施法已经提交，不等于命中；`getOrigin()` 返回位移前位置。不要拿可取消的 `SkillCastEvent` 当成功回执。试炼使用 `town_trial_active` 与 `town_trial_mob` 标签区分玩家和怪物，标签本身不等于进阶资格。改职业 ID、事件包名、字段、命令或存档键时要同步检查调用方。
