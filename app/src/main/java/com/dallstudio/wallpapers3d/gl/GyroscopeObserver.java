package com.dallstudio.wallpapers3d.gl;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/**
 * Handles smooth 3D motion parallax by listening to gyroscope or accelerometer sensors.
 * Uses exponential smoothing (low-pass filtering) to prevent jitter and maintain 60 FPS performance.
 */
public class GyroscopeObserver implements SensorEventListener {

    private final SensorManager sensorManager;
    private final Sensor sensor;
    private boolean isRegistered = false;

    private float targetPitchDeg = 0f;
    private float targetYawDeg = 0f;
    private float currentPitchDeg = 0f;
    private float currentYawDeg = 0f;

    public GyroscopeObserver(Context context) {
        sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        Sensor rotSensor = null;
        if (sensorManager != null) {
            rotSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
            if (rotSensor == null) {
                rotSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            }
        }
        sensor = rotSensor;
    }

    public synchronized void start() {
        if (!isRegistered && sensorManager != null && sensor != null) {
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
            isRegistered = true;
        }
    }

    public synchronized void stop() {
        if (isRegistered && sensorManager != null) {
            sensorManager.unregisterListener(this);
            isRegistered = false;
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || event.values == null) return;

        float rawPitch = 0f;
        float rawRoll = 0f;

        if (event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
            float[] rotationMatrix = new float[9];
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
            float[] orientation = new float[3];
            SensorManager.getOrientation(rotationMatrix, orientation);
            rawPitch = (float) Math.toDegrees(orientation[1]);
            rawRoll = (float) Math.toDegrees(orientation[2]);
        } else if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            float ax = event.values[0];
            float ay = event.values[1];
            float az = event.values[2];
            rawPitch = (float) Math.toDegrees(Math.atan2(ay, Math.sqrt(ax * ax + az * az)));
            rawRoll = (float) Math.toDegrees(Math.atan2(-ax, az));
        }

        // Clamp pitch (-30..30 deg) and roll (-35..35 deg) for realistic parallax
        float clampedPitch = Math.max(-30f, Math.min(30f, rawPitch - 35f));
        float clampedRoll = Math.max(-35f, Math.min(35f, rawRoll));

        synchronized (this) {
            this.targetPitchDeg = clampedPitch * 0.22f;
            this.targetYawDeg = clampedRoll * 0.28f;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    public synchronized void update(float dtSec, float sensitivity) {
        float factor = Math.min(1.0f, dtSec * 7.5f);
        currentPitchDeg += (targetPitchDeg * sensitivity - currentPitchDeg) * factor;
        currentYawDeg += (targetYawDeg * sensitivity - currentYawDeg) * factor;
    }

    public synchronized float getGyroPitchDeg() {
        return currentPitchDeg;
    }

    public synchronized float getGyroYawDeg() {
        return currentYawDeg;
    }
}
