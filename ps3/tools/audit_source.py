#!/usr/bin/env python3
from pathlib import Path

root = Path(__file__).resolve().parents[1]
makefile = (root / "Makefile").read_text(encoding="utf-8")
source = (root / "src" / "main.cpp").read_text(encoding="utf-8")
motion = (root / "src" / "motion.hpp").read_text(encoding="utf-8")

checks = {
    "PS3 title ID has 9 characters": "APPID := DVDS00001" in makefile,
    "PS3 content ID matches title ID": "UP0001-$(APPID)_00-0000000000000000" in makefile,
    "native SDL2 frontend": "#include <SDL.h>" in source,
    "SDL owns the PS3 sysutil callback": "SDL_Init(SDL_INIT_VIDEO)" in source and "sysUtilRegisterCallback" not in source,
    "fixed-step movement": "FIXED_STEP" in source and "inline bool advance" in motion,
    "three skins": "SKIN_COUNT = 3" in source,
    "raw PS3 joystick input": "SDL_JOYBUTTONDOWN" in source and "SDL_JoystickGetAxis" in source,
    "optional joystick initialization": "SDL_InitSubSystem(SDL_INIT_JOYSTICK)" in source,
    "runtime logo assets": "dvd_video.bmp" in source and "dvd_classic.bmp" in source,
    "startup diagnostics": "dvd-screen.log" in source and "stage: entering main animation loop" in source,
    "folder-mode asset paths": '"USRDIR/assets/"' in source and '"assets/"' in source,
    "no Android WebView dependency": "android.webkit" not in source,
}
failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " - " + name)
if failed:
    raise SystemExit(1)
