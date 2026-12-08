package local.asa.v13;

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
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Asa v13: the front hair takes the approved painting (output/asa_hair_v13/gen2/hair_D.png, cut into a canvas-sized
 * layer by rig/build_hair_layer.py). The hair stays one uncut mesh in the v10 warps (Hair Front Sway/Tip Warp), so
 * the per-side swing is unchanged. The new mesh is a regular grid over the inked part of the layer; the v10 mesh's
 * keyforms (HairFront/Side/Tip) are carried over as a displacement field sampled at the new vertices.
 */
public final class AsaV13Plugin implements TurboismPlugin {
    private PluginContext ctx;
    private CubismModel model;
    private final List<String> log = new ArrayList<>();
    private static final float EPS = 0.0001f;
    static final int ORDER_FRONT = 503;
    static final int CELL_PX = 14;          // grid cell size of the new hair mesh, canvas px
    static final int IDW_NEIGHBOURS = 8;
    static final Path ASSETS = Path.of("D:/AndroidStudioProjects/asalifeV2/output/asa_hair_v13/rig/assets");
    static final Path QA = Path.of("D:/AndroidStudioProjects/asalifeV2/output/asa_hair_v13/qa");

    public void init(final PluginContext context) { this.ctx = context; }

    public void enable() {
        action("probe", "0 Probe hair", this::probe);
        action("hair", "1 Rebuild front hair (v13)", this::buildHair);
        action("verify", "2 Verify and render poses", this::verify);
        action("hideback", "3 Remove old back hair", this::removeBackHair);
        action("frames", "4 Render QA frames", this::renderFrames);
        action("drawprobe", "5 Probe draw orders", this::probeDrawOrders);
        action("split", "6 Split hair (split.tsv)", this::splitHair);
        action("outfit", "7 Apply v13 hair to outfit", this::applyToOutfit);
    }

    // ---------------------------------------------------------------- plumbing

    private void action(final String suffix, final String label, final Work work) {
        final String id = "asa.v13." + suffix;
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
                    ctx.logger().error("Asa v13 " + suffix + " failed: " + failure);
                }
                try { save(suffix + "-result.txt"); } catch (Exception ignoredWrite) { }
            }))));
        ctx.disposableScope().register(ctx.menus().contribute(
            MenuRegistry.MenuContribution.of("Asa v13/" + label, id, 900)));
    }

    private interface Work { void run() throws Exception; }

    private void save(final String name) throws Exception {
        Files.createDirectories(QA.resolve("editor_logs"));
        Files.writeString(QA.resolve("editor_logs").resolve(name), String.join("\n", log));
    }

    private void picture(final String name) throws Exception { pictureTo(QA.resolve("editor_renders"), name); }

    private void pictureTo(final Path dir, final String name) throws Exception {
        model.update();
        final var pixels = model.renderPixels(864, 1152);
        final BufferedImage image = new BufferedImage(pixels.width(), pixels.height(), BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, pixels.width(), pixels.height(), pixels.argb(), 0, pixels.width());
        Files.createDirectories(dir);
        ImageIO.write(image, "png", dir.resolve(name + ".png").toFile());
    }

    private void pictureWithout(final String name, final Set<String> hidden) throws Exception {
        final Map<Drawable, Boolean> saved = new LinkedHashMap<>();
        for (var d : model.drawables().all()) { saved.put(d, d.visible()); if (hidden.contains(d.name())) d.setVisible(false); }
        try { picture(name); } finally { saved.forEach(Drawable::setVisible); model.update(); }
    }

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

    private void bind(final ParameterBindingTarget target, final String id, final List<Float> values) {
        final List<ParameterBindingPoint> points = new ArrayList<>();
        for (float value : new LinkedHashSet<>(values)) {
            points.add(new ParameterBindingPoint(new ParameterBindingPointId(UUID.randomUUID().toString()), value));
        }
        model.parameterBindings(new ParameterId(id)).bind(target, points);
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
            .map(t -> t.kind() + " img=" + t.modelImageId().map(x -> x.value()).orElse("-")).orElse("none");
        return d.name() + " parent=" + d.parentDeformerId().map(DeformerId::value).orElse("none")
            + " vis=" + d.visible() + " drawOrder=" + d.drawOrder()
            + " verts=" + s.sourceGeometry().positions().size()
            + " tris=" + s.sourceGeometry().triangleIndices().size() / 3
            + " base=" + Bounds.of(base(d)) + " eval=" + eval + " tex=" + tex
            + " axes=" + s.axes().stream().map(a -> a.parameterId().value() + a.keys()).toList();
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

    private static boolean inked(final BufferedImage img, final int x0, final int y0, final int x1, final int y1) {
        for (int y = Math.max(0, y0 - 1); y < Math.min(img.getHeight(), y1 + 1); y++)
            for (int x = Math.max(0, x0 - 1); x < Math.min(img.getWidth(), x1 + 1); x++)
                if ((img.getRGB(x, y) >>> 24) > 4) return true;
        return false;
    }

    // ---------------------------------------------------------------- probe

    private void probe() throws Exception {
        reset();
        for (String n : List.of("18_hair_front", "01_hair_back", "17_ribbon", "19_blossom_clip", "26_shoulder_fill")) {
            optionalMesh(n).ifPresentOrElse(d -> log.add("MESH " + describe(d)), () -> log.add("MESH " + n + " missing"));
        }
        for (var w : model.warpDeformers().all()) {
            log.add("WARP " + w.name() + " id=" + w.id().value() + " parent=" + w.parentDeformerId().map(DeformerId::value).orElse("none"));
        }
        final var plan = layout().currentPlan();
        log.add("ATLAS page=" + plan.pageWidth() + "x" + plan.pageHeight() + " scale=" + plan.scale() + " placements=" + plan.placements().size());
        for (var p : plan.placements()) log.add("PLACE " + p);
        picture("v13_probe_neutral");
    }

    // ---------------------------------------------------------------- front hair

    private void buildHair() throws Exception {
        if (optionalMesh("18_hair_front_v10").isPresent()) throw new IllegalStateException("leftover 18_hair_front_v10: undo first");
        reset();
        final Drawable old = mesh("18_hair_front");
        log.add("OLD " + describe(old));
        picture("v13_before_neutral");
        old.setName("18_hair_front_v10");
        buildMesh("18_hair_front", ImageIO.read(ASSETS.resolve("18_hair_front_v13.png").toFile()), ORDER_FRONT, old, null);
        model.drawables().remove(mesh("18_hair_front_v10"));
        model.update();
        model.setName("Asa v13 hair");
        reset();
        log.add("NEW " + describe(mesh("18_hair_front")));
        picture("v13_after_neutral");
        pictureOnly("v13_front_only", Set.of("18_hair_front"));
        pictureWithout("v13_no_back_hair", Set.of("01_hair_back"));
    }

    /**
     * Splits the front hair into layers that share its grid (split.tsv: first line "x0 y0 w h nx ny" of the current
     * mesh's crop and grid, then "name TAB layer.png TAB drawOrder" per layer). Shared vertices get the source's own
     * keyform displacement, so the layers deform as one and the seam never opens.
     */
    private void splitHair() throws Exception {
        if (optionalMesh("18_hair_front_src").isPresent()) throw new IllegalStateException("leftover 18_hair_front_src: undo first");
        reset();
        final Drawable src = mesh("18_hair_front");
        log.add("SRC " + describe(src));
        final List<String> rows = Files.readAllLines(ASSETS.resolve("split.tsv"));
        final int[] grid = Arrays.stream(rows.get(0).trim().split("\\s+")).mapToInt(Integer::parseInt).toArray();
        src.setName("18_hair_front_src");
        final List<String> made = new ArrayList<>();
        for (String row : rows.subList(1, rows.size())) {
            if (row.isBlank()) continue;
            final String[] c = row.split("\t");
            buildMesh(c[0], ImageIO.read(ASSETS.resolve(c[1]).toFile()), Integer.parseInt(c[2].trim()), src, grid);
            made.add(c[0]);
        }
        model.drawables().remove(mesh("18_hair_front_src"));
        model.update();
        reset();
        for (String n : made) log.add("NEW " + describe(mesh(n)));
        picture("v13_split_neutral");
        pictureOnly("v13_split_hair_only", new HashSet<>(made));
        set("ParamArmR", 1f);
        picture("v13_split_ArmRp100");
        reset();
    }

    static final Path OUTFITS = Path.of("D:/AndroidStudioProjects/asalifeV2/output/asa_outfits");

    /** Outfit folder of the open model, resolved like the asa-outfit plugin (document, project, then _current.txt). */
    private Path outfitDir() throws java.io.IOException {
        final var cubism = ctx.cubism();
        Optional<Path> p = cubism.activeDocument().flatMap(d -> d.filePath()).map(Path::getParent);
        if (p.isEmpty() || !Files.exists(p.get().resolve("outfit.tsv"))) p = cubism.activeProject().flatMap(x -> x.projectDirectory());
        if (p.isEmpty() || !Files.exists(p.get().resolve("outfit.tsv"))) {
            p = Optional.of(OUTFITS.resolve(Files.readString(OUTFITS.resolve("_current.txt")).trim()));
        }
        if (!Files.exists(p.get().resolve("outfit.tsv"))) throw new IllegalStateException("no outfit.tsv in " + p.get());
        return p.get();
    }

    /**
     * Gives an outfit model (built from v10) the v13 hair in one run: both split layers are built straight from the
     * outfit's v10 18_hair_front on the shared v13 grid (split.tsv), then the v10 front and back hair are removed.
     */
    private void applyToOutfit() throws Exception {
        final Path dir = outfitDir();
        if (optionalMesh("18_hair_left_back").isPresent() || optionalMesh("18_hair_front_v10").isPresent()) {
            throw new IllegalStateException("outfit " + dir.getFileName() + " already has the v13 hair (or a leftover): undo first");
        }
        reset();
        final Drawable old = mesh("18_hair_front");
        log.add("OUTFIT " + dir.getFileName());
        log.add("OLD " + describe(old));
        final List<String> rows = Files.readAllLines(ASSETS.resolve("split.tsv"));
        final int[] grid = Arrays.stream(rows.get(0).trim().split("\\s+")).mapToInt(Integer::parseInt).toArray();
        old.setName("18_hair_front_v10");
        final List<String> made = new ArrayList<>();
        for (String row : rows.subList(1, rows.size())) {
            if (row.isBlank()) continue;
            final String[] c = row.split("\t");
            buildMesh(c[0], ImageIO.read(ASSETS.resolve(c[1]).toFile()), Integer.parseInt(c[2].trim()), old, grid);
            made.add(c[0]);
        }
        model.drawables().remove(mesh("18_hair_front_v10"));
        final Optional<Drawable> back = optionalMesh("01_hair_back");
        if (back.isPresent()) { log.add("REMOVING " + describe(back.get())); model.drawables().remove(back.get()); }
        model.update();
        reset();
        for (String n : made) log.add("NEW " + describe(mesh(n)));
        final Path qa = dir.resolve("qa");
        pictureTo(qa, "hair_v13_neutral");
        set("ParamArmR", 1f);
        pictureTo(qa, "hair_v13_ArmRp100");
        reset();
        log.add("OK " + dir.getFileName());
        Files.writeString(qa.resolve("hair_v13-result.txt"), String.join("\n", log));
    }

    /** Builds mesh {@code name} from a canvas-size layer, in src's warp, carrying src's keyforms (grid: x0 y0 w h nx ny, or null to fit the ink). */
    private void buildMesh(final String name, final BufferedImage canvasImage, final int order, final Drawable src, final int[] grid) throws Exception {
        final Deformer parent = src.parentDeformerId()
            .map(id -> (Deformer) model.warpDeformers().find(id)).orElseThrow(() -> new IllegalStateException("source hair has no warp parent"));
        final var snap = src.authoringSnapshot();

        // canvas -> parent warp coordinates, fitted on the source mesh at rest (warps are identity grids at rest)
        final List<Point2> oldCanvas = evaluated(src), oldRest = base(src);
        final Affine toLocal = Affine.fit(oldCanvas, oldRest);
        log.add("AFFINE " + name + " residual(local units)=" + toLocal.residual(oldCanvas, oldRest));

        if (canvasImage.getWidth() != 864 || canvasImage.getHeight() != 1152) throw new IllegalStateException("layer is not 864x1152");
        final int x0, y0, w, h, nx, ny;
        if (grid != null) {
            x0 = grid[0]; y0 = grid[1]; w = grid[2]; h = grid[3]; nx = grid[4]; ny = grid[5];
        } else {
            int ax = 864, ay = 1152, bx = -1, by = -1;
            for (int y = 0; y < 1152; y++) for (int x = 0; x < 864; x++) {
                if ((canvasImage.getRGB(x, y) >>> 24) > 4) { ax = Math.min(ax, x); ay = Math.min(ay, y); bx = Math.max(bx, x); by = Math.max(by, y); }
            }
            x0 = Math.max(0, ax - 2); y0 = Math.max(0, ay - 2);
            w = Math.min(863, bx + 2) - x0 + 1; h = Math.min(1151, by + 2) - y0 + 1;
            nx = Math.max(4, Math.round(w / (float) CELL_PX)); ny = Math.max(4, Math.round(h / (float) CELL_PX));
        }
        final BufferedImage crop = canvasImage.getSubimage(x0, y0, w, h);

        // grid over the crop, inked cells only
        final List<Point2> source = new ArrayList<>(), rest = new ArrayList<>();
        final int[][] index = new int[ny + 1][nx + 1];
        for (int j = 0; j <= ny; j++) for (int i = 0; i <= nx; i++) {
            final float px = w * i / (float) nx, py = h * j / (float) ny;
            index[j][i] = source.size();
            source.add(new Point2(px, py));
            rest.add(toLocal.apply(new Point2(x0 + px, y0 + py)));
        }
        final List<Integer> tris = new ArrayList<>();
        for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) {
            if (!inked(crop, w * i / nx, h * j / ny, w * (i + 1) / nx, h * (j + 1) / ny)) continue;
            tris.addAll(List.of(index[j][i], index[j][i + 1], index[j + 1][i + 1], index[j][i], index[j + 1][i + 1], index[j + 1][i]));
        }
        final Subset sub = Subset.of(tris);
        final List<Point2> newRest = sub.pick(rest);

        // the texture is only the used cells' bounding box (keeps the atlas small); the grid itself stays shared
        final List<Point2> used = sub.pick(source);
        final Bounds ub = Bounds.of(used);
        final int ix0 = Math.max(0, (int) Math.floor(ub.x0())), iy0 = Math.max(0, (int) Math.floor(ub.y0()));
        final int iw = Math.min(w, (int) Math.ceil(ub.x1())) - ix0, ih = Math.min(h, (int) Math.ceil(ub.y1())) - iy0;
        final List<Point2> local = new ArrayList<>(), uv = new ArrayList<>();
        for (Point2 p : used) {
            final Point2 q = new Point2(p.x() - ix0, p.y() - iy0);
            local.add(q);
            uv.add(new Point2(q.x() / iw, q.y() / ih));
        }
        final var bytes = new java.io.ByteArrayOutputStream();
        ImageIO.write(crop.getSubimage(ix0, iy0, iw, ih), "png", bytes);

        model.drawables().createWithSourceGeometry(name, rootPart(), order, new ArtMeshGeometry(local, uv, sub.tris), newRest);
        model.update();
        final Drawable front = mesh(name);
        model.textures().registerImageAndBind(
            AuthorizedImageContent.ofDimensionsBounded(bytes.toByteArray(), "Asa v13 " + name, iw, ih), front.id());
        front.setCulling(false);
        front.setParent(parent, -1);
        for (var axis : snap.axes()) bind(ParameterBindingTarget.artMesh(mesh(name).id()), axis.parameterId().value(), axis.keys());

        // keyforms: source displacement (keyform - rest) at the nearest source vertices, inverse-distance weighted
        final Drawable made = mesh(name);
        final var s = made.authoringSnapshot();
        final String neutral = neutralCell(s).formGuid();
        final int[][] nb = new int[newRest.size()][];
        final float[][] wt = new float[newRest.size()][];
        for (int v = 0; v < newRest.size(); v++) {
            final Point2 p = newRest.get(v);
            final Integer[] near = new Integer[oldRest.size()];
            for (int i = 0; i < near.length; i++) near[i] = i;
            Arrays.sort(near, Comparator.comparingDouble(i -> dist2(p, oldRest.get(i))));
            final int k = Math.min(IDW_NEIGHBOURS, near.length);
            nb[v] = new int[k]; wt[v] = new float[k];
            float sum = 0;
            for (int q = 0; q < k; q++) {
                nb[v][q] = near[q];
                wt[v][q] = (float) (1.0 / (dist2(p, oldRest.get(near[q])) + 1e-6));
                sum += wt[v][q];
            }
            for (int q = 0; q < k; q++) wt[v][q] /= sum;
        }
        final List<ArtMeshKeyformPositions> writes = new ArrayList<>();
        for (var cell : s.cells()) {
            if (cell.formGuid().equals(neutral)) continue;   // default keyform is the rest geometry
            final Map<String, Float> want = values(s.axes(), cell.coordinates());
            final var match = snap.cells().stream().filter(c -> want.equals(values(snap.axes(), c.coordinates()))).findFirst()
                .orElseThrow(() -> new IllegalStateException("no source keyform for " + want));
            final List<Point2> oldForm = formPositions(snap, match.formGuid());
            final List<Point2> positions = new ArrayList<>(newRest.size());
            for (int v = 0; v < newRest.size(); v++) {
                float dx = 0, dy = 0;
                for (int q = 0; q < nb[v].length; q++) {
                    final int i = nb[v][q];
                    dx += wt[v][q] * (oldForm.get(i).x() - oldRest.get(i).x());
                    dy += wt[v][q] * (oldForm.get(i).y() - oldRest.get(i).y());
                }
                positions.add(new Point2(newRest.get(v).x() + dx, newRest.get(v).y() + dy));
            }
            writes.add(new ArtMeshKeyformPositions(cell.coordinates(), cell.formGuid(), positions));
        }
        if (!writes.isEmpty()) made.setOrdinaryKeyformPositions(s, writes);
        log.add(name + " keyforms carried=" + writes.size() + " of source " + snap.cells().size());

        drawOrderAll(mesh(name), order);
        final ModelImageId image = texture(mesh(name));
        final List<TextureAtlasPlacement> placements = new ArrayList<>(layout().currentPlan().placements());
        placements.removeIf(p -> p.textureId().equals(image.value()));
        placements.add(freeSlot(placements, image.value(), iw, ih));
        applyAtlas(placements);
        log.add("BUILT " + name + " order=" + order + " crop=" + x0 + "," + y0 + " " + w + "x" + h + " grid=" + nx + "x" + ny
            + " texture=" + iw + "x" + ih);
    }

    // ---------------------------------------------------------------- draw orders

    /** Lists every drawable by draw order and renders each mesh in the 495..502 band alone (masks for the split). */
    private void probeDrawOrders() throws Exception {
        reset();
        final List<Drawable> all = new ArrayList<>(model.drawables().all());
        for (int i = 0; i < all.size(); i++) {
            final Drawable d = all.get(i);
            String eval;
            try { eval = Bounds.of(d.evaluationSnapshot().calculatedForm().orElseThrow().positions()).toString(); }
            catch (RuntimeException e) { eval = "ERR " + e.getMessage(); }
            log.add("DRAW\t" + d.drawOrder() + "\t" + i + "\t" + d.name() + "\tparent="
                + d.parentDeformerId().map(DeformerId::value).orElse("none") + "\tvis=" + d.visible() + "\t" + eval);
        }
        for (Drawable d : all) {
            if (d.visible() && d.drawOrder() >= 495 && d.drawOrder() <= 502) pictureOnly("mask_" + d.name(), Set.of(d.name()));
        }
    }

    private static double dist2(final Point2 a, final Point2 b) {
        final double dx = a.x() - b.x(), dy = a.y() - b.y();
        return dx * dx + dy * dy;
    }

    /** The v10 back hair pokes out beside the narrower v13 front hair; the front layer already holds the hair seen behind the neck. */
    private void removeBackHair() throws Exception {
        reset();
        log.add("REMOVING " + describe(mesh("01_hair_back")));
        model.drawables().remove(mesh("01_hair_back"));
        model.update();
        picture("v13_after_back_removed");
    }

    // ---------------------------------------------------------------- verify

    private void verify() throws Exception {
        reset();
        log.add("MESH " + describe(mesh("18_hair_front")));
        picture("v13_neutral");
        pictureOnly("v13_hair_only", new HashSet<>(List.of("18_hair_front", "18_hair_left_back", "17_ribbon", "19_blossom_clip")));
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
        poses.put("ParamArmL", new float[]{0.75f, 1f});
        poses.put("ParamArmR", new float[]{0.75f, 1f});
        for (var e : poses.entrySet()) {
            for (float v : e.getValue()) {
                reset();
                final String tag = e.getKey().replace("Param", "") + (v < 0 ? "m" : "p") + Math.round(Math.abs(v) * 100);
                try {
                    set(e.getKey(), v);
                    picture("v13_pose_" + tag);
                    log.add("POSE " + tag + " ok");
                } catch (RuntimeException failure) {
                    log.add("POSE " + tag + " skipped: " + failure.getMessage());
                }
            }
        }
        reset();
    }

    // ---------------------------------------------------------------- QA frame renders

    /** Renders frames listed in qa/frames/request.tsv (w h, then clip, frame, id=value...), at most 150 per run. */
    private void renderFrames() throws Exception {
        final Path dir = QA.resolve("frames");
        final List<String> rows = Files.readAllLines(dir.resolve("request.tsv"));
        final String[] size = rows.get(0).split("\t");
        final int w = Integer.parseInt(size[0]), h = Integer.parseInt(size[1]);
        int count = 0, skipped = 0;
        final Map<String, Float> current = new HashMap<>();
        for (var prm : model.parameters().all()) current.put(prm.id().value(), prm.getValue());
        for (String row : rows.subList(1, rows.size())) {
            if (row.isBlank()) continue;
            final String[] cells = row.split("\\t");
            final Path out = dir.resolve(cells[0]);
            final Path file = out.resolve(String.format("%04d.png", Integer.parseInt(cells[1])));
            if (Files.exists(file)) { skipped++; continue; }
            if (count >= 150) { log.add("BATCH LIMIT reached; save, restart Cubism and run again"); break; }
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
                try { prm.get().setValue(e.getValue()); }
                catch (RuntimeException transientFailure) { Thread.sleep(250); prm.get().setValue(e.getValue()); }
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

    // ---------------------------------------------------------------- geometry helpers

    /** A subset of grid triangles with compacted vertex indices. */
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

    private record Bounds(float x0, float y0, float x1, float y1) {
        static Bounds of(final List<Point2> points) {
            if (points.isEmpty()) throw new IllegalArgumentException("Empty geometry");
            float x0 = Float.POSITIVE_INFINITY, y0 = x0, x1 = Float.NEGATIVE_INFINITY, y1 = x1;
            for (var p : points) { x0 = Math.min(x0, p.x()); y0 = Math.min(y0, p.y()); x1 = Math.max(x1, p.x()); y1 = Math.max(y1, p.y()); }
            return new Bounds(x0, y0, x1, y1);
        }
    }
}
