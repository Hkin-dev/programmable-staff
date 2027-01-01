package com.hkin.programmable_staff.client.renderer;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import java.util.function.Consumer;
import java.util.HashMap;
import java.util.Map;
import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import org.joml.Matrix4f;
import static org.lwjgl.opengl.GL33C.*;

/** Runs only during the world pass. Attach the engine textures without taking ownership of them. */
final class StaffGL implements VertexConsumer {
    static final StaffGL INSTANCE=new StaffGL();
    static final int SOLID=0, ALPHA=1, GLOW=2, XRAY=3, LINES=4, FRAGMENTS=5, SPARKS=6;
    private static final Map<String,Integer> programs=new HashMap<>();
    private static int framebuffer, buffer, vao, copy, width, height;
    private static StaffGL saved;
    private final int[] textures=new int[4],samplers=new int[4],viewport=new int[4];
    private int read,draw,program,array,vertex,active,src,dst,srcA,dstA,depthFunc;
    private boolean depth,blend,cull,mask,scissor;
    private static void enable(int cap,boolean on){if(on)glEnable(cap);else glDisable(cap);}
    static void begin(){
        if(saved!=null)return;
        var s=INSTANCE;
        s.read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);s.draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        s.program=glGetInteger(GL_CURRENT_PROGRAM);s.array=glGetInteger(GL_ARRAY_BUFFER_BINDING);
        s.vertex=glGetInteger(GL_VERTEX_ARRAY_BINDING);s.active=glGetInteger(GL_ACTIVE_TEXTURE);
        s.src=glGetInteger(GL_BLEND_SRC_RGB);s.dst=glGetInteger(GL_BLEND_DST_RGB);
        s.srcA=glGetInteger(GL_BLEND_SRC_ALPHA);s.dstA=glGetInteger(GL_BLEND_DST_ALPHA);
        s.depth=glIsEnabled(GL_DEPTH_TEST);s.blend=glIsEnabled(GL_BLEND);s.cull=glIsEnabled(GL_CULL_FACE);
        s.scissor=glIsEnabled(GL_SCISSOR_TEST);s.mask=glGetBoolean(GL_DEPTH_WRITEMASK);
        s.depthFunc=glGetInteger(GL_DEPTH_FUNC);glGetIntegerv(GL_VIEWPORT,s.viewport);
        for(int i=0;i<4;i++){
            glActiveTexture(GL_TEXTURE0+i);s.textures[i]=glGetInteger(GL_TEXTURE_BINDING_2D);
            s.samplers[i]=glGetInteger(GL_SAMPLER_BINDING);glBindSampler(i,0);
        }
        saved=s;
        if(framebuffer==0){
            framebuffer=glGenFramebuffers();vao=glGenVertexArrays();buffer=glGenBuffers();copy=glGenTextures();
            glBindVertexArray(vao);glBindBuffer(GL_ARRAY_BUFFER,buffer);
            for(int i=0;i<3;i++){
                glEnableVertexAttribArray(i);
                glVertexAttribPointer(i,i==0?3:i==1?4:2,GL_FLOAT,false,36,i==0?0L:i==1?12L:28L);
            }
        }
        glBindVertexArray(vao);glBindBuffer(GL_ARRAY_BUFFER,buffer);
        glDisable(GL_SCISSOR_TEST);glDisable(GL_CULL_FACE);glDepthFunc(GL_LEQUAL);
        var target=Minecraft.getInstance().getMainRenderTarget();
        glViewport(0,0,target.width,target.height);
        glBindFramebuffer(GL_FRAMEBUFFER,framebuffer);
        attach(GL_COLOR_ATTACHMENT0,id(target.getColorTexture()));
        attach(GL_DEPTH_ATTACHMENT,depthTexture());
        if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Incomplete spell target");
    }
    private static int id(com.mojang.blaze3d.textures.GpuTexture texture){
        if(texture instanceof net.neoforged.neoforge.client.blaze3d.validation.ValidationGpuTexture wrapper)
            texture=wrapper.getRealTexture();
        return ((GlTexture)texture).glId();
    }
    static int depthTexture(){return id(Minecraft.getInstance().getMainRenderTarget().getDepthTexture());}
    private static void attach(int kind,int id){glFramebufferTexture2D(GL_FRAMEBUFFER,kind,GL_TEXTURE_2D,id,0);}
    static void finish(){
        var s=saved;if(s==null)return;
        attach(GL_COLOR_ATTACHMENT0,0);attach(GL_DEPTH_ATTACHMENT,0);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,s.draw);glBindFramebuffer(GL_READ_FRAMEBUFFER,s.read);
        glUseProgram(s.program);glBindVertexArray(s.vertex);glBindBuffer(GL_ARRAY_BUFFER,s.array);
        glDepthMask(s.mask);glDepthFunc(s.depthFunc);glBlendFuncSeparate(s.src,s.dst,s.srcA,s.dstA);
        enable(GL_DEPTH_TEST,s.depth);enable(GL_CULL_FACE,s.cull);enable(GL_BLEND,s.blend);enable(GL_SCISSOR_TEST,s.scissor);
        glViewport(s.viewport[0],s.viewport[1],s.viewport[2],s.viewport[3]);
        for(int i=0;i<4;i++){glActiveTexture(GL_TEXTURE0+i);glBindTexture(GL_TEXTURE_2D,s.textures[i]);glBindSampler(i,s.samplers[i]);}
        glActiveTexture(s.active);saved=null;
    }
    private static String source(String name){
        try(var in=StaffGL.class.getResourceAsStream("/assets/programmable_staff/shaders/core/"+name)){
            return new String(java.util.Objects.requireNonNull(in,name).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        }catch(java.io.IOException e){throw new IllegalStateException(name,e);}
    }
    private static int shader(int type,String code){
        int id=glCreateShader(type);glShaderSource(id,code);glCompileShader(id);
        if(glGetShaderi(id,GL_COMPILE_STATUS)==0)throw new IllegalStateException(glGetShaderInfoLog(id));
        return id;
    }
    private static int compile(String name){
        boolean flat=name.equals("color");
        int vs=shader(GL_VERTEX_SHADER,flat?"#version 150\nin vec3 Position;in vec4 Color;uniform mat4 Clip;out vec4 tint;void main(){tint=Color;gl_Position=Clip*vec4(Position,1);}":
            source((name.equals("stellar_fragments")||name.equals("spell_particles"))?name+".vsh":"time_stop.vsh"));
        int fs=shader(GL_FRAGMENT_SHADER,flat?"#version 150\nin vec4 tint;out vec4 fragColor;void main(){fragColor=tint;}":source(name+".fsh"));
        int id=glCreateProgram();
        glAttachShader(id,vs);glAttachShader(id,fs);
        glBindAttribLocation(id,0,"Position");glBindAttribLocation(id,1,"Color");glBindAttribLocation(id,2,"UV0");
        glLinkProgram(id);glDeleteShader(vs);glDeleteShader(fs);
        if(glGetProgrami(id,GL_LINK_STATUS)==0)throw new IllegalStateException(name+": "+glGetProgramInfoLog(id));
        return id;
    }
    static int use(String name){int id=programs.computeIfAbsent(name,StaffGL::compile);glUseProgram(id);return id;}
    static final class Uniform {
        final int loc;
        Uniform(int loc){this.loc=loc;}
        void set(int n){glUniform1i(loc,n);}
        void set(float a,float b){glUniform2f(loc,a,b);}
        void set(float a,float b,float c){glUniform3f(loc,a,b,c);}
        void set(float a,float b,float c,float d){glUniform4f(loc,a,b,c,d);}
        void set(Matrix4f matrix){glUniformMatrix4fv(loc,false,matrix.get(new float[16]));}
    }
    static final class Program {
        final String name;
        int id;
        Program(String name){this.name=name;}
        Uniform safeGetUniform(String key){return new Uniform(glGetUniformLocation(id,key));}
        void setSampler(String name,int tex){
            int unit=switch(name){case "Scene"->0;case "Depth"->1;case "Bodies"->2;default->3;};
            glActiveTexture(GL_TEXTURE0+unit);glBindTexture(GL_TEXTURE_2D,tex);safeGetUniform(name).set(unit);
        }
    }
    void draw(Minecraft mc,WorldView event,Program shader,Vec3 center,Consumer<Program> setup){
        var scene=mc.getMainRenderTarget();if(scene.width<=0||scene.height<=0)return;
        begin();
        glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,copy);
        if(width!=scene.width||height!=scene.height){
            width=scene.width;height=scene.height;
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,width,height,0,GL_RGBA,GL_UNSIGNED_BYTE,0L);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        }
        glCopyTexSubImage2D(GL_TEXTURE_2D,0,0,0,0,0,width,height);
        attach(GL_DEPTH_ATTACHMENT,0);
        glDisable(GL_DEPTH_TEST);glDisable(GL_BLEND);glDepthMask(false);
        shader.id=use(shader.name);
        shader.setSampler("Scene",copy);shader.setSampler("Depth",depthTexture());
        var clip=new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        shader.safeGetUniform("Clip").set(clip);shader.safeGetUniform("Unclip").set(clip.invert());
        shader.safeGetUniform("Centre").set((float)center.x,(float)center.y,(float)center.z);
        setup.accept(shader);
        data.clear();vertex(-1,-1,0);vertex(3,-1,0);vertex(-1,3,0);flush(GL_TRIANGLES);
        attach(GL_DEPTH_ATTACHMENT,depthTexture());
    }
    void release(){if(copy!=0){glDeleteTextures(copy);copy=glGenTextures();width=height=0;}}
    private FloatBuffer data=BufferUtils.createFloatBuffer(9*16384);
    private int points;
    private void vertex(float x,float y,float z){
        if(data.remaining()<9){var grown=BufferUtils.createFloatBuffer(data.capacity()*2);grown.put(data.flip());data=grown;}
        data.put(x).put(y).put(z).put(1).put(1).put(1).put(1).put(0).put(0);
    }
    private int mode;
    StaffGL getBuffer(int type){mode=type;data.clear();points=0;return this;}
    public VertexConsumer addVertex(float x,float y,float z){
        if(data.remaining()<27){var grown=BufferUtils.createFloatBuffer(data.capacity()*2);grown.put(data.flip());data=grown;}
        if(mode!=LINES && mode!=FRAGMENTS && points%4==3){
            int n=data.position();
            for(int j=0;j<9;j++)data.put(data.get(n-27+j));
            for(int j=0;j<9;j++)data.put(data.get(n-9+j));
        }
        vertex(x,y,z);points++;return this;
    }
    public VertexConsumer setColor(int r,int g,int b,int a){
        int i=data.position()-6;data.put(i,r/255f).put(i+1,g/255f).put(i+2,b/255f).put(i+3,a/255f);return this;
    }
    public VertexConsumer setColor(int c){return setColor(c>>16&255,c>>8&255,c&255,c>>>24);}
    public VertexConsumer setUv(float u,float v){data.put(data.position()-2,u).put(data.position()-1,v);return this;}
    public VertexConsumer setUv1(int a,int b){return this;}
    public VertexConsumer setUv2(int a,int b){return this;}
    public VertexConsumer setNormal(float a,float b,float c){return this;}
    public VertexConsumer setLineWidth(float w){return this;}
    private void flush(int primitive){
        data.flip();glBufferData(GL_ARRAY_BUFFER,data,GL_STREAM_DRAW);glDrawArrays(primitive,0,data.remaining()/9);data.clear();
    }
    static void box(com.mojang.blaze3d.vertex.PoseStack pose,VertexConsumer v,net.minecraft.world.phys.AABB b,float r,float g,float blue,float a){
        for(int axis=1;axis<=4;axis*=2)for(int i=0;i<8;i++)if((i&axis)==0){
            for(int j=i;j<=i+axis;j+=axis)v.addVertex(pose.last(),(float)((j&1)==0?b.minX:b.maxX),
                (float)((j&2)==0?b.minY:b.maxY),(float)((j&4)==0?b.minZ:b.maxZ)).setColor(r,g,blue,a);
        }
    }
    void endBatch(int type){
        if(points==0)return;
        begin();
        enable(GL_DEPTH_TEST,type!=XRAY);glDepthMask(type==SOLID||type==FRAGMENTS);
        enable(GL_BLEND,type!=SOLID&&type!=FRAGMENTS);glBlendFuncSeparate(GL_SRC_ALPHA,type==GLOW?GL_ONE:GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
        int id=use(type==FRAGMENTS?"stellar_fragments":"color");
        var m=new Matrix4f(WorldView.FRAME.getProjectionMatrix());
        if(type==FRAGMENTS||type==SPARKS)m.mul(WorldView.FRAME.getModelViewMatrix());
        new Uniform(glGetUniformLocation(id,"Clip")).set(m);
        flush(type==LINES?GL_LINES:GL_TRIANGLES);
    }
}
