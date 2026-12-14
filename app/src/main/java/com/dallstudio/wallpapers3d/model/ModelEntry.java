package com.dallstudio.wallpapers3d.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class ModelEntry {

    public static class SkinOption {
        public String name;
        public String path;

        public SkinOption(String name, String path) {
            this.name = name;
            this.path = path;
        }

        public SkinOption copy() {
            return new SkinOption(name, path);
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("name", name != null ? name : "");
            o.put("path", path != null ? path : "");
            return o;
        }

        public static SkinOption fromJson(JSONObject o) {
            return new SkinOption(
                    o.optString("name", "Skin"),
                    o.optString("path", "")
            );
        }
    }

    public String id;
    public String displayName;
    public String objPath;
    public String activeSkinPath;
    public String activeSkinName;
    public final List<SkinOption> skins = new ArrayList<>();

    public boolean visible = true;
    public boolean flipY = false;
    public boolean flipX = false;
    public float scale = 1.0f;
    public float baseYawDeg = 0.0f;
    public int vertexCount = 0;
    public int triangleCount = 0;

    public ModelEntry() {
    }

    public ModelEntry(String id, String displayName, String objPath) {
        this.id = id;
        this.displayName = displayName;
        this.objPath = objPath;
        this.activeSkinPath = "";
        this.activeSkinName = "";
    }

    public void addOrSelectSkin(String name, String path, boolean makeActive) {
        if (path == null || path.isEmpty()) return;
        SkinOption existing = null;
        for (SkinOption s : skins) {
            if (path.equals(s.path)) {
                existing = s;
                break;
            }
        }
        if (existing == null) {
            existing = new SkinOption(name, path);
            skins.add(existing);
        }
        if (makeActive) {
            activeSkinPath = existing.path;
            activeSkinName = existing.name;
        }
    }

    public void clearActiveSkin() {
        activeSkinPath = "";
        activeSkinName = "";
    }

    public ModelEntry copy() {
        ModelEntry c = new ModelEntry(id, displayName, objPath);
        c.activeSkinPath = activeSkinPath;
        c.activeSkinName = activeSkinName;
        for (SkinOption s : skins) {
            c.skins.add(s.copy());
        }
        c.visible = visible;
        c.flipY = flipY;
        c.flipX = flipX;
        c.scale = scale;
        c.baseYawDeg = baseYawDeg;
        c.vertexCount = vertexCount;
        c.triangleCount = triangleCount;
        return c;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("displayName", displayName);
        o.put("objPath", objPath);
        o.put("activeSkinPath", activeSkinPath != null ? activeSkinPath : "");
        o.put("activeSkinName", activeSkinName != null ? activeSkinName : "");
        o.put("visible", visible);
        o.put("flipY", flipY);
        o.put("flipX", flipX);
        o.put("scale", (double) scale);
        o.put("baseYawDeg", (double) baseYawDeg);
        o.put("vertexCount", vertexCount);
        o.put("triangleCount", triangleCount);

        JSONArray arr = new JSONArray();
        for (SkinOption s : skins) {
            arr.put(s.toJson());
        }
        o.put("skins", arr);
        return o;
    }

    public static ModelEntry fromJson(JSONObject o) {
        ModelEntry m = new ModelEntry();
        m.id = o.optString("id", "model_" + System.currentTimeMillis());
        m.displayName = o.optString("displayName", "modelo.obj");
        m.objPath = o.optString("objPath", "");
        m.activeSkinPath = o.optString("activeSkinPath", "");
        m.activeSkinName = o.optString("activeSkinName", "");
        m.visible = o.optBoolean("visible", true);
        m.flipY = o.optBoolean("flipY", false);
        m.flipX = o.optBoolean("flipX", false);
        m.scale = (float) o.optDouble("scale", 1.0);
        m.baseYawDeg = (float) o.optDouble("baseYawDeg", 0.0);
        m.vertexCount = o.optInt("vertexCount", 0);
        m.triangleCount = o.optInt("triangleCount", 0);

        JSONArray arr = o.optJSONArray("skins");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject so = arr.optJSONObject(i);
                if (so != null) {
                    m.skins.add(SkinOption.fromJson(so));
                }
            }
        }
        return m;
    }
}
