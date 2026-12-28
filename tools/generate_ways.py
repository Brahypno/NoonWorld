"""Run from the repository root with nbtlib 2.0.4. South faces the approach."""
from generate_market import blocks, fill, people, post, put, save_piece, tiles

AIR = "air"
DARK = "dark_oak_log"
WOOD = "spruce_planks"
STONE = "stone_bricks"
MOSS = "mossy_stone_bricks"
BEAM = "stripped_spruce_log"
BASALT = "polished_basalt"


def ground(left, right, end, material, height=6):
    blocks.clear()
    tiles.clear()
    people.clear()
    fill(left, 0, 0, right, 0, end, material)
    fill(left, 1, 0, right, height, end, AIR)


def save(name):
    x = [p[0] for p in blocks]
    save_piece(name, min(x), 0, max(x)-min(x)+1, max(p[2] for p in blocks)+1, market=False)


def threshold(material, height, z=2):
    put(0, 0, z, "lodestone")
    put(0, 0, z+1, "polished_andesite")
    for s in (-2, 2):
        post(s, z, 1, height, material)
    assert all(blocks[x, y, z+i][0] == AIR for i in (-1, 0, 1)
               for x in (-1, 0, 1) for y in range(1, 5))


def inn(away):
    ground(-5, 5 if away else 10, 11 if away else 15, WOOD, 8)
    end = 9 if away else 12
    for side in (-1, 1):
        fill(5*side, 1, 2, 5*side, 5, end, "oak_planks")
        fill(5*side, 2, 4, 5*side, 3, end-2, "glass")
        for z in (2, 6, end):
            post(5*side, z, 1, 5, DARK)
        for z in (3, end-1):
            put(3*side, 4, z, "lantern", hanging="true")
        fill(side*3, 0, 2, side*3, 0, end, BEAM, axis="z")
        fill(side*2, 1, 2, side*5, 4, 2, "oak_planks")
        fill(side*2, 1, end, side*5, 4, end, "oak_planks")
        post(side*2, end, 1, 4, DARK)
        put(side*3, 1, end-1, "oak_stairs", facing="south")
    fill(-5, 5, 2, 5, 5, end, DARK, axis="x")
    for x in range(-5, 6):
        fill(x, 6, 1, x, 8-abs(x)//2, end+1, "dark_oak_planks")
    fill(-2, 5, 2, 2, 5, 2, "stripped_oak_log", axis="x")
    fill(-1, 0, 4, 1, 0, end-1, "red_wool" if not away else "cyan_wool")
    fill(-4, 1, 5, -3, 1, 7, "bookshelf")
    put(-3, 2, 5, "lantern")
    put(-3, 2, 7, "flower_pot")
    put(-4, 1, 3, "barrel", facing="east")
    for z in (5, 6, 7):
        fill(3, 1, z, 4, 1, z, "bricks")
    post(4, 6, 2, 8, "bricks")
    put(3, 2, 6, "campfire", lit="true")
    for z in (5, 7):
        post(3, z, 2, 3, "bricks")
    put(3, 3, 6, "bricks")
    if not away:
        for x in (6, 10):
            for z in (3, 9):
                post(x, z, 1, 3, DARK)
            fill(x, 1, 4, x, 1, 8, "oak_fence")
        fill(6, 4, 3, 10, 4, 9, "spruce_slab", type="bottom")
        fill(7, 1, 3, 9, 1, 3, "hay_block")
        for z in (9, 10):
            for x in (3, 4):
                put(x, 1, z, "white_bed", facing="east", part="head" if x == 4 else "foot")
    threshold(BEAM, 4)
    save("bounds_inn" if away else "lost_inn")


def arches():
    for variant, name in enumerate(("nameless_arch", "fallen_arch", "bare_pillars")):
        ground(-4, 4, 6, "andesite", 7)
        for s in (-1, 1):
            fill(s, 0, 0, s, 0, 6, "cobblestone")
            h = 5 if variant == 0 or (variant == 1 and s < 0) else 3
            post(s*2, 3, 1, h, STONE)
            put(s*2, h+1, 3, "stone_brick_slab", type="bottom")
            for z in (2, 4):
                put(s*2, 1, z, MOSS)
                put(s*2, 2, z, "lantern")
        if variant == 0:
            fill(-1, 5, 3, 1, 5, 3, STONE)
            put(0, 5, 3, "chiseled_stone_bricks")
            fill(-1, 6, 3, 1, 6, 3, "stone_brick_slab", type="bottom")
        if variant == 1:
            put(-1, 5, 3, "cracked_stone_bricks")
            put(3, 1, 4, "cracked_stone_bricks")
            put(3, 1, 5, "stone_brick_slab", type="bottom")
        threshold("chiseled_stone_bricks", 1, 3)
        save(name)


def tunnel(away):
    left, end = (-4, 10) if away else (-9, 15)
    rock = "red_sandstone" if away else "stone"
    ground(left, 4, end, "cobblestone", 7)
    fill(left+1, 1, 0, 3, 6, end-2, rock)
    fill(left+2, 7, 1, 2, 7, end-3, "terracotta" if away else "andesite")
    turn = -6
    fill(-1, 1, 1, 1, 4, end if away else 9, AIR)
    if not away:
        fill(turn-1, 1, 7, 1, 4, 9, AIR)
        fill(turn-1, 1, 8, turn+1, 4, end, AIR)
        fill(2, 1, 6, 2, 3, 8, AIR)
        put(2, 1, 7, "barrel", facing="west")
        put(2, 2, 7, "lantern")
    for x, z in [(0, 2), (0, 5)] + ([(0, 8)] if away else [(turn, 12)]):
        for s in (-2, 2):
            post(x+s, z, 1, 4, DARK)
        fill(x-2, 5, z, x+2, 5, z, DARK, axis="x")
        if z != 2:
            put(x, 4, z, "lantern", hanging="true")
    if not away:
        for x in (-3, -6):
            put(x, 4, 8, "lantern", hanging="true")
        fill(-6, 0, 8, 0, 0, 8, "andesite")
        fill(-6, 0, 9, -6, 0, end, "andesite")
    fill(0, 0, 4, 0, 0, 8, "andesite")
    for x in (-2, 2):
        put(x, 2, 4, "ochre_froglight")
    threshold(BASALT, 4)
    save("bounds_passage" if away else "mountain_passage")


def dock(away):
    ground(-4 if away else -11, 4, 11 if away else 14, WOOD)
    if not away:
        # Open water on both sides of the pier, with the beacon at the landward end.
        for p in list(blocks):
            x, y, z = p
            if abs(x) > 2 and z < 6:
                del blocks[p]
        for y in range(1, 14):
            color = "red_terracotta" if y in (5, 6, 10, 11) else "calcite"
            fill(-10, y, 7, -4, y, 13, color)
            fill(-9, y, 8, -5, y, 12, AIR)
            put(-7, y, 8, "ladder", facing="south")
        fill(-4, 1, 9, -4, 3, 11, AIR)
        put(-9, 1, 10, "barrel", facing="east")
        fill(-11, 14, 6, -3, 14, 14, "dark_oak_planks")
        fill(-9, 15, 8, -5, 17, 12, "glass")
        fill(-8, 15, 9, -6, 17, 11, "sea_lantern")
        fill(-10, 18, 7, -4, 18, 13, "dark_oak_slab", type="bottom")
        put(-7, 14, 8, AIR)
    else:
        for x in (-4, 4):
            for z in (6, 10):
                post(x, z, 1, 3, DARK)
            for i in range(3):
                fill(x-i*(1 if x>0 else -1), 4, 6, x-i*(1 if x>0 else -1), 4, 10,
                     "white_wool" if i == 1 else "light_blue_wool")
            put(x, 1, 7, "barrel", facing="up")
            put(x, 1, 8, "barrel", facing="up")
    for x in (-2, 2):
        for z in (2, 5, 8):
            post(x, z, 1, 2, DARK)
            put(x, 3, z, "lantern")
        for z in (3, 4, 6, 7):
            put(x, 1, z, "spruce_fence", north="true", south="true")
    fill(-2, 1, 0, 2, 1, 0, "spruce_fence", east="true", west="true")
    threshold(DARK, 2)
    save("bounds_wharf" if away else "solitary_light")


def crypt(away):
    width = 4 if away else 6
    ground(-width, width, 12, "tuff" if away else "podzol")
    for s in (-1, 1):
        fill(s*width, 1, 0, s*width, 1, 12, "mossy_cobblestone_wall")
        for z in (6, 9):
            for x in ([2] if away else [2, 4]):
                post(s*x, z, 1, 2, "deepslate_tiles")
                put(s*x, 2, z, "chiseled_deepslate")
                put(s*x, 1, z+1, "stone_brick_slab", type="bottom")
            put(2*s, 3, z, "soul_lantern")
    fill(-1, 0, 0, 1, 0, 12, "andesite")
    fill(-4, 1, 0, 4, 3, 4, MOSS)
    fill(-3, 4, 0, 3, 4, 4, "cracked_stone_bricks")
    fill(-2, 5, 0, 2, 5, 4, "deepslate_tiles")
    fill(-1, 1, 1, 1, 4, 4, AIR)
    for x in (-2, 2):
        put(x, 2, 4, "soul_lantern")
        put(x, 3, 4, AIR)
        put(x, 2, 1, "soul_lantern")
        put(x, 3, 1, AIR)
    fill(-1, 1, 0, 1, 4, 0, "polished_blackstone")
    put(0, 2, 0, "chiseled_polished_blackstone")
    threshold(MOSS, 4)
    save("grey_crypt" if away else "unnamed_cemetery")


if __name__ == "__main__":
    arches()
    for generate in (inn, tunnel, dock, crypt):
        generate(False)
        generate(True)
