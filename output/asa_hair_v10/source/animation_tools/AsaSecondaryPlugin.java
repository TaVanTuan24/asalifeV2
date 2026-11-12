package local.asa;
import dev.turboism.sdk.cubism.model.*;
import java.util.*;
public final class AsaSecondaryPlugin extends AsaNaturalPlugin {
 public void enable(){action("secondaryv7","23 Asa hair and cloth follow-through v7",this::apply);}
 void apply()throws Exception{
  if(model.parameters().findById("ParamAsaSecondaryV7").isPresent())throw new IllegalStateException("Already applied");
  reset();
  for(var item:List.of(new String[]{"18_hair_front","3.2"},new String[]{"01_hair_back","3.5"},new String[]{"17_ribbon","2.8"},new String[]{"03_skirt","3.2"},new String[]{"19_blossom_clip","1.5"})){
   var d=mesh(item[0]);var neutral=base(d);float gain=Float.parseFloat(item[1]);
   tx("Follow-through "+item[0],()->{var s=d.authoringSnapshot();var writes=new ArrayList<ArtMeshKeyformPositions>();
    for(var c:s.cells()){if(c.coordinates().stream().allMatch(q->s.axes().stream().anyMatch(a->a.parameterGuid().equals(q.parameterGuid())&&Math.abs(q.value()-a.defaultValue())<.0001)))continue;var f=s.forms().stream().filter(q->q.formGuid().equals(c.formGuid())).findFirst().orElseThrow();var points=new ArrayList<Point2>();
     for(int i=0;i<neutral.size();i++){var a=neutral.get(i);var b=f.positions().get(i);points.add(new Point2(a.x()+(b.x()-a.x())*gain,a.y()+(b.y()-a.y())*gain));}
     writes.add(new ArtMeshKeyformPositions(c.coordinates(),c.formGuid(),points));}d.setOrdinaryKeyformPositions(s,writes);
   });
  }
  var w=model.warpDeformers().all().stream().filter(x->x.name().equals("Breath")).findFirst().orElseThrow();
  tx("Readable cardigan breathing",()->{var s=w.authoringSnapshot();var nc=s.cells().stream().filter(c->c.coordinates().stream().allMatch(q->q.value()==0)).findFirst().orElseThrow();var b=s.forms().stream().filter(f->f.formGuid().equals(nc.formGuid())).findFirst().orElseThrow().controlPoints();var writes=new ArrayList<WarpKeyformPositions>();for(var c:s.cells()){if(c.coordinates().stream().allMatch(q->s.axes().stream().anyMatch(a->a.parameterGuid().equals(q.parameterGuid())&&Math.abs(q.value()-a.defaultValue())<.0001)))continue;var f=s.forms().stream().filter(x->x.formGuid().equals(c.formGuid())).findFirst().orElseThrow().controlPoints();var pts=new ArrayList<Point2>();for(int i=0;i<b.size();i++)pts.add(new Point2(b.get(i).x()+2*(f.get(i).x()-b.get(i).x()),b.get(i).y()+2*(f.get(i).y()-b.get(i).y())));writes.add(new WarpKeyformPositions(c.coordinates(),c.formGuid(),pts));}w.setOrdinaryKeyformPositions(s,writes);});
  param("ParamAsaSecondaryV7",0,0,1);reset();model.setName("Asa coordinated secondary motion v7");log.add("Hair roots and skirt waist preserve neutral; palm and wrist unchanged");
 }
}
