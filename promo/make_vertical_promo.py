#!/usr/bin/env python3
"""Render a vertical Evexia promo from the supplied screen recording."""
from __future__ import annotations

import bisect
import json
import math
import subprocess
from dataclasses import dataclass
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageOps

ROOT = Path(__file__).resolve().parent.parent
RECORDING = ROOT / "SAMPLES" / "PROMO EXAMPLES" / "FINAL.mp4"
AUDIO = ROOT / "SAMPLES" / "Infactuated.mp3"
ICON = ROOT / "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"
FONT_DIR = ROOT / "app/src/main/res/font"
BEATS_FILE = ROOT / "promo/audio_beats.json"
OUTPUT = ROOT / "Evexia-promo-9x16.mp4"

WIDTH, HEIGHT = 1080, 1920
FPS = 30
DURATION = 35.0
END_CARD_START = 28.2
SCREEN_SOURCE = (720, 1596)
SCREEN_SIZE = (680, 1400)
PHONE_SIZE = (720, 1440)
PHONE_POSITION = (180, 420)

CREAM = (245, 242, 233)
MUTED = (177, 179, 170)
CITRON = (216, 255, 99)
PURPLE = (123, 101, 171)


@dataclass(frozen=True)
class Scene:
    start: float
    end: float
    source_start: float
    source_end: float
    kicker: str
    feature: str
    title: tuple[str, str]
    subtitle: str
    transition: str


SCENES = (
    Scene(3.2, 8.2, 1.2, 3.1, "A CALMER START", "HOME",
          ("Your day,", "at a glance."),
          "Classes, tasks and study—together on Home.", "rise"),
    Scene(8.2, 13.2, 7.1, 7.7, "KEEP IT ALL IN REACH", "SUBJECTS",
          ("One place for", "every subject."),
          "Bring your study materials into one organised space.", "scale"),
    Scene(13.2, 18.2, 8.45, 8.45, "MAKE SPACE FOR WHAT'S NEXT", "TIMETABLE",
          ("A week that", "makes sense."),
          "Keep your classes and weekly rhythm in view.", "push_left"),
    Scene(18.2, 23.2, 14.45, 14.85, "READY WHEN YOU NEED IT", "STUDENT ID",
          ("Your student card,", "right there."),
          "Keep your school details close at hand.", "zoom"),
    Scene(23.2, 28.2, 20.0, 21.2, "MAKE IT FEEL LIKE YOU", "PERSONALISE",
          ("Your study space,", "your style."),
          "Choose your theme, colours and preferences.", "wipe"),
)

_fonts: dict[tuple[str, int], ImageFont.FreeTypeFont] = {}


def font(name: str, size: int) -> ImageFont.FreeTypeFont:
    key = (name, size)
    if key not in _fonts:
        _fonts[key] = ImageFont.truetype(str(FONT_DIR / name), size)
    return _fonts[key]


def clamp(value: float, low: float = 0.0, high: float = 1.0) -> float:
    return max(low, min(high, value))


def ease(value: float) -> float:
    value = clamp(value)
    return value * value * (3 - 2 * value)


def make_background() -> Image.Image:
    gradient = Image.new("RGB", (1, HEIGHT))
    draw = ImageDraw.Draw(gradient)
    top, bottom = (9, 11, 10), (19, 20, 24)
    for y in range(HEIGHT):
        progress = y / (HEIGHT - 1)
        color = tuple(round(top[i] + (bottom[i] - top[i]) * progress) for i in range(3))
        draw.point((0, y), fill=color)
    background = gradient.resize((WIDTH, HEIGHT), Image.Resampling.BILINEAR).convert("RGBA")
    glows = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    glow_draw = ImageDraw.Draw(glows)
    glow_draw.ellipse((90, -420, 900, 510), fill=(*CITRON, 28))
    glow_draw.ellipse((320, 720, 1260, 1710), fill=(*PURPLE, 22))
    background.alpha_composite(glows.filter(ImageFilter.GaussianBlur(155)))
    return background


def make_phone_shell() -> Image.Image:
    shell = Image.new("RGBA", PHONE_SIZE, (18, 20, 19, 255))
    draw = ImageDraw.Draw(shell)
    draw.rounded_rectangle(
        (0, 0, PHONE_SIZE[0] - 1, PHONE_SIZE[1] - 1),
        radius=52, fill=(19, 21, 20, 255), outline=(245, 242, 233, 76), width=2,
    )
    draw.rounded_rectangle(
        (8, 8, PHONE_SIZE[0] - 9, PHONE_SIZE[1] - 9),
        radius=46, outline=(0, 0, 0, 190), width=2,
    )
    return shell


def make_phone_shadow() -> Image.Image:
    shadow = Image.new("RGBA", (790, 1500), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        (34, 30, 756, 1470), radius=74, fill=(0, 0, 0, 165)
    )
    return shadow.filter(ImageFilter.GaussianBlur(32))


def make_screen_mask() -> Image.Image:
    mask = Image.new("L", SCREEN_SIZE, 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        (0, 0, SCREEN_SIZE[0] - 1, SCREEN_SIZE[1] - 1), radius=35, fill=255
    )
    return mask


def start_decoder() -> subprocess.Popen:
    return subprocess.Popen(
        [
            "ffmpeg", "-hide_banner", "-loglevel", "error", "-i", str(RECORDING),
            "-an", "-vf", f"fps={FPS},scale={SCREEN_SOURCE[0]}:{SCREEN_SOURCE[1]}:flags=lanczos",
            "-f", "rawvideo", "-pix_fmt", "rgb24", "pipe:1",
        ],
        stdout=subprocess.PIPE,
    )


def load_icon() -> Image.Image:
    image = Image.open(ICON).convert("RGBA")
    return ImageOps.contain(image, (220, 220), Image.Resampling.LANCZOS)


def crop_screen(frame: Image.Image) -> Image.Image:
    image = frame.crop((0, 68, SCREEN_SOURCE[0], 1550))
    return ImageOps.fit(
        image, SCREEN_SIZE, method=Image.Resampling.LANCZOS, centering=(0.5, 0.44)
    )


def transition_screens(previous: Image.Image, current: Image.Image, progress: float,
                       style: str) -> Image.Image:
    p = ease(progress)
    if style == "push_left":
        result = Image.new("RGB", SCREEN_SIZE, (8, 10, 9))
        result.paste(previous, (-round(p * SCREEN_SIZE[0]), 0))
        result.paste(current, (round((1 - p) * SCREEN_SIZE[0]), 0))
        return result
    if style == "push_up":
        result = Image.new("RGB", SCREEN_SIZE, (8, 10, 9))
        result.paste(previous, (0, -round(p * SCREEN_SIZE[1])))
        result.paste(current, (0, round((1 - p) * SCREEN_SIZE[1])))
        return result
    if style == "wipe":
        mask = Image.new("L", SCREEN_SIZE, 0)
        ImageDraw.Draw(mask).rectangle((0, 0, round(SCREEN_SIZE[0] * p), SCREEN_SIZE[1]), fill=255)
        return Image.composite(current, previous, mask)
    if style == "scale":
        mask = Image.new("L", SCREEN_SIZE, 0)
        radius = round(math.hypot(*SCREEN_SIZE) * p)
        center = (SCREEN_SIZE[0] // 2, SCREEN_SIZE[1] // 2)
        ImageDraw.Draw(mask).ellipse(
            (center[0] - radius, center[1] - radius,
             center[0] + radius, center[1] + radius), fill=255
        )
        return Image.composite(current, previous, mask)
    if style == "zoom":
        result = previous.convert("RGBA")
        size = (max(1, round(SCREEN_SIZE[0] * (0.74 + 0.26 * p))),
                max(1, round(SCREEN_SIZE[1] * (0.74 + 0.26 * p))))
        layer = current.resize(size, Image.Resampling.LANCZOS).convert("RGBA")
        layer.putalpha(round(255 * p))
        result.alpha_composite(layer, ((SCREEN_SIZE[0] - size[0]) // 2,
                                       (SCREEN_SIZE[1] - size[1]) // 2))
        return result.convert("RGB")
    return Image.blend(previous, current, p)


def draw_brand_header(frame: Image.Image, icon: Image.Image) -> None:
    draw = ImageDraw.Draw(frame)
    small_icon = icon.resize((46, 46), Image.Resampling.LANCZOS)
    frame.alpha_composite(small_icon, (72, 60))
    draw.text((136, 84), "EVEXIA", font=font("instrument_sans.ttf", 22),
              fill=CREAM, anchor="lm")
    draw.text((1007, 84), "STUDY  /  FLOW  /  FOCUS",
              font=font("instrument_sans.ttf", 14), fill=MUTED, anchor="rm")
    draw.line((72, 126, 1008, 126), fill=(245, 242, 233, 34), width=1)


def draw_intro(frame: Image.Image, t: float, icon: Image.Image) -> None:
    local = t / 3.2
    intro = ease((local - 0.06) / 0.58)
    draw = ImageDraw.Draw(frame)
    draw_brand_header(frame, icon)
    center_icon = icon.resize((206, 206), Image.Resampling.LANCZOS)
    alpha = center_icon.getchannel("A").point(lambda value: round(value * intro))
    center_icon.putalpha(alpha)
    y = round(515 + (1 - intro) * 48)
    frame.alpha_composite(center_icon, ((WIDTH - 206) // 2, y))
    draw = ImageDraw.Draw(frame)
    title_alpha = round(255 * ease((local - 0.22) / 0.46))
    draw.text((WIDTH // 2, 825), "Evexia", font=font("instrument_serif.ttf", 100),
              fill=(*CREAM, title_alpha), anchor="mm")
    line_alpha = round(255 * ease((local - 0.48) / 0.38))
    draw.text((WIDTH // 2, 926), "A calmer way to study.", font=font("instrument_sans.ttf", 27),
              fill=(*MUTED, line_alpha), anchor="mm")
    line_width = round(150 * ease((local - 0.66) / 0.34))
    draw.rounded_rectangle((WIDTH // 2 - line_width, 990, WIDTH // 2 + line_width, 994),
                           radius=2, fill=(*CITRON, line_alpha))


def draw_scene_title(frame: Image.Image, t: float, scene: Scene, index: int) -> float:
    local = t - scene.start
    enter = ease((local - 0.02) / 0.48)
    leave = ease((scene.end - t) / 0.38)
    alpha = clamp(enter * leave)
    direction = -1 if index % 2 == 0 else 1
    dx = round(direction * (1 - enter) * 64)
    draw = ImageDraw.Draw(frame)
    kicker_y = 174 + round((1 - enter) * 18)
    draw.line((WIDTH // 2 - 180 + dx, kicker_y, WIDTH // 2 - 150 + dx, kicker_y),
              fill=(*CITRON, round(220 * alpha)), width=2)
    draw.text((WIDTH // 2 + dx, kicker_y), scene.kicker,
              font=font("instrument_sans.ttf", 16), fill=(*CITRON, round(245 * alpha)),
              anchor="mm")
    for line_index, text in enumerate(scene.title):
        reveal = ease((local - 0.15 - line_index * 0.13) / 0.34)
        f = font("instrument_serif_italic.ttf" if line_index else "instrument_serif.ttf",
                 65 if len(text) > 22 else 72)
        y = 234 + line_index * 73 + round((1 - enter) * 25)
        draw.text((WIDTH // 2 + dx, y), text, font=f,
                  fill=(*CREAM, round(255 * alpha * reveal)), anchor="mm")
    subtitle_alpha = ease((local - 0.58) / 0.34) * alpha
    draw.text((WIDTH // 2 + dx, 365), scene.subtitle,
              font=font("instrument_sans.ttf", 21),
              fill=(*MUTED, round(240 * subtitle_alpha)), anchor="mm")
    draw.text((76, 394), scene.feature,
              font=font("instrument_sans.ttf", 14), fill=(*CREAM, round(210 * alpha)),
              anchor="lm")
    draw.text((1004, 394), f"{index + 1:02d}  /  {len(SCENES):02d}",
              font=font("instrument_sans.ttf", 13), fill=(*MUTED, round(200 * alpha)),
              anchor="rm")
    return alpha


def draw_phone(frame: Image.Image, screen: Image.Image, alpha: float, enter: float,
               scene: Scene, shell: Image.Image, shadow: Image.Image,
               screen_mask: Image.Image) -> None:
    phone = shell.copy()
    screen_layer = screen.convert("RGBA")
    screen_layer.putalpha(screen_mask)
    phone.alpha_composite(screen_layer, (20, 20))
    ImageDraw.Draw(phone).rounded_rectangle(
        (19, 19, PHONE_SIZE[0] - 20, PHONE_SIZE[1] - 20),
        radius=37, outline=(255, 255, 255, 44), width=1,
    )
    global_alpha = round(255 * alpha)
    phone.putalpha(phone.getchannel("A").point(lambda value: value * global_alpha // 255))
    p = ease(enter)
    x, y = PHONE_POSITION
    offset_x = offset_y = 0
    scale = 1.0
    if scene.transition == "rise":
        offset_y = round((1 - p) * 180)
    elif scene.transition == "push_left":
        offset_x = -round((1 - p) * 180)
    elif scene.transition == "push_up":
        offset_y = round((1 - p) * 200)
    elif scene.transition == "zoom":
        scale = 0.78 + 0.22 * p
    elif scene.transition == "scale":
        scale = 0.84 + 0.16 * p
    else:
        offset_x = round((1 - p) * 170)
    float_y = round(math.sin(enter * 1.2 + x) * 5)
    w, h = round(PHONE_SIZE[0] * scale), round(PHONE_SIZE[1] * scale)
    phone = phone.resize((w, h), Image.Resampling.LANCZOS)
    shadow = shadow.resize((round(shadow.width * scale), round(shadow.height * scale)),
                           Image.Resampling.BILINEAR)
    frame.alpha_composite(shadow, (x - 36 + offset_x, y - 25 + offset_y + float_y))
    frame.alpha_composite(phone, (x + offset_x + (PHONE_SIZE[0] - w) // 2,
                                  y + offset_y + float_y))


def draw_bars(frame: Image.Image, t: float, index: int) -> None:
    draw = ImageDraw.Draw(frame)
    start_x, baseline = 770, 396
    for bar in range(18):
        phase = t * (2.8 + (index % 3) * 0.7) + bar * (0.44 + index * 0.025)
        energy = 0.18 + 0.82 * abs(math.sin(phase) * math.cos(phase * 0.57))
        beat = 1.0
        if index % 2 == 1:
            beat = 0.5 + 0.5 * abs(math.sin(phase * 0.38))
        height = round((5 + 22 * energy) * beat)
        color = CITRON if bar < 11 else (170, 160, 211)
        draw.rounded_rectangle((start_x + bar * 10, baseline - height,
                                start_x + bar * 10 + 4, baseline + height),
                               radius=3, fill=(*color, 190))


def draw_intro_card(frame: Image.Image, t: float, icon: Image.Image,
                    beats: list[float]) -> None:
    local = t - END_CARD_START
    intro = ease(local / 0.55)
    overlay = Image.new("RGBA", (WIDTH, HEIGHT), (5, 6, 5, 230))
    frame.alpha_composite(overlay)
    pulse_index = bisect.bisect_right(beats, t) - 1
    pulse = 0.0
    if pulse_index >= 0 and t - beats[pulse_index] < 0.35:
        pulse = math.exp(-(t - beats[pulse_index]) * 8)
    draw = ImageDraw.Draw(frame)
    radius = round(190 * intro * (1 + pulse * 0.018))
    draw.ellipse((WIDTH // 2 - radius, 650 - radius, WIDTH // 2 + radius, 650 + radius),
                outline=(216, 255, 99, round(25 + pulse * 45)), width=2)
    size = round(210 * (0.72 + 0.28 * intro) * (1 + pulse * 0.02))
    mark = icon.resize((size, size), Image.Resampling.LANCZOS)
    mark.putalpha(mark.getchannel("A").point(lambda value: round(value * intro)))
    frame.alpha_composite(mark, ((WIDTH - size) // 2, round(390 + (1 - intro) * 65)))

    title_alpha = round(255 * ease((local - 0.3) / 0.5))
    draw = ImageDraw.Draw(frame)
    draw.text((WIDTH // 2, 835), "Evexia", font=font("instrument_serif.ttf", 100),
              fill=(*CREAM, title_alpha), anchor="mm")
    tagline_alpha = round(240 * ease((local - 0.62) / 0.4))
    draw.text((WIDTH // 2, 935), "Plan. Study. Find your flow.", font=font("instrument_sans.ttf", 27),
              fill=(*MUTED, tagline_alpha), anchor="mm")
    for chip_index, label in enumerate(("PLAN", "ORGANISE", "STUDY")):
        chip_intro = ease((local - 0.9 - chip_index * 0.12) / 0.34)
        chip_font = font("instrument_sans.ttf", 15)
        chip_width = round(draw.textlength(label, font=chip_font)) + 42
        center_x = WIDTH // 2 + (chip_index - 1) * 190
        chip_y = round(1050 + (1 - chip_intro) * 24)
        chip_alpha = round(175 * chip_intro)
        draw.rounded_rectangle(
            (center_x - chip_width // 2, chip_y - 21, center_x + chip_width // 2, chip_y + 21),
            radius=21, outline=(*CITRON, chip_alpha), width=1
        )
        draw.text((center_x, chip_y), label, font=chip_font,
                  fill=(*CREAM, chip_alpha), anchor="mm")
    note_alpha = round(165 * ease((local - 0.94) / 0.4))
    draw.text((WIDTH // 2, 1772), "A CALMER WAY TO PLAN, STUDY AND KEEP LIFE TOGETHER",
              font=font("instrument_sans.ttf", 14), fill=(*MUTED, note_alpha), anchor="mm")


def load_beats() -> list[float]:
    if not BEATS_FILE.is_file():
        return []
    return json.loads(BEATS_FILE.read_text())["beats"]


def render() -> None:
    for required in (RECORDING, AUDIO, ICON):
        if not required.is_file():
            raise FileNotFoundError(f"Required promo asset not found: {required}")

    decoder = start_decoder()
    if decoder.stdout is None:
        raise RuntimeError("Could not open the screen-recording decoder")
    encoder = subprocess.Popen(
        [
            "ffmpeg", "-hide_banner", "-loglevel", "error", "-y",
            "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{WIDTH}x{HEIGHT}",
            "-r", str(FPS), "-i", "pipe:0", "-i", str(AUDIO),
            "-map", "0:v:0", "-map", "1:a:0", "-t", f"{DURATION:.3f}",
            "-af", "afade=t=in:st=0:d=0.5,afade=t=out:st=32.4:d=2.6,volume=0.78",
            "-c:v", "libx264", "-preset", "medium", "-crf", "19",
            "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-ar", "44100",
            "-movflags", "+faststart", str(OUTPUT),
        ],
        stdin=subprocess.PIPE,
    )
    if encoder.stdin is None:
        raise RuntimeError("Could not open the video encoder")

    background = make_background()
    shell = make_phone_shell()
    shadow = make_phone_shadow()
    screen_mask = make_screen_mask()
    icon = load_icon()
    beats = load_beats()
    frame_size = SCREEN_SOURCE[0] * SCREEN_SOURCE[1] * 3
    decoded_index = -1
    cached_index = -1
    cached_screen: Image.Image | None = None
    previous_screen = Image.new("RGB", SCREEN_SIZE, (8, 10, 9))
    transition_from = previous_screen.copy()
    active_scene = -1
    transition_start = -1.0
    render_complete = False

    def source_frame(target_index: int) -> Image.Image:
        nonlocal decoded_index, cached_index, cached_screen
        if target_index == cached_index and cached_screen is not None:
            return cached_screen
        while decoded_index < target_index:
            raw = decoder.stdout.read(frame_size)
            if len(raw) != frame_size:
                raise RuntimeError(f"Screen recording ended early at frame {decoded_index + 1}")
            decoded_index += 1
        image = Image.frombytes("RGB", SCREEN_SOURCE, raw)
        cached_index = target_index
        cached_screen = crop_screen(image)
        return cached_screen

    try:
        for index in range(round(DURATION * FPS)):
            t = index / FPS
            frame = background.copy()
            if t < 3.2:
                draw_intro(frame, t, icon)
            elif t < END_CARD_START:
                scene_index = next(i for i, scene in enumerate(SCENES)
                                   if scene.start <= t < scene.end)
                scene = SCENES[scene_index]
                if scene_index != active_scene:
                    active_scene = scene_index
                    transition_start = t
                    transition_from = previous_screen.copy()
                source_time = min(
                    scene.source_start + t - scene.start, scene.source_end
                )
                screen = source_frame(round(source_time * FPS))
                if t - transition_start < 0.42:
                    screen = transition_screens(
                        transition_from, screen, (t - transition_start) / 0.42,
                        scene.transition
                    )
                title_alpha = draw_scene_title(frame, t, scene, scene_index)
                draw_bars(frame, t, scene_index)
                draw_phone(frame, screen, title_alpha,
                           (t - transition_start) / 0.55 if t - transition_start < 0.55 else 1.0,
                           scene, shell, shadow, screen_mask)
                previous_screen = screen
                progress_draw = ImageDraw.Draw(frame)
                gap = 8
                bar_width = (936 - (len(SCENES) - 1) * gap) // len(SCENES)
                for bar_index, progress_scene in enumerate(SCENES):
                    left = 72 + bar_index * (bar_width + gap)
                    right = left + bar_width
                    progress_draw.rounded_rectangle(
                        (left, 1874, right, 1878), radius=2,
                        fill=(245, 242, 233, 42)
                    )
                    if bar_index < scene_index:
                        fill_right = right
                    elif bar_index == scene_index:
                        amount = clamp((t - progress_scene.start) /
                                       (progress_scene.end - progress_scene.start))
                        fill_right = left + round(bar_width * amount)
                    else:
                        fill_right = left
                    if fill_right > left:
                        progress_draw.rounded_rectangle(
                            (left, 1874, fill_right, 1878), radius=2,
                            fill=(*CITRON, 205)
                        )
            else:
                draw_intro_card(frame, t, icon, beats)

            encoder.stdin.write(frame.convert("RGB").tobytes())
            if index % (FPS * 5) == 0:
                print(f"Rendering {index}/{round(DURATION * FPS)} frames ({t:04.1f}s)",
                      flush=True)
        render_complete = True
    finally:
        if render_complete:
            while decoder.stdout.read(frame_size):
                pass
        elif decoder.poll() is None:
            decoder.terminate()
        decoder.stdout.close()
        encoder.stdin.close()

    encode_status = encoder.wait()
    decode_status = decoder.wait()
    if encode_status:
        raise RuntimeError(f"ffmpeg encoding failed with exit code {encode_status}")
    if decode_status:
        raise RuntimeError(f"ffmpeg screen decoding failed with exit code {decode_status}")
    print(f"Video: {OUTPUT}")


if __name__ == "__main__":
    render()
