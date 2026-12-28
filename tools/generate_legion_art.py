"""Pixel art for the Gate Legion. Run with Python 3 and Pillow."""
from pathlib import Path
from random import Random
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/noonworld/textures"


def save(image, key):
    path = OUT / (key+".png")
    path.parent.mkdir(exist_ok=True,parents=True)
    image.save(path)


def sprite(rows, palette, name):
    size = len(rows)
    image = Image.new("RGBA", (size, size))
    pen = ImageDraw.Draw(image)
    for y, row in enumerate(rows):
        assert len(row) <= size, (y, row)
        for x, c in enumerate(row):
            if c != ".":
                pen.point((x, y), "#"+palette[c])
    # Keep the 24-pixel design while allowing all four atlas mip levels.
    if size == 24:
        image = image.resize((48, 48), Image.Resampling.NEAREST)
    save(image, "item/"+name)


def musket():
    # The 1.55-block hand model uses 24 texels. A single round uses 16.
    palette = dict(k="515f6d", s="657887", m="93a8b4", h="dce0cf",
                   r="6a3924", t="864329", l="995f29",
                   w="7a4027", b="a7582b", o="d98743", a="9e5a1c",
                   g="e3a83d", y="ffe08b")
    sprite([
        ".....................sm",
        "....................shmk",
        "...................shmsk",
        "..................shms",
        ".................symsbr",
        "................shygal",
        "...............shmsbwr",
        "..............shmsbr",
        ".............shmsbwr",
        "............shmsbwr",
        "........km.symsbwr",
        ".....mskhsshygabl",
        ".....skkkhmsbwr",
        "......kmkhmsbwr",
        "......ksmygbwr",
        ".....rwgyabwr",
        "....tobbgwral",
        "...tobwwlayl",
        ".ttobwr..ll",
        "lgobbbt",
        "lyobbwr",
        ".lgbwr",
        "..lal",
        "",
    ], palette, "legion_musket")

    # Loose ammunition, drawn at the same pixel density as vanilla items.
    shape = [
        "...dddd",
        "..dhhhgd",
        ".dhyyhgad",
        "dhyyhgggad",
        "dyhhgggaad",
        "dhggggaaad",
        "dggggaaagd",
        ".daggaagd",
        "..daggad",
        "...dddd",
    ]
    rows = [""]*3 + ["..."+row for row in shape] + [""]*3
    for metal, colors in {
        "iron": ("383944","666d7b","858d9c","b3c5d0","f1f9ff"),
        "copper": ("763521","ab4729","cf6838","f59d58","fff4c1"),
        "gold": ("94501b","bf781d","edae27","ffe567","fffadb"),
        "amethyst": ("44245e","6d44a1","9866d8","c09bff","fff2ff"),
        "diamond": ("12565f","168d93","27c9c2","77f5e9","edffff"),
        "netherite": ("241e26","383039","51444a","806f74","d5c2bb"),
        "flint_potion": ("22222b","383944","515763","89939b","e4ecf1"),
    }.items():
        sprite(rows, dict(zip("daghy", colors)), metal+"_shot")
    sprite([""]*8 + ["..........w", ".........ww", "........ww", ".......ww"] + [""]*4,
           {"w":"ffffff"}, "flint_potion_glint")


def heraldry():
    # Half-mask: crown of sparks, lion's mane and muzzle, anvil.
    rows = [
        "..........",".........#","....#...##","....##..##",".....#####",
        "...#######","..########",".###..####",".##.##..##","..##..####",
        ".###.#####","####.##..#",".###..##.#","..###...##",".####..###",
        "#####..###",".####.#...","..###.##..",".####..###","..####..##",
        "...###.#..","..####.###","...####...","....##.###",".....#.###",
        "......#.##","........##",".........#","..........","..########",
        "...#######","....######",".......###","........##",".......###",
        "......####",".....#####","..........","..........",".........."]
    img=Image.new("RGBA",(64,64))
    for y,row in enumerate(rows):
        for x,c in enumerate(row+row[::-1]):
            if c=="#":
                for origin in (1,22):
                    img.putpixel((origin+x,y+1),(255,255,255,255))
    save(img,"entity/banner/lionsmith")
    shield=Image.new("RGBA",(64,64))
    shield.paste(img.crop((1,1,21,41)).resize((12,22),Image.Resampling.NEAREST),(1,1))
    save(shield,"entity/shield/lionsmith")


def leopard():
    # Box UV coordinates shared with SabreLeopardModel. All dimensions are in texels.
    rng = Random(72)
    img = Image.new("RGBA", (128, 128))
    d = ImageDraw.Draw(img)
    fur = "#c67b34"
    cream = "#f9dc9c"
    ink = "#301f1c"
    red = "#801f22"
    brass = "#d89432"
    gold = "#ffda74"

    def patch(x, y, w, h, color):
        d.rectangle((x, y, x+w-1, y+h-1), color)

    def pixels(x, y, rows, colors):
        for j, row in enumerate(rows):
            for i, c in enumerate(row):
                if c in colors:
                    d.point((x+i, y+j), colors[c])

    def coat(x, y, w, h):
        patch(x, y, w, h, fur)
        for i in range(x, x+w):
            for j in range(y, y+h):
                if rng.random() < .22:
                    d.point((i, j), rng.choice(("#d9903e", "#ae6229", "#e09e4a")))
        for j in range(y, y+h-3, 5):
            for i in range(x, x+w-4, 6):
                pixels(i+rng.randrange(2), j+rng.randrange(2), [" kk ", "kook", " k k"],
                       {"k": "#503020", "o": "#925027"})

    coat(0, 0, 76, 37)
    coat(76, 0, 52, 24)
    coat(0, 38, 50, 22)
    coat(0, 62, 26, 19)
    coat(50, 84, 20, 14)
    coat(84, 62, 26, 13)
    patch(0, 34, 76, 3, "#dda058")
    patch(0, 36, 76, 1, cream)
    patch(50, 95, 20, 3, "#e9b867")
    coat(0, 103, 24, 12)
    coat(24, 103, 24, 12)
    for x in (24, 39):
        for i in (1, 5):
            patch(x+i, 112, 2, 3, ink)
    patch(24, 112, 2, 3, ink)
    patch(45, 112, 3, 3, ink)
    patch(56, 62, 14, 7, ink)
    patch(60, 66, 2, 3, "#cb8754")
    face = ["ookookkkkookoo", "okokookkookoko", "koooggkkggoook",
            "okkkoggggokkko", "gwwkkoggokkwwg",
            "okyikggggkiyko", "ogkkggggggkkgo", "ggwkggggggkwgg",
            "kwwwggggggwwwk", "wwkwggggggwkww", "wwwwwwwwwwwwww"]
    assert all(len(row) == 14 for row in face)
    pixels(11, 49, face, dict(k=ink, o=fur, g="#edae4c", w=cream, y="#ffd62e", i="#12100e"))
    patch(94, 38, 24, 9, cream)
    patch(98, 38, 8, 4, "#e4a454")
    pixels(98, 42, ["ookkkkoo", "wwkrrkww", "wawkkwaw", "awawwawa", "wwwkkwww"],
           dict(o=fur, k=ink, w=cream, a="#9f714c", r="#69382e"))
    patch(74, 84, 20, 7, ink)
    patch(78, 84, 6, 4, "#ab4440")
    patch(74, 89, 20, 2, cream)
    patch(70, 62, 8, 7, "#fffae3")
    patch(70, 64, 8, 1, "#ddbf89")
    patch(74, 65, 2, 4, "#eee3be")
    patch(78, 62, 4, 3, "#fff8df")
    patch(26, 62, 30, 13, "#a95b25")
    patch(26, 71, 30, 3, "#d89343")
    for x in (35, 37, 39):
        patch(x, 73, 1, 2, ink)
        patch(x, 73, 1, 1, cream)
    for x, y, w, h in [(50,38,44,20), (0,84,22,11), (24,84,24,19)]:
        patch(x, y, w, h, red)
        patch(x, y, w, 1, brass)
        patch(x, y+h-2, w, 1, brass)
        patch(x, y+h-1, w, 1, "#421819")
        for u in range(x+1, x+w-1, 4):
            patch(u, y+2, 1, 1, gold)
    # Lion mask on the gorget and both shoulder plates.
    for x, y in [(2,86), (24,94), (36,94)]:
        pixels(x, y, ["aaaaaaaaa", "rgagggagr", "rgggggggr", "rgkgggkgr",
                      "ragkgkgar", "rrgwkwgrr", "rrragarrr", "aaagggaaa", "kkkkkkkkk"],
               dict(a=brass, g=gold, w=cream, r=red, k="#44151b"))
    save(img, "entity/sabre_leopard")


if __name__=="__main__":
    musket()
    heraldry()
    leopard()
