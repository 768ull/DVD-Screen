#include <SDL.h>
#include <cstdlib>
#include <cstdio>
#include <cmath>
#include <string>
#include <algorithm>
#include "motion.hpp"

#include <stdarg.h>
#include <string.h>

namespace {
const int SCREEN_W = 1280;
const int SCREEN_H = 720;
const int BAR_H = 78;
const int PLAY_H = SCREEN_H - BAR_H;
const int SKIN_COUNT = 3;
const float LOGO_W = 264.0f;
const double FIXED_STEP = 1.0 / 120.0;
const double MAX_FRAME_DELTA = 1.0 / 30.0;
const char* const APP_ASSET_DIR = "/dev_hdd0/game/DVDS00001/USRDIR/assets/";
const char* const APP_LOG_PATH = "/dev_hdd0/game/DVDS00001/USRDIR/dvd-screen.log";

struct Rgb { Uint8 r, g, b; };
const Rgb COLORS[dvd::COLOR_COUNT] = {
    {245,245,245}, {31,171,255}, {72,222,119}, {235,82,186},
    {255,210,55}, {119,111,255}, {255,132,54}
};

SDL_Texture* g_videoLogo = NULL;
SDL_Texture* g_classicLogo = NULL;
SDL_Joystick* g_joystick = NULL;
FILE* g_logFile = NULL;

void logMessage(const char* format, ...) {
    va_list args;
    va_start(args, format);

    va_list stdoutArgs;
    va_copy(stdoutArgs, args);
    std::vfprintf(stdout, format, stdoutArgs);
    std::fprintf(stdout, "\n");
    std::fflush(stdout);
    va_end(stdoutArgs);

    if (g_logFile != NULL) {
        std::vfprintf(g_logFile, format, args);
        std::fprintf(g_logFile, "\n");
        std::fflush(g_logFile);
    }
    va_end(args);
}

void closeLog() {
    if (g_logFile != NULL) {
        std::fclose(g_logFile);
        g_logFile = NULL;
    }
}

const Uint8* glyph(char input) {
    const char c = (input >= 'a' && input <= 'z')
        ? static_cast<char>(input - 'a' + 'A') : input;
    static const Uint8 blank[7] = {0,0,0,0,0,0,0};
    switch (c) {
        case 'A': { static const Uint8 v[7]={14,17,17,31,17,17,17}; return v; }
        case 'B': { static const Uint8 v[7]={30,17,17,30,17,17,30}; return v; }
        case 'C': { static const Uint8 v[7]={14,17,16,16,16,17,14}; return v; }
        case 'D': { static const Uint8 v[7]={30,17,17,17,17,17,30}; return v; }
        case 'E': { static const Uint8 v[7]={31,16,16,30,16,16,31}; return v; }
        case 'F': { static const Uint8 v[7]={31,16,16,30,16,16,16}; return v; }
        case 'G': { static const Uint8 v[7]={14,17,16,23,17,17,15}; return v; }
        case 'H': { static const Uint8 v[7]={17,17,17,31,17,17,17}; return v; }
        case 'I': { static const Uint8 v[7]={14,4,4,4,4,4,14}; return v; }
        case 'J': { static const Uint8 v[7]={7,2,2,2,18,18,12}; return v; }
        case 'K': { static const Uint8 v[7]={17,18,20,24,20,18,17}; return v; }
        case 'L': { static const Uint8 v[7]={16,16,16,16,16,16,31}; return v; }
        case 'M': { static const Uint8 v[7]={17,27,21,21,17,17,17}; return v; }
        case 'N': { static const Uint8 v[7]={17,25,21,19,17,17,17}; return v; }
        case 'O': { static const Uint8 v[7]={14,17,17,17,17,17,14}; return v; }
        case 'P': { static const Uint8 v[7]={30,17,17,30,16,16,16}; return v; }
        case 'Q': { static const Uint8 v[7]={14,17,17,17,21,18,13}; return v; }
        case 'R': { static const Uint8 v[7]={30,17,17,30,20,18,17}; return v; }
        case 'S': { static const Uint8 v[7]={15,16,16,14,1,1,30}; return v; }
        case 'T': { static const Uint8 v[7]={31,4,4,4,4,4,4}; return v; }
        case 'U': { static const Uint8 v[7]={17,17,17,17,17,17,14}; return v; }
        case 'V': { static const Uint8 v[7]={17,17,17,17,17,10,4}; return v; }
        case 'W': { static const Uint8 v[7]={17,17,17,21,21,21,10}; return v; }
        case 'X': { static const Uint8 v[7]={17,17,10,4,10,17,17}; return v; }
        case 'Y': { static const Uint8 v[7]={17,17,10,4,4,4,4}; return v; }
        case 'Z': { static const Uint8 v[7]={31,1,2,4,8,16,31}; return v; }
        case '0': { static const Uint8 v[7]={14,17,19,21,25,17,14}; return v; }
        case '1': { static const Uint8 v[7]={4,12,4,4,4,4,14}; return v; }
        case '2': { static const Uint8 v[7]={14,17,1,2,4,8,31}; return v; }
        case '3': { static const Uint8 v[7]={30,1,1,14,1,1,30}; return v; }
        case '-': { static const Uint8 v[7]={0,0,0,31,0,0,0}; return v; }
        case ':': { static const Uint8 v[7]={0,4,4,0,4,4,0}; return v; }
        case '.': { static const Uint8 v[7]={0,0,0,0,0,12,12}; return v; }
        case ' ': return blank;
        default: return blank;
    }
}

void setColor(SDL_Renderer* renderer, Rgb color) {
    SDL_SetRenderDrawColor(renderer, color.r, color.g, color.b, 255);
}

void fillRect(SDL_Renderer* renderer, int x, int y, int w, int h, Rgb color) {
    SDL_Rect rect = {x, y, w, h};
    setColor(renderer, color);
    SDL_RenderFillRect(renderer, &rect);
}

int drawText(SDL_Renderer* renderer, const std::string& text,
             int x, int y, int scale, Rgb color) {
    setColor(renderer, color);
    int cursor = x;
    for (std::string::const_iterator it = text.begin(); it != text.end(); ++it) {
        const Uint8* rows = glyph(*it);
        for (int row = 0; row < 7; ++row) {
            for (int col = 0; col < 5; ++col) {
                if ((rows[row] & (1u << (4 - col))) != 0) {
                    SDL_Rect pixel = {cursor + col * scale, y + row * scale, scale, scale};
                    SDL_RenderFillRect(renderer, &pixel);
                }
            }
        }
        cursor += 6 * scale;
    }
    return cursor - x;
}

void drawCentered(SDL_Renderer* renderer, const std::string& text,
                  int centerX, int y, int scale, Rgb color) {
    const int width = static_cast<int>(text.size()) * 6 * scale - scale;
    drawText(renderer, text, centerX - width / 2, y, scale, color);
}

SDL_Texture* loadLogo(SDL_Renderer* renderer, const char* filename) {
    const char* prefixes[] = {
        APP_ASSET_DIR,          // Installed PKG path on a real PS3.
        "USRDIR/assets/",      // aPS3e folder-format title, current directory = title root.
        "assets/"              // aPS3e folder-format title, current directory = USRDIR.
    };
    char path[256];
    SDL_Surface* surface = NULL;
    for (unsigned int i = 0; i < sizeof(prefixes) / sizeof(prefixes[0]); ++i) {
        ::snprintf(path, sizeof(path), "%s%s", prefixes[i], filename);
        surface = SDL_LoadBMP(path);
        if (surface != NULL) break;
    }
    if (surface == NULL) {
        logMessage("asset: failed to load %s from PKG/folder paths (%s)",
                   filename, SDL_GetError());
        return NULL;
    }
    const Uint32 black = SDL_MapRGB(surface->format, 0, 0, 0);
    SDL_SetColorKey(surface, SDL_TRUE, black);
    SDL_Texture* texture = SDL_CreateTextureFromSurface(renderer, surface);
    SDL_FreeSurface(surface);
    if (texture != NULL) {
        SDL_SetTextureBlendMode(texture, SDL_BLENDMODE_BLEND);
        logMessage("asset: loaded %s", path);
    } else {
        logMessage("asset: failed to create texture for %s (%s)", path, SDL_GetError());
    }
    return texture;
}

void changeSkin(int& skin, int selected) {
    skin = std::max(0, std::min(SKIN_COUNT - 1, selected));
}

void drawLogo(SDL_Renderer* renderer, const dvd::Motion& motion, int skin,
              int x, int y, int width) {
    const Rgb tint = COLORS[motion.color];
    SDL_Texture* texture = (skin == 0) ? g_videoLogo : g_classicLogo;
    if (texture != NULL) {
        SDL_SetTextureColorMod(texture, tint.r, tint.g, tint.b);
        int height = (skin == 0)
            ? static_cast<int>(width * 307.0f / 512.0f)
            : static_cast<int>(width * 225.0f / 512.0f);
        SDL_Rect destination = {x, y, width, height};
        SDL_RenderCopy(renderer, texture, NULL, &destination);
        if (skin == 2) {
            drawCentered(renderer, "VIDEO", x + width / 2, y + height + 8, 3, tint);
        }
    } else {
        drawCentered(renderer, "DVD", x + width / 2, y + 22, 13, tint);
        if (skin != 1) drawCentered(renderer, "VIDEO", x + width / 2, y + 124, 3, tint);
    }
}

void drawVariablesButton(SDL_Renderer* renderer) {
    SDL_Rect button = {SCREEN_W / 2 - 116, PLAY_H + 17, 232, 43};
    fillRect(renderer, 0, PLAY_H, SCREEN_W, BAR_H, {7, 10, 15});
    setColor(renderer, {32, 61, 87});
    SDL_RenderDrawLine(renderer, 0, PLAY_H, SCREEN_W, PLAY_H);
    fillRect(renderer, button.x, button.y, button.w, button.h, {16, 25, 37});
    setColor(renderer, {22, 139, 255});
    SDL_RenderDrawRect(renderer, &button);
    drawCentered(renderer, "VARIAVEIS", SCREEN_W / 2, button.y + 14, 2, {74, 170, 255});
}

void drawVariablesPanel(SDL_Renderer* renderer, int selected, int activeSkin) {
    SDL_SetRenderDrawBlendMode(renderer, SDL_BLENDMODE_BLEND);
    SDL_SetRenderDrawColor(renderer, 0, 0, 0, 205);
    SDL_Rect overlay = {0, 0, SCREEN_W, SCREEN_H};
    SDL_RenderFillRect(renderer, &overlay);

    SDL_Rect panel = {SCREEN_W / 2 - 280, 150, 560, 418};
    fillRect(renderer, panel.x, panel.y, panel.w, panel.h, {15, 21, 30});
    setColor(renderer, {38, 69, 100});
    SDL_RenderDrawRect(renderer, &panel);

    drawText(renderer, "VARIAVEIS", panel.x + 26, panel.y + 25, 3, {245, 248, 255});
    drawText(renderer, "ESCOLHA A APARENCIA DO LOGOTIPO", panel.x + 26,
             panel.y + 62, 1, {166, 178, 194});

    const char* labels[SKIN_COUNT] = {
        "DVD VIDEO", "DVD CLASSICO", "DVD VIDEO ALT"
    };
    const char* details[SKIN_COUNT] = {
        "LOGOTIPO COMPLETO", "SEM A PALAVRA VIDEO", "VIDEO ABAIXO DO DISCO"
    };
    for (int i = 0; i < SKIN_COUNT; ++i) {
        SDL_Rect row = {panel.x + 20, panel.y + 105 + i * 77, panel.w - 40, 64};
        const bool isSelected = (i == selected);
        const bool isActive = (i == activeSkin);
        fillRect(renderer, row.x, row.y, row.w, row.h,
                 isSelected ? Rgb{20, 43, 67} : Rgb{23, 31, 43});
        setColor(renderer, isSelected ? Rgb{22, 139, 255} : Rgb{49, 61, 77});
        SDL_RenderDrawRect(renderer, &row);
        drawText(renderer, labels[i], row.x + 16, row.y + 12, 2,
                 isSelected ? Rgb{255,255,255} : Rgb{224,229,237});
        drawText(renderer, details[i], row.x + 16, row.y + 37, 1,
                 {156, 169, 185});
        if (isActive) {
            fillRect(renderer, row.x + row.w - 20, row.y + 25, 7, 7,
                     {22, 139, 255});
        }
    }

    drawText(renderer, "X  APLICAR       O  FECHAR", panel.x + 26,
             panel.y + panel.h - 31, 2, {74, 170, 255});
}

void moveSelection(int& selected, int direction) {
    selected = (selected + direction + SKIN_COUNT) % SKIN_COUNT;
}

void confirmAction(bool& menuOpen, int& skin, int selected) {
    if (menuOpen) {
        changeSkin(skin, selected);
        menuOpen = false;
    } else {
        menuOpen = true;
    }
}
} // namespace

int main(int argc, char** argv) {
    (void)argc;
    (void)argv;

    // aPS3e folder titles do not necessarily run from the installed PKG
    // directory. Try several writable PS3 VFS locations before giving up.
    const char* const logPaths[] = {
        APP_LOG_PATH,
        "/dev_hdd0/game/DVDS00001/dvd-screen.log",
        "/dev_hdd0/tmp/dvd-screen.log",
        "/tmp/dvd-screen.log",
        "dvd-screen.log"
    };
    const char* openedLogPath = NULL;
    for (unsigned int i = 0; i < sizeof(logPaths) / sizeof(logPaths[0]); ++i) {
        g_logFile = std::fopen(logPaths[i], "w");
        if (g_logFile != NULL) {
            openedLogPath = logPaths[i];
            break;
        }
    }
    logMessage("DVD Screen PS3 boot");
    logMessage("diagnostic log: %s", openedLogPath != NULL ? openedLogPath : "file logging unavailable");
    logMessage("stage: SDL video initialization");

    // The PS3 SDL backend already registers SYSUTIL_EVENT_SLOT0 internally.
    // Do not install a second callback here; it would replace SDL's exit/menu handler.
    if (SDL_Init(SDL_INIT_VIDEO) != 0) {
        logMessage("fatal: SDL video initialization failed: %s", SDL_GetError());
        SDL_Quit();
        closeLog();
        return 1;
    }
    logMessage("stage: SDL video initialized");

    bool joystickReady = false;
    if (SDL_InitSubSystem(SDL_INIT_JOYSTICK) == 0) {
        joystickReady = true;
        SDL_JoystickEventState(SDL_ENABLE);
        logMessage("input: joystick subsystem initialized");
    } else {
        logMessage("input: joystick unavailable, continuing without controller: %s",
                   SDL_GetError());
    }

    SDL_SetHint(SDL_HINT_RENDER_SCALE_QUALITY, "linear");
    logMessage("stage: creating fullscreen window");
    SDL_Window* window = SDL_CreateWindow(
        "DVD Screen", SDL_WINDOWPOS_CENTERED, SDL_WINDOWPOS_CENTERED,
        SCREEN_W, SCREEN_H, SDL_WINDOW_FULLSCREEN
    );
    if (window == NULL) {
        logMessage("fatal: SDL_CreateWindow failed: %s", SDL_GetError());
        SDL_Quit();
        closeLog();
        return 1;
    }
    logMessage("stage: fullscreen window created");

    SDL_Renderer* renderer = SDL_CreateRenderer(
        window, -1, SDL_RENDERER_ACCELERATED | SDL_RENDERER_PRESENTVSYNC
    );
    if (renderer == NULL) {
        logMessage("renderer: accelerated renderer unavailable: %s", SDL_GetError());
        renderer = SDL_CreateRenderer(window, -1, SDL_RENDERER_SOFTWARE);
    }
    if (renderer == NULL) {
        logMessage("fatal: no SDL renderer available: %s", SDL_GetError());
        SDL_DestroyWindow(window);
        SDL_Quit();
        closeLog();
        return 1;
    }
    logMessage("stage: renderer created");

    if (SDL_RenderSetLogicalSize(renderer, SCREEN_W, SCREEN_H) != 0) {
        logMessage("renderer: logical size setup failed: %s", SDL_GetError());
    }
    SDL_SetRenderDrawBlendMode(renderer, SDL_BLENDMODE_BLEND);

    g_videoLogo = loadLogo(renderer, "dvd_video.bmp");
    g_classicLogo = loadLogo(renderer, "dvd_classic.bmp");
    if (g_videoLogo == NULL || g_classicLogo == NULL) {
        logMessage("asset: one or more logos missing; text fallback will be used");
    }

    if (joystickReady && SDL_NumJoysticks() > 0) {
        g_joystick = SDL_JoystickOpen(0);
        if (g_joystick != NULL) {
            logMessage("input: PS3 pad opened");
        } else {
            logMessage("input: pad open failed, continuing: %s", SDL_GetError());
        }
    }

    std::srand(static_cast<unsigned int>(SDL_GetTicks()));
    int skin = 0;
    int selected = 0;
    bool menuOpen = false;
    bool running = true;
    const int logoHeight = static_cast<int>(LOGO_W * 307.0f / 512.0f);
    dvd::Motion motion;
    motion.x = static_cast<float>(std::rand() % (SCREEN_W - static_cast<int>(LOGO_W)));
    motion.y = static_cast<float>(std::rand() % (PLAY_H - logoHeight));
    motion.vx = dvd::CLASSIC_SPEED;
    motion.vy = dvd::CLASSIC_SPEED;
    motion.color = std::rand() % dvd::COLOR_COUNT;

    Uint64 previous = SDL_GetPerformanceCounter();
    const Uint64 frequency = SDL_GetPerformanceFrequency();
    double accumulator = 0.0;
    Uint32 nextAxisRepeat = 0;

    logMessage("stage: entering main animation loop");
    while (running) {
        SDL_Event event;
        while (SDL_PollEvent(&event)) {
            if (event.type == SDL_QUIT) {
                running = false;
            } else if (event.type == SDL_KEYDOWN) {
                switch (event.key.keysym.sym) {
                    case SDLK_RETURN:
                    case SDLK_SPACE:
                        confirmAction(menuOpen, skin, selected);
                        break;
                    case SDLK_ESCAPE:
                    case SDLK_BACKSPACE:
                        menuOpen = false;
                        break;
                    case SDLK_UP:
                        if (menuOpen) moveSelection(selected, -1);
                        break;
                    case SDLK_DOWN:
                        if (menuOpen) moveSelection(selected, 1);
                        break;
                    default:
                        break;
                }
            } else if (event.type == SDL_JOYBUTTONDOWN) {
                // SDL_PSL1GHT maps Cross=9, Circle=10, Start=4, D-pad Up=3, Down=1.
                switch (event.jbutton.button) {
                    case 9:
                        confirmAction(menuOpen, skin, selected);
                        break;
                    case 10:
                        menuOpen = false;
                        break;
                    case 4:
                        menuOpen = !menuOpen;
                        break;
                    case 3:
                        if (menuOpen) moveSelection(selected, -1);
                        break;
                    case 1:
                        if (menuOpen) moveSelection(selected, 1);
                        break;
                    default:
                        break;
                }
            }
        }

        if (g_joystick != NULL && menuOpen && SDL_GetTicks() >= nextAxisRepeat) {
            const Sint16 axis = SDL_JoystickGetAxis(g_joystick, 1);
            if (axis < -16000) {
                moveSelection(selected, -1);
                nextAxisRepeat = SDL_GetTicks() + 220;
            } else if (axis > 16000) {
                moveSelection(selected, 1);
                nextAxisRepeat = SDL_GetTicks() + 220;
            }
        }

        const Uint64 now = SDL_GetPerformanceCounter();
        double frameDelta = (frequency == 0) ? 0.0
            : static_cast<double>(now - previous) / static_cast<double>(frequency);
        previous = now;
        if (frameDelta < 0.0 || frameDelta > 0.1) accumulator = 0.0;
        else accumulator += std::min(frameDelta, MAX_FRAME_DELTA);

        const float renderedLogoHeight = (skin == 0)
            ? static_cast<float>(LOGO_W * 307.0f / 512.0f)
            : static_cast<float>(LOGO_W * 225.0f / 512.0f)
                + ((skin == 2) ? 32.0f : 0.0f);
        const float maxX = std::max(0.0f, SCREEN_W - LOGO_W);
        const float maxY = std::max(0.0f, PLAY_H - renderedLogoHeight);
        while (accumulator >= FIXED_STEP) {
            dvd::advance(motion, static_cast<float>(FIXED_STEP), maxX, maxY);
            accumulator -= FIXED_STEP;
        }

        SDL_SetRenderDrawColor(renderer, 0, 0, 0, 255);
        SDL_RenderClear(renderer);
        drawLogo(renderer, motion, skin,
                 static_cast<int>(motion.x), static_cast<int>(motion.y),
                 static_cast<int>(LOGO_W));
        drawVariablesButton(renderer);
        if (menuOpen) drawVariablesPanel(renderer, selected, skin);
        SDL_RenderPresent(renderer);
        SDL_Delay(1);
    }

    logMessage("stage: shutting down normally");
    if (g_joystick != NULL) SDL_JoystickClose(g_joystick);
    if (g_videoLogo != NULL) SDL_DestroyTexture(g_videoLogo);
    if (g_classicLogo != NULL) SDL_DestroyTexture(g_classicLogo);
    SDL_DestroyRenderer(renderer);
    SDL_DestroyWindow(window);
    SDL_Quit();
    logMessage("DVD Screen PS3 shutdown complete");
    closeLog();
    return 0;
}
