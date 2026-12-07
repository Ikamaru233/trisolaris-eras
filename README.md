# 《乱纪元 / Trisolaris Eras》

> **Minecraft `1.21.1` · NeoForge `21.1.x` · Java `21` · Mod ID: `trisolaris_eras` · v1.2.0**
>
> **关于本项目 / Vibe Coding 说明**：本模组为 **Vibe Coding** 实践产物，由人类作者提出玩法设想、体验反馈与验收方向，代码、2D 像素美术贴图、JSON 数据包与多轮实机调优由 **Antigravity（Google DeepMind）** 全流程协作生成与构建。

面向多人联机科技整合包的 **「多恒星乱纪元生存 × 野外矿点抗灾维保 × 绿袍村民算力与五色糖科研 × 终局双路线」** 核心世界引擎。

---

## 核心理念与定位

- **生存模式 100% 零指令游玩**：`/era` 仅供 OP 调试与测试；正常生存中的所有操作（查纪元与告警、脱水休眠、矿点命名/超频/抢修、征召村民入机柜、喂糖点科技树、热泵冷热切换、终局破锁与改造单星）全部通过专属物品、功能方块、合成配方与 8 套深空科技 GUI 完成。
- **四大主干玩法**：
  1. **多恒星乱纪元与三日天象引擎**：6 大纪元平滑天象插值、联机防坐牢保护、全员脱水 75% 三日飞旋快进、分帧护机器大撕裂。
  2. **野外矿点抗灾维保体系**：跨群系战略晶体采掘 + 离线卸载区块虚拟运行告警 + 前期人力抢修 → 后期全自动维保与火种庇护圈。
  3. **人列算力机柜 + 5 色矩阵糖科研主脑**：绿袍傻子村民（40 FLOPS 金框特化）与电子超算共建全服算力网，驱动 JSON 数据化 4 阶 14 节点树状科技树。
  4. **终局双路线**：通过三星轨道控制器将世界永久改造为单星恒稳系统，或配合太空模组与 KubeJS 走星际迁徙路线。
- **克制边界**：不做三体原著黑暗森林/执剑人/水滴/二向箔剧情，不破坏主世界底层地形噪声，不重复造 Create / Mekanism 通用加工机。

---

## 六大纪元与抗灾生存速查

| 纪元 ID | 中文名 | 核心环境机制 | 推荐抗灾应对 |
| :--- | :--- | :--- | :--- |
| `stable` | **恒纪元** | 温和无惩罚；露天自动唤醒脱水中的玩家；新存档首轮默认 1.5× 新手保护时长。 | 发展基建、部署野外矿点、收集村民。 |
| `cryo` | **极寒冰封** | 露天无 5 格 `#heat_sources` 迅速积攒失温（附带细雪结霜视效、缓慢/挖掘疲劳与冻伤）；露天岩浆高速连锁冻结为**脆壳黑曜石**，露天水面结冰；敌对生物获额外寒甲与减速攻击。 | 火源 5 格、**热泵压缩机（制热）**、**便携暖炉**（带蓄能条）、**恒温防护衣** / **统御战甲**。 |
| `scorch` | **三日凌空** | **白昼三日当空**，白天露天积攒中暑（附带灼热边缘视效，100% 点燃），露天作物白昼停长并小概率枯萎，亡灵免晒狂化；**夜晚可安全降温、外出抢收或睡觉**。 | 玻璃温室（作物与玩家皆防晒）、**热泵压缩机（制冷制胶囊）**、**压缩冷却包**（带蓄能条）、**恒温防护衣** / **统御战甲**。 |
| `zero_g` | **失重天穹** | 重力 `-75%` + 周期低重力潮汐漂移；天空 `Y=175~215` 刷新 **3 种立体浮空残骸**（坠毁残骸/紫水晶陨石核/悬链补给舱，自带地面可见光柱粒子）。 | **磁力重力靴** / **统御战甲**（稳住失重脚感，并免疫大撕裂潮汐上拉）。 |
| `eclipse` | **蚀日暗潮** | 永夜日蚀；地表 `Y > 40` 弥漫毒瘴与黑暗压暗，`Y < 0` 深层洞穴完全清澈；地表怪物索敌大幅拉长，并概率刷新**「暗潮影猎者」**精英（掉落暗影晶簇）。 | **毒瘴过滤面罩** / **统御战甲**（含夜视）、深入地下 `Y < 0` 或进入庇护核心范围。 |
| `emp` | **磁暴逆流** | 高频干雷暴（凝结雷霆琥珀）；穿 `#metallic_armor` 露天积攒静电引雷；苦力怕自动充能为高压苦力怕，概率刷新**「雷涌过载者」**精英；末影珍珠偏移。 | **绝缘护腿** / **统御战甲**（全身免疫静电引雷）。 |

> **抗灾套装演进路线**：前中期 4 件特勤装（面罩/恒温衣/绝缘护腿/重力靴）零槽位冲突且**穿齐 4 件触发套装增幅**；T4 后期可锻造升级为 4 件**「统御星环全能战甲（Aegis Suit）」**，一套全免六大纪元灾害 + 移速/全纪元常驻夜视（默认 `N` 键一键开关，不误删药水）/抗摔全面拉满！

### 脱水休眠、混沌天象仪与分帧大撕裂

- **脱水休眠（`干纤维席`）**：右键原地进入无敌锁定休眠；队友泼水桶/喷溅水瓶即可唤醒；长按潜行 3 秒强行自醒；全服在线非旁观玩家达到 **75%** 同时脱水触发三日飞旋快进（**恒纪元与乱纪元均支持快进**，可配置关闭）。
- **三体式随机纪元时长 × 科技历法迷雾**：恒纪元与乱纪元时长默认按**三角分布**随机波动（随科技进程与混沌度平滑拉开跨度，首轮恒纪元与单人保护自动护航，三星控制器手动调谐保持稳定基准时长）；倒计时精度随科技演进逐级解锁：**T0 盲测 `??:??`（最后 30~90s 预兆警报）→ 本轮机柜观星 100% 临时精确 → T1「天体轨道推演」模糊区间 → T3「硅基超算架构」超算自动解码 + 分钟精算 → T4「统一场论」永久精确 `MM:SS` + 下轮长短预判 → 永恒单星 `∞`**（可通过 `calendarFogMode` 与 `randomizeEraDurations` 一键配置）。
- **混沌天象仪（`chaos_orrery`）**：前期 HUD 隐藏精确混沌数值；部署「混沌天象仪」后全服解锁常驻精确混沌度与 `↑/↓` 趋势箭头，并在历法盲测期提供定性阶段提示（`初期 / 中段 / 尾声`）。
- **星象工程目镜（`stellar_goggles`）**：可佩戴于头盔槽、Curios `head` 饰品槽或手持（星历终端手持同样有效），客户端 3D 线框透视附近**庇护核心穹顶、热泵供暖/制冷圈、自动维保覆盖圈**及**三星轨道控制器 3×3×3 多方块蓝图投影**。
- **分帧大撕裂**：巨日贴脸 + 震屏 + 地鸣 + 强力潮汐上拉与 5×5 锯齿裂谷深切。服务端每 Tick 限流（默认 60 块），飞升 `BlockDisplay ≤ 150`，且**强制跳过所有 `BlockEntity`、末地传送门框架、`#rip_immune`、不可破坏方块与庇护圈**。

---

## 核心工业与科研玩法

### 1. 野外矿点核心（`outpost_miner`）与战略晶体分布

部署在 `#miner_valid_bases`（如紫水晶块、浮冰、深板岩、镶金黑石等）基座上可获 **+50% 采掘速度**；即使玩家返回主基地导致矿点区块卸载，服务端仍以 `O(1)` 虚拟仿真持续产矿与判定乱纪元故障，第一时间点亮 HUD `⚠ X 处矿站告警`，赶赴现场加载区块瞬间自动将暂存晶体刷入 3×3 输出槽。

| 战略晶体 | 矿点产区 / 条件 | 额外野外获取途径 |
| :--- | :--- | :--- |
| `astral_fragment`（星象残片） | 普通群系保底产出 | 地牢/神殿/雪屋宝箱、精英怪掉落、机柜观星 100% 副产 |
| `frost_core_crystal`（霜核晶体） | 冰原/雪坡等寒冷群系（`#c:is_icy` / `#c:is_cold/overworld`） | — |
| `corona_silicon`（日冕硅晶） | 沙漠/恶地等炎热群系（`#c:is_desert` / `#c:is_badlands` / `#c:is_hot/overworld`） | — |
| `stardust_core`（星尘核心） | 高空矿点（`Y ≥ 120`） | 失重纪元 `Y=180~220` 浮空残骸战利品桶 |
| `shadow_cluster`（暗影晶簇） | 深层洞穴矿点（`Y < 0`） | 蚀日暗潮「暗潮影猎者」精英掉落 |
| `thunder_amber`（雷霆琥珀） | 高山群系（`#c:is_mountain` / `Y ≥ 95`） | 磁暴纪元干雷击点凝结、「雷涌过载者」精英掉落 |
| `roche_shard`（洛希碎晶） | `Y ≤ -48` 深渊矿点乱纪元**超频**伴生；大撕裂期间高产 | 终极大撕裂裂谷底部大量凝结生成 |

- **3 档工业升阶（`Mk.I → Mk.II → Mk.III`）**：野外矿点核心、热泵压缩机、自动维保单元与电子超算均支持使用**二阶/三阶升级模组**右键原地升阶（保留库存、命名与管道，同步切换钢青 / 鎏金 / 量子紫非完整工业外观，拆毁时自动返还已装模组）。
- **终局 3×3×3 多方块巨构**：**三星轨道控制器**需配合 16 块 **`轨道聚能框架（orbital_coil_frame）`** 搭建 3×3×3 轨道共振构型（底座 8 块环绕 + 四角 2 格高聚能柱，可用工程目镜透视蓝图），成型后方可启动 6 纪元手动调谐、破除 85% 混沌锁与永久单星重塑。
- **自动化友好**：所有核心方块实体均注册了标准 NeoForge `Capabilities.EnergyStorage.BLOCK`（FE）与 `Capabilities.ItemHandler.BLOCK`，原生兼容漏斗、Create、Mekanism、AE2；同时支持红石比较器信号输出（矿机故障输出满信号 `15`）。

### 2. 人列计算阵列（`villager_compute_rack`）与 5 色矩阵糖科研树

使用 `村民征召胶囊`（或软依赖 `Easy Villagers` 村民物品）将成年村民装入机柜 3×3 槽位：

- **绿袍傻子（Nitwit）**：巅峰基础算力 **`40 FLOPS`**（GUI 槽位自动绘制金色高亮边框）；
- **图书管理员（Librarian）**：`15 FLOPS`，且每名使本机柜总算力 **`+15%`**、耗粮 **`-15%`**；
- **制图师（Cartographer）**：`15 FLOPS`，观星解码满 `100%` 时全服自动广播稀有矿脉/残骸坐标；
- **其他职业**：`15 FLOPS`。高负荷吞糖时消耗槽位食物（断粮降频 `-50%`），三日凌空未散热过热降频 `-50%`。
- **电子超算机柜（`electronic_supercomputer`）**：通电即提供 `120 / 260 / 520 FLOPS`（Mk.I / Mk.II / Mk.III，解锁 `硅基超算架构` 后全阶翻倍至 `240 / 520 / 1040 FLOPS`），免粮免过热。

在 **科研矩阵主脑（`research_lab`）** 中喂入 5 色矩阵糖（蓝/冰蓝/金红/紫/绿）并满足全服算力门槛，即可在可拖拽树状画布中解锁全服共享的 4 阶 14 个核心科技，最终解锁 **三星轨道控制器（`stellar_manipulator`）** 的 6 纪元手动调谐、破除 85% 混沌锁开启终极大撕裂，以及**永久单星重塑**。

---

## 联机防坐牢机制与配置

服务端配置位于 `<world>/serverconfig/trisolaris_eras-server.toml`，客户端配置位于 `config/trisolaris_eras-client.toml`：

- **0 人在线完全冻结**：服务器无人时纪元时钟与混沌度完全停止。
- **单人保护（`soloProtectionThreshold`，默认 `1`）**：在线人数 ≤ 阈值时禁止混沌度自然上升，并屏蔽连续双乱纪元与随机大撕裂。
- **波浪式混沌上限（`naturalChaosCap`，默认 `85.0`）**：自然混沌上限锁死 85%，高危纪元/大撕裂结束后自动回落 15%~20%；仅玩家主动破锁后突破至 100%。
- **60 秒重生庇护（`respawnGraceSeconds`，默认 `60`）**：玩家死亡重生后自动获得 60 秒环境免疫缓冲，防止原地循环死。
- **维度白名单（`affectedDimensions`）**：默认 `["minecraft:overworld"]`，可按整合包自由扩展或限制维度。
- **光影兼容开关（`enableCustomSkyRenderer`）**：客户端一键关闭自定义三日天空以兼容外部光影包，雾色与 HUD 依然独立生效。

---

## 整合包与跨模组联动开发指南

### 1. 数据驱动 Tag（1.21.1 单数路径）

- **物品标签**（`data/trisolaris_eras/tags/item/`）：`metallic_armor`、`insulated_armor`、`thermal_armor`、`cooling_armor`
- **方块标签**（`data/trisolaris_eras/tags/block/`）：`heat_sources`、`rip_immune`、`miner_valid_bases`

### 2. 自定义 JSON 科研节点（`data/<namespace>/research/<id>.json`）

整合包可通过数据包增删改科研树节点，执行 `/reload` 自动同步至所有在线客户端：

```json
{
  "name_key": "research.my_pack.rocket_propulsion.name",
  "desc_key": "research.my_pack.rocket_propulsion.desc",
  "tier": 4,
  "x": 462,
  "y": 78,
  "prerequisites": ["trisolaris_eras:unified_field_theory"],
  "matrices": { "blue": 20, "corona": 20, "unified": 10 },
  "min_flops": 650,
  "compute_work": 3600
}
```

### 3. 公开 API、事件与四大软依赖插件

- **原生软依赖支持**（自动检测 `ModList.isLoaded`，无硬依赖）：
  - **Curios API（9.x）**：`stellar_goggles` 可佩戴于 `head` 槽，`pocket_warmer` 与 `cooling_pack` 可佩戴于 `belt` / `charm` 槽（自动同步充能进度条并持久化存档，严格不将护甲件加入饰品槽）。
  - **Jade（15.x）**：原生 `@WailaPlugin`，准星直显矿站工况/超频、机柜算力/降频原因/观星进度、科研进度、庇护核心续航及脱水标记玩家名。
  - **Easy Villagers**：村民机柜直接识别并读取 `easy_villagers:villager` 职业与绿袍傻子加成。
  - **KubeJS（1.21.1）**：开箱调用 `com.trisolaris.api.TrisolarisAPI` 并监听 `EraChangeEvent.Pre/Post`、`ShelterCheckEvent`、`GreatRipFissureEvent.Pre`、`ResearchUnlockEvent`。

```javascript
// kubejs/server_scripts/trisolaris_integration.js (Minecraft 1.21.1 + KubeJS)
const KubeJSCompat = Java.loadClass('com.trisolaris.compat.KubeJSCompat')
const TrisolarisAPI = Java.loadClass('com.trisolaris.api.TrisolarisAPI')
const ShelterCheckEvent = Java.loadClass('com.trisolaris.api.event.ShelterCheckEvent')

// 脚本顶部务必先清理旧回调，防止多次 /reload 重复触发
KubeJSCompat.clearListeners()

// 1. 监听全服科技解锁
KubeJSCompat.onResearchUnlocked(event => {
  const level = event.getLevel()
  if (event.getResearchIdString() === 'trisolaris_eras:single_star_ascension') {
    level.getServer().tell('§6[整合包] §e恒星系重塑工程完成，星际航行阶段已解锁！')
  }
})

// 2. 监听纪元切换，并调用 TrisolarisAPI 查询世界科技与单星状态
KubeJSCompat.onEraChanged(event => {
  const level = event.getLevel()
  const era = TrisolarisAPI.getCurrentEraName(level)
  const singleStar = TrisolarisAPI.isSingleStarMode(level)
  const unlocked = TrisolarisAPI.isResearchUnlocked(level, 'biosphere_domes')
  console.info(`[Trisolaris] Era=${era}, SingleStar=${singleStar}, Biosphere=${unlocked}`)
})

// 3. 跨模组防灾联动：穿戴外部太空头盔自动视为处于庇护态
NativeEvents.onEvent(ShelterCheckEvent, event => {
  const player = event.getPlayer()
  if (player && player.headArmorItem.id === 'ad_astra:space_helmet') {
    event.setSheltered(true)
  }
})
```

---

## OP 调试指令（需权限等级 2）

| 指令 | 说明 |
| :--- | :--- |
| `/era status` | 查看当前纪元、倒计时、下轮纪元、混沌度、单星/大撕裂状态、全服算力、矿站与科研统计 |
| `/era set <stable\|cryo\|scorch\|zero_g\|eclipse\|emp>` | 立即切换至指定纪元 |
| `/era next` | 立即推进至下一轮纪元 |
| `/era time <seconds>` | 设置当前纪元剩余秒数 |
| `/era chaos <0~100>` | 设置世界混沌度（超过 85 自动解锁上限） |
| `/era rip <start\|stop>` | 手动开启或中止分帧大撕裂 |
| `/era rehydrate [player]` | 强制唤醒脱水中的玩家 |
| `/era research <list\|unlock <node>\|reset>` | 查看、解锁或重置全服科研进度 |
| `/era single_star <true\|false>` | 切换单星恒稳系统状态 |

---

## 从源码构建

需要 **Java 21** 与 Gradle Wrapper：

```bash
# 构建发布 JAR（输出至 build/libs/trisolaris_eras-1.2.0.jar）
./gradlew build

# 启动开发环境客户端 / 服务端
./gradlew runClient
./gradlew runServer
```

## License

MIT License
