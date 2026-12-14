package com.dallstudio.wallpapers3d.service;

import android.graphics.Rect;
import android.service.wallpaper.WallpaperService;
import android.view.MotionEvent;
import android.view.SurfaceHolder;

import com.dallstudio.wallpapers3d.gl.EglWallpaperThread;
import com.dallstudio.wallpapers3d.gl.SceneRenderer;

public class LiveWallpaperService extends WallpaperService {

    @Override
    public Engine onCreateEngine() {
        return new Aura3DEngine();
    }

    private class Aura3DEngine extends Engine {

        private SceneRenderer renderer;
        private EglWallpaperThread glThread;

        private float lastTouchX = 0f;
        private float lastTouchY = 0f;
        private int activePointerId = MotionEvent.INVALID_POINTER_ID;
        private android.view.ScaleGestureDetector pinchDetector;

        @Override
        public void onCreate(SurfaceHolder surfaceHolder) {
            super.onCreate(surfaceHolder);
            setTouchEventsEnabled(true);
            setOffsetNotificationsEnabled(true);
            renderer = new SceneRenderer(getApplicationContext());
        }

        @Override
        public void onSurfaceCreated(SurfaceHolder holder) {
            super.onSurfaceCreated(holder);
            stopGlThread();
            glThread = new EglWallpaperThread(holder, renderer);
            Rect frame = holder.getSurfaceFrame();
            if (frame != null && frame.width() > 0 && frame.height() > 0) {
                glThread.onSurfaceResize(frame.width(), frame.height());
            }
            glThread.setVisible(isVisible());
            glThread.start();
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            if (glThread != null) {
                glThread.onSurfaceResize(width, height);
            }
        }

        @Override
        public void onVisibilityChanged(boolean visible) {
            super.onVisibilityChanged(visible);
            if (glThread != null) {
                glThread.setVisible(visible);
            }
        }

        @Override
        public void onOffsetsChanged(float xOffset, float yOffset,
                                     float xOffsetStep, float yOffsetStep,
                                     int xPixelOffset, int yPixelOffset) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset);
            if (renderer != null) {
                renderer.onLauncherOffset(xOffset);
            }
        }

        @Override
        public void onTouchEvent(MotionEvent event) {
            super.onTouchEvent(event);
            if (renderer == null || event == null) return;

            if (pinchDetector == null) {
                pinchDetector = new android.view.ScaleGestureDetector(getApplicationContext(),
                        new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                            @Override
                            public boolean onScale(android.view.ScaleGestureDetector d) {
                                if (renderer != null && com.dallstudio.wallpapers3d.model.SceneRepository
                                        .getConfig(getApplicationContext()).wallpaperPinchZoom) {
                                    renderer.onPinchScale(d.getScaleFactor());
                                }
                                return true;
                            }
                        });
            }
            pinchDetector.onTouchEvent(event);
            if (event.getPointerCount() > 1) {
                lastTouchX = event.getX(0);
                lastTouchY = event.getY(0);
                return;
            }

            int action = event.getActionMasked();
            switch (action) {
                case MotionEvent.ACTION_DOWN: {
                    activePointerId = event.getPointerId(0);
                    lastTouchX = event.getX(0);
                    lastTouchY = event.getY(0);
                    break;
                }
                case MotionEvent.ACTION_MOVE: {
                    int idx = event.findPointerIndex(activePointerId);
                    if (idx < 0) break;
                    float x = event.getX(idx);
                    float y = event.getY(idx);
                    float dx = x - lastTouchX;
                    float dy = y - lastTouchY;
                    lastTouchX = x;
                    lastTouchY = y;

                    // Ignore micro jitter from simple icon taps
                    if (Math.abs(dx) > 0.6f || Math.abs(dy) > 0.6f) {
                        renderer.onTouchDelta(dx, dy);
                    }
                    break;
                }
                case MotionEvent.ACTION_POINTER_UP: {
                    int pointerIdx = event.getActionIndex();
                    int pointerId = event.getPointerId(pointerIdx);
                    if (pointerId == activePointerId) {
                        int newIdx = (pointerIdx == 0) ? 1 : 0;
                        if (newIdx < event.getPointerCount()) {
                            activePointerId = event.getPointerId(newIdx);
                            lastTouchX = event.getX(newIdx);
                            lastTouchY = event.getY(newIdx);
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
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            stopGlThread();
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onDestroy() {
            stopGlThread();
            super.onDestroy();
        }

        private void stopGlThread() {
            if (glThread != null) {
                glThread.requestExitAndWait();
                glThread = null;
            }
        }
    }
}
