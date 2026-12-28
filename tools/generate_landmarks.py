"""Rebuild the thirteen Bounds landmarks with nbtlib. Run from the repository root."""
from random import Random
from nbtlib import Byte, Compound, Float, String, List, Int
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
    for pos, data in tiles.items():
        assert blocks[pos][0].endswith(str(data["id"]).split(":")[1]), pos
    x, _, z = zip(*blocks)
    assert min(x) >= -60 and max(x) <= 60 and min(z) >= -60 and max(z) <= 60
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
    for s in (-1,1):
        for z in range(-10,11,5):
            for dx in (7,12):
                ring(dx*s,6,z,1,1,"quartz_slab")
            put(9*s,6,z,"soul_lantern",hanging="true")
            for dz in (1,3):
                put(8*s,2,z+2,"white_candle",candles="3",lit="true")
                put(10*s,1,z+dz,"polished_blackstone_slab")
            post(13*s,z,1,5,"chiseled_quartz_block")
        for z in range(-9,10,2):
            put(4*s,0,z,"polished_blackstone")
        for z in (-7,6):
            post(3*s,z,1,2,"polished_diorite_wall")
            put(3*s,3,z,"potted_wither_rose")
    ring(0,0,0,4,5,B)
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
    for s in (-1,1):
        for z in range(-18,19):
            put(3*s,0,z,"chiseled_stone_bricks" if z%3 else "polished_blackstone")
            if z%4:
                put(5*s,1,z,"stone_brick_slab")
            if z%4==2:
                put(5*s,2,z,"white_candle",lit="true",candles="2")
            if z%8==0:
                put(s,0,z,"polished_blackstone")
        for z in (-13,-5,3,11):
            post(7*s,z,1,2,"mossy_stone_bricks")
            put(7*s,3,z,"chiseled_stone_bricks")
            put(7*s,4,z,"stone_brick_slab")
    save("procession_road")


def banner(x,y,z,color="red",rotation=0):
    put(x,y,z,color+"_banner",rotation=str(rotation))
    tiles[x,y,z] = Compound(id=String("minecraft:banner"), Patterns=List[Compound]([
        Compound(Pattern=String("bo"), Color=Int(15)),
        Compound(Pattern=String("mr"), Color=Int(4)),
        Compound(Pattern=String("mc"), Color=Int(15))]))


def standard(x,y,z,side=0):
    if side:
        put(x,y,z,"red_wall_banner",facing="south" if side>0 else "north")
    else:
        put(x,y,z,"red_banner",rotation="0")
    tiles[x,y,z] = Compound(id=String("minecraft:banner"), Patterns=List[Compound]([
        Compound(Pattern=String("bo"), Color=Int(15)),
        Compound(Pattern=String("noonworld:lion"), Color=Int(4))]))


def gate(z):
    side=1 if z>0 else -1
    for x in (-3,0,3):
        post(x,z,1,5,"stripped_dark_oak_log")
        for h in (1,4):
            put(x,h,z,"polished_blackstone_bricks")
        for dz in (-1,1):
            put(x,2,z+dz,"stone_button",face="wall",facing="south" if dz>0 else "north",powered="false")
    for x in (-2,-1,1,2):
        for y,half in ((1,"lower"),(2,"upper")):
            put(x,y,z,"iron_door",half=half,facing="south" if side>0 else "north",
                hinge="left" if (x in (-2,1))==(side>0) else "right",open="false",powered="false")
        put(x,3,z,"dark_oak_log",axis="x")
        post(x,z,4,5,"iron_bars")
    for x in (-6,6):
        standard(x,8,z+5*side,side)
    for wing in (-1,1):
        # The curtain faces across the tower. A solid return wall screens the street.
        x=8*wing
        face=z+4*side
        portal=x-wing
        fill(x-4*wing,1,z-3*side,portal,4,z+side,"cut_sandstone")
        fill(x-3*wing,1,z-2*side,portal,3,z,AIR)
        fill(portal,1,z-2*side,portal,3,z,"noonworld:legion_den_veil")
        for v in (-3,1):
            post(portal,z+side*v,1,4,"polished_blackstone_bricks")
            put(portal,2,z+side*v,"gilded_blackstone")
        fill(portal,4,z-2*side,portal,4,z,"gilded_blackstone")
        put(portal,4,z-side,"shroomlight")
        fill(x-3*wing,0,z-2*side,x+wing,0,z,"polished_blackstone_bricks")
        fill(x,0,z+side,x+wing,0,face,"polished_granite")
        fill(x-3*wing,1,z+2*side,portal,3,z+2*side,"cut_sandstone")
        for a in (-2,2):
            post(x+a,face,1,3,"cut_sandstone")
            put(x+a,4,face,"chiseled_red_sandstone")
            put(x+a,4,face+side,"cut_red_sandstone")
            put(x+a,3,face+side,"lantern",hanging="true")
        fill(x-1,4,face,x+1,4,face,"cut_red_sandstone")
        put(x,4,face,"chiseled_sandstone")
        fill(wing,0,face+2*side,12*wing,0,face+2*side,"polished_granite")
        fill(wing,1,face+2*side,12*wing,3,face+2*side,AIR)
        for offset,depth in ((2,3),(10,6)):
            people.append((wing*offset,z+side*depth,Compound(id=String("noonworld:sabre_leopard"),
                           GateWing=Byte(wing*side),OuterPost=Byte(int(offset==10)),
                           PersistenceRequired=Byte(1),Rotation=List[Float]([Float(0 if side>0 else 180), Float(0)]))))


def soldier(x,z,musket=False,sentry=False):
    guard(x,z)
    data=people[-1][2]
    data["Legion"]=Byte(1)
    data["Musket"]=Byte(int(musket))
    if sentry:
        data["GateSentry"]=Byte(1)


def fort():
    yard(46,42,[S,S,"cut_sandstone","terracotta","sandstone"])
    for axis in (0,1):
        for side in (-1,1):
            r = 40 if axis else 36
            length = 36 if axis else 40
            for u in range(-length,length+1):
                if abs(u)<=4 and not axis:
                    continue
                x,z = (side*r,u) if axis else (u,side*r)
                for d in range(-1,2):
                    dx,dz=(side*d,0) if axis else (0,side*d)
                    post(x+dx,z+dz,1,9,S)
                    for y in (1,3,8,9):
                        put(x+dx,y,z+dz,"cut_red_sandstone" if y in (3,9) else R)
                    if d==1:
                        put(x+dx,10,z+dz,"cut_sandstone")
                        if u%2==0:
                            put(x+dx,11,z+dz,S)
                if u%6==0:
                    dx,dz=(2*side,0) if axis else (0,2*side)
                    post(x+dx,z+dz,1,7,"chiseled_sandstone")
                    put(x+dx,8,z+dz,LIGHT)
    for z in (-36,36):
        for x in (-40,-8,8,40):
            for y in range(1,17):
                ring(x,y,z,4,4,R if y in (1,2,8,9,14,16) else "cut_sandstone")
                if y in (6,12,13):
                    for side in (-4,4):
                        put(x+side,y,z,"iron_bars")
                        put(x,y,z+side,"iron_bars")
            for y in (9,16):
                deck(x,y,z,4,4,S)
            for h in (1,10):
                fill(x-1,h,z-4,x+1,h+2,z+4,AIR)
                fill(x-4,h,z-1,x+4,h+2,z+1,AIR)
            post(x+2,z-3,1,16,"ladder",facing="south")
            ring(x,16,z,5,5,R)
            for a in range(-5,6):
                for side in (-5,5):
                    for dx,dz in ((a,side),(side,a)):
                        post(x+dx,z+dz,17,17+a%2,"cut_sandstone")
            standard(x,17,z)
            for dx in (-3,3):
                put(x+dx,17,z+3,"campfire")
        gate(z)
        fill(-4,7,z-1,4,9,z+1,R)
        fill(-3,6,z-1,3,6,z+1,"chiseled_red_sandstone")
        for x in (-2,0,2):
            put(x,5,z+side,"lantern",hanging="true")
        for dz in (-1,1):
            fill(-4,10,z+dz,4,10,z+dz,"sandstone_wall")
        # One sentry on each side of the closed iron gates.
        soldier(-5,28 if z>0 else -28,musket=True)
        soldier(3,41 if z>0 else -41,musket=True,sentry=True)
    for s in (-1,1):
        # Paired barracks with sleeping bays and workbenches.
        x=28*s
        for z in (-19,15):
            deck(x,0,z,7,8,WOOD)
            for h in range(1,7):
                ring(x,h,z,7,8,"cut_sandstone" if h<6 else R)
            for dx in (-7,7):
                for dz in (-8,-4,0,4,8):
                    post(x+dx,z+dz,1,7,"stripped_acacia_log")
                for dz in (-6,-2,2,6):
                    post(x+dx,z+dz,2,4,"iron_bars")
            for h in range(5):
                deck(x,7+h,z,8-2*h,9,R if h%2==0 else "red_terracotta")
            fill(x-2,1,z+8,x+2,4,z+8,AIR)
            for dx in (-5,5):
                for dz in (-6,-3,0,3):
                    put(x+dx,1,z+dz,"red_bed",part="head",facing="north")
                    put(x+dx,1,z+dz+1,"red_bed",part="foot",facing="north")
                put(x+dx,1,z+6,"barrel")
            put(x,1,z-6,"smithing_table")
            for dz in (-4,4):
                put(x,6,z+dz,"lantern",hanging="true")
            standard(x-3,1,z+9)
            standard(x+3,1,z+9)
            soldier(x, z+11)
        for z in range(-30,33,7):
            lamp(6*s,z,4)
        # Practice yard, targets and a covered armoury.
        for x in (9,13,17):
            post(s*x,-21,1,2,"hay_block")
            put(s*x,3,-21,"target")
            put(s*x,1,-19,"hay_block")
            fill(s*x,0,-16,s*x,0,-6,"red_terracotta")
        # Open military stores face the drill ground.
        x=13*s
        deck(x,0,12,4,4,"polished_granite")
        for dx in (-3,3):
            for z in (9,15):
                post(x+dx,z,1,5,"stripped_acacia_log")
                put(x+dx,6,z,"chiseled_sandstone")
            fill(x+dx,1,10,x+dx,2,14,"cut_sandstone")
            fill(x+dx,3,10,x+dx,4,14,"iron_bars")
        fill(x-2,1,9,x+2,4,9,"cut_sandstone")
        deck(x,5,12,4,4,"cut_red_sandstone")
        deck(x,6,12,2,2,"smooth_sandstone_slab")
        for dx in (-2,2):
            fill(x+dx,1,10,x+dx,1,12,"barrel")
            put(x+dx,2,10,"barrel")
            put(x+dx,4,15,"lantern",hanging="true")
        put(x-1,1,10,"smithing_table")
        put(x,1,10,"anvil")
        put(x+1,1,10,"grindstone")
        put(x,4,11,"lantern",hanging="true")
        for z in (19,22,25):
            deck(15*s,1,z,1,1,"hay_block")
            put(15*s,2,z,"barrel")
        soldier(10*s,-4)
        soldier(18*s,18)
    for z in range(-42,43):
        fill(-3,0,z,3,0,z,"polished_granite")
        for x in (-4,4):
            put(x,0,z,"chiseled_sandstone")
    for x in range(-36,37):
        fill(x,0,0,x,0,4,"cut_sandstone")
    for r,mat in ((5,R),(4,S),(3,"red_terracotta"),(2,LIGHT),(1,B)):
        ring(0,0,2,r,r,mat)
    for pos,state in blocks.items():
        if state[0]!="barrel":
            continue
        x,y,z=pos
        loot="legion_rations"
        if abs(x) in (11,15) and 10<=z<=12:
            loot="legion_rack" if abs(x)==11 and z==12 else "legion_armory"
        tiles[pos]=Compound(id=String("minecraft:barrel"),LootTable=String("noonworld:chests/"+loot))
    save("legion_fort")


def caravan_stall(x, z, color, role, profession, display):
    awning(x,z,color+"_wool")
    data=people[-1][2]
    data["Tags"].extend([String("noonworld.camp"),String("noonworld.camp."+role)])
    data["VillagerData"]["profession"]=String("minecraft:"+profession)
    data["CustomName"]=String('{"translate":"entity.noonworld.caravan_'+role+'"}')
    data["Rotation"][0]=Float(0)
    del data["Offers"]
    if role!="provisions":
        put(x-2,1,z,display)
    # A separate trading counter, a rug and a pennant in the stall colour.
    # Leave an open serving window but no headroom to jump over the counter.
    fill(x-2,3,z+1,x+2,3,z+1,"spruce_slab",type="top")
    fill(x-2,1,z-2,x+2,1,z-2,"spruce_fence",east="true",west="true")
    put(x,1,z-2,"spruce_fence_gate",facing="north")
    for side in (-2,2):
        put(x+side,1,z-1,"spruce_fence",north="true",south="true")
    put(x+2,1,z,"spruce_fence",north="true",south="true")
    put(x-2,2,z,"lantern")
    fill(x-2,1,z+2,x+2,1,z+2,color+"_carpet")
    banner(x,6,z,color)


def paddock(s):
    x=10*s
    for dx in range(-5,6):
        for z in range(11,20):
            if abs(dx)==5 or z in (11,19):
                props={key:"true" for key,a,b in (("west",-1,0),("east",1,0),("north",0,-1),("south",0,1))
                       if abs(dx+a)<=5 and 11<=z+b<=19 and (abs(dx+a)==5 or z+b in (11,19))}
                put(x+dx,1,z,"acacia_fence",**props)
    for dx in (-1,0,1):
        put(x+dx,1,11,"acacia_fence_gate",facing="north")
    for dx in (-5,5):
        for z in (11,19):
            post(x+dx,z,1,3,"stripped_acacia_log")
            put(x+dx,4,z,"lantern",hanging="false")
    for dx in (-1,0,1):
        put(x+dx,1,18,"water_cauldron",level="3")
    for dx in (-4,3):
        fill(x+dx,1,18,x+dx+1,1,18,"hay_block")
    # Keep animals on top of the fodder and troughs inside the pen.
    fill(x-4,2,19,x+4,2,19,"acacia_fence",east="true",west="true")
    for side in (-5,5):
        fill(x+side,2,17,x+side,2,18,"acacia_fence",north="true",south="true")
    for dx,z,kind in [(-3,13,"camel"),(3,13,"mule"),(-2,16,"llama"),(2,16,"llama")]:
        animal=Compound(id=String("minecraft:"+kind),PersistenceRequired=Byte(1),
                        Tags=List[String]([String("noonworld.camp")]), Tame=Byte(1),
                        Rotation=List[Float]([Float(180), Float(0)]))
        if kind=="llama":
            animal.update(Strength=Int(3),Variant=Int((s+1)+(dx>0)),ChestedHorse=Byte(1),
                          DecorItem=Compound(id=String("minecraft:"+("orange" if s<0 else "yellow")+"_carpet"),
                                             Count=Byte(1)))
        elif kind=="mule":
            animal["ChestedHorse"]=Byte(1)
        else:
            animal["SaddleItem"]=Compound(id=String("minecraft:saddle"),Count=Byte(1))
        people.append((x+dx,z,animal))


def dry():
    fort()

    yard(21, 18, ["terracotta", S, S, "sandstone"])
    # Keep the original yard's random stream independent of the expanded perimeter.
    for x in range(-27,28):
        for z in range(-23,24):
            if (x,0,z) not in blocks:
                put(x,0,z,S if (x+z)%5 else "cut_sandstone")
                post(x,z,1,8,AIR)
            if abs(x)==24 or abs(z)==21:
                put(x,0,z,"coarse_dirt")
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
    caravan_stall(0,-6,"yellow","provisions","farmer","hay_block")
    caravan_stall(-10,-14,"orange","materials","leatherworker","loom")
    caravan_stall(0,-14,"red","leader","cartographer","cartography_table")
    caravan_stall(10,-14,"cyan","imports","cleric","bookshelf")
    for i,(x,z) in enumerate(((0,-21),(0,21),(-24,0),(24,0))):
        guard(x,z,escort=i==0)
        data=people[-1][2]
        data.setdefault("Tags",List[String]()).append(String("noonworld.camp"))
        data["CaravanBow"]=Byte(int(i>=2))
        data["CustomName"]=String('{"translate":"entity.noonworld.caravan_guard"}')
    deck(0, 0, 5, 3, 2, "water")
    ring(0, 0, 5, 4, 3, "cut_sandstone")
    put(0, 1, 0, "campfire")
    for pos,state in blocks.items():
        if state[0]=="barrel":
            loot = "caravan_supplies" if pos[2]<0 else "caravan_goods"
            tiles[pos]=Compound(id=String("minecraft:barrel"), LootTable=String("noonworld:chests/"+loot))
    for s in (-1,1):
        paddock(s)
        x=19*s
        for t in (-1,1):
            post(x-3*s,t*6,1,2,"acacia_fence")
            post(x-3*s,t*10,1,2,"acacia_fence")
            fill(x-4*s,1,t*7,x-3*s,1,t*8,"hay_block")
            put(x-4*s,2,t*7,"hay_block")
            put(x-3*s,1,t*9,"composter",level="3")
        for z in (-8,7):
            deck(x,2,z,2,4,"spruce_planks")
            for dx in (-2,2):
                fill(x+dx,3,z-4,x+dx,3,z+4,"spruce_trapdoor",open="true",facing="east" if dx<0 else "west")
                for dz in (-3,3):
                    put(x+dx,1,z+dz,"dark_oak_log",axis="x")
                    post(x+dx,z+dz,3,5,"oak_fence")
                fill(x+dx,6,z-4,x+dx,6,z+4,"orange_wool")
            fill(x-1,7,z-4,x+1,7,z+4,"white_wool")
            fill(x-1,3,z-3,x+1,3,z-1,"hay_block")
            put(x,6,z+2,"lantern",hanging="true")
            banner(x,3,z+4,"yellow")
        for z in (-7,-5):
            put(8*s,1,z,"orange_carpet")
        for dz in (-6,-2):
            put(8*s-1,1,dz,"white_carpet")
    for x in (-2,2):
        put(x,1,0,"spruce_stairs",facing="west" if x<0 else "east")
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
    banner(-2,27,-2,"orange")
    for h in (6,12):
        ring(-2,h,-2,5,5,"polished_deepslate_slab")
        deck(-2,h,-2,3,3,WOOD)
        put(-1,h+1,-4,"barrel")
        put(-4,h+1,-4,"lantern")
        put(-4,h+1,-3,"cartography_table")
        put(-2,h,-5,"ladder",facing="south")
    for x in (-6,2):
        post(x,2,1,16,"stripped_spruce_log")
        put(x,17,1,"lantern")
    for dx in (-3,3):
        put(-2+dx,17,-2,"lectern")
    fill(-3,5,3,-1,5,3,"spruce_slab")
    for x in (-4,0):
        post(x,3,1,5,T)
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
    for s in (-1,1):
        for z in range(-11,12):
            put(s,0,z,"cobblestone" if z%4 else "polished_basalt")
        for z in (-10,10):
            post(2*s,z,1,4,"stone_bricks")
            put(2*s,5,z,"stone_brick_slab")
            put(s,4,z,"spruce_stairs",half="top",facing="east" if s>0 else "west")
        for z in (-7,-2,4):
            post(-9,z,1,2,"mossy_cobblestone_wall")
            put(-9,3,z,"lantern")
    fill(7,0,4,12,0,8,WOOD)
    post(12,7,1,3,T)
    put(12,4,7,"lantern")
    put(8,1,7,"campfire")
    put(9,1,8,"spruce_stairs",facing="south")
    put(10,1,-2,"bookshelf")
    put(11,1,-2,"lectern")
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
    for s in (-1,1):
        for dx in (-3,3):
            fill(7*s+dx,1,4,7*s+dx,1,9,"spruce_fence")
        for z in (-3,2):
            put(4*s,1,z,"barrel")
            put(4*s,2,z,"potted_red_mushroom")
        put(6*s,1,-7,"loom")
        put(7*s,1,-7,"smoker")
        for dx in range(-2,3):
            put(s*7+dx,1,9,"spruce_slab")
        put(s*3,1,10,"mossy_cobblestone_wall")
        put(s*3,2,10,"lantern")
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
    for x in (-8,-3,3,9):
        put(x,5,-4,"chain")
        put(x,4,-4,"lantern",hanging="true")
        for z in (-6,-1):
            put(x,1,z,"spruce_slab")
    for z in range(-6,11):
        for x in (1,3):
            put(x,0,z,"dark_oak_planks")
        put(2,1,z,"rail",shape="north_south")
    fill(6,1,-6,9,2,-5,"stripped_spruce_log",axis="x")
    put(-8,1,-6,"grindstone")
    put(9,1,-4,"crafting_table")
    for x,z in ((-5,2),(-7,-5),(8,-2),(9,1)):
        put(x,5,z,"cobweb")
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
    for x in (-12,-3):
        for z in (-10,-6,-2):
            fill(x,8,z,x,10,z,"glass_pane")
    for x in (-14,-7,0):
        post(x,5,1,7,T)
        put(x,8,5,"lantern")
    for z in (10,14,18):
        post(-8,z,1,8,T)
        put(-8,9,z,"lantern")
        put(-11,7,z,"barrel")
    for x in (-1,2):
        put(x,7,7,"barrel")
    banner(-3,15,6,"cyan")
    for y in (10,18,22):
        for dx in (-1,1):
            put(11+dx,y,-3,"glass")
    ring(11,25,-5,3,3,"spruce_fence")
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
    post(0,-2,18,19,T)
    banner(0,20,-2,"black")
    for x in (-3,3):
        for z in (-9,-7,-5,6,9):
            put(x,7,z,"dark_oak_fence")
        put(x,8,-7,"lantern")
    for x,z in [(-4,-1),(3,-8),(1,4),(-2,2)]:
        put(x,5,z,"magma_block")
        put(x,6,z,"water")
    fill(-2,7,-10,2,7,-10,"spruce_stairs",facing="north")
    put(0,7,-9,"cartography_table")
    put(1,7,-9,"lectern")
    put(0,7,-8,"lantern")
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
    for x,z in [(-10,-11),(0,-11),(10,-11),(-11,-2),(11,-2),(-11,6),(11,6)]:
        put(x+2,1,z,"barrel")
        put(x+2,2,z,"potted_crimson_fungus")
        put(x-2,2,z,"soul_lantern")
        fill(x-2,1,z+3,x+2,1,z+3,"purple_carpet")
    for x in (-15,15):
        for z in range(-14,16,4):
            post(x,z,1,6,"polished_blackstone_bricks")
            put(x,3,z,L)
    for x in (-5,5):
        for z in (-5,5):
            put(x,1,z,"chiseled_polished_blackstone")
            put(x,2,z,"soul_lantern")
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
    for r in (3,7,11,15):
        for x in (-r,r):
            for z in (-r,r):
                post(x,z,1,7,"polished_basalt")
                put(x,3,z,"gilded_blackstone")
                for dx in (-1,1):
                    put(x+dx,1,z+1,"cracked_deepslate_tiles")
        for z in range(-r+1,r,3):
            put(r-1,0,z,"chiseled_deepslate")
            put(1-r,0,z,"polished_blackstone")
    ring(0,0,0,2,2,"gilded_blackstone")
    for x in (-2,2):
        for z in (-2,2):
            post(x,z,4,7,"chain")
            put(x,3,z,"soul_lantern",hanging="true")
    save("ancient_maze")


def white():
    yard(32,34,["snow_block","snow_block","packed_ice"])
    for z in range(-15,35):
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
    for s in (-1,1):
        for x in range(5,30):
            z=-15-(x-5)//2
            h=max(3,28-x+rng.randint(-3,3))
            fill(x*s,1,z-3,x*s,h,z,"packed_ice")
            post(x*s,z+1,1,h-2,"blue_ice" if x%3 else "snow_block")
            post(x*s,z,h+1,h+2,"snow_block")
        for x in (4,5):
            post(x*s,-10,1,20,"quartz_pillar")
            for y in (2,9,18,21):
                deck(x*s,y,-10,1,1,"chiseled_quartz_block")
        for z in range(-6,29,6):
            x=15+z//4
            deck(s*x,1,z,2,2,"quartz_bricks")
            post(s*x,z,2,9,"quartz_pillar")
            deck(s*x,10,z,1,1,"quartz_slab")
            put(s*x,11,z,L)
            for dx in (-1,1):
                post(s*x+dx,z,2,6,"packed_ice")
            for dz in (-2,2):
                put(s*x,2,z+dz,"white_candle",candles="4",lit="true")
        for z in range(-6,33):
            put(4*s,0,z,"quartz_bricks")
            if z%4==0:
                put(4*s,0,z,L)
                put(4*s,1,z,"white_stained_glass")
            for x in range(6,31):
                if (x-21)**2+(z-10)**2<65:
                    put(s*x,0,z,"blue_ice")
                elif rng.random()<.16 and blocks.get((x*s,1,z),(AIR,))[0]==AIR:
                    put(x*s,1,z,"snow",layers=str(rng.randint(1,4)))
    for h in range(6):
        fill(-5+h,22+h,-12,5-h,22+h,-10,"quartz_bricks")
        put(0,22+h,-10,L)
    for y in range(2,18,3):
        for x in (-3,3):
            put(x,y,-12,"chiseled_quartz_block")
    save("white_forecourt")


if __name__ == "__main__":
    grey()
    dry()
    heights()
    forest()
    sea()
    rift()
    white()
