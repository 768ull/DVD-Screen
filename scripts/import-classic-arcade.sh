#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SOURCE_DIR="$(cd "${1:-$ROOT/.third_party/Simple-Brick-Games}" && pwd)"
APP_ROOT="$ROOT/app/src/main"
SOURCE_APP="$SOURCE_DIR/app/src/main"
SOURCE_JAVA="$SOURCE_APP/java/de/tobiasbielefeld/brickgames"
ARCADE_JAVA="$APP_ROOT/java/com/dvd/screen/arcade"
SOURCE_RES="$SOURCE_APP/res"
TARGET_RES="$APP_ROOT/res"

if [[ ! -d "$SOURCE_JAVA" ]]; then
  echo "::error::Simple Brick Games source tree not found at $SOURCE_JAVA"
  exit 1
fi
if [[ ! -f "$ROOT/LICENSE" ]]; then
  echo "::error::GPL license file is missing from the repository root."
  exit 1
fi

mkdir -p "$ARCADE_JAVA"
cp -R "$SOURCE_JAVA/." "$ARCADE_JAVA/"
rm -f "$ARCADE_JAVA/MainApplication.java"
rm -rf "$ARCADE_JAVA/ui/about"

# Relocate the source package into the DVD Screen namespace and use the app's R class.
find "$ARCADE_JAVA" -type f -name '*.java' -print0 |
  xargs -0 sed -i 's/de\.tobiasbielefeld\.brickgames/com.dvd.screen.arcade/g'
find "$ARCADE_JAVA" -type f -name '*.java' -print0 |
  xargs -0 sed -i 's/import com\.dvd\.screen\.arcade\.R;/import com.dvd.screen.R;/'

# Every relocated subpackage must use the host application's generated R class.
python3 - "$ARCADE_JAVA" <<'PY'
from pathlib import Path
import sys
root = Path(sys.argv[1])
for path in root.rglob("*.java"):
    source = path.read_text(encoding="utf-8")
    if "import com.dvd.screen.R;" in source:
        continue
    lines = source.splitlines()
    package_index = next((i for i, line in enumerate(lines) if line.startswith("package ")), None)
    if package_index is None:
        raise SystemExit(f"Missing package declaration in {path}")
    lines.insert(package_index + 1, "")
    lines.insert(package_index + 2, "import com.dvd.screen.R;")
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")
PY

# Import only the layouts/settings/resources used by the 14 games.
mkdir -p "$TARGET_RES/drawable" "$TARGET_RES/raw" "$TARGET_RES/layout" \
  "$TARGET_RES/layout-land" "$TARGET_RES/menu" "$TARGET_RES/xml" \
  "$TARGET_RES/values" "$TARGET_RES/values-pt-rBR" "$APP_ROOT/assets"
cp -R "$SOURCE_RES/drawable/." "$TARGET_RES/drawable/"
cp -R "$SOURCE_RES/raw/." "$TARGET_RES/raw/"
cp "$SOURCE_RES/layout/main.xml" "$TARGET_RES/layout/main.xml"
cp "$SOURCE_RES/layout/activity_settings.xml" "$TARGET_RES/layout/activity_settings.xml"
cp "$SOURCE_RES/layout/dialog_background.xml" "$TARGET_RES/layout/dialog_background.xml"
cp "$SOURCE_RES/layout/dialog_buttons.xml" "$TARGET_RES/layout/dialog_buttons.xml"
cp "$SOURCE_RES/layout/dialog_keyboard.xml" "$TARGET_RES/layout/dialog_keyboard.xml"
cp "$SOURCE_RES/layout/dialog_textures.xml" "$TARGET_RES/layout/dialog_textures.xml"
cp "$SOURCE_RES/layout/dialog_vibration.xml" "$TARGET_RES/layout/dialog_vibration.xml"
cp "$SOURCE_RES/layout-land/main.xml" "$TARGET_RES/layout-land/main.xml"
cp "$SOURCE_RES/menu/menu.xml" "$TARGET_RES/menu/menu.xml"
cp "$SOURCE_RES/xml/pref_settings.xml" "$TARGET_RES/xml/pref_settings.xml"

cp "$SOURCE_RES/values/array.xml" "$TARGET_RES/values/arcade_arrays.xml"
cp "$SOURCE_RES/values/colors.xml" "$TARGET_RES/values/arcade_colors.xml"
cp "$SOURCE_RES/values/dimens.xml" "$TARGET_RES/values/arcade_dimens.xml"
cp "$SOURCE_RES/values/strings.xml" "$TARGET_RES/values/arcade_strings.xml"
cp "$SOURCE_RES/values/styles.xml" "$TARGET_RES/values/arcade_styles.xml"
if [[ -d "$SOURCE_RES/values-pt-rBR" ]]; then
  cp "$SOURCE_RES/values-pt-rBR/array.xml" "$TARGET_RES/values-pt-rBR/arcade_arrays.xml"
  cp "$SOURCE_RES/values-pt-rBR/strings.xml" "$TARGET_RES/values-pt-rBR/arcade_strings.xml"
fi

# The product app name belongs to DVD Screen, not to the imported game collection.
sed -i '/<string name="app_name"/d' "$TARGET_RES/values/arcade_strings.xml"
if [[ -f "$TARGET_RES/values-pt-rBR/arcade_strings.xml" ]]; then
  sed -i '/<string name="app_name"/d' "$TARGET_RES/values-pt-rBR/arcade_strings.xml"
fi

cp "$ROOT/LICENSE" "$APP_ROOT/assets/simple_brick_games_license.txt"

# Remove the upstream AboutActivity (which is not imported) and replace it with an
# in-app attribution notice. Keep the settings screen and all original game logic.
python3 - "$ARCADE_JAVA/ui/Main.java" <<'PY'
from pathlib import Path
import sys

path = Path(sys.argv[1])
source = path.read_text(encoding="utf-8")
source = source.replace(
    "import com.dvd.screen.arcade.ui.about.AboutActivity;\n", ""
)
source = source.replace(
    "        setSupportActionBar(mToolbar);",
    '        setSupportActionBar(mToolbar);\n'
    '        mToolbar.setTitle("DVD ARCADE");\n'
    '        mToolbar.setSubtitle("14 JOGOS CLÁSSICOS • CD / DVD");',
    1
)
source = source.replace(
    "        super.onResume();\n        mIsRunning = true;",
    "        super.onResume();\n"
    "        getWindow().getDecorView().setSystemUiVisibility(\n"
    "                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION\n"
    "                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN\n"
    "                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);\n"
    "        mIsRunning = true;",
    1
)
old = """        if (item.getItemId() == R.id.item1) {
            Intent intent = new Intent(getApplicationContext(), AboutActivity.class);
            startActivity(intent);
        } else if (item.getItemId() == R.id.item2) {"""
new = """        if (item.getItemId() == R.id.item1) {
            Toast.makeText(this,
                    "DVD Screen Arcade • 14 jogos clássicos • Simple Brick Games, Tobias Bielefeld • GPLv3+",
                    Toast.LENGTH_LONG).show();
        } else if (item.getItemId() == R.id.item2) {"""
if old not in source:
    raise SystemExit("Could not replace the upstream AboutActivity action safely")
source = source.replace(old, new, 1)
path.write_text(source, encoding="utf-8")
PY

# Draw the classic grid blocks as optical CD/DVD discs, retaining game calculations.
cat > "$ARCADE_JAVA/surfaceViews/GameView1.java" <<'JAVA'
/*
 * Simple Brick Games original engine, Copyright (C) 2016 Tobias Bielefeld.
 * GPL-3.0-or-later. Adapted for DVD Screen with CD/DVD optical-disc visuals.
 */
package com.dvd.screen.arcade.surfaceViews;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import static com.dvd.screen.arcade.SharedData.*;
import static com.dvd.screen.arcade.classes.Game.*;

public class GameView1 extends SurfaceView {
    private final SurfaceHolder holder;
    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detail = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint empty = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GameView1(Context context) {
        super(context);
        holder = getHolder();
        empty.setStyle(Paint.Style.STROKE);
        empty.setColor(Color.rgb(18, 36, 56));
        rim.setStyle(Paint.Style.STROKE);
        rim.setColor(Color.rgb(222, 235, 246));
        detail.setStyle(Paint.Style.STROKE);
    }

    public void draw() {
        if (!holder.getSurface().isValid()) return;
        Canvas canvas = null;
        try {
            canvas = holder.lockCanvas();
            if (canvas == null) return;
            canvas.drawColor(Color.rgb(3, 8, 16));
            float cell = Math.max(1f, width);
            for (int x = 0; x < FIELD_WIDTH; x++) {
                for (int y = 0; y < FIELD_HEIGHT; y++) {
                    float left = distanceWidth + x * cell;
                    float top = distanceHeight + y * cell;
                    float cx = left + cell * 0.5f;
                    float cy = top + cell * 0.5f;
                    float radius = Math.max(0.8f, cell * 0.43f);
                    if (field[x][y] == 0) {
                        empty.setStrokeWidth(Math.max(0.5f, cell * 0.025f));
                        canvas.drawRect(left + cell * 0.08f, top + cell * 0.08f,
                                left + cell * 0.92f, top + cell * 0.92f, empty);
                    } else {
                        drawOpticalDisc(canvas, cx, cy, radius, ((x + y) & 1) == 0);
                    }
                }
            }
        } finally {
            if (canvas != null) holder.unlockCanvasAndPost(canvas);
        }
    }

    private void drawOpticalDisc(Canvas canvas, float cx, float cy, float radius, boolean cd) {
        disc.setStyle(Paint.Style.FILL);
        disc.setColor(cd ? Color.rgb(22, 139, 255) : Color.rgb(151, 174, 196));
        canvas.drawCircle(cx, cy, radius, disc);
        rim.setStrokeWidth(Math.max(0.7f, radius * 0.09f));
        canvas.drawCircle(cx, cy, radius * 0.88f, rim);
        detail.setColor(cd ? Color.rgb(180, 228, 255) : Color.rgb(231, 241, 250));
        detail.setStrokeWidth(Math.max(0.6f, radius * 0.055f));
        canvas.drawCircle(cx, cy, radius * 0.61f, detail);
        detail.setColor(Color.rgb(83, 111, 139));
        canvas.drawCircle(cx, cy, radius * 0.42f, detail);
        disc.setColor(Color.rgb(5, 12, 22));
        canvas.drawCircle(cx, cy, radius * 0.22f, disc);
        disc.setColor(Color.rgb(220, 234, 245));
        canvas.drawCircle(cx, cy, Math.max(0.45f, radius * 0.075f), disc);
    }
}
JAVA

cat > "$ARCADE_JAVA/surfaceViews/GameView2.java" <<'JAVA'
/*
 * Simple Brick Games original engine, Copyright (C) 2016 Tobias Bielefeld.
 * GPL-3.0-or-later. Adapted for DVD Screen with CD/DVD optical-disc visuals.
 */
package com.dvd.screen.arcade.surfaceViews;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import static com.dvd.screen.arcade.SharedData.*;
import static com.dvd.screen.arcade.classes.Game.*;

public class GameView2 extends SurfaceView {
    private final SurfaceHolder holder;
    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detail = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint empty = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GameView2(Context context) {
        super(context);
        holder = getHolder();
        empty.setStyle(Paint.Style.STROKE);
        empty.setColor(Color.rgb(18, 36, 56));
        rim.setStyle(Paint.Style.STROKE);
        rim.setColor(Color.rgb(222, 235, 246));
        detail.setStyle(Paint.Style.STROKE);
    }

    public void draw() {
        if (!holder.getSurface().isValid()) return;
        Canvas canvas = null;
        try {
            canvas = holder.lockCanvas();
            if (canvas == null) return;
            canvas.drawColor(Color.rgb(3, 8, 16));
            float cell = Math.max(1f, width);
            for (int x = 0; x < FIELD_WIDTH_2; x++) {
                for (int y = 0; y < FIELD_HEIGHT_2; y++) {
                    float left = distanceWidth + x * cell;
                    float top = distanceHeight + y * cell;
                    float cx = left + cell * 0.5f;
                    float cy = top + cell * 0.5f;
                    float radius = Math.max(0.8f, cell * 0.43f);
                    if (field2[x][y] == 0) {
                        empty.setStrokeWidth(Math.max(0.5f, cell * 0.025f));
                        canvas.drawRect(left + cell * 0.08f, top + cell * 0.08f,
                                left + cell * 0.92f, top + cell * 0.92f, empty);
                    } else {
                        drawOpticalDisc(canvas, cx, cy, radius, ((x + y) & 1) == 0);
                    }
                }
            }
        } finally {
            if (canvas != null) holder.unlockCanvasAndPost(canvas);
        }
    }

    private void drawOpticalDisc(Canvas canvas, float cx, float cy, float radius, boolean cd) {
        disc.setStyle(Paint.Style.FILL);
        disc.setColor(cd ? Color.rgb(22, 139, 255) : Color.rgb(151, 174, 196));
        canvas.drawCircle(cx, cy, radius, disc);
        rim.setStrokeWidth(Math.max(0.7f, radius * 0.09f));
        canvas.drawCircle(cx, cy, radius * 0.88f, rim);
        detail.setColor(cd ? Color.rgb(180, 228, 255) : Color.rgb(231, 241, 250));
        detail.setStrokeWidth(Math.max(0.6f, radius * 0.055f));
        canvas.drawCircle(cx, cy, radius * 0.61f, detail);
        detail.setColor(Color.rgb(83, 111, 139));
        canvas.drawCircle(cx, cy, radius * 0.42f, detail);
        disc.setColor(Color.rgb(5, 12, 22));
        canvas.drawCircle(cx, cy, radius * 0.22f, disc);
        disc.setColor(Color.rgb(220, 234, 245));
        canvas.drawCircle(cx, cy, Math.max(0.45f, radius * 0.075f), disc);
    }
}
JAVA

echo "DVD Screen Arcade imported from pinned source revision."
