package com.dallstudio.wallpapers3d.model;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class SceneRepository {

    private static final String CONFIG_FILENAME = "scene_config.json";
    public static final String ASSET_PREFIX = "asset://";

    public static final String ID_DOMO = "builtin_domo";
    public static final String ID_SUELO = "builtin_suelo";
    public static final String ID_FLORES = "builtin_flores";
    public static final String ID_HONGOS = "builtin_hongos";
    public static final String ID_ROSE_STEM = "builtin_rose_stem";
    public static final String ID_ROSE_PETALS = "builtin_rose_petals";
    public static final String ID_TULIPAN = "builtin_tulipan";
    public static final String ID_LIRIOS = "builtin_lirios";
    public static final String ID_ORQUIDEA = "builtin_orquidea";
    public static final String ID_MUSGO = "builtin_musgo";
    public static final String ID_CLUMP = "builtin_clump";

    public static final String SKIN_FLOWER_REALISTIC = ASSET_PREFIX + "scene/flores.png";
    public static final String SKIN_FLOWER_CLASSIC = ASSET_PREFIX + "scene/flores.png";

    public static boolean isFixedEnvironment(ModelEntry entry) {
        return entry != null && (ID_DOMO.equals(entry.id) || ID_SUELO.equals(entry.id));
    }

    private static final Object LOCK = new Object();
    private static final AtomicLong MEMORY_VERSION = new AtomicLong(1L);
    private static SceneConfig cachedConfig = null;
    private static long lastLoadedFileTimestamp = -1L;

    public static SceneConfig getConfig(Context context) {
        synchronized (LOCK) {
            File file = new File(context.getFilesDir(), CONFIG_FILENAME);
            long diskTime = file.exists() ? file.lastModified() : -1L;

            if (cachedConfig == null || (diskTime > 0 && diskTime != lastLoadedFileTimestamp)) {
                if (file.exists()) {
                    try {
                        String jsonStr = readFileText(file);
                        SceneConfig loaded = SceneConfig.fromJson(new JSONObject(jsonStr));
                        boolean migrated = ensureBuiltinScene(loaded);
                        cachedConfig = loaded;
                        lastLoadedFileTimestamp = diskTime;
                        if (migrated) {
                            saveConfigLocked(context, cachedConfig);
                        }
                    } catch (Exception e) {
                        cachedConfig = createBuiltinSceneConfig();
                        saveConfigLocked(context, cachedConfig);
                    }
                } else {
                    cachedConfig = createBuiltinSceneConfig();
                    saveConfigLocked(context, cachedConfig);
                }
            }
            return cachedConfig.copy();
        }
    }

    public static void saveConfig(Context context, SceneConfig newConfig) {
        synchronized (LOCK) {
            cachedConfig = newConfig.copy();
            saveConfigLocked(context, cachedConfig);
            MEMORY_VERSION.incrementAndGet();
        }
    }

    public static long getChangeToken(Context context) {
        File file = new File(context.getFilesDir(), CONFIG_FILENAME);
        long diskMod = file.exists() ? (file.lastModified() / 100L) : 0L;
        return (MEMORY_VERSION.get() << 24) ^ diskMod;
    }

    private static String getObjSkinPath(String modelId) {
        if (ID_SUELO.equals(modelId)) return ASSET_PREFIX + "scene/suelo.jpg";
        if (ID_FLORES.equals(modelId)) return ASSET_PREFIX + "scene/flores.png";
        if (ID_ROSE_STEM.equals(modelId) || ID_ROSE_PETALS.equals(modelId)) return ASSET_PREFIX + "scene/rosa.png";
        if (ID_TULIPAN.equals(modelId)) return ASSET_PREFIX + "scene/tulipan.png";
        if (ID_LIRIOS.equals(modelId)) return ASSET_PREFIX + "scene/lirios.png";
        if (ID_ORQUIDEA.equals(modelId)) return ASSET_PREFIX + "scene/orquidea.png";
        if (ID_MUSGO.equals(modelId)) return ASSET_PREFIX + "scene/musgo.png";
        if (ID_CLUMP.equals(modelId)) return ASSET_PREFIX + "scene/Flowers.png";
        if (ID_HONGOS.equals(modelId)) return ASSET_PREFIX + "scene/hongos.png";
        return "";
    }

    private static boolean ensureBuiltinScene(SceneConfig cfg) {
        boolean matches = cfg.models.size() == 11
                && ID_DOMO.equals(cfg.models.get(0).id)
                && ID_SUELO.equals(cfg.models.get(1).id)
                && ID_FLORES.equals(cfg.models.get(2).id)
                && ID_ROSE_STEM.equals(cfg.models.get(3).id)
                && ID_ROSE_PETALS.equals(cfg.models.get(4).id)
                && ID_TULIPAN.equals(cfg.models.get(5).id)
                && ID_LIRIOS.equals(cfg.models.get(6).id)
                && ID_ORQUIDEA.equals(cfg.models.get(7).id)
                && ID_MUSGO.equals(cfg.models.get(8).id)
                && ID_CLUMP.equals(cfg.models.get(9).id)
                && ID_HONGOS.equals(cfg.models.get(10).id);
        boolean changed = false;
        if (!matches) {
            String activeFlowerId = ID_FLORES;
            boolean prevHongosVis = true;
            float prevHongosScale = 1.0f;
            boolean prevMusgoVis = true;
            float prevMusgoScale = 1.0f;
            boolean prevClumpVis = true;
            float prevClumpScale = 1.0f;
            for (ModelEntry m : cfg.models) {
                if (ID_HONGOS.equals(m.id)) {
                    prevHongosVis = m.visible;
                    prevHongosScale = m.scale;
                } else if (ID_MUSGO.equals(m.id)) {
                    prevMusgoVis = m.visible;
                    prevMusgoScale = m.scale;
                } else if (ID_CLUMP.equals(m.id)) {
                    prevClumpVis = m.visible;
                    prevClumpScale = m.scale;
                } else if ((ID_ROSE_PETALS.equals(m.id)
                        || ID_TULIPAN.equals(m.id)
                        || ID_LIRIOS.equals(m.id)
                        || ID_ORQUIDEA.equals(m.id)) && m.visible) {
                    activeFlowerId = m.id;
                }
            }
            cfg.models.clear();
            cfg.models.addAll(createBuiltinModels());
            for (ModelEntry m : cfg.models) {
                if (ID_FLORES.equals(m.id)
                        || ID_ROSE_PETALS.equals(m.id)
                        || ID_TULIPAN.equals(m.id)
                        || ID_LIRIOS.equals(m.id)
                        || ID_ORQUIDEA.equals(m.id)) {
                    m.visible = activeFlowerId.equals(m.id);
                } else if (ID_MUSGO.equals(m.id)) {
                    m.visible = prevMusgoVis;
                    m.scale = prevMusgoScale;
                } else if (ID_CLUMP.equals(m.id)) {
                    m.visible = prevClumpVis;
                    m.scale = prevClumpScale;
                } else if (ID_HONGOS.equals(m.id)) {
                    m.visible = prevHongosVis;
                    m.scale = prevHongosScale;
                }
            }
            changed = true;
        }
        for (ModelEntry m : cfg.models) {
            if (m.objPath != null && m.objPath.endsWith(".bin")) {
                if (ID_DOMO.equals(m.id)) m.objPath = ASSET_PREFIX + "scene/domo.obj";
                else if (ID_SUELO.equals(m.id)) m.objPath = ASSET_PREFIX + "scene/suelo.obj";
                else if (ID_FLORES.equals(m.id)) m.objPath = ASSET_PREFIX + "scene/flores.obj";
                else if (ID_ROSE_STEM.equals(m.id) || ID_ROSE_PETALS.equals(m.id)) m.objPath = ASSET_PREFIX + "scene/rosa.obj";
                else if (ID_TULIPAN.equals(m.id)) m.objPath = ASSET_PREFIX + "scene/tulipan.obj";
                else if (ID_LIRIOS.equals(m.id)) m.objPath = ASSET_PREFIX + "scene/lirios.obj";
                else if (ID_ORQUIDEA.equals(m.id)) m.objPath = ASSET_PREFIX + "scene/orquidea.obj";
                else if (ID_MUSGO.equals(m.id)) m.objPath = ASSET_PREFIX + "scene/musgo.obj";
                else if (ID_CLUMP.equals(m.id)) m.objPath = ASSET_PREFIX + "scene/Flower_2_Clump.obj";
                else if (ID_HONGOS.equals(m.id)) m.objPath = ASSET_PREFIX + "scene/hongos.obj";
                changed = true;
            }
            if (m.activeSkinPath != null && m.activeSkinPath.endsWith(".bin")) {
                String newSkin = getObjSkinPath(m.id);
                if (!newSkin.isEmpty()) {
                    m.skins.clear();
                    m.addOrSelectSkin("default", newSkin, true);
                    changed = true;
                }
            }
            if (ID_DOMO.equals(m.id) && m.activeSkinPath != null && !m.activeSkinPath.isEmpty()) {
                m.skins.clear();
                m.activeSkinPath = "";
                changed = true;
            }
            if (ID_FLORES.equals(m.id) && !(ASSET_PREFIX + "scene/flores.png").equals(m.activeSkinPath)) {
                m.skins.clear();
                m.addOrSelectSkin("flores", ASSET_PREFIX + "scene/flores.png", true);
                changed = true;
            }
            if (ID_ROSE_STEM.equals(m.id) && !(ASSET_PREFIX + "scene/rosa.png").equals(m.activeSkinPath)) {
                m.skins.clear();
                m.addOrSelectSkin("rosa", ASSET_PREFIX + "scene/rosa.png", true);
                changed = true;
            }
            if (isFixedEnvironment(m) && !m.visible) {
                m.visible = true;
                changed = true;
            }
        }
        if (cfg.domePreset == null || cfg.domePreset.isEmpty()) {
            cfg.domePreset = "meadow_bokeh";
            changed = true;
        }
        if (!cfg.stayInsideDome) {
            cfg.stayInsideDome = true;
            changed = true;
        }
        if (cfg.waterPlaneEnabled) {
            cfg.waterPlaneEnabled = false;
            changed = true;
        }
        return changed;
    }

    private static List<ModelEntry> createBuiltinModels() {
        List<ModelEntry> list = new ArrayList<>();

        ModelEntry domo = new ModelEntry(ID_DOMO, "Domo Atmosférico", ASSET_PREFIX + "scene/domo.obj");
        domo.activeSkinPath = "";
        domo.flipY = false;
        domo.visible = true;
        list.add(domo);

        ModelEntry suelo = new ModelEntry(ID_SUELO, "Suelo de Césped", ASSET_PREFIX + "scene/suelo.obj");
        suelo.addOrSelectSkin("suelo", ASSET_PREFIX + "scene/suelo.jpg", true);
        suelo.flipY = false;
        suelo.visible = true;
        list.add(suelo);

        ModelEntry flores = new ModelEntry(ID_FLORES, "Flores", ASSET_PREFIX + "scene/flores.obj");
        flores.addOrSelectSkin("flores", ASSET_PREFIX + "scene/flores.png", true);
        flores.flipY = false;
        flores.visible = true;
        list.add(flores);

        ModelEntry roseStem = new ModelEntry(ID_ROSE_STEM, "Rosa 3D (Tallo)", ASSET_PREFIX + "scene/rosa.obj");
        roseStem.addOrSelectSkin("rosa", ASSET_PREFIX + "scene/rosa.png", true);
        roseStem.flipY = false;
        roseStem.visible = false;
        list.add(roseStem);

        ModelEntry rosePetals = new ModelEntry(ID_ROSE_PETALS, "Rosa 3D", ASSET_PREFIX + "scene/rosa.obj");
        rosePetals.addOrSelectSkin("petal", ASSET_PREFIX + "scene/rosa.png", true);
        rosePetals.flipY = false;
        rosePetals.visible = false;
        list.add(rosePetals);

        ModelEntry tulipan = new ModelEntry(ID_TULIPAN, "Tulipán", ASSET_PREFIX + "scene/tulipan.obj");
        tulipan.addOrSelectSkin("tulipan", ASSET_PREFIX + "scene/tulipan.png", true);
        tulipan.flipY = false;
        tulipan.visible = false;
        list.add(tulipan);

        ModelEntry lirios = new ModelEntry(ID_LIRIOS, "Lirios", ASSET_PREFIX + "scene/lirios.obj");
        lirios.addOrSelectSkin("lirios", ASSET_PREFIX + "scene/lirios.png", true);
        lirios.flipY = false;
        lirios.visible = false;
        list.add(lirios);

        ModelEntry orquidea = new ModelEntry(ID_ORQUIDEA, "Orquídeas", ASSET_PREFIX + "scene/orquidea.obj");
        orquidea.addOrSelectSkin("orquidea", ASSET_PREFIX + "scene/orquidea.png", true);
        orquidea.flipY = false;
        orquidea.visible = false;
        list.add(orquidea);

        ModelEntry musgo = new ModelEntry(ID_MUSGO, "Musgo y Pasto Base", ASSET_PREFIX + "scene/musgo.obj");
        musgo.addOrSelectSkin("musgo", ASSET_PREFIX + "scene/musgo.png", true);
        musgo.flipY = false;
        musgo.visible = true;
        list.add(musgo);

        ModelEntry clump = new ModelEntry(ID_CLUMP, "Flores Silvestres", ASSET_PREFIX + "scene/Flower_2_Clump.obj");
        clump.addOrSelectSkin("clump", ASSET_PREFIX + "scene/Flowers.png", true);
        clump.flipY = false;
        clump.visible = true;
        list.add(clump);

        ModelEntry hongos = new ModelEntry(ID_HONGOS, "Hongos del Jardín", ASSET_PREFIX + "scene/hongos.obj");
        hongos.addOrSelectSkin("hongos", ASSET_PREFIX + "scene/hongos.png", true);
        hongos.flipY = false;
        hongos.visible = true;
        list.add(hongos);

        return list;
    }

    private static SceneConfig createBuiltinSceneConfig() {
        SceneConfig c = new SceneConfig();
        c.waterPlaneEnabled = false;
        c.stayInsideDome = true;
        c.cameraZoom = 1.0f;
        c.models.addAll(createBuiltinModels());
        return c;
    }

    private static void saveConfigLocked(Context context, SceneConfig config) {
        try {
            File dir = context.getFilesDir();
            if (!dir.exists()) dir.mkdirs();
            File tmp = new File(dir, CONFIG_FILENAME + ".tmp");
            File dst = new File(dir, CONFIG_FILENAME);

            byte[] bytes = config.toJson().toString(2).getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(bytes);
                fos.flush();
            }
            if (!tmp.renameTo(dst)) {
                try (FileOutputStream fos = new FileOutputStream(dst)) {
                    fos.write(bytes);
                    fos.flush();
                }
                tmp.delete();
            }
            lastLoadedFileTimestamp = dst.lastModified();
        } catch (Exception ignored) {
        }
    }

    public static java.io.InputStream openPathStream(Context context, String path) throws IOException {
        if (path != null && path.startsWith(ASSET_PREFIX)) {
            return context.getAssets().open(path.substring(ASSET_PREFIX.length()));
        }
        return new FileInputStream(new File(path));
    }

    private static String readFileText(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int r;
            while ((r = fis.read(buf)) != -1) {
                bos.write(buf, 0, r);
            }
            return bos.toString("UTF-8");
        }
    }
}
