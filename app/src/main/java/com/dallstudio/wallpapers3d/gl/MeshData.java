package com.dallstudio.wallpapers3d.gl;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

public class MeshData {

    // Interleaved layout: pos(3) + normal(3) + uv(2) = 8 floats = 32 bytes
    public static final int FLOATS_PER_VERTEX = 8;
    public static final int STRIDE_BYTES = FLOATS_PER_VERTEX * 4;

    public final FloatBuffer vertexBuffer;
    public final int vertexCount;
    public final int triangleCount;

    public final float sizeX;
    public final float sizeY;
    public final float sizeZ;
    public final float maxDim;

    private int vboId = 0;

    public MeshData(float[] interleavedData, int vertexCount,
                    float sizeX, float sizeY, float sizeZ) {
        this.vertexCount = vertexCount;
        this.triangleCount = vertexCount / 3;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.maxDim = Math.max(0.05f, Math.max(sizeX, Math.max(sizeY, sizeZ)));

        ByteBuffer bb = ByteBuffer.allocateDirect(interleavedData.length * 4);
        bb.order(ByteOrder.nativeOrder());
        this.vertexBuffer = bb.asFloatBuffer();
        this.vertexBuffer.put(interleavedData);
        this.vertexBuffer.position(0);
    }

    public void uploadToGpuIfNeeded() {
        if (vboId != 0) return;
        int[] bufs = new int[1];
        GLES20.glGenBuffers(1, bufs, 0);
        vboId = bufs[0];
        if (vboId != 0) {
            vertexBuffer.position(0);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId);
            GLES20.glBufferData(
                    GLES20.GL_ARRAY_BUFFER,
                    vertexCount * STRIDE_BYTES,
                    vertexBuffer,
                    GLES20.GL_STATIC_DRAW
            );
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        }
    }

    public void invalidateGpuHandle() {
        vboId = 0;
    }

    public void releaseGpu() {
        if (vboId != 0) {
            int[] bufs = new int[]{vboId};
            GLES20.glDeleteBuffers(1, bufs, 0);
            vboId = 0;
        }
    }

    public void draw(int aPositionLoc, int aNormalLoc, int aTexCoordLoc) {
        if (vertexCount <= 0) return;
        uploadToGpuIfNeeded();

        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId);
            GLES20.glEnableVertexAttribArray(aPositionLoc);
            GLES20.glVertexAttribPointer(aPositionLoc, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 0);

            if (aNormalLoc >= 0) {
                GLES20.glEnableVertexAttribArray(aNormalLoc);
                GLES20.glVertexAttribPointer(aNormalLoc, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 3 * 4);
            }
            if (aTexCoordLoc >= 0) {
                GLES20.glEnableVertexAttribArray(aTexCoordLoc);
                GLES20.glVertexAttribPointer(aTexCoordLoc, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, 6 * 4);
            }

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount);

            GLES20.glDisableVertexAttribArray(aPositionLoc);
            if (aNormalLoc >= 0) GLES20.glDisableVertexAttribArray(aNormalLoc);
            if (aTexCoordLoc >= 0) GLES20.glDisableVertexAttribArray(aTexCoordLoc);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        } else {
            vertexBuffer.position(0);
            GLES20.glEnableVertexAttribArray(aPositionLoc);
            GLES20.glVertexAttribPointer(aPositionLoc, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, vertexBuffer);

            if (aNormalLoc >= 0) {
                vertexBuffer.position(3);
                GLES20.glEnableVertexAttribArray(aNormalLoc);
                GLES20.glVertexAttribPointer(aNormalLoc, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, vertexBuffer);
            }
            if (aTexCoordLoc >= 0) {
                vertexBuffer.position(6);
                GLES20.glEnableVertexAttribArray(aTexCoordLoc);
                GLES20.glVertexAttribPointer(aTexCoordLoc, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, vertexBuffer);
            }

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount);

            GLES20.glDisableVertexAttribArray(aPositionLoc);
            if (aNormalLoc >= 0) GLES20.glDisableVertexAttribArray(aNormalLoc);
            if (aTexCoordLoc >= 0) GLES20.glDisableVertexAttribArray(aTexCoordLoc);
        }
    }

    public static MeshData createWaterDisc(int segments, float radius) {
        int triCount = segments;
        int vCount = triCount * 3;
        float[] data = new float[vCount * FLOATS_PER_VERTEX];
        int ptr = 0;

        for (int i = 0; i < segments; i++) {
            double a0 = (2.0 * Math.PI * i) / segments;
            double a1 = (2.0 * Math.PI * (i + 1)) / segments;

            float x0 = (float) Math.cos(a0) * radius;
            float z0 = (float) Math.sin(a0) * radius;
            float u0 = (float) (0.5 + 0.5 * Math.cos(a0));
            float v0 = (float) (0.5 + 0.5 * Math.sin(a0));

            float x1 = (float) Math.cos(a1) * radius;
            float z1 = (float) Math.sin(a1) * radius;
            float u1 = (float) (0.5 + 0.5 * Math.cos(a1));
            float v1 = (float) (0.5 + 0.5 * Math.sin(a1));

            // Center vertex
            data[ptr++] = 0f; data[ptr++] = 0f; data[ptr++] = 0f;
            data[ptr++] = 0f; data[ptr++] = 1f; data[ptr++] = 0f;
            data[ptr++] = 0.5f; data[ptr++] = 0.5f;

            // Edge 1 (CCW looking from top)
            data[ptr++] = x1; data[ptr++] = 0f; data[ptr++] = z1;
            data[ptr++] = 0f; data[ptr++] = 1f; data[ptr++] = 0f;
            data[ptr++] = u1; data[ptr++] = v1;

            // Edge 0
            data[ptr++] = x0; data[ptr++] = 0f; data[ptr++] = z0;
            data[ptr++] = 0f; data[ptr++] = 1f; data[ptr++] = 0f;
            data[ptr++] = u0; data[ptr++] = v0;
        }
        return new MeshData(data, vCount, radius * 2f, 0.01f, radius * 2f);
    }

    public static MeshData createFullscreenQuad() {
        float[] data = new float[]{
                -1f, -1f, 0f,  0f, 0f, 1f,  0f, 0f,
                 1f, -1f, 0f,  0f, 0f, 1f,  1f, 0f,
                 1f,  1f, 0f,  0f, 0f, 1f,  1f, 1f,

                -1f, -1f, 0f,  0f, 0f, 1f,  0f, 0f,
                 1f,  1f, 0f,  0f, 0f, 1f,  1f, 1f,
                -1f,  1f, 0f,  0f, 0f, 1f,  0f, 1f
        };
        return new MeshData(data, 6, 2f, 2f, 0.01f);
    }
}
