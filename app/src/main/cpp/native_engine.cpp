#include <jni.h>
#include <GLES3/gl3.h>
#include <algorithm>
#include <cmath>

namespace {
struct Fighter { float x; float health; float cooldown; bool attacking; };
Fighter hero{-0.48f, 1.f, 0.f, false};
Fighter rival{0.48f, 1.f, 0.f, false};
GLuint program = 0;
GLint rectLoc = -1, colorLoc = -1;
float moveAxis = 0.f, attackTime = 0.f, cpuAttackTime = 0.f;
bool playerBlocking = false;
int selectedCharacter = 0, selectedMap = 0, graphicsQuality = 1;

const char* vert = R"(#version 300 es
uniform vec4 r;
void main() {
    vec2 p[6] = vec2[6](vec2(0,0), vec2(1,0), vec2(0,1),
                        vec2(0,1), vec2(1,0), vec2(1,1));
    vec2 q = r.xy + p[gl_VertexID] * r.zw;
    gl_Position = vec4(q, 0, 1);
})";
const char* frag = R"(#version 300 es
precision mediump float;
uniform vec4 c;
out vec4 o;
void main() { o = c; }
)";

GLuint compile(GLenum type, const char* source) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &source, nullptr);
    glCompileShader(shader);
    GLint ok = 0;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &ok);
    if (!ok) { glDeleteShader(shader); return 0; }
    return shader;
}

void rect(float x, float y, float w, float h, float r, float g, float b) {
    glUseProgram(program);
    glUniform4f(rectLoc, x, y, w, h);
    glUniform4f(colorLoc, r, g, b, 1.f);
    glDrawArrays(GL_TRIANGLES, 0, 6);
}

void drawNeonArena() {
    glClearColor(0.025f, 0.035f, 0.095f, 1.f);
    glClear(GL_COLOR_BUFFER_BIT);
    rect(-1.f, -0.48f, 2.f, 0.48f, 0.055f, 0.075f, 0.15f);
    rect(-0.96f, -0.48f, 0.16f, 0.82f, 0.08f, 0.12f, 0.22f);
    rect(-0.73f, -0.48f, 0.19f, 1.03f, 0.09f, 0.11f, 0.20f);
    rect(-0.46f, -0.48f, 0.17f, 0.72f, 0.10f, 0.14f, 0.24f);
    rect(-0.19f, -0.48f, 0.22f, 0.91f, 0.08f, 0.10f, 0.20f);
    rect(0.12f, -0.48f, 0.18f, 0.76f, 0.10f, 0.12f, 0.23f);
    rect(0.39f, -0.48f, 0.20f, 1.02f, 0.08f, 0.10f, 0.19f);
    rect(0.68f, -0.48f, 0.25f, 0.78f, 0.11f, 0.13f, 0.22f);
    rect(-0.68f, 0.40f, 0.10f, 0.025f, 0.08f, 0.80f, 0.92f);
    rect(0.43f, 0.53f, 0.12f, 0.025f, 0.90f, 0.18f, 0.52f);
    rect(-0.16f, 0.24f, 0.14f, 0.025f, 0.90f, 0.18f, 0.52f);
    if (graphicsQuality >= 1) {
        rect(-0.91f, 0.02f, 0.08f, 0.018f, 0.08f, 0.75f, 0.92f);
        rect(0.72f, -0.02f, 0.12f, 0.018f, 0.90f, 0.20f, 0.55f);
        rect(0.16f, 0.28f, 0.07f, 0.018f, 0.08f, 0.75f, 0.92f);
    }
    if (graphicsQuality >= 2) {
        rect(-0.73f, -0.12f, 0.19f, 0.012f, 0.08f, 0.70f, 0.92f);
        rect(0.39f, 0.10f, 0.20f, 0.012f, 0.88f, 0.15f, 0.50f);
        rect(-0.30f, 0.62f, 0.24f, 0.012f, 0.08f, 0.70f, 0.92f);
    }
}

void drawRuinedArena() {
    glClearColor(0.12f, 0.105f, 0.095f, 1.f);
    glClear(GL_COLOR_BUFFER_BIT);
    rect(-1.f, -0.48f, 2.f, 0.48f, 0.23f, 0.22f, 0.20f);
    rect(-0.96f, -0.48f, 0.18f, 0.82f, 0.25f, 0.27f, 0.27f);
    rect(-0.72f, -0.48f, 0.12f, 0.67f, 0.31f, 0.31f, 0.29f);
    rect(-0.44f, -0.48f, 0.20f, 0.91f, 0.23f, 0.25f, 0.25f);
    rect(0.23f, -0.48f, 0.14f, 0.75f, 0.29f, 0.29f, 0.27f);
    rect(0.72f, -0.48f, 0.18f, 0.88f, 0.22f, 0.24f, 0.25f);
    rect(-0.88f, 0.18f, 0.36f, 0.05f, 0.34f, 0.34f, 0.31f);
    rect(0.56f, 0.26f, 0.39f, 0.05f, 0.34f, 0.34f, 0.31f);
    rect(-0.15f, -0.12f, 0.33f, 0.05f, 0.39f, 0.35f, 0.29f);
    if (graphicsQuality >= 1) {
        rect(-0.57f, -0.20f, 0.22f, 0.035f, 0.40f, 0.35f, 0.29f);
        rect(0.36f, -0.27f, 0.26f, 0.04f, 0.39f, 0.35f, 0.30f);
    }
    if (graphicsQuality >= 2) {
        rect(-0.06f, 0.52f, 0.025f, 0.30f, 0.62f, 0.40f, 0.25f);
        rect(0.09f, 0.45f, 0.025f, 0.22f, 0.62f, 0.40f, 0.25f);
        rect(-0.82f, -0.44f, 0.12f, 0.035f, 0.48f, 0.43f, 0.36f);
    }
}

void drawFighter(const Fighter& f, float r, float g, float b, bool isPlayer) {
    rect(f.x - 0.065f, -0.48f, 0.13f, 0.22f, r * 0.55f, g * 0.55f, b * 0.55f);
    rect(f.x - 0.09f, -0.24f, 0.18f, 0.27f, r, g, b);
    rect(f.x - 0.075f, 0.05f, 0.15f, 0.16f, r * 0.82f, g * 0.82f, b * 0.82f);
    rect(f.x - 0.045f, 0.13f, 0.09f, 0.018f, 0.08f, 0.08f, 0.09f);
    rect(f.x - 0.085f, -0.16f, 0.17f, 0.035f, 0.08f, 0.09f, 0.10f);
    if (isPlayer && selectedCharacter == 2)
        rect(f.x - 0.14f, -0.18f, 0.045f, 0.17f, 0.78f, 0.12f, 0.16f);
    if (isPlayer && selectedCharacter == 3)
        rect(f.x - 0.018f, -0.10f, 0.036f, 0.036f, 0.25f, 0.86f, 0.95f);
    if (isPlayer && selectedCharacter == 1) {
        rect(f.x - 0.12f, -0.08f, 0.035f, 0.16f, 0.88f, 0.76f, 0.20f);
        rect(f.x + 0.085f, -0.08f, 0.035f, 0.16f, 0.88f, 0.76f, 0.20f);
    }
    if (f.attacking) {
        float armX = f.x + (isPlayer ? 0.07f : -0.19f);
        rect(armX, -0.16f, 0.12f, 0.07f, 1.f, 0.82f, 0.34f);
    }
}

void drawControls() {
    rect(-0.96f, -0.96f, 0.19f, 0.18f, 0.12f, 0.18f, 0.23f);
    rect(-0.73f, -0.96f, 0.19f, 0.18f, 0.12f, 0.18f, 0.23f);
    rect(0.53f, -0.96f, 0.20f, 0.18f, 0.47f, 0.13f, 0.17f);
    rect(0.77f, -0.96f, 0.20f, 0.18f, 0.12f, 0.31f, 0.28f);
}

void drawHud() {
    rect(-0.88f, 0.78f, 0.76f, 0.07f, 0.20f, 0.20f, 0.22f);
    rect(-0.88f, 0.78f, 0.76f * hero.health, 0.07f, 0.10f, 0.82f, 0.34f);
    rect(0.12f, 0.78f, 0.76f, 0.07f, 0.20f, 0.20f, 0.22f);
    rect(0.12f + 0.76f * (1.f - rival.health), 0.78f,
         0.76f * rival.health, 0.07f, 0.85f, 0.16f, 0.18f);
}
}

extern "C" JNIEXPORT void JNICALL
Java_com_doomsdaybattle_MainActivity_nativeCreated(JNIEnv*, jclass) {
    GLuint vertex = compile(GL_VERTEX_SHADER, vert);
    GLuint fragment = compile(GL_FRAGMENT_SHADER, frag);
    if (!vertex || !fragment) return;
    program = glCreateProgram();
    glAttachShader(program, vertex);
    glAttachShader(program, fragment);
    glLinkProgram(program);
    glDeleteShader(vertex);
    glDeleteShader(fragment);
    GLint ok = 0;
    glGetProgramiv(program, GL_LINK_STATUS, &ok);
    if (!ok) { glDeleteProgram(program); program = 0; return; }
    rectLoc = glGetUniformLocation(program, "r");
    colorLoc = glGetUniformLocation(program, "c");
    glDisable(GL_DEPTH_TEST);
    glClearColor(0.025f, 0.035f, 0.065f, 1.f);
}

extern "C" JNIEXPORT void JNICALL
Java_com_doomsdaybattle_MainActivity_nativeResize(JNIEnv*, jclass, jint w, jint h) {
    glViewport(0, 0, std::max(1, (int)w), std::max(1, (int)h));
}

extern "C" JNIEXPORT void JNICALL
Java_com_doomsdaybattle_MainActivity_nativeConfigureMatch(JNIEnv*, jclass, jint character, jint map) {
    selectedCharacter = std::clamp((int)character, 0, 3);
    selectedMap = std::clamp((int)map, 0, 1);
    hero = Fighter{-0.48f, 1.f, 0.f, false};
    rival = Fighter{0.48f, 1.f, 0.f, false};
    moveAxis = 0.f;
    attackTime = 0.f;
    cpuAttackTime = 0.f;
    playerBlocking = false;
}

extern "C" JNIEXPORT void JNICALL
Java_com_doomsdaybattle_MainActivity_nativeSetGraphics(JNIEnv*, jclass, jint quality) {
    graphicsQuality = std::clamp((int)quality, 0, 2);
}

extern "C" JNIEXPORT void JNICALL
Java_com_doomsdaybattle_MainActivity_nativeFrame(JNIEnv*, jclass, jfloat dt) {
    float d = std::clamp((float)dt, 0.f, 0.05f);
    if (!program) return;

    hero.x = std::clamp(hero.x + moveAxis * d * 0.82f, -0.82f, 0.22f);
    hero.cooldown = std::max(0.f, hero.cooldown - d);
    rival.cooldown = std::max(0.f, rival.cooldown - d);
    attackTime = std::max(0.f, attackTime - d);
    cpuAttackTime = std::max(0.f, cpuAttackTime - d);
    hero.attacking = attackTime > 0.f;
    rival.attacking = cpuAttackTime > 0.f;

    float distance = rival.x - hero.x;
    if (distance > 0.245f) rival.x = std::max(hero.x + 0.235f, rival.x - 0.25f * d);
    else if (distance < 0.21f) rival.x = hero.x + 0.22f;

    distance = rival.x - hero.x;
    if (rival.cooldown <= 0.f && distance <= 0.34f && distance >= 0.16f) {
        cpuAttackTime = 0.20f;
        rival.cooldown = 0.95f;
        hero.health = std::max(0.f, hero.health - (playerBlocking ? 0.008f : 0.035f));
    }

    if (selectedMap == 0) drawNeonArena(); else drawRuinedArena();
    rect(-1.f, -0.68f, 2.f, 0.20f, 0.09f, 0.10f, 0.12f);
    rect(-1.f, -0.685f, 2.f, 0.012f, 0.30f, 0.34f, 0.39f);
    drawHud();

    float pr = 0.90f, pg = 0.10f, pb = 0.17f;
    if (selectedCharacter == 1) { pr = 0.90f; pg = 0.72f; pb = 0.12f; }
    else if (selectedCharacter == 2) { pr = 0.12f; pg = 0.34f; pb = 0.86f; }
    else if (selectedCharacter == 3) { pr = 0.75f; pg = 0.12f; pb = 0.16f; }
    drawFighter(hero, pr, pg, pb, true);
    drawFighter(rival, 0.18f, 0.48f, 0.31f, false);
    drawControls();
}

extern "C" JNIEXPORT void JNICALL
Java_com_doomsdaybattle_MainActivity_nativeTouch(
        JNIEnv*, jclass, jint action, jfloat x, jfloat y, jint w, jint h) {
    if (w <= 0 || h <= 0) return;
    float nx = x / (float)w, ny = y / (float)h;
    if (action == 0 || action == 2) {
        moveAxis = 0.f;
        playerBlocking = false;
        if (ny > 0.55f) {
            if (nx < 0.22f) moveAxis = -1.f;
            else if (nx < 0.44f) moveAxis = 1.f;
            else if (nx >= 0.53f && nx < 0.76f) {
                if (action == 0 && hero.cooldown <= 0.f) {
                    attackTime = 0.20f;
                    hero.cooldown = 0.36f;
                    if (std::abs(hero.x - rival.x) <= 0.35f)
                        rival.health = std::max(0.f, rival.health - 0.055f);
                }
            } else if (nx >= 0.77f) playerBlocking = true;
        }
    } else if (action == 1 || action == 3 || action == 6) {
        moveAxis = 0.f;
        playerBlocking = false;
    }
}
