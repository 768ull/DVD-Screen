#!/usr/bin/env python3
"""Create DVD Screen XMB and runtime art from Wikimedia Commons sources."""
from pathlib import Path
from urllib.request import Request, urlopen
from urllib.error import URLError
import subprocess
import tempfile
import sys

from PIL import Image, ImageDraw, ImageFont, ImageOps

ROOT = Path(__file__).resolve().parents[1]
XMB = ROOT / "assets" / "xmb"
APP = ROOT / "assets" / "app"

DVD_VIDEO_SVG = "https://upload.wikimedia.org/wikipedia/commons/e/e7/DVD-Video_Logo.svg"
DVD_CLASSIC_SVG = "https://commons.wikimedia.org/wiki/Special:Redirect/file/DVD_logo.svg"
SCREENSAVER_FRAME = (
    "https://thumb.wikimedia.org/wikipedia/commons/thumb/a/a4/"
    "DVD_screensaver.webm/960px-DVD_screensaver.webm.jpg"
)

def download(url, target):
    request = Request(url, headers={"User-Agent": "DVD-Screen-PS3/1.0 (asset generation)"})
    with urlopen(request, timeout=45) as response:
        target.write_bytes(response.read())

def fallback_logo(width=1024, height=614):
    image = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 210)
    except OSError:
        font = ImageFont.load_default()
    text = "DVD"
    box = draw.textbbox((0, 0), text, font=font)
    draw.text(((width - (box[2] - box[0])) / 2, height * 0.18), text, fill="white", font=font)
    draw.ellipse((width * 0.06, height * 0.12, width * 0.94, height * 0.76),
                 outline="white", width=max(5, width // 95))
    draw.text((width * 0.35, height * 0.72), "VIDEO", fill="white", font=font)
    return image

def svg_image(url, work_dir, filename, width):
    svg_path = work_dir / (filename + ".svg")
    png_path = work_dir / (filename + ".png")
    try:
        download(url, svg_path)
        subprocess.run(
            ["rsvg-convert", "-w", str(width), "-o", str(png_path), str(svg_path)],
            check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE
        )
        return Image.open(png_path).convert("RGBA")
    except Exception as exc:
        print("Asset fallback for", filename, ":", exc, file=sys.stderr)
        return fallback_logo()

def black_backed(image):
    canvas = Image.new("RGBA", image.size, (0, 0, 0, 255))
    canvas.alpha_composite(image)
    return canvas.convert("RGB")

def main():
    XMB.mkdir(parents=True, exist_ok=True)
    APP.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="dvd-screen-assets-") as temp:
        work = Path(temp)
        video = svg_image(DVD_VIDEO_SVG, work, "dvd-video", 1024)
        classic = svg_image(DVD_CLASSIC_SVG, work, "dvd-classic", 1024)

        # SDL_LoadBMP is part of SDL2 itself; no SDL_image dependency is required.
        black_backed(video).save(APP / "dvd_video.bmp", format="BMP")
        black_backed(classic).save(APP / "dvd_classic.bmp", format="BMP")

        icon = Image.new("RGB", (320, 176), "black")
        icon_logo = black_backed(video)
        icon_logo.thumbnail((292, 160), Image.Resampling.LANCZOS)
        icon.paste(icon_logo, ((320 - icon_logo.width) // 2, (176 - icon_logo.height) // 2))
        icon.save(XMB / "ICON0.PNG", format="PNG", optimize=True)

        try:
            frame_path = work / "dvd-screensaver-frame.jpg"
            download(SCREENSAVER_FRAME, frame_path)
            frame = Image.open(frame_path).convert("RGB")
            background = ImageOps.fit(frame, (1920, 1080), method=Image.Resampling.LANCZOS)
        except Exception as exc:
            print("Could not fetch Wikimedia frame; using locally composed fallback:", exc,
                  file=sys.stderr)
            background = Image.new("RGB", (1920, 1080), "black")
            fallback = black_backed(video)
            fallback.thumbnail((820, 500), Image.Resampling.LANCZOS)
            background.paste(fallback, (1920 - fallback.width - 120,
                                        1080 - fallback.height - 90))
        background.save(XMB / "PIC1.PNG", format="PNG", optimize=True)

    print("Generated assets/xmb/ICON0.PNG (320x176)")
    print("Generated assets/xmb/PIC1.PNG (1920x1080)")
    print("Generated assets/app/dvd_video.bmp and dvd_classic.bmp")

if __name__ == "__main__":
    main()
