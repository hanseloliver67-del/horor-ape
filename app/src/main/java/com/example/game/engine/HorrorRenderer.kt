package com.example.game.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.Difficulty
import com.example.game.model.GamePhase
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

data class RenderPointLight(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val r: Float = 0f,
    val g: Float = 0f,
    val b: Float = 0f,
    val radius: Float = 1f
)

class HorrorRenderer(
    private val simulation: GameSimulation
) : GLSurfaceView.Renderer {

    private var program = 0
    private var uMvpLoc = 0
    private var uModelLoc = 0
    private var uCamPosLoc = 0
    private var uSpotPosLoc = 0
    private var uSpotDirLoc = 0
    private var uSpotIntensityLoc = 0
    private var uFogDensityLoc = 0
    private var uIsViewmodelLoc = 0
    private var uLightPosLoc = 0
    private var uLightColorLoc = 0
    private var uLightRadiusLoc = 0

    private var aPosLoc = 0
    private var aNormalLoc = 0
    private var aColorLoc = 0
    private var aEmissiveLoc = 0

    private lateinit var worldMesh: GpuMesh
    private lateinit var fuseRedMesh: GpuMesh
    private lateinit var fuseGreenMesh: GpuMesh
    private lateinit var batteryMesh: GpuMesh
    private lateinit var exitLockedMesh: GpuMesh
    private lateinit var exitUnlockedMesh: GpuMesh
    private lateinit var monsterBodyMesh: GpuMesh
    private lateinit var monsterJawMesh: GpuMesh
    private lateinit var monsterLeftArmMesh: GpuMesh
    private lateinit var monsterRightArmMesh: GpuMesh
    private lateinit var playerLeftArmMesh: GpuMesh
    private lateinit var playerRightArmMesh: GpuMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastFrameNanos = System.nanoTime()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.012f, 0.012f, 0.018f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        uMvpLoc = GLES20.glGetUniformLocation(program, "uMvp")
        uModelLoc = GLES20.glGetUniformLocation(program, "uModel")
        uCamPosLoc = GLES20.glGetUniformLocation(program, "uCamPos")
        uSpotPosLoc = GLES20.glGetUniformLocation(program, "uSpotPos")
        uSpotDirLoc = GLES20.glGetUniformLocation(program, "uSpotDir")
        uSpotIntensityLoc = GLES20.glGetUniformLocation(program, "uSpotIntensity")
        uFogDensityLoc = GLES20.glGetUniformLocation(program, "uFogDensity")
        uIsViewmodelLoc = GLES20.glGetUniformLocation(program, "uIsViewmodel")
        uLightPosLoc = GLES20.glGetUniformLocation(program, "uLightPos")
        uLightColorLoc = GLES20.glGetUniformLocation(program, "uLightColor")
        uLightRadiusLoc = GLES20.glGetUniformLocation(program, "uLightRadius")

        aPosLoc = GLES20.glGetAttribLocation(program, "aPos")
        aNormalLoc = GLES20.glGetAttribLocation(program, "aNormal")
        aColorLoc = GLES20.glGetAttribLocation(program, "aColor")
        aEmissiveLoc = GLES20.glGetAttribLocation(program, "aEmissive")

        worldMesh = SceneGeometry.buildStaticWorld(simulation.map)
        fuseRedMesh = SceneGeometry.buildFuseCore(1.0f, 0.16f, 0.18f)
        fuseGreenMesh = SceneGeometry.buildFuseCore(0.20f, 0.95f, 0.55f)
        batteryMesh = SceneGeometry.buildBatteryMesh()
        exitLockedMesh = SceneGeometry.buildExitDoor(1.0f, 0.12f, 0.16f)
        exitUnlockedMesh = SceneGeometry.buildExitDoor(0.22f, 0.95f, 0.55f)
        monsterBodyMesh = SceneGeometry.buildMonsterTorsoAndHead()
        monsterJawMesh = SceneGeometry.buildMonsterJaw()
        monsterLeftArmMesh = SceneGeometry.buildMonsterArm(isLeft = true)
        monsterRightArmMesh = SceneGeometry.buildMonsterArm(isLeft = false)
        playerLeftArmMesh = SceneGeometry.buildPlayerLeftArm()
        playerRightArmMesh = SceneGeometry.buildPlayerRightArmWithFlashlight()

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.coerceAtLeast(1).toFloat()
        val fov = if (ratio < 1f) 76f else 66f
        Matrix.perspectiveM(projMatrix, 0, fov, ratio, 0.08f, 75f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        simulation.step(dt)
        val snap = simulation.snapshot()

        // Slight crimson tint to background sky during jumpscare or high danger
        val bgRed = if (snap.phase == GamePhase.JUMPSCARE) 0.18f else 0.012f + snap.dangerLevel * 0.03f
        GLES20.glClearColor(bgRed, 0.012f, 0.016f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        GLES20.glUseProgram(program)

        // Build Camera LookAt Matrix
        val yawRad = Math.toRadians(snap.camYaw.toDouble())
        val pitchRad = Math.toRadians(snap.camPitch.toDouble())
        val fx = (cos(pitchRad) * sin(yawRad)).toFloat()
        val fy = sin(pitchRad).toFloat()
        val fz = (-cos(pitchRad) * cos(yawRad)).toFloat()

        val camX = snap.camX
        val camY = snap.camY
        val camZ = snap.camZ

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            camX + fx, camY + fy, camZ + fz,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Upload lighting uniforms
        GLES20.glUniform3f(uCamPosLoc, camX, camY, camZ)
        GLES20.glUniform3f(uSpotPosLoc, camX, camY - 0.08f, camZ)
        GLES20.glUniform3f(uSpotDirLoc, fx, fy, fz)
        GLES20.glUniform1f(uSpotIntensityLoc, snap.flashlightIntensity)
        val fog = if (snap.phase == GamePhase.JUMPSCARE) 0.03f else snap.fogDensity
        GLES20.glUniform1f(uFogDensityLoc, fog)
        GLES20.glUniform1f(uIsViewmodelLoc, 0f)

        uploadPointLights(snap.pointLights)

        // 1. Static world
        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(worldMesh)

        // 2. Fuse cores
        for (fuse in snap.fuses) {
            Matrix.setIdentityM(modelMatrix, 0)
            val bob = sin(snap.time * 2.5f + fuse.id) * 0.08f
            Matrix.translateM(modelMatrix, 0, fuse.x, 1.38f + bob, fuse.z)
            Matrix.rotateM(modelMatrix, 0, snap.time * 55f + fuse.id * 40f, 0f, 1f, 0f)
            drawMesh(if (fuse.collected) fuseGreenMesh else fuseRedMesh)
        }

        // 3. Battery pickups
        for (bat in snap.batteries) {
            if (!bat.active) continue
            Matrix.setIdentityM(modelMatrix, 0)
            val bob = sin(snap.time * 3.0f + bat.id) * 0.09f
            Matrix.translateM(modelMatrix, 0, bat.x, 0.52f + bob, bat.z)
            Matrix.rotateM(modelMatrix, 0, snap.time * 75f, 0f, 1f, 0f)
            drawMesh(batteryMesh)
        }

        // 4. Exit Blast Door
        Matrix.setIdentityM(modelMatrix, 0)
        val doorOffset = if (snap.exitUnlocked) 0.0f else 0.0f
        Matrix.translateM(modelMatrix, 0, snap.exitX, doorOffset, snap.exitZ - 1.12f)
        drawMesh(if (snap.exitUnlocked) exitUnlockedMesh else exitLockedMesh)

        // 5. Gorilla-Tag-Inspired Monster ("SUBJECT-09")
        drawMonster(snap)

        // 6. First-Person Player Gorilla Arms & Flashlight (Viewmodel rendered in camera space)
        if (snap.phase == GamePhase.PLAYING || snap.phase == GamePhase.PAUSED) {
            drawViewmodelArms(snap)
        }
    }

    private fun drawMonster(snap: RenderSnapshot) {
        val mx = snap.monsterX
        val my = snap.monsterY
        val mz = snap.monsterZ
        val yawDeg = snap.monsterYawDeg

        // Torso + Skull
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, mx, my, mz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        // Slight hunch rock side-to-side during knuckle-walk
        Matrix.rotateM(modelMatrix, 0, snap.monsterBodyTiltDeg, 0f, 0f, 1f)
        Matrix.rotateM(modelMatrix, 0, snap.monsterHunchDeg, 1f, 0f, 0f)
        drawMesh(monsterBodyMesh)

        // Hinged lower jaw (snaps open when roaring/hunting/jumpscaring)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, mx, my, mz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, snap.monsterBodyTiltDeg, 0f, 0f, 1f)
        Matrix.rotateM(modelMatrix, 0, snap.monsterHunchDeg, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, 0f, 2.06f, 0.36f)
        Matrix.rotateM(modelMatrix, 0, snap.monsterJawOpenDeg, 1f, 0f, 0f)
        drawMesh(monsterJawMesh)

        // Left Giant Gorilla Arm
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, mx, my, mz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, snap.monsterBodyTiltDeg, 0f, 0f, 1f)
        Matrix.translateM(modelMatrix, 0, -0.72f, 1.85f, 0.10f)
        Matrix.rotateM(modelMatrix, 0, snap.monsterLeftArmPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, -10f, 0f, 0f, 1f)
        drawMesh(monsterLeftArmMesh)

        // Right Giant Gorilla Arm
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, mx, my, mz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, snap.monsterBodyTiltDeg, 0f, 0f, 1f)
        Matrix.translateM(modelMatrix, 0, 0.72f, 1.85f, 0.10f)
        Matrix.rotateM(modelMatrix, 0, snap.monsterRightArmPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, 10f, 0f, 0f, 1f)
        drawMesh(monsterRightArmMesh)
    }

    private fun drawViewmodelArms(snap: RenderSnapshot) {
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUniform1f(uIsViewmodelLoc, 1f)

        val walkBobX = snap.armBobX
        val walkBobY = snap.armBobY

        // Viewmodel uses projection * model directly (camera at origin looking down -Z)
        // Left Gorilla-style hand
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.30f - walkBobX * 0.5f, -0.26f + walkBobY, -0.05f)
        Matrix.rotateM(modelMatrix, 0, 14f, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, snap.leftArmSwingDeg, 1f, 0f, 0f)
        drawViewmodelMesh(playerLeftArmMesh)

        // Right Gorilla-style hand holding Flashlight
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.30f + walkBobX * 0.5f, -0.25f - walkBobY, -0.05f)
        Matrix.rotateM(modelMatrix, 0, -10f, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, snap.rightArmSwingDeg, 1f, 0f, 0f)
        drawViewmodelMesh(playerRightArmMesh)

        GLES20.glUniform1f(uIsViewmodelLoc, 0f)
    }

    private fun drawMesh(mesh: GpuMesh) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        bindAndDraw(mesh)
    }

    private fun drawViewmodelMesh(mesh: GpuMesh) {
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
        bindAndDraw(mesh)
    }

    private fun bindAndDraw(mesh: GpuMesh) {
        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)

        val buf: FloatBuffer = mesh.vertexBuffer
        val stride = 10 * 4

        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormalLoc)
        GLES20.glVertexAttribPointer(aNormalLoc, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aColorLoc)
        GLES20.glVertexAttribPointer(aColorLoc, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(9)
        GLES20.glEnableVertexAttribArray(aEmissiveLoc)
        GLES20.glVertexAttribPointer(aEmissiveLoc, 1, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun uploadPointLights(lights: List<RenderPointLight>) {
        val posArr = FloatArray(18)
        val colArr = FloatArray(18)
        val radArr = FloatArray(6)
        for (i in 0 until 6) {
            if (i < lights.size) {
                val l = lights[i]
                posArr[i * 3] = l.x
                posArr[i * 3 + 1] = l.y
                posArr[i * 3 + 2] = l.z
                colArr[i * 3] = l.r
                colArr[i * 3 + 1] = l.g
                colArr[i * 3 + 2] = l.b
                radArr[i] = l.radius
            } else {
                radArr[i] = 0.001f
            }
        }
        GLES20.glUniform3fv(uLightPosLoc, 6, posArr, 0)
        GLES20.glUniform3fv(uLightColorLoc, 6, colArr, 0)
        GLES20.glUniform1fv(uLightRadiusLoc, 6, radArr, 0)
    }

    private fun createProgram(vsSource: String, fsSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSource)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            attribute float aEmissive;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vEmissive;

            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
                vColor = aColor;
                vEmissive = aEmissive;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            uniform vec3 uCamPos;
            uniform vec3 uSpotPos;
            uniform vec3 uSpotDir;
            uniform float uSpotIntensity;
            uniform float uFogDensity;
            uniform float uIsViewmodel;

            uniform vec3 uLightPos[6];
            uniform vec3 uLightColor[6];
            uniform float uLightRadius[6];

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vEmissive;

            void main() {
                if (uIsViewmodel > 0.5) {
                    vec3 vmNormal = normalize(vNormal);
                    float vmDiff = max(dot(vmNormal, normalize(vec3(0.2, 0.7, 0.6))), 0.22);
                    vec3 vmLit = vColor * (vmDiff * (0.35 + 0.65 * uSpotIntensity)) + vColor * vEmissive * 1.4;
                    gl_FragColor = vec4(clamp(vmLit, 0.0, 1.0), 1.0);
                    return;
                }

                vec3 N = normalize(vNormal);
                // Procedural surface grime / texture grain for concrete & bark
                float grain = sin(vWorldPos.x * 7.3 + vWorldPos.z * 5.7) * cos(vWorldPos.y * 9.1);
                vec3 baseCol = vColor * (0.90 + 0.14 * grain);

                // Near-pitch-black ambient moonlight
                vec3 lit = baseCol * 0.045;

                // Player Flashlight Spotlight
                vec3 toFrag = vWorldPos - uSpotPos;
                float dist = length(toFrag);
                vec3 L = normalize(-toFrag);
                vec3 fragFromSpot = -L;
                float theta = dot(fragFromSpot, normalize(uSpotDir));
                float spotCone = smoothstep(0.78, 0.94, theta);
                float atten = 1.0 / (1.0 + 0.055 * dist + 0.018 * dist * dist);
                float diff = max(dot(N, L), 0.12);
                lit += baseCol * vec3(1.0, 0.93, 0.78) * diff * spotCone * atten * 2.75 * uSpotIntensity;

                // Subtle close-range player aura so walls right in front remain faintly discernible
                float nearGlow = max(0.0, 1.0 - dist / 3.4);
                lit += baseCol * 0.13 * nearGlow * nearGlow;

                // Dynamic Point Lights (fuses, exit beacon, monster red eye glow)
                for (int i = 0; i < 6; i++) {
                    vec3 pToFrag = uLightPos[i] - vWorldPos;
                    float pDist = length(pToFrag);
                    float rad = uLightRadius[i];
                    if (pDist < rad) {
                        vec3 pL = pToFrag / max(pDist, 0.001);
                        float pAtten = 1.0 - (pDist / rad);
                        pAtten = pAtten * pAtten;
                        float pDiff = max(dot(N, pL), 0.25);
                        lit += baseCol * uLightColor[i] * pDiff * pAtten * 2.1;
                    }
                }

                // Exponential pitch-black darkness fog
                float camDist = length(vWorldPos - uCamPos);
                float fogFactor = exp(-pow(camDist * uFogDensity, 1.55));
                fogFactor = clamp(fogFactor, 0.0, 1.0);
                vec3 fogColor = vec3(0.012, 0.012, 0.018);

                vec3 fogged = mix(fogColor, lit, fogFactor);

                // Emissive elements (monster's glowing crimson eyes, fuse cores, exit gate beacons)
                // pierce through the darkness fog!
                vec3 finalCol = fogged + vColor * vEmissive * (1.25 - 0.35 * (1.0 - fogFactor));
                gl_FragColor = vec4(clamp(finalCol, 0.0, 1.0), 1.0);
            }
        """
    }
}
