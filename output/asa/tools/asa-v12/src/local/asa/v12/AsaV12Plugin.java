package local.asa.v12;

import dev.turboism.sdk.action.ActionRegistry;
import dev.turboism.sdk.menu.MenuRegistry;
import dev.turboism.sdk.plugin.PluginContext;
import dev.turboism.sdk.plugin.TurboismPlugin;
import dev.turboism.sdk.cubism.id.DeformerId;
import dev.turboism.sdk.cubism.id.ArtMeshId;
import dev.turboism.sdk.cubism.id.ModelImageId;
import dev.turboism.sdk.cubism.id.ParameterBindingPointId;
import dev.turboism.sdk.cubism.id.ParameterId;
import dev.turboism.sdk.cubism.model.*;
import dev.turboism.sdk.cubism.textureatlas.*;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Asa v12: the v10 model in the Xanh SM uniform (open teal jacket over a teal polo, mustard hood, logo and sleeve
 * lettering). The outfit is repainted in canvas space by source/v12_tools/make_xanhsm_outfit.py from isolated renders
 * of the old meshes. This plugin swaps each mesh's texture in place (new model image + texture-space geometry taken
 * from the mesh's neutral canvas positions), so mesh ids, keyforms, parents, parts and clipping masks stay unchanged.
 */
public final class AsaV12Plugin implements TurboismPlugin {
    private PluginContext ctx;
    private CubismModel model;
    private final List<String> log = new ArrayList<>();
    private static final float EPS = 0.0001f;

    static final Path V12 = Path.of("D:/AndroidStudioProjects/asalifeV2/output/asa_v12_xanhsm");
    static final Path ASSETS = V12.resolve("source/v12_assets");
    // Meshes whose texture is repainted; the new image is ASSETS/<name>.png at canvas size (864x1152), painted from a
    // render at the given pose (the open-palm sleeve pieces are only visible with ParamPalmL = 1).
    // Copies are appended to the back of their draw-order level, so they are made front to back in the old stacking
    // (face/neck, arms, torso, open-palm pieces); skirt and legs move to 499 to stay under the torso.
    static final Map<String, String[]> RETEXTURE = new LinkedHashMap<>();
    static {
        for (String n : List.of("07_face_neck", "05_arm_L", "04_arm_R", "06_torso_cardigan", "26_shoulder_fill")) RETEXTURE.put(n, new String[0]);
        RETEXTURE.put("22_cuff_L_join", new String[]{"ParamPalmL", "1"});
        RETEXTURE.put("23_sleeve_L_open", new String[]{"ParamPalmL", "1"});
    }
    static final List<String> UNDER_TORSO = List.of("03_skirt", "02_legs_socks_shoes");
    static final String DONE = "asa-v12-xanhsm";  // user data marking a mesh already on its new texture
    // Second pass: the screen-right sleeve lettering now reads bottom to top, as on the reference jacket. A fresh copy
    // lands at the back of its draw-order level (behind the torso), so the arm moves to 501: above the torso, still
    // under the older 501 meshes (shoulder fill, palm). The open-palm sleeve stays at 500, behind the torso as before.
    static final Map<String, Integer> SLEEVE_REFRESH = new LinkedHashMap<>();
    static {
        SLEEVE_REFRESH.put("05_arm_L", 501);
        SLEEVE_REFRESH.put("23_sleeve_L_open", 500);
    }
    static final String DONE_UP = "asa-v12-xanhsm-text-up";
    // Hood: behind the neck and torso, above the back hair (497). Collar: over neck and torso, under the front hair (503).
    static final int ORDER_HOOD = 498, ORDER_COLLAR = 502, ORDER_UNDER_TORSO = 499;

    public void init(final PluginContext context) { this.ctx = context; }

    public void enable() {
        action("sources", "1 Render outfit sources", this::renderSources);
        action("outfit", "2 Apply Xanh SM outfit", this::applyOutfit);
        action("verify", "3 Verify outfit", this::verify);
        action("render", "4 Render QA frames", this::renderFrames);
        action("sleeves", "5 Refresh right-sleeve text", this::refreshSleeves);
    }

    // ---------------------------------------------------------------- plumbing

    private void action(final String suffix, final String label, final Work work) {
        final String id = "asa.v12." + suffix;
        ctx.disposableScope().register(ctx.actions().register(id,
            ActionRegistry.Action.of(id, label, ignored -> ctx.uiScheduler().runOnUiThread(() -> {
                log.clear();
                try {
                    model = ctx.cubism().model().active();
                    work.run();
                    log.add("OK");
                } catch (Exception failure) {
                    log.add("FAILED: " + failure);
                    for (StackTraceElement line : failure.getStackTrace()) log.add(line.toString());
                    ctx.logger().error("Asa v12 " + suffix + " failed: " + failure);
                }
                try { save(suffix + "-result.txt"); } catch (Exception ignoredWrite) { }
            }))));
        ctx.disposableScope().register(ctx.menus().contribute(
            MenuRegistry.MenuContribution.of("Asa v12/" + label, id, 900)));
    }

    private interface Work { void run() throws Exception; }

    private void save(final String name) throws Exception {
        Files.createDirectories(ctx.paths().stateDir());
        Files.writeString(ctx.paths().stateDir().resolve(name), String.join("\n", log));
    }

    private void picture(final String name) throws Exception {
        model.update();
        final var pixels = model.renderPixels(864, 1152);
        final BufferedImage image = new BufferedImage(pixels.width(), pixels.height(), BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, pixels.width(), pixels.height(), pixels.argb(), 0, pixels.width());
        ImageIO.write(image, "png", ctx.paths().stateDir().resolve(name + ".png").toFile());
    }

    /** Renders with only the named meshes visible, restoring visibility afterwards. */
    private void pictureOnly(final String name, final Set<String> meshes) throws Exception {
        final Map<Drawable, Boolean> saved = new LinkedHashMap<>();
        for (var d : model.drawables().all()) { saved.put(d, d.visible()); d.setVisible(meshes.contains(d.name())); }
        try { picture(name); } finally { saved.forEach(Drawable::setVisible); model.update(); }
    }

    private Drawable mesh(final String name) {
        return model.drawables().all().stream().filter(d -> d.name().equals(name)).findFirst()
            .orElseThrow(() -> new NoSuchElementException("mesh " + name));
    }

    private Optional<Drawable> optionalMesh(final String name) {
        return model.drawables().all().stream().filter(d -> d.name().equals(name)).findFirst();
    }

    private WarpDeformer warp(final String name) {
        return model.warpDeformers().all().stream().filter(r -> r.name().equals(name)).findFirst().orElseThrow();
    }

    private Part rootPart() {
        return model.parts().all().stream().filter(p -> p.parentId().isEmpty()).findFirst().orElseThrow();
    }

    private ArtMeshAuthoringSnapshot.Cell neutralCell(final ArtMeshAuthoringSnapshot s) {
        return s.cells().stream()
            .filter(c -> c.coordinates().stream().allMatch(q -> s.axes().stream()
                .anyMatch(a -> a.parameterGuid().equals(q.parameterGuid()) && Math.abs(a.defaultValue() - q.value()) < EPS)))
            .findFirst().orElseThrow();
    }

    private List<Point2> base(final Drawable d) {
        final var s = d.authoringSnapshot();
        final String guid = neutralCell(s).formGuid();
        return s.forms().stream().filter(f -> f.formGuid().equals(guid)).findFirst().orElseThrow().positions();
    }

    private List<Point2> evaluated(final Drawable d) {
        model.update();
        return d.evaluationSnapshot().calculatedForm().orElseThrow().positions();
    }

    private void reset() {
        // Each reset is an authoring transaction; resetting all ~60 parameters per pose queued thousands of them and
        // left the Editor busy for minutes after the action. Only touch the ones that moved.
        for (var p : model.parameters().all()) if (Math.abs(p.getValue() - p.getDefaultValue()) > 1e-6f) p.resetToDefault();
        model.update();
    }

    private void set(final String id, final float value) {
        model.parameters().find(new ParameterId(id)).setValue(value);
    }

    private ModelImageId texture(final Drawable d) {
        return model.textures().relations().artMeshInputs().stream()
            .filter(x -> x.id().equals(d.id()))
            .flatMap(x -> x.inputs().stream())
            .flatMap(x -> x.modelImageId().stream())
            .findFirst().orElseThrow();
    }

    private String describe(final Drawable d) {
        final var s = d.authoringSnapshot();
        String eval;
        try {
            eval = d.evaluationSnapshot().calculatedForm().map(f -> Bounds.of(f.positions()).toString()).orElse("none");
        } catch (RuntimeException e) { eval = "ERR " + e.getMessage(); }
        final String tex = model.textures().textureInput(d.id())
            .map(t -> t.kind() + " img=" + t.modelImageId().map(x -> x.value()).orElse("-"))
            .orElse("none");
        return d.name() + " parent=" + d.parentDeformerId().map(DeformerId::value).orElse("none")
            + " part=" + d.parentPartId().map(Object::toString).orElse("none")
            + " drawOrder=" + d.drawOrder() + " verts=" + s.sourceGeometry().positions().size()
            + " tris=" + s.sourceGeometry().triangleIndices().size() / 3 + " forms=" + s.forms().size()
            + " morphKeys=" + s.morphKeys().size() + " masks=" + d.maskIds().size()
            + " eval=" + eval + " tex=" + tex
            + " axes=" + s.axes().stream().map(a -> a.parameterId().value() + a.keys()).toList();
    }

    // ---------------------------------------------------------------- atlas helpers

    private TextureAtlasLayoutSnapshot layout() {
        return ctx.cubism().textureAtlasLayouts().current().orElseThrow(() -> new IllegalStateException("no atlas layout"));
    }

    private void applyAtlas(final List<TextureAtlasPlacement> placements) {
        final var snap = layout();
        final var current = snap.currentPlan();
        final var plan = TextureAtlasLayoutPlan.currentPage(current.pageWidth(), current.pageHeight(), placements, current.scale());
        final var result = ctx.cubism().textureAtlasLayouts().apply(snap.target(), plan);
        log.add("ATLAS apply " + result + " placements=" + placements.size());
        if (result.status().isEmpty()) throw new IllegalStateException("atlas apply failed: " + result);
        model.update();
    }

    private TextureAtlasPlacement freeSlot(final List<TextureAtlasPlacement> used, final String id, final int w, final int h) {
        final var plan = layout().currentPlan();
        for (int y = 8; y + h + 8 <= plan.pageHeight(); y += 8) {
            for (int x = 8; x + w + 8 <= plan.pageWidth(); x += 8) {
                final int fx = x, fy = y;
                if (used.stream().noneMatch(p -> p.pageIndex() == 0 && fx < p.x() + p.width() + 6 && p.x() < fx + w + 6
                    && fy < p.y() + p.height() + 6 && p.y() < fy + h + 6)) {
                    return new TextureAtlasPlacement(id, 0, x, y, w, h, false);
                }
            }
        }
        throw new IllegalStateException("no free atlas space for " + w + "x" + h);
    }

    // ---------------------------------------------------------------- outfit

    /** Isolated neutral renders of the meshes to repaint (paint sources for make_xanhsm_outfit.py). */
    private void renderSources() throws Exception {
        reset();
        for (var d : model.drawables().all()) {
            try { log.add("MESH " + describe(d)); } catch (RuntimeException e) { log.add("MESH " + d.name() + " ERR " + e); }
        }
        for (var e : RETEXTURE.entrySet()) {
            pose(e.getValue());
            pictureOnly("src_" + e.getKey(), Set.of(e.getKey()));
            for (var d : model.drawables().all()) if (d.maskIds().contains(mesh(e.getKey()).id())) log.add("MASK " + d.name() + " clipped by " + e.getKey());
        }
        pose(new String[]{"ParamPalmL", "1"});
        picture("v12_before_palm");
        reset();
        final var plan = layout().currentPlan();
        log.add("ATLAS page=" + plan.pageWidth() + "x" + plan.pageHeight() + " placements=" + plan.placements().size());
        for (var p : plan.placements()) log.add("PLACE " + p);
        picture("v12_before_neutral");
    }

    /**
     * One step per run (save between runs): the next mesh still on its old texture is replaced, then the hood and
     * collar are added. A single run doing everything left the Editor's UI thread busy for many minutes afterwards.
     */
    private void applyOutfit() throws Exception {
        if (optionalMesh("30_polo_collar").isPresent()) throw new IllegalStateException("outfit already applied");
        reset();
        final List<TextureAtlasPlacement> placements = new ArrayList<>(layout().currentPlan().placements());
        for (var e : RETEXTURE.entrySet()) {
            if (DONE.equals(mesh(e.getKey()).userData())) continue;
            if (e.getKey().equals(RETEXTURE.keySet().iterator().next())) {
                for (String n : UNDER_TORSO) drawOrderAll(mesh(n), ORDER_UNDER_TORSO);
            }
            retexture(e.getKey(), e.getValue(), placements, DONE);
            applyAtlas(placements);
            log.add("NEW " + describe(mesh(e.getKey())));
            log.add("NEXT run continues with the following mesh");
            return;
        }
        overlay("29_jacket_hood", "29_jacket_hood.png", ORDER_HOOD, "Breath", "06_torso_cardigan", 8, 4, placements);
        overlay("30_polo_collar", "30_polo_collar.png", ORDER_COLLAR, "Breath", "06_torso_cardigan", 8, 6, placements);
        applyAtlas(placements);
        for (String n : List.of("29_jacket_hood", "30_polo_collar")) log.add("NEW " + describe(mesh(n)));
        model.setName("Asa v12 Xanh SM uniform");
        log.add("DONE outfit applied");
    }

    /** One sleeve per run (save between runs), like applyOutfit. */
    private void refreshSleeves() throws Exception {
        reset();
        final List<TextureAtlasPlacement> placements = new ArrayList<>(layout().currentPlan().placements());
        for (var e : SLEEVE_REFRESH.entrySet()) {
            if (DONE_UP.equals(mesh(e.getKey()).userData())) continue;
            retexture(e.getKey(), RETEXTURE.get(e.getKey()), placements, DONE_UP);
            if (mesh(e.getKey()).drawOrder() != e.getValue()) drawOrderAll(mesh(e.getKey()), e.getValue());
            applyAtlas(placements);
            log.add("NEW " + describe(mesh(e.getKey())));
            log.add("NEXT run continues with the following sleeve");
            return;
        }
        log.add("DONE sleeves refreshed");
    }

    private void pose(final String[] pose) {
        reset();
        if (pose.length == 2) { set(pose[0], Float.parseFloat(pose[1])); model.update(); }
    }

    /**
     * Replaces a mesh by a copy bound to a repainted canvas-space image. Turboism binds images only to fresh meshes
     * (outside deformers, without Editor extensions), so the copy is created at the root, bound, then given the old
     * mesh's parent deformer, bindings, keyforms (positions + draw orders), flags, stacking index and id. Its
     * texture-space geometry is the old mesh's canvas positions at the paint pose, so every triangle samples exactly
     * the pixels it rendered before. Deformation is checked by comparing evaluated vertices over many poses.
     */
    private void retexture(final String name, final String[] paintPose, final List<TextureAtlasPlacement> placements,
                           final String marker) throws Exception {
        final Drawable old = mesh(name);
        final var snap = old.authoringSnapshot();
        final var geo = snap.sourceGeometry();
        pose(paintPose);
        final List<Point2> canvas = evaluated(old);
        reset();
        if (canvas.size() != geo.positions().size()) throw new IllegalStateException(name + ": evaluated/source vertex count differ");
        final BufferedImage img = ImageIO.read(ASSETS.resolve(name + ".png").toFile());
        final Bounds b = Bounds.of(canvas).pad(2f);
        final int x0 = Math.max(0, (int) Math.floor(b.x0())), y0 = Math.max(0, (int) Math.floor(b.y0()));
        final int x1 = Math.min(img.getWidth(), (int) Math.ceil(b.x1())), y1 = Math.min(img.getHeight(), (int) Math.ceil(b.y1()));
        final int w = x1 - x0, h = y1 - y0;
        final var bytes = new java.io.ByteArrayOutputStream();
        ImageIO.write(img.getSubimage(x0, y0, w, h), "png", bytes);
        final List<Point2> src = new ArrayList<>(), uv = new ArrayList<>();
        for (Point2 p : canvas) {
            src.add(new Point2(p.x() - x0, p.y() - y0));
            uv.add(new Point2((p.x() - x0) / w, (p.y() - y0) / h));
        }
        final List<List<Point2>> before = poseSamples(old);
        final String oldId = old.id().value();
        final ArtMeshId oldMeshId = old.id();

        final String tmp = name + "_v12";
        final int order = snap.forms().stream().filter(f -> f.formGuid().equals(neutralCell(snap).formGuid())).findFirst().orElseThrow().drawOrder();
        model.drawables().createWithSourceGeometry(tmp, rootPart(), order, new ArtMeshGeometry(src, uv, geo.triangleIndices()), base(old));
        model.update();
        model.textures().registerImageAndBind(
            AuthorizedImageContent.ofDimensionsBounded(bytes.toByteArray(), "Asa v12 " + name, w, h), mesh(tmp).id());
        final Drawable d = mesh(tmp);
        d.setDrawOrder(order);
        d.setUserData(marker);
        d.setCulling(old.culling());
        d.setOpacity(old.getOpacity());
        d.setVisible(old.visible());
        if (!old.maskIds().isEmpty()) d.setClippingMaskIds(old.maskIds());
        d.setInvertedMask(old.invertedMask());
        d.setParent(deformer(old.parentDeformerId().orElseThrow()), -1);
        for (var axis : snap.axes()) bind(ParameterBindingTarget.artMesh(d.id()), axis.parameterId().value(), axis.keys());
        final var ns = mesh(tmp).authoringSnapshot();
        final String neutral = neutralCell(ns).formGuid();
        final List<ArtMeshKeyformPositions> positions = new ArrayList<>();
        final List<ArtMeshKeyformDrawOrder> orders = new ArrayList<>();
        for (var cell : ns.cells()) {
            if (cell.formGuid().equals(neutral)) continue;  // default keyform is not writable; it equals the defaults
            final Map<String, Float> want = values(ns.axes(), cell.coordinates());
            final var match = snap.cells().stream().filter(c -> want.equals(values(snap.axes(), c.coordinates()))).findFirst()
                .orElseThrow(() -> new IllegalStateException(name + ": no keyform for " + want));
            final var form = snap.forms().stream().filter(f -> f.formGuid().equals(match.formGuid())).findFirst().orElseThrow();
            positions.add(new ArtMeshKeyformPositions(cell.coordinates(), cell.formGuid(), form.positions()));
            orders.add(new ArtMeshKeyformDrawOrder(cell.coordinates(), cell.formGuid(), form.drawOrder()));
        }
        if (!positions.isEmpty()) mesh(tmp).setOrdinaryKeyforms(ns, positions, orders);
        model.update();

        final List<List<Point2>> after = poseSamples(mesh(tmp));
        double drift = 0;
        for (int k = 0; k < before.size(); k++) for (int i = 0; i < before.get(k).size(); i++) {
            drift = Math.max(drift, Math.hypot(after.get(k).get(i).x() - before.get(k).get(i).x(), after.get(k).get(i).y() - before.get(k).get(i).y()));
        }
        log.add("RETEXTURE " + name + " crop=" + x0 + "," + y0 + " " + w + "x" + h + " keyforms=" + positions.size() + " rigDrift=" + String.format("%.4f", drift));
        if (drift > 0.01) throw new IllegalStateException(name + ": deformation changed by " + drift + " px");
        for (var other : model.drawables().all()) {
            if (other.maskIds().contains(oldMeshId)) {
                final List<ArtMeshId> masks = new ArrayList<>(other.maskIds());
                masks.replaceAll(m -> m.equals(oldMeshId) ? mesh(tmp).id() : m);
                other.setClippingMaskIds(masks);
                log.add("MASK repointed on " + other.name());
            }
        }
        model.drawables().remove(mesh(name));
        model.update();
        mesh(tmp).setName(name);
        log.add("ID " + name + " old=" + oldId + " new=" + mesh(name).id().value() + " (no file references mesh ids)");

        // The old image keeps its slot: Turboism requires every issued texture to stay placed exactly once.
        final ModelImageId newImage = texture(mesh(name));
        placements.removeIf(p -> p.textureId().equals(newImage.value()));
        placements.add(freeSlot(placements, newImage.value(), w, h));
    }

    private Deformer deformer(final DeformerId id) {
        for (var w : model.warpDeformers().all()) if (w.id().equals(id)) return w;
        for (var r : model.rotationDeformers().all()) if (r.id().equals(id)) return r;
        throw new NoSuchElementException("deformer " + id.value());
    }

    /** Sets the draw order on the default form and on every keyform (each keyform stores its own). */
    private void drawOrderAll(final Drawable d, final int order) {
        d.setDrawOrder(order);
        final var s = d.authoringSnapshot();
        final String neutral = neutralCell(s).formGuid();
        final List<ArtMeshKeyformDrawOrder> writes = new ArrayList<>();
        for (var cell : s.cells()) {
            if (!cell.formGuid().equals(neutral)) writes.add(new ArtMeshKeyformDrawOrder(cell.coordinates(), cell.formGuid(), order));
        }
        if (!writes.isEmpty()) d.setOrdinaryKeyformDrawOrders(s, writes);
        log.add("ORDER " + d.name() + " -> " + order);
    }

    private void bind(final ParameterBindingTarget target, final String id, final List<Float> values) {
        final List<ParameterBindingPoint> points = new ArrayList<>();
        for (float value : new LinkedHashSet<>(values)) {
            points.add(new ParameterBindingPoint(new ParameterBindingPointId(UUID.randomUUID().toString()), value));
        }
        model.parameterBindings(new ParameterId(id)).bind(target, points);
    }

    private static Map<String, Float> values(final List<ArtMeshAuthoringSnapshot.Axis> axes,
                                             final List<ArtMeshAuthoringSnapshot.Coordinate> coords) {
        final Map<String, Float> result = new TreeMap<>();
        for (var c : coords) {
            final var axis = axes.stream().filter(a -> a.parameterGuid().equals(c.parameterGuid())).findFirst().orElseThrow();
            result.put(axis.parameterId().value(), (float) Math.round(c.value() * 1000f) / 1000f);
        }
        return result;
    }

    /** Evaluated vertices of a mesh at poses that exercise its keyforms and parents. */
    private List<List<Point2>> poseSamples(final Drawable d) {
        final List<List<Point2>> out = new ArrayList<>();
        final String[][] poses = {{}, {"ParamAngleX", "30"}, {"ParamBodyAngleX", "10"}, {"ParamElbowL", "1"},
            {"ParamElbowR", "1"}, {"ParamPalmL", "1"}};
        for (String[] pose : poses) {
            reset();
            if (pose.length == 2) {
                try { set(pose[0], Float.parseFloat(pose[1])); } catch (RuntimeException missing) { continue; }
            }
            out.add(new ArrayList<>(evaluated(mesh(d.name()))));
        }
        reset();
        return out;
    }

    /**
     * Creates a textured mesh from a canvas-sized PNG in ASSETS, parented to a warp; default positions come from an
     * affine canvas->warp map fitted on a reference mesh with the same parent. Its atlas slot is added to placements.
     */
    private void overlay(final String name, final String file, final int order, final String parentWarp,
                         final String referenceMesh, final int nx, final int ny,
                         final List<TextureAtlasPlacement> placements) throws Exception {
        final BufferedImage canvasImage = ImageIO.read(ASSETS.resolve(file).toFile());
        int x0 = canvasImage.getWidth(), y0 = canvasImage.getHeight(), x1 = -1, y1 = -1;
        for (int y = 0; y < canvasImage.getHeight(); y++) for (int x = 0; x < canvasImage.getWidth(); x++) {
            if ((canvasImage.getRGB(x, y) >>> 24) > 0) { x0 = Math.min(x0, x); y0 = Math.min(y0, y); x1 = Math.max(x1, x); y1 = Math.max(y1, y); }
        }
        if (x1 < 0) throw new IllegalStateException("empty image " + file);
        x0 = Math.max(0, x0 - 2); y0 = Math.max(0, y0 - 2);
        x1 = Math.min(canvasImage.getWidth() - 1, x1 + 2); y1 = Math.min(canvasImage.getHeight() - 1, y1 + 2);
        final int w = x1 - x0 + 1, h = y1 - y0 + 1;
        final BufferedImage crop = canvasImage.getSubimage(x0, y0, w, h);
        final var bytes = new java.io.ByteArrayOutputStream();
        ImageIO.write(crop, "png", bytes);

        final Drawable ref = mesh(referenceMesh);
        final Affine toLocal = Affine.fit(evaluated(ref), base(ref));
        log.add("AFFINE " + name + " canvas->" + parentWarp + " residual=" + toLocal.residual(evaluated(ref), base(ref)));

        // Grid mesh over the crop, dropping cells with no ink.
        final List<Point2> source = new ArrayList<>(), uv = new ArrayList<>(), defaults = new ArrayList<>();
        final int[][] index = new int[ny + 1][nx + 1];
        for (int j = 0; j <= ny; j++) for (int i = 0; i <= nx; i++) {
            final float px = w * i / (float) nx, py = h * j / (float) ny;
            index[j][i] = source.size();
            source.add(new Point2(px, py));
            uv.add(new Point2(px / w, py / h));
            defaults.add(toLocal.apply(new Point2(x0 + px, y0 + py)));
        }
        final List<Integer> tris = new ArrayList<>();
        for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) {
            if (!inked(crop, w * i / nx, h * j / ny, w * (i + 1) / nx, h * (j + 1) / ny)) continue;
            tris.addAll(List.of(index[j][i], index[j][i + 1], index[j + 1][i + 1], index[j][i], index[j + 1][i + 1], index[j + 1][i]));
        }
        final Subset s = Subset.of(tris);
        model.drawables().createWithSourceGeometry(name, rootPart(), order,
            new ArtMeshGeometry(s.pick(source), s.pick(uv), s.tris), s.pick(defaults));
        model.update();
        final Drawable d = mesh(name);
        model.textures().registerImageAndBind(
            AuthorizedImageContent.ofDimensionsBounded(bytes.toByteArray(), "Asa v12 " + name, w, h), d.id());
        d.setCulling(false);
        d.setDrawOrder(order);
        d.setParent(warp(parentWarp), -1);
        final ModelImageId image = texture(mesh(name));
        placements.removeIf(p -> p.textureId().equals(image.value()));
        placements.add(freeSlot(placements, image.value(), w, h));
        model.update();
        log.add("OVERLAY " + name + " crop=" + x0 + "," + y0 + " " + w + "x" + h);
    }

    private static boolean inked(final BufferedImage img, final int x0, final int y0, final int x1, final int y1) {
        for (int y = Math.max(0, y0 - 1); y < Math.min(img.getHeight(), y1 + 1); y++)
            for (int x = Math.max(0, x0 - 1); x < Math.min(img.getWidth(), x1 + 1); x++)
                if ((img.getRGB(x, y) >>> 24) > 4) return true;
        return false;
    }

    /** A subset of triangles with compacted vertex indices. */
    private static final class Subset {
        final List<Integer> vertices = new ArrayList<>();
        final List<Integer> tris = new ArrayList<>();

        static Subset of(final List<Integer> triList) {
            final Subset s = new Subset();
            final Map<Integer, Integer> remap = new HashMap<>();
            for (int old : triList) s.tris.add(remap.computeIfAbsent(old, k -> { s.vertices.add(k); return s.vertices.size() - 1; }));
            return s;
        }

        List<Point2> pick(final List<Point2> all) {
            final List<Point2> out = new ArrayList<>(vertices.size());
            for (int i : vertices) out.add(all.get(i));
            return out;
        }
    }

    private record Affine(double a, double b, double c, double d, double e, double f) {
        Point2 apply(final Point2 p) { return new Point2((float) (a * p.x() + b * p.y() + c), (float) (d * p.x() + e * p.y() + f)); }

        double residual(final List<Point2> from, final List<Point2> to) {
            double worst = 0;
            for (int i = 0; i < from.size(); i++) {
                final Point2 q = apply(from.get(i));
                worst = Math.max(worst, Math.hypot(q.x() - to.get(i).x(), q.y() - to.get(i).y()));
            }
            return worst;
        }

        /** Least-squares affine from -> to. */
        static Affine fit(final List<Point2> from, final List<Point2> to) {
            final double[][] m = new double[3][3];
            final double[] bx = new double[3], by = new double[3];
            for (int i = 0; i < from.size(); i++) {
                final double[] r = {from.get(i).x(), from.get(i).y(), 1};
                for (int p = 0; p < 3; p++) {
                    for (int q = 0; q < 3; q++) m[p][q] += r[p] * r[q];
                    bx[p] += r[p] * to.get(i).x();
                    by[p] += r[p] * to.get(i).y();
                }
            }
            final double[] sx = solve(m, bx), sy = solve(m, by);
            return new Affine(sx[0], sx[1], sx[2], sy[0], sy[1], sy[2]);
        }

        private static double[] solve(final double[][] m0, final double[] b0) {
            final double[][] m = new double[3][];
            for (int i = 0; i < 3; i++) m[i] = m0[i].clone();
            final double[] b = b0.clone();
            for (int col = 0; col < 3; col++) {
                int piv = col;
                for (int r = col + 1; r < 3; r++) if (Math.abs(m[r][col]) > Math.abs(m[piv][col])) piv = r;
                final double[] t = m[col]; m[col] = m[piv]; m[piv] = t;
                final double tb = b[col]; b[col] = b[piv]; b[piv] = tb;
                for (int r = 0; r < 3; r++) {
                    if (r == col) continue;
                    final double k = m[r][col] / m[col][col];
                    for (int q = col; q < 3; q++) m[r][q] -= k * m[col][q];
                    b[r] -= k * b[col];
                }
            }
            return new double[]{b[0] / m[0][0], b[1] / m[1][1], b[2] / m[2][2]};
        }
    }

    // ---------------------------------------------------------------- QA

    private void verify() throws Exception {
        reset();
        picture("v12_after_neutral");
        final Set<String> ids = new HashSet<>();
        for (var d : model.drawables().all()) ids.add(d.id().value());
        int dangling = 0;
        for (var d : model.drawables().all()) {
            log.add("MESH " + describe(d));
            for (var m : d.maskIds()) if (!ids.contains(m.value())) { dangling++; log.add("DANGLING mask " + m.value() + " on " + d.name()); }
        }
        log.add("MASKS dangling=" + dangling);
        picture("v12_neutral");
        pictureOnly("v12_outfit_only", Set.of("06_torso_cardigan", "04_arm_R", "05_arm_L", "26_shoulder_fill", "29_jacket_hood", "30_polo_collar"));
        pose(new String[]{"ParamPalmL", "1"});
        picture("v12_pose_PalmLp100");
        final Map<String, float[]> poses = new LinkedHashMap<>();
        poses.put("ParamAngleX", new float[]{-30f, 30f});
        poses.put("ParamAngleY", new float[]{-30f, 30f});
        poses.put("ParamAngleZ", new float[]{-30f, 30f});
        poses.put("ParamBodyAngleX", new float[]{-10f, 10f});
        poses.put("ParamBodyAngleZ", new float[]{-10f, 10f});
        poses.put("ParamBreath", new float[]{1f});
        poses.put("ParamArmL", new float[]{0.75f});
        poses.put("ParamElbowL", new float[]{1f});
        poses.put("ParamElbowR", new float[]{1f});
        for (var e : poses.entrySet()) {
            for (float v : e.getValue()) {
                reset();
                final String tag = e.getKey().replace("Param", "") + (v < 0 ? "m" : "p") + Math.round(Math.abs(v) * 100);
                try {
                    set(e.getKey(), v);
                    picture("v12_pose_" + tag);
                    log.add("POSE " + tag + " ok");
                } catch (RuntimeException failure) {
                    log.add("POSE " + tag + " skipped: " + failure.getMessage());
                }
            }
        }
        reset();
    }

    /**
     * Renders parameter frames listed in qa/v12/frames/request.tsv (clip, frame, then id=value pairs, tab
     * separated; produced by source/v12_tools/make_qa_frames.py with physics already applied).
     */
    private void renderFrames() throws Exception {
        final Path dir = V12.resolve("qa/v12/frames");
        final List<String> rows = Files.readAllLines(dir.resolve("request.tsv"));
        final String[] size = rows.get(0).split("\t");
        final int w = Integer.parseInt(size[0]), h = Integer.parseInt(size[1]);
        int count = 0, skipped = 0;
        // Each setValue is an authoring transaction: only touch parameters whose value changes.
        final Map<String, Float> current = new HashMap<>();
        for (var prm : model.parameters().all()) current.put(prm.id().value(), prm.getValue());
        for (String row : rows.subList(1, rows.size())) {
            if (row.isBlank()) continue;
            final String[] cells = row.split("\\t");
            final Path out = dir.resolve(cells[0]);
            final Path file = out.resolve(String.format("%04d.png", Integer.parseInt(cells[1])));
            if (Files.exists(file)) { skipped++; continue; }  // resumable
            if (count >= 150) { log.add("BATCH LIMIT reached; restart Cubism and run again (renderPixels leaks memory)"); break; }
            final Map<String, Float> want = new HashMap<>();
            for (var prm : model.parameters().all()) want.put(prm.id().value(), prm.getDefaultValue());
            for (int i = 2; i < cells.length; i++) {
                final int eq = cells[i].indexOf('=');
                want.put(cells[i].substring(0, eq), Float.parseFloat(cells[i].substring(eq + 1)));
            }
            for (var e : want.entrySet()) {
                final Float now = current.get(e.getKey());
                if (now != null && Math.abs(now - e.getValue()) < 1e-4f) continue;
                final var prm = model.parameters().findById(e.getKey());
                if (prm.isEmpty()) continue;
                try {
                    prm.get().setValue(e.getValue());
                } catch (RuntimeException transientFailure) {
                    Thread.sleep(250);
                    prm.get().setValue(e.getValue());
                }
                current.put(e.getKey(), e.getValue());
            }
            model.update();
            final var pixels = model.renderPixels(w, h);
            final BufferedImage image = new BufferedImage(pixels.width(), pixels.height(), BufferedImage.TYPE_INT_ARGB);
            image.setRGB(0, 0, pixels.width(), pixels.height(), pixels.argb(), 0, pixels.width());
            Files.createDirectories(out);
            ImageIO.write(image, "png", file.toFile());
            count++;
        }
        log.add("SKIPPED existing " + skipped);
        reset();
        log.add("RENDERED " + count + " frames at " + w + "x" + h);
    }

    private record Bounds(float x0, float y0, float x1, float y1) {
        static Bounds of(final List<Point2> points) {
            if (points.isEmpty()) throw new IllegalArgumentException("Empty geometry");
            float x0 = Float.POSITIVE_INFINITY, y0 = x0, x1 = Float.NEGATIVE_INFINITY, y1 = x1;
            for (var p : points) { x0 = Math.min(x0, p.x()); y0 = Math.min(y0, p.y()); x1 = Math.max(x1, p.x()); y1 = Math.max(y1, p.y()); }
            return new Bounds(x0, y0, x1, y1);
        }
        Bounds pad(final float p) { return new Bounds(x0 - p, y0 - p, x1 + p, y1 + p); }
    }
}
