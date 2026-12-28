"""Generate both bridge spans. Run with nbtlib 2.0.4, like generate_market.py."""
from nbtlib import Byte, Compound, Float, Int, List, String
from generate_market import blocks, fill, people, post, put, save_piece, tiles, villager


def span(far):
    blocks.clear()
    tiles.clear()
    people.clear()
    # The seam bisects z=0. Two additional rows catch people if the road closes.
    for z in range(-12, 3):
        width = 4 if z < -8 else 3
        fill(-width, 1, z, width, 6, z, "air")
        for x in range(-width, width+1):
            if abs(x) >= 3:
                put(x, 0, z, "stone_bricks")
            elif abs(x) == 2 or z in (-9, -5):
                put(x, 0, z, "stripped_dark_oak_log", axis="x" if z in (-9, -5) else "z")
            else:
                put(x, 0, z, "spruce_planks")
    put(0, 0, 0, "lodestone")
    for side in (-1, 1):
        x = 3*side
        for z in range(-8, 3):
            put(x, 1, z, "dark_oak_fence", north="true", south="true")
        for z in (-8, -4):
            put(x, 1, z, "polished_blackstone_bricks")
            put(x, 2, z, "redstone_lamp", lit="false")
            put(x, 3, z, "waxed_oxidized_cut_copper_slab", type="bottom")
        for z in (-12, -9):
            post(4*side, z, 1, 3, "dark_oak_log", axis="y")
            put(4*side, 4, z, "cut_sandstone_slab", type="bottom")
        if far:
            for dx in range(1, 5):
                for z in range(-12, -8):
                    color = "white" if dx % 2 else ("orange" if side > 0 else "cyan")
                    put(dx*side, 4, z, color+"_wool")
            put(2*side, 3, -9, "lantern", hanging="true")
            put(3*side, 1, -9, "barrel", facing="up")
        else:
            put(4*side, 4, -9, "cut_sandstone")
            put(4*side, 5, -9, "lantern", hanging="false")
    # A solid, non-interactive stop beyond the plane; the near barrier lifts on approach.
    for x in range(-2, 3):
        for z in (-8, 2):
            put(x, 1, z, "dark_oak_fence", east="true", west="true")
    if far:
        villager(-2, -10, "trader")
        trader = people[-1][2]
        trader["NoAI"] = Byte(1)
        trader["Rotation"][0] = Float(0)
        trader["Tags"] = List[String]([String("noonworld.bridge_trader")])
        people.append((2, -10, Compound(id=String("minecraft:llama"), NoAI=Byte(1),
                       PersistenceRequired=Byte(1), Variant=Int(2), Tame=Byte(1),
                       DecorItem=Compound(id=String("minecraft:blue_carpet"), Count=Byte(1)))))
    save_piece("bridge_landing" if far else "broken_bridge", -4, -12, 9, 15, market=False)


if __name__ == "__main__":
    span(False)
    span(True)
