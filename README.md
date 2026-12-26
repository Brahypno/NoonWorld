# NoonWorld

基于《司辰之书》的非官方 Minecraft 模组。使用 Minecraft 1.20.1、Forge 47.4.32 和 Java 17。

打开生存或创造物品栏，点击灯笼查看 13 种力量。悬停查看自身与装备的贡献。主副手与四件护甲各计一次，物品数量不影响数值。

- 用 `/noonworld set @s lantern 2` 设置自身的灯，设为 0 恢复物种默认值。需要管理员权限。
- 用 `/noonworld get @e[type=minecraft:bee,limit=1,sort=nearest]` 查看最近蜜蜂的总值、固有值和装备贡献。
- 物品标签 `noonworld:aspects/edge` 提供刃 1，`noonworld:aspects/edge/3` 提供刃 3。同类取最高值。
- 用 `/give @s minecraft:stick{"noonworld:aspects":{edge:2,moon:1}}` 测试多种性相。物品 NBT 按性相覆盖标签，0 禁用该项。

详细规则见 [性相设计](docs/Aspects.md)。完整数值和变更对照见 [性相验收表](docs/NoonWorld-1.20.1.xlsx)。

## 边境道路

在主世界遗迹中空主手右键门拱下的磁石。路仍通行时，彼端是边境的一座集市。回程在集市门下使用磁石，返回地点按玩家单独保存。道路只连接主世界与边境，林地没有实体入口。

默认可直接跨维度旅行。若想透过门洞看到彼端并步行穿越，可选装 [Immersive Portals for Forge 3.0.7](https://www.curseforge.com/minecraft/mc-mods/immersive-portals-for-forge/files/6368524) 和 Cloth Config API 11.1+，多人游戏需在服务端与客户端同时安装。门面只对开启者生效，最多维持一分钟。门面关闭后可以再次开启，已记录的回程仍然有效。

开发环境使用 `./gradlew runClient -PwithImmersivePortals` 启用兼容测试。省略该参数即可验证未安装前置时的普通通行。

## 开发与许可

使用 `./gradlew build` 构建，`./gradlew runGameTestServer` 运行游戏测试。

代码采用 [LGPL-3.0-only](LICENSE)。Weather Factory 的设定、13 张力量图标和标志适用[第六史社区许可](https://weatherfactory.biz/sixth-history-community-licence/)，详见 [NOTICE](NOTICE)。

<img src="src/main/resources/sixth-history.png" width="160" alt="Sixth History">
