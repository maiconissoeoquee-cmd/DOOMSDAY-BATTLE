#include <jni.h>
#include <GLES3/gl3.h>
#include <algorithm>
#include <cmath>
namespace {
struct Fighter { float x, health, cooldown; bool attacking; };
Fighter hero{-0.48f,1.f,0.f,false}, rival{0.48f,1.f,0.f,false};
GLuint program=0; GLint rectLoc=-1,colorLoc=-1; float moveAxis=0,attackTime=0;
const char* vert=R"(#version 300 es
uniform vec4 r;
void main(){
 vec2 p[6]=vec2[6](vec2(0,0),vec2(1,0),vec2(0,1),vec2(0,1),vec2(1,0),vec2(1,1));
 vec2 q=r.xy+p[gl_VertexID]*r.zw;
 gl_Position=vec4(q,0,1);
})";
const char* frag=R"(#version 300 es
precision mediump float; uniform vec4 c; out vec4 o;
void main(){o=c;})";
GLuint compile(GLenum t,const char*s){GLuint x=glCreateShader(t);glShaderSource(x,1,&s,nullptr);glCompileShader(x);GLint ok=0;glGetShaderiv(x,GL_COMPILE_STATUS,&ok);if(!ok){glDeleteShader(x);return 0;}return x;}
void rect(float x,float y,float w,float h,float r,float g,float b){glUseProgram(program);glUniform4f(rectLoc,x,y,w,h);glUniform4f(colorLoc,r,g,b,1);glDrawArrays(GL_TRIANGLES,0,6);}
void drawFighter(const Fighter&f,float r,float g,float b){
 rect(f.x-.07f,-.48f,.14f,.48f,r*.45f,g*.45f,b*.45f);
 rect(f.x-.09f,.02f,.18f,.20f,r,g,b);
 rect(f.x-.12f,-.12f,.24f,.07f,r*.8f,g*.8f,b*.8f);
 if(f.attacking)rect(f.x+(f.x<0?.06f:-.18f),-.18f,.12f,.08f,1,.85f,.2f);
}
}
extern "C" JNIEXPORT void JNICALL Java_com_doomsdaybattle_MainActivity_nativeCreated(JNIEnv*,jclass){
 GLuint v=compile(GL_VERTEX_SHADER,vert),f=compile(GL_FRAGMENT_SHADER,frag);if(!v||!f)return;
 program=glCreateProgram();glAttachShader(program,v);glAttachShader(program,f);glLinkProgram(program);glDeleteShader(v);glDeleteShader(f);
 GLint ok=0;glGetProgramiv(program,GL_LINK_STATUS,&ok);if(!ok){glDeleteProgram(program);program=0;return;}
 rectLoc=glGetUniformLocation(program,"r");colorLoc=glGetUniformLocation(program,"c");glDisable(GL_DEPTH_TEST);glClearColor(.025f,.035f,.065f,1);
}
extern "C" JNIEXPORT void JNICALL Java_com_doomsdaybattle_MainActivity_nativeResize(JNIEnv*,jclass,jint w,jint h){glViewport(0,0,std::max(1,(int)w),std::max(1,(int)h));}
extern "C" JNIEXPORT void JNICALL Java_com_doomsdaybattle_MainActivity_nativeFrame(JNIEnv*,jclass,jfloat dt){
 float d=std::clamp((float)dt,0.f,.05f);hero.x=std::clamp(hero.x+moveAxis*d*.8f,-.72f,.05f);
 hero.cooldown=std::max(0.f,hero.cooldown-d);attackTime=std::max(0.f,attackTime-d);hero.attacking=attackTime>0;
 glClear(GL_COLOR_BUFFER_BIT);if(!program)return;
 rect(-1,-.68f,2,.20f,.12f,.13f,.18f);
 rect(-.88f,.78f,.76f,.07f,.2f,.2f,.22f);rect(-.88f,.78f,.76f*hero.health,.07f,.1f,.82f,.34f);
 rect(.12f,.78f,.76f,.07f,.2f,.2f,.22f);rect(.12f+.76f*(1-rival.health),.78f,.76f*rival.health,.07f,.85f,.16f,.18f);
 drawFighter(hero,.12f,.48f,1);drawFighter(rival,.85f,.16f,.2f);
}
extern "C" JNIEXPORT void JNICALL Java_com_doomsdaybattle_MainActivity_nativeTouch(JNIEnv*,jclass,jint a,jfloat x,jfloat y,jint w,jint h){
 if(w<=0||h<=0)return;float nx=x/(float)w,ny=y/(float)h;
 if(a==0||a==1){if(ny>.55f&&nx<.48f)moveAxis=nx<.23f?-1.f:1.f;
 else if(ny>.55f&&nx>=.48f&&hero.cooldown<=0){attackTime=.18f;hero.cooldown=.35f;if(std::abs(hero.x-rival.x)<.72f)rival.health=std::max(0.f,rival.health-.035f);}}
 else if(a==2||a==3||a==6)moveAxis=0;
}