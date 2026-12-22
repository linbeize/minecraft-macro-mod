# 第三方声明 / Third-party notices

Linbei Mod 用到了下面这些项目的代码、协议或设计。

## Skydiao — MIT（含移植的代码和协议）

<https://github.com/SuperShadiao/skydiao>

从 Skydiao 移植 / 改写了以下部分，因此需要保留它的版权声明和许可文本：

- **XSDChat 聊天协议**与客户端（`src/main/java/de/linbei/macro/online/XsdChat*.java`）：数据包格式、连接方式，可以和 Skydiao 用户互通
- **冰洞（Glacite Mineshaft）分享**的数据包格式和流程（`MineshaftShare.java`），以及冰洞类型、尸体种类的对照表
- **隔墙方框渲染**：自定义渲染管线和顶点缓冲的写法（`src/compat/mc26_3/java/de/linbei/macro/compat/WorldMarkers.java`），按 Skydiao 的 `CustomRenderPipeline` / `XSDMappableRingBuffer` 改写（26.2 版本只是空实现）
- **冰洞尸体识别用的头盔物品 ID**（Skydiao 注明这部分来自 Skyblocker）

```
MIT License

Copyright (c) 2026 Super_Shadiao

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## 只参考了功能，没有复制代码

本项目是照着下面这些项目的**行为**自己实现的，没有复制它们的代码：

| 项目 | 许可 | 参考的内容 |
| --- | --- | --- |
| [SkyHanni](https://github.com/hannibal002/SkyHanni) | LGPL-2.1 | 队伍聊天指令（`!warp`、`!allinv`、`!pt`、`!ping`、`!tps`）的行为 |
| [Toggle Sprint Display](https://modrinth.com/mod/toggle-sprint-display)（Aeltumn） | LGPL-3.0 | 疾跑 / 潜行 / 游泳状态显示的行为和设置项；通过反汇编核对过文字样式与显示条件 |
| [Who am I?](https://modrinth.com/mod/whoami)（Foksha） | 元数据写 MIT，附带的许可文件是 MPL-2.0 | 显示自己的名字；通过反汇编看了它改的是哪一处判断 |
| [ResourcePackCached](https://modrinth.com/mod/resourcepackcached)（Furq） | GPL-3.0 | 重进服务器时不重新加载资源包；通过反汇编了解行为，按原版类的流程重新设计实现 |
| [Ghostify](https://github.com/layou233/Ghostify)（layou233） | PolyForm Shield 1.0.0 | Skyblock 提醒、计时、快速拨号、附魔实验台和画面补丁的行为。它的许可证限制用于竞争产品，因此没有使用它的代码、图片、字体或声音；只读过源码来了解行为（触发的聊天内容、时长、物品 ID） |
| [NoammAddons](https://github.com/Noamm9/NoammAddons)（Noamm9） | GPL-3.0 | 自定义法师光束（Mage Beam）的行为和设置项 |
| [Tooltip Scroll](https://modrinth.com/mod/tooltip-scroll)（Provismet） | MIT | 用滚轮和按键移动物品提示的行为和设置项 |
| [Fast IP Ping](https://modrinth.com/mod/fast-ip-ping)（Fallen_Breath） | LGPL-3.0 | 用 IP 连接时跳过反向域名查询的做法 |

## 使用的外部服务

- **XSDChat 服务器**：由 Skydiao 的作者运营，实时聊天和冰洞分享连接到它。内容不加密，使用前请知悉
- **[api.soopy.dev](https://api.soopy.dev/skyblock/chevents/get)**：矿洞事件显示的数据来源
- **GitHub、jsDelivr 与几个第三方 GitHub 加速代理**：检查更新和下载新版本用。代理是第三方服务，下载的文件会用 SHA-256 核对
