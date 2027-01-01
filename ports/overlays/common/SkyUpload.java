package com.hkin.programmable_staff.client.renderer;

import java.nio.FloatBuffer;
import static org.lwjgl.opengl.GL30C.*;

/** The previous atlas upload may leave a nonzero stride and subregion.
 * Our RGBA32F tables are contiguous CPU buffers, not views of the atlas. */
final class SkyUpload {
    private SkyUpload(){}
    static void upload(int width,int height,FloatBuffer pixels){
        if(width<=0 || height<=0 || !pixels.isDirect() || 4L*width*height>pixels.remaining())
            throw new IllegalArgumentException("Invalid dimensions for sky data");
        int row=glGetInteger(GL_UNPACK_ROW_LENGTH),x=glGetInteger(GL_UNPACK_SKIP_PIXELS),
            y=glGetInteger(GL_UNPACK_SKIP_ROWS),swap=glGetInteger(GL_UNPACK_SWAP_BYTES),
            pbo=glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        try {
            if(pbo!=0)glBindBuffer(GL_PIXEL_UNPACK_BUFFER,0);
            glPixelStorei(GL_UNPACK_ROW_LENGTH,0);
            glPixelStorei(GL_UNPACK_SKIP_PIXELS,0);
            glPixelStorei(GL_UNPACK_SKIP_ROWS,0);
            glPixelStorei(GL_UNPACK_SWAP_BYTES,0);
            glTexSubImage2D(GL_TEXTURE_2D,0,0,0,width,height,GL_RGBA,GL_FLOAT,pixels);
        } finally {
            glPixelStorei(GL_UNPACK_ROW_LENGTH,row);
            glPixelStorei(GL_UNPACK_SKIP_PIXELS,x);
            glPixelStorei(GL_UNPACK_SKIP_ROWS,y);
            glPixelStorei(GL_UNPACK_SWAP_BYTES,swap);
            if(pbo!=0)glBindBuffer(GL_PIXEL_UNPACK_BUFFER,pbo);
        }
    }
    static void allocate(int width,int height){
        int pbo=glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        try {
            if(pbo!=0)glBindBuffer(GL_PIXEL_UNPACK_BUFFER,0);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA32F,width,height,0,GL_RGBA,GL_FLOAT,0L);
        } finally {
            if(pbo!=0)glBindBuffer(GL_PIXEL_UNPACK_BUFFER,pbo);
        }
    }
}
