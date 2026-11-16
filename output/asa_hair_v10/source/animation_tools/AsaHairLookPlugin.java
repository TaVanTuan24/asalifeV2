package local.asa;
import dev.turboism.sdk.cubism.id.*;
import dev.turboism.sdk.cubism.model.*;
import java.util.*;
public final class AsaHairLookPlugin extends AsaNaturalPlugin {
 public void enable(){action("hairlookv8","24 Layered hair and neck alignment v8",this::apply);}
 void apply()throws Exception{
  if(model.parameters().findById("ParamAsaHairV8").isPresent())throw new IllegalStateException("Already applied");reset();
  param("ParamHairTip",-1,0,1);
  for(String name:List.of("18_hair_front","01_hair_back")){
   var d=mesh(name);var rest=base(d);B bounds=B.of(rest);float back=name.startsWith("01")?1.15f:1;
   tx("Independent hair side and tip bends "+name,()->{
    bind(ParameterBindingTarget.artMesh(d.id()),"ParamHairSide",-1,0,1);bind(ParameterBindingTarget.artMesh(d.id()),"ParamHairTip",-1,0,1);
    var s=d.authoringSnapshot();var writes=new ArrayList<ArtMeshKeyformPositions>();
    for(var c:s.cells()){var a=values(c.coordinates(),s.axes());float side=value(a,"ParamHairSide"),tip=value(a,"ParamHairTip");if(side==0&&tip==0)continue;
     var f=s.forms().stream().filter(q->q.formGuid().equals(c.formGuid())).findFirst().orElseThrow();var pts=new ArrayList<Point2>();
     for(int i=0;i<rest.size();i++){var p=rest.get(i);var q=f.positions().get(i);float v=(p.y()-bounds.y0())/bounds.h(),u=(p.x()-bounds.cx())/(bounds.w()/2),root=smooth((v-.18f)/.82f),ends=smooth((v-.45f)/.55f);
      float dx=back*(side*10*root*(.35f+.65f*Math.abs(u))+tip*8*ends*(float)Math.sin(v*7+u*1.8));
      float dy=tip*3*ends*(float)Math.sin(u*3+v*4)+side*1.5f*root*u;
      pts.add(new Point2(q.x()+dx,q.y()+dy));}
     writes.add(new ArtMeshKeyformPositions(c.coordinates(),c.formGuid(),pts));}d.setOrdinaryKeyformPositions(s,writes);
   });
  }
  tx("Keep yaw anchored at neck",()->{var r=model.rotationDeformers().all().stream().filter(x->x.name().equals("Face Rotation")).findFirst().orElseThrow();var s=r.authoringSnapshot();var writes=new ArrayList<RotationKeyformForm>();for(var c:s.cells()){var a=rotValues(s,c.coordinates());float x=value(a,"ParamAngleX");if(x==0)continue;var f=s.forms().stream().filter(q->q.formGuid().equals(c.formGuid())).findFirst().orElseThrow().value();writes.add(new RotationKeyformForm(c.coordinates(),c.formGuid(),new RotationDeformerForm(f.angle(),f.originX()-.42f*x,f.originY(),f.scale()/(1-Math.abs(x)*.00035f),f.reflectedX(),f.reflectedY())));}r.setOrdinaryKeyformForms(s,writes);});
  var face=model.warpDeformers().all().stream().filter(x->x.name().equals("Face Warp")).findFirst().orElseThrow();
  tx("Limited yaw within face above fixed neck",()->{bind(ParameterBindingTarget.warpDeformer(face.id()),"ParamAngleX",-30,0,30);var s=face.authoringSnapshot();var writes=new ArrayList<WarpKeyformPositions>();for(var c:s.cells()){float x=c.coordinates().get(0).value();if(x==0)continue;var f=s.forms().stream().filter(q->q.formGuid().equals(c.formGuid())).findFirst().orElseThrow();var pts=new ArrayList<Point2>();for(var p:f.controlPoints()){float w=1-smooth((p.y()+75)/90);pts.add(new Point2(p.x()+x*.08f*w,p.y()));}writes.add(new WarpKeyformPositions(c.coordinates(),c.formGuid(),pts));}face.setOrdinaryKeyformPositions(s,writes);});
  param("ParamAsaHairV8",0,0,1);reset();model.setName("Asa layered hair and neck anchored gaze v8");log.add("Hair root protected; side bending and tip flutter independent; head no longer slides at neck with yaw");
 }
}
