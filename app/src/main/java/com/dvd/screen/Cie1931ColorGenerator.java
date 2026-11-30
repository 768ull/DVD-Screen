package com.dvd.screen;

import android.content.Context;
import android.graphics.Color;
import android.os.Build;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates displayable colors from the CIE 1931 2-degree spectral locus.
 *
 * Bundled data: CIE 2019, "CIE 1931 chromaticity coordinates of spectrum loci,
 * 2 degree observer", DOI 10.25039/CIE.DS.mifmy4x4.
 * https://cie.co.at/datatable/cie-1931-chromaticity-coordinates-spectrum-loci-2-degree-observer
 *
 * Android API 26+ performs CIE XYZ to sRGB conversion with ColorSpace.
 * Older Android versions use the D50-to-D65 adaptation and sRGB matrices.
 */
final class Cie1931ColorGenerator {
    private static final float WHITE_X = 0.34567f;
    private static final float WHITE_Y = 0.35850f;

    private final Random random = new Random();
    private final List<float[]> spectrum = new ArrayList<>();
    private final Object xyzToSrgbConnector;

    Cie1931ColorGenerator(Context context) {
        loadSpectrum(context);
        xyzToSrgbConnector = Build.VERSION.SDK_INT >= 26
                ? Api26.createConnector() : null;
    }

    int nextColor() {
        if (spectrum.isEmpty()) {
            return Color.HSVToColor(new float[] {
                    random.nextFloat() * 360f, 0.94f, 1f
            });
        }

        float[] sample = spectrum.get(random.nextInt(spectrum.size()));
        float saturation = 0.58f + random.nextFloat() * 0.42f;
        float x = WHITE_X + (sample[0] - WHITE_X) * saturation;
        float y = WHITE_Y + (sample[1] - WHITE_Y) * saturation;
        float z = 1f - x - y;
        if (y <= 0f || z < 0f) {
            return Color.HSVToColor(new float[] {
                    random.nextFloat() * 360f, 0.94f, 1f
            });
        }

        float maxRatio = Math.max(1f, Math.max(x / y, z / y));
        float luminance = 0.76f / maxRatio;
        float X = (x / y) * luminance;
        float Y = luminance;
        float Z = (z / y) * luminance;

        if (xyzToSrgbConnector != null) {
            float[] rgb = Api26.transform(xyzToSrgbConnector, X, Y, Z);
            return Color.rgb(channel(rgb[0]), channel(rgb[1]), channel(rgb[2]));
        }
        return convertD50XyzToSrgb(X, Y, Z);
    }

    private void loadSpectrum(Context context) {
        try (InputStream input = context.getResources()
                .openRawResource(R.raw.cie_1931_spectral_locus);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(input, "US-ASCII"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] columns = line.trim().split(",");
                if (columns.length < 4) {
                    continue;
                }
                int wavelength = Integer.parseInt(columns[0].trim());
                if (wavelength < 380 || wavelength > 700) {
                    continue;
                }
                float x = Float.parseFloat(columns[1].trim());
                float y = Float.parseFloat(columns[2].trim());
                float z = Float.parseFloat(columns[3].trim());
                if (Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z)
                        && y > 0f && x >= 0f && z >= 0f) {
                    spectrum.add(new float[] {x, y, z});
                }
            }
        } catch (Exception ignored) {
            spectrum.clear();
        }
    }

    private static int channel(float value) {
        if (!Float.isFinite(value)) {
            return 0;
        }
        return Math.round(Math.max(0f, Math.min(1f, value)) * 255f);
    }

    private static int convertD50XyzToSrgb(float X, float Y, float Z) {
        float x65 = 0.9555766f * X - 0.0230393f * Y + 0.0631636f * Z;
        float y65 = -0.0282895f * X + 1.0099416f * Y + 0.0210077f * Z;
        float z65 = 0.0122982f * X - 0.0204830f * Y + 1.3299098f * Z;

        float red = 3.2406f * x65 - 1.5372f * y65 - 0.4986f * z65;
        float green = -0.9689f * x65 + 1.8758f * y65 + 0.0415f * z65;
        float blue = 0.0557f * x65 - 0.2040f * y65 + 1.0570f * z65;
        return Color.rgb(gammaChannel(red), gammaChannel(green), gammaChannel(blue));
    }

    private static int gammaChannel(float linear) {
        linear = Math.max(0f, linear);
        float encoded = linear <= 0.0031308f
                ? 12.92f * linear
                : 1.055f * (float) Math.pow(linear, 1f / 2.4f) - 0.055f;
        return channel(encoded);
    }

    private static final class Api26 {
        static Object createConnector() {
            return android.graphics.ColorSpace.connect(
                    android.graphics.ColorSpace.get(
                            android.graphics.ColorSpace.Named.CIE_XYZ),
                    android.graphics.ColorSpace.get(
                            android.graphics.ColorSpace.Named.SRGB),
                    android.graphics.ColorSpace.RenderIntent.PERCEPTUAL);
        }

        static float[] transform(Object connector, float x, float y, float z) {
            return ((android.graphics.ColorSpace.Connector) connector)
                    .transform(x, y, z);
        }
    }
}
