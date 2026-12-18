package com.dallstudio.wallpapers3d.gl;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.SystemClock;

import com.dallstudio.wallpapers3d.model.ModelEntry;
import com.dallstudio.wallpapers3d.model.SceneConfig;
import com.dallstudio.wallpapers3d.model.SceneRepository;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class SceneRenderer implements GLSurfaceView.Renderer {

    private final Context appContext;

    // Shader programs
    private int modelProgram = 0;
    private int backdropProgram = 0;
    private int waterProgram = 0;

    // Model shader locations
    private int mMvpLoc, mModelLoc, mFlipYLoc, mFlipXLoc;
    private int mTexLoc, mHasTexLoc, mCamPosLoc, mLightIntLoc, mSceneExpLoc, mTimeLoc;
    private int mPartTypeLoc, mDomeModeLoc, mColorModeLoc, mFlowerColorLoc, mGroundAoScalesLoc;
    private int mPosAttr, mNormAttr, mUvAttr;

    // Backdrop shader locations
    private int bTopColLoc, bBotColLoc, bGlowColLoc;
    private int bPosAttr, bUvAttr;

    // Water shader locations
    private int wMvpLoc, wTexLoc, wHasTexLoc, wTimeLoc, wLightIntLoc;
    private int wPosAttr, wUvAttr;

    private MeshData backdropQuad;
    private MeshData waterDisc;
    private int defaultWaterTexId = 0;

    // Caches on the GL thread
    private final Map<String, MeshData> meshCache = new HashMap<>();
    private final Set<String> failedMeshes = new HashSet<>();
    private final Map<String, Integer> textureCache = new HashMap<>();
    private final Set<String> failedTextures = new HashSet<>();

    // Matrices
    private final float[] projMatrix = new float[16];
    private final float[] viewMatrix = new float[16];
    private final float[] vpMatrix = new float[16];
    private final float[] modelMatrix = new float[16];
    private final float[] mvpMatrix = new float[16];

    private int viewportWidth = 1;
    private int viewportHeight = 1;
    private float density = 2.75f;

    // Active configuration snapshot
    private SceneConfig config;
    private long lastSyncToken = -1L;
    private long lastTokenCheckMs = 0L;
    private volatile boolean forceConfigReload = true;

    // Camera interaction & physics state (Left/Right Yaw & Up/Down Pitch)
    private volatile float userYawDeg = 0f;
    private volatile float velYawDegPerSec = 0f;
    private volatile float pitchOffsetDeg = 0f;
    private volatile float velPitchDegPerSec = 0f;
    private volatile float launcherOffsetNorm = 0.5f;
    private volatile float lastLauncherOffset = -1f;
    private float smoothedLauncherYaw = 0f;
    private float autoYawDeg = 0f;
    private volatile float autoRotateDir = 1f;
    private boolean lastConfigAutoReverse = false;
    private volatile float previewZoomMultiplier = 1.0f;
    private volatile boolean resetRequested = false;
    private volatile float targetSheetCover = 0.0f;
    private float smoothedSheetCover = 0.0f;

    private final GyroscopeObserver gyroObserver;

    private long lastFrameTimeNs = 0L;
    private long startTimeMs = 0L;

    public SceneRenderer(Context context) {
        this.appContext = context.getApplicationContext();
        this.gyroObserver = new GyroscopeObserver(appContext);
        float d = appContext.getResources().getDisplayMetrics().density;
        if (d > 0.5f) {
            this.density = d;
        }
        this.config = SceneRepository.getConfig(appContext);
        if (this.config != null) {
            this.lastConfigAutoReverse = this.config.autoRotateReverse;
            this.autoRotateDir = this.config.autoRotateReverse ? -1f : 1f;
        }
    }

    public void onPause() {
        if (gyroObserver != null) {
            gyroObserver.stop();
        }
    }

    private volatile SceneConfig previewConfigOverride = null;

    public void setPreviewConfig(SceneConfig override) {
        this.previewConfigOverride = override != null ? override.copy() : null;
        this.forceConfigReload = true;
    }

    public void notifyConfigChanged() {
        forceConfigReload = true;
    }

    public void resetView() {
        resetRequested = true;
    }

    public void setSheetCoverFraction(float fraction) {
        if (Float.isFinite(fraction)) {
            float clamped = clamp(fraction, 0.0f, 0.70f);
            if (lastFrameTimeNs == 0L) {
                smoothedSheetCover = clamped;
            }
            targetSheetCover = clamped;
        }
    }

    public void onTouchDelta(float dxPx, float dyPx) {
        SceneConfig cfg = this.config;
        float yawSens = (cfg != null) ? cfg.touchYawSensitivity : 1.0f;
        float tiltSens = (cfg != null) ? cfg.touchTiltSensitivity : 1.0f;
        boolean allowTilt = (cfg == null) || cfg.touchTiltEnabled;

        float dxDp = dxPx / density;
        float dyDp = dyPx / density;

        // Horizontal drag -> Left/Right rotation (Yaw): flower follows finger direction
        float dYaw = -dxDp * 0.42f * yawSens;
        userYawDeg += dYaw;
        velYawDegPerSec = clamp(dYaw * 42f, -360f, 360f);
        if (Math.abs(dYaw) > 0.35f) {
            autoRotateDir = (dYaw > 0f) ? 1f : -1f;
        }

        // Vertical drag -> Up/Down tilt (Pitch)
        if (allowTilt) {
            float dPitch = dyDp * 0.28f * tiltSens;
            float basePitch = (cfg != null) ? cfg.defaultPitchDeg : 18f;
            float minPitch = -14f;
            float maxPitch = 78f;
            float nextOffset = pitchOffsetDeg + dPitch;
            float totalPitch = clamp(basePitch + nextOffset, minPitch, maxPitch);
            pitchOffsetDeg = totalPitch - basePitch;
            velPitchDegPerSec = clamp(dPitch * 30f, -180f, 180f);
        }
    }

    public void onLauncherOffset(float xOffset) {
        if (Float.isFinite(xOffset)) {
            float next = clamp(xOffset, 0f, 1f);
            SceneConfig cfg = this.config;
            if ((cfg == null || cfg.launcherSwipeEnabled) && lastLauncherOffset >= 0f) {
                float delta = next - lastLauncherOffset;
                if (Math.abs(delta) > 0.004f) {
                    autoRotateDir = (delta > 0f) ? 1f : -1f;
                }
            }
            lastLauncherOffset = next;
            launcherOffsetNorm = next;
        }
    }

    public void onPinchScale(float scaleFactor) {
        if (Float.isFinite(scaleFactor) && scaleFactor > 0.1f) {
            previewZoomMultiplier = clamp(previewZoomMultiplier * scaleFactor, 1.0f, 40f);
        }
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig eglConfig) {
        // Reset GPU handles on new GL context
        for (MeshData m : meshCache.values()) {
            m.invalidateGpuHandle();
        }
        textureCache.clear();
        failedTextures.clear();
        defaultWaterTexId = 0;

        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthFunc(GLES20.GL_LEQUAL);
        // Disable backface culling so double-sided petals & open OBJ surfaces render cleanly
        GLES20.glDisable(GLES20.GL_CULL_FACE);

        modelProgram = GlShaders.createProgram(GlShaders.MODEL_VERTEX_SHADER, GlShaders.MODEL_FRAGMENT_SHADER);
        mMvpLoc = GLES20.glGetUniformLocation(modelProgram, "uMVPMatrix");
        mModelLoc = GLES20.glGetUniformLocation(modelProgram, "uModelMatrix");
        mFlipYLoc = GLES20.glGetUniformLocation(modelProgram, "uFlipY");
        mFlipXLoc = GLES20.glGetUniformLocation(modelProgram, "uFlipX");
        mTexLoc = GLES20.glGetUniformLocation(modelProgram, "uTexture");
        mHasTexLoc = GLES20.glGetUniformLocation(modelProgram, "uHasTexture");
        mCamPosLoc = GLES20.glGetUniformLocation(modelProgram, "uCameraPos");
        mLightIntLoc = GLES20.glGetUniformLocation(modelProgram, "uLightIntensity");
        mSceneExpLoc = GLES20.glGetUniformLocation(modelProgram, "uSceneExposure");
        mTimeLoc = GLES20.glGetUniformLocation(modelProgram, "uTime");
        mPartTypeLoc = GLES20.glGetUniformLocation(modelProgram, "uPartType");
        mDomeModeLoc = GLES20.glGetUniformLocation(modelProgram, "uDomeMode");
        mColorModeLoc = GLES20.glGetUniformLocation(modelProgram, "uColorMode");
        mFlowerColorLoc = GLES20.glGetUniformLocation(modelProgram, "uFlowerColor");
        mGroundAoScalesLoc = GLES20.glGetUniformLocation(modelProgram, "uGroundAoScales");
        mPosAttr = GLES20.glGetAttribLocation(modelProgram, "aPosition");
        mNormAttr = GLES20.glGetAttribLocation(modelProgram, "aNormal");
        mUvAttr = GLES20.glGetAttribLocation(modelProgram, "aTexCoord");

        backdropProgram = GlShaders.createProgram(GlShaders.BACKDROP_VERTEX_SHADER, GlShaders.BACKDROP_FRAGMENT_SHADER);
        bTopColLoc = GLES20.glGetUniformLocation(backdropProgram, "uTopColor");
        bBotColLoc = GLES20.glGetUniformLocation(backdropProgram, "uBottomColor");
        bGlowColLoc = GLES20.glGetUniformLocation(backdropProgram, "uGlowColor");
        bPosAttr = GLES20.glGetAttribLocation(backdropProgram, "aPosition");
        bUvAttr = GLES20.glGetAttribLocation(backdropProgram, "aTexCoord");

        waterProgram = GlShaders.createProgram(GlShaders.WATER_VERTEX_SHADER, GlShaders.WATER_FRAGMENT_SHADER);
        wMvpLoc = GLES20.glGetUniformLocation(waterProgram, "uMVPMatrix");
        wTexLoc = GLES20.glGetUniformLocation(waterProgram, "uTexture");
        wHasTexLoc = GLES20.glGetUniformLocation(waterProgram, "uHasTexture");
        wTimeLoc = GLES20.glGetUniformLocation(waterProgram, "uTime");
        wLightIntLoc = GLES20.glGetUniformLocation(waterProgram, "uLightIntensity");
        wPosAttr = GLES20.glGetAttribLocation(waterProgram, "aPosition");
        wUvAttr = GLES20.glGetAttribLocation(waterProgram, "aTexCoord");

        backdropQuad = MeshData.createFullscreenQuad();
        waterDisc = MeshData.createWaterDisc(64, 1.0f);

        startTimeMs = SystemClock.elapsedRealtime();
        lastFrameTimeNs = System.nanoTime();
        forceConfigReload = true;
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        viewportWidth = Math.max(1, width);
        viewportHeight = Math.max(1, height);
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight);

        aspectRatio = (float) viewportWidth / (float) viewportHeight;
        updateProjection(0.04f, 150.0f);
    }

    private float aspectRatio = 1f;

    private void updateProjection(float near, float far) {
        Matrix.perspectiveM(projMatrix, 0, 42.0f, aspectRatio, near, far);
        if (smoothedSheetCover > 0.001f) {
            float scaleFactor = 1.0f - 0.34f * smoothedSheetCover;
            projMatrix[0] *= scaleFactor;
            projMatrix[5] *= scaleFactor;
            projMatrix[9] = -smoothedSheetCover * 0.92f;
        }
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long nowNs = System.nanoTime();
        float dt = (nowNs - lastFrameTimeNs) * 1e-9f;
        lastFrameTimeNs = nowNs;
        if (!Float.isFinite(dt) || dt < 0f || dt > 0.1f) {
            dt = 0.016f;
        }

        smoothedSheetCover += (targetSheetCover - smoothedSheetCover) * Math.min(1.0f, dt * 14.0f);

        long nowMs = SystemClock.elapsedRealtime();
        if (previewConfigOverride != null) {
            if (forceConfigReload || this.config != previewConfigOverride) {
                forceConfigReload = false;
                this.config = previewConfigOverride;
                if (this.config != null) {
                    this.autoRotateDir = this.config.autoRotateReverse ? -1f : 1f;
                    pruneUnusedGpuAssets(this.config);
                }
            }
        } else if (forceConfigReload || (nowMs - lastTokenCheckMs > 500L)) {
            lastTokenCheckMs = nowMs;
            long token = SceneRepository.getChangeToken(appContext);
            if (forceConfigReload || token != lastSyncToken) {
                forceConfigReload = false;
                lastSyncToken = token;
                config = SceneRepository.getConfig(appContext);
                if (this.config != null) {
                    this.autoRotateDir = this.config.autoRotateReverse ? -1f : 1f;
                    pruneUnusedGpuAssets(this.config);
                }
            }
        }

        SceneConfig cfg = this.config;
        if (cfg == null) return;

        if (resetRequested) {
            resetRequested = false;
            userYawDeg = 0f;
            velYawDegPerSec = 0f;
            pitchOffsetDeg = 0f;
            velPitchDegPerSec = 0f;
            previewZoomMultiplier = 1.0f;
        }

        // Update smooth rotational inertia (exponential damping)
        float damping = (float) Math.exp(-5.2f * dt);
        if (Math.abs(velYawDegPerSec) > 0.05f) {
            userYawDeg += velYawDegPerSec * dt;
            velYawDegPerSec *= damping;
        } else {
            velYawDegPerSec = 0f;
        }

        float minPitch = -14f;
        float maxPitch = 78f;

        if (cfg.touchTiltEnabled && Math.abs(velPitchDegPerSec) > 0.05f) {
            float nextPitch = clamp(cfg.defaultPitchDeg + pitchOffsetDeg + velPitchDegPerSec * dt, minPitch, maxPitch);
            pitchOffsetDeg = nextPitch - cfg.defaultPitchDeg;
            velPitchDegPerSec *= damping;
        } else {
            velPitchDegPerSec = 0f;
        }

        // Si el usuario cambia el ajuste "Invertir sentido", aplicar ese nuevo sentido inmediatamente
        if (cfg.autoRotateReverse != lastConfigAutoReverse) {
            lastConfigAutoReverse = cfg.autoRotateReverse;
            autoRotateDir = cfg.autoRotateReverse ? -1f : 1f;
        }

        // Continuous auto-rotation following the user's last swipe/gesture direction
        if (cfg.autoRotateEnabled) {
            autoYawDeg = (autoYawDeg + autoRotateDir * cfg.autoRotateSpeed * 24.0f * dt) % 360.0f;
        }

        // Launcher swipe horizontal rotation
        float targetLauncherYaw = cfg.launcherSwipeEnabled ? ((launcherOffsetNorm - 0.5f) * 130.0f) : 0f;
        smoothedLauncherYaw += (targetLauncherYaw - smoothedLauncherYaw) * Math.min(1f, dt * 10.0f);

        // Gyroscope Motion Parallax
        if (cfg.gyroParallaxEnabled) {
            gyroObserver.start();
            gyroObserver.update(dt, cfg.gyroSensitivity);
        } else {
            gyroObserver.stop();
        }

        float gyroPitch = cfg.gyroParallaxEnabled ? gyroObserver.getGyroPitchDeg() : 0f;
        float gyroYaw = cfg.gyroParallaxEnabled ? gyroObserver.getGyroYawDeg() : 0f;

        String effectiveDome = getEffectiveDomePreset(cfg);

        // 1. Clear & Draw Backdrop matched to active dome atmosphere
        drawBackground(effectiveDome);

        // 2. Load meshes & calculate combined framing bounds of all visible models centered at (0,0,0)
        float combinedMaxHeight = 0f;
        float combinedMaxDim = 0f;
        int visibleLoaded = 0;

        for (ModelEntry entry : cfg.models) {
            if (!entry.visible) continue;
            MeshData mesh = getOrLoadMesh(entry.objPath);
            if (mesh == null) continue;
            combinedMaxHeight = Math.max(combinedMaxHeight, mesh.sizeY);
            combinedMaxDim = Math.max(combinedMaxDim, mesh.maxDim);
            visibleLoaded++;
        }

        if (combinedMaxDim < 0.05f) {
            combinedMaxDim = 1.0f;
            combinedMaxHeight = 0.8f;
        }

        // Compute orbital camera position from Yaw (left/right) and Pitch (up/down)
        float totalYawDeg = userYawDeg + smoothedLauncherYaw + autoYawDeg + gyroYaw;
        float totalPitchDeg = clamp(cfg.defaultPitchDeg + (cfg.touchTiltEnabled ? pitchOffsetDeg : 0f) + gyroPitch, minPitch, maxPitch);

        float zoom = clamp(Math.max(1.0f, cfg.cameraZoom) * previewZoomMultiplier, 1.0f, 120f);
        float baseTargetFactor = cfg.stayInsideDome ? 0.14f : 0.48f;
        float targetY = combinedMaxHeight * baseTargetFactor + cfg.targetYOffset;
        float radius = (combinedMaxDim * 2.05f) / zoom;

        if (cfg.stayInsideDome) {
            float maxInsideRadius = combinedMaxDim * 0.38f;
            float minInsideRadius = combinedMaxDim * 0.05f;
            if (radius > maxInsideRadius) {
                radius = maxInsideRadius;
                float minZoom = (combinedMaxDim * 2.05f) / maxInsideRadius;
                if (cfg.cameraZoom > 0.01f) {
                    previewZoomMultiplier = Math.max(previewZoomMultiplier, minZoom / cfg.cameraZoom);
                }
            } else if (radius < minInsideRadius) {
                radius = minInsideRadius;
                float maxZoom = (combinedMaxDim * 2.05f) / minInsideRadius;
                if (cfg.cameraZoom > 0.01f) {
                    previewZoomMultiplier = Math.min(previewZoomMultiplier, maxZoom / cfg.cameraZoom);
                }
            }
        }
        updateProjection(clamp(radius * 0.01f, 0.002f, 0.05f), Math.max(150f, radius * 30f + 50f));

        double yawRad = Math.toRadians(totalYawDeg);
        double pitchRad = Math.toRadians(totalPitchDeg);

        float horizDist = (float) (radius * Math.cos(pitchRad));
        float camX = (float) (horizDist * Math.sin(yawRad));
        float camY = targetY + (float) (radius * Math.sin(pitchRad));
        float camZ = (float) (horizDist * Math.cos(yawRad));

        if (cfg.stayInsideDome && camY < 0.035f) {
            camY = 0.035f;
        }

        if (!Float.isFinite(camX) || !Float.isFinite(camY) || !Float.isFinite(camZ)) {
            camX = 0f;
            camY = 0.6f;
            camZ = 2.4f;
            targetY = 0.4f;
        }

        Matrix.setLookAtM(viewMatrix, 0,
                camX, camY, camZ,
                0f, targetY, 0f,
                0f, 1f, 0f);
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0);

        // 3. Draw All Visible 3D Models Centered at (0, 0, 0)
        if (visibleLoaded > 0 && modelProgram != 0) {
            float elapsedSec = ((nowMs - startTimeMs) % 3600000L) * 0.001f;
            float baseLight = clamp(cfg.lightIntensity, 0.3f, 2.5f);

            float flowerAoScale = 0f;
            float hongosAoScale = 0f;
            for (ModelEntry m : cfg.models) {
                if (!m.visible) continue;
                if (SceneRepository.ID_HONGOS.equals(m.id)) {
                    hongosAoScale = clamp(m.scale, 0.4f, 2.5f);
                } else if (SceneRepository.ID_FLORES.equals(m.id)
                        || SceneRepository.ID_ROSE_PETALS.equals(m.id)
                        || SceneRepository.ID_TULIPAN.equals(m.id)
                        || SceneRepository.ID_LIRIOS.equals(m.id)
                        || SceneRepository.ID_ORQUIDEA.equals(m.id)) {
                    flowerAoScale = Math.max(flowerAoScale, clamp(m.scale, 0.4f, 2.5f));
                }
            }

            GLES20.glUseProgram(modelProgram);
            GLES20.glUniform3f(mCamPosLoc, camX, camY, camZ);
            GLES20.glUniform1f(mSceneExpLoc, baseLight);
            GLES20.glUniform1f(mTimeLoc, elapsedSec);
            GLES20.glUniform1i(mDomeModeLoc, mapDomePreset(effectiveDome));
            GLES20.glUniform1i(mColorModeLoc, mapColorMode(cfg.colorMode));
            GLES20.glUniform2f(mGroundAoScalesLoc, flowerAoScale, hongosAoScale);

            for (ModelEntry entry : cfg.models) {
                if (!entry.visible) continue;
                MeshData mesh = getOrLoadMesh(entry.objPath);
                if (mesh == null) continue;

                int partType = 0;
                float lightFactor = 1.0f;
                if (SceneRepository.ID_DOMO.equals(entry.id)) {
                    partType = 2;
                    lightFactor = 1.0f;
                } else if (SceneRepository.ID_SUELO.equals(entry.id)) {
                    partType = 1;
                    lightFactor = 0.74f;
                } else if (SceneRepository.ID_MUSGO.equals(entry.id)) {
                    lightFactor = 1.04f;
                } else if (SceneRepository.ID_CLUMP.equals(entry.id)) {
                    lightFactor = 0.96f;
                } else if (SceneRepository.ID_HONGOS.equals(entry.id)) {
                    lightFactor = 0.86f;
                } else if (SceneRepository.ID_FLORES.equals(entry.id)) {
                    lightFactor = 1.05f;
                } else if (SceneRepository.ID_TULIPAN.equals(entry.id)
                        || SceneRepository.ID_LIRIOS.equals(entry.id)
                        || SceneRepository.ID_ORQUIDEA.equals(entry.id)) {
                    lightFactor = 1.10f;
                } else if (SceneRepository.ID_ROSE_PETALS.equals(entry.id)) {
                    lightFactor = 1.15f;
                } else if (SceneRepository.ID_ROSE_STEM.equals(entry.id)) {
                    lightFactor = 1.18f;
                }
                GLES20.glUniform1i(mPartTypeLoc, partType);
                GLES20.glUniform1f(mLightIntLoc, baseLight * lightFactor);

                Matrix.setIdentityM(modelMatrix, 0);
                if (Math.abs(entry.baseYawDeg) > 0.01f) {
                    Matrix.rotateM(modelMatrix, 0, entry.baseYawDeg, 0f, 1f, 0f);
                }
                float objScale = clamp(entry.scale, 0.4f, 2.5f);
                float gScale = clamp(cfg.globalScale, 1.0f, 8.0f);
                float s = objScale * gScale;
                if (Math.abs(s - 1.0f) > 0.001f) {
                    if (SceneRepository.ID_FLORES.equals(entry.id)
                            || SceneRepository.ID_HONGOS.equals(entry.id)
                            || SceneRepository.ID_MUSGO.equals(entry.id)
                            || SceneRepository.ID_CLUMP.equals(entry.id)
                            || SceneRepository.ID_ROSE_STEM.equals(entry.id)
                            || SceneRepository.ID_ROSE_PETALS.equals(entry.id)
                            || SceneRepository.ID_TULIPAN.equals(entry.id)
                            || SceneRepository.ID_LIRIOS.equals(entry.id)
                            || SceneRepository.ID_ORQUIDEA.equals(entry.id)) {
                        // Mantener la base clavada en el suelo (Y = -0.015) al escalar
                        Matrix.translateM(modelMatrix, 0, 0f, -0.015f, 0f);
                        Matrix.scaleM(modelMatrix, 0, s, s, s);
                        Matrix.translateM(modelMatrix, 0, 0f, 0.015f, 0f);
                    } else {
                        Matrix.scaleM(modelMatrix, 0, s, s, s);
                    }
                }

                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0);

                GLES20.glUniformMatrix4fv(mMvpLoc, 1, false, mvpMatrix, 0);
                GLES20.glUniformMatrix4fv(mModelLoc, 1, false, modelMatrix, 0);
                GLES20.glUniform1f(mFlipYLoc, entry.flipY ? 1.0f : 0.0f);
                GLES20.glUniform1f(mFlipXLoc, entry.flipX ? 1.0f : 0.0f);
                int fc = 0;
                if (SceneRepository.ID_FLORES.equals(entry.id)
                        || SceneRepository.ID_ROSE_PETALS.equals(entry.id)
                        || SceneRepository.ID_TULIPAN.equals(entry.id)) {
                    fc = mapFlowerColor(cfg.flowerColor);
                } else if (SceneRepository.ID_LIRIOS.equals(entry.id)
                        || SceneRepository.ID_ORQUIDEA.equals(entry.id)) {
                    int baseFc = mapFlowerColor(cfg.flowerColor);
                    fc = (baseFc > 0) ? (baseFc + 10) : 0;
                }
                GLES20.glUniform1i(mFlowerColorLoc, fc);

                int texId = 0;
                if (partType != 2 && entry.activeSkinPath != null && !entry.activeSkinPath.isEmpty()) {
                    texId = getOrLoadTexture(entry.activeSkinPath);
                }

                if (texId != 0) {
                    GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId);
                    GLES20.glUniform1i(mTexLoc, 0);
                    GLES20.glUniform1f(mHasTexLoc, 1.0f);
                } else {
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
                    GLES20.glUniform1f(mHasTexLoc, 0.0f);
                }

                mesh.draw(mPosAttr, mNormAttr, mUvAttr);
            }
        }
    }

    public static String getEffectiveDomePreset(SceneConfig cfg) {
        if (cfg == null) return "meadow_bokeh";
        if (cfg.autoTimeOfDayDome) {
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            if (hour >= 6 && hour < 12) {
                return "spring_sky";     // Clear Morning (Mañana)
            } else if (hour >= 12 && hour < 18) {
                return "meadow_bokeh";   // Bokeh Garden (Tarde)
            } else if (hour >= 18 && hour < 21) {
                return "golden_sunset";  // Golden Sunset (Atardecer)
            } else {
                return "starry_night";   // Magic Night (Noche)
            }
        }
        return cfg.domePreset != null ? cfg.domePreset : "meadow_bokeh";
    }

    private void drawBackground(String domePreset) {
        float clearR = 0.27f, clearG = 0.34f, clearB = 0.18f;
        if ("golden_sunset".equals(domePreset)) {
            clearR = 0.30f; clearG = 0.23f; clearB = 0.14f;
        } else if ("starry_night".equals(domePreset)) {
            clearR = 0.02f; clearG = 0.04f; clearB = 0.08f;
        } else if ("spring_sky".equals(domePreset)) {
            clearR = 0.28f; clearG = 0.36f; clearB = 0.22f;
        } else if ("pastel_dream".equals(domePreset)) {
            clearR = 0.33f; clearG = 0.37f; clearB = 0.30f;
        } else if ("aurora_boreal".equals(domePreset)) {
            clearR = 0.04f; clearG = 0.09f; clearB = 0.08f;
        } else if ("biolumi_forest".equals(domePreset)) {
            clearR = 0.03f; clearG = 0.05f; clearB = 0.12f;
        } else if ("crimson_dusk".equals(domePreset)) {
            clearR = 0.32f; clearG = 0.15f; clearB = 0.12f;
        } else if ("distant_lightning".equals(domePreset)) {
            clearR = 0.06f; clearG = 0.06f; clearB = 0.10f;
        }
        GLES20.glClearColor(clearR, clearG, clearB, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
    }

    private static int mapDomePreset(String preset) {
        if ("golden_sunset".equals(preset)) return 1;
        if ("starry_night".equals(preset)) return 2;
        if ("spring_sky".equals(preset)) return 3;
        if ("pastel_dream".equals(preset)) return 4;
        if ("aurora_boreal".equals(preset)) return 5;
        if ("biolumi_forest".equals(preset)) return 7;
        if ("crimson_dusk".equals(preset)) return 8;
        if ("distant_lightning".equals(preset)) return 11;
        return 0; // meadow_bokeh
    }

    private void drawWaterDisc(SceneConfig cfg, float sceneDim, float elapsedSec) {
        if (defaultWaterTexId == 0) {
            defaultWaterTexId = getOrLoadTexture(SceneRepository.ASSET_PREFIX + "demo/water_clr.jpg");
        }

        Matrix.setIdentityM(modelMatrix, 0);
        Matrix.translateM(modelMatrix, 0, 0f, 0.002f, 0f);
        float discScale = Math.max(0.75f, sceneDim * 1.15f) * clamp(cfg.globalScale, 1.0f, 8.0f);
        Matrix.scaleM(modelMatrix, 0, discScale, 1.0f, discScale);
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0);

        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);

        GLES20.glUseProgram(waterProgram);
        GLES20.glUniformMatrix4fv(wMvpLoc, 1, false, mvpMatrix, 0);
        GLES20.glUniform1f(wTimeLoc, elapsedSec);
        GLES20.glUniform1f(wLightIntLoc, clamp(cfg.lightIntensity, 0.4f, 2.2f));

        if (defaultWaterTexId != 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, defaultWaterTexId);
            GLES20.glUniform1i(wTexLoc, 0);
            GLES20.glUniform1f(wHasTexLoc, 1.0f);
        } else {
            GLES20.glUniform1f(wHasTexLoc, 0.0f);
        }

        waterDisc.draw(wPosAttr, -1, wUvAttr);
        GLES20.glDisable(GLES20.GL_BLEND);
    }

    private MeshData getOrLoadMesh(String path) {
        if (path == null || path.isEmpty() || failedMeshes.contains(path)) return null;
        MeshData cached = meshCache.get(path);
        if (cached != null) return cached;

        try (InputStream in = SceneRepository.openPathStream(appContext, path)) {
            MeshData parsed = ObjParser.parse(in);
            meshCache.put(path, parsed);
            return parsed;
        } catch (Exception e) {
            failedMeshes.add(path);
            return null;
        }
    }

    private int getOrLoadTexture(String path) {
        if (path == null || path.isEmpty() || failedTextures.contains(path)) return 0;
        Integer cached = textureCache.get(path);
        if (cached != null) return cached;

        try {
            // Pass 1: Read image bounds safely without allocating pixels
            BitmapFactory.Options boundsOpts = new BitmapFactory.Options();
            boundsOpts.inJustDecodeBounds = true;
            try (InputStream in1 = openTextureStream(path)) {
                BitmapFactory.decodeStream(in1, null, boundsOpts);
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                failedTextures.add(path);
                return 0;
            }

            int sample = 1;
            int maxSide = Math.max(boundsOpts.outWidth, boundsOpts.outHeight);
            while (maxSide / sample > 2048) {
                sample *= 2;
            }

            // Pass 2: Decode downsampled bitmap
            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = sample;
            decodeOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bmp;
            try (InputStream in2 = openTextureStream(path)) {
                bmp = BitmapFactory.decodeStream(in2, null, decodeOpts);
            }
            if (bmp == null) {
                failedTextures.add(path);
                return 0;
            }

            // Ensure Power-Of-Two dimensions (<= 2048) for universal GLES 2.0 mipmaps & GL_REPEAT
            int potW = nearestPowerOfTwo(bmp.getWidth(), 2048);
            int potH = nearestPowerOfTwo(bmp.getHeight(), 2048);
            if (bmp.getWidth() != potW || bmp.getHeight() != potH) {
                Bitmap scaled = Bitmap.createScaledBitmap(bmp, potW, potH, true);
                if (scaled != bmp) {
                    bmp.recycle();
                    bmp = scaled;
                }
            }

            int[] texIds = new int[1];
            GLES20.glGenTextures(1, texIds, 0);
            int texId = texIds[0];
            if (texId == 0) {
                bmp.recycle();
                failedTextures.add(path);
                return 0;
            }

            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT);

            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);

            bmp.recycle();
            textureCache.put(path, texId);
            return texId;
        } catch (Exception e) {
            failedTextures.add(path);
            return 0;
        }
    }

    private InputStream openTextureStream(String path) throws IOException {
        BufferedInputStream bis = new BufferedInputStream(SceneRepository.openPathStream(appContext, path), 8192);
        bis.mark(8);
        byte[] magic = new byte[4];
        int n = bis.read(magic);
        bis.reset();
        if (n == 4 && AuraAssetCodec.hasMagic(magic)) {
            byte[] decoded = AuraAssetCodec.decodePayload(bis, AuraAssetCodec.TYPE_TEXTURE);
            bis.close();
            return new ByteArrayInputStream(decoded);
        }
        return bis;
    }

    private void pruneUnusedGpuAssets(SceneConfig cfg) {
        Set<String> activeMeshes = new HashSet<>();
        Set<String> activeTextures = new HashSet<>();
        activeTextures.add(SceneRepository.ASSET_PREFIX + "demo/water_clr.jpg");

        for (ModelEntry m : cfg.models) {
            if (m.objPath != null) activeMeshes.add(m.objPath);
            if (m.activeSkinPath != null && !m.activeSkinPath.isEmpty()) {
                activeTextures.add(m.activeSkinPath);
            }
            for (ModelEntry.SkinOption s : m.skins) {
                if (s.path != null) activeTextures.add(s.path);
            }
        }

        Set<String> deadMeshes = new HashSet<>();
        for (Map.Entry<String, MeshData> e : meshCache.entrySet()) {
            if (!activeMeshes.contains(e.getKey())) {
                e.getValue().releaseGpu();
                deadMeshes.add(e.getKey());
            }
        }
        for (String k : deadMeshes) meshCache.remove(k);

        Set<String> deadTex = new HashSet<>();
        for (Map.Entry<String, Integer> e : textureCache.entrySet()) {
            if (!activeTextures.contains(e.getKey())) {
                int id = e.getValue();
                if (id != 0) {
                    GLES20.glDeleteTextures(1, new int[]{id}, 0);
                }
                deadTex.add(e.getKey());
            }
        }
        for (String k : deadTex) textureCache.remove(k);
    }

    private static int nearestPowerOfTwo(int v, int maxCap) {
        if (v <= 1) return 2;
        int p = 1;
        while (p < v && p < maxCap) {
            p <<= 1;
        }
        if (p > 64 && (p - v) > (v - (p >> 1))) {
            p >>= 1;
        }
        return Math.min(maxCap, Math.max(2, p));
    }

    private static int mapFlowerColor(String fc) {
        if ("red".equals(fc)) return 1;
        if ("pink".equals(fc)) return 2;
        if ("yellow".equals(fc)) return 3;
        if ("white".equals(fc)) return 4;
        if ("blue".equals(fc)) return 5;
        if ("purple".equals(fc)) return 6;
        return 0;
    }

    private static int mapColorMode(String mode) {
        if ("vibrant".equals(mode)) return 1;
        if ("pastel".equals(mode)) return 2;
        if ("mono_amoled".equals(mode)) return 3;
        if ("warm_gold".equals(mode)) return 4;
        return 0;
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
