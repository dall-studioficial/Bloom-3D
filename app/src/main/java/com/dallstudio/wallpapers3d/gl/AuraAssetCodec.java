package com.dallstudio.wallpapers3d.gl;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.zip.Inflater;

/**
 * Decodes Aura3D compiled binary assets (.bin) produced at build time.
 * Format:
 *   [0..3]   Magic: "A3DB"
 *   [4]      Version: 1
 *   [5]      Type: 1 = Precompiled VBO Mesh, 2 = Texture payload
 *   [6]      Flags: bit 0 = zlib compressed
 *   [7]      Seed byte for stream masking
 *   [8..11]  Payload uncompressed size (big-endian int32)
 *   [12..N]  XOR-masked (and optionally zlib-compressed) payload
 */
public final class AuraAssetCodec {

    public static final byte[] MAGIC = new byte[]{'A', '3', 'D', 'B'};
    public static final int HEADER_SIZE = 12;
    public static final int TYPE_MESH = 1;
    public static final int TYPE_TEXTURE = 2;
    public static final int FLAG_ZLIB = 1;

    private static final byte[] KEY = new byte[]{
            (byte) 0x5A, (byte) 0xC3, (byte) 0x91, (byte) 0x4E,
            (byte) 0x2F, (byte) 0xB7, (byte) 0x68, (byte) 0xD4,
            (byte) 0x19, (byte) 0xE2, (byte) 0x7B, (byte) 0x05,
            (byte) 0xA8, (byte) 0x3C, (byte) 0xF0, (byte) 0x61,
            (byte) 0x84, (byte) 0x29, (byte) 0xD7, (byte) 0x53,
            (byte) 0xCE, (byte) 0x12, (byte) 0x9B, (byte) 0x46,
            (byte) 0x70, (byte) 0xAF, (byte) 0x35, (byte) 0xE8,
            (byte) 0x1D, (byte) 0x62, (byte) 0xB4, (byte) 0x89
    };

    private AuraAssetCodec() {}

    public static boolean hasMagic(byte[] header4) {
        return header4 != null && header4.length >= 4
                && header4[0] == MAGIC[0]
                && header4[1] == MAGIC[1]
                && header4[2] == MAGIC[2]
                && header4[3] == MAGIC[3];
    }

    public static byte[] decodePayload(InputStream in, int expectedType) throws IOException {
        byte[] all = readAllBytes(in);
        if (all.length < HEADER_SIZE || !hasMagic(all)) {
            throw new IOException("Invalid Aura binary asset header");
        }

        int version = all[4] & 0xFF;
        int type = all[5] & 0xFF;
        int flags = all[6] & 0xFF;
        int seed = all[7] & 0xFF;

        if (version != 1) {
            throw new IOException("Unsupported Aura binary version: " + version);
        }
        if (expectedType > 0 && type != expectedType) {
            throw new IOException("Unexpected Aura binary type: " + type);
        }

        int uncompressedLen = ((all[8] & 0xFF) << 24)
                | ((all[9] & 0xFF) << 16)
                | ((all[10] & 0xFF) << 8)
                | (all[11] & 0xFF);

        int bodyLen = all.length - HEADER_SIZE;
        byte[] body = new byte[bodyLen];
        for (int i = 0; i < bodyLen; i++) {
            int k = (KEY[i & 31] & 0xFF) ^ ((i * 73 + seed) & 0xFF);
            body[i] = (byte) ((all[HEADER_SIZE + i] & 0xFF) ^ k);
        }

        if ((flags & FLAG_ZLIB) != 0) {
            return inflate(body, uncompressedLen);
        }
        return body;
    }

    public static MeshData decodeMeshStream(InputStream in) throws IOException {
        byte[] payload = decodePayload(in, TYPE_MESH);
        if (payload.length < 16) {
            throw new IOException("Truncated binary mesh payload");
        }

        ByteBuffer bb = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN);
        int vertexCount = bb.getInt();
        float sizeX = bb.getFloat();
        float sizeY = bb.getFloat();
        float sizeZ = bb.getFloat();

        int floatCount = vertexCount * MeshData.FLOATS_PER_VERTEX;
        if (vertexCount < 3 || payload.length < 16 + floatCount * 4) {
            throw new IOException("Invalid binary mesh vertex count: " + vertexCount);
        }

        float[] interleaved = new float[floatCount];
        bb.asFloatBuffer().get(interleaved);
        return new MeshData(interleaved, vertexCount, sizeX, sizeY, sizeZ);
    }

    private static byte[] inflate(byte[] compressed, int expectedSize) throws IOException {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(compressed);
            ByteArrayOutputStream bos = new ByteArrayOutputStream(Math.max(1024, expectedSize));
            byte[] buf = new byte[8192];
            while (!inflater.finished()) {
                int n = inflater.inflate(buf);
                if (n > 0) {
                    bos.write(buf, 0, n);
                } else if (inflater.needsInput() || inflater.needsDictionary()) {
                    break;
                }
            }
            return bos.toByteArray();
        } catch (Exception e) {
            throw new IOException("Failed to inflate Aura binary asset", e);
        } finally {
            inflater.end();
        }
    }

    private static byte[] readAllBytes(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(16384);
        byte[] buf = new byte[8192];
        int r;
        while ((r = in.read(buf)) != -1) {
            bos.write(buf, 0, r);
        }
        return bos.toByteArray();
    }
}
