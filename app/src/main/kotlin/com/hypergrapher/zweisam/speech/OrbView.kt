package com.hypergrapher.zweisam.speech

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.view.Choreographer
import android.view.TextureView
import com.hypergrapher.zweisam.R
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.roundToInt

private const val VERTEX = "attribute vec2 a_at; void main() { gl_Position = vec4(a_at, 0.0, 1.0); }"

/** How fast it follows the voice, up and down, and how fast its size does. */
private const val UP = 22f
private const val DOWN = 6f
private const val SIZE = 3f

/** The web app's `follow`: the same speed at any frame rate. */
internal fun follow(
    now: Float,
    target: Float,
    seconds: Float,
    rate: Float,
) = now + (target - now) * (1 - exp(-seconds * rate))

/**
 * The voice as light and liquid, drawn by the same shader as the web app's, `res/raw/voice.frag`. It draws on a thread
 * of its own. If this phone can't, [onDrawing] is never called, and whoever shows it keeps the plain bars.
 */
class OrbView(
    context: Context,
) : TextureView(context),
    TextureView.SurfaceTextureListener {
    /** The loudness of this moment, from 0 to 1. */
    @Volatile var level = 0f

    /** My colour and the other one's, as red, green and blue. */
    @Volatile var own = floatArrayOf(0f, 0f, 0f)

    @Volatile var other = floatArrayOf(0f, 0f, 0f)

    /** The first picture is there. */
    var onDrawing: () -> Unit = {}

    private val fragment = context.resources.openRawResource(R.raw.voice).use { it.readBytes().decodeToString() }
    private var renderer: Renderer? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(
        texture: SurfaceTexture,
        width: Int,
        height: Int,
    ) {
        renderer = Renderer(texture).also { it.start(width, height) }
    }

    override fun onSurfaceTextureSizeChanged(
        texture: SurfaceTexture,
        width: Int,
        height: Int,
    ) {
        renderer?.resize(width, height)
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        renderer?.stop()
        renderer = null
        // The drawing thread releases it, after its last picture.
        return false
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    private inner class Renderer(
        private val texture: SurfaceTexture,
    ) : Choreographer.FrameCallback {
        private val thread = HandlerThread("orb")
        private lateinit var handler: Handler
        private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var context: EGLContext = EGL14.EGL_NO_CONTEXT
        private var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var stopped = false
        private var width = 0
        private var height = 0
        private var size = 0
        private var time = 0
        private var loudness = 0
        private var energy = 0
        private var ownColor = 0
        private var otherColor = 0
        private var from = 0L
        private var before = 0L
        private var shown = 0f
        private var slow = 0f
        private var frames = 0

        fun start(
            width: Int,
            height: Int,
        ) {
            thread.start()
            handler = Handler(thread.looper)
            handler.post {
                scale(width, height)
                if (open()) Choreographer.getInstance().postFrameCallback(this)
            }
        }

        fun resize(
            width: Int,
            height: Int,
        ) {
            handler.post { scale(width, height) }
        }

        fun stop() {
            handler.post {
                stopped = true
                if (display != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                    if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                    EGL14.eglReleaseThread()
                }
                texture.release()
                thread.quitSafely()
            }
        }

        /** Half the screen's pixels are plenty for something this soft, and easy on an old phone. */
        private fun scale(
            viewWidth: Int,
            viewHeight: Int,
        ) {
            val share = minOf(resources.displayMetrics.density, 3f) / 2f / resources.displayMetrics.density
            width = (viewWidth * share).roundToInt().coerceAtLeast(1)
            height = (viewHeight * share).roundToInt().coerceAtLeast(1)
            texture.setDefaultBufferSize(width, height)
        }

        private fun open(): Boolean {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return false
            val wanted =
                intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE,
                    EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_RED_SIZE,
                    8,
                    EGL14.EGL_GREEN_SIZE,
                    8,
                    EGL14.EGL_BLUE_SIZE,
                    8,
                    EGL14.EGL_ALPHA_SIZE,
                    8,
                    EGL14.EGL_NONE,
                )
            val configs = arrayOfNulls<EGLConfig>(1)
            val found = IntArray(1)
            if (!EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, found, 0) || found[0] == 0) return false
            val es2 = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, es2, 0)
            surface = EGL14.eglCreateWindowSurface(display, configs[0], texture, intArrayOf(EGL14.EGL_NONE), 0)
            if (context == EGL14.EGL_NO_CONTEXT || surface == EGL14.EGL_NO_SURFACE) return false
            return EGL14.eglMakeCurrent(display, surface, surface, context) && build()
        }

        private fun build(): Boolean {
            val program = GLES20.glCreateProgram()
            for ((type, source) in listOf(GLES20.GL_VERTEX_SHADER to VERTEX, GLES20.GL_FRAGMENT_SHADER to fragment)) {
                val shader = GLES20.glCreateShader(type)
                GLES20.glShaderSource(shader, source)
                GLES20.glCompileShader(shader)
                GLES20.glAttachShader(program, shader)
            }
            GLES20.glLinkProgram(program)
            val linked = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
            if (linked[0] == 0) return false
            GLES20.glUseProgram(program)
            // One triangle that covers the whole view.
            val corners =
                ByteBuffer
                    .allocateDirect(6 * Float.SIZE_BYTES)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer()
                    .put(floatArrayOf(-1f, -1f, 3f, -1f, -1f, 3f))
            corners.position(0)
            val at = GLES20.glGetAttribLocation(program, "a_at")
            GLES20.glEnableVertexAttribArray(at)
            GLES20.glVertexAttribPointer(at, 2, GLES20.GL_FLOAT, false, 0, corners)
            size = GLES20.glGetUniformLocation(program, "u_size")
            time = GLES20.glGetUniformLocation(program, "u_time")
            loudness = GLES20.glGetUniformLocation(program, "u_level")
            energy = GLES20.glGetUniformLocation(program, "u_energy")
            ownColor = GLES20.glGetUniformLocation(program, "u_own")
            otherColor = GLES20.glGetUniformLocation(program, "u_other")
            return true
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (stopped) return
            if (from == 0L) {
                from = frameTimeNanos
                before = frameTimeNanos
            }
            val seconds = ((frameTimeNanos - before) / 1e9f).coerceIn(0f, 0.1f)
            before = frameTimeNanos
            val target = level
            shown = follow(shown, target, seconds, if (target > shown) UP else DOWN)
            slow = follow(slow, target, seconds, SIZE)
            GLES20.glViewport(0, 0, width, height)
            GLES20.glUniform2f(size, width.toFloat(), height.toFloat())
            GLES20.glUniform1f(time, (frameTimeNanos - from) / 1e9f)
            GLES20.glUniform1f(loudness, shown)
            GLES20.glUniform1f(energy, slow)
            GLES20.glUniform3fv(ownColor, 1, own, 0)
            GLES20.glUniform3fv(otherColor, 1, other, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
            if (!EGL14.eglSwapBuffers(display, surface)) return
            if (++frames == 2) this@OrbView.post { onDrawing() }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }
}
