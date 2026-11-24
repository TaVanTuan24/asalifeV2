package local.asa.outfit;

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
 * Asa outfit models: each outfit is its own copy of the v10 model in output/asa_outfits/<id>/asa.cmo3. The open
 * model's folder holds outfit.tsv (what to change) and source/assets/<mesh>.png (repainted canvas-space textures made
 * by output/asa_outfits/_tools/make_outfits.py). Mesh replacement reuses the v12 method: Turboism binds images only to
 * fresh meshes, so each mesh is recreated with the same triangles, parent, bindings and keyforms (rig drift checked).
 *
 * outfit.tsv, one step per line, run in order; one heavy step per action run (save between runs):
 *   order      <mesh> <drawOrder>                                    draw order on every keyform (light, no return)
 *   retexture  <mesh> <-|Param=value>                                 paint pose of the source render
 *   overlay    <mesh> <png> <drawOrder> <parent deformer> <reference mesh> <nx> <ny>
 *   follow     <mesh> <png> <drawOrder> <holder mesh> <nx> <ny> <x0,y0,x1,y1> <-|Param:min:drawOrder> [-|Param:v0:v1:deg]
 *              [gravity=g] [sway=Param:amp] [counter=Param:key:key...] [pivot=x,y]
 *              rigid prop held by a mesh (fan in a hand): bound to the holder's parameters, every keyform moves it by the
 *              best similarity of the holder's vertices inside the canvas box; the optional rule raises its draw order
 *              on keyforms where Param >= min; the optional twist turns it about the hand by up to deg (clockwise on
 *              screen) as Param goes from v0 to v1 (a wrist turn the hand mesh itself does not have)
 *   sway       <mesh> <param> <amp px> <yTop>                         hem swing on a pendulum parameter (keys -1, 0, 1)
 *   remove     <mesh>
 *   unmark     <mesh>                                                 light: lets a later retexture repaint it again
 *   prune                                                             remove placed images no mesh uses (save, restart)
 *   pack                                                              give unplaced images an atlas slot (repack if full)
 */
public final class AsaOutfitPlugin implements TurboismPlugin {
    private PluginContext ctx;
    private CubismModel model;
    private final List<String> log = new ArrayList<>();
    private static final float EPS = 0.0001f;

    static final Path OUTFITS = Path.of("D:/AndroidStudioProjects/asalifeV2/output/asa_outfits");
    static final String DONE = "asa-outfit";  // user data marking a mesh already on its outfit texture
    // Isolated neutral renders shared by every outfit (all outfits start from the same v10 model).
    static final Map<String, String[]> SOURCES = new LinkedHashMap<>();
    static {
        for (String n : List.of("06_torso_cardigan", "04_arm_R", "05_arm_L", "07_face_neck", "26_shoulder_fill", "03_skirt",
            "27_skirt_front_panel", "02_legs_socks_shoes", "28_thigh_extension", "17_ribbon", "19_blossom_clip", "18_hair_front")) {
            SOURCES.put(n, new String[0]);
        }
        SOURCES.put("22_cuff_L_join", new String[]{"ParamPalmL", "1"});
        SOURCES.put("23_sleeve_L_open", new String[]{"ParamPalmL", "1"});
    }

    /**
     * Outfit folder of the open model. Turboism may not report the document path, so fall back to the project
     * folder, then to output/asa_outfits/_current.txt (the outfit id, written before opening that model).
     */
    private Path dir() throws java.io.IOException {
        final var cubism = ctx.cubism();
        Optional<Path> p = cubism.activeDocument().flatMap(d -> d.filePath()).map(Path::getParent);
        if (p.isEmpty() || !Files.exists(p.get().resolve("outfit.tsv"))) p = cubism.activeProject().flatMap(x -> x.projectDirectory());
        if (p.isEmpty() || !Files.exists(p.get().resolve("outfit.tsv"))) {
            p = Optional.of(OUTFITS.resolve(Files.readString(OUTFITS.resolve("_current.txt")).trim()));
        }
        if (!Files.exists(p.get().resolve("outfit.tsv"))) throw new IllegalStateException("no outfit.tsv in " + p.get());
        return p.get();
    }

    private Path assets() throws java.io.IOException { return dir().resolve("source/assets"); }

    private String outfit() throws java.io.IOException { return dir().getFileName().toString(); }

    public void init(final PluginContext context) { this.ctx = context; }

    public void enable() {
        action("sources", "1 Render shared sources", this::renderSources);
        action("apply", "2 Apply outfit step", this::applyStep);
        action("verify", "3 Verify outfit", this::verify);
        action("render", "4 Render QA frames", this::renderFrames);
    }

    // ---------------------------------------------------------------- plumbing

    private void action(final String suffix, final String label, final Work work) {
        final String id = "asa.outfit." + suffix;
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
                    ctx.logger().error("Asa outfit " + suffix + " failed: " + failure);
                }
                try { save(suffix + "-result.txt"); } catch (Exception ignoredWrite) { }
            }))));
        ctx.disposableScope().register(ctx.menus().contribute(
            MenuRegistry.MenuContribution.of("Asa Outfit/" + label, id, 900)));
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
        // The plan must place every issued texture exactly once. Images of meshes removed earlier stop being issued,
        // so their old slots go; an issued texture without a slot gets one.
        final Map<String, TextureAtlasPlacement> byId = new LinkedHashMap<>();
        final Set<String> issued = new HashSet<>();
        for (var item : snap.items()) issued.add(item.textureId());
        for (var p : placements) if (issued.contains(p.textureId())) byId.put(p.textureId(), p);
        final int stale = placements.size() - byId.size();
        placements.clear();
        placements.addAll(byId.values());
        try {
            for (var item : snap.items()) {
                if (!byId.containsKey(item.textureId())) {
                    placements.add(freeSlot(placements, item.textureId(), item.width(), item.height()));
                    log.add("ATLAS slot for unplaced " + item.textureId());
                }
            }
        } catch (IllegalStateException full) {
            // The page is fragmented by the old images every retexture keeps: lay every item out again, tallest first.
            placements.clear();
            placements.addAll(repack(snap.items(), current.pageWidth(), current.pageHeight()));
            log.add("ATLAS repacked all " + placements.size() + " items (" + full.getMessage() + ")");
        }
        if (stale > 0) log.add("ATLAS dropped " + stale + " stale slot(s)");
        final var plan = TextureAtlasLayoutPlan.currentPage(current.pageWidth(), current.pageHeight(), placements, current.scale());
        final var result = ctx.cubism().textureAtlasLayouts().apply(snap.target(), plan);
        log.add("ATLAS apply " + result + " placements=" + placements.size());
        if (result.status().isEmpty()) throw new IllegalStateException("atlas apply failed: " + result);
        model.update();
    }

    /** Shelf packing of all items on page 0, tallest first, 6 px apart. */
    private static List<TextureAtlasPlacement> repack(final List<TextureAtlasLayoutItem> items, final int pageW, final int pageH) {
        final List<TextureAtlasLayoutItem> order = new ArrayList<>(items);
        order.sort((a, b) -> Integer.compare(b.height(), a.height()));
        final List<TextureAtlasPlacement> out = new ArrayList<>();
        int x = 6, y = 6, shelf = 0;
        for (var it : order) {
            if (x + it.width() + 6 > pageW) { x = 6; y += shelf + 6; shelf = 0; }
            if (y + it.height() + 6 > pageH) throw new IllegalStateException("atlas page too small even after repacking");
            out.add(new TextureAtlasPlacement(it.textureId(), 0, x, y, it.width(), it.height(), false));
            x += it.width() + 6;
            shelf = Math.max(shelf, it.height());
        }
        return out;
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

    /** Isolated renders of every mesh an outfit may repaint, into output/asa_outfits/_src (paint sources). */
    private void renderSources() throws Exception {
        final Path out = OUTFITS.resolve("_src");
        Files.createDirectories(out);
        for (var e : SOURCES.entrySet()) {
            pose(e.getValue());
            pictureOnly("src_" + e.getKey(), Set.of(e.getKey()));
            Files.copy(ctx.paths().stateDir().resolve("src_" + e.getKey() + ".png"), out.resolve("src_" + e.getKey() + ".png"),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            log.add("MESH " + describe(mesh(e.getKey())));
        }
        reset();
        picture("before_neutral");
        Files.copy(ctx.paths().stateDir().resolve("before_neutral.png"), out.resolve("before_neutral.png"),
            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    /** Runs outfit.tsv up to and including the next heavy step (retexture, overlay, remove). */
    private void applyStep() throws Exception {
        reset();
        final List<String> lines = Files.readAllLines(dir().resolve("outfit.tsv"));
        final List<TextureAtlasPlacement> placements = new ArrayList<>(layout().currentPlan().placements());
        log.add("OUTFIT " + outfit());
        for (String line : lines) {
            if (line.isBlank() || line.startsWith("#")) continue;
            final String[] f = line.trim().split("\t");  // tab separated: deformer names contain spaces
            switch (f[0]) {
                case "order" -> {
                    if (mesh(f[1]).drawOrder() != Integer.parseInt(f[2])) drawOrderAll(mesh(f[1]), Integer.parseInt(f[2]));
                }
                case "retexture" -> {
                    if (DONE.equals(mesh(f[1]).userData())) continue;
                    final String[] pose = f[2].equals("-") ? new String[0] : f[2].split("=");
                    retexture(f[1], pose, placements, DONE);
                    applyAtlas(placements);
                    log.add("NEW " + describe(mesh(f[1])));
                    log.add("NEXT run continues after: " + line);
                    return;
                }
                case "overlay" -> {
                    if (optionalMesh(f[1]).isPresent()) continue;
                    overlay(f[1], f[2], Integer.parseInt(f[3]), f[4], f[5], Integer.parseInt(f[6]), Integer.parseInt(f[7]), placements);
                    applyAtlas(placements);
                    log.add("NEW " + describe(mesh(f[1])));
                    log.add("NEXT run continues after: " + line);
                    return;
                }
                case "follow" -> {
                    if (optionalMesh(f[1]).isPresent()) continue;
                    follow(f[1], f[2], Integer.parseInt(f[3]), f[4], Integer.parseInt(f[5]), Integer.parseInt(f[6]), f[7], f[8],
                        f.length > 9 ? f[9] : "-", f.length > 10 ? List.of(f).subList(10, f.length) : List.of(), placements);
                    applyAtlas(placements);
                    log.add("NEW " + describe(mesh(f[1])));
                    log.add("NEXT run continues after: " + line);
                    return;
                }
                case "sway" -> {
                    if (mesh(f[1]).authoringSnapshot().axes().stream().anyMatch(a -> a.parameterId().value().equals(f[2]))) continue;
                    sway(f[1], f[2], Float.parseFloat(f[3]), Float.parseFloat(f[4]));
                    log.add("NEW " + describe(mesh(f[1])));
                    log.add("NEXT run continues after: " + line);
                    return;
                }
                case "unmark" -> {
                    if (DONE.equals(mesh(f[1]).userData())) { mesh(f[1]).setUserData(""); log.add("UNMARKED " + f[1]); }
                }
                case "prune" -> {
                    // Images of replaced or removed meshes keep their atlas slots until removed. Removing a model image
                    // drops Turboism's atlas snapshot for the session: save, restart Cubism, then run "pack".
                    if (pruneImages() == 0) continue;
                    log.add("NEXT save, restart Cubism, then continue after: " + line);
                    return;
                }
                case "pack" -> {
                    final Set<String> placed = new HashSet<>();
                    for (var p : layout().currentPlan().placements()) placed.add(p.textureId());
                    if (layout().items().stream().allMatch(i -> placed.contains(i.textureId()))
                        && placements.size() == layout().items().size()) continue;
                    applyAtlas(placements);
                    log.add("NEXT run continues after: " + line);
                    return;
                }
                case "remove" -> {
                    if (optionalMesh(f[1]).isEmpty()) continue;
                    model.drawables().remove(mesh(f[1]));
                    model.update();
                    log.add("REMOVED " + f[1]);
                    log.add("NEXT run continues after: " + line);
                    return;
                }
                default -> throw new IllegalStateException("unknown outfit step: " + line);
            }
        }
        model.setName("Asa outfit " + outfit());
        log.add("DONE outfit " + outfit() + " applied");
    }

    /**
     * Removes model images that hold an atlas slot but that no art mesh samples (left by replaced or removed meshes).
     * Images without a slot are never touched: a mesh created in a run whose atlas apply failed is bound to one, and
     * texture relations only report bindings for placed images.
     */
    private int pruneImages() {
        final Set<String> used = new HashSet<>();
        for (var x : model.textures().relations().artMeshInputs()) {
            for (var in : x.inputs()) in.modelImageId().ifPresent(id -> used.add(id.value()));
        }
        final Set<String> placed = new HashSet<>();
        for (var p : layout().currentPlan().placements()) placed.add(p.textureId());
        final List<String> doomed = new ArrayList<>();
        for (var item : layout().items()) {
            if (!used.contains(item.textureId()) && placed.contains(item.textureId())) {
                doomed.add(item.textureId());
                log.add("PRUNE image " + item.textureId() + " " + item.width() + "x" + item.height());
            }
        }
        for (String id : doomed) model.textures().removeModelImage(new ModelImageId(id));
        model.update();
        log.add("PRUNE removed " + doomed.size() + " images (" + used.size() + " bound)");
        return doomed.size();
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
        final BufferedImage img = ImageIO.read(assets().resolve(name + ".png").toFile());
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

        final String tmp = name + "_new";
        final int order = snap.forms().stream().filter(f -> f.formGuid().equals(neutralCell(snap).formGuid())).findFirst().orElseThrow().drawOrder();
        model.drawables().createWithSourceGeometry(tmp, rootPart(), order, new ArtMeshGeometry(src, uv, geo.triangleIndices()), base(old));
        model.update();
        model.textures().registerImageAndBind(
            AuthorizedImageContent.ofDimensionsBounded(bytes.toByteArray(), "Asa outfit " + name, w, h), mesh(tmp).id());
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
        // Keyform opacities (the open palm is switched on by its own keyforms): setOpacity writes the keyform at the
        // current parameter values, so visit each keyform and copy what the old mesh has there.
        int opacityKeys = 0;
        for (var cell : ns.cells()) {
            for (var c : cell.coordinates()) {  // exact key values: values() rounds, and 1/6 steps must land on the key
                set(ns.axes().stream().filter(a -> a.parameterGuid().equals(c.parameterGuid())).findFirst().orElseThrow()
                    .parameterId().value(), c.value());
            }
            model.update();
            final float o = old.getOpacity();
            if (Math.abs(mesh(tmp).getOpacity() - o) > 1e-4f) { mesh(tmp).setOpacity(o); opacityKeys++; }
        }
        reset();

        final List<List<Point2>> after = poseSamples(mesh(tmp));
        double drift = 0;
        for (int k = 0; k < before.size(); k++) for (int i = 0; i < before.get(k).size(); i++) {
            drift = Math.max(drift, Math.hypot(after.get(k).get(i).x() - before.get(k).get(i).x(), after.get(k).get(i).y() - before.get(k).get(i).y()));
        }
        log.add("RETEXTURE " + name + " crop=" + x0 + "," + y0 + " " + w + "x" + h + " keyforms=" + positions.size()
            + " opacityKeysCopied=" + opacityKeys + " rigDrift=" + String.format("%.4f", drift));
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
    private void overlay(final String name, final String file, final int order, final String parentName,
                         final String referenceMesh, final int nx, final int ny,
                         final List<TextureAtlasPlacement> placements) throws Exception {
        final DeformerId parent = deformerIdByName(parentName);
        // The canvas->local map is fitted on the reference, so it is only valid for the reference's own parent.
        if (!mesh(referenceMesh).parentDeformerId().map(parent::equals).orElse(false)) {
            throw new IllegalStateException(referenceMesh + " is not a child of " + parentName);
        }
        gridMesh(name, file, order, parent, referenceMesh, nx, ny, placements);
    }

    private DeformerId deformerIdByName(final String name) {
        for (var w : model.warpDeformers().all()) if (w.name().equals(name)) return w.id();
        for (var r : model.rotationDeformers().all()) if (r.name().equals(name)) return r.id();
        throw new NoSuchElementException("deformer " + name);
    }

    /** Textured grid mesh over the inked part of a canvas PNG, under `parent`, placed via an affine fitted on `referenceMesh`. */
    private void gridMesh(final String name, final String file, final int order, final DeformerId parent,
                          final String referenceMesh, final int nx, final int ny,
                          final List<TextureAtlasPlacement> placements) throws Exception {
        final String parentName = parent.value();
        final BufferedImage canvasImage = ImageIO.read(assets().resolve(file).toFile());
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
        log.add("AFFINE " + name + " canvas->" + parentName + " residual=" + toLocal.residual(evaluated(ref), base(ref)));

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
            AuthorizedImageContent.ofDimensionsBounded(bytes.toByteArray(), "Asa outfit " + name, w, h), d.id());
        d.setCulling(false);
        d.setDrawOrder(order);
        d.setParent(deformer(parent), -1);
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

    /**
     * A rigid prop held by a mesh: a grid mesh under the holder's parent, bound to the holder's parameters. On every
     * keyform the prop moves by the least-squares similarity mapping the holder's vertices inside the canvas box (default
     * pose) from the default form to that keyform, so it stays in the hand however the hand is posed. Turns (twist,
     * gravity) pivot on the holder vertices in the top quarter of the box: the wrist for a hand, the elbow for a sleeve.
     * Options: gravity=g counter-rotates by g x the holder's own turn (a hanging sleeve stays hanging);
     * sway=Param:amp adds a pendulum axis (keys -1, 0, 1; created if missing) swinging the lower part by amp canvas px;
     * counter=Param:keys binds Param too and also undoes gravity x the canvas turn Param gives the holder through a
     * deformer above it (the upper-arm rotation), measured on the holder at each key; pivot=x,y turns about that canvas
     * point (default pose, carried by the holder's similarity) instead of the top-quarter vertices.
     */
    private void follow(final String name, final String file, final int order, final String holderName, final int nx, final int ny,
                        final String box, final String rule, final String twist, final List<String> options,
                        final List<TextureAtlasPlacement> placements) throws Exception {
        final Drawable holder = mesh(holderName);
        gridMesh(name, file, order, holder.parentDeformerId().orElseThrow(), holderName, nx, ny, placements);
        final float[] b = new float[4];
        final String[] parts = box.split(",");
        for (int i = 0; i < 4; i++) b[i] = Float.parseFloat(parts[i]);
        final List<Point2> canvas = evaluated(holder);
        final List<Integer> picked = new ArrayList<>(), top = new ArrayList<>();
        for (int i = 0; i < canvas.size(); i++) {
            final Point2 p = canvas.get(i);
            if (p.x() >= b[0] && p.x() <= b[2] && p.y() >= b[1] && p.y() <= b[3]) {
                picked.add(i);
                if (p.y() <= b[1] + 0.25f * (b[3] - b[1])) top.add(picked.size() - 1);
            }
        }
        if (picked.size() < 3) throw new IllegalStateException(holderName + ": only " + picked.size() + " vertices in " + box);
        if (top.isEmpty()) for (int k = 0; k < picked.size(); k++) top.add(k);
        final String[] r = rule.equals("-") ? null : rule.split(":");
        final String[] tw = twist.equals("-") ? null : twist.split(":");
        double gravity = 0;
        String swayParam = null, counterParam = null;
        Point2 pivotCanvas = null;
        float swayAmp = 0;
        final List<Float> counterKeys = new ArrayList<>();
        for (String o : options) {
            if (o.startsWith("gravity=")) gravity = Double.parseDouble(o.substring(8));
            else if (o.startsWith("sway=")) { final String[] sw = o.substring(5).split(":"); swayParam = sw[0]; swayAmp = Float.parseFloat(sw[1]); }
            else if (o.startsWith("pivot=")) {
                final String[] pv = o.substring(6).split(",");
                pivotCanvas = new Point2(Float.parseFloat(pv[0]), Float.parseFloat(pv[1]));
            }
            else if (o.startsWith("counter=")) {
                final String[] cw = o.substring(8).split(":");
                counterParam = cw[0];
                for (int i = 1; i < cw.length; i++) counterKeys.add(Float.parseFloat(cw[i]));
            }
            else throw new IllegalArgumentException("unknown follow option " + o);
        }
        // Screen-clockwise in canvas is clockwise in the parent's local frame unless that frame is mirrored.
        final Affine toLocal = Affine.fit(canvas, base(holder));
        final double handed = Math.signum(toLocal.a() * toLocal.e() - toLocal.b() * toLocal.d());
        final Point2 pivot0 = pivotCanvas == null ? null : toLocal.apply(pivotCanvas);  // explicit pivot, holder-local
        final var hs = holder.authoringSnapshot();
        final List<Point2> h0 = pick(base(holder), picked);
        final Drawable d = mesh(name);
        for (var axis : hs.axes()) bind(ParameterBindingTarget.artMesh(d.id()), axis.parameterId().value(), axis.keys());
        final List<Point2> ownCanvas = evaluated(d);
        float pivotY = 0, bottomY = Float.NEGATIVE_INFINITY;
        for (int k : top) pivotY += canvas.get(picked.get(k)).y();
        pivotY /= top.size();
        for (Point2 c : ownCanvas) bottomY = Math.max(bottomY, c.y());
        if (swayParam != null) {
            final String id = swayParam;
            if (model.parameters().findById(id).isEmpty()) {
                model.parameters().create(new ParameterDefinition(new ParameterId(id), id, -1, 0, 1, ParameterType.NORMAL, false));
                log.add("PARAM created " + id);
            }
            bind(ParameterBindingTarget.artMesh(d.id()), id, List.of(-1f, 0f, 1f));
        }
        // counter: a deformer above the holder (the upper-arm rotation) turns the whole subtree; measure that canvas turn
        // on the holder's vertices at each key and undo gravity x it, so a hanging sleeve keeps hanging.
        final Map<Float, Double> counterTurn = new TreeMap<>();
        if (counterParam != null) {
            final List<Point2> c0 = pick(canvas, picked);
            for (float k : counterKeys) {
                set(counterParam, k);
                final Similarity sc = Similarity.fit(c0, pick(evaluated(holder), picked));
                counterTurn.put(k, Math.atan2(sc.b(), sc.a()));
            }
            reset();
            bind(ParameterBindingTarget.artMesh(d.id()), counterParam, counterKeys);
        }
        final var ns = mesh(name).authoringSnapshot();
        final String neutral = neutralCell(ns).formGuid();
        final List<Point2> p0 = base(mesh(name));
        final List<ArtMeshKeyformPositions> positions = new ArrayList<>();
        final List<ArtMeshKeyformDrawOrder> orders = new ArrayList<>();
        double worst = 0;
        for (var cell : ns.cells()) {
            if (cell.formGuid().equals(neutral)) continue;
            final Map<String, Float> want = values(ns.axes(), cell.coordinates());
            final Map<String, Float> wantHolder = new TreeMap<>(want);
            final Float swayValue = swayParam == null ? null : wantHolder.remove(swayParam);
            final float sv = swayValue == null ? 0f : swayValue;
            final Float counterValue = counterParam == null ? null : wantHolder.remove(counterParam);
            double phi = 0;  // canvas turn of the holder caused by the counter parameter at this key
            if (counterValue != null) {
                float best = Float.MAX_VALUE;
                for (var e : counterTurn.entrySet()) {
                    if (Math.abs(e.getKey() - counterValue) < best) { best = Math.abs(e.getKey() - counterValue); phi = e.getValue(); }
                }
            }
            final var match = hs.cells().stream().filter(c -> wantHolder.equals(values(hs.axes(), c.coordinates()))).findFirst()
                .orElseThrow(() -> new IllegalStateException(holderName + ": no keyform for " + wantHolder));
            final List<Point2> h1 = pick(hs.forms().stream().filter(f -> f.formGuid().equals(match.formGuid())).findFirst().orElseThrow().positions(), picked);
            final Similarity s = Similarity.fit(h0, h1);
            worst = Math.max(worst, s.residual(h0, h1));
            double turn = -gravity * Math.atan2(s.b(), s.a()) - gravity * handed * phi;
            if (tw != null) {
                final float v0 = Float.parseFloat(tw[1]), v1 = Float.parseFloat(tw[2]);
                turn += handed * Math.toRadians(Double.parseDouble(tw[3])) * smooth((want.getOrDefault(tw[0], v0) - v0) / (v1 - v0));
            }
            double cx = 0, cy = 0;
            if (pivot0 != null) { final Point2 pk = s.apply(pivot0); cx = pk.x(); cy = pk.y(); }
            else {
                for (int k : top) { cx += h1.get(k).x(); cy += h1.get(k).y(); }
                cx /= top.size(); cy /= top.size();
            }
            final double ct = Math.cos(turn), st = Math.sin(turn);
            final List<Point2> moved = new ArrayList<>(p0.size());
            for (int i = 0; i < p0.size(); i++) {
                final Point2 q = s.apply(p0.get(i));  // then turn about the pivot (wrist or elbow)
                final double dx = q.x() - cx, dy = q.y() - cy;
                double x = cx + ct * dx - st * dy, y = cy + st * dx + ct * dy;
                if (sv != 0f) {  // pendulum: canvas-sideways offset growing toward the bottom, converted to local
                    final float t = (float) Math.pow(Math.max(0f, Math.min(1f, (ownCanvas.get(i).y() - pivotY) / Math.max(1f, bottomY - pivotY))), 1.4);
                    final float ox0 = swayAmp * sv * t, oy0 = -Math.abs(sv) * swayAmp * 0.12f * t;
                    // the parent frame is turned by phi on canvas: undo that so the swing stays canvas-sideways
                    final double ox = Math.cos(phi) * ox0 + Math.sin(phi) * oy0, oy = -Math.sin(phi) * ox0 + Math.cos(phi) * oy0;
                    x += toLocal.a() * ox + toLocal.b() * oy;
                    y += toLocal.d() * ox + toLocal.e() * oy;
                }
                moved.add(new Point2((float) x, (float) y));
            }
            positions.add(new ArtMeshKeyformPositions(cell.coordinates(), cell.formGuid(), moved));
            final boolean raised = r != null && want.getOrDefault(r[0], Float.NEGATIVE_INFINITY) >= Float.parseFloat(r[1]) - EPS;
            orders.add(new ArtMeshKeyformDrawOrder(cell.coordinates(), cell.formGuid(), raised ? Integer.parseInt(r[2]) : order));
        }
        mesh(name).setOrdinaryKeyforms(ns, positions, orders);
        model.update();
        log.add("FOLLOW " + name + " holder=" + holderName + " vertices=" + picked.size() + " pivotVerts=" + top.size()
            + " keyforms=" + positions.size() + " worstFitResidual=" + String.format("%.3f", worst) + " (holder-local units)"
            + (r == null ? "" : " rule=" + rule) + (tw == null ? "" : " twist=" + twist + " handed=" + handed)
            + (options.isEmpty() ? "" : " options=" + options)
            + (counterTurn.isEmpty() ? "" : " counterTurnDeg=" + counterTurn.entrySet().stream()
                .map(e -> e.getKey() + ":" + String.format("%.1f", Math.toDegrees(e.getValue()))).toList()));
    }

    private static List<Point2> pick(final List<Point2> all, final List<Integer> idx) {
        final List<Point2> out = new ArrayList<>(idx.size());
        for (int i : idx) out.add(all.get(i));
        return out;
    }

    /**
     * Binds a mesh to a pendulum parameter (keys -1, 0, 1). At +-1 each vertex moves sideways by amp canvas px, weighted
     * by smoothstep from yTop down to the mesh bottom, and the hem lifts a little: the top stays put, the hem swings.
     */
    private void sway(final String name, final String param, final float amp, final float yTop) throws Exception {
        reset();
        final Drawable d = mesh(name);
        final List<Point2> canvas = evaluated(d);
        final List<Point2> local = base(d);
        final Affine toLocal = Affine.fit(canvas, local);
        final Bounds bb = Bounds.of(canvas);
        final float yBottom = bb.y1(), cx = (bb.x0() + bb.x1()) / 2f, half = (bb.x1() - bb.x0()) / 2f;
        bind(ParameterBindingTarget.artMesh(d.id()), param, List.of(-1f, 0f, 1f));
        final var ns = mesh(name).authoringSnapshot();
        final String neutral = neutralCell(ns).formGuid();
        final List<ArtMeshKeyformPositions> positions = new ArrayList<>();
        final List<ArtMeshKeyformDrawOrder> orders = new ArrayList<>();
        for (var cell : ns.cells()) {
            if (cell.formGuid().equals(neutral)) continue;
            final float v = values(ns.axes(), cell.coordinates()).get(param);
            final List<Point2> pts = new ArrayList<>(canvas.size());
            for (Point2 c : canvas) {
                final float t = smooth((c.y() - yTop) / (yBottom - yTop));
                // Cloth, not a rigid swing: the hem trails (t^1.5) and the side it swings toward flares out further.
                final float side = (c.x() - cx) / half * Math.signum(v);
                final float dx = amp * v * ((float) Math.pow(t, 1.5) + 0.35f * t * t * side);
                pts.add(toLocal.apply(new Point2(c.x() + dx, c.y() - Math.abs(v) * amp * 0.15f * t * t)));
            }
            positions.add(new ArtMeshKeyformPositions(cell.coordinates(), cell.formGuid(), pts));
            orders.add(new ArtMeshKeyformDrawOrder(cell.coordinates(), cell.formGuid(), d.drawOrder()));
        }
        mesh(name).setOrdinaryKeyforms(ns, positions, orders);
        model.update();
        log.add("SWAY " + name + " " + param + " amp=" + amp + " yTop=" + yTop + " yBottom=" + yBottom
            + " canvas->local residual=" + String.format("%.4f", toLocal.residual(canvas, local)));
    }

    private static float smooth(final float x) {
        final float t = Math.max(0f, Math.min(1f, x));
        return t * t * (3 - 2 * t);
    }

    /** q = [a -b; b a] p + (tx, ty): rotation + uniform scale + translation. */
    private record Similarity(double a, double b, double tx, double ty) {
        Point2 apply(final Point2 p) {
            return new Point2((float) (a * p.x() - b * p.y() + tx), (float) (b * p.x() + a * p.y() + ty));
        }

        double residual(final List<Point2> from, final List<Point2> to) {
            double worst = 0;
            for (int i = 0; i < from.size(); i++) {
                final Point2 q = apply(from.get(i));
                worst = Math.max(worst, Math.hypot(q.x() - to.get(i).x(), q.y() - to.get(i).y()));
            }
            return worst;
        }

        /** Least-squares (Procrustes) similarity from -> to. */
        static Similarity fit(final List<Point2> from, final List<Point2> to) {
            double fx = 0, fy = 0, gx = 0, gy = 0;
            final int n = from.size();
            for (int i = 0; i < n; i++) { fx += from.get(i).x(); fy += from.get(i).y(); gx += to.get(i).x(); gy += to.get(i).y(); }
            fx /= n; fy /= n; gx /= n; gy /= n;
            double sa = 0, sb = 0, ss = 0;
            for (int i = 0; i < n; i++) {
                final double px = from.get(i).x() - fx, py = from.get(i).y() - fy, qx = to.get(i).x() - gx, qy = to.get(i).y() - gy;
                sa += px * qx + py * qy;
                sb += px * qy - py * qx;
                ss += px * px + py * py;
            }
            final double a = sa / ss, b = sb / ss;
            return new Similarity(a, b, gx - (a * fx - b * fy), gy - (b * fx + a * fy));
        }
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
        final Path qa = dir().resolve("qa");
        Files.createDirectories(qa);
        final Set<String> ids = new HashSet<>();
        for (var d : model.drawables().all()) ids.add(d.id().value());
        int dangling = 0;
        for (var d : model.drawables().all()) {
            log.add("MESH " + describe(d));
            for (var m : d.maskIds()) if (!ids.contains(m.value())) { dangling++; log.add("DANGLING mask " + m.value() + " on " + d.name()); }
        }
        log.add("MASKS dangling=" + dangling);
        final Map<String, String[]> poses = new LinkedHashMap<>();
        poses.put("neutral", new String[0]);
        poses.put("AngleXm30", new String[]{"ParamAngleX", "-30"});
        poses.put("AngleXp30", new String[]{"ParamAngleX", "30"});
        poses.put("AngleYm30", new String[]{"ParamAngleY", "-30"});
        poses.put("AngleZp30", new String[]{"ParamAngleZ", "30"});
        poses.put("BodyAngleXp10", new String[]{"ParamBodyAngleX", "10"});
        poses.put("BodyAngleZm10", new String[]{"ParamBodyAngleZ", "-10"});
        poses.put("ArmLp75", new String[]{"ParamArmL", "0.75"});
        poses.put("ElbowLp100", new String[]{"ParamElbowL", "1"});
        poses.put("ElbowRp100", new String[]{"ParamElbowR", "1"});
        poses.put("PalmLp100", new String[]{"ParamPalmL", "1"});
        poses.put("KneeFree", new String[]{"ParamFreeKnee", "1"});
        for (var e : poses.entrySet()) {
            try {
                pose(e.getValue());
                final String name = outfit() + "_pose_" + e.getKey();
                picture(name);
                Files.copy(ctx.paths().stateDir().resolve(name + ".png"), qa.resolve("pose_" + e.getKey() + ".png"),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                log.add("POSE " + e.getKey() + " ok");
            } catch (RuntimeException failure) {
                log.add("POSE " + e.getKey() + " skipped: " + failure.getMessage());
            }
        }
        reset();
        Files.writeString(qa.resolve("verify-result.txt"), String.join("\n", log));
    }

    /**
     * Renders <outfit>/qa/frames/request.tsv (first row "w h", then "clip frame Param=value ..."; written by the QA frame
     * script) into qa/frames/<clip>/<frame>.png. Resumable; stops after 150 frames because renderPixels leaks memory.
     */
    private void renderFrames() throws Exception {
        final Path dir = dir().resolve("qa/frames");
        final List<String> rows = Files.readAllLines(dir.resolve("request.tsv"));
        final String[] size = rows.get(0).split("\t");
        final int w = Integer.parseInt(size[0]), h = Integer.parseInt(size[1]);
        int count = 0, skipped = 0;
        // Each setValue is an authoring transaction: only touch parameters whose value changes.
        final Map<String, Float> current = new HashMap<>();
        for (var prm : model.parameters().all()) current.put(prm.id().value(), prm.getValue());
        for (String row : rows.subList(1, rows.size())) {
            if (row.isBlank()) continue;
            final String[] cells = row.split("\t");
            final Path out = dir.resolve(cells[0]);
            final Path file = out.resolve(String.format("%04d.png", Integer.parseInt(cells[1])));
            if (Files.exists(file)) { skipped++; continue; }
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
