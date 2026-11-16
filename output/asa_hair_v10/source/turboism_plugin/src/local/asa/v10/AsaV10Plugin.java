package local.asa.v10;

import dev.turboism.sdk.action.ActionRegistry;
import dev.turboism.sdk.menu.MenuRegistry;
import dev.turboism.sdk.plugin.PluginContext;
import dev.turboism.sdk.plugin.TurboismPlugin;
import dev.turboism.sdk.cubism.id.DeformerId;
import dev.turboism.sdk.cubism.id.ModelImageId;
import dev.turboism.sdk.cubism.id.ParameterBindingPointId;
import dev.turboism.sdk.cubism.id.ParameterId;
import dev.turboism.sdk.cubism.model.*;
import dev.turboism.sdk.cubism.textureatlas.*;
import dev.turboism.sdk.cubism.transaction.AuthoringTransactionOptions;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Asa v10 (rebuild 3): the long front hair drapes over the shoulders in front of the body as in the reference
 * sheet, shortened so the pink tips end at about the first button and the chest stays clear. The hair stays one
 * uncut mesh, so there are no seams to open; per-side swing comes from two nested warps.
 *
 * Root causes fixed versus the first v10 attempt:
 *  1. New meshes were bound to a MODEL_IMAGE while keeping atlas-space UVs, so they sampled
 *     the wrong region and rendered invisible. UVs are now remapped into model-image space and
 *     the atlas plan is re-applied.
 *  2. Meshes kept Face Rotation coordinates under a warp (warp children are 0..1). They are now normalised.
 *  3. Every mesh has drawOrder 500; layering is done with explicit per-keyform draw orders.
 *
 * Earlier rebuilds cut the hair into front locks and back pieces. The art's strands flow diagonally outward
 * over the shoulders, so every cut crossed strands and read as broken hair; that approach is gone.
 */
public final class AsaV10Plugin implements TurboismPlugin {
    private PluginContext ctx;
    private CubismModel model;
    private final List<String> log = new ArrayList<>();
    private static final float EPS = 0.0001f;

    // Face Rotation local px (canvas = local + (423.5, 234)). Below SQUASH_Y0 the hair is compressed vertically
    // (smooth ramp, then SQUASH_SCALE): v8's tips at +169 end at +118, the first button of the cardigan.
    static final float SQUASH_Y0 = -10f, SQUASH_RAMP = 30f, SQUASH_SCALE = 0.69f;
    // Per-side swing (physics chains Hair back L/R) bends only the hair below the shoulders.
    static final float SWING_START_Y = -5f, SWING_AMP = 14f, TIP_START_Y = 45f, TIP_AMP = 9f;
    static final float SKIRT_LIFT = 105f;
    static final int ORDER_HAIR_BACK = 497, ORDER_FILL = 501, ORDER_FRONT = 503, ORDER_ACCESSORY = 504;
    static final Path ASSETS = Path.of("D:/AndroidStudioProjects/asalifeV2/output/asa_hair_v10/source/v10_assets");
    static final String[] NEW_PARAMS = {"ParamHairBackL", "ParamHairBackR", "ParamHairBackTipL", "ParamHairBackTipR"};

    public void init(final PluginContext context) { this.ctx = context; }

    public void enable() {
        action("probe", "0 Probe coordinates", this::probe);
        action("hair", "1 Build v10 hair drape", this::buildHair);
        action("fill", "2 Add shoulder fill", this::buildFill);
        action("verify", "3 Verify v10 hair", this::verify);
        action("render", "4 Render QA frames", this::renderFrames);
        action("skirt", "5 Skirt high waist", this::buildSkirt);
        action("layers", "6 Render layers", this::renderLayers);
    }

    // ---------------------------------------------------------------- plumbing

    private void action(final String suffix, final String label, final Work work) {
        final String id = "asa.v10." + suffix;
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
                    ctx.logger().error("Asa v10 " + suffix + " failed: " + failure);
                }
                try { save(suffix + "-result.txt"); } catch (Exception ignoredWrite) { }
            }))));
        ctx.disposableScope().register(ctx.menus().contribute(
            MenuRegistry.MenuContribution.of("Asa v10/" + label, id, 900)));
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

    private RotationDeformer rotation(final String name) {
        return model.rotationDeformers().all().stream().filter(r -> r.name().equals(name)).findFirst().orElseThrow();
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

    private List<Point2> formPositions(final ArtMeshAuthoringSnapshot s, final String formGuid) {
        return s.forms().stream().filter(f -> f.formGuid().equals(formGuid)).findFirst().orElseThrow().positions();
    }

    private List<Point2> base(final Drawable d) {
        final var s = d.authoringSnapshot();
        return formPositions(s, neutralCell(s).formGuid());
    }

    private List<Point2> evaluated(final Drawable d) {
        model.update();
        return d.evaluationSnapshot().calculatedForm().orElseThrow().positions();
    }

    private void reset() {
        model.parameters().all().forEach(Parameter::resetToDefault);
        model.update();
    }

    private void set(final String id, final float value) {
        model.parameters().find(new ParameterId(id)).setValue(value);
    }

    private void param(final String id, final String name) {
        if (model.parameters().findById(id).isPresent()) return;
        model.parameters().create(new ParameterDefinition(new ParameterId(id), name, -1, 0, 1, ParameterType.NORMAL, false));
    }

    private void bind(final ParameterBindingTarget target, final String id, final List<Float> values) {
        final List<ParameterBindingPoint> points = new ArrayList<>();
        for (float value : new LinkedHashSet<>(values)) {
            points.add(new ParameterBindingPoint(new ParameterBindingPointId(UUID.randomUUID().toString()), value));
        }
        model.parameterBindings(new ParameterId(id)).bind(target, points);
    }

    private void tx(final String label, final Work work) throws Exception {
        final var outcome = ctx.cubism().authoringTransactions().execute(
            AuthoringTransactionOptions.of(label), () -> { work.run(); return "ok"; });
        log.add(label + ": " + outcome.outcome());
        if (!outcome.successful()) throw new IllegalStateException(label + " failed: " + outcome);
    }

    private ModelImageId texture(final Drawable d) {
        return model.textures().relations().artMeshInputs().stream()
            .filter(x -> x.id().equals(d.id()))
            .flatMap(x -> x.inputs().stream())
            .flatMap(x -> x.modelImageId().stream())
            .findFirst().orElseThrow();
    }

    private static float smooth(float x) {
        x = Math.max(0f, Math.min(1f, x));
        return x * x * (3f - 2f * x);
    }

    private static float clamp(final float v, final float lo, final float hi) { return Math.max(lo, Math.min(hi, v)); }

    private String describe(final Drawable d) {
        final var s = d.authoringSnapshot();
        String eval;
        try {
            eval = d.evaluationSnapshot().calculatedForm()
                .map(f -> Bounds.of(f.positions()) + " type=" + f.coordinateType()).orElse("none");
        } catch (RuntimeException e) { eval = "ERR " + e.getMessage(); }
        String render;
        try { render = String.valueOf(d.renderOrder()); } catch (RuntimeException e) { render = "?"; }
        final String tex = model.textures().textureInput(d.id())
            .map(t -> t.kind() + " img=" + t.modelImageId().map(x -> x.value()).orElse("-"))
            .orElse("none");
        return d.name() + " parent=" + d.parentDeformerId().map(DeformerId::value).orElse("none")
            + " vis=" + d.visible() + " drawOrder=" + d.drawOrder() + " formOrders="
            + s.forms().stream().map(f -> f.drawOrder()).collect(java.util.stream.Collectors.toCollection(TreeSet::new))
            + " render=" + render + " index=" + d.index()
            + " verts=" + s.sourceGeometry().positions().size()
            + " tris=" + s.sourceGeometry().triangleIndices().size() / 3
            + " base=" + Bounds.of(base(d)) + " eval=" + eval + " tex=" + tex
            + " axes=" + s.axes().stream().map(a -> a.parameterId().value() + a.keys()).toList();
    }

    // ---------------------------------------------------------------- atlas helpers

    private record Remap(TextureAtlasPlacement place, int atlasW, int atlasH, int imageW, int imageH) {
        Point2 uv(final Point2 u) {
            if (place.rotated()) throw new IllegalStateException("rotated atlas placement unsupported");
            final float nx = (u.x() * atlasW - place.x()) / place.width();
            final float ny = (u.y() * atlasH - place.y()) / place.height();
            return new Point2(clamp(nx, 0f, 1f), clamp(ny, 0f, 1f));
        }
    }

    private TextureAtlasLayoutSnapshot layout() {
        return ctx.cubism().textureAtlasLayouts().current().orElseThrow(() -> new IllegalStateException("no atlas layout"));
    }

    private Remap remap(final ModelImageId image) {
        final var plan = layout().currentPlan();
        final var place = plan.placements().stream().filter(p -> p.textureId().equals(image.value())).findFirst()
            .orElseThrow(() -> new IllegalStateException("No atlas placement for " + image.value()));
        final var entry = model.textures().modelImageGroups().stream().flatMap(g -> g.modelImages().stream())
            .filter(e -> e.id().equals(image)).findFirst().orElseThrow();
        return new Remap(place, plan.pageWidth(), plan.pageHeight(), entry.width(), entry.height());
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

    // ---------------------------------------------------------------- probe

    private void probe() throws Exception {
        reset();
        for (var d : model.drawables().all()) {
            try { log.add("MESH " + describe(d)); } catch (RuntimeException e) { log.add("MESH " + d.name() + " ERR " + e); }
        }
        for (var r : model.rotationDeformers().all()) {
            log.add("ROT " + r.name() + " id=" + r.id().value() + " form=" + r.form()
                + " parent=" + r.parentDeformerId().map(DeformerId::value).orElse("none"));
        }
        for (var w : model.warpDeformers().all()) {
            log.add("WARP " + w.name() + " id=" + w.id().value() + " rows=" + w.grid().rows() + " cols=" + w.grid().columns()
                + " grid=" + Bounds.of(w.grid().controlPoints())
                + " parent=" + w.parentDeformerId().map(DeformerId::value).orElse("none"));
        }
        final var plan = layout().currentPlan();
        log.add("ATLAS page=" + plan.pageWidth() + "x" + plan.pageHeight() + " placements=" + plan.placements().size());
        for (var p : plan.placements()) log.add("PLACE " + p);
        picture("v10_probe_neutral");
    }

    // ---------------------------------------------------------------- mesh data

    /** Midpoint-subdivided copy of a mesh; parents[i] records how vertex i was made so any keyform can be expanded. */
    private static final class MeshData {
        final List<int[]> parents = new ArrayList<>();   // {i} original, {a,b} interpolated
        final List<Float> ts = new ArrayList<>();         // interpolation weight towards b
        final List<Integer> tris = new ArrayList<>();
        int originalCount;

        static MeshData of(final List<Integer> triangles, final int vertexCount) {
            final MeshData md = new MeshData();
            md.originalCount = vertexCount;
            for (int i = 0; i < vertexCount; i++) { md.parents.add(new int[]{i}); md.ts.add(0f); }
            md.tris.addAll(triangles);
            return md;
        }

        void subdivide() {
            final Map<Long, Integer> mids = new HashMap<>();
            final List<Integer> next = new ArrayList<>();
            for (int i = 0; i < tris.size(); i += 3) {
                final int a = tris.get(i), b = tris.get(i + 1), c = tris.get(i + 2);
                final int ab = mid(mids, a, b), bc = mid(mids, b, c), ca = mid(mids, c, a);
                next.addAll(List.of(a, ab, ca, ab, b, bc, ca, bc, c, ab, bc, ca));
            }
            tris.clear();
            tris.addAll(next);
        }

        private int mid(final Map<Long, Integer> mids, final int a, final int b) {
            final long key = ((long) Math.min(a, b) << 32) | (Math.max(a, b) & 0xffffffffL);
            return mids.computeIfAbsent(key, k -> { parents.add(new int[]{a, b}); ts.add(0.5f); return parents.size() - 1; });
        }

        /** Applies the same construction to any per-vertex point list of the original mesh. */
        List<Point2> expand(final List<Point2> original) {
            if (original.size() != originalCount) throw new IllegalStateException("vertex count mismatch");
            final List<Point2> out = new ArrayList<>(parents.size());
            for (int i = 0; i < parents.size(); i++) {
                final int[] p = parents.get(i);
                if (p.length == 1) out.add(original.get(p[0]));
                else {
                    final Point2 a = out.get(p[0]), b = out.get(p[1]);
                    final float t = ts.get(i);
                    out.add(new Point2(a.x() + t * (b.x() - a.x()), a.y() + t * (b.y() - a.y())));
                }
            }
            return out;
        }

    }

    /** A subset of MeshData triangles with compacted vertex indices. */
    private static final class Subset {
        final List<Integer> vertices = new ArrayList<>();  // MeshData vertex index per subset vertex
        final List<Integer> tris = new ArrayList<>();

        static Subset of(final List<Integer> triList) {
            final Subset s = new Subset();
            final Map<Integer, Integer> remap = new HashMap<>();
            for (int old : triList) {
                s.tris.add(remap.computeIfAbsent(old, k -> { s.vertices.add(k); return s.vertices.size() - 1; }));
            }
            return s;
        }

        List<Point2> pick(final List<Point2> all) {
            final List<Point2> out = new ArrayList<>(vertices.size());
            for (int i : vertices) out.add(all.get(i));
            return out;
        }
    }

    /** Vertical squash below the shoulders: identity above SQUASH_Y0, C1 ramp, then constant SQUASH_SCALE. */
    static Point2 squash(final Point2 p) {
        final float d = p.y() - SQUASH_Y0;
        if (d <= 0) return p;
        final float g = d < SQUASH_RAMP ? d * d / (2 * SQUASH_RAMP) : d - SQUASH_RAMP / 2;
        return new Point2(p.x(), p.y() - (1 - SQUASH_SCALE) * g);
    }

    // ---------------------------------------------------------------- hair drape

    private void buildHair() throws Exception {
        if (model.warpDeformers().all().stream().anyMatch(w -> w.name().equals("Hair Front Sway Warp"))) {
            throw new IllegalStateException("v10 hair drape already exists");
        }
        reset();
        final Drawable old = mesh("18_hair_front");
        final RotationDeformer face = rotation("Face Rotation");
        final ModelImageId image = texture(old);
        final Remap remap = remap(image);
        final var snap = old.authoringSnapshot();
        final var src = snap.sourceGeometry();
        log.add("OLD " + describe(old));
        log.add("REMAP " + remap);
        picture("v10_before_neutral");
        pictureOnly("v10_before_front_only", Set.of("18_hair_front"));

        // One subdivision so the piecewise-linear mesh follows the smooth squash (30 px ramp vs ~35 px triangles).
        final MeshData md = MeshData.of(src.triangleIndices(), src.positions().size());
        md.subdivide();
        final List<Point2> drape = new ArrayList<>();
        for (Point2 p : md.expand(formPositions(snap, neutralCell(snap).formGuid()))) drape.add(squash(p));
        final List<Point2> uv = new ArrayList<>(), source = new ArrayList<>();
        for (Point2 u : md.expand(src.uvs())) {
            final Point2 q = remap.uv(u);
            uv.add(q);
            source.add(new Point2(q.x() * remap.imageW, q.y() * remap.imageH));
        }
        for (String id : NEW_PARAMS) {
            param(id, id.replace("ParamHairBack", "Hair Back ").replace("Tip", "Tip "));
        }

        // Sway warp in Face Rotation px, tip warp nested inside it in 0..1; the mesh is normalised in the tip warp.
        final Bounds g = Bounds.of(drape).pad(8f);
        final int rows = 16, cols = 8;
        final List<Point2> swayPoints = new ArrayList<>(), tipPoints = new ArrayList<>();
        for (int r = 0; r <= rows; r++) for (int c = 0; c <= cols; c++) {
            swayPoints.add(new Point2(g.x0() + g.w() * c / cols, g.y0() + g.h() * r / rows));
            tipPoints.add(new Point2(c / (float) cols, r / (float) rows));
        }
        final WarpDeformer sway = createWarp("Hair Front Sway Warp", face, new WarpGrid(rows, cols, false, swayPoints));
        final WarpDeformer tip = createWarp("Hair Front Tip Warp", sway, new WarpGrid(rows, cols, false, tipPoints));
        final java.util.function.UnaryOperator<Point2> normalise =
            p -> new Point2((p.x() - g.x0()) / g.w(), (p.y() - g.y0()) / g.h());

        // Direct edits: Turboism reported history-unverified when this ran as one large transaction.
        old.setName("18_hair_front_v8_source");
        final List<Point2> defaults = new ArrayList<>();
        for (Point2 p : drape) defaults.add(normalise.apply(p));
        create("18_hair_front", source, uv, md.tris, defaults, image, ORDER_FRONT).setParent(tip, -1);
        for (var axis : snap.axes()) {
            bind(ParameterBindingTarget.artMesh(mesh("18_hair_front").id()), axis.parameterId().value(), axis.keys());
        }
        // v8 keyforms (HairFront/Side/Tip) through the same subdivision, squash and normalisation.
        final Drawable front = mesh("18_hair_front");
        final var s = front.authoringSnapshot();
        final String neutral = neutralCell(s).formGuid();
        final List<ArtMeshKeyformPositions> writes = new ArrayList<>();
        for (var cell : s.cells()) {
            if (cell.formGuid().equals(neutral)) continue;  // default keyform is not writable; it equals the defaults
            final Map<String, Float> want = values(s.axes(), cell.coordinates());
            final var match = snap.cells().stream()
                .filter(c -> want.equals(values(snap.axes(), c.coordinates()))).findFirst()
                .orElseThrow(() -> new IllegalStateException("no v8 keyform for " + want));
            final List<Point2> positions = new ArrayList<>();
            for (Point2 p : md.expand(formPositions(snap, match.formGuid()))) positions.add(normalise.apply(squash(p)));
            writes.add(new ArtMeshKeyformPositions(cell.coordinates(), cell.formGuid(), positions));
        }
        front.setOrdinaryKeyformPositions(s, writes);
        log.add("FRONT keyforms copied=" + writes.size() + " of v8 " + snap.cells().size());

        bind(ParameterBindingTarget.warpDeformer(sway.id()), "ParamHairBackL", List.of(-1f, 0f, 1f));
        bind(ParameterBindingTarget.warpDeformer(sway.id()), "ParamHairBackR", List.of(-1f, 0f, 1f));
        swingForms(sway, "ParamHairBackL", "ParamHairBackR", g, cols, (SWING_START_Y - g.y0()) / g.h(), SWING_AMP, 1.2f, 1f, 1f);
        bind(ParameterBindingTarget.warpDeformer(tip.id()), "ParamHairBackTipL", List.of(-1f, 0f, 1f));
        bind(ParameterBindingTarget.warpDeformer(tip.id()), "ParamHairBackTipR", List.of(-1f, 0f, 1f));
        swingForms(tip, "ParamHairBackTipL", "ParamHairBackTipR", g, cols, (TIP_START_Y - g.y0()) / g.h(), TIP_AMP, 1.5f,
            1f / g.w(), 1f / g.h());

        drawOrderAll(mesh("18_hair_front"), ORDER_FRONT);
        drawOrderAll(mesh("01_hair_back"), ORDER_HAIR_BACK);
        drawOrderAll(mesh("19_blossom_clip"), ORDER_ACCESSORY);
        drawOrderAll(mesh("17_ribbon"), ORDER_ACCESSORY);
        model.drawables().remove(mesh("18_hair_front_v8_source"));
        model.update();
        // The new mesh samples the shared hair model image; re-applying the plan maps it into the atlas page.
        final var snapLayout = layout();
        final var current = snapLayout.currentPlan();
        final var result = ctx.cubism().textureAtlasLayouts().apply(snapLayout.target(), TextureAtlasLayoutPlan.currentPage(
            current.pageWidth(), current.pageHeight(), new ArrayList<>(current.placements()), current.scale()));
        log.add("ATLAS reapply " + result);
        model.setName("Asa v10 hair drape and natural motion");
        reset();
        log.add("NEW " + describe(mesh("18_hair_front")));
        picture("v10_after_neutral");
        pictureOnly("v10_front_only", Set.of("18_hair_front"));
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
        final Set<Integer> orders = new TreeSet<>();
        for (var f : d.authoringSnapshot().forms()) orders.add(f.drawOrder());
        log.add("ORDER " + d.name() + " -> " + order + " forms=" + orders);
    }

    private Drawable create(final String name, final List<Point2> source, final List<Point2> uv, final List<Integer> tris,
                            final List<Point2> defaults, final ModelImageId image, final int order) {
        model.drawables().createWithSourceGeometry(name, rootPart(), order, new ArtMeshGeometry(source, uv, tris), defaults);
        model.update();
        final Drawable d = mesh(name);
        model.textures().bindModelImage(image, d.id());
        d.setCulling(false);
        d.setVisible(true);
        d.setDrawOrder(order);
        return mesh(name);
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

    private WarpDeformer createWarp(final String name, final Deformer parent, final WarpGrid grid) throws Exception {
        final var made = ctx.modelObjects().create(new ModelObjectCreateRequest.WarpDeformer(name, Optional.empty(), grid));
        final WarpDeformer w = model.warpDeformers().find(new DeformerId(made.reference().id()));
        w.setParent(parent, -1);
        w.replaceGrid(grid);
        return w;
    }

    /**
     * Lateral swing that is zero above {@code start} (fraction of the grid height) and grows to {@code ampPx} at
     * the bottom row; columns left of the parting follow {@code leftId}, right ones {@code rightId}, blended over
     * 20 px. Both sides bend the same way for the same sign. sx/sy convert px into the warp's own units.
     */
    private void swingForms(final WarpDeformer w, final String leftId, final String rightId, final Bounds g, final int cols,
                            final float start, final float ampPx, final float power, final float sx, final float sy) {
        final var s = w.authoringSnapshot();
        final int rows = s.rows();
        final List<WarpKeyformPositions> writes = new ArrayList<>();
        for (var cell : s.cells()) {
            float left = 0, right = 0;
            for (var c : cell.coordinates()) {
                final String id = s.axes().stream().filter(a -> a.parameterGuid().equals(c.parameterGuid())).findFirst().orElseThrow().parameterId().value();
                if (id.equals(leftId)) left = c.value(); else if (id.equals(rightId)) right = c.value();
            }
            if (Math.abs(left) < EPS && Math.abs(right) < EPS) continue;  // default form stays as created
            final var f = s.forms().stream().filter(x -> x.formGuid().equals(cell.formGuid())).findFirst().orElseThrow();
            final List<Point2> points = new ArrayList<>();
            for (int i = 0; i < f.controlPoints().size(); i++) {
                final int r = i / (cols + 1), c = i % (cols + 1);
                final float wl = 1f - smooth((g.x0() + g.w() * c / cols + 10f) / 20f);
                final float amount = wl * left + (1f - wl) * right;
                final float weight = (float) Math.pow(smooth((r / (float) rows - start) / (1f - start)), power);
                final float dx = ampPx * amount * weight;
                final float dy = -0.12f * Math.abs(dx) * weight;   // a swinging strand rises slightly
                final Point2 p = f.controlPoints().get(i);
                points.add(new Point2(p.x() + dx * sx, p.y() + dy * sy));
            }
            writes.add(new WarpKeyformPositions(cell.coordinates(), cell.formGuid(), points));
        }
        w.setOrdinaryKeyformPositions(s, writes);
        log.add("WARP " + w.name() + " forms=" + writes.size());
    }

    // ---------------------------------------------------------------- shoulder fill

    /** Adds 26_shoulder_fill from a canvas-sized PNG, under the Breath warp, between the back hair and the body. */
    private void buildFill() throws Exception {
        reset();
        overlay("26_shoulder_fill", "26_shoulder_fill.png", ORDER_FILL, "Breath", "06_torso_cardigan", 10, 6);
        picture("v10_fill_neutral");
    }

    /**
     * High-waisted skirt as in the reference sheet: the skirt layer already carries the brown belt with the gold
     * buckle; v8 placed it so low that the cardigan hid the belt. An identity warp shifted up by SKIRT_LIFT px is
     * inserted between Lower Body Warp and the skirt (its keyforms are untouched). Two painted layers complete it:
     * 27_skirt_front_panel shows belt + plaid in the cardigan opening, 28_thigh_extension continues the thighs
     * that the legs layer cut flat at y=626, now visible under the shorter hem.
     */
    private void buildSkirt() throws Exception {
        if (model.warpDeformers().all().stream().anyMatch(w -> w.name().equals("Skirt Lift"))) throw new IllegalStateException("skirt already lifted");
        reset();
        final Drawable skirt = mesh("03_skirt");
        final WarpDeformer lower = warp("Lower Body Warp");
        final Affine toLocal = Affine.fit(evaluated(skirt), base(skirt));
        final Point2 p0 = toLocal.apply(new Point2(430f, 600f)), p1 = toLocal.apply(new Point2(430f, 600f - SKIRT_LIFT));
        final float dx = p1.x() - p0.x(), dy = p1.y() - p0.y();
        final int n = 4;
        final List<Point2> grid = new ArrayList<>();
        for (int r = 0; r <= n; r++) for (int c = 0; c <= n; c++) grid.add(new Point2(c / (float) n + dx, r / (float) n + dy));
        final WarpDeformer lift = createWarp("Skirt Lift", lower, new WarpGrid(n, n, false, grid));
        final Bounds before = Bounds.of(evaluated(skirt));
        skirt.setParent(lift, -1);
        model.update();
        final Bounds after = Bounds.of(evaluated(mesh("03_skirt")));
        log.add("SKIRT lift delta(normalised)=" + dx + "," + dy + " before=" + before + " after=" + after);
        overlay("28_thigh_extension", "28_thigh_extension.png", 499, "Lower Body Warp", "02_legs_socks_shoes", 6, 8);
        overlay("27_skirt_front_panel", "27_skirt_front_panel.png", ORDER_FILL, "Breath", "06_torso_cardigan", 4, 10);
        reset();
        picture("v10_skirt_neutral");
        pictureOnly("v10_skirt_only", Set.of("03_skirt", "27_skirt_front_panel", "28_thigh_extension", "02_legs_socks_shoes"));
    }

    /** Isolated layer renders used as paint sources for the v10 assets. */
    private void renderLayers() throws Exception {
        reset();
        pictureOnly("layer_skirt", Set.of("03_skirt"));
        pictureOnly("layer_legs", Set.of("02_legs_socks_shoes"));
        pictureOnly("layer_torso", Set.of("06_torso_cardigan"));
        picture("layer_all");
    }

    /**
     * Creates (or replaces) a textured mesh from a canvas-sized PNG in ASSETS, parented to a warp; default
     * positions come from an affine canvas->warp map fitted on a reference mesh with the same parent.
     */
    private void overlay(final String name, final String file, final int order, final String parentWarp,
                         final String referenceMesh, final int nx, final int ny) throws Exception {
        // Re-runnable: an earlier mesh is renamed, replaced, then removed. Its model image is left in place:
        // removing a model image drops Turboism's atlas layout snapshot for the session.
        final var previous = optionalMesh(name);
        previous.ifPresent(d -> d.setName(name + "_old"));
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
            AuthorizedImageContent.ofDimensionsBounded(bytes.toByteArray(), "Asa v10 " + name, w, h), d.id());
        d.setCulling(false);
        d.setDrawOrder(order);
        d.setParent(warp(parentWarp), -1);
        final ModelImageId image = texture(mesh(name));
        final List<TextureAtlasPlacement> placements = new ArrayList<>(layout().currentPlan().placements());
        placements.removeIf(p -> p.textureId().equals(image.value()));
        placements.add(freeSlot(placements, image.value(), w, h));
        applyAtlas(placements);
        optionalMesh(name + "_old").ifPresent(old -> { model.drawables().remove(old); log.add("REMOVED previous " + name); });
        model.update();
        log.add("OVERLAY " + describe(mesh(name)) + " crop=" + x0 + "," + y0 + " " + w + "x" + h);
    }

    private static boolean inked(final BufferedImage img, final int x0, final int y0, final int x1, final int y1) {
        for (int y = Math.max(0, y0 - 1); y < Math.min(img.getHeight(), y1 + 1); y++)
            for (int x = Math.max(0, x0 - 1); x < Math.min(img.getWidth(), x1 + 1); x++)
                if ((img.getRGB(x, y) >>> 24) > 4) return true;
        return false;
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

    // ---------------------------------------------------------------- QA frame renders

    /**
     * Renders parameter frames listed in qa/v10/frames/request.tsv (clip, frame, then id=value pairs, tab
     * separated; produced by source/v10_tools/make_qa_frames.py with physics already applied).
     */
    private void renderFrames() throws Exception {
        final Path dir = Path.of("D:/AndroidStudioProjects/asalifeV2/output/asa_hair_v10/qa/v10/frames");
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

    // ---------------------------------------------------------------- verify

    private void verify() throws Exception {
        reset();
        for (var d : model.drawables().all()) log.add("MESH " + describe(d));
        picture("v10_neutral");
        pictureOnly("v10_front_only", Set.of("18_hair_front"));
        pictureOnly("v10_hair_only", Set.of("18_hair_front", "01_hair_back", "17_ribbon", "19_blossom_clip"));

        // The hair above the shoulders is attached to the head: the per-side swing must not move it.
        final Drawable front = mesh("18_hair_front");
        final List<Point2> rest = evaluated(front);
        final float topCanvasY = SWING_START_Y - 25f + 234f;   // one warp row above the swing start
        for (float sign : new float[]{1f, -1f}) {
            reset();
            for (String id : NEW_PARAMS) set(id, sign * (id.endsWith("R") ? -1f : 1f));
            final List<Point2> moved = evaluated(front);
            double top = 0, any = 0;
            for (int i = 0; i < rest.size(); i++) {
                final double dist = Math.hypot(moved.get(i).x() - rest.get(i).x(), moved.get(i).y() - rest.get(i).y());
                if (rest.get(i).y() < topCanvasY) top = Math.max(top, dist);
                any = Math.max(any, dist);
            }
            log.add("SWING sign=" + sign + " aboveShouldersMax=" + String.format("%.3f", top) + " anyMax=" + String.format("%.2f", any));
        }

        // Extreme poses for visual review; the Viewer's mouse drag drives the head to +-30 and the body to +-10.
        final Map<String, float[]> poses = new LinkedHashMap<>();
        poses.put("ParamAngleX", new float[]{-30f, 30f});
        poses.put("ParamAngleY", new float[]{-30f, 30f});
        poses.put("ParamAngleZ", new float[]{-30f, 30f});
        poses.put("ParamBodyAngleX", new float[]{-10f, 10f});
        poses.put("ParamBodyAngleZ", new float[]{-10f, 10f});
        poses.put("ParamHairFront", new float[]{-1f, 1f});
        poses.put("ParamHairSide", new float[]{-1f, 1f});
        poses.put("ParamHairTip", new float[]{-1f, 1f});
        poses.put("ParamHairBackL", new float[]{1f});
        poses.put("ParamHairBackR", new float[]{-1f});
        poses.put("ParamHairBackTipL", new float[]{1f});
        poses.put("ParamArmL", new float[]{0.75f});
        for (var e : poses.entrySet()) {
            for (float v : e.getValue()) {
                reset();
                final String tag = e.getKey().replace("Param", "") + (v < 0 ? "m" : "p") + Math.round(Math.abs(v) * 100);
                try {
                    set(e.getKey(), v);
                    picture("v10_pose_" + tag);
                    log.add("POSE " + tag + " ok");
                } catch (RuntimeException failure) {
                    log.add("POSE " + tag + " skipped: " + failure.getMessage());
                }
            }
        }

        // Feet must not move with hair parameters.
        reset();
        final List<Point2> feet0 = evaluated(mesh("02_legs_socks_shoes"));
        for (String id : NEW_PARAMS) set(id, 1f);
        set("ParamHairBack", 1f); set("ParamHairTip", 1f);
        final List<Point2> feet1 = evaluated(mesh("02_legs_socks_shoes"));
        double foot = 0;
        for (int i = 0; i < feet0.size(); i++) foot = Math.max(foot, Math.hypot(feet1.get(i).x() - feet0.get(i).x(), feet1.get(i).y() - feet0.get(i).y()));
        log.add("FOOT drift under hair params=" + String.format("%.4f", foot));
        reset();
    }

    private record Bounds(float x0, float y0, float x1, float y1) {
        static Bounds of(final List<Point2> points) {
            if (points.isEmpty()) throw new IllegalArgumentException("Empty geometry");
            float x0 = Float.POSITIVE_INFINITY, y0 = x0, x1 = Float.NEGATIVE_INFINITY, y1 = x1;
            for (var p : points) { x0 = Math.min(x0, p.x()); y0 = Math.min(y0, p.y()); x1 = Math.max(x1, p.x()); y1 = Math.max(y1, p.y()); }
            return new Bounds(x0, y0, x1, y1);
        }
        float w() { return x1 - x0; }
        float h() { return y1 - y0; }
        Bounds pad(final float p) { return new Bounds(x0 - p, y0 - p, x1 + p, y1 + p); }
        Bounds shift(final float dx, final float dy) { return new Bounds(x0 + dx, y0 + dy, x1 + dx, y1 + dy); }
    }
}
