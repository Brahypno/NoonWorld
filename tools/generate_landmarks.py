"""Rebuild the thirteen Bounds landmarks with nbtlib. Run from the repository root."""
from random import Random
from generate_market import (blocks, tiles, people, put, fill, post, deck, ring,
                             guard, villager, save_piece, AIR, STONE, WOOD, DARK, LIGHT)

rng = Random(711813)
Q, W = "polished_diorite", "calcite"
S, R, O = "smooth_sandstone", "red_sandstone", "orange_terracotta"
B, T, P = "deepslate_bricks", "spruce_log", "dark_oak_planks"
C, L, M = "waxed_oxidized_cut_copper", "sea_lantern", "mossy_cobblestone"


def start():
    blocks.clear()
    tiles.clear()
    people.clear()


def save(name, floor=0):
    x, _, z = zip(*blocks)
    assert min(x) >= -23 and max(x) <= 23 and min(z) >= -23 and max(z) <= 23
    save_piece(name, min(x), min(z), max(x)-min(x)+1, max(z)-min(z)+1, market=False, floor=floor)


def yard(rx, rz, palette):
    start()
    for x in range(-rx, rx+1):
        for z in range(-rz, rz+1):
            if abs(x)+abs(z) > rx+rz-3 or (abs(x) == rx or abs(z) == rz) and rng.random() < .23:
                continue
            put(x, 0, z, rng.choice(palette))
            post(x, z, 1, 8, AIR)


def lamp(x, z, h=3, cold=False):
    post(x, z, 1, h-1, "polished_blackstone_wall" if cold else "spruce_fence")
    put(x, h, z, "soul_lantern" if cold else "lantern")


def roof(x, z, y, rx, rz, mat):
    for i in range(rx+1):
        for s in {-1, 1}:
            fill(x+i*s, y+rx-i, z-rz, x+i*s, y+rx-i, z+rz, mat)
            if i:
                for end in (-rz+1, rz-1):
                    post(x+i*s, z+end, y, y+rx-i, mat)


def hut(x, z, wall, top):
    deck(x, 0, z, 3, 3, WOOD)
    for h in range(1, 5):
        ring(x, h, z, 3, 3, wall)
    for dx in (-3, 3):
        for dz in (-3, 3):
            post(x+dx, z+dz, 1, 4, T)
        fill(x+dx, 2, z-1, x+dx, 3, z+1, "glass_pane")
    fill(x-1, 1, z+3, x+1, 3, z+3, AIR)
    deck(x, 4, z, 3, 3, WOOD)
    roof(x, z, 5, 4, 4, top)
    put(x, 3, z, "lantern", hanging="true")
    put(x-2, 1, z-2, "barrel")
    put(x+2, 1, z-2, "crafting_table")


def awning(x, z, color, h=4):
    for s in (-3, 3):
        for t in (-2, 2):
            post(x+s, z+t, 1, h, "dark_oak_fence")
    for i in range(-3, 4):
        mat = color if i%2 else "white_wool"
        fill(x+i, h+1, z-2, x+i, h+1, z+2, mat)
        put(x+i, h, z+2, mat)
    fill(x-2, 1, z+1, x+2, 1, z+1, "spruce_slab", type="top")
    put(x-2, 1, z, "barrel")
    put(x+2, 2, z+1, "lantern")
    villager(x, z, "trader")


def grey():
    yard(14, 15, ["calcite", "polished_diorite", "diorite", "smooth_stone"])
    for s in (-1, 1):
        for z in range(-10, 12, 5):
            for x in (7, 12):
                deck(x*s, 1, z, 1, 1, Q)
                post(x*s, z, 2, 6, "quartz_pillar")
                deck(x*s, 7, z, 1, 1, Q)
            fill(8*s, 1, z+2, 11*s, 1, z+2, "smooth_stone")
            put(11*s, 2, z+2, "skeleton_skull", rotation="4" if s>0 else "12")
            lamp(5*s,z,3,True)
        for x,h in [(6,8),(7,9),(8,9),(9,10),(10,10),(11,9),(12,9),(13,8)]:
            fill(x*s,h,-12,x*s,h,12,B)
        fill(6*s,7,-12,13*s,7,12,"polished_basalt")
    for x in range(-4,5,4):
        post(x,-11,1,10,"quartz_pillar")
        put(x,11,-11,L)
    fill(-6,8,-12,6,9,-10,B)
    for z in range(-8,10):
        fill(-2,0,z,2,0,z,"smooth_stone")
        put(z%2,0,z,"tuff")
    deck(0,1,0,2,3,Q)
    deck(0,2,0,1,2,"polished_basalt")
    put(0,3,-1,"skeleton_skull")
    for x in (-2,2):
        for z in (-3,3):
            put(x,2,z,"soul_campfire")
    put(0,1,-9,"barrel")
    save("funerary_court")

    yard(8, 19, ["calcite", "diorite", "smooth_stone"])
    for z in range(-19,20):
        fill(-2,0,z,2,0,z,"polished_andesite")
        put(z%2,0,z,"tuff")
        if z%4: continue
        for s in (-1,1):
            x = s*(4+abs(z)//10)
            h = 3+(18-abs(z))//4
            deck(x,1,z,1,1,Q)
            post(x,z,2,h,"polished_basalt")
            put(x,h+1,z,"soul_lantern")
            put(x,2,z+1,"skeleton_skull")
    save("procession_road")


def dry():
    yard(19, 18, [S, S, "cut_sandstone", "terracotta", "sandstone"])
    for y in range(1, 7):
        ring(0, y, 0, 16, 15, O if y in (2, 6) else S)
    for s in (-1, 1):
        for x in range(-16, 17, 2):
            put(x, 7, 15*s, R)
        for z in range(-15, 16, 2):
            put(16*s, 7, z, R)
        for z in (-13, 13):
            x = 14*s
            for h in range(1, 12):
                ring(x, h, z, 2, 2, R if h in (1, 7, 10) else "cut_sandstone")
            deck(x, 11, z, 3, 3, O)
            for a in (-2, 0, 2):
                for b in (-2, 2):
                    put(x+a, 12, z+b, S)
                    put(x+b, 12, z+a, S)
            post(x, z, 12, 16, "dark_oak_fence")
            fill(x+1, 15, z, x+3, 16, z, "red_wool")
            put(x, 9, z+2, LIGHT)
            fill(x, 1, z-2*(1 if z>0 else -1), x, 3, z-2*(1 if z>0 else -1), AIR)
        fill(4*s, 1, 14, 6*s, 10, 16, R)
        post(5*s, 17, 1, 9, "chiseled_red_sandstone")
        post(5*s, 18, 5, 8, "red_wool")
        guard(4*s, 11)
        hut(9*s, -8, "cut_sandstone", "red_nether_bricks")
        awning(10*s, 4, "red_wool")
    for z in (-15, 15):
        fill(-3, 1, z, 3, 5, z, AIR)
        fill(-4, 6, z, 4, 8, z, R)
        put(0, 6, z, LIGHT)
    fill(-2, 0, -18, 2, 0, 18, "polished_granite")
    for z in (-6, 6):
        for x in (-5, 5):
            lamp(x, z)
    fill(-11, 1, -9, -7, 1, -9, "smithing_table")
    for x in range(7, 12):
        post(x, -6, 1, 3, "iron_bars")
    save("legion_fort")

    yard(14, 12, ["terracotta", S, S, "sandstone"])
    for s in (-1, 1):
        x = 8*s
        roof(x, -4, 1, 4, 5, "red_wool" if s > 0 else "orange_wool")
        fill(x-1, 1, 0, x+1, 3, 0, AIR)
        for z in (-6, -2):
            put(x, 1, z, "red_carpet")
            put(x+1, 1, z, "barrel")
        lamp(x-3*s, 2)
        fill(x, 1, 6, x+2*s, 1, 7, "hay_block")
        post(x, 6, 2, 3, "barrel")
    awning(0, -6, "yellow_wool")
    deck(0, 0, 5, 3, 2, "water")
    ring(0, 0, 5, 4, 3, "cut_sandstone")
    put(0, 1, 0, "campfire")
    save("caravan_camp")


def heights():
    yard(10,15,[STONE, "andesite", "tuff", M])
    for z in range(-15,16):
        fill(4,0,z,6,0,z,"polished_andesite")
        if z%4 == 0:
            lamp(8,z)
    for y in range(1,17):
        ring(-2,y,-2,4,4, B if y in (1,6,12,16) else STONE)
    for dx in (-4,4):
        for dz in (-4,4):
            post(-2+dx,-2+dz,1,18,"polished_basalt")
        for y in (4,9,14):
            for side in (-4,4):
                put(-2+dx//2,y,-2+side,L)
                put(-2+side,y,-2+dx//2,"iron_bars")
    fill(-3,1,2,-1,4,2,AIR)
    deck(-2,16,-2,5,5,WOOD)
    ring(-2,17,-2,5,5,"spruce_fence")
    for x in (-6,2):
        for z in (-6,2):
            post(x,z,17,21,T)
    for h in range(6):
        deck(-2,21+h,-2,6-h,6-h,C if h==1 else B)
    post(-2,-2,17,19,"hay_block")
    put(-2,20,-2,"campfire")
    post(-2,-5,1,16,"ladder",facing="south")
    post(-2,-2,27,30,"dark_oak_fence")
    fill(-1,29,-2,2,30,-2,"orange_wool")
    for z in range(3,12):
        fill(-3,0,z,-1,0,z,"polished_andesite")
    guard(-2,6)
    put(1,1,-4,"barrel")
    save("high_watch")

    yard(14,12,["tuff","andesite",M])
    for x in range(-7,7):
        for z in range(-9,9):
            top=13-abs(x)-abs(z)//3+rng.randint(-1,1)
            post(x,z,1,top,rng.choice(["andesite","stone","tuff"]))
    fill(-1,1,-10,1,4,10,AIR)
    fill(-1,0,-12,1,0,12,STONE)
    for z in (-9,-5,0,5,9):
        for x in (-2,2):
            post(x,z,1,5,B)
        fill(-2,5,z,2,5,z,T,axis="x")
        put(0,4,z,"lantern",hanging="true")
    hut(10,0,M,P)
    fill(2,1,3,6,3,4,AIR)
    villager(10,1,"guide")
    save("hermit_pass")


def forest():
    yard(14,12,["grass_block","coarse_dirt","podzol","moss_block"])
    # Keep the approach clear when trees generate after structures.
    fill(-3,0,-9,3,0,12,"dirt_path")
    fill(-9,0,-1,9,0,2,"gravel")
    for x in (-7,7):
        hut(x,-5,T,"moss_block")
        for z in range(4,9,2):
            for dx in range(-2,3):
                put(x+dx,0,z,"grass_block")
                put(x+dx,1,z,"sweet_berry_bush",age="3")
        lamp(x,2)
    awning(0,4,"green_wool")
    for x in (-11,11):
        for z in (-10,0,10):
            for h,r in ((7,3),(8,3),(9,2),(10,1)):
                deck(x,h,z,r,r,"dark_oak_leaves",persistent="true")
            post(x,z,1,8,"dark_oak_log")
            put(x,2,z+1,"bee_nest",facing="south")
    for i in (-2,2):
        put(i,1,9,"composter")
    save("gatherer_camp")

    yard(13,11,["coarse_dirt","podzol",M,"grass_block"])
    fill(-10,0,-8,10,0,2,"gravel")
    fill(-2,0,2,6,0,11,"dirt_path")
    for x in (-10,-3,4,10):
        for z in (-7,0):
            post(x,z,1,5,T)
        fill(x,5,-8,x,5,1,T,axis="z")
    for x in range(-11,12):
        for z in range(-9,3):
            if (x-6)**2+(z+4)**2>9 and rng.random()>.08:
                put(x,6+min(4,(2-z)//2),z,WOOD)
    fill(-11,1,-7,11,4,-7,P)
    fill(-9,1,-3,6,1,-3,WOOD)
    fill(-6,2,-3,3,2,-3,T,axis="x")
    put(4,2,-3,"stonecutter")
    put(9,1,-6,"barrel")
    for z in range(4,9):
        for h in range(1,4-abs(6-z)):
            fill(-9,h,z,-3,h,z,"oak_log",axis="x")
    for x,z in [(4,6),(9,8),(7,3),(1,9),(10,5)]:
        put(x,1,z,"dark_oak_log")
        put(x+1,1,z,"brown_mushroom")
    save("abandoned_sawmill")


def pier(x,z,rx,rz):
    deck(x,6,z,rx,rz,WOOD)
    for dx in (-rx,rx):
        for dz in (-rz,rz):
            post(x+dx,z+dz,0,7,T)
            put(x+dx,8,z+dz,"lantern")


def sea():
    start()
    pier(-7,-4,8,7)
    pier(0,6,16,2)
    pier(-10,14,2,7)
    pier(11,-3,4,8)
    for y in range(7,12):
        ring(-7,y,-4,6,5,P if y==11 else WOOD)
    fill(-9,7,1,-5,10,1,AIR)
    for x in (-13,-10,-4,-1):
        post(x,1,7,11,T)
        put(x,9,2,"lantern",hanging="true")
        put(x,10,2,T,axis="z")
    for z in range(-10,3):
        h=12+(6-abs(z+4))//2
        fill(-14,h,z,0,h,z,C)
        for x in (-13,-1):
            post(x,z,11,h-1,P)
    for x in (-11,-4):
        for z in (-7,-5,-3):
            post(x,z,7,8,"barrel")
    fill(-9,7,3,-5,9,4,AIR)
    villager(-7,3,"trader")
    for y in range(7,25):
        r=3 if y<14 else 2
        mat="red_terracotta" if y in (10,11,12,17,18,19) else "white_concrete"
        for x in range(-r,r+1):
            for z in range(-r,r+1):
                if abs(x)+abs(z)<r*2:
                    put(x+11,y,z-5,mat)
    for y in (14,24,29):
        deck(11,y,-5,3,3,B)
    fill(10,7,-5,12,10,-2,AIR)
    post(11,-6,7,24,AIR)
    post(11,-6,7,24,"ladder",facing="south")
    for dx in (-2,2):
        for dz in (-2,2):
            post(11+dx,-5+dz,25,28,P)
    post(11,-5,25,28,L)
    deck(11,30,-5,2,2,C)
    deck(11,31,-5,1,1,C)
    put(11,32,-5,"lightning_rod",facing="up")
    for x in (-3,3):
        post(x,6,7,14,T)
    fill(-3,14,6,5,14,6,T,axis="x")
    post(5,6,10,13,"chain")
    put(5,9,6,"barrel")
    save("lost_port",6)

    start()
    for z in range(-12,13):
        r=min(4,(13-abs(z))//2+1)
        if z in (3,4): continue
        shift=2 if z>4 else 0
        for x in range(-r,r+1):
            if rng.random()<.1: continue
            put(x+shift,4,z,P)
            if abs(x)==r:
                post(x+shift,z,5,rng.randrange(6,9),T)
            elif z<-4 or z>6:
                put(x+shift,6,z,WOOD)
    post(0,-2,3,17,"dark_oak_log")
    fill(-5,14,-2,5,14,-2,T,axis="x")
    for x in range(-4,5):
        if x==0: continue
        post(x,-2,rng.randrange(8,13),13,"white_wool")
    for x,z in [(-2,-8),(2,-9),(3,9)]:
        put(x,7,z,"barrel")
    for x,z in [(-6,-4),(6,2),(-5,9),(5,-9)]:
        for dx in range(-1,2):
            post(x+dx,z,0,7+rng.randrange(3)-abs(dx),"basalt")
    save("reef_wreck")


def pit():
    start()
    deck(0,0,0,17,17,B)
    fill(-16,1,-16,16,7,16,AIR)
    deck(0,8,0,17,17,"terracotta")
    for h in range(1,8):
        ring(0,h,0,17,17,B)


def entrance():
    # A stepped shaft rises from the south aisle to the badlands.
    fill(-3,1,7,3,23,16,AIR)
    fill(-2,0,16,2,8,16,"polished_blackstone_bricks")
    for i in range(9):
        fill(-2,0,7+i,2,i,7+i,"polished_blackstone_bricks")
        if i%2==0:
            for x in (-3,3):
                post(x,7+i,1,i+1,"red_sandstone")
                put(x,i+2,7+i,"soul_lantern")
    for x in (-4,4):
        post(x,15,8,14,B)
    fill(-4,14,15,4,14,15,"chiseled_red_sandstone")
    for z in (14,16):
        put(0,14,z,L)


def rift():
    pit()
    fill(-6,8,-7,6,23,5,AIR)
    ring(0,8,-1,7,7,"red_sandstone")
    for x in (-7,7):
        for z in (-8,6):
            post(x,z,1,10,"polished_basalt")
            put(x,11,z,"soul_campfire")
    for x in (-10,0,10):
        awning(x,-11,"purple_wool")
    for x in (-11,11):
        for z in (-2,6):
            awning(x,z,"cyan_wool")
    for z in (-6,0,6):
        fill(-16,7,z,16,7,z,"dark_oak_log",axis="x")
        for x in (-6,6):
            post(x,z,5,6,"chain")
            put(x,4,z,"lantern",hanging="true")
    deck(0,0,0,3,3,"polished_blackstone")
    ring(0,0,0,4,4,L)
    entrance()
    save("sunken_market")

    pit()
    # Concentric passages with staggered openings and a clear radial return.
    for radius in (3,7,11,15):
        for h in range(1,6):
            ring(0,h,0,radius,radius,"chiseled_deepslate" if h==4 else B)
        for s in (-1,1):
            d=(radius-2)*s
            fill(d-1,1,radius*s,d+1,4,radius*s,AIR)
            fill(radius*s,1,-d-1,radius*s,4,-d+1,AIR)
            for x,z in [(radius*s,0),(0,radius*s)]:
                put(x,4,z,L)
        for s in (-1,1):
            fill(radius*s-1,8,-3,radius*s+1,20,3,AIR)
    fill(-1,1,-3,1,4,-3,AIR)
    entrance()
    fill(-2,8,-2,2,22,2,AIR)
    put(0,1,0,"barrel")
    for x in (-5,5):
        for z in (-5,5):
            put(x,1,z,"soul_campfire")
    save("ancient_maze")


def white():
    yard(17,20,["snow_block","snow_block","packed_ice"])
    for z in range(-15,21):
        fill(-3,0,z,3,0,z,"packed_ice")
        for x in (-3,3):
            put(x,0,z,W)
    for s in (-1,1):
        for z in range(-5,18,5):
            x=s*(6+(z+5)//5)
            deck(x,1,z,1,1,"blue_ice")
            post(x,z,2,6,"packed_ice")
            put(x,7,z,L)
        for x,h in [(5,23),(7,18),(9,15),(11,12),(13,9),(15,6)]:
            fill(x*s,1,-15,(x+1)*s,h,-12,"snow_block")
            post(x*s,-11,1,h,"quartz_pillar")
            post((x+1)*s,-11,1,h-1,"blue_ice")
            post(x*s,-11,h+1,h+2,L)
        for h in (2,10,17):
            deck(5*s,h,-13,1,3,Q)
    fill(-4,1,-14,4,18,-14,"white_concrete")
    fill(-4,1,-13,4,18,-13,"white_stained_glass")
    post(0,-13,1,18,L)
    for y in range(19,23):
        fill(y-24,y,-15,24-y,y,-12,"snow_block")
    for x in (-4,4):
        post(x,-12,1,18,W)
    save("white_forecourt")


if __name__ == "__main__":
    grey()
    dry()
    heights()
    forest()
    sea()
    rift()
    white()
