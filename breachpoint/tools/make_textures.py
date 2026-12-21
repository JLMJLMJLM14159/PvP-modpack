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


def main():
    (OUT / "item").mkdir(parents=True, exist_ok=True)
    (OUT / "block").mkdir(parents=True, exist_ok=True)
    breach_charge().save(OUT / "item" / "breach_charge.png")
    defuse_kit().save(OUT / "item" / "defuse_kit.png")
    charge_top().save(OUT / "block" / "charge_block_top.png")
    charge_side().save(OUT / "block" / "charge_block_side.png")


if __name__ == "__main__":
    main()
