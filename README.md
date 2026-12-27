# NoonWorld

基于《司辰之书》的非官方 Minecraft 模组。使用 Minecraft 1.20.1、Forge 47.4.32 和 Java 17。

打开生存或创造物品栏，点击灯笼查看 13 种力量。悬停查看自身与装备的贡献。主副手与四件护甲各计一次，物品数量不影响数值。

- 用 `/noonworld set @s lantern 2` 设置自身的灯，设为 0 恢复物种默认值。需要管理员权限。
- 用 `/noonworld get @e[type=minecraft:bee,limit=1,sort=nearest]` 查看最近蜜蜂的总值、固有值和装备贡献。
- 物品标签 `noonworld:aspects/edge` 提供刃 1，`noonworld:aspects/edge/3` 提供刃 3。同类取最高值。
- 用 `/give @s minecraft:stick{"noonworld:aspects":{edge:2,moon:1}}` 测试多种性相。物品 NBT 按性相覆盖标签，0 禁用该项。

详细规则见 [性相设计](docs/Aspects.md)。完整数值和变更对照见 [性相验收表](docs/NoonWorld-1.20.1.xlsx)。

## 边境道路

步行穿过主世界遗迹的磁石门拱即可免费前往边境集市。越远的遗迹越可能有路。道路识别遗迹原有的门址和服务器登记的新门，玩家自行仿造的门拱不会开通。在集市穿过门拱即可返回，不需要路引。实体道路只连接主世界和边境，林地仍由入梦流程管理。

每位旅客独立记住出发门和到达的集市。在同一集市折返时优先走原门。没有对应记录时，按当前集市的水平坐标寻找主世界出口。原门损毁、堵塞或越界时，先把目标限制在世界边界内，再在水平两轴各 16 格范围内寻找可用门。没有可用门时，优先选平地，在空处建造双向石拱。遇到水面或落差时补上落脚平台。找不到足够空间就停止通行，保留周围建筑。两端门下须有 3×3 的稳固地面，上方留空四格。

选装 [Immersive Portals for Forge 3.0.7](https://www.curseforge.com/minecraft/mc-mods/immersive-portals-for-forge/files/6368524) 和 Cloth Config API 11.1+ 后，接近门拱可看见彼端。多人游戏需在服务端与客户端同时安装。门面只对开启者生效，最多维持一分钟。门面关闭后可以再次开启。新生成的出口也可以通过门面往返。

开发环境使用 `./gradlew runClient -PwithImmersivePortals` 启用兼容测试。省略该参数即可验证未安装前置时的普通通行。

### 集市人手

一座完整集市有十名巡卫，沿各自岗点周围的街道巡逻，追敌范围限于岗点附近 24 格。其中一名兼任护送。引路人和异乡商人平时离摊超过 8 格会尝试走回，交易、避险和休息优先。巡卫、引路人和异乡商人死亡后，经过一个游戏日，原岗点加载并可安全站立时补员。关闭生物生成会暂停补员。离岗、区块卸载或玩家离开不会触发补员。

护送岗附近 36 格内有玩家且允许生物和流浪商人生成时，可迎来一名流浪商人。商人通常停留两个加载中的游戏日，下一次到访间隔至少三个加载中的游戏日。护送岗换人后沿用原有商人和剩余间隔。

## 开发与许可

使用 `./gradlew build` 构建，`./gradlew runGameTestServer` 运行游戏测试。

代码采用 [LGPL-3.0-only](LICENSE)。Weather Factory 的设定、13 张力量图标和标志适用[第六史社区许可](https://weatherfactory.biz/sixth-history-community-licence/)，详见 [NOTICE](NOTICE)。

<img src="src/main/resources/sixth-history.png" width="160" alt="Sixth History">
