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
    for metal, colors in {
        "iron": ("383944","666d7b","858d9c","b3c5d0","f1f9ff"),
        "copper": ("763521","ab4729","cf6838","f59d58","fff4c1"),
        "gold": ("94501b","bf781d","edae27","ffe567","fffadb"),
    }.items():
        sprite([
            "",
            "",
            "",
            "..........ss",
            ".........sHMs",
            ".......ssmHMs",
            "......yhhamms",
            ".....yyhggas",
            "....ayhhgaad",
            "...dhyhggad",
            "...dhgggad",
            "....dagad",
            ".....ddd",
            "",
            "",
            "",
        ], dict(zip("daghy", colors),s="3f464f",H="ecf6ff",
                M="93a1ad",m="636f78"), metal+"_shot")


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
    random=Random(42)
    img=Image.new("RGBA",(64,32),"#c78940")
    d=ImageDraw.Draw(img)
    for y in range(32):
        for x in range(64):
            if random.random()<.26:
                d.point((x,y), random.choice(("#dfaa58","#b76a30","#965129")))
    for y in range(1,32,4):
        for x in range(1,62,5):
            u=x+random.randrange(3)
            v=y+random.randrange(2)
            d.line((u,v,u+1,v,u+2,v+1,u+1,v+2),"#432419")
            d.point((u,v+2),"#59301c")
    d.rectangle((48,0,54,4),"#fff3cf")
    for y,row in enumerate(["bgbgb","kwgwk","kagak","wgwgw"]):
        for x,color in enumerate(row):
            d.point((5+x,5+y),dict(b="#643715",g="#d28b32",k="#251712",w="#ffe5b8",a="#ffcd26")[color])
    d.rectangle((2,26,4,27),"#ffe2ae")
    d.point((3,26),"#371a15")
    save(img,"entity/sabre_leopard")


if __name__=="__main__":
    musket()
    heraldry()
    leopard()
