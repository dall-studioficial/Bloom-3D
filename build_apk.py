#!/usr/bin/env python3
import math
import os
import shutil
import struct
import subprocess
import sys
import zlib

PROJECT_DIR = os.path.dirname(os.path.abspath(__file__))
_REPO_SCENE_SRC = os.path.join(PROJECT_DIR, "scene-src")
SCENE_SRC_DIR = _REPO_SCENE_SRC if os.path.isdir(_REPO_SCENE_SRC) else "/storage/emulated/0/flower3D"
ASSETS_SCENE_DIR = os.path.join(PROJECT_DIR, "app", "src", "main", "assets", "scene")
DIST_DIR = os.path.join(PROJECT_DIR, "dist")
GRADLE_BIN = "/data/user/0/com.agy/files/gradle-8.11.1/bin/gradle"

A3DB_MAGIC = b"A3DB"
A3DB_VERSION = 1
TYPE_MESH = 1
TYPE_TEXTURE = 2
FLAG_ZLIB = 1

KEY = bytes([
    0x5A, 0xC3, 0x91, 0x4E, 0x2F, 0xB7, 0x68, 0xD4,
    0x19, 0xE2, 0x7B, 0x05, 0xA8, 0x3C, 0xF0, 0x61,
    0x84, 0x29, 0xD7, 0x53, 0xCE, 0x12, 0x9B, 0x46,
    0x70, 0xAF, 0x35, 0xE8, 0x1D, 0x62, 0xB4, 0x89,
])


def _xor_mask(data: bytes, seed: int) -> bytes:
    out = bytearray(len(data))
    key = KEY
    for i, b in enumerate(data):
        out[i] = b ^ (key[i & 31] ^ ((i * 73 + seed) & 0xFF))
    return bytes(out)


def _write_a3db(dst_path: str, asset_type: int, payload: bytes, compress: bool, seed: int):
    flags = FLAG_ZLIB if compress else 0
    body = zlib.compress(payload, level=9) if compress else payload
    masked = _xor_mask(body, seed & 0xFF)
    header = struct.pack(">4sBBBBI", A3DB_MAGIC, A3DB_VERSION, asset_type, flags, seed & 0xFF, len(payload))
    with open(dst_path, "wb") as f:
        f.write(header)
        f.write(masked)


def _safe_float(v: float) -> float:
    return v if math.isfinite(v) else 0.0


def _resolve_idx(raw: str, count: int) -> int:
    if not raw:
        return -1
    idx = int(raw)
    if idx > 0:
        return idx - 1
    if idx < 0:
        return count + idx
    return -1


def compile_obj_to_bin(src_obj: str, dst_bin: str, seed: int, scale: float = 1.0, dy: float = 0.0, flip_v: bool = False, equirect_dome_uv: bool = False, encode_flower_groups: bool = False, post_dy: float = 0.0, white_base_groups: bool = False, uv_remap=None):
    """Pre-compiles an editable .obj into an interleaved VBO float32 .bin matching ObjParser.java."""
    keep_placement = False
    positions = []
    tex_coords = []
    normals = []
    out_verts = []
    cur_u_offset = 0.0

    with open(src_obj, "r", encoding="utf-8", errors="ignore") as f:
        for line in f:
            s = line.strip()
            if not s:
                continue
            if s.startswith("#"):
                if "aura:keep-placement" in s:
                    keep_placement = True
                continue
            if s.startswith("g ") or s.startswith("g\t"):
                if encode_flower_groups:
                    g_name = s[2:].strip().lower()
                    base_id = 0.0
                    if g_name == "flor_roja":
                        base_id = 1.0
                    elif g_name in ("flor_rosa", "capullos_rosa"):
                        base_id = 2.0
                    elif g_name == "flor_amarilla":
                        base_id = 3.0
                    elif g_name == "flor_azul":
                        base_id = 5.0
                    elif g_name == "flor_morada":
                        base_id = 6.0
                    cur_u_offset = (base_id + 10.0) if (white_base_groups and base_id > 0.0) else base_id
                continue
            if s.startswith("v ") or s.startswith("v\t"):
                parts = s.split()
                if len(parts) >= 4:
                    positions.append((
                        _safe_float(float(parts[1])) * scale,
                        _safe_float(float(parts[2])) * scale + dy,
                        _safe_float(float(parts[3])) * scale,
                    ))
            elif s.startswith("vt ") or s.startswith("vt\t"):
                parts = s.split()
                if len(parts) >= 3:
                    uu = _safe_float(float(parts[1]))
                    vv = _safe_float(float(parts[2]))
                    if flip_v:
                        vv = 1.0 - vv
                    if uv_remap is not None:
                        us0, us1, vs0, vs1, ud0, ud1, vd0, vd1 = uv_remap
                        tu = max(0.0, min(1.0, (uu - us0) / max(1e-6, us1 - us0)))
                        tv = max(0.0, min(1.0, (vv - vs0) / max(1e-6, vs1 - vs0)))
                        uu = ud0 + tu * (ud1 - ud0)
                        vv = vd0 + tv * (vd1 - vd0)
                    tex_coords.append((uu, vv))
                elif len(parts) == 2:
                    tex_coords.append((_safe_float(float(parts[1])), 1.0 if flip_v else 0.0))
            elif s.startswith("vn ") or s.startswith("vn\t"):
                parts = s.split()
                if len(parts) >= 4:
                    normals.append((
                        _safe_float(float(parts[1])),
                        _safe_float(float(parts[2])),
                        _safe_float(float(parts[3])),
                    ))
            elif s.startswith("f ") or s.startswith("f\t"):
                tokens = s.split()[1:]
                if len(tokens) < 3:
                    continue
                pos_count = len(positions)
                uv_count = len(tex_coords)
                norm_count = len(normals)
                face = []
                for tok in tokens:
                    sub = tok.split("/")
                    vi = _resolve_idx(sub[0], pos_count)
                    vti = _resolve_idx(sub[1], uv_count) if len(sub) > 1 else -1
                    vni = _resolve_idx(sub[2], norm_count) if len(sub) > 2 else -1
                    face.append((vi, vti, vni))

                for i in range(1, len(face) - 1):
                    v0, vt0, vn0 = face[0]
                    v1, vt1, vn1 = face[i]
                    v2, vt2, vn2 = face[i + 1]
                    if not (0 <= v0 < pos_count and 0 <= v1 < pos_count and 0 <= v2 < pos_count):
                        continue
                    p0 = positions[v0]
                    p1 = positions[v1]
                    p2 = positions[v2]

                    fnx, fny, fnz = 0.0, 1.0, 0.0
                    if not (0 <= vn0 < norm_count and 0 <= vn1 < norm_count and 0 <= vn2 < norm_count):
                        ux, uy, uz = p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]
                        vx, vy, vz = p2[0] - p0[0], p2[1] - p0[1], p2[2] - p0[2]
                        fnx = uy * vz - uz * vy
                        fny = uz * vx - ux * vz
                        fnz = ux * vy - uy * vx
                        ln = math.sqrt(fnx * fnx + fny * fny + fnz * fnz)
                        if ln > 1e-7:
                            fnx /= ln
                            fny /= ln
                            fnz /= ln
                        else:
                            fnx, fny, fnz = 0.0, 1.0, 0.0

                    # Precompute unwrapped equirectangular U per triangle so 0/1 seam never tears
                    tri_u = None
                    if equirect_dome_uv:
                        raw_us = [math.atan2(p[0], p[2]) / (2.0 * math.pi) + 0.5 for p in (p0, p1, p2)]
                        if max(raw_us) - min(raw_us) > 0.5:
                            raw_us = [(u + 1.0 if u < 0.5 else u) for u in raw_us]
                        tri_u = raw_us

                    for k_idx, (p, vti, vni) in enumerate(((p0, vt0, vn0), (p1, vt1, vn1), (p2, vt2, vn2))):
                        if 0 <= vni < norm_count:
                            nx, ny, nz = normals[vni]
                            ln = math.sqrt(nx * nx + ny * ny + nz * nz)
                            if ln > 1e-7:
                                nx, ny, nz = nx / ln, ny / ln, nz / ln
                            else:
                                nx, ny, nz = fnx, fny, fnz
                        else:
                            nx, ny, nz = fnx, fny, fnz

                        if 0 <= vti < uv_count:
                            u, v = tex_coords[vti]
                            u += cur_u_offset
                        else:
                            u, v = 0.0, 0.0

                        if equirect_dome_uv:
                            u = tri_u[k_idx]
                            horiz = math.hypot(p[0], p[2])
                            elev = math.atan2(p[1], max(1e-5, horiz))
                            if elev >= 0.0:
                                v = 0.62 * (1.0 - elev / (math.pi * 0.5))
                            else:
                                v = 0.62 + min(0.28, (-elev / 0.35) * 0.22)
                            v = max(0.002, min(0.998, v))

                        out_verts.extend((p[0], p[1], p[2], nx, ny, nz, u, v))

    total_vertices = len(out_verts) // 8
    if total_vertices < 3:
        raise RuntimeError(f"Empty OBJ mesh: {src_obj}")

    min_x = min_y = min_z = float("inf")
    max_x = max_y = max_z = float("-inf")
    for idx in range(0, len(out_verts), 8):
        x, y, z = out_verts[idx], out_verts[idx + 1], out_verts[idx + 2]
        if x < min_x: min_x = x
        if x > max_x: max_x = x
        if y < min_y: min_y = y
        if y > max_y: max_y = y
        if z < min_z: min_z = z
        if z > max_z: max_z = z

    raw_sx = max(1e-4, max_x - min_x)
    raw_sy = max(1e-4, max_y - min_y)
    raw_sz = max(1e-4, max_z - min_z)
    raw_max = max(raw_sx, raw_sy, raw_sz)
    norm_scale = (1.0 / raw_max) if (raw_max > 6.0 or raw_max < 0.12) else 1.0

    if keep_placement:
        size_x = raw_sx
        size_y = max(1e-4, max_y)
        size_z = raw_sz
    else:
        cx = (min_x + max_x) * 0.5
        cz = (min_z + max_z) * 0.5
        for idx in range(0, len(out_verts), 8):
            out_verts[idx] = (out_verts[idx] - cx) * norm_scale
            out_verts[idx + 1] = (out_verts[idx + 1] - min_y) * norm_scale + post_dy
            out_verts[idx + 2] = (out_verts[idx + 2] - cz) * norm_scale
        size_x = raw_sx * norm_scale
        size_y = raw_sy * norm_scale + post_dy
        size_z = raw_sz * norm_scale

    payload = bytearray(struct.pack("<ifff", total_vertices, size_x, size_y, size_z))
    payload.extend(struct.pack(f"<{len(out_verts)}f", *out_verts))
    _write_a3db(dst_bin, TYPE_MESH, bytes(payload), compress=True, seed=seed)
    print(f"  Compiled mesh: {os.path.basename(src_obj)} -> {os.path.basename(dst_bin)} "
          f"({total_vertices} verts, {os.path.getsize(dst_bin)} bytes)")


def compile_procedural_dome_bin(dst_bin: str, seed: int, segs: int = 64, rings: int = 24):
    """Generates a smooth 64x24 hemisphere + below-horizon skirt for zero-polygonal-chord procedural sky rendering."""
    radius = 3.96
    floor_y = -0.015
    skirt_y = -0.28
    dome_h = 3.96
    out_verts = []

    def ring_point(r_idx: int, s_idx: int):
        ang = (2.0 * math.pi * s_idx) / segs
        ca, sa = math.cos(ang), math.sin(ang)
        if r_idx == 0:
            return (radius * ca, skirt_y, radius * sa, -ca, 0.0, -sa, s_idx / segs, 1.0)
        elev = ((r_idx - 1) / (rings - 1)) * (math.pi * 0.5)
        ce, se = math.cos(elev), math.sin(elev)
        x = radius * ce * ca
        y = floor_y + dome_h * se
        z = radius * ce * sa
        return (x, y, z, -ce * ca, -se, -ce * sa, s_idx / segs, 1.0 - (r_idx - 1) / (rings - 1))

    for r_idx in range(rings):
        for s_idx in range(segs):
            v00 = ring_point(r_idx, s_idx)
            v10 = ring_point(r_idx, s_idx + 1)
            v01 = ring_point(r_idx + 1, s_idx)
            v11 = ring_point(r_idx + 1, s_idx + 1)
            out_verts.extend(v00)
            out_verts.extend(v10)
            out_verts.extend(v11)
            out_verts.extend(v00)
            out_verts.extend(v11)
            out_verts.extend(v01)

    total_vertices = len(out_verts) // 8
    # Preserve exact legacy dome framing dimensions (7.8212 x 3.5496 x 7.8212) so camera radius/zoom stay unchanged
    payload = bytearray(struct.pack("<ifff", total_vertices, 7.8212, 3.5496, 7.8212))
    payload.extend(struct.pack(f"<{len(out_verts)}f", *out_verts))
    _write_a3db(dst_bin, TYPE_MESH, bytes(payload), compress=True, seed=seed)
    print(f"  Compiled procedural sky dome -> {os.path.basename(dst_bin)} "
          f"({total_vertices} verts, {os.path.getsize(dst_bin)} bytes)")


def compile_scattered_clump_bin(src_obj: str, dst_bin: str, seed: int):
    """Scatters 16 small wildflower clumps organically across the mossy floor (avoiding center flower & mushrooms)."""
    positions, tex_coords, normals = [], [], []
    base_tris = []
    with open(src_obj, "r", encoding="utf-8", errors="ignore") as f:
        for line in f:
            s = line.strip()
            if s.startswith("v "):
                p = s.split()
                positions.append((float(p[1]), float(p[2]), float(p[3])))
            elif s.startswith("vt "):
                p = s.split()
                tex_coords.append((float(p[1]), 1.0 - float(p[2])))
            elif s.startswith("vn "):
                p = s.split()
                normals.append((float(p[1]), float(p[2]), float(p[3])))
            elif s.startswith("f "):
                toks = s.split()[1:]
                pts = []
                for tok in toks:
                    sub = tok.split("/")
                    vi = _resolve_idx(sub[0], len(positions))
                    vti = _resolve_idx(sub[1], len(tex_coords)) if len(sub) > 1 else -1
                    vni = _resolve_idx(sub[2], len(normals)) if len(sub) > 2 else -1
                    pts.append((vi, vti, vni))
                for i in range(1, len(pts) - 1):
                    base_tris.append((pts[0], pts[i], pts[i + 1]))

    if not positions or not base_tris:
        raise RuntimeError(f"Empty clump OBJ: {src_obj}")

    cx0 = (min(p[0] for p in positions) + max(p[0] for p in positions)) * 0.5
    cz0 = (min(p[2] for p in positions) + max(p[2] for p in positions)) * 0.5
    min_y0 = min(p[1] for p in positions)

    # 6 mushroom cluster centers to avoid
    mushrooms = [(-0.391, 0.335), (-0.184, 0.463), (0.228, 0.434), (0.455, 0.274), (-0.423, -0.224), (0.348, -0.353)]

    placements = []
    idx_try = 0
    while len(placements) < 16 and idx_try < 200:
        ang = idx_try * 2.39996323 + 0.41
        t = len(placements) / 15.0
        rad = 0.38 + 1.15 * (t ** 0.85)
        px, pz = rad * math.cos(ang), rad * math.sin(ang)
        idx_try += 1
        if any(math.hypot(px - mx, pz - mz) < 0.20 for mx, mz in mushrooms):
            continue
        sc = 0.24 + 0.14 * (((len(placements) * 7 + 3) % 11) / 10.0)
        yaw = (len(placements) * 1.73) % (2.0 * math.pi)
        placements.append((px, pz, sc, yaw))

    out_verts = []
    for px, pz, sc, yaw in placements:
        cy, sy = math.cos(yaw), math.sin(yaw)
        for v0, v1, v2 in base_tris:
            p0, p1, p2 = positions[v0[0]], positions[v1[0]], positions[v2[0]]
            ux, uy, uz = p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]
            vx, vy, vz = p2[0] - p0[0], p2[1] - p0[1], p2[2] - p0[2]
            fnx, fny, fnz = uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx
            fl = math.sqrt(fnx * fnx + fny * fny + fnz * fnz)
            if fl > 1e-8:
                fnx, fny, fnz = fnx / fl, fny / fl, fnz / fl
            else:
                fnx, fny, fnz = 0.0, 1.0, 0.0

            for vi, vti, vni in (v0, v1, v2):
                lx, ly, lz = positions[vi][0] - cx0, positions[vi][1] - min_y0, positions[vi][2] - cz0
                rx = (lx * cy - lz * sy) * sc + px
                ry = ly * sc - 0.018
                rz = (lx * sy + lz * cy) * sc + pz
                nx, ny, nz = normals[vni] if (0 <= vni < len(normals)) else (fnx, fny, fnz)
                rnx, rnz = nx * cy - nz * sy, nx * sy + nz * cy
                u, v = tex_coords[vti] if (0 <= vti < len(tex_coords)) else (0.5, 0.5)
                out_verts.extend((rx, ry, rz, rnx, ny, rnz, u, v))

    total_vertices = len(out_verts) // 8
    payload = bytearray(struct.pack("<ifff", total_vertices, 3.1, 0.18, 3.1))
    payload.extend(struct.pack(f"<{len(out_verts)}f", *out_verts))
    _write_a3db(dst_bin, TYPE_MESH, bytes(payload), compress=True, seed=seed)
    print(f"  Compiled scattered clump ({len(placements)} tufts) -> {os.path.basename(dst_bin)} "
          f"({total_vertices} verts, {os.path.getsize(dst_bin)} bytes)")


def compile_texture_to_bin(src_img: str, dst_bin: str, seed: int):
    with open(src_img, "rb") as f:
        raw = f.read()
    _write_a3db(dst_bin, TYPE_TEXTURE, raw, compress=False, seed=seed)
    print(f"  Packed texture: {os.path.basename(src_img)} -> {os.path.basename(dst_bin)} "
          f"({os.path.getsize(dst_bin)} bytes)")


def sync_and_pack_binary_assets():
    if not os.path.isdir(SCENE_SRC_DIR):
        print(f"ℹ️ {SCENE_SRC_DIR} not found; keeping existing compiled .bin assets in {ASSETS_SCENE_DIR}")
        return

    print("=== 1. Compiling editable 3D scene (.obj/.jpg) into binary .bin assets ===")
    if os.path.exists(ASSETS_SCENE_DIR):
        shutil.rmtree(ASSETS_SCENE_DIR)
    os.makedirs(ASSETS_SCENE_DIR, exist_ok=True)

    # Smooth 64x24 procedural sky dome mesh (rendered 100% procedurally in GLSL — no tex_domo.bin needed!)
    compile_procedural_dome_bin(os.path.join(ASSETS_SCENE_DIR, "domo.bin"), 0x11)

    mesh_map = [
        ("suelo.obj", "suelo.bin", 0x22, 1.0, 0.0, False),
        ("flores.obj", "flores.bin", 0x33, 1.015, -0.025, True),
        ("hongos.obj", "hongos.bin", 0x44, 1.0, 0.0, False),
    ]
    for src_name, dst_name, seed, sc, dy_off, enc_groups in mesh_map:
        src = os.path.join(SCENE_SRC_DIR, src_name)
        if not os.path.exists(src):
            raise FileNotFoundError(f"Missing required editable mesh: {src}")
        compile_obj_to_bin(src, os.path.join(ASSETS_SCENE_DIR, dst_name), seed, scale=sc, dy=dy_off, encode_flower_groups=enc_groups)

    tex_map = [
        ("flores.png", "tex_flower.bin", 0x55),
        ("suelo.jpg", "tex_suelo.bin", 0x66),
        ("hongos.png", "tex_hongos.bin", 0x77),
    ]
    for src_name, dst_name, seed in tex_map:
        src = os.path.join(SCENE_SRC_DIR, src_name)
        if not os.path.exists(src):
            raise FileNotFoundError(f"Missing required editable texture: {src}")
        compile_texture_to_bin(src, os.path.join(ASSETS_SCENE_DIR, dst_name), seed)

    # Standalone 3D Moss Cushions & Curved Grass Tuft Crown (musgo.obj + musgo.png)
    musgo_obj = os.path.join(SCENE_SRC_DIR, "musgo.obj")
    musgo_tex = os.path.join(SCENE_SRC_DIR, "musgo.png")
    if os.path.exists(musgo_obj) and os.path.exists(musgo_tex):
        print("=== 1a. Compiling Musgo 3D into binary .bin assets ===")
        compile_obj_to_bin(musgo_obj, os.path.join(ASSETS_SCENE_DIR, "musgo.bin"), 0x88, scale=1.0, dy=0.0, flip_v=True)
        compile_texture_to_bin(musgo_tex, os.path.join(ASSETS_SCENE_DIR, "tex_musgo.bin"), 0x89)

    # Scattered small wildflower clumps across the mossy ground (Flower_2_Clump.obj + Flowers.png)
    clump_obj = os.path.join(SCENE_SRC_DIR, "Flower_2_Clump.obj")
    clump_tex = os.path.join(SCENE_SRC_DIR, "Flowers.png")
    if os.path.exists(clump_obj) and os.path.exists(clump_tex):
        print("=== 1a2. Compiling scattered Flower_2_Clump into binary .bin assets ===")
        compile_scattered_clump_bin(clump_obj, os.path.join(ASSETS_SCENE_DIR, "clump.bin"), 0x8A)
        compile_texture_to_bin(clump_tex, os.path.join(ASSETS_SCENE_DIR, "tex_clump.bin"), 0x8B)

    # Custom 3D Rose (unified rosa.obj + rosa.png, exact Y=[-0.022, 0.906])
    print("=== 1b. Compiling Rosa 3D into binary .bin assets ===")
    rosa_obj = os.path.join(SCENE_SRC_DIR, "rosa.obj")
    rosa_tex = os.path.join(SCENE_SRC_DIR, "rosa.png")
    if not (os.path.exists(rosa_obj) and os.path.exists(rosa_tex)):
        raise FileNotFoundError(f"Missing required rose assets: {rosa_obj} / {rosa_tex}")
    compile_obj_to_bin(rosa_obj, os.path.join(ASSETS_SCENE_DIR, "rose_petals.bin"), 0xAA, scale=1.0, dy=0.0)
    compile_texture_to_bin(rosa_tex, os.path.join(ASSETS_SCENE_DIR, "tex_rose_petal.bin"), 0xDD)

    # Tulipán 3D (matched to exact ~0.907 top height, planted firmly at y=-0.020, Multicolor per tulip)
    tulip_obj = os.path.join(SCENE_SRC_DIR, "tulipan.obj")
    tulip_tex = os.path.join(SCENE_SRC_DIR, "tulipan.png")
    if os.path.exists(tulip_obj) and os.path.exists(tulip_tex):
        print("=== 1c. Compiling Tulipán 3D into binary .bin assets ===")
        compile_obj_to_bin(tulip_obj, os.path.join(ASSETS_SCENE_DIR, "tulipan.bin"), 0xEE, scale=0.1555, dy=-0.020, flip_v=True, encode_flower_groups=True)
        compile_texture_to_bin(tulip_tex, os.path.join(ASSETS_SCENE_DIR, "tex_tulipan.bin"), 0xF1)

    # Lirios 3D (matched to exact ~0.906 top height, planted firmly at y=-0.020, Multicolor per flower)
    lirios_obj = os.path.join(SCENE_SRC_DIR, "lirios.obj")
    lirios_tex = os.path.join(SCENE_SRC_DIR, "lirios.png")
    if os.path.exists(lirios_obj) and os.path.exists(lirios_tex):
        print("=== 1d. Compiling Lirios 3D into binary .bin assets ===")
        compile_obj_to_bin(lirios_obj, os.path.join(ASSETS_SCENE_DIR, "lirios.bin"), 0xF2, scale=0.9557, flip_v=True, post_dy=-0.020, encode_flower_groups=True, white_base_groups=True)
        compile_texture_to_bin(lirios_tex, os.path.join(ASSETS_SCENE_DIR, "tex_lirios.bin"), 0xF3)

    # Orquídeas 3D (matched to exact ~0.906 top height, planted firmly at y=-0.020, Multicolor per flower)
    orq_obj = os.path.join(SCENE_SRC_DIR, "orquidea.obj")
    orq_tex = os.path.join(SCENE_SRC_DIR, "orquidea.png")
    if os.path.exists(orq_obj) and os.path.exists(orq_tex):
        print("=== 1e. Compiling Orquídeas 3D into binary .bin assets ===")
        compile_obj_to_bin(orq_obj, os.path.join(ASSETS_SCENE_DIR, "orquidea.bin"), 0xF4, scale=1.052, flip_v=True, post_dy=-0.036, encode_flower_groups=True, white_base_groups=True)
        compile_texture_to_bin(orq_tex, os.path.join(ASSETS_SCENE_DIR, "tex_orquidea.bin"), 0xF5)


def main():
    is_aab = "--aab" in sys.argv
    build_mode = "debug" if ("--debug" in sys.argv and not is_aab) else "release"
    if is_aab:
        task = "bundleRelease"
    else:
        task = "assembleDebug" if build_mode == "debug" else "assembleRelease"

    sync_and_pack_binary_assets()
    if "--assets-only" in sys.argv:
        return
    os.makedirs(DIST_DIR, exist_ok=True)

    gradlew = os.path.join(PROJECT_DIR, "gradlew")
    gradle_cmd = ["bash", gradlew] if os.path.exists(gradlew) else ["bash", GRADLE_BIN]

    env = os.environ.copy()
    env["GRADLE_USER_HOME"] = "/data/user/0/com.agy/files/.gradle"
    env["GRADLE_OPTS"] = (
        "-Dorg.gradle.native=false "
        "-Duser.home=/data/user/0/com.agy/files "
        "-Djava.io.tmpdir=/data/user/0/com.agy/files/usr/tmp"
    )
    os.makedirs("/data/user/0/com.agy/files/usr/tmp", exist_ok=True)

    print(f"\n=== 2. Building Jetpack Compose + Material 3 ({task}) ===")
    res = subprocess.run(gradle_cmd + [task, "--no-daemon"], cwd=PROJECT_DIR, env=env)
    if res.returncode != 0:
        raise RuntimeError(f"Gradle build failed ({res.returncode})")

    if is_aab:
        built_out = os.path.join(PROJECT_DIR, "app", "build", "outputs", "bundle", "release", "app-release.aab")
        final_out = os.path.join(DIST_DIR, "Aura3D-LiveWallpaper.aab")
        dl_name = "Aura3D-LiveWallpaper.aab"
    else:
        apk_name = "app-debug.apk" if build_mode == "debug" else "app-release.apk"
        built_out = os.path.join(PROJECT_DIR, "app", "build", "outputs", "apk", build_mode, apk_name)
        final_out = os.path.join(DIST_DIR, "Aura3D-LiveWallpaper.apk")
        dl_name = "Aura3D-LiveWallpaper.apk"

    if not os.path.exists(built_out):
        raise FileNotFoundError(f"Expected Gradle output not found: {built_out}")

    shutil.copyfile(built_out, final_out)
    size_mb = os.path.getsize(final_out) / (1024.0 * 1024.0)
    print(f"\n✅ Built Successfully ({task}): {final_out} ({size_mb:.2f} MB)")

    shared_download = "/storage/emulated/0/Download"
    if os.path.isdir(shared_download):
        try:
            dl_target = os.path.join(shared_download, dl_name)
            shutil.copyfile(final_out, dl_target)
            os.utime(dl_target, None)
            print(f"📲 Copied to Android Downloads: {dl_target}")
        except Exception as e:
            print(f"ℹ️ Could not copy directly to /storage/emulated/0/Download: {e}")


if __name__ == "__main__":
    main()
