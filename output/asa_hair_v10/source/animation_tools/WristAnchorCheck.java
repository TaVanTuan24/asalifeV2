import com.live2d.sdk.cubism.core.*;
import java.nio.file.*;
import java.util.*;
/** Measures the material wrist anchor through intermediate wrist angles. */
public class WristAnchorCheck {
  static float[] anchor(float[] v){
    double u=51.76829268292683/114.0,w=179.0/180.0;
    return new float[]{(float)((1-w)*((1-u)*v[0]+u*v[2])+w*((1-u)*v[6]+u*v[4])),
      (float)((1-w)*((1-u)*v[1]+u*v[3])+w*((1-u)*v[7]+u*v[5]))};
  }
  public static void main(String[] args)throws Exception{
    try(var moc=CubismMoc.instantiate(Files.readAllBytes(Path.of(args[0])));var m=moc.instantiateModel()){
      var p=m.getParameters();var ids=Arrays.asList(p.getIds());var v=p.getValues();var d=p.getDefaultValues();
      var meshIds=Arrays.asList(m.getDrawables().getIds());int palm=-1;
      for(int i=0;i<meshIds.size();i++)if(meshIds.get(i).toLowerCase().contains("palm"))palm=i;
      if(palm<0)throw new IllegalStateException("Palm mesh missing");
      double max=0;int samples=0;float ppu=m.getCanvasInfo().getPixelsPerUnit();
      System.arraycopy(d,0,v,0,v.length);v[ids.indexOf("ParamPalmL")]=1;m.update();var quad=m.getDrawables().getVertexPositions()[palm];double winding=(quad[2]-quad[0])*(quad[7]-quad[1])-(quad[3]-quad[1])*(quad[6]-quad[0]);
      for(float e:new float[]{.13f,.28f,.53f,.77f,.93f,.98f})for(float shoulder:new float[]{.4f,.72f,.9f}){
        System.arraycopy(d,0,v,0,v.length);v[ids.indexOf("ParamArmL")]=shoulder;v[ids.indexOf("ParamElbowL")]=e;v[ids.indexOf("ParamPalmL")]=1;v[ids.indexOf("ParamWristL")]=0;m.update();
        var base=anchor(m.getDrawables().getVertexPositions()[palm]);
        for(int k=-100;k<=100;k++){
          v[ids.indexOf("ParamWristL")]=k/100f;m.update();var a=anchor(m.getDrawables().getVertexPositions()[palm]);
          max=Math.max(max,Math.hypot(a[0]-base[0],a[1]-base[1])*ppu);samples++;
        }
      }
      String report="{\"wristAnchorDriftPixels\":"+max+",\"samples\":"+samples+",\"palmMirroredInNativeRig\":"+(winding>0)+",\"limitPixels\":0.05,\"result\":\""+(max<=.05&&winding>0?"PASS":"FAIL")+"\"}";
      System.out.println(report);if(args.length>1)Files.writeString(Path.of(args[1]),report+"\n");
      if(max>.05)throw new IllegalStateException("Wrist material anchor moves while only wrist angle changes");
      if(winding<=0)throw new IllegalStateException("Palm native reflection is missing");
    }
  }
}
