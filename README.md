# HolidayBoard — 计分板与节假日倒计时（Paper 1.20.1）

一个可开关的侧边栏计分板：**服务器 TPS**、**玩家延迟**、**现实时间**、**农历年份**、
**最近节假日倒计时**，每行都能单独配权限。

另外支持为**离线模式玩家**拉取正版皮肤并贴到 tab 列表头像上。

- **服务端**：Paper 1.20.1（`api-version: 1.20`，Java 17）
- **构建**：Maven，产物 `target/HolidayBoard-1.0.0.jar`
- **前置**：无

---

## 指令

| 指令 | 说明 |
|---|---|
| `/holidayboard toggle` | 开关自己的计分板 |
| `/holidayboard on` / `off` | 显式打开 / 关闭 |
| `/holidayboard status` | 查看当前状态 |
| `/holidayboard holiday` | 查看下一个节假日 |
| `/holidayboard placeholders` | 列出所有可用占位符 |
| `/holidayboard reload` | 重载配置 |
| `/holidayboard info` | 版本与运行信息 |

别名：`/hb`、`/holidayb`、`/boardsb`。

## 权限

| 节点 | 默认 | 说明 |
|---|---|---|
| `holidayboard.see` | true | 允许看到计分板 |
| `holidayboard.use` | true | 允许开关自己的计分板 |
| `holidayboard.admin` | op | 替他人开关、全局切换、重载、查看信息 |
| `holidayboard.lines` | op | 绕过 `config.yml` 里的逐行权限检查 |

---

## 配置

首次启动时，插件把 jar 里那份仅含 `#HOLIDAYBOARD_STUB#` 标记的占位文件**替换成完整配置**，
每个选项都带注释。核心段落：

| 段 | 说明 |
|---|---|
| `settings.timezone` | 现实时间用的时区（默认 `Asia/Shanghai`） |
| `settings.time-format` / `date-format` | `java.time` 格式串 |
| `settings.show-seconds` / `use-minimessage` | 时间是否到秒；是否解析 MiniMessage |
| `scoreboard.title` | 计分板标题 |
| `scoreboard.max-lines` | 最多显示几行（1–15） |
| `scoreboard.player-specific-title` | 标题里是否也解析 `%ping%` 这类玩家变量 |
| `scoreboard.lines[]` | 每一行的 `text` 与 `permission`（留空 = 所有人可见） |

**颜色写法三种都支持**：`&a`/`&l` 经典代码、`&#FFAA00` 十六进制、`<red>`/`<#FFAA00>` MiniMessage。

### 占位符

| 占位符 | 含义 |
|---|---|
| `%tps%` / `%tps_color%` | 服务器 TPS 与按阈值变色的颜色码 |
| `%ping%` / `%ping_color%` | 玩家延迟与颜色码 |
| `%time%` / `%date%` / `%weekday%` | 现实时间、日期、星期 |
| `%lunar_year%` / `%lunar_month_day%` | 农历年份、农历月日 |
| `%holiday_icon%` / `%holiday_bare_name%` / `%holiday_countdown%` | 最近节假日的图标、名字、倒计时 |

单行最长 **16 个字符（含颜色代码）**，超出部分会被客户端直接截断——这是原版计分板的硬限制。

---

## 皮肤（离线模式）

离线模式服务器发给客户端的 game profile 不带 textures，于是 tab 列表里所有人都是 Steve/Alex。
`SkinApplier` 按玩家名查正版皮肤，把纹理挂到 profile 上：

- 查询在**异步线程**执行，结果缓存到磁盘，每个玩家只访问一次网络；
- 所有 Bukkit API 调用都 marshal 回主线程；
- `SkinCache` 负责磁盘缓存，`SkinExecutor` 负责线程调度，`SkinListener` 在玩家加入时触发。

---

## 实现要点

- `TpsTracker` 滚动采样最近若干秒的 TPS，`%tps_color%` 按可配阈值在绿/黄/红之间切换。
- `LunarCalendar` 是自带的农历换算（不依赖任何第三方库），支持 1900–2100 年。
- `HolidayEngine` 从配置的公历/农历节日表里挑出**下一个**未到的节日并算倒计时。
- `Template` + `Placeholders` 做单遍占位符替换，`PlaceholderService` 缓存颜色码，避免每 tick 重复解析。
- `DefaultConfig` 生成配置时用 `entry()` 与 `line()` 辅助方法，保证每个键都自动带上注释。

---

## 参考项目

本插件为原创实现。下列项目影响了它的设计：

- [TAB](https://github.com/NEZNAMY/TAB) — 侧边栏计分板的逐行渲染与权限控制方式。
- [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) — 占位符命名与替换的约定（本插件自带实现，不强制依赖）。
- [SkinsRestorer](https://github.com/SkinsRestorer/SkinsRestorer) — 离线模式服务器拉取正版皮肤的思路。
- [LunarCalendar / 农历算法](https://github.com/isee15/Lunar-Solar-Calendar-Converter) — 1900–2100 农历换算表的来源。
- [MiniMessage](https://docs.advntr.dev/minimessage/format.html) — 文本格式语法。

工作区内配套项目：

- [ServerInfo](https://github.com/Lite-Galaxy3309/ServerInfo) — TPS 与延迟数据的另一种呈现（聊天栏 / 箱子菜单）。
- [Guide](https://github.com/Lite-Galaxy3309/Guide) — 便民菜单入口。
