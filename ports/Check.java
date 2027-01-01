import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
public class Check {
 static ClassNode read(ZipFile z,String name)throws Exception{
  var e=z.getEntry(name+".class"); if(e==null)return null;
  var c=new ClassNode();try(var in=z.getInputStream(e)){new ClassReader(in).accept(c,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);}return c;
 }
 static List<AnnotationNode> anns(List<AnnotationNode> a,List<AnnotationNode> b){
  var r=new ArrayList<AnnotationNode>();if(a!=null)r.addAll(a);if(b!=null)r.addAll(b);return r;
 }
 static Object get(AnnotationNode a,String key){
  if(a.values!=null)for(int i=0;i<a.values.size();i+=2)if(key.equals(a.values.get(i)))return a.values.get(i+1);
  return null;
 }
 static List<?> list(Object o){return o==null?List.of():o instanceof List<?> l?l:List.of(o);}
 static void report(String kind,String selector,boolean ok){
  System.out.println(mix+"\t"+target+"\t"+kind+"\t"+selector+"\t"+(ok?"OK":"MISS"));
 }
 static String mix,target;
 public static void main(String[] args)throws Exception{
  var mod=new ZipFile(args[0]); var game=new ZipFile(args[1]);var ref=new ZipFile(args[2]);
  for(var e:mod.stream().filter(x->(args.length<4||x.getName().startsWith(args[3]))&&x.getName().contains("/mixin/")&&x.getName().endsWith(".class")).toList()){
   var m=read(mod,e.getName().replace(".class",""));mix=m.name.substring(m.name.lastIndexOf('/')+1);
   for(var a:anns(m.visibleAnnotations,m.invisibleAnnotations))if(a.desc.endsWith("/Mixin;")) for(Object t:list(get(a,"value"))){
    target=((Type)t).getInternalName();
    var c=read(game,target);
    if(c==null)c=read(ref,target);
    if(c==null)throw new IllegalArgumentException(target);
    final var actual=c;
    for(var f:m.fields) for(var an:anns(f.visibleAnnotations,f.invisibleAnnotations))if(an.desc.endsWith("/Shadow;"))
     report("shadow",f.name,actual.fields.stream().anyMatch(x->x.name.equals(f.name)&&x.desc.equals(f.desc)));
    for(var f:m.methods)for(var an:anns(f.visibleAnnotations,f.invisibleAnnotations)){
     if(an.desc.endsWith("/Accessor;"))report("accessor",get(an,"value").toString(),actual.fields.stream().anyMatch(x->x.name.equals(get(an,"value"))&&x.desc.equals(Type.getReturnType(f.desc).getDescriptor())));
     for(Object val:list(get(an,"method"))){
      String sel=val.toString();
      var matches=actual.methods.stream().filter(x->(x.name+x.desc).equals(sel)||x.name.equals(sel)).toList();
      if(an.desc.endsWith("/WrapMethod;")){
       int end=f.desc.indexOf("Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation;");
       if(end>0) report("wrapper",sel+" "+f.desc,matches.stream().anyMatch(x->x.desc.startsWith(f.desc.substring(0,end)+")")));
      }
      report("method",sel,!matches.isEmpty());
      if(an.desc.endsWith("/Inject;")){
       int end=f.desc.indexOf("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo");
       if(end>1) report("params",sel+" "+f.desc,matches.stream().anyMatch(x->x.desc.startsWith(f.desc.substring(0,end)+")")));
      }
      for(Object at:list(get(an,"at"))){
       var aa=(AnnotationNode)at;if(!"INVOKE".equals(get(aa,"value")))continue;
       String id=get(aa,"target").toString();int ordinal=get(aa,"ordinal") instanceof Integer n?n:0;
       int count=0;
       for(var mm:matches)for(var ins:mm.instructions)if(ins instanceof MethodInsnNode call&&("L"+call.owner+";"+call.name+call.desc).equals(id))count++;
       report("invoke",sel+" -> "+id+" #"+ordinal,count>ordinal);
      }
     }
    }
   }
  }
 }
}
