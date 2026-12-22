from pathlib import Path
from PIL import Image

sprites = [
    ("SPRITE_BTN_A", "assets/touch/btn_a.png"),
    ("SPRITE_BTN_B", "assets/touch/btn_b.png"),
    ("SPRITE_JOY_BASE", "assets/touch/joy_base.png"),
    ("SPRITE_JOY_NUB", "assets/touch/joy_nub.png"),
    ("SPRITE_START", "assets/touch/btn_start.png"),
]

out_path = Path("src/apps/touch_sprites.h")
with out_path.open("w", encoding="utf-8") as out:
    out.write("#pragma once\n#include <cstdint>\n\n")
    for name, path in sprites:
        im = Image.open(path).convert("RGBA")
        pixels = list(im.getdata())
        # Turn solid white background pixels transparent if not already alpha-masked
        cleaned = [
            (r, g, b, 0) if (r > 245 and g > 245 and b > 245 and a == 255) else (r, g, b, a)
            for (r, g, b, a) in pixels
        ]
        im.putdata(cleaned)
        w, h = im.size
        raw = ", ".join(str(b) for b in im.tobytes())
        out.write(f"constexpr int {name}_W = {w}, {name}_H = {h};\n")
        out.write(f"constexpr uint8_t {name}_RGBA[] = {{{raw}}};\n\n")

print(f"Generated {out_path}")
