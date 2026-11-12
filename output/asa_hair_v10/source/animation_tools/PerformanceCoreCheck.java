import com.live2d.sdk.cubism.core.*;
import org.json.simple.*;
import org.json.simple.parser.JSONParser;
import java.nio.file.*;
import java.util.*;

/** Asa runtime checks: native curves, material wrist, identity meshes and planted feet. */
public class PerformanceCoreCheck {
    static Map read(Path p) throws Exception { return (Map)new JSONParser().parse(Files.readString(p)); }
    static double n(Object x) { return ((Number)x).doubleValue(); }
    static void check(boolean b,String why) { if(!b) throw new IllegalStateException(why); }
    static double cubic(double a,double b,double c,double d,double t) { double u=1-t;return u*u*u*a+3*u*u*t*b+3*u*t*t*c+t*t*t*d; }
    static double at(List a,double t) {
        double t0=n(a.get(0)),v0=n(a.get(1));
        for(int i=2;i<a.size();) {
            int kind=((Number)a.get(i)).intValue(), count=kind==1?7:3;
            double end=n(a.get(i+count-2)),v1=n(a.get(i+count-1));
            if(t<=end) {
                if(kind==2) return t<end?v0:v1;
                if(kind==3) return v1;
                if(kind==0) return v0+(v1-v0)*(t-t0)/(end-t0);
                double lo=0,hi=1;
                for(int k=0;k<40;k++) { double u=(lo+hi)/2;if(cubic(t0,n(a.get(i+1)),n(a.get(i+3)),end,u)<t)lo=u;else hi=u; }
                return cubic(v0,n(a.get(i+2)),n(a.get(i+4)),v1,(lo+hi)/2);
            }
            t0=end;v0=v1;i+=count;
        }
        return v0;
    }
    static float[][] copy(float[][] a) { return Arrays.stream(a).map(float[]::clone).toArray(float[][]::new); }
    static double distance(float[][] a,float[][] b,float ppu) {
        double max=0;
        for(int j=0;j<a.length;j++)for(int i=0;i<a[j].length;i+=2) {
            double d=Math.hypot(a[j][i]-b[j][i],a[j][i+1]-b[j][i+1])*ppu;
            check(Double.isFinite(d)&&d<900,"Invalid or exploded geometry"); max=Math.max(max,d);
        }
        return max;
    }
    static void apply(CubismModel m,Map motion,double t) {
        var p=m.getParameters();var ids=Arrays.asList(p.getIds());
        for(var c:(List<Map>)motion.get("Curves")) {
            int i=ids.indexOf(c.get("Id"));check(i>=0,"Unknown parameter "+c.get("Id"));
            double value=at((List)c.get("Segments"),t);
            check(Double.isFinite(value)&&value>=p.getMinimumValues()[i]-1e-5&&value<=p.getMaximumValues()[i]+1e-5,"Out of range "+c.get("Id"));
            p.getValues()[i]=(float)value;
        }
        m.update();
    }
    static double size(float[] xy,float ppu) {
        double minX=1e9,maxX=-1e9,minY=1e9,maxY=-1e9;
        for(int i=0;i<xy.length;i+=2){minX=Math.min(minX,xy[i]);maxX=Math.max(maxX,xy[i]);minY=Math.min(minY,xy[i+1]);maxY=Math.max(maxY,xy[i+1]);}
        return Math.hypot(maxX-minX,maxY-minY)*ppu;
    }
    public static void main(String[] args) throws Exception {
        Path root=Path.of(args[0]),out=root.resolve("export");var setting=read(out.resolve("Asa.model3.json"));var refs=(Map)setting.get("FileReferences");
        Path mocFile=out.resolve((String)refs.get("Moc"));
        try(var moc=CubismMoc.instantiate(Files.readAllBytes(mocFile));var m=moc.instantiateModel()) {
            var p=m.getParameters();var ids=Arrays.asList(p.getIds());var defs=p.getDefaultValues();var values=p.getValues();
            float ppu=m.getCanvasInfo().getPixelsPerUnit();System.arraycopy(defs,0,values,0,values.length);m.update();var base=copy(m.getDrawables().getVertexPositions());
            var meshIds=Arrays.asList(m.getDrawables().getIds());int leg=meshIds.indexOf("ArtMesh16");check(leg>=0,"Asa leg mesh missing");
            float bottom=Float.POSITIVE_INFINITY;for(int i=1;i<base[leg].length;i+=2)bottom=Math.min(bottom,base[leg][i]);
            var motions=new LinkedHashMap<String,Map>();var groups=(Map<String,List<Map>>)refs.get("Motions");
            for(var entry:groups.entrySet())for(var item:entry.getValue()) {
                String file=(String)item.get("File");var motion=read(out.resolve(file));motions.put(file,motion);
                var meta=(Map)motion.get("Meta");check(Boolean.valueOf(entry.getKey().equals("Idle")).equals(meta.get("Loop")),"Wrong loop "+file);
            }
            check(motions.size()==11,"Expected all eleven Asa actions");
            int cubicCount=0;double footDrift=0,maxEndpoint=0;var clips=new LinkedHashMap<String,Object>();
            for(var entry:motions.entrySet()) {
                var motion=entry.getValue();var meta=(Map)motion.get("Meta");double duration=n(meta.get("Duration"));int segments=0,points=0;
                var curves=(List<Map>)motion.get("Curves");check(curves.size()==n(meta.get("CurveCount")),"Curve count");
                for(var c:curves) {
                    int ix=ids.indexOf(c.get("Id"));check(ix>=0,"Unknown parameter");var a=(List)c.get("Segments");double time=0;points++;
                    check(n(a.get(0))==0&&Math.abs(n(a.get(1))-defs[ix])<1e-5,"Nonneutral start");
                    for(int i=2;i<a.size();) {
                        int kind=((Number)a.get(i)).intValue(),count=kind==1?7:3;double end=n(a.get(i+count-2));
                        check(end>time,"Unordered key time");time=end;segments++;points+=kind==1?3:1;if(kind==1)cubicCount++;i+=count;
                    }
                    check(Math.abs(time-duration)<1e-5&&Math.abs(n(a.get(a.size()-1))-defs[ix])<1e-5,"Nonneutral end "+entry.getKey());
                }
                check(segments==n(meta.get("TotalSegmentCount"))&&points==n(meta.get("TotalPointCount")),"Motion metadata");
                double max=0,last=0;
                for(int frame=0;frame<=Math.ceil(duration*60);frame++) {
                    double t=Math.min(duration,frame/60.0);System.arraycopy(defs,0,values,0,values.length);apply(m,motion,t);
                    last=distance(base,m.getDrawables().getVertexPositions(),ppu);max=Math.max(max,last);
                    if(entry.getKey().contains("idle_")) {
                        var q=m.getDrawables().getVertexPositions()[leg];
                        for(int i=0;i<q.length;i+=2)if(base[leg][i+1]<=bottom+5/ppu)footDrift=Math.max(footDrift,Math.hypot(q[i]-base[leg][i],q[i+1]-base[leg][i+1])*ppu);
                    }
                }
                check(max>2,"Inert action "+entry.getKey());check(last<.05,"End pose drift");maxEndpoint=Math.max(maxEndpoint,last);
                clips.put(entry.getKey(),Map.of("duration",duration,"peakGeometryDisplacementPixels",max,"endpointDisplacementPixels",last));
            }
            check(cubicCount>300,"Cubic easing missing");check(footDrift<.5,"Idle shoes drift "+footDrift);
            int transitions=0;
            for(var a:motions.entrySet())for(var b:motions.entrySet()) {
                if(a.getKey().contains("blink")||b.getKey().contains("blink"))continue;
                System.arraycopy(defs,0,values,0,values.length);apply(m,a.getValue(),n(((Map)a.getValue().get("Meta")).get("Duration"))/2);
                apply(m,b.getValue(),n(((Map)b.getValue().get("Meta")).get("Duration")));
                check(distance(base,m.getDrawables().getVertexPositions(),ppu)<.05,"Stale pose "+a.getKey()+" -> "+b.getKey());transitions++;
            }
            System.arraycopy(defs,0,values,0,values.length);m.update();
            var report=new LinkedHashMap<String,Object>();report.put("result","PASS");report.put("samplingFps",60);report.put("clips",clips);report.put("cubicSegments",cubicCount);
            report.put("idleFootDriftPixels",footDrift);report.put("maxEndpointDisplacementPixels",maxEndpoint);report.put("transitionPairsChecked",transitions);
            if(args.length>1)try(var oldMoc=CubismMoc.instantiate(Files.readAllBytes(Path.of(args[1])));var old=oldMoc.instantiateModel()) {
                old.update();var oldIds=Arrays.asList(old.getDrawables().getIds());double identityDrift=0;int count=0,palm=-1,oldPalm=-1;
                for(int i=0;i<meshIds.size();i++) {
                    if(meshIds.get(i).toLowerCase().contains("palm")){palm=i;oldPalm=oldIds.indexOf(meshIds.get(i));continue;}
                    int j=oldIds.indexOf(meshIds.get(i));check(j>=0,"Asa drawable replaced");var a=base[i];var b=old.getDrawables().getVertexPositions()[j];check(a.length==b.length,"Asa topology replaced");
                    for(int k=0;k<a.length;k++)identityDrift=Math.max(identityDrift,Math.abs(a[k]-b[k])*ppu);count++;
                }
                check(identityDrift<.01,"Character rest geometry changed "+identityDrift);
                double ratio=size(base[palm],ppu)/size(old.getDrawables().getVertexPositions()[oldPalm],old.getCanvasInfo().getPixelsPerUnit());
                check(Math.abs(ratio-1.28)<.002,"Palm size regression: "+ratio);
                report.put("identityRestMeshCount",count);report.put("identityRestGeometryDifferencePixels",identityDrift);report.put("palmSizeRatioToV5",ratio);
            }
            report.put("mocSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(mocFile))));
            Files.writeString(root.resolve("qa/core_motion_validation.json"),JSONValue.toJSONString(report)+"\n");System.out.println(JSONValue.toJSONString(report));
        }
    }
}
