package com.dvd.screen;

/** Identifiers and labels for the selectable DVD animation modules. */
public final class DvdModuleRegistry {
    public static final int STANDARD = 0;
    public static final int MISTER_DVD = 1;
    public static final int DVD_ENGINE = 2;
    public static final int LINUX = 3;
    public static final int COUNT = 4;

    private DvdModuleRegistry() { }

    public static int normalize(int moduleId) {
        return Math.max(STANDARD, Math.min(COUNT - 1, moduleId));
    }

    public static String name(int moduleId) {
        switch (normalize(moduleId)) {
            case MISTER_DVD: return "MiSTer DVD";
            case DVD_ENGINE: return "DVD Engine";
            case LINUX: return "Linux Controller";
            case STANDARD:
            default: return "Padrão";
        }
    }

    public static String description(int moduleId) {
        switch (normalize(moduleId)) {
            case MISTER_DVD:
                return "Logo monocromática, oito cores e clarão nos cantos";
            case DVD_ENGINE:
                return "Motor Android com física e interação";
            case LINUX:
                return "Ciclo fixo, eventos de colisão e reflexão de bordas";
            case STANDARD:
            default:
                return "Animação original do DVD Screen";
        }
    }
}
