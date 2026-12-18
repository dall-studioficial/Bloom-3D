package com.dallstudio.wallpapers3d.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class SceneConfig {

    public final List<ModelEntry> models = new ArrayList<>();

    // Horizontal rotation (Left / Right)
    public boolean launcherSwipeEnabled = true;
    public float touchYawSensitivity = 1.0f;
    public boolean autoRotateEnabled = true;
    public float autoRotateSpeed = 0.45f;
    public boolean autoRotateReverse = false;

    // Vertical tilt (Up / Down)
    public boolean touchTiltEnabled = true;
    public float touchTiltSensitivity = 1.0f;
    public float defaultPitchDeg = 18.0f;

    // Motion & Parallax Sensors
    public boolean gyroParallaxEnabled = true;
    public float gyroSensitivity = 1.0f;

    // Automatic Time of Day Climate
    public boolean autoTimeOfDayDome = false;

    // Camera Zoom (0.20x .. 60.0x logarithmic!), Global Uniform Scale & Vertical Focus
    public float cameraZoom = 1.0f;
    public float globalScale = 1.0f;
    public float targetYOffset = 0.0f;
    public boolean forceGroundY0 = false;
    public boolean wallpaperPinchZoom = true;
    public boolean stayInsideDome = true;

    // Studio Environment
    public String scenePreset = "garden";     // garden, rose
    public String domePreset = "meadow_bokeh"; // meadow_bokeh, golden_sunset, starry_night, spring_sky, pastel_dream
    public String bgPreset = "studio_dark";   // amoled, studio_dark, deep_blue, sunset, studio_light
    public String colorMode = "natural";      // natural, vibrant, pastel, mono_amoled, warm_gold
    public String flowerColor = "multicolor"; // multicolor, red, pink, yellow, white, blue, purple
    public float lightIntensity = 1.15f;
    public boolean waterPlaneEnabled = false;
    public boolean dynamicM3Theme = true;

    public SceneConfig copy() {
        SceneConfig c = new SceneConfig();
        for (ModelEntry m : models) {
            c.models.add(m.copy());
        }
        c.launcherSwipeEnabled = launcherSwipeEnabled;
        c.touchYawSensitivity = touchYawSensitivity;
        c.autoRotateEnabled = autoRotateEnabled;
        c.autoRotateSpeed = autoRotateSpeed;
        c.autoRotateReverse = autoRotateReverse;

        c.touchTiltEnabled = touchTiltEnabled;
        c.touchTiltSensitivity = touchTiltSensitivity;
        c.defaultPitchDeg = defaultPitchDeg;

        c.gyroParallaxEnabled = gyroParallaxEnabled;
        c.gyroSensitivity = gyroSensitivity;
        c.autoTimeOfDayDome = autoTimeOfDayDome;

        c.cameraZoom = cameraZoom;
        c.globalScale = globalScale;
        c.targetYOffset = targetYOffset;
        c.forceGroundY0 = forceGroundY0;
        c.wallpaperPinchZoom = wallpaperPinchZoom;
        c.stayInsideDome = stayInsideDome;

        c.scenePreset = scenePreset;
        c.domePreset = domePreset;
        c.bgPreset = bgPreset;
        c.colorMode = colorMode;
        c.flowerColor = flowerColor;
        c.lightIntensity = lightIntensity;
        c.waterPlaneEnabled = waterPlaneEnabled;
        c.dynamicM3Theme = dynamicM3Theme;
        return c;
    }

    public int getVisibleCount() {
        int count = 0;
        for (ModelEntry m : models) {
            if (m.visible) count++;
        }
        return count;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("launcherSwipeEnabled", launcherSwipeEnabled);
        o.put("touchYawSensitivity", (double) touchYawSensitivity);
        o.put("autoRotateEnabled", autoRotateEnabled);
        o.put("autoRotateSpeed", (double) autoRotateSpeed);
        o.put("autoRotateReverse", autoRotateReverse);

        o.put("touchTiltEnabled", touchTiltEnabled);
        o.put("touchTiltSensitivity", (double) touchTiltSensitivity);
        o.put("defaultPitchDeg", (double) defaultPitchDeg);

        o.put("gyroParallaxEnabled", gyroParallaxEnabled);
        o.put("gyroSensitivity", (double) gyroSensitivity);
        o.put("autoTimeOfDayDome", autoTimeOfDayDome);

        o.put("cameraZoom", (double) cameraZoom);
        o.put("globalScale", (double) globalScale);
        o.put("targetYOffset", (double) targetYOffset);
        o.put("forceGroundY0", forceGroundY0);
        o.put("wallpaperPinchZoom", wallpaperPinchZoom);
        o.put("stayInsideDome", stayInsideDome);

        o.put("scenePreset", scenePreset != null ? scenePreset : "garden");
        o.put("domePreset", domePreset != null ? domePreset : "meadow_bokeh");
        o.put("bgPreset", bgPreset != null ? bgPreset : "studio_dark");
        o.put("colorMode", colorMode != null ? colorMode : "natural");
        o.put("flowerColor", flowerColor != null ? flowerColor : "multicolor");
        o.put("lightIntensity", (double) lightIntensity);
        o.put("waterPlaneEnabled", waterPlaneEnabled);
        o.put("dynamicM3Theme", dynamicM3Theme);

        JSONArray arr = new JSONArray();
        for (ModelEntry m : models) {
            arr.put(m.toJson());
        }
        o.put("models", arr);
        return o;
    }

    public static SceneConfig fromJson(JSONObject o) {
        SceneConfig c = new SceneConfig();
        c.launcherSwipeEnabled = o.optBoolean("launcherSwipeEnabled", true);
        c.touchYawSensitivity = (float) o.optDouble("touchYawSensitivity", 1.0);
        c.autoRotateEnabled = o.optBoolean("autoRotateEnabled", true);
        c.autoRotateSpeed = (float) o.optDouble("autoRotateSpeed", 0.45);
        c.autoRotateReverse = o.optBoolean("autoRotateReverse", false);

        c.touchTiltEnabled = o.optBoolean("touchTiltEnabled", true);
        c.touchTiltSensitivity = (float) o.optDouble("touchTiltSensitivity", 1.0);
        c.defaultPitchDeg = (float) o.optDouble("defaultPitchDeg", 18.0);

        c.gyroParallaxEnabled = o.optBoolean("gyroParallaxEnabled", true);
        c.gyroSensitivity = (float) o.optDouble("gyroSensitivity", 1.0);
        c.autoTimeOfDayDome = o.optBoolean("autoTimeOfDayDome", false);

        c.cameraZoom = (float) o.optDouble("cameraZoom", 1.0);
        c.globalScale = (float) o.optDouble("globalScale", 1.0);
        c.targetYOffset = (float) o.optDouble("targetYOffset", 0.0);
        c.forceGroundY0 = o.optBoolean("forceGroundY0", false);
        c.wallpaperPinchZoom = o.optBoolean("wallpaperPinchZoom", true);
        c.stayInsideDome = o.optBoolean("stayInsideDome", true);

        c.scenePreset = o.optString("scenePreset", "garden");
        c.domePreset = o.optString("domePreset", "meadow_bokeh");
        c.bgPreset = o.optString("bgPreset", "studio_dark");
        c.colorMode = o.optString("colorMode", "natural");
        c.flowerColor = o.optString("flowerColor", "multicolor");
        c.lightIntensity = (float) o.optDouble("lightIntensity", 1.15);
        c.waterPlaneEnabled = o.optBoolean("waterPlaneEnabled", false);
        c.dynamicM3Theme = o.optBoolean("dynamicM3Theme", true);

        JSONArray arr = o.optJSONArray("models");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject mo = arr.optJSONObject(i);
                if (mo != null) {
                    c.models.add(ModelEntry.fromJson(mo));
                }
            }
        }
        return c;
    }
}
