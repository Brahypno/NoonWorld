# NoonWorld

基于《司辰之书》的非官方 Minecraft 模组。使用 Minecraft 1.20.1、Forge 47.4.32 和 Java 17。

打开生存或创造物品栏，点击灯笼查看 13 种力量。悬停查看自身与装备的贡献。主副手与四件护甲各计一次，物品数量不影响数值。

- 用 `/noonworld set @s lantern 2` 设置自身的灯，设为 0 清除。需要管理员权限。
- 物品标签 `noonworld:aspects/edge` 提供刃 1，`noonworld:aspects/edge/3` 提供刃 3。同类取最高值。
- 用 `/give @s minecraft:stick{"noonworld:aspects":{edge:2,moon:1}}` 测试多种性相。物品 NBT 按性相覆盖标签，0 禁用该项。

使用 `./gradlew build` 构建，`./gradlew runGameTestServer` 运行游戏测试。

代码采用 [LGPL-3.0-only](LICENSE)。Weather Factory 的设定、13 张力量图标和标志适用[第六史社区许可](https://weatherfactory.biz/sixth-history-community-licence/)，详见 [NOTICE](NOTICE)。

<img src="src/main/resources/sixth-history.png" width="160" alt="Sixth History">
