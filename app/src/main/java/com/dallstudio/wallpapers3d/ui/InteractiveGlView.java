package com.dallstudio.wallpapers3d.ui;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewParent;

import com.dallstudio.wallpapers3d.gl.SceneRenderer;

import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;

public class InteractiveGlView extends GLSurfaceView {

    public interface OnUserInteractionListener {
        void onUserInteracted();
    }

    private final SceneRenderer renderer;
    private final ScaleGestureDetector scaleDetector;
    private OnUserInteractionListener interactionListener;
    private boolean notifiedFirstInteraction = false;

    private float lastX = 0f;
    private float lastY = 0f;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;

    public void setOnUserInteractionListener(OnUserInteractionListener listener) {
        this.interactionListener = listener;
    }

    public InteractiveGlView(Context context, final SceneRenderer sceneRenderer) {
        super(context);
        this.renderer = sceneRenderer;

        setEGLContextClientVersion(2);
        // Multisampled 4x MSAA chooser with safe standard fallback
        setEGLConfigChooser(new EGLConfigChooser() {
            @Override
            public EGLConfig chooseConfig(EGL10 egl, EGLDisplay display) {
                int[] msaaSpec = new int[]{
                        EGL10.EGL_RED_SIZE, 8,
                        EGL10.EGL_GREEN_SIZE, 8,
                        EGL10.EGL_BLUE_SIZE, 8,
                        EGL10.EGL_ALPHA_SIZE, 8,
                        EGL10.EGL_DEPTH_SIZE, 16,
                        EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
                        EGL10.EGL_SAMPLE_BUFFERS, 1,
                        EGL10.EGL_SAMPLES, 4,
                        EGL10.EGL_NONE
                };
                EGLConfig[] configs = new EGLConfig[1];
                int[] num = new int[1];
                if (egl.eglChooseConfig(display, msaaSpec, configs, 1, num) && num[0] > 0) {
                    return configs[0];
                }

                int[] fallbackSpec = new int[]{
                        EGL10.EGL_RED_SIZE, 8,
                        EGL10.EGL_GREEN_SIZE, 8,
                        EGL10.EGL_BLUE_SIZE, 8,
                        EGL10.EGL_ALPHA_SIZE, 8,
                        EGL10.EGL_DEPTH_SIZE, 16,
                        EGL10.EGL_RENDERABLE_TYPE, 4,
                        EGL10.EGL_NONE
                };
                egl.eglChooseConfig(display, fallbackSpec, configs, 1, num);
                return configs[0];
            }
        });

        setPreserveEGLContextOnPause(true);
        setRenderer(sceneRenderer);
        setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                renderer.onPinchScale(detector.getScaleFactor());
                return true;
            }
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        ViewParent parent = getParent();
        if (parent != null) {
            parent.requestDisallowInterceptTouchEvent(true);
        }

        if (!notifiedFirstInteraction && interactionListener != null) {
            notifiedFirstInteraction = true;
            interactionListener.onUserInteracted();
        }

        scaleDetector.onTouchEvent(event);

        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                activePointerId = event.getPointerId(0);
                lastX = event.getX(0);
                lastY = event.getY(0);
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!scaleDetector.isInProgress() && event.getPointerCount() == 1) {
                    int idx = event.findPointerIndex(activePointerId);
                    if (idx >= 0) {
                        float x = event.getX(idx);
                        float y = event.getY(idx);
                        renderer.onTouchDelta(x - lastX, y - lastY);
                        lastX = x;
                        lastY = y;
                    }
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                int pIdx = event.getActionIndex();
                int pId = event.getPointerId(pIdx);
                if (pId == activePointerId) {
                    int nextIdx = (pIdx == 0) ? 1 : 0;
                    if (nextIdx < event.getPointerCount()) {
                        activePointerId = event.getPointerId(nextIdx);
                        lastX = event.getX(nextIdx);
                        lastY = event.getY(nextIdx);
                    } else {
                        activePointerId = MotionEvent.INVALID_POINTER_ID;
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                activePointerId = MotionEvent.INVALID_POINTER_ID;
                break;
            }
        }
        return true;
    }
}
