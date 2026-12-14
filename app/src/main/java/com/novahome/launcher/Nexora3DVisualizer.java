package com.novahome.launcher;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.opengl.GLES20;
import android.opengl.Matrix;
import android.os.Handler;
import android.os.Looper;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Lightweight GLES2 orbital visualizer. Rendering is demand-driven to limit idle battery use. */
public final class Nexora3DVisualizer extends GLSurfaceView {
    private final Renderer3D renderer;
    private final Handler frames=new Handler(Looper.getMainLooper());
    private boolean playing;
    private final Runnable frameLoop=new Runnable(){@Override public void run(){if(playing){requestRender();frames.postDelayed(this,33);}}};
    public Nexora3DVisualizer(Context context){
        super(context);setEGLContextClientVersion(2);renderer=new Renderer3D();setRenderer(renderer);setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        setBackgroundColor(0xFF090813);setContentDescription("Animated OpenGL three-dimensional music visualizer");
    }
    public void setPlaying(boolean value){playing=value;frames.removeCallbacks(frameLoop);if(playing)frames.post(frameLoop);requestRender();}
    @Override public void onPause(){frames.removeCallbacks(frameLoop);super.onPause();}
    @Override public void onResume(){super.onResume();if(playing)frames.post(frameLoop);}

    private static final class Renderer3D implements GLSurfaceView.Renderer {
        private static final String VS="attribute vec3 aPosition; uniform mat4 uMvp; uniform float uPoint; void main(){gl_Position=uMvp*vec4(aPosition,1.0);gl_PointSize=uPoint;}";
        private static final String FS="precision mediump float; uniform vec4 uColor; void main(){gl_FragColor=uColor;}";
        private int program,positionHandle,mvpHandle,colorHandle,pointHandle;
        private FloatBuffer[] rings;private FloatBuffer sphere;
        private int[] ringCounts;private final float[] projection=new float[16],view=new float[16],model=new float[16],mvp=new float[16];
        private float angle;
        @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
            GLES20.glClearColor(0.035f,0.025f,0.075f,1f);GLES20.glEnable(GLES20.GL_BLEND);GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
            program=GLES20.glCreateProgram();int vs=shader(GLES20.GL_VERTEX_SHADER,VS),fs=shader(GLES20.GL_FRAGMENT_SHADER,FS);GLES20.glAttachShader(program,vs);GLES20.glAttachShader(program,fs);GLES20.glLinkProgram(program);
            positionHandle=GLES20.glGetAttribLocation(program,"aPosition");mvpHandle=GLES20.glGetUniformLocation(program,"uMvp");colorHandle=GLES20.glGetUniformLocation(program,"uColor");pointHandle=GLES20.glGetUniformLocation(program,"uPoint");
            buildGeometry();
        }
        private int shader(int type,String source){int id=GLES20.glCreateShader(type);GLES20.glShaderSource(id,source);GLES20.glCompileShader(id);return id;}
        private FloatBuffer buffer(float[] data){FloatBuffer b=ByteBuffer.allocateDirect(data.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(data).position(0);return b;}
        private void buildGeometry(){
            rings=new FloatBuffer[5];ringCounts=new int[5];
            for(int r=0;r<rings.length;r++){int n=160;float[] v=new float[n*3];float radius=0.56f+r*0.105f;for(int i=0;i<n;i++){double a=2*Math.PI*i/(n-1);v[i*3]=(float)Math.cos(a)*radius;v[i*3+1]=(float)Math.sin(a)*radius*0.42f;v[i*3+2]=(r-2)*0.045f;}rings[r]=buffer(v);ringCounts[r]=n;}
            int lat=18,lon=36;float[] pts=new float[lat*lon*3];int k=0;for(int y=0;y<lat;y++){double phi=Math.PI*(y+0.5)/lat;for(int x=0;x<lon;x++){double theta=2*Math.PI*x/lon;pts[k++]=(float)(Math.sin(phi)*Math.cos(theta)*0.25);pts[k++]=(float)(Math.cos(phi)*0.25);pts[k++]=(float)(Math.sin(phi)*Math.sin(theta)*0.25);}}sphere=buffer(pts);
        }
        @Override public void onSurfaceChanged(GL10 gl,int width,int height){GLES20.glViewport(0,0,width,height);float ratio=(float)width/Math.max(1,height);Matrix.frustumM(projection,0,-ratio,ratio,-1,1,2,10);Matrix.setLookAtM(view,0,0,0,4.1f,0,0,0,0,1,0);}
        @Override public void onDrawFrame(GL10 gl){
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);GLES20.glUseProgram(program);
            angle+=0.012f;Matrix.setRotateM(model,0,(float)Math.toDegrees(angle),0.25f,0.85f,0.35f);float[] mv=new float[16];Matrix.multiplyMM(mv,0,view,0,model,0);Matrix.multiplyMM(mvp,0,projection,0,mv,0);GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0);GLES20.glEnableVertexAttribArray(positionHandle);
            for(int i=0;i<rings.length;i++){rings[i].position(0);GLES20.glVertexAttribPointer(positionHandle,3,GLES20.GL_FLOAT,false,0,rings[i]);GLES20.glUniform4f(colorHandle,i%2==0?1f:0.62f,i%2==0?0.36f:0.42f,0.82f,0.62f);GLES20.glUniform1f(pointHandle,1f);GLES20.glLineWidth(1.6f);GLES20.glDrawArrays(GLES20.GL_LINE_STRIP,0,ringCounts[i]);}
            Matrix.setRotateM(model,0,(float)Math.toDegrees(-angle*0.55f),0.2f,1f,0.1f);Matrix.multiplyMM(mv,0,view,0,model,0);Matrix.multiplyMM(mvp,0,projection,0,mv,0);GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0);sphere.position(0);GLES20.glVertexAttribPointer(positionHandle,3,GLES20.GL_FLOAT,false,0,sphere);GLES20.glUniform4f(colorHandle,1f,0.55f,0.82f,0.92f);GLES20.glUniform1f(pointHandle,3.4f);GLES20.glDrawArrays(GLES20.GL_POINTS,0,sphere.capacity()/3);GLES20.glDisableVertexAttribArray(positionHandle);
        }
    }
}