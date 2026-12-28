"""Rebuild the crossroads and its weighted district pools. Python 3.10+ with nbtlib 2.0.4.
Run from the repository root: python3 tools/generate_market.py
Coordinates are relative to the magnetic threshold at street level.
"""
import gzip
import io
import json
from pathlib import Path
from random import Random

from nbtlib import Byte, Compound, Double, File, Float, Int, List, String

DATA = Path(__file__).resolve().parents[1] / "src/main/resources/data/noonworld"
RNG = Random(711812)
blocks = {}
tiles = {}
people = []
DARK = "polished_blackstone_bricks"
STONE = "stone_bricks"
TIMBER = "dark_oak_log"
WOOD = "spruce_planks"
CREAM = "smooth_sandstone"
TRIM = "cut_sandstone"
COPPER = "waxed_oxidized_cut_copper"
BRASS = "yellow_terracotta"
LIGHT = "ochre_froglight"
BLUE = "blue_terracotta"
AIR = "air"


def put(x, y, z, name, **props):
    assert abs(x) <= 60 and abs(z) <= 60 and y >= 0
    blocks[x, y, z] = name, tuple(sorted(props.items()))


def fill(x1, y1, z1, x2, y2, z2, name, **props):
    for x in range(min(x1, x2), max(x1, x2) + 1):
        for z in range(min(z1, z2), max(z1, z2) + 1):
            for y in range(y1, y2 + 1):
                put(x, y, z, name, **props)


def deck(x, y, z, rx, rz, name, **props):
    fill(x-rx, y, z-rz, x+rx, y, z+rz, name, **props)


def post(x, z, low, high, name, **props):
    fill(x, low, z, x, high, z, name, **props)


def ring(x, y, z, rx, rz, name):
    for side in (-1, 1):
        deck(x, y, z+side*rz, rx, 0, name)
        deck(x+side*rx, y, z, 0, rz, name)


def villager(x, z, role):
    guide = role == "guide"
    wares = ([(2, "compass", 1), (1, "map", 2), (5, "spyglass", 1)] if guide else
             [(1, "bread", 6), (1, "packed_ice", 5), (3, "cactus", 4), (4, "bamboo", 6)])

    def item(name, n):
        return Compound(id=String("minecraft:"+name), Count=Byte(n))

    offers = [Compound(buy=item("emerald", price), sell=item(name, qty), maxUses=Int(12),
                       xp=Int(1), priceMultiplier=Float(.05)) for price, name, qty in wares]
    data = Compound(id=String("minecraft:villager"), Xp=Int(250), PersistenceRequired=Byte(1),
                    VillagerData=Compound(type=String("minecraft:desert"), level=Int(5),
                                          profession=String("minecraft:cartographer" if guide else "minecraft:farmer")),
                    CustomName=String(json.dumps({"translate": "entity.noonworld."+role})),
                    Offers=Compound(Recipes=List[Compound](offers)),
                    Tags=List[String]([String("noonworld."+role)]),
                    Rotation=List[Float]([Float(90 if x > 0 else -90), Float(0)]))
    people.append((x, z, data))


def guard(x, z, escort=False):
    # The post is captured from the rotated world position on first AI tick.
    nbt = Compound(id=String("noonworld:market_guard"), PersistenceRequired=Byte(1))
    if escort:
        nbt["Tags"] = List[String]([String("noonworld.escort")])
    people.append((x, z, nbt))


def streets():
    # Leave open space above the squares even in the thickets and hills.
    fill(-60, 1, -60, 60, 8, 60, AIR)
    for x in range(-60, 61):
        for z in range(-60, 61):
            d = min(abs(x), abs(z), abs(abs(x)-21), abs(abs(z)-21),
                    abs(abs(x)-40), abs(abs(z)-40))
            material = RNG.choice([STONE, "andesite", "cobblestone", STONE])
            if d <= 2:
                material = RNG.choice([TRIM, CREAM, CREAM, "sandstone"])
            if d == 0:
                material = "polished_granite" if (x+z) % 4 else "chiseled_sandstone"
            if d == 3:
                material = DARK
            if max(abs(x), abs(z)) >= 58:
                material = "gravel"
            put(x, 0, z, material)
    for r in (3, 4, 8):
        ring(0, 0, 0, r, r, BLUE if r == 4 else TRIM)


def crown(x, z, base, radius, material=COPPER):
    # Octagonal bell roof and spire.
    for dy, r in enumerate([radius, radius, radius-1, *range(radius-1, 0, -1)]):
        for u in range(-r, r+1):
            for v in range(-r, r+1):
                if abs(u)+abs(v) <= r+r//2:
                    put(x+u, base+dy, z+v, material if dy else DARK)
    top = base+radius+2
    put(x, top, z, BRASS)
    post(x, z, top+1, top+2, "dark_oak_fence")
    put(x, top+3, z, "lightning_rod", facing="up")


def threshold():
    put(0, 0, 0, "lodestone")
    for side in (-1, 1):
        x = side*2
        post(x, 0, 1, 5, DARK)
        put(x, 1, 0, "chiseled_stone_bricks")
        put(x, 4, 0, BRASS)
        for z in (-1, 1):
            post(x, z, 1, 2, "polished_blackstone_brick_wall")
            put(x, 3, z, "lantern")
        post(side*3, 0, 1, 4, STONE)
    deck(0, 5, 0, 3, 0, DARK)
    put(0, 5, 0, "chiseled_stone_bricks")
    deck(0, 6, 0, 4, 1, COPPER)
    deck(0, 7, 0, 2, 1, DARK)
    deck(0, 8, 0, 1, 0, BRASS)
    put(0, 9, 0, LIGHT)


def gatehouse(s):
    # Both approaches get a skyline: the IP exit can face either end after rotation.
    z = s*17
    for side in (-1, 1):
        x = side*5
        fill(x-1, 1, z-2, x+1, 12, z+2, TRIM)
        for d in (-1, 1):
            for u in (-1, 1):
                post(x+u, z+2*d, 1, 12, DARK)
            post(x, z+2*d, 3, 10, BLUE)
            post(x, z+2*d, 6, 8, LIGHT)
            post(x, z+3*d, 2, 3, "stone_brick_wall")
            put(x, 4, z+3*d, "lantern")
        for h in (1, 5, 11, 13):
            deck(x, h, z, 1, 2, DARK if h in (1, 11) else BRASS)
        crown(x, z, 14, 2)
    for u in range(-3, 4):
        floor = [9, 8, 7, 5][abs(u)]
        fill(u, floor, z-2, u, 12, z+2, CREAM)
        for d in (-1, 1):
            put(u, floor, z+d*2, DARK)
            put(u, floor+1, z+d*2, BRASS)
    deck(0, 11, z, 4, 2, DARK)
    deck(0, 12, z, 4, 2, COPPER)
    fill(-3, 13, z-2, 3, 19, z+2, TRIM)
    for d in (-1, 1):
        for u in (-3, 3):
            post(u, z+2*d, 13, 19, DARK)
        for u in range(-2, 3):
            for v in range(-2, 3):
                radius = abs(u)+abs(v)
                put(u, 16+v, z+d*3, BLUE if radius >= 4 else BRASS if radius == 3 else LIGHT)
        post(0, z+d*3, 16, 18, DARK)
        put(s, 16, z+d*3, DARK)
    post(0, z, 7, 8, "chain")
    put(0, 6, z, "lantern", hanging="true")
    crown(0, z, 20, 4, COPPER if s == 1 else "red_nether_bricks")


def stall(x, z, side, color, stock):
    # The counter faces the avenue. Each canopy has a ridge, lower hem and pendants.
    for u in (-2, 2):
        for v in (-2, 2):
            post(x+u, z+v, 1, 4, "dark_oak_fence")
    for t in range(-2, 3):
        put(x-2*side, 1, z+t, WOOD)
        for u in range(-2, 3):
            put(x+u, 5-abs(u)//2, z+t, color if t % 2 == 0 else "white_wool")
        if t % 2 == 0:
            put(x-2*side, 3, z+t, color)
    put(x-2*side, 2, z-2, "lantern")
    put(x-2*side, 2, z+1, stock)
    put(x, 1, z+1, "cartography_table" if side < 0 else "composter")
    put(x+side, 1, z+2, "barrel", facing="up")
    put(x+side, 1, z-2, "hay_block")
    put(x+side, 2, z-2, "flower_pot")


def house(x, z, rx, rz, floors, facade, roof, work):
    # Timber-framed shops, open front/back doors, usable furnished upper floors.
    h = 5*floors
    for y in range(1, h+1):
        ring(x, y, z, rx, rz, facade)
        if y % 5 == 0:
            deck(x, y, z, rx, rz, WOOD)
            ring(x, y, z, rx, rz, TIMBER)
        if y == 1:
            ring(x, y, z, rx, rz, STONE)
    for sx in (-1, 1):
        for sz in (-1, 1):
            post(x+rx*sx, z+rz*sz, 1, h, TIMBER)
        for level in range(floors):
            y = 5*level
            for t in range(-rz+2, rz, 3):
                post(x+rx*sx, z+t, y+2, y+3, "glass_pane")
                put(x+(rx+1)*sx, y+1, z+t, "spruce_slab", type="top")
            for t in (-rx+2, rx-2):
                post(x+t, z+rz*sx, y+2, y+3, "glass")
                put(x+t, y+1, z+(rz+1)*sx, "spruce_slab", type="top")
            put(x, y+4, z+rz*sx, LIGHT)
            if level:
                post(x, z+rz*sx, y+2, y+3, "glass")
        post(x, z+rz*sx, 1, 3, AIR)
        for t in (-1, 1):
            post(x+t, z+rz*sx, 1, 3, TIMBER)
        deck(x, 4, z+(rz+1)*sx, 2, 0, "dark_oak_slab", type="top")
        put(x-1, 3, z+(rz+1)*sx, "lantern", hanging="true")
    put(x-rx+1, 1, z+1, work)
    put(x-rx+1, 1, z-1, "crafting_table")
    for level in range(floors):
        y = 5*level
        put(x+2, y+1, z-1, "oak_fence")
        put(x+2, y+2, z-1, "oak_pressure_plate")
        put(x+2, y+1, z, "oak_stairs", facing="south")
        put(x, y+4, z, "lantern", hanging="true")
        if level:
            deck(x-2, y+1, z, 0, 1, "bookshelf")
    # Sleeping quarters sit above the shop where a second storey exists.
    bedroom = h-4
    for side in (-1, 1):
        for part, dz in (("head", 1), ("foot", 2)):
            put(x+side, bedroom, z-rz+dz, "cyan_bed", facing="north", part=part)
    if floors > 1:
        post(x+rx-1, z+rz-1, 1, h-4, "ladder", facing="west")
    for i in range(rx+2):
        y = h+1+i
        for sign in (-1, 1):
            u = x+(rx+1-i)*sign
            deck(u, y, z, 0, rz+1, roof)
            if i:
                for sz in (-1, 1):
                    deck(x, y-1, z+sz*rz, rx+1-i, 0, facade)
                    put(u, y, z+sz*(rz+1), DARK)
    for sz in (-1, 1):
        put(x, h+2, z+sz*rz, LIGHT)
    post(x+rx-1, z+rz-2, h+1, h+rx+2, "bricks")
    put(x+rx-1, h+rx+3, z+rz-2, "brick_slab")


def lamp(x, z):
    put(x, 1, z, "chiseled_stone_bricks")
    post(x, z, 2, 4, "dark_oak_fence")
    put(x, 5, z, LIGHT)
    put(x, 6, z, "dark_oak_slab")


def cistern(x, z):
    for size in (5, 4):
        ring(x, 0, z, size, size, BLUE)
    deck(x, 0, z, 3, 3, "prismarine_bricks")
    for d in (-1, 1):
        for i in range(-4, 5):
            put(x+i, 1, z+4*d, "smooth_sandstone_slab")
            put(x+4*d, 1, z+i, "smooth_sandstone_slab")
    deck(x, 1, z, 3, 3, "water", level="0")
    post(x, z, 1, 4, DARK)
    deck(x, 4, z, 1, 1, COPPER)
    post(x, z, 5, 6, LIGHT)
    put(x, 7, z, "lightning_rod", facing="up")


def cypress(x, z):
    post(x, z, 1, 6, "spruce_log")
    for y in range(3, 10):
        r = 2 if y in (4, 5) else 1 if y <= 8 else 0
        for u in range(-r, r+1):
            for v in range(-r, r+1):
                if abs(u)+abs(v) <= r and (u or v or y > 6):
                    put(x+u, y, z+v, "spruce_leaves", persistent="true")


def keep(x, z):
    for y in range(1, 16):
        ring(x, y, z, 3, 3, TRIM if y > 4 else STONE)
    for low in (5, 11, 15):
        deck(x, low, z, 3, 3, DARK)
    for d in (-1, 1):
        post(x, z+3*d, 1, 3, AIR)
        post(x+3*d, z, 1, 3, AIR)
        for t in (-1, 1):
            post(x+3*d, z+t*3, 1, 14, DARK)
            post(x+3*d, z+t, 12, 14, LIGHT)
            post(x+t, z+d*3, 12, 14, LIGHT)
    post(x+2, z+2, 1, 14, "ladder", facing="west")
    crown(x, z, 16, 4)


def exchange(x, z):
    # A colonnade with open entrances on all four sides.
    deck(x, 0, z, 9, 9, TRIM)
    for d in (-1, 1):
        for t in (-8, -4, 4, 8):
            for u, v in ((t, d*8), (d*8, t)):
                post(x+u, z+v, 1, 9, "sandstone")
                for y in (1, 8):
                    deck(x+u, y, z+v, 1, 1, DARK)
                put(x+u, 6, z+v, BRASS)
        for t in range(-8, 9):
            low = 7 if abs(t) in (3, 5, 7) else 8
            post(x+t, z+8*d, low, 10, TRIM)
            post(x+8*d, z+t, low, 10, TRIM)
        for t in (-4, 4):
            deck(x+5*d, 1, z+t, 1, 1, WOOD)
            put(x+5*d, 2, z+t, "lectern", facing="north")
            post(x+5*d, z+t, 6, 9, "chain")
            put(x+5*d, 5, z+t, "lantern", hanging="true")
    for y, r, name in [(9, 9, DARK), (10, 8, TRIM), (11, 8, BLUE), (12, 7, BRASS)]:
        ring(x, y, z, r, r, name)
    for r in range(1, 8):
        ring(x, 10, z, r, r, "light_blue_stained_glass" if r < 6 else TRIM)
    crown(x, z, 13, 8)


def perimeter():
    # Cut four road openings through the outer walls.
    for side in (-1, 1):
        for t in range(-54, 55):
            for x, z in [(t, side*57), (side*57, t)]:
                if abs(t) in (4, 5):
                    post(x, z, 1, 10, DARK)
                    put(x, 11, z, LIGHT)
                elif abs(t) < 4:
                    post(x, z, 7-abs(t)//2, 8, TRIM)
                    put(x, 9, z, COPPER)
                else:
                    post(x, z, 1, 4, STONE)
                    post(x, z, 5, 7, TRIM)
                    put(x, 8, z, DARK)
                    if t % 2 == 0:
                        put(x, 9, z, STONE)
        for d in (-1, 1):
            keep(side*56, d*56)
            for t in (-7, 7):
                lamp(t, 53*side)
                lamp(53*side, t)


def layout(variant):
    # Variants are authored here, but selection is independent at each jigsaw
    # connector and belongs to Minecraft's seeded world generation.
    blocks.clear()
    tiles.clear()
    people.clear()
    RNG.seed(711812)
    streets()
    threshold()
    styles = [
        (CREAM, "dark_prismarine", "cartography_table"),
        ("white_terracotta", "mud_bricks", "loom"),
        ("terracotta", "deepslate_tiles", "smoker"),
        ("stripped_birch_wood", "bricks", "fletching_table"),
        (TRIM, "red_nether_bricks", "smithing_table"),
        ("calcite", "dark_oak_planks", "stonecutter"),
    ]
    for side in (-1, 1):
        gatehouse(side)
        guard(3*side, 7*side, escort=side > 0)
        for d in (-1, 1):
            stall(side*6, d*5, side, "cyan_wool" if d*side > 0 else "orange_wool", "potted_cactus")
            stall(side*6, d*11, side, "red_wool" if d*side > 0 else "blue_wool", "melon")
            villager(side*6, d*5, "guide" if side < 0 else "trader")
            house(side*14, d*10, 4, 5, 2, *styles[(side+2*d) % 6])
            lamp(side*10, d*3)
            lamp(side*10, d*17)
            cypress(side*17, d*18)
    for s in (-1, 1):
        guard(2*s, 46*s)
        # Water courts on the main axis, with inns overlooking the caravan road.
        if variant == 0:
            cistern(0, s*30)
        else:
            # A covered processional road with a clear passage under the dome.
            exchange(0, s*31)
        for side in (-1, 1):
            if variant == 0:
                house(side*13, s*30, 5, 6, 2, *styles[0 if s > 0 else 4])
                cypress(side*6, s*25)
            else:
                stall(side*14, s*30, side, "purple_wool", "pumpkin")
            house(side*13, s*48, 5, 4, 1, *styles[2 if s > 0 else 3])
            lamp(side*6, s*38)
            villager(side*13, s*30, "guide" if side > 0 else "trader")
            guard(side*40, s*40)
            # Workshop and inn yards, with cross streets between blocks.
            for i, (u, v) in enumerate([(30, 30), (30, 48), (48, 30), (48, 47)]):
                if variant == 1 and u == 30:
                    # A bath court and orchard replace two of the four houses.
                    cistern(side*u, s*v)
                    for dx in (-6, 6):
                        cypress(side*(u+dx), s*v)
                    continue
                if variant == 2 and v == 30:
                    # A street of caravan stalls across the inner two lots.
                    for dz in (-3, 3):
                        stall(side*u, s*(v+dz), side, "red_wool" if dz < 0 else "cyan_wool", "melon")
                    continue
                k = (i + variant + (2 if side > 0 else 0) + (1 if s > 0 else 0)) % len(styles)
                rx = 4 if u == 48 else 5
                rz = 4 if v >= 47 else 5
                house(side*u, s*v, rx, rz, 1 if k in (1, 4) else 2, *styles[k])
            for u, v in [(23, 24), (37, 37), (44, 37), (37, 46), (53, 24)]:
                cypress(side*u, s*v)
            lamp(side*24, s*43)
            lamp(side*43, s*43)
            lamp(side*43, s*24)
            villager(side*(30 if variant == 0 else 48), s*30, "trader")
            villager(side*48, s*47, "guide")
    for side in (-1, 1):
        guard(side*46, -2*side)
        hall = (side == 1) == (variant == 0)
        if hall:
            exchange(side*32, 0)
        for s in (-1, 1):
            house(side*31, 15*s, 5, 3, 1, *styles[1 if hall else 4])
            house(side*48, 13*s, 4, 5, 2, *styles[0 if hall else 2])
            if not hall:
                for u in (26, 33):
                    stall(side*u, 6*s, -side if u == 26 else side,
                          "yellow_wool" if u == 26 else "green_wool", "pumpkin")
            villager(side*(32 if hall else 26), s*6, "guide" if hall else "trader")
            cypress(side*45, 5*s)
    perimeter()


def joint(x, z, direction, pool, name="minecraft:empty", target="minecraft:empty"):
    put(x, 0, z, "jigsaw", orientation=direction+"_up")
    tiles[x, 0, z] = Compound(id=String("minecraft:jigsaw"), name=String(name), target=String(target),
                              pool=String(pool), joint=String("aligned"), final_state=String("minecraft:cut_sandstone"))


def connect():
    # Four streets grow from the square. North and south own the corners;
    # this forms a tree so a block cannot be selected twice.
    for d, name, back in [(1, "south", "north"), (-1, "north", "south")]:
        key = "noonworld:market/"+name
        joint(0, d*20, name, key, target=key)
        joint(0, d*21, back, "minecraft:empty", name=key)
    for z, row in [(-40, "north_"), (0, ""), (40, "south_")]:
        for d, name, back in [(1, "east", "west"), (-1, "west", "east")]:
            key = "noonworld:market/"+row+name
            joint(d*20, z, name, key, target=key)
            joint(d*21, z, back, "minecraft:empty", name=key)


def check_routes(x0, z0, w, depth):
    # Prove every incoming/outgoing street, city gate and merchant can be
    # reached on foot without jumping, for every choice in the pool.
    def inside(x, z):
        return x0 <= x < x0+w and z0 <= z < z0+depth

    required = {(x, z) for x, _, z in tiles if inside(x, z)}
    required.update((x, z) for x, z, _ in people if inside(x, z))
    for x, z in [(0, 0), (60, 0), (-60, 0), (0, 60), (0, -60)]:
        if inside(x, z):
            required.add((x, z))
    seen, pending = set(), [next(iter(required))]
    while pending:
        x, z = pending.pop()
        if (x, z) in seen or not inside(x, z):
            continue
        if blocks[x, 1, z][0] != AIR or blocks[x, 2, z][0] != AIR:
            continue
        seen.add((x, z))
        pending.extend([(x-1, z), (x+1, z), (x, z-1), (x, z+1)])
    assert required <= seen, required - seen


def save_piece(name, x0, z0, w, depth, *, market=True, floor=0):
    if market:
        check_routes(x0, z0, w, depth)
    palette, indices, entries, entities = [], {}, [], []
    # Include the whole footprint of each rigid piece; connectors are on the paving layer.
    for pos in sorted((p for p in blocks if x0 <= p[0] < x0+w and z0 <= p[2] < z0+depth),
                      key=lambda p: (p[1], p[0], p[2])):
        x, y, z = pos
        state = blocks[pos]
        if state not in indices:
            indices[state] = Int(len(palette))
            block, props = state
            data = Compound(Name=String(block if ":" in block else "minecraft:"+block))
            if props:
                data["Properties"] = Compound({k: String(v) for k, v in props})
            palette.append(data)
        entry = Compound(pos=List[Int]([x-x0, y, z-z0]), state=indices[state])
        if pos in tiles:
            entry["nbt"] = tiles[pos]
        elif state[0] == "barrel":
            entry["nbt"] = Compound(id=String("minecraft:barrel"), LootTable=String("noonworld:chests/roadside"))
        entries.append(entry)
    for x, z, nbt in people:
        if x0 <= x < x0+w and z0 <= z < z0+depth:
            assert blocks[x, floor+1, z][0] == blocks[x, floor+2, z][0] == AIR
            entities.append(Compound(pos=List[Double]([x-x0+.5, float(floor+1), z-z0+.5]),
                                     blockPos=List[Int]([x-x0, floor+1, z-z0]), nbt=nbt))
    height = 1 + max(e["pos"][1] for e in entries)
    template = File(dict(DataVersion=Int(3465), size=List[Int]([w, height, depth]),
                         blocks=List[Compound](entries), palette=List[Compound](palette),
                         entities=List[Compound](entities)))
    raw = io.BytesIO()
    template.write(raw)
    path = DATA/"structures"/(name+".nbt")
    path.parent.mkdir(exist_ok=True, parents=True)
    path.write_bytes(gzip.compress(raw.getvalue(), compresslevel=6, mtime=0))
    print(name, w, height, depth, len(entries), len(entities))
    # The square, open basins and domed halls need sky. Inns, caravans
    # and bazaars keep natural overhangs above their eight-block clearance.
    hillside = name.endswith(("_inns", "_caravan", "_bazaar"))
    return dict(weight=1, element=dict(element_type="minecraft:single_pool_element",
                                       location="noonworld:"+name, projection="rigid",
                                       processors="minecraft:empty" if hillside else "noonworld:market_terrain"))


def generate():
    pools = {}
    for variant in range(3):
        layout(variant)
        connect()
        for row, z, d in [("north", -60, 40), ("", -20, 41), ("south", 21, 40)]:
            for col, x, w in [("west", -60, 40), ("", -20, 41), ("east", 21, 40)]:
                choices = 3 if row and col else 2 if row or col else 1
                if variant >= choices:
                    continue
                district = "_".join(part for part in (row, col) if part)
                key = "market/"+district if district else "crossroads_market"
                if row and col:
                    suffix = ["_inns", "_baths", "_caravan"][variant]
                elif row:
                    suffix = ["_cistern", "_hall"][variant]
                elif col:
                    suffix = "_hall" if (col == "east") == (variant == 0) else "_bazaar"
                else:
                    suffix = ""
                pools.setdefault(key, []).append(save_piece(key+suffix, x, z, w, d))
    for name, elements in pools.items():
        pool = dict(name="noonworld:"+name, fallback="minecraft:empty", elements=elements)
        path = DATA/"worldgen/template_pool"/(name+".json")
        path.parent.mkdir(exist_ok=True, parents=True)
        path.write_text(json.dumps(pool, indent=2)+"\n", encoding="utf-8")


if __name__ == "__main__":
    generate()
