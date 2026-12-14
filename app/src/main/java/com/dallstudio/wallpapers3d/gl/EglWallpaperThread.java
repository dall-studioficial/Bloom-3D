package com.dallstudio.wallpapers3d.gl;

import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.view.SurfaceHolder;

public class EglWallpaperThread extends Thread {

    private final Object lock = new Object();
    private final SurfaceHolder surfaceHolder;
    private final SceneRenderer renderer;

    private boolean running = true;
    private boolean visible = false;
    private boolean sizeChanged = true;
    private int width = 1;
    private int height = 1;

    private EGLDisplay eglDisplay = EGL14.EGL_NO_DISPLAY;
    private EGLContext eglContext = EGL14.EGL_NO_CONTEXT;
    private EGLSurface eglSurface = EGL14.EGL_NO_SURFACE;

    public EglWallpaperThread(SurfaceHolder holder, SceneRenderer renderer) {
        super("Aura3D-WallpaperGL");
        this.surfaceHolder = holder;
        this.renderer = renderer;
    }

    public void setVisible(boolean isVisible) {
        synchronized (lock) {
            this.visible = isVisible;
            if (isVisible) {
                renderer.notifyConfigChanged();
            }
            lock.notifyAll();
        }
    }

    public void onSurfaceResize(int w, int h) {
        synchronized (lock) {
            this.width = Math.max(1, w);
            this.height = Math.max(1, h);
            this.sizeChanged = true;
            lock.notifyAll();
        }
    }

    public void requestExitAndWait() {
        synchronized (lock) {
            running = false;
            lock.notifyAll();
        }
        try {
            join(1500);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void run() {
        boolean contextInitialized = false;
        try {
            if (!initEgl()) {
                return;
            }
            renderer.onSurfaceCreated(null, null);
            contextInitialized = true;

            while (true) {
                int curW;
                int curH;
                boolean applyResize;

                synchronized (lock) {
                    while (running && !visible) {
                        // Zero battery / zero CPU sleep while wallpaper is hidden
                        lock.wait();
                    }
                    if (!running) break;

                    curW = width;
                    curH = height;
                    applyResize = sizeChanged;
                    sizeChanged = false;
                }

                if (applyResize) {
                    renderer.onSurfaceChanged(null, curW, curH);
                }

                renderer.onDrawFrame(null);

                if (!EGL14.eglSwapBuffers(eglDisplay, eglSurface)) {
                    int err = EGL14.eglGetError();
                    if (err == EGL14.EGL_BAD_SURFACE || err == EGL14.EGL_CONTEXT_LOST) {
                        break;
                    }
                }
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } finally {
            if (contextInitialized) {
                destroyEgl();
            } else {
                destroyEgl();
            }
        }
    }

    private boolean initEgl() {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false;

        int[] version = new int[2];
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            return false;
        }

        // Attempt 4x MSAA config first for crisp smooth edges
        EGLConfig config = chooseConfig(true);
        if (config == null) {
            config = chooseConfig(false);
        }
        if (config == null) return false;

        int[] ctxAttribs = new int[]{
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                EGL14.EGL_NONE
        };
        eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0);
        if (eglContext == null || eglContext == EGL14.EGL_NO_CONTEXT) {
            return false;
        }

        int[] surfAttribs = new int[]{EGL14.EGL_NONE};
        try {
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surfaceHolder, surfAttribs, 0);
        } catch (Exception e) {
            return false;
        }
        if (eglSurface == null || eglSurface == EGL14.EGL_NO_SURFACE) {
            return false;
        }

        return EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext);
    }

    private EGLConfig chooseConfig(boolean withMsaa) {
        int[] attribs = withMsaa ? new int[]{
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_SAMPLE_BUFFERS, 1,
                EGL14.EGL_SAMPLES, 4,
                EGL14.EGL_NONE
        } : new int[]{
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE
        };

        EGLConfig[] configs = new EGLConfig[1];
        int[] numConfigs = new int[1];
        if (EGL14.eglChooseConfig(eglDisplay, attribs, 0, configs, 0, 1, numConfigs, 0)
                && numConfigs[0] > 0) {
            return configs[0];
        }
        return null;
    }

    private void destroyEgl() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, eglSurface);
                eglSurface = EGL14.EGL_NO_SURFACE;
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext);
                eglContext = EGL14.EGL_NO_CONTEXT;
            }
            EGL14.eglTerminate(eglDisplay);
            eglDisplay = EGL14.EGL_NO_DISPLAY;
        }
    }
}
