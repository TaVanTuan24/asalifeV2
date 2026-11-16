"""Own-work (CC0, AsaLife project) wall items built from primitives, in the Kenney frame:
width along X, front faces -Y, back (wall side) at max Y = 0, z = absolute height above floor."""
import bpy, math

def _box(name, mat, x0, x1, y0, y1, z0, z1):
    bpy.ops.mesh.primitive_cube_add(size=1)
    o = bpy.context.active_object; o.name = name
    o.scale = ((x1 - x0), (y1 - y0), (z1 - z0)); o.location = ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)
    bpy.ops.object.transform_apply(location=True, scale=True)
    o.data.materials.append(bpy.data.materials.get(mat) or bpy.data.materials.new(mat))
    return o

def _cyl(name, mat, x, y, z, r, depth, axis='Y', verts=32):
    bpy.ops.mesh.primitive_cylinder_add(vertices=verts, radius=r, depth=depth)
    o = bpy.context.active_object; o.name = name
    if axis == 'Y': o.rotation_euler = (math.radians(90), 0, 0)
    if axis == 'X': o.rotation_euler = (0, math.radians(90), 0)
    o.location = (x, y, z)
    bpy.ops.object.transform_apply(location=True, rotation=True)
    o.data.materials.append(bpy.data.materials.get(mat) or bpy.data.materials.new(mat))
    return o

def _window(width, z0, z1, curtains):
    objs = []
    t = 0.04; d = 0.06
    objs.append(_box("glass", "glass", 0.02, width - 0.02, -0.02, 0.0, z0, z1))
    for (a, b, c, e) in ((0, width, z1, z1 + t), (0, width, z0 - t, z0), (0, t, z0, z1), (width - t, width, z0, z1)):
        objs.append(_box("frame", "metalLight", a, b, -d, 0, c, e))
    objs.append(_box("mullionV", "metalLight", width / 2 - 0.012, width / 2 + 0.012, -0.04, 0, z0, z1))
    objs.append(_box("mullionH", "metalLight", 0, width, -0.04, 0, (z0 + z1) / 2 - 0.012, (z0 + z1) / 2 + 0.012))
    objs.append(_box("sill", "wood", -0.03, width + 0.03, -0.11, 0, z0 - t - 0.035, z0 - t))
    if curtains:
        objs.append(_cyl("rod", "metalDark", width / 2, -0.09, z1 + 0.09, 0.012, width + 0.16, axis='X'))
        cw = width * 0.26
        for side in (0, 1):
            xa = -0.05 if side == 0 else width + 0.05 - cw
            for k in range(4):  # pleats
                xs = xa + k * cw / 4
                o = _cyl("pleat", "carpet", xs + cw / 8, -0.10, (z0 - 0.08 + z1 + 0.09) / 2, cw / 7.5,
                         (z1 + 0.09) - (z0 - 0.08), axis='Z', verts=12)
                objs.append(o)
        objs.append(_box("valance", "carpetDarker", -0.06, width + 0.06, -0.14, -0.06, z1 + 0.02, z1 + 0.12))
    else:
        objs.append(_box("valance", "carpet", -0.02, width + 0.02, -0.10, 0, z1 + 0.0, z1 + 0.09))
        objs.append(_box("flowerbox", "carpetDarker", 0.04, width - 0.04, -0.14, -0.04, z0 - 0.12, z0 - 0.05))
        for i in range(5):
            _ = _cyl("flower", "carpetBlue" if i % 2 else "carpetDarker", 0.08 + i * (width - 0.16) / 4, -0.09,
                     z0 - 0.02, 0.035, 0.05, axis='Z', verts=10)
            objs.append(_)
    return objs

def _sph(name, mat, x, y, z, r, sx=1.0, sy=1.0, sz=1.0):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=32, ring_count=16, radius=r)
    o = bpy.context.active_object; o.name = name
    o.scale = (sx, sy, sz); o.location = (x, y, z)
    bpy.ops.object.transform_apply(location=True, scale=True)
    bpy.ops.object.shade_smooth()
    o.data.materials.append(bpy.data.materials.get(mat) or bpy.data.materials.new(mat))
    return o

def teddy():
    """Sitting teddy bear, front -Y. Replaces Kenney 'bear' (a low-poly head that read badly at iso scale)."""
    o = [_sph("body", "fur", 0, 0, 0.13, 0.115, 1.0, 0.9, 1.1),
         _sph("belly", "carpetWhite", 0, -0.075, 0.12, 0.065, 1.0, 0.5, 1.1),
         _sph("head", "fur", 0, -0.01, 0.31, 0.095),
         _sph("earL", "fur", -0.07, 0.0, 0.385, 0.035, 1, 0.6, 1), _sph("earR", "fur", 0.07, 0.0, 0.385, 0.035, 1, 0.6, 1),
         _sph("earLi", "carpetDarker", -0.07, -0.018, 0.385, 0.02, 1, 0.4, 1), _sph("earRi", "carpetDarker", 0.07, -0.018, 0.385, 0.02, 1, 0.4, 1),
         _sph("muzzle", "carpetWhite", 0, -0.085, 0.285, 0.04, 1.1, 0.7, 0.8),
         _sph("nose", "metalDark", 0, -0.115, 0.298, 0.013),
         _sph("eyeL", "metalDark", -0.036, -0.085, 0.33, 0.012), _sph("eyeR", "metalDark", 0.036, -0.085, 0.33, 0.012),
         _sph("armL", "fur", -0.11, -0.04, 0.16, 0.038, 1, 1, 1.4), _sph("armR", "fur", 0.11, -0.04, 0.16, 0.038, 1, 1, 1.4),
         _sph("legL", "fur", -0.06, -0.09, 0.045, 0.045, 1, 1.3, 0.9), _sph("legR", "fur", 0.06, -0.09, 0.045, 0.045, 1, 1.3, 0.9),
         _sph("bowL", "carpet", -0.035, -0.08, 0.225, 0.03, 1.2, 0.5, 0.8), _sph("bowR", "carpet", 0.035, -0.08, 0.225, 0.03, 1.2, 0.5, 0.8),
         _sph("bowK", "carpetDarker", 0, -0.095, 0.225, 0.016)]
    return o

def build(name, texdir):
    if name == "teddy":
        return teddy()
    if name == "window_curtain":
        return _window(1.0, 0.42, 1.10, True)
    if name == "window_small":
        return _window(0.46, 0.55, 1.05, False)
    if name == "door":
        objs = [_box("panel", "carpetWhite", 0.03, 0.53, -0.04, 0, 0.0, 1.06)]
        for (a, b, c, e) in ((0, 0.03, 0, 1.10), (0.53, 0.56, 0, 1.10), (0, 0.56, 1.06, 1.10)):
            objs.append(_box("frame", "woodDark", a, b, -0.06, 0, c, e))
        objs.append(_box("inset1", "wood", 0.09, 0.47, -0.05, -0.04, 0.12, 0.48))
        objs.append(_cyl("heartwin", "glass", 0.28, -0.045, 0.80, 0.11, 0.012))
        objs.append(_cyl("heartring", "wood", 0.28, -0.041, 0.80, 0.135, 0.008))
        objs.append(_cyl("knob", "metalDark", 0.47, -0.07, 0.52, 0.025, 0.05))
        return objs
    if name == "painting_sakura":
        objs = [_box("frame", "wood", 0, 0.46, -0.035, 0, 0.62, 0.98)]
        o = _box("canvas", "painting", 0.035, 0.425, -0.04, -0.034, 0.655, 0.945)
        o.data.materials.clear(); o.data.materials.append(bpy.data.materials.new("painting"))
        _uv_front(o)
        objs.append(o)
        return objs
    if name == "clock_round":
        objs = [_cyl("rim", "carpet", 0.2, -0.02, 0.88, 0.17, 0.04)]
        objs.append(_cyl("face", "carpetWhite", 0.2, -0.042, 0.88, 0.14, 0.008))
        objs.append(_box("hand_h", "metalDark", 0.195, 0.205, -0.05, -0.046, 0.88, 0.96))
        objs.append(_box("hand_m", "metalDark", 0.2, 0.31, -0.051, -0.047, 0.876, 0.884))
        for k in range(12):
            a = k * math.pi / 6
            objs.append(_cyl("tick", "carpetDarker", 0.2 + 0.115 * math.cos(a), -0.047, 0.88 + 0.115 * math.sin(a), 0.010, 0.006))
        return objs
    raise KeyError(name)

def _uv_front(o):
    """Planar UV from X/Z so a texture maps onto the front face."""
    me = o.data
    if not me.uv_layers: me.uv_layers.new()
    uv = me.uv_layers.active.data
    xs = [v.co.x for v in me.vertices]; zs = [v.co.z for v in me.vertices]
    x0, x1, z0, z1 = min(xs), max(xs), min(zs), max(zs)
    for poly in me.polygons:
        for li in poly.loop_indices:
            v = me.vertices[me.loops[li].vertex_index].co
            uv[li].uv = ((v.x - x0) / (x1 - x0), (v.z - z0) / (z1 - z0))
