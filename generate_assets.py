import os
import struct
import zlib

def create_png(filename, color_rgb):
    width, height = 16, 16
    # Create simple raw RGBA pixel data with a central shape (e.g. diamond/circle)
    pixels = bytearray()
    r, g, b = color_rgb
    for y in range(height):
        for x in range(width):
            # Draw a nice centered icon shape
            dist = abs(x - 7.5) + abs(y - 7.5)
            if dist <= 6.0:
                # add shading
                factor = 1.0 - (dist / 8.0) * 0.3
                pr = int(r * factor)
                pg = int(g * factor)
                pb = int(b * factor)
                pixels.extend(bytes([pr, pg, pb, 255]))
            else:
                pixels.extend(bytes([0, 0, 0, 0]))

    def chunk(tag, data):
        return struct.pack('>I', len(data)) + tag + data + struct.pack('>I', zlib.crc32(tag + data) & 0xffffffff)

    raw_data = bytearray()
    for y in range(height):
        raw_data.append(0) # filter type 0
        for x in range(width):
            idx = (y * width + x) * 4
            raw_data.extend(pixels[idx:idx+4])

    compressed = zlib.compress(raw_data)
    ihdr = struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0)
    
    png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', ihdr) + chunk(b'IDAT', compressed) + chunk(b'IEND', b'')
    os.makedirs(os.path.dirname(filename), exist_ok=True)
    with open(filename, 'wb') as f:
        f.write(png)

types = {
    "oak": (34, 139, 34),
    "dirt": (139, 69, 19),
    "gravel": (128, 128, 128),
    "sand": (238, 214, 175),
    "clay": (160, 170, 180),
    "coal": (40, 40, 40),
    "iron": (216, 216, 216),
    "gold": (255, 215, 0),
    "redstone": (255, 0, 0),
    "lapis": (0, 0, 205),
    "diamond": (0, 255, 255),
    "emerald": (0, 255, 127),
    "netherrack": (139, 0, 0),
    "glowstone": (255, 255, 0),
    "quartz": (245, 245, 245),
    "obsidian": (72, 61, 139)
}

base_dir = "C:/Dev/BonsaiOrchards/src/main/resources/assets/bonsaiorchards"

# Textures
for name, col in types.items():
    create_png(f"{base_dir}/textures/item/{name}_sapling.png", col)
    create_png(f"{base_dir}/textures/item/{name}_acorn.png", (col[0], min(255, col[1]+40), col[2]))
    create_png(f"{base_dir}/textures/item/{name}_resin.png", (min(255, col[0]+60), col[1], col[2]))

create_png(f"{base_dir}/textures/block/bonsai_pot.png", (200, 100, 50))
create_png(f"{base_dir}/textures/block/bonsai_soil.png", (120, 80, 40))
create_png(f"{base_dir}/textures/item/bonsai_pot.png", (200, 100, 50))

# Models & Blockstates
os.makedirs(f"{base_dir}/blockstates", exist_ok=True)
os.makedirs(f"{base_dir}/models/block", exist_ok=True)
os.makedirs(f"{base_dir}/models/item", exist_ok=True)

with open(f"{base_dir}/blockstates/bonsai_pot.json", "w") as f:
    f.write('{\n  "variants": {\n    "": {\n      "model": "bonsaiorchards:block/bonsai_pot"\n    }\n  }\n}')

with open(f"{base_dir}/models/block/bonsai_pot.json", "w") as f:
    f.write('{\n  "parent": "block/cube_all",\n  "textures": {\n    "all": "bonsaiorchards:block/bonsai_pot"\n  }\n}')

with open(f"{base_dir}/models/item/bonsai_pot.json", "w") as f:
    f.write('{\n  "parent": "bonsaiorchards:block/bonsai_pot"\n}')

for name in types.keys():
    for suffix in ["sapling", "acorn", "resin"]:
        item_name = f"{name}_{suffix}"
        model_content = f'{{\n  "parent": "item/generated",\n  "textures": {{\n    "layer0": "bonsaiorchards:item/{item_name}"\n  }}\n}}'
        with open(f"{base_dir}/models/item/{item_name}.json", "w") as f:
            f.write(model_content)

print("Assets generated successfully!")
