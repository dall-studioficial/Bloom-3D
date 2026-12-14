package com.dallstudio.wallpapers3d.gl;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class ObjParser {

    private static final class FloatArray {
        float[] data;
        int size;

        FloatArray(int initialCapacity) {
            data = new float[initialCapacity];
        }

        void add(float v) {
            if (size == data.length) {
                float[] next = new float[data.length * 2];
                System.arraycopy(data, 0, next, 0, size);
                data = next;
            }
            data[size++] = v;
        }

        void add3(float a, float b, float c) {
            ensure(3);
            data[size++] = a;
            data[size++] = b;
            data[size++] = c;
        }

        void add2(float a, float b) {
            ensure(2);
            data[size++] = a;
            data[size++] = b;
        }

        void ensure(int extra) {
            if (size + extra > data.length) {
                int newCap = Math.max(data.length * 2, size + extra);
                float[] next = new float[newCap];
                System.arraycopy(data, 0, next, 0, size);
                data = next;
            }
        }
    }

    /**
     * Si el OBJ contiene este comentario, se conserva su posicion/escala originales (sin centrar,
     * apoyar en y=0 ni normalizar). Sirve para componer escenas con varios OBJ en un mismo espacio.
     */
    public static final String KEEP_PLACEMENT_MARKER = "aura:keep-placement";

    public static MeshData parse(InputStream rawStream) throws IOException {
        BufferedInputStream inputStream = new BufferedInputStream(rawStream, 32768);
        inputStream.mark(8);
        byte[] magic = new byte[4];
        int read = inputStream.read(magic);
        inputStream.reset();
        if (read == 4 && AuraAssetCodec.hasMagic(magic)) {
            return AuraAssetCodec.decodeMeshStream(inputStream);
        }

        boolean keepPlacement = false;
        FloatArray positions = new FloatArray(16384);
        FloatArray texCoords = new FloatArray(16384);
        FloatArray normals = new FloatArray(16384);
        FloatArray outVerts = new FloatArray(65536);

        int[] faceV = new int[32];
        int[] faceVt = new int[32];
        int[] faceVn = new int[32];
        float[] tmpFloats = new float[4];

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8), 32768)) {
            String line;
            while ((line = reader.readLine()) != null) {
                int len = line.length();
                int start = 0;
                while (start < len && (line.charAt(start) == ' ' || line.charAt(start) == '\t')) {
                    start++;
                }
                if (start >= len) continue;
                char c0 = line.charAt(start);
                if (c0 == '#') {
                    if (line.contains(KEEP_PLACEMENT_MARKER)) keepPlacement = true;
                    continue;
                }

                if (c0 == 'v' && start + 1 < len) {
                    char c1 = line.charAt(start + 1);
                    if (c1 == ' ' || c1 == '\t') {
                        int n = parseFloats(line, start + 2, tmpFloats, 3);
                        if (n >= 3) {
                            positions.add3(
                                    safeFloat(tmpFloats[0]),
                                    safeFloat(tmpFloats[1]),
                                    safeFloat(tmpFloats[2])
                            );
                        }
                    } else if (c1 == 't' && start + 2 < len && isSpace(line.charAt(start + 2))) {
                        int n = parseFloats(line, start + 3, tmpFloats, 2);
                        if (n >= 2) {
                            texCoords.add2(safeFloat(tmpFloats[0]), safeFloat(tmpFloats[1]));
                        } else if (n == 1) {
                            texCoords.add2(safeFloat(tmpFloats[0]), 0f);
                        }
                    } else if (c1 == 'n' && start + 2 < len && isSpace(line.charAt(start + 2))) {
                        int n = parseFloats(line, start + 3, tmpFloats, 3);
                        if (n >= 3) {
                            normals.add3(
                                    safeFloat(tmpFloats[0]),
                                    safeFloat(tmpFloats[1]),
                                    safeFloat(tmpFloats[2])
                            );
                        }
                    }
                } else if (c0 == 'f' && start + 1 < len && isSpace(line.charAt(start + 1))) {
                    int posCount = positions.size / 3;
                    int uvCount = texCoords.size / 2;
                    int normCount = normals.size / 3;

                    int fCount = parseFaceTokens(line, start + 2, posCount, uvCount, normCount,
                            faceV, faceVt, faceVn);
                    if (fCount < 3) continue;

                    // Fan triangulation for triangles, quads, and arbitrary polygons
                    for (int i = 1; i < fCount - 1; i++) {
                        int i0 = 0;
                        int i1 = i;
                        int i2 = i + 1;

                        int v0 = faceV[i0], v1 = faceV[i1], v2 = faceV[i2];
                        if (v0 < 0 || v0 >= posCount || v1 < 0 || v1 >= posCount || v2 < 0 || v2 >= posCount) {
                            continue;
                        }

                        float p0x = positions.data[v0 * 3];
                        float p0y = positions.data[v0 * 3 + 1];
                        float p0z = positions.data[v0 * 3 + 2];

                        float p1x = positions.data[v1 * 3];
                        float p1y = positions.data[v1 * 3 + 1];
                        float p1z = positions.data[v1 * 3 + 2];

                        float p2x = positions.data[v2 * 3];
                        float p2y = positions.data[v2 * 3 + 1];
                        float p2z = positions.data[v2 * 3 + 2];

                        // Fallback geometric face normal if OBJ omits vertex normals
                        float fnx = 0f, fny = 1f, fnz = 0f;
                        int vn0 = faceVn[i0], vn1 = faceVn[i1], vn2 = faceVn[i2];
                        if (vn0 < 0 || vn1 < 0 || vn2 < 0 || vn0 >= normCount || vn1 >= normCount || vn2 >= normCount) {
                            float ux = p1x - p0x, uy = p1y - p0y, uz = p1z - p0z;
                            float vx = p2x - p0x, vy = p2y - p0y, vz = p2z - p0z;
                            fnx = uy * vz - uz * vy;
                            fny = uz * vx - ux * vz;
                            fnz = ux * vy - uy * vx;
                            float lenN = (float) Math.sqrt(fnx * fnx + fny * fny + fnz * fnz);
                            if (lenN > 1e-7f) {
                                fnx /= lenN;
                                fny /= lenN;
                                fnz /= lenN;
                            } else {
                                fnx = 0f; fny = 1f; fnz = 0f;
                            }
                        }

                        emitVertex(outVerts, p0x, p0y, p0z, faceVt[i0], faceVn[i0],
                                texCoords, uvCount, normals, normCount, fnx, fny, fnz);
                        emitVertex(outVerts, p1x, p1y, p1z, faceVt[i1], faceVn[i1],
                                texCoords, uvCount, normals, normCount, fnx, fny, fnz);
                        emitVertex(outVerts, p2x, p2y, p2z, faceVt[i2], faceVn[i2],
                                texCoords, uvCount, normals, normCount, fnx, fny, fnz);
                    }
                }
            }
        }

        int totalVertices = outVerts.size / MeshData.FLOATS_PER_VERTEX;
        if (totalVertices < 3) {
            throw new IOException("Empty OBJ mesh");
        }

        // Compute bounding box of emitted triangles
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;

        float[] buf = outVerts.data;
        int limit = totalVertices * MeshData.FLOATS_PER_VERTEX;
        for (int i = 0; i < limit; i += MeshData.FLOATS_PER_VERTEX) {
            float x = buf[i];
            float y = buf[i + 1];
            float z = buf[i + 2];
            if (x < minX) minX = x;
            if (x > maxX) maxX = x;
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
            if (z < minZ) minZ = z;
            if (z > maxZ) maxZ = z;
        }

        if (!Float.isFinite(minX) || !Float.isFinite(maxX)) {
            minX = -0.5f; maxX = 0.5f;
            minY = 0f; maxY = 1f;
            minZ = -0.5f; maxZ = 0.5f;
        }

        float centerX = (minX + maxX) * 0.5f;
        float centerZ = (minZ + maxZ) * 0.5f;
        float rawSizeX = Math.max(1e-4f, maxX - minX);
        float rawSizeY = Math.max(1e-4f, maxY - minY);
        float rawSizeZ = Math.max(1e-4f, maxZ - minZ);
        float rawMaxDim = Math.max(rawSizeX, Math.max(rawSizeY, rawSizeZ));

        // Smart scale normalization:
        // Standard meter/decimeter models (0.15 .. 6.0 units, like flower.obj) keep relative proportions,
        // while extreme millimeter CAD models (e.g. 250 units) or microscopic exports auto-fit to 1.0 unit!
        float normScale = 1.0f;
        if (rawMaxDim > 6.0f || rawMaxDim < 0.12f) {
            normScale = 1.0f / rawMaxDim;
        }

        if (keepPlacement) {
            // Escena compuesta: sin centrar, sin apoyar en y=0 y sin normalizar escala.
            // sizeY es la altura maxima sobre y=0 (usada para encuadrar la camara).
            float[] kept = new float[limit];
            System.arraycopy(buf, 0, kept, 0, limit);
            return new MeshData(kept, totalVertices, rawSizeX, Math.max(1e-4f, maxY), rawSizeZ);
        }

        // Center horizontally at (0, 0) and ground base on Y = 0
        for (int i = 0; i < limit; i += MeshData.FLOATS_PER_VERTEX) {
            buf[i] = (buf[i] - centerX) * normScale;
            buf[i + 1] = (buf[i + 1] - minY) * normScale;
            buf[i + 2] = (buf[i + 2] - centerZ) * normScale;
        }

        float[] trimmed = new float[limit];
        System.arraycopy(buf, 0, trimmed, 0, limit);

        return new MeshData(
                trimmed,
                totalVertices,
                rawSizeX * normScale,
                rawSizeY * normScale,
                rawSizeZ * normScale
        );
    }

    private static void emitVertex(FloatArray out, float px, float py, float pz,
                                   int vtIdx, int vnIdx,
                                   FloatArray uvs, int uvCount,
                                   FloatArray norms, int normCount,
                                   float fnx, float fny, float fnz) {
        out.ensure(8);
        out.data[out.size++] = px;
        out.data[out.size++] = py;
        out.data[out.size++] = pz;

        if (vnIdx >= 0 && vnIdx < normCount) {
            float nx = norms.data[vnIdx * 3];
            float ny = norms.data[vnIdx * 3 + 1];
            float nz = norms.data[vnIdx * 3 + 2];
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len > 1e-7f) {
                out.data[out.size++] = nx / len;
                out.data[out.size++] = ny / len;
                out.data[out.size++] = nz / len;
            } else {
                out.data[out.size++] = fnx;
                out.data[out.size++] = fny;
                out.data[out.size++] = fnz;
            }
        } else {
            out.data[out.size++] = fnx;
            out.data[out.size++] = fny;
            out.data[out.size++] = fnz;
        }

        if (vtIdx >= 0 && vtIdx < uvCount) {
            out.data[out.size++] = uvs.data[vtIdx * 2];
            out.data[out.size++] = uvs.data[vtIdx * 2 + 1];
        } else {
            out.data[out.size++] = 0f;
            out.data[out.size++] = 0f;
        }
    }

    private static boolean isSpace(char c) {
        return c == ' ' || c == '\t' || c == '\r';
    }

    private static float safeFloat(float v) {
        return Float.isFinite(v) ? v : 0f;
    }

    private static int parseFloats(String line, int pos, float[] out, int maxCount) {
        int len = line.length();
        int count = 0;
        while (pos < len && count < maxCount) {
            while (pos < len && isSpace(line.charAt(pos))) pos++;
            if (pos >= len || line.charAt(pos) == '#') break;
            int tokStart = pos;
            while (pos < len && !isSpace(line.charAt(pos)) && line.charAt(pos) != '#') pos++;
            try {
                out[count++] = Float.parseFloat(line.substring(tokStart, pos));
            } catch (NumberFormatException e) {
                break;
            }
        }
        return count;
    }

    private static int parseFaceTokens(String line, int pos,
                                       int posCount, int uvCount, int normCount,
                                       int[] outV, int[] outVt, int[] outVn) {
        int len = line.length();
        int count = 0;
        int maxVerts = outV.length;

        while (pos < len && count < maxVerts) {
            while (pos < len && isSpace(line.charAt(pos))) pos++;
            if (pos >= len || line.charAt(pos) == '#') break;
            int tokEnd = pos;
            while (tokEnd < len && !isSpace(line.charAt(tokEnd)) && line.charAt(tokEnd) != '#') {
                tokEnd++;
            }

            int s1 = -1;
            int s2 = -1;
            for (int k = pos; k < tokEnd; k++) {
                if (line.charAt(k) == '/') {
                    if (s1 < 0) s1 = k;
                    else {
                        s2 = k;
                        break;
                    }
                }
            }

            int vIdx;
            int vtIdx = -1;
            int vnIdx = -1;

            if (s1 < 0) {
                vIdx = resolveIndex(parseIntSlice(line, pos, tokEnd), posCount);
            } else if (s2 < 0) {
                vIdx = resolveIndex(parseIntSlice(line, pos, s1), posCount);
                if (s1 + 1 < tokEnd) {
                    vtIdx = resolveIndex(parseIntSlice(line, s1 + 1, tokEnd), uvCount);
                }
            } else {
                vIdx = resolveIndex(parseIntSlice(line, pos, s1), posCount);
                if (s1 + 1 < s2) {
                    vtIdx = resolveIndex(parseIntSlice(line, s1 + 1, s2), uvCount);
                }
                if (s2 + 1 < tokEnd) {
                    vnIdx = resolveIndex(parseIntSlice(line, s2 + 1, tokEnd), normCount);
                }
            }

            outV[count] = vIdx;
            outVt[count] = vtIdx;
            outVn[count] = vnIdx;
            count++;
            pos = tokEnd;
        }
        return count;
    }

    private static int parseIntSlice(String s, int start, int end) {
        int val = 0;
        boolean neg = false;
        int i = start;
        if (i < end && s.charAt(i) == '-') {
            neg = true;
            i++;
        } else if (i < end && s.charAt(i) == '+') {
            i++;
        }
        for (; i < end; i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') break;
            val = val * 10 + (c - '0');
        }
        return neg ? -val : val;
    }

    private static int resolveIndex(int raw, int total) {
        if (raw > 0) return raw - 1;
        if (raw < 0) return total + raw;
        return -1;
    }
}
