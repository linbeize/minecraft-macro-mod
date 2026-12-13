# Client Utilities (Fabric 26.2 / 26.3)

一个用于 Minecraft Fabric **26.2 / 26.3** 的客户端宏模组：脚本循环、游戏内编辑器、热键控制与状态 HUD。

> ⚠️ 很多服务器禁止使用自动化宏，使用前请确认服务器规则。

## 脚本语法

每行一条命令，也可以用 `;` 分隔；`#` 或 `//` 开头为注释。

| 命令 | 说明 |
| --- | --- |
| `KeyDown "W"` / `KeyUp "W"` | 按住 / 松开 |
| `KeyPress "2", 3` | 点按 N 次（默认 1） |
| `LeftDown` / `LeftUp` / `LeftClick [n]` | 鼠标左键 |
| `RightDown` / `RightUp` / `RightClick [n]` | 鼠标右键 |
| `Delay 500` | 等待（毫秒） |
| `For 9` … `Next` | 循环，可嵌套（`EndFor` 等同 `Next`） |

按键名：`W A S D`、`Space`、`Shift`、`Ctrl`、`Q`、`E`、`F`、`1`-`9`（或 `Num 1`-`Num 9`）、`LMB`、`RMB`、`MMB`。
按键按“功能”映射，玩家改了键位后脚本依然有效。

兼容旧格式：`KeyDown "W", 1,` 末尾的计数和逗号、行首行号都会被忽略。
脚本错误会在编辑器下方实时提示，并带行号。

## 运行行为

- 同一 tick 内连续执行指令，直到遇到 `Delay`；延时按理想时间累计，长时间循环不漂移。
- **暂停**会松开所有按键，继续时重新按下；暂停期间不计入 `Delay`。
- 打开任何界面（Esc、聊天、宏管理器）时宏会**冻结**，关闭后继续；打开容器界面默认直接停止。
- 切换世界自动停止。
- 视角锁定期间屏蔽鼠标转向，不会抖动。

## 热键（选项 → 控制 → 宏，可修改）

| 默认键 | 功能 |
| --- | --- |
| F6 | 打开宏管理器 |
| F7 | 切换视角锁定 |
| F8 | 开始 / 暂停 |
| F9 | 停止 |

## 宏管理器（F6 或 `/mmacro gui`）

- 左侧脚本列表（滚轮滚动），新建 / 复制 / 删除（删除需点两次确认）
- 右侧编辑器：实时语法检查、鼠标定位、滚轮滚动、Ctrl+A/C/V
  - 默认是**安全编辑器**（不开启输入法），因为开启 IME 会让部分客户端（如 Lunar）崩溃；中文可以 Ctrl+V 粘贴
  - 底栏“输入法”开关可切换到原版编辑器，直接输入中文（设置保存在 `settings.properties` 的 `imeEditor`）
- 名称框 + 保存（Ctrl+S）/ 重命名 / 还原；未保存修改有标记，关闭界面草稿也不会丢
- 底栏：开始/暂停、停止、循环、视角锁定、HUD、矿洞事件、热键设置、帮助（`?`）
- 宏停止时，热键运行的就是编辑器里看到的脚本

## 指令

- `/mmacro start | pause | stop | status | list | where | gui`
- `/mmacro load <名称>`（别名 `import`），`/mmacro save <名称>`（别名 `export`），支持 Tab 补全
- `/mmacro set <命令; 命令; ...>` 直接设置脚本
- `/mmacro repeat on|off`、`/mmacro aimlock on|off`、`/mmacro hud on|off`
- `/mmacro chevents` 打开矿洞事件设置，`/mmacro chevents on|off` 直接开关

## 矿洞事件显示

在游戏中显示 Hypixel SkyBlock 矮人矿山 / 水晶洞窟当前和即将开始的事件（剩余时间、大厅数），数据来自 [api.soopy.dev](https://api.soopy.dev/skyblock/chevents/get)。

- 宏管理器底栏“矿洞事件”或 `/mmacro chevents` 打开设置界面：开关显示、**拖动方框调整位置**、重置位置
- 默认关闭；开启后**除了地牢（副本）里自动隐藏，其他地方都显示**；大约每分钟请求一次（在地牢里不请求）。地牢判断：`/locraw` 的 mode 是 `dungeon`（地牢大厅 Dungeon Hub 不算）、Tab 的 `Area:` 行或计分板上的 `The Catacombs`

## Skyblock 功能：冰洞尸体高亮 / 实时聊天 / 冰洞分享

移植自 [Skydiao](https://github.com/SuperShadiao/skydiao)（MIT）。**默认全部关闭**；在宏管理器底栏“Skyblock”或 `/mmacro online` 中设置。

- **冰洞尸体高亮**：和 Skydiao 一样，在 Glacite Mineshaft 里用隔墙可见的方框（线框 + 半透明填充）标出尸体（蓝 Lapis / 金 Umber / 灰 Tungsten / 青 Vanguard），Littlefoot 为青色方框加追踪线；进入后在聊天栏汇总尸体数量；右键过的尸体不再显示。不需要开启实时聊天。**隔墙方框支持 MC 26.3**（26.2 只有聊天栏汇总）
- 实时聊天和冰洞分享使用 Skydiao 作者的 XSDChat 服务器，可以和 Skydiao 用户互通

- **实时聊天**：`/xsdc <消息>` 发送一条；只输入 `/xsdc` 进入 / 退出聊天频道（频道内直接打字就发到 XSDChat，命令不受影响）；`/mmacro irc on|off` 开关，`/mmacro irc block <玩家>` 屏蔽 / 取消屏蔽。加入时标识为 `linbeimod <版本>`
- **冰洞（Glacite Mineshaft）分享**
  - 在矮人矿山 / 水晶洞窟 / 冰洞里时，别人分享会在聊天栏出现醒目的提示（其他地方不显示冰洞广播，只显示聊天），点 **[请求加入]** 即可；房主邀请你后会**自动接受**（`/p leave` + `/p join`，会退出当前队伍）。只接受你请求过的房主在 3 分钟内的邀请
  - 开启“广播我的冰洞”后，刷出 Mineshaft 并进入时自动广播类型和尸体信息；有人请求时点 **[全部邀请]**（`/p leave` → `/p invite` → `/p warp` ×2 → `/p disband`），或开启“自动邀请”
  - 除了上面“你请求过的房主发来的邀请”，收到的消息不会自动执行任何命令；所有自动执行的命令都会在聊天栏显示
- 位置通过进入世界后自动发送一次 `/locraw` 判断（回复会被隐藏），只在开启冰洞相关功能且在 Hypixel 时发送
- 注意：XSDChat 不加密，发送者名字由客户端自报；自动组队命令请自行评估 Hypixel 规则风险

## 聊天

在“Skyblock”设置界面（`/mmacro online`）中开关，默认开启：

- **右键复制聊天**：打开聊天栏，右键点击任意一条消息，复制整条消息的文字（不含颜色代码），动作栏会提示已复制
- **无限聊天记录**：原版只保留最近 100 条，开启后最多保留 50000 条

## 队伍聊天指令

和 SkyHanni 的 Party Commands 一样（自己实现）：队友在队伍聊天发下面的指令，你的客户端自动执行。前缀 `!` `.` `?` 都可以。

| 队伍聊天 | 执行 | 条件 |
| --- | --- | --- |
| `!pt` `!ptme` `!transfer` | `/p transfer <发送者>` | 你是队长；可单独关闭 |
| `!w` `!pw` `!warp` `!warpus` | `/p warp` | 你是队长，5 秒冷却 |
| `!allinv` `!allinvite` | `/p settings allinvite` | 你是队长，2 秒冷却 |
| `!inv <玩家>` `!invite <玩家>` | `/p invite <玩家>` | 你是队长 |
| **私聊**你 `!inv` / `!invite` | `/p invite <发送者>` | 你没队伍或你是队长；同一个人 10 秒一次；可单独关闭 |
| `!ping` | 在队伍聊天回复你的**真实**延迟（连发 3 次 ping 请求取平均，约 1 秒后回复） | 3 秒冷却 |
| `!tps` | 在队伍聊天回复服务器 TPS | 3 秒冷却 |
| `!f1`…`!f7` `!m1`…`!m7` `!e` | `/joininstance CATACOMBS_FLOOR_…`（`!m` 是 Master Mode，`!e` 或 `!f0` 是入口） | 你是队长，3 秒冷却；你已经在地牢里时不执行；可单独关闭 |

- 自己发的 `!allinv` `!ping` `!tps` 也会触发（方便自己用）；其余指令（`!warp` `!pt` `!inv`）不会被自己的消息触发；执行的每条命令都会在聊天栏显示
- 队长根据 Hypixel 的组队消息自动判断（加入队伍、转让、解散等）；mod 启动时已经在队伍里、还不知道队长时也会尝试执行，不是队长时 Hypixel 会拒绝
- `/mmacro pc` 查看状态，`/mmacro pc on|off` 开关，`/mmacro pc ignore <玩家>` 屏蔽 / 取消屏蔽某人
- 设置界面里有“队伍聊天指令”“!pt 转让队长”“!f7 / !m7 进本指令”“私聊 !inv 自动邀请”四个开关（默认开启）

## 疾跑 / 潜行状态显示

在屏幕上显示你现在的疾跑、潜行、游泳状态，并区分是**按住**还是**切换**（取决于选项 → 控制里的“切换疾跑 / 切换潜行”）。默认关闭，在宏管理器底栏“疾跑显示”或 `/mmacro sprint` 里设置，`/mmacro sprint on|off` 直接开关。

- 三种样式：详细（`疾跑 按住`）、简短（`疾跑中`）、图标（表情符号，全部排在同一行）；疾跑 / 潜行 / 游泳可分别开关。游泳姿态时，简短 / 图标样式显示“游泳”而不是“疾跑”（详细样式不变）
- 文字一律是灰色斜体（和原 mod 一致）
- **纸娃娃**：可选，在屏幕上显示一个你的角色小人（能看到潜行、游泳、鞘翅等姿态），可放在文字上方或下方
- 位置：在设置界面里**拖动方框**，松手后自动靠向最近的屏幕角（窗口大小改变时仍贴着那个角）；在方框上滚动鼠标滚轮或点 `-` `+` 调整缩放（50%–300%）

功能参考 [Toggle Sprint Display](https://modrinth.com/mod/toggle-sprint-display)（Aeltumn，LGPL-3.0）。本项目是按功能自己实现的，没有复制它的代码。

## 检查更新

游戏启动时在后台检查一次 GitHub 上的最新 Release，有新版本时，进入世界后在聊天栏提示，可点击打开发布页或直接下载对应 MC 版本的 jar。

- `/mmacro update` 随时手动检查
- 设置界面里的“自动检查更新”可以关闭（默认开启）
- 提示下面会列出这个版本的**更新内容**（取自发布时版本号 PR 正文里的 `- …` 列表）

### 自动更新

提示里有绿色的 **[自动更新]** 按钮（或输入 `/mmacro update install`）：

1. 下载新版本的 jar（GitHub 和加速代理同时下，哪个先下完并通过校验就用哪个）
2. 核对 **SHA-256**。这个校验值必须有**至少两个互相独立的来源**（比如 GitHub 和 jsDelivr）给出一致的结果才可用；只有一个来源、或来源之间不一致时，不显示按钮，请手动下载
3. 把新 jar 以 `.jar.part` 的名字放在 mods 文件夹里，并启动一个后台小脚本。**你关闭游戏之后**，脚本才把新 jar 放到位并删除旧 jar（Windows 上游戏运行时 jar 文件被占用，没法直接替换）。下次启动就是新版本

- 只有你点了按钮才会下载，不会静默更新
- 如果脚本没能执行（比如启动器退出时把它一起结束了），下次进游戏时会提示，并给出 `[打开 mods 文件夹]`，手动把 `.jar.part` 改名成 `.jar`、删掉旧 jar 即可
- 开发环境（不是从 jar 运行）不提供自动更新

**国内访问 GitHub 慢时：**
- 检查更新会**同时**向多个来源要同一份很小的版本信息（`update-info` 分支上的 `latest.json`）：GitHub 直连、两个 GitHub 加速代理、jsDelivr 的几个域名，以及 GitHub API；哪个先到、版本最新就用哪个，任何一个慢或打不开都不影响结果
- 聊天里除了 `[下载 jar]`（GitHub）还有 `[加速下载1]` `[加速下载2]`（经代理下载同一个文件）。鼠标悬停能看到链接和这个 jar 的 **SHA-256**，下载后可以核对：`certutil -hashfile 文件名.jar SHA256`
- 加速代理是第三方服务，不保证长期可用。可以在 `config/macro_mod/settings.properties` 里用 `updateMirrors=https://代理A/ https://代理B/`（空格分隔，最多 4 个，必须是 https）换成自己信得过的

## 文件

- 脚本：`config/macro_mod/scripts/<名称>.txt`
- 设置：`config/macro_mod/settings.properties`（热键保存在原版 `options.txt`）

## 支持的版本

| Minecraft | 下载的 jar | Fabric Loader | Fabric API |
| --- | --- | --- | --- |
| 26.2 | `client-utilities-<版本>+mc26.2.jar` | ≥ 0.18.4 | 需要 |
| 26.3 | `client-utilities-<版本>+mc26.3.jar` | ≥ 0.19.3 | 需要 |

每个 Minecraft 版本对应各自的 jar，不能混用（26.3 的输入系统换成了 SDL3，按键码与之前不同）。

## 构建

需要 Java 25，项目自带 Gradle Wrapper：

```bash
./gradlew build -Pmc=26.3   # 或 26.2，默认 26.3
```

产物在 `build/libs/`。共享代码在 `src/main`，各版本差异集中在 `src/compat/mc26_x/.../Compat.java`。