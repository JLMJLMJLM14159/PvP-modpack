"""Draws Breachpoint's 16x16 textures (run from the breachpoint folder: python3 tools/make_textures.py)."""
from pathlib import Path
from PIL import Image

OUT = Path("src/main/resources/assets/breachpoint/textures")

BLACK = (28, 28, 32, 255)
DARK = (52, 54, 60, 255)
GREY = (96, 100, 108, 255)
LIGHT = (150, 154, 160, 255)
RED = (200, 36, 36, 255)
BRIGHT = (255, 80, 64, 255)
GREEN = (70, 210, 90, 255)
YELLOW = (230, 190, 60, 255)
TAN = (150, 112, 70, 255)
TAN_D = (110, 80, 48, 255)
CLEAR = (0, 0, 0, 0)


def img():
    return Image.new("RGBA", (16, 16), CLEAR)


def rect(im, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            im.putpixel((x, y), c)


def outline(im, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        im.putpixel((x, y0), c)
        im.putpixel((x, y1), c)
    for y in range(y0, y1 + 1):
        im.putpixel((x0, y), c)
        im.putpixel((x1, y), c)


def breach_charge():
    """Item: a boxy device with a keypad and a red light, strapped with tape."""
    im = img()
    rect(im, 2, 4, 13, 12, DARK)
    outline(im, 2, 4, 13, 12, BLACK)
    rect(im, 3, 5, 12, 6, GREY)          # top edge highlight
    rect(im, 4, 8, 8, 11, BLACK)         # keypad
    for x in (5, 7):
        for y in (9, 10):
            im.putpixel((x, y), LIGHT)
    rect(im, 10, 8, 11, 9, RED)          # display
    im.putpixel((10, 8), BRIGHT)
    rect(im, 2, 7, 13, 7, TAN_D)         # strap
    im.putpixel((12, 2), RED)            # antenna light
    rect(im, 12, 3, 12, 3, BLACK)
    return im


def charge_top():
    im = img()
    rect(im, 0, 0, 15, 15, DARK)
    outline(im, 0, 0, 15, 15, BLACK)
    rect(im, 2, 2, 8, 8, BLACK)
    for x in (3, 5, 7):
        for y in (3, 5, 7):
            im.putpixel((x, y), LIGHT)
    rect(im, 10, 2, 13, 4, RED)
    rect(im, 11, 3, 12, 3, BRIGHT)
    rect(im, 0, 11, 15, 12, TAN_D)
    rect(im, 11, 7, 13, 9, GREY)
    return im


def charge_side():
    im = img()
    rect(im, 0, 0, 15, 15, DARK)
    rect(im, 0, 0, 15, 1, GREY)
    outline(im, 0, 0, 15, 15, BLACK)
    rect(im, 3, 6, 4, 9, RED)
    rect(im, 0, 11, 15, 12, TAN_D)
    for x in range(6, 14, 2):
        im.putpixel((x, 7), YELLOW)
    return im


def defuse_kit():
    """Item: a small tool pouch with pliers and a green light."""
    im = img()
    rect(im, 2, 6, 13, 13, TAN)
    outline(im, 2, 6, 13, 13, TAN_D)
    rect(im, 3, 7, 12, 8, TAN_D)         # flap
    rect(im, 5, 2, 6, 6, LIGHT)          # pliers
    rect(im, 9, 2, 10, 6, LIGHT)
    rect(im, 6, 5, 9, 5, GREY)
    im.putpixel((11, 10), GREEN)
    im.putpixel((11, 11), GREEN)
    rect(im, 4, 10, 8, 11, BLACK)
    return im


OLIVE = (92, 104, 60, 255)
OLIVE_D = (62, 72, 40, 255)
WHITE = (232, 232, 236, 255)
STEEL = (120, 130, 140, 255)


def grenade_body(im, body, dark):
    """A round grenade with a lever and pin, shared by the three kinds."""
    for y in range(5, 15):
        for x in range(3, 13):
            if (x - 7.5) ** 2 / 25 + (y - 9.5) ** 2 / 25 <= 1:
                im.putpixel((x, y), body)
    for y in range(5, 15):
        for x in range(3, 13):
            if im.getpixel((x, y)) == body and (x - 7.5) ** 2 / 25 + (y - 9.5) ** 2 / 25 > 0.7:
                im.putpixel((x, y), dark)
    rect(im, 6, 2, 9, 4, STEEL)          # fuse head
    rect(im, 9, 3, 11, 8, LIGHT)         # lever
    rect(im, 4, 1, 5, 2, YELLOW)         # pin ring
    im.putpixel((5, 3), YELLOW)


def frag_grenade():
    im = img()
    grenade_body(im, OLIVE, OLIVE_D)
    for x in (5, 8):
        for y in (8, 11):
            im.putpixel((x, y), OLIVE_D)
    return im


def smoke_grenade():
    im = img()
    rect(im, 4, 4, 11, 14, GREY)        # canister
    outline(im, 4, 4, 11, 14, DARK)
    rect(im, 5, 7, 10, 8, WHITE)         # band
    rect(im, 6, 2, 9, 3, STEEL)
    rect(im, 9, 3, 11, 7, LIGHT)
    rect(im, 4, 1, 5, 2, YELLOW)
    return im


def flashbang():
    im = img()
    rect(im, 5, 4, 10, 14, STEEL)
    outline(im, 5, 4, 10, 14, DARK)
    for y in range(6, 14, 2):
        rect(im, 6, y, 9, y, WHITE)       # vents
    rect(im, 6, 2, 9, 3, LIGHT)
    rect(im, 9, 3, 11, 7, LIGHT)
    rect(im, 4, 1, 5, 2, YELLOW)
    return im


def main():
    (OUT / "item").mkdir(parents=True, exist_ok=True)
    (OUT / "block").mkdir(parents=True, exist_ok=True)
    breach_charge().save(OUT / "item" / "breach_charge.png")
    defuse_kit().save(OUT / "item" / "defuse_kit.png")
    frag_grenade().save(OUT / "item" / "frag_grenade.png")
    smoke_grenade().save(OUT / "item" / "smoke_grenade.png")
    flashbang().save(OUT / "item" / "flashbang.png")
    charge_top().save(OUT / "block" / "charge_block_top.png")
    charge_side().save(OUT / "block" / "charge_block_side.png")


if __name__ == "__main__":
    main()
