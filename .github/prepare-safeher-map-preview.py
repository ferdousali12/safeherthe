import csv
import io
import json
import math
import subprocess
import urllib.request
from collections import Counter
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

for name in ("02-home-live-map", "03-safe-journey"):
    path = next(Path("captures").rglob(f"slides-{name}.png"))
    shot = Image.open(path).convert("RGB")
    width, height = shot.size
    print(f"SHOT {name} {width} {height}")
    output = subprocess.check_output(["tesseract", str(path), "stdout", "--psm", "11", "tsv"], text=True)
    tokens = list(csv.DictReader(io.StringIO(output), delimiter="\t"))
    for row in tokens:
        if row.get("text", "").strip():
            print("OCR", name, *(row[k] for k in ("left", "top", "width", "height", "text")))
    colors = Counter(shot.getdata())
    print("COLORS", name, colors.most_common(10))
    for y in range(0, height, 10):
        row = [shot.getpixel((x, y)) for x in range(width//6, width*5//6)]
        dominant, count = Counter(row).most_common(1)[0]
        if count >= len(row)*0.65:
            print("ROW", name, y, dominant, count)

lat, lng, zoom = 31.5204, 74.3587, 16
n = 2 ** zoom
cx = (lng + 180) / 360 * n * 256
cy = (1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * n * 256
width, height = 640, 360
left, top = round(cx - width / 2), round(cy - height / 2)
result = Image.new("RGB", (width, height))
for x in range(left//256, (left+width-1)//256+1):
    for y in range(top//256, (top+height-1)//256+1):
        request = urllib.request.Request(
            f"https://tile.openstreetmap.org/{zoom}/{x}/{y}.png",
            headers={"User-Agent": "SafeHerSemesterPresentation/1.0 (+https://github.com/ferdousali12/safeherthe)"}
        )
        with urllib.request.urlopen(request, timeout=12) as response:
            tile = Image.open(io.BytesIO(response.read())).convert("RGB")
        result.paste(tile, (x*256-left, y*256-top))
draw = ImageDraw.Draw(result)
px, py = width//2, height//2
draw.polygon([(px-14,py-15), (px+14,py-15), (px,py+8)], fill="#512782", outline="#ffffff", width=2)
draw.ellipse((px-15,py-36,px+15,py-6), fill="#512782", outline="#ffffff", width=3)
draw.ellipse((px-5,py-26,px+5,py-16), fill="#ffffff")
font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 12)
draw.rounded_rectangle((9,9,235,30), radius=5, fill="#ffffff")
draw.text((16,12), "Lahore · Example location", fill="#392455", font=font)
draw.rectangle((width-214,height-20,width,height), fill="#ffffff")
draw.text((width-208,height-17), "© OpenStreetMap contributors", fill="#322a3b", font=font)
result.save("safeher-lahore-map.png", optimize=True)
