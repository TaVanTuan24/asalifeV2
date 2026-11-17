"""Shared Blender setup for the AsaHome iso pipeline: ONE fixed camera, ONE light rig, ONE toon material.

Projection contract (matches ASAHOME_API_CONTRACT §3 / ARCHITECTURE §6):
  tile = 128 x 64 px (2:1 iso).  Grid +x -> Blender +X, grid +y -> Blender -Y, world origin = top vertex of tile (0,0).
  1 tile = TILE_UNITS Blender units.  Camera: orthographic, Euler(60deg, 0, 45deg).
  => screen dx = (gx - gy) * 64, dy = (gx + gy) * 32 ; 1 unit of height = PX_PER_UNIT * sin(60deg) px.
"""
import math, bpy, mathutils

TILE_UNITS = 0.6
TILE_W = 128
PX_PER_UNIT = (TILE_W / 2) / (TILE_UNITS * math.sqrt(0.5))   # 150.85 px per unit along X at 1x
PX_PER_UNIT_Z = PX_PER_UNIT * math.sin(math.radians(60))       # 130.64 px per unit of height
CANVAS = 512                     # final 1x canvas
SS = 2                           # supersampling factor
CAM_TARGET = mathutils.Vector((0.6, -0.6, 0.45))

def srgb_to_lin(c):
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4

def hex_lin(h):
    h = h.lstrip('#')
    return tuple(srgb_to_lin(int(h[i:i + 2], 16) / 255) for i in (0, 2, 4)) + (1.0,)

def setup_scene(outline_hex="#6E5A6B", freestyle=True):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    sc = bpy.context.scene
    sc.render.engine = 'BLENDER_EEVEE_NEXT'
    sc.render.resolution_x = sc.render.resolution_y = CANVAS * SS
    sc.render.film_transparent = True
    sc.render.image_settings.file_format = 'PNG'
    sc.render.image_settings.color_mode = 'RGBA'
    sc.render.image_settings.color_depth = '8'
    sc.view_settings.view_transform = 'Standard'
    sc.view_settings.look = 'None'
    sc.render.filter_size = 1.0
    try:
        sc.eevee.taa_render_samples = 16
    except Exception:
        pass
    world = bpy.data.worlds.new("w"); sc.world = world
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs[0].default_value = (1, 1, 1, 1)
    world.node_tree.nodes["Background"].inputs[1].default_value = 0.35
    cam_data = bpy.data.cameras.new("cam"); cam_data.type = 'ORTHO'
    cam_data.ortho_scale = CANVAS / PX_PER_UNIT
    cam_data.clip_start = 0.01; cam_data.clip_end = 100
    cam = bpy.data.objects.new("cam", cam_data); sc.collection.objects.link(cam)
    cam.rotation_euler = (math.radians(60), 0, math.radians(45))
    fwd = cam.rotation_euler.to_matrix() @ mathutils.Vector((0, 0, -1))
    cam.location = CAM_TARGET - fwd * 20
    sc.camera = cam
    sun_data = bpy.data.lights.new("sun", 'SUN'); sun_data.energy = 3.0; sun_data.angle = math.radians(4)
    sun = bpy.data.objects.new("sun", sun_data); sc.collection.objects.link(sun)
    # light from screen top-left: lit tops, left faces mid, right faces shaded
    sun.rotation_euler = (math.radians(42), 0, math.radians(-20))
    if freestyle:
        sc.render.use_freestyle = True
        sc.render.line_thickness_mode = 'ABSOLUTE'
        sc.render.line_thickness = 1.25 * SS
        vl = sc.view_layers[0]
        vl.use_freestyle = True
        fs = vl.freestyle_settings
        ls = fs.linesets[0] if fs.linesets else fs.linesets.new("outline")
        ls.select_by_visibility = True
        ls.select_silhouette = True; ls.select_border = True; ls.select_crease = True
        ls.select_external_contour = True
        if ls.linestyle is None:
            ls.linestyle = bpy.data.linestyles.new("outline")
        fs.crease_angle = math.radians(120)
        ls.linestyle.color = hex_lin(outline_hex)[:3]
        ls.linestyle.alpha = 0.85
        ls.linestyle.thickness = 1.25 * SS
    return sc, cam

def project(sc, cam, p):
    """World point -> pixel (x, y) in the final 1x canvas (y down)."""
    from bpy_extras.object_utils import world_to_camera_view
    v = world_to_camera_view(sc, cam, mathutils.Vector(p))
    return (v.x * CANVAS, (1 - v.y) * CANVAS)

_mat_cache = {}
def toon_material(key, color_hex, shadow=0.80, kind="toon", image=None):
    ck = (key, color_hex, kind, image)
    if ck in _mat_cache:
        return _mat_cache[ck]
    m = bpy.data.materials.new(f"toon_{key}_{color_hex}")
    m.use_nodes = True
    nt = m.node_tree; nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    emi = nt.nodes.new("ShaderNodeEmission")
    base_socket = None
    if image:
        tex = nt.nodes.new("ShaderNodeTexImage"); tex.image = bpy.data.images.load(image)
        tex.interpolation = 'Cubic'
        base_socket = tex.outputs[0]
    if kind == "flat":
        if base_socket: nt.links.new(base_socket, emi.inputs[0])
        else: emi.inputs[0].default_value = hex_lin(color_hex)
        shader_out = emi.outputs[0]
    else:
        dif = nt.nodes.new("ShaderNodeBsdfDiffuse"); dif.inputs[0].default_value = (1, 1, 1, 1)
        s2r = nt.nodes.new("ShaderNodeShaderToRGB"); nt.links.new(dif.outputs[0], s2r.inputs[0])
        ramp = nt.nodes.new("ShaderNodeValToRGB")
        ramp.color_ramp.interpolation = 'CONSTANT'
        e = ramp.color_ramp.elements
        e[0].position = 0.0; e[0].color = (shadow ** 2.2,) * 3 + (1,)
        e[1].position = 0.10; e[1].color = (0.90 ** 2.2,) * 3 + (1,)
        e3 = e.new(0.30); e3.color = (1, 1, 1, 1)
        nt.links.new(s2r.outputs[0], ramp.inputs[0])
        mix = nt.nodes.new("ShaderNodeMix"); mix.data_type = 'RGBA'; mix.blend_type = 'MULTIPLY'
        mix.inputs[0].default_value = 1.0
        if base_socket: nt.links.new(base_socket, mix.inputs[6])
        else: mix.inputs[6].default_value = hex_lin(color_hex)
        nt.links.new(ramp.outputs[0], mix.inputs[7])
        nt.links.new(mix.outputs[2], emi.inputs[0])
        shader_out = emi.outputs[0]
    if kind == "glass":
        tr = nt.nodes.new("ShaderNodeBsdfTransparent")
        mx = nt.nodes.new("ShaderNodeMixShader"); mx.inputs[0].default_value = 0.55
        nt.links.new(shader_out, mx.inputs[1]); nt.links.new(tr.outputs[0], mx.inputs[2])
        shader_out = mx.outputs[0]
        try: m.surface_render_method = 'BLENDED'
        except Exception: pass
    nt.links.new(shader_out, out.inputs[0])
    _mat_cache[ck] = m
    return m

def clear_objects(keep=("cam", "sun")):
    for o in list(bpy.data.objects):
        if o.name not in keep:
            bpy.data.objects.remove(o, do_unlink=True)
    for coll in (bpy.data.meshes,):
        for d in list(coll):
            if d.users == 0: coll.remove(d)

def world_bbox(objs):
    mn = mathutils.Vector((1e9,) * 3); mx = mathutils.Vector((-1e9,) * 3)
    for o in objs:
        if o.type != 'MESH': continue
        for v in o.data.vertices:
            w = o.matrix_world @ v.co
            for i in range(3):
                mn[i] = min(mn[i], w[i]); mx[i] = max(mx[i], w[i])
    return mn, mx
