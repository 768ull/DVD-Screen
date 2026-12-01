package com.dvd.screen;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;

import me.zhanghai.android.libarchive.Archive;
import me.zhanghai.android.libarchive.ArchiveEntry;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

public final class MainActivity extends Activity {
    private static final long STARTUP_FREEZE_MS = 1600L;
    private static final int REQUIRED_STABLE_FRAMES = 8;
    private static final String PREFS_NAME = "dvd_screen_settings";
    private static final String PREF_LOGO_SKIN = "logo_skin";
    private static final String PREF_BOUNCE_SCORE = "bounce_score";
    private static final String PREF_BOUNCE_SOUND_ENABLED = "bounce_sound_enabled";
    private static final String PREF_INTERACTIVE_SCORE = "interactive_score";
    private static final String PREF_INTERACTIVE_MODE_ENABLED = "interactive_mode_enabled";
    private static final String PREF_TOUCH_COLOR_ENABLED = "touch_color_enabled";
    private static final String PREF_AUTO_COLORS_ENABLED = "auto_colors_enabled";
    private static final String PREF_FLOATING_MODE_ENABLED = "floating_mode_enabled";
    private static final String PREF_GRAVITY_THROW_ENABLED = "gravity_throw_enabled";
    private static final String PREF_ACTIVE_MODULE = "active_dvd_module";

    private static final int REQUEST_FFMPEG_INPUT = 41;
    private static final int REQUEST_FFMPEG_OUTPUT = 42;
    private static final int REQUEST_ARCHIVE_INPUT = 43;
    private static final int REQUEST_ARCHIVE_FOLDER = 44;
    private static final long MAX_MEDIA_INPUT_BYTES = 1024L * 1024L * 1024L;
    private static final long MAX_ARCHIVE_FILE_BYTES = 512L * 1024L * 1024L;
    private static final long MAX_ARCHIVE_TOTAL_BYTES = 1024L * 1024L * 1024L;
    private static final int MAX_ARCHIVE_ENTRIES = 10000;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private DvdBounceView dvdView;
    private BrickBreakerView brickBreakerView;
    private FrameLayout contentRoot;
    private SharedPreferences preferences;
    private boolean brickBreakerVisible;
    private boolean activityResumed;
    private boolean windowFocused;
    private boolean unlockCheckScheduled;
    private Runnable unlockCheck;
    private Uri pendingArchiveUri;
    private File pendingFfmpegInput;
    private File pendingFfmpegOutput;
    private final java.util.concurrent.ExecutorService toolExecutor =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        window.setStatusBarColor(Color.BLACK);
        window.setNavigationBarColor(Color.BLACK);
        window.getDecorView().setBackgroundColor(Color.BLACK);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(attributes);
        }

        // All app content, including the Variáveis button and its skin selector,
        // is drawn by this app-owned custom View. No Android system Button or Dialog.
        dvdView = new DvdBounceView(this);
        brickBreakerView = new BrickBreakerView(this);
        brickBreakerView.setSoundEnabled(
                preferences.getBoolean(PREF_BOUNCE_SOUND_ENABLED, true));
        brickBreakerView.setOnExitListener(this::hideBrickBreaker);
        dvdView.setOnBrickBreakerRequestedListener(this::showBrickBreaker);
        dvdView.setOnClassicArcadeRequestedListener(this::showClassicArcade);
        dvdView.setOnAiRequestedListener(() ->
                startActivity(new Intent(this, LocalAiActivity.class)));
        dvdView.setOnToolRequestedListener(this::onToolRequested);
        dvdView.setSkin(preferences.getInt(
                PREF_LOGO_SKIN, DvdBounceView.SKIN_DVD_VIDEO));
        dvdView.setSelectedModule(
                preferences.getInt(PREF_ACTIVE_MODULE, DvdBounceView.MODULE_STANDARD));
        dvdView.setOnModuleSelectedListener(moduleId ->
                preferences.edit().putInt(PREF_ACTIVE_MODULE, moduleId).apply());
        dvdView.setOnSkinSelectedListener(skin ->
                preferences.edit().putInt(PREF_LOGO_SKIN, skin).apply());
        dvdView.setScore(preferences.getInt(PREF_BOUNCE_SCORE, 0));
        dvdView.setOnScoreChangedListener(score ->
                preferences.edit().putInt(PREF_BOUNCE_SCORE, score).apply());
        dvdView.setSoundEnabled(preferences.getBoolean(PREF_BOUNCE_SOUND_ENABLED, true));
        dvdView.setOnSoundEnabledChangedListener(enabled -> {
            preferences.edit().putBoolean(PREF_BOUNCE_SOUND_ENABLED, enabled).apply();
            brickBreakerView.setSoundEnabled(enabled);
        });
        dvdView.setInteractiveScore(preferences.getInt(PREF_INTERACTIVE_SCORE, 0));
        dvdView.setOnInteractiveScoreChangedListener(score ->
                preferences.edit().putInt(PREF_INTERACTIVE_SCORE, score).apply());
        dvdView.setInteractiveModeEnabled(
                preferences.getBoolean(PREF_INTERACTIVE_MODE_ENABLED, false));
        dvdView.setGravityThrowEnabled(
                preferences.getBoolean(PREF_GRAVITY_THROW_ENABLED, false));
        dvdView.setFloatingModeEnabled(
                preferences.getBoolean(PREF_FLOATING_MODE_ENABLED, false));
        dvdView.setTouchColorEnabled(
                preferences.getBoolean(PREF_TOUCH_COLOR_ENABLED, false));
        dvdView.setAutoColorsEnabled(
                preferences.getBoolean(PREF_AUTO_COLORS_ENABLED, true));
        dvdView.setOnInteractiveOptionChangedListener((option, enabled) -> {
            if (option == DvdBounceView.INTERACTIVE_OPTION_MODE) {
                preferences.edit().putBoolean(PREF_INTERACTIVE_MODE_ENABLED, enabled).apply();
            } else if (option == DvdBounceView.INTERACTIVE_OPTION_TOUCH_COLOR) {
                preferences.edit().putBoolean(PREF_TOUCH_COLOR_ENABLED, enabled).apply();
            } else if (option == DvdBounceView.INTERACTIVE_OPTION_AUTO_COLORS) {
                preferences.edit().putBoolean(PREF_AUTO_COLORS_ENABLED, enabled).apply();
            } else if (option == DvdBounceView.INTERACTIVE_OPTION_FLOATING) {
                preferences.edit().putBoolean(PREF_FLOATING_MODE_ENABLED, enabled).apply();
            } else if (option == DvdBounceView.INTERACTIVE_OPTION_GRAVITY_THROW) {
                preferences.edit().putBoolean(PREF_GRAVITY_THROW_ENABLED, enabled).apply();
            }
        });
        dvdView.lockAnimation();

        contentRoot = new FrameLayout(this);
        contentRoot.setBackgroundColor(Color.BLACK);
        contentRoot.addView(dvdView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        brickBreakerView.setVisibility(View.GONE);
        contentRoot.addView(brickBreakerView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(contentRoot);
        applyImmersiveMode();
    }

    private void onToolRequested(int toolId) {
        if (toolId == DvdBounceView.TOOL_FFMPEG) {
            dvdView.setToolStatus("Escolha um arquivo de áudio ou vídeo para converter.");
            Intent open = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*")
                    .putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"video/*", "audio/*"})
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(open, REQUEST_FFMPEG_INPUT);
        } else if (toolId == DvdBounceView.TOOL_LIBARCHIVE) {
            dvdView.setToolStatus("Escolha um arquivo compactado para extrair.");
            Intent open = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(open, REQUEST_ARCHIVE_INPUT);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            if (requestCode == REQUEST_FFMPEG_OUTPUT) {
                cleanupPendingMedia();
                dvdView.setToolStatus("Salvamento cancelado.");
            } else if (requestCode == REQUEST_ARCHIVE_FOLDER) {
                pendingArchiveUri = null;
                dvdView.setToolStatus("Extração cancelada.");
            }
            return;
        }

        Uri uri = data.getData();
        if (uri == null) return;

        if (requestCode == REQUEST_FFMPEG_INPUT) {
            convertSelectedMedia(uri);
        } else if (requestCode == REQUEST_FFMPEG_OUTPUT) {
            saveConvertedMedia(uri);
        } else if (requestCode == REQUEST_ARCHIVE_INPUT) {
            pendingArchiveUri = uri;
            dvdView.setToolStatus("Agora escolha a pasta onde os arquivos serão extraídos.");
            Intent folder = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(folder, REQUEST_ARCHIVE_FOLDER);
        } else if (requestCode == REQUEST_ARCHIVE_FOLDER && pendingArchiveUri != null) {
            int flags = data.getFlags()
                    & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            try {
                getContentResolver().takePersistableUriPermission(uri, flags);
            } catch (SecurityException ignored) {
                // Some document providers grant access only for this activity session.
            }
            extractSelectedArchive(pendingArchiveUri, uri);
            pendingArchiveUri = null;
        }
    }

    private void convertSelectedMedia(Uri sourceUri) {
        dvdView.setToolStatus("Copiando a mídia para o conversor...");
        toolExecutor.execute(() -> {
            File input = null;
            File output = null;
            try {
                input = copyUriToCache(sourceUri, "dvd-input");
                output = File.createTempFile("dvd-convertido-", ".mp4", getCacheDir());
                pendingFfmpegInput = input;
                pendingFfmpegOutput = output;

                final File conversionInput = input;
                final File conversionOutput = output;
                String command = "-hide_banner -y -i " + shellQuote(conversionInput.getAbsolutePath())
                        + " -map 0:v? -map 0:a? -c:v mpeg4 -q:v 5"
                        + " -c:a aac -b:a 128k -movflags +faststart "
                        + shellQuote(conversionOutput.getAbsolutePath());
                mainHandler.post(() -> dvdView.setToolStatus("FFmpeg está convertendo o arquivo..."));
                FFmpegKit.executeAsync(command, session -> {
                    if (ReturnCode.isSuccess(session.getReturnCode())
                            && conversionOutput.isFile() && conversionOutput.length() > 0L) {
                        mainHandler.post(() -> {
                            dvdView.setToolStatus("Conversão concluída. Escolha onde salvar o MP4.");
                            Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                    .addCategory(Intent.CATEGORY_OPENABLE)
                                    .setType("video/mp4")
                                    .putExtra(Intent.EXTRA_TITLE, "DVD-Screen-convertido.mp4");
                            startActivityForResult(save, REQUEST_FFMPEG_OUTPUT);
                        });
                    } else {
                        cleanupPendingMedia();
                        mainHandler.post(() -> {
                            dvdView.setToolStatus("FFmpeg não conseguiu converter este arquivo.");
                            Toast.makeText(this, "Falha na conversão de mídia.", Toast.LENGTH_LONG).show();
                        });
                    }
                });
            } catch (Exception error) {
                if (input != null) input.delete();
                if (output != null) output.delete();
                mainHandler.post(() -> dvdView.setToolStatus(
                        "Erro no FFmpeg: " + shortError(error)));
            }
        });
    }

    private void saveConvertedMedia(Uri destinationUri) {
        File output = pendingFfmpegOutput;
        if (output == null || !output.isFile()) {
            dvdView.setToolStatus("O arquivo convertido não está disponível.");
            cleanupPendingMedia();
            return;
        }
        dvdView.setToolStatus("Salvando o vídeo convertido...");
        toolExecutor.execute(() -> {
            try (InputStream input = new FileInputStream(output);
                 OutputStream destination = getContentResolver().openOutputStream(destinationUri, "w")) {
                if (destination == null) throw new IOException("Não foi possível abrir o destino.");
                copyStream(input, destination, Long.MAX_VALUE);
                mainHandler.post(() -> {
                    dvdView.setToolStatus("Arquivo MP4 salvo com sucesso.");
                    Toast.makeText(this, "Conversão salva.", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception error) {
                mainHandler.post(() -> dvdView.setToolStatus(
                        "Falha ao salvar o MP4: " + shortError(error)));
            } finally {
                cleanupPendingMedia();
            }
        });
    }

    private File copyUriToCache(Uri uri, String prefix) throws IOException {
        File destination = new File(getCacheDir(), prefix + "-" + System.currentTimeMillis() + ".bin");
        try (InputStream input = getContentResolver().openInputStream(uri);
             OutputStream output = new FileOutputStream(destination)) {
            if (input == null) throw new IOException("Não foi possível ler o arquivo escolhido.");
            copyStream(input, output, MAX_MEDIA_INPUT_BYTES);
        } catch (Exception error) {
            destination.delete();
            if (error instanceof IOException) throw (IOException) error;
            throw new IOException(error);
        }
        return destination;
    }

    private static void copyStream(InputStream input, OutputStream output, long maximumBytes)
            throws IOException {
        byte[] buffer = new byte[64 * 1024];
        long total = 0L;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > maximumBytes) {
                throw new IOException("O arquivo ultrapassa o limite de processamento.");
            }
            output.write(buffer, 0, read);
        }
        output.flush();
    }

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private void cleanupPendingMedia() {
        File input = pendingFfmpegInput;
        File output = pendingFfmpegOutput;
        pendingFfmpegInput = null;
        pendingFfmpegOutput = null;
        if (input != null) input.delete();
        if (output != null) output.delete();
    }

    private void extractSelectedArchive(Uri archiveUri, Uri treeUri) {
        dvdView.setToolStatus("libarchive está lendo o arquivo...");
        toolExecutor.execute(() -> {
            int extracted = 0;
            int processedEntries = 0;
            long extractedBytes = 0L;
            long archiveHandle = 0L;
            try (ParcelFileDescriptor input = getContentResolver().openFileDescriptor(archiveUri, "r")) {
                if (input == null) throw new IOException("Não foi possível abrir o arquivo compactado.");
                String treeId = DocumentsContract.getTreeDocumentId(treeUri);
                Uri treeRoot = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeId);
                Uri outputRoot = DocumentsContract.createDocument(getContentResolver(), treeRoot,
                        DocumentsContract.Document.MIME_TYPE_DIR,
                        "DVD-Screen_" + System.currentTimeMillis());
                if (outputRoot == null) throw new IOException("Não foi possível criar a pasta de extração.");

                archiveHandle = Archive.readNew();
                Archive.setCharset(archiveHandle, "UTF-8".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                Archive.readSupportFilterAll(archiveHandle);
                Archive.readSupportFormatAll(archiveHandle);
                Archive.readOpenFd(archiveHandle, input.getFd(), 8192);

                Map<String, Uri> directories = new HashMap<>();
                long entry = Archive.readNextHeader(archiveHandle);
                while (entry != 0L) {
                    if (processedEntries++ >= MAX_ARCHIVE_ENTRIES) {
                        throw new IOException("O arquivo contém mais de 10.000 itens.");
                    }
                    String entryName = ArchiveEntry.pathnameUtf8(entry);
                    java.util.List<String> segments = safeArchiveSegments(entryName);
                    int fileType = ArchiveEntry.filetype(entry);
                    boolean directory = (fileType & ArchiveEntry.AE_IFMT) == ArchiveEntry.AE_IFDIR
                            || (entryName != null && entryName.endsWith("/"));

                    if (segments == null || segments.isEmpty()) {
                        Archive.readDataSkip(archiveHandle);
                    } else {
                        Uri parent = ensureArchiveParent(outputRoot, directories, segments,
                                segments.size() - 1);
                        if (directory) {
                            String key = joinSegments(segments, segments.size());
                            if (!directories.containsKey(key)) {
                                Uri dir = DocumentsContract.createDocument(getContentResolver(), parent,
                                        DocumentsContract.Document.MIME_TYPE_DIR,
                                        segments.get(segments.size() - 1));
                                if (dir != null) directories.put(key, dir);
                            }
                            Archive.readDataSkip(archiveHandle);
                        } else if ((fileType & ArchiveEntry.AE_IFMT) == ArchiveEntry.AE_IFREG) {
                            long size = ArchiveEntry.size(entry);
                            if (size < 0L || size > MAX_ARCHIVE_FILE_BYTES
                                    || extractedBytes + size > MAX_ARCHIVE_TOTAL_BYTES) {
                                throw new IOException("Limite de segurança de tamanho de extração atingido.");
                            }
                            String fileName = segments.get(segments.size() - 1);
                            Uri destination = DocumentsContract.createDocument(getContentResolver(),
                                    parent, "application/octet-stream", fileName);
                            if (destination == null) {
                                Archive.readDataSkip(archiveHandle);
                            } else {
                                try (ParcelFileDescriptor output =
                                             getContentResolver().openFileDescriptor(destination, "w")) {
                                    if (output == null) throw new IOException("Falha ao criar " + fileName);
                                    Archive.readDataIntoFd(archiveHandle, output.getFd());
                                }
                                extracted++;
                                extractedBytes += size;
                            }
                        } else {
                            // Links simbólicos, dispositivos e outros tipos especiais são ignorados.
                            Archive.readDataSkip(archiveHandle);
                        }
                    }
                    entry = Archive.readNextHeader(archiveHandle);
                }
                final int count = extracted;
                mainHandler.post(() -> {
                    dvdView.setToolStatus(count + " arquivo(s) extraído(s) para a pasta DVD-Screen.");
                    Toast.makeText(this, count + " arquivo(s) extraído(s).", Toast.LENGTH_LONG).show();
                });
            } catch (Throwable error) {
                mainHandler.post(() -> dvdView.setToolStatus(
                        "Falha no libarchive: " + shortError(error)));
            } finally {
                if (archiveHandle != 0L) {
                    try { Archive.free(archiveHandle); } catch (Throwable ignored) { }
                }
            }
        });
    }

    private Uri ensureArchiveParent(Uri root, Map<String, Uri> directories,
                                    java.util.List<String> segments, int count) throws IOException {
        Uri parent = root;
        for (int i = 0; i < count; i++) {
            String key = joinSegments(segments, i + 1);
            Uri directory = directories.get(key);
            if (directory == null) {
                directory = DocumentsContract.createDocument(getContentResolver(), parent,
                        DocumentsContract.Document.MIME_TYPE_DIR, segments.get(i));
                if (directory == null) throw new IOException("Não foi possível criar uma subpasta.");
                directories.put(key, directory);
            }
            parent = directory;
        }
        return parent;
    }

    private static java.util.List<String> safeArchiveSegments(String path) {
        if (path == null || path.isEmpty()) return null;
        String normalized = path.replace('\\', '/');
        if (normalized.startsWith("/") || normalized.indexOf('\0') >= 0) return null;
        java.util.ArrayList<String> result = new java.util.ArrayList<>();
        for (String segment : normalized.split("/")) {
            if (segment.isEmpty() || ".".equals(segment)) continue;
            if ("..".equals(segment)) return null;
            StringBuilder safeBuilder = new StringBuilder(segment.length());
            for (int i = 0; i < segment.length(); i++) {
                char character = segment.charAt(i);
                if (character == '<' || character == '>' || character == ':'
                        || character == '"' || character == '|' || character == '?'
                        || character == '*') {
                    safeBuilder.append('_');
                } else {
                    safeBuilder.append(character);
                }
            }
            String safe = safeBuilder.toString();
            if (safe.isEmpty()) return null;
            result.add(safe);
        }
        return result;
    }

    private static String joinSegments(java.util.List<String> segments, int count) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (result.length() > 0) result.append('/');
            result.append(segments.get(i));
        }
        return result.toString();
    }

    private static String shortError(Throwable error) {
        String message = error.getMessage();
        if (message == null || message.trim().isEmpty()) message = error.getClass().getSimpleName();
        return message.length() > 72 ? message.substring(0, 69) + "..." : message;
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        if (brickBreakerVisible && brickBreakerView != null) {
            brickBreakerView.setActive(true);
        } else if (dvdView != null) {
            dvdView.lockAnimation();
        }
        scheduleUnlockWhenFullyEntered();
    }

    @Override
    protected void onDestroy() {
        cleanupPendingMedia();
        toolExecutor.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        cancelUnlockCheck();
        if (dvdView != null) {
            dvdView.lockAnimation();
        }
        if (brickBreakerView != null) {
            brickBreakerView.setActive(false);
        }
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        windowFocused = hasFocus;

        if (hasFocus) {
            applyImmersiveMode();
            if (brickBreakerVisible && brickBreakerView != null) {
                brickBreakerView.setActive(true);
            } else {
                scheduleUnlockWhenFullyEntered();
            }
        } else {
            cancelUnlockCheck();
            if (dvdView != null) {
                dvdView.lockAnimation();
            }
            if (brickBreakerView != null) {
                brickBreakerView.setActive(false);
            }
        }
    }

    private void scheduleUnlockWhenFullyEntered() {
        if (!activityResumed || !windowFocused || dvdView == null || brickBreakerVisible
                || unlockCheckScheduled || dvdView.isAnimationUnlocked()) {
            return;
        }

        unlockCheckScheduled = true;
        final int[] lastSize = new int[] {-1, -1};
        final int[] stableFrames = new int[] {0};

        unlockCheck = new Runnable() {
            @Override
            public void run() {
                if (!activityResumed || !windowFocused || isFinishing() || dvdView == null) {
                    unlockCheckScheduled = false;
                    unlockCheck = null;
                    return;
                }

                int width = dvdView.getWidth();
                int height = dvdView.getHeight();
                if (width > 0 && height > 0
                        && width == lastSize[0] && height == lastSize[1]) {
                    stableFrames[0]++;
                } else {
                    stableFrames[0] = 0;
                    lastSize[0] = width;
                    lastSize[1] = height;
                }

                if (stableFrames[0] >= REQUIRED_STABLE_FRAMES) {
                    unlockCheckScheduled = false;
                    unlockCheck = null;
                    dvdView.unlockAnimation();
                    return;
                }

                dvdView.postOnAnimation(this);
            }
        };

        mainHandler.postDelayed(unlockCheck, STARTUP_FREEZE_MS);
    }

    private void cancelUnlockCheck() {
        if (unlockCheck != null) {
            mainHandler.removeCallbacks(unlockCheck);
            if (dvdView != null) {
                dvdView.removeCallbacks(unlockCheck);
            }
        }
        unlockCheck = null;
        unlockCheckScheduled = false;
    }


    private void showClassicArcade() {
        startActivity(new Intent(this, NativeArcadeActivity.class));
    }

    private void showBrickBreaker() {
        if (brickBreakerVisible || brickBreakerView == null || dvdView == null) {
            return;
        }
        brickBreakerVisible = true;
        cancelUnlockCheck();
        brickBreakerView.prepareForEntry();
        dvdView.lockAnimation();
        dvdView.setVisibility(View.GONE);
        brickBreakerView.setVisibility(View.VISIBLE);
        brickBreakerView.setActive(activityResumed && windowFocused);
        brickBreakerView.requestFocus();
    }

    private void hideBrickBreaker() {
        if (!brickBreakerVisible || brickBreakerView == null || dvdView == null) {
            return;
        }
        brickBreakerVisible = false;
        brickBreakerView.setActive(false);
        brickBreakerView.setVisibility(View.GONE);
        dvdView.setVisibility(View.VISIBLE);
        scheduleUnlockWhenFullyEntered();
    }

    @Override
    public void onBackPressed() {
        if (brickBreakerVisible) {
            hideBrickBreaker();
            return;
        }
        super.onBackPressed();
    }

    private void applyImmersiveMode() {
        Window window = getWindow();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars()
                        | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
            return;
        }

        View decor = window.getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        );
    }
}
