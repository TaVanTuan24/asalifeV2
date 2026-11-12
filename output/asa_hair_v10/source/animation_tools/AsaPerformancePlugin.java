package local.asa;

import dev.turboism.sdk.cubism.id.*;
import dev.turboism.sdk.cubism.model.*;
import java.util.*;
import java.nio.file.*;

/** Asa-only performance revision: preserves art, accessories and the anchored wrist chain. */
public final class AsaPerformancePlugin extends AsaNaturalPlugin {
    public void enable() {
        action("inspectv6", "20 Inspect Asa v6 source", this::inspectV6);
        action("performv6", "21 Asa hand scale and body arcs v6", this::perform);
        action("posesv6", "22 Capture Asa v6 poses", this::posesV6);
    }
    RotationDeformer rotation(String name) {
        return model.rotationDeformers().all().stream().filter(r -> r.name().equals(name)).findFirst().orElseThrow();
    }
    void inspectV6() throws Exception {
        reset();
        for (var p : model.parameters().all()) log.add("PARAM " + p.id().value() + " " + p.getMinimumValue() + " " + p.getDefaultValue() + " " + p.getMaximumValue());
        for (var d : model.drawables().all()) log.add("MESH " + d.name() + " " + d.id().value() + " " + B.of(base(d)));
        for (var r : model.rotationDeformers().all()) log.add("ROT " + r.name() + " " + r.form());
        for (var w : model.warpDeformers().all()) log.add("WARP " + w.name() + " " + w.grid() + " " + w.authoringSnapshot().axes());
        picture("v6_before");
    }
    void perform() throws Exception {
        if (model.parameters().findById("ParamAsaPerformanceV6").isPresent()) throw new IllegalStateException("V6 already applied");
        if (model.parameters().findById("ParamAsaSleeveV5").isEmpty()) throw new IllegalStateException("Verified Asa v5 required");
        reset();
        tx("Asa palm enlarged around fixed material wrist", () -> {
            var r = rotation("Palm L Placement");
            if (!r.authoringSnapshot().axes().isEmpty()) throw new IllegalStateException("Palm placement unexpectedly parameterized");
            var f = r.form();
            float scale = 1.28f;
            r.replaceForm(new RotationDeformerForm(f.angle(), f.originX()*scale, f.originY()*scale,
                f.scale()*scale, f.reflectedX(), f.reflectedY()));
            log.add("Palm scale ratio="+scale+"; source wrist remains at parent origin");
        });
        for (String name : List.of("Upper Body Warp Z", "Lower Body Warp")) {
            var warp=model.warpDeformers().all().stream().filter(w->w.name().equals(name)).findFirst().orElseThrow();
            tx("Asa weight transfer arc " + name, () -> {
                var s=warp.authoringSnapshot(); var writes=new ArrayList<WarpKeyformPositions>();
                for (var c:s.cells()) {
                    var a=warpValues(s,c.coordinates());float weight=value(a,"ParamWeightShift");
                    if (Math.abs(weight)<.0001f) continue;
                    var f=s.forms().stream().filter(q->q.formGuid().equals(c.formGuid())).findFirst().orElseThrow();
                    var points=new ArrayList<Point2>();
                    for (var p:f.controlPoints()) {
                        if (name.startsWith("Upper")) {
                            var q=rotated(p,432,545,-.9f*weight,1);
                            points.add(new Point2(q.x()+2*weight,q.y()+1.2f*weight*weight));
                        } else {
                            float grounded=1-smooth((p.y()-650)/470);
                            points.add(new Point2(p.x()+7*weight*grounded,
                                p.y()+((p.x()-432)*.009f*weight+1.3f*weight*weight)*grounded));
                        }
                    }
                    writes.add(new WarpKeyformPositions(c.coordinates(),c.formGuid(),points));
                }
                warp.setOrdinaryKeyformPositions(s,writes);
            });
        }
        param("ParamAsaPerformanceV6",0,0,1);
        reset();model.setName("Asa original character performance v6");picture("v6_after");
        log.add("Asa artwork, costume, flower, ribbons and source texture pixels unchanged");
        log.add("No vendor model geometry, textures, parameter IDs or curves imported");
    }
    void posesV6() throws Exception {
        var props=new Properties();try(var input=Files.newInputStream(ctx.paths().stateDir().resolve("v6-poses.properties"))){props.load(input);}
        reset();picture("v6_neutral");
        for(String name:new TreeSet<>(props.stringPropertyNames())) {
            reset();for(String pair:props.getProperty(name).split(",")){var kv=pair.split("=");set(kv[0],Float.parseFloat(kv[1]));}
            picture("v6_"+name);
        }
        reset(); log.add("Captured "+props.size()+" Asa poses");
    }
}
