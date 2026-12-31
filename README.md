# Linbei Mod

一个 Minecraft **Fabric 客户端模组**（支持 **26.2 / 26.3**），主要给 Hypixel SkyBlock 玩家用：脚本宏、矿洞事件、冰洞分享、Skyblock 提醒和计时、Abiphone 快速拨号、队伍聊天指令、物品提示滚动，以及**自带的检查更新和一键自动更新**。

输入 **`/linbei`**（或按 `F6`）打开界面，所有功能都在里面：左边分类，右边开关，右上角可以搜索。屏幕上的各个显示可以拖动摆放。

![/linbei 设置界面](docs/images/gui-skyblock.png)

> ⚠️ 很多服务器禁止使用自动化宏或自动执行命令，使用前请确认服务器规则，风险自负。本项目与 Mojang、Microsoft、Hypixel 无关。

## 功能一览

| 功能 | 做什么 | 默认 | 在界面的哪一页 |
| --- | --- | --- | --- |
| **脚本宏** | 用简单脚本循环按键、点击和延时；游戏内编辑器有实时语法检查；热键开始 / 暂停 / 停止；视角锁定 | 可用 | 宏 |
| **矿洞事件显示** | 在屏幕上显示矮人矿山 / 水晶洞窟当前和即将开始的事件（如双倍粉末）、剩余时间、大厅数；在地牢里自动隐藏 | 关 | 矿洞 |
| **冰洞（Mineshaft）助手** | 实时聊天（XSDChat，可与 Skydiao 用户互通）；冰洞分享：点一下请求加入、房主一键邀请；尸体和 Littlefoot 隔墙标记（26.3） | 关 | 矿洞、队伍与聊天 |
| **队伍聊天指令** | 队友在队伍聊天发 `!warp` `!allinv` `!pt` `!f7` `!ping` `!tps` 等，你的客户端自动执行 | 开 | 队伍与聊天 |
| **疾跑 / 潜行状态显示** | 屏幕上显示疾跑、潜行、游泳状态（按住还是切换） | 关 | 屏幕显示 |
| **TPS 和 Ping 显示** | 屏幕上一直显示服务器 TPS 和真实延迟，可以只开一个 | 关 | 屏幕显示 |
| **Skyblock 提醒** | 屏幕上方的小胶囊：保命道具无敌时间、Autopet、Spirit 宠物、Ragnarock、RNG 掉落、来过的大厅、服务器 TPS 等 | 开 | 提醒 |
| **Abiphone 快速拨号** | 用方向键在小列表里选联系人直接呼叫 | 开 | Skyblock |
| **自定义法师光束** | 地牢里法师的射线可以改颜色、粗细、时长，或用彩虹色 | 开 | Skyblock |
| **Pickobulus 预览** | 标出技能会炸掉的范围，统计方块、玻璃和冰 | 关 | 矿洞 |
| **物品提示滚动** | 物品说明超出屏幕时用滚轮移动 | 开 | 画面与操作 |
| **聊天工具** | 右键复制整条消息；聊天记录从 100 条扩到 50000 条 | 开 | 队伍与聊天 |
| **显示自己的名字** | 第三人称视角和背包界面里，自己头上也显示名字 | 开 | 画面与操作 |
| **隐藏盔甲** | 不显示自己身上的全部盔甲；可选只隐藏头盔、对其他玩家也生效 | 关 | 画面与操作 |
| **缓存服务器资源包** | 离开服务器后保留已加载的资源包，重进同一个服务器不用再加载；上次服务器的资源包随游戏启动一起加载；换服务器或进单人世界时自动卸掉 | 开 | 网络与更新 |
| **检查更新 / 自动更新** | 启动时检查新版本并列出更新内容；国内访问 GitHub 慢时自动走加速来源；点一下按钮，关游戏后自动换成新版本 | 开 | 网络与更新 |

## 截图

**Skyblock 提醒**：保命道具的无敌时间、RNG 掉落等，显示在屏幕上方；每一种都能单独开关。

| 保命道具计时 | RNG 掉落提醒 |
| :---: | :---: |
| ![Spirit 面具无敌倒计时](docs/images/notice-lifesaver.png) | ![RNG 掉落提醒](docs/images/notice-rng.png) |

![提醒设置页](docs/images/gui-notice.png)

**脚本宏编辑器**：左边管理脚本，右边编写，下方实时检查语法。

![脚本宏编辑器](docs/images/macro-editor.png)

**矿洞事件显示**：区域、事件名、剩余时间和大厅数。

![矿洞事件显示](docs/images/mining-events.png)

**Pickobulus 预览**：标出会炸掉的范围，并统计方块、玻璃和冰。

![Pickobulus 预览](docs/images/pickobulus.jpg)

**自定义法师光束**：颜色、粗细、时长都能调，图为彩虹色。

![彩虹色法师光束](docs/images/mage-beam.jpg)

**隐藏盔甲**：从左到右是关闭、全部隐藏、只隐藏头盔。

![隐藏盔甲对比](docs/images/hide-armor.jpg)

**调整显示位置**（`/linbei hud`）：拖动移动，滚轮缩放。

![调整显示位置](docs/images/hud-edit.jpg)

> 除矿洞事件外，截图都是在单人测试世界（26.3）里拍的，提醒内容为示例。

## 安装

1. 安装 [Fabric Loader](https://fabricmc.net/use/installer/) 和 [Fabric API](https://modrinth.com/mod/fabric-api)（对应你的 Minecraft 版本）
2. 到 [Releases](https://github.com/linbeize/minecraft-macro-mod/releases/latest) 下载**对应 Minecraft 版本**的 jar（`+mc26.2` 或 `+mc26.3`），放进 `.minecraft/mods`
3. 进游戏，输入 **`/linbei`** 或按 **F6** 打开界面

升级时先把 `mods` 里旧的 jar（0.3.15 及更早叫 `client-utilities-…`）删掉再放新的；装上带自动更新的版本之后，以后点聊天里的 **[自动更新]** 就行。

## 快速上手

- **写一个宏**：`/linbei` → 宏 → 宏脚本“打开” → 新建 → 写几行脚本（见下面的“脚本语法”）→ `F8` 开始 / 暂停，`F9` 停止
- **看矿洞事件**：在“矿洞”页打开“矿洞事件显示”，再到“屏幕显示 → 位置和大小”把它拖到喜欢的位置（或直接 `/linbei hud`）
- **用冰洞分享 / 实时聊天**：在“队伍与聊天”页先开“实时聊天”，冰洞分享的开关在“矿洞”页
- **队伍指令**：默认就开着，你当队长时，队友发 `!warp` 就会带队 warp
- **所有命令**：见页面最下面的“命令速查”

---

> 下面是各个功能的详细说明。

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

## 热键（在界面里或 选项 → 控制 → Linbei Mod 里修改）

| 默认键 | 功能 |
| --- | --- |
| F6 | 打开 Linbei Mod 界面 |
| F7 | 切换视角锁定 |
| F8 | 开始 / 暂停 |
| F9 | 停止 |
| → ← ↑ ↓ PageUp PageDown Enter | Abiphone 快速拨号（只在 Hypixel 上） |

Pickobulus 预览、天数和物品提示的按键默认没有设置，可以在界面里对应的一行点一下再按键。

## 宏脚本编辑器（界面的“宏”页，或 `/linbei macro`）

- 左侧脚本列表（滚轮滚动），新建 / 复制 / 删除（删除需点两次确认）
- 右侧编辑器：实时语法检查、鼠标定位、滚轮滚动、Ctrl+A/C/V
  - 默认是**安全编辑器**（不开启输入法），因为开启 IME 会让部分客户端（如 Lunar）崩溃；中文可以 Ctrl+V 粘贴
  - 底栏“输入法”开关可切换到原版编辑器，直接输入中文（设置保存在 `settings.properties` 的 `imeEditor`）
- 名称框 + 保存（Ctrl+S）/ 重命名 / 还原；未保存修改有标记，关闭界面草稿也不会丢
- 底栏：开始/暂停、停止、循环、视角锁定、HUD、热键设置、帮助（`?`）
- 宏停止时，热键运行的就是编辑器里看到的脚本

## Skyblock 提醒和辅助

功能参考 [Ghostify](https://github.com/layou233/Ghostify)，按行为自己实现（它的许可证不允许把代码用到别的项目里，所以没有使用它的任何代码或素材）。

**提醒**（屏幕上方的小胶囊，同时有多条时只显示最重要的一条）：

| 提醒 | 什么时候出现 |
| --- | --- |
| 保命道具计时 | Bonzo 面具、Spirit 面具、凤凰宠物触发后的 3 秒无敌（按服务器 tick 计时，卡服也准）；冷却显示在右上角的功能列表里，换服（比如进下一把地牢）时自动清空，也可以用 `/linbei timer reset` 清除 |
| 保命触发发到队伍 | 默认关。在地牢或 Kuudra 里触发上面三件时，自动在队伍聊天发 `Bonzo Mask used (1/3)`（Spirit Mask、Phoenix Pet 同理）；数字是这一把里三件用过了几件（同一件触发多次只算一件），换服后重新计数 |
| 自动换宠物、Spirit 宠物警告 | Autopet 换宠物时；Spirit 宠物打出伤害时 |
| Ragnarock 计时 | 施法后 10 秒，显示增加的力量 |
| RNG 掉落 | RNG METER 重置时，附带音效。把自己的音乐放到 `config/macro_mod/rng.ogg` 就会改播它 |
| 服务器 TPS | 换世界后几秒；低于 16 或服务器没有响应时一直显示。`/linbei tps` 随时查看 |
| 大厅记录 | 进入之前来过的大厅，显示多久以前来过 |
| 砍树手法 | 在 Moonglade 听到特殊提示音时 |
| Pickobulus 预览 | 拿着有这个技能的镐子时（默认关闭，在“矿洞”页打开） |

**Abiphone 快速拨号**：先打开一次 Abiphone，联系人会记到 `config/macro_mod/contacts.json`。之后按 `→` 打开列表，`↑↓` 选择，`→` 呼叫，`Enter` 收藏，`←` 返回；10 秒不操作自动收起。

**自定义法师光束**：在地牢里把法师的射线画成一条线，可以调颜色（红绿蓝）、粗细、显示时长、逐渐消失和彩虹色，还能隐藏原来的烟花粒子和引导羊。在“Skyblock”页点“预览”可以随时看效果。功能参考 [NoammAddons](https://github.com/Noamm9/NoammAddons) 的 Mage Beam，同样是自己实现。

Ghostify 里会替你操作或改变判定的功能（自动打赏、幽灵镐、零延迟 Dungeonbreaker、长按物品改为切换、短弓不拉弓）**没有收录**：它们可能违反 Hypixel 规则。

## 画面、物品提示和网络

- **物品提示滚动**：滚轮上下移动，`Shift` + 滚轮左右移动；距离、动画速度、方向、按键（可选 WASD）都能调。创造模式物品栏里滚轮仍然用来翻列表。功能参考 [Tooltip Scroll](https://modrinth.com/mod/tooltip-scroll)
- **岩浆 / 细雪里看得更远**、**去掉方块遮挡画面**：默认开启
- **隐藏盔甲**：默认关闭。只改你自己看到的画面，鞘翅照常显示；打开后默认全部隐藏（包括头颅），也可以选「只隐藏头盔」；「其他玩家也隐藏」默认关，NPC 不受影响
- **跳过命令确认窗口**：默认关闭。开启后点击聊天里的命令会直接执行，包括陌生人发来的可点击消息
- **加快 IP 服务器刷新**：用 IP 添加的服务器不再做很慢的反向域名查询。功能参考 [Fast IP Ping](https://modrinth.com/mod/fast-ip-ping)

## 矿洞事件显示

在游戏中显示 Hypixel SkyBlock 矮人矿山 / 水晶洞窟当前和即将开始的事件（剩余时间、大厅数），数据来自 [api.soopy.dev](https://api.soopy.dev/skyblock/chevents/get)。

- 在“矿洞”页开关（或 `/linbei chevents on|off`），用 `/linbei hud` **拖动调整位置**
- 默认关闭；开启后**除了地牢（副本）里自动隐藏，其他地方都显示**；大约每分钟请求一次（在地牢里不请求）。地牢判断：`/locraw` 的 mode 是 `dungeon`（地牢大厅 Dungeon Hub 不算）、Tab 的 `Area:` 行或计分板上的 `The Catacombs`

## Skyblock 功能：冰洞尸体高亮 / 实时聊天 / 冰洞分享

移植自 [Skydiao](https://github.com/SuperShadiao/skydiao)（MIT）。**默认全部关闭**；在界面的“矿洞”和“队伍与聊天”页设置。

- **冰洞尸体高亮**：和 Skydiao 一样，在 Glacite Mineshaft 里用隔墙可见的方框（线框 + 半透明填充）标出尸体（蓝 Lapis / 金 Umber / 灰 Tungsten / 青 Vanguard），Littlefoot 为青色方框加追踪线；进入后在聊天栏汇总尸体数量；右键过的尸体不再显示。不需要开启实时聊天。**隔墙方框支持 MC 26.3**（26.2 只有聊天栏汇总）
- 实时聊天和冰洞分享使用 Skydiao 作者的 XSDChat 服务器，可以和 Skydiao 用户互通

- **实时聊天**：`/xsdc <消息>` 发送一条；只输入 `/xsdc` 进入 / 退出聊天频道（频道内直接打字就发到 XSDChat，命令不受影响）；`/linbei irc on|off` 开关，`/linbei irc block <玩家>` 屏蔽 / 取消屏蔽。加入时标识为 `linbeimod <版本>`
- **冰洞（Glacite Mineshaft）分享**
  - 在矮人矿山 / 水晶洞窟 / 冰洞里时，别人分享会在聊天栏出现醒目的提示（其他地方不显示冰洞广播，只显示聊天），点 **[请求加入]** 即可；房主邀请你后会**自动接受**（`/p leave` + `/p join`，会退出当前队伍）。只接受你请求过的房主在 3 分钟内的邀请
  - 开启“广播我的冰洞”后，刷出 Mineshaft 并进入时自动广播类型和尸体信息；有人请求时点 **[全部邀请]**（`/p leave` → `/p invite` → `/p warp` ×2 → `/p disband`），或开启“自动邀请”
  - 除了上面“你请求过的房主发来的邀请”，收到的消息不会自动执行任何命令；所有自动执行的命令都会在聊天栏显示
- 位置通过进入世界后自动发送一次 `/locraw` 判断（回复会被隐藏），只在开启冰洞相关功能且在 Hypixel 时发送
- 注意：XSDChat 不加密，发送者名字由客户端自报；自动组队命令请自行评估 Hypixel 规则风险

## 聊天

在“队伍与聊天”页开关，默认开启：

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
| `!tps` | 在队伍聊天回复服务器 TPS（最近 10 秒的平均值） | 3 秒冷却 |
| `!f1`…`!f7` `!m1`…`!m7` `!e` | `/joininstance CATACOMBS_FLOOR_…`（`!m` 是 Master Mode，`!e` 或 `!f0` 是入口） | 只有确认你是队长才执行（先用 `/p list` 核实，核实的回复不会显示在聊天里；核实不了就忽略），3 秒冷却；一把还没打完时不执行（会提示），打完出结算后不用出去就能开下一把；可单独关闭 |

- 自己发的 `!allinv` `!ping` `!tps` 和进本指令（`!m7` 等，你得是队长）也会触发（方便自己用）；其余指令（`!warp` `!pt` `!inv`）不会被自己的消息触发；执行的每条命令都会在聊天栏显示
- 队长根据 Hypixel 的组队消息自动判断（加入队伍、转让、解散等）；mod 启动时已经在队伍里、还不知道队长时也会尝试执行，不是队长时 Hypixel 会拒绝
- `/linbei pc` 查看状态，`/linbei pc on|off` 开关，`/linbei pc ignore <玩家>` 屏蔽 / 取消屏蔽某人
- “队伍与聊天”页里有“队伍聊天指令”“!pt 转让队长”“!f7 / !m7 进本指令”“私聊 !inv 自动邀请”四个开关（默认开启）

## 疾跑 / 潜行状态显示

在屏幕上显示你现在的疾跑、潜行、游泳状态，并区分是**按住**还是**切换**（取决于选项 → 控制里的“切换疾跑 / 切换潜行”）。默认关闭，在“屏幕显示”页设置，`/linbei sprint on|off` 直接开关。

- 三种样式：详细（`疾跑 按住`）、简短（`疾跑中`）、图标（表情符号，全部排在同一行）；疾跑 / 潜行 / 游泳可分别开关。游泳姿态时，简短 / 图标样式显示“游泳”而不是“疾跑”（详细样式不变）
- 文字一律是灰色斜体（和原 mod 一致）
- 位置：用 `/linbei hud` **拖动**，自动靠向最近的屏幕角（窗口大小改变时仍贴着那个角）；滚轮调整缩放（50%–300%）

功能参考 [Toggle Sprint Display](https://modrinth.com/mod/toggle-sprint-display)（Aeltumn，LGPL-3.0）。本项目是按功能自己实现的，没有复制它的代码。

## TPS 和 Ping 显示

在“屏幕显示”页打开“显示 TPS”“显示 Ping”（默认关闭），用 `/linbei hud` 拖动位置、滚轮缩放；数值不好时变黄、变红。

- TPS：在 Hypixel 上数服务器每 tick 发来的包，取最近 10 秒的平均值；其他服务器按时间包的间隔估算
- Ping：真实的来回延迟，开启时每 2 秒测一次，取最近 3 次的平均值

## 检查更新

游戏启动时在后台检查一次 GitHub 上的最新 Release，有新版本时，进入世界后在聊天栏提示，可点击打开发布页或直接下载对应 MC 版本的 jar。

- `/linbei update` 随时手动检查
- “网络与更新”页的“自动检查更新”可以关闭（默认开启）
- 提示下面会列出这个版本的**更新内容**（取自发布时版本号 PR 正文里的 `- …` 列表）

### 自动更新

提示里有绿色的 **[自动更新]** 按钮（或输入 `/linbei update install`）：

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

## 命令速查

| 命令 | 作用 |
| --- | --- |
| `/linbei` | 打开界面 |
| `/linbei help` | 列出所有命令 |
| `/linbei macro` | 打开宏脚本编辑器 |
| `/linbei hud` | 调整屏幕上各个显示的位置和大小 |
| `/linbei start` `pause` `stop` `status` `list` `where` | 控制和查看宏 |
| `/linbei load <名称>` `save <名称>` `set <命令; 命令; …>` | 加载 / 保存 / 直接设置脚本 |
| `/linbei repeat\|aimlock\|hud on\|off` | 循环执行 / 视角锁定 / 宏状态显示 |
| `/linbei chevents [on\|off]` | 矿洞事件显示：无参数打开“矿洞”页 |
| `/linbei sprint [on\|off]` | 疾跑 / 潜行状态显示：无参数打开“屏幕显示”页 |
| `/linbei online` | 打开“队伍与聊天”页 |
| `/linbei irc on\|off` `block <玩家>` | 实时聊天开关、屏蔽 / 取消屏蔽 |
| `/xsdc [消息]` | 发一条实时聊天；不带参数进入 / 退出聊天频道 |
| `/linbei pc [on\|off]` `ignore <玩家>` | 队伍聊天指令：状态、开关、屏蔽某人 |
| `/linbei shaft join\|accept\|invite\|broadcast\|debug` | 冰洞分享相关（一般点聊天里的按钮即可） |
| `/linbei tps` | 查看服务器 TPS |
| `/linbei timer reset` | 清除保命冷却计时 |
| `/linbei update [install]` | 检查更新 / 一键自动更新 |

以前的 `/mmacro …` 仍然可用，和 `/linbei …` 完全一样。

## 文件

- 脚本：`config/macro_mod/scripts/<名称>.txt`
- 设置：`config/macro_mod/settings.properties`（热键保存在原版 `options.txt`）
- Abiphone 联系人：`config/macro_mod/contacts.json`；自定义掉落音乐：`config/macro_mod/rng.ogg`
- 自动更新用的小脚本：`config/macro_mod/update/`

## 支持的版本

| Minecraft | 下载的 jar | Fabric Loader | Fabric API |
| --- | --- | --- | --- |
| 26.2 | `linbei-mod-<版本>+mc26.2.jar` | ≥ 0.18.4 | 需要 |
| 26.3 | `linbei-mod-<版本>+mc26.3.jar` | ≥ 0.19.3 | 需要 |

每个 Minecraft 版本对应各自的 jar，不能混用（26.3 的输入系统换成了 SDL3，按键码与之前不同）。26.1 及更早的版本已不再支持。

## 构建

需要 Java 25，项目自带 Gradle Wrapper：

```bash
./gradlew build -Pmc=26.3   # 或 26.2，默认 26.3
```

产物在 `build/libs/`。共享代码在 `src/main`，各版本差异集中在 `src/compat/mc26_x/.../Compat.java`。

## 致谢与许可

- **[Skydiao](https://github.com/SuperShadiao/skydiao)**（MIT，Super_Shadiao）：XSDChat 聊天协议、冰洞分享、隔墙方框的渲染写法，都是从它移植 / 改写的。实时聊天连接的是它作者运营的 XSDChat 服务器
- **[SkyHanni](https://github.com/hannibal002/SkyHanni)**（LGPL-2.1）：队伍聊天指令的行为参考，按行为自己实现，没有复制代码
- **[Toggle Sprint Display](https://modrinth.com/mod/toggle-sprint-display)**（Aeltumn，LGPL-3.0）：疾跑 / 潜行状态显示的行为参考，同样是自己实现
- **[Ghostify](https://github.com/layou233/Ghostify)**（layou233）、**[NoammAddons](https://github.com/Noamm9/NoammAddons)**（Noamm9）、**[Tooltip Scroll](https://modrinth.com/mod/tooltip-scroll)**（Provismet）、**[Fast IP Ping](https://modrinth.com/mod/fast-ip-ping)**（Fallen_Breath）：Skyblock 提醒和辅助、法师光束、物品提示滚动、IP 服务器刷新的行为参考，同样是自己实现
- **[api.soopy.dev](https://api.soopy.dev/skyblock/chevents/get)**：矿洞事件的数据来源

第三方的许可文本和详细说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。本项目自己的代码暂时没有指定开源许可证。

## 反馈

问题和建议请到 [Issues](https://github.com/linbeize/minecraft-macro-mod/issues) 提。
