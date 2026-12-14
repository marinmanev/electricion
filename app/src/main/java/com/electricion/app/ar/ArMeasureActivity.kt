package com.electricion.app.ar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PointF
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.electricion.app.R
import com.google.ar.core.Anchor
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.DepthPoint
import com.google.ar.core.Plane
import com.google.ar.core.Point
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableException
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.hypot

/**
 * Measures a room with the phone camera (Google ARCore).
 * The user aims a cross at each corner of the room and taps "Add corner".
 * Only the position on the floor counts, so a corner can be aimed at any height.
 * Returns the corners in metres as float arrays [EXTRA_XS] and [EXTRA_YS].
 */
class ArMeasureActivity : ComponentActivity(), GLSurfaceView.Renderer {

    companion object {
        const val EXTRA_XS = "xs"
        const val EXTRA_YS = "ys"
    }

    private var session: Session? = null
    private var installRequested = false
    private lateinit var surface: GLSurfaceView
    private lateinit var measureOverlay: MeasureOverlay
    private lateinit var info: TextView

    private val background = BackgroundRenderer()
    private var textureSet = false
    private var displayChanged = false
    private var viewW = 0
    private var viewH = 0

    private val anchors = mutableListOf<Anchor>() // only touched on the GL thread
    private val addRequested = AtomicBoolean(false)
    private val undoRequested = AtomicBoolean(false)

    /** Latest corner positions on the floor plane (x, z), read by the UI thread when finishing. */
    @Volatile private var floorCorners: List<Pair<Float, Float>> = emptyList()

    private val view = FloatArray(16)
    private val proj = FloatArray(16)
    private val viewProj = FloatArray(16)

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            Toast.makeText(this, R.string.ar_camera_denied, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density

        surface = GLSurfaceView(this).apply {
            preserveEGLContextOnPause = true
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            setRenderer(this@ArMeasureActivity)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        measureOverlay = MeasureOverlay(this)
        info = TextView(this).apply {
            setTextColor(Color.WHITE)
            setBackgroundColor(0x99000000.toInt())
            textSize = 15f
            setPadding((16 * d).toInt(), (12 * d).toInt(), (16 * d).toInt(), (12 * d).toInt())
            setText(R.string.ar_searching)
        }
        fun button(text: Int, onClick: () -> Unit) = Button(this).apply {
            setText(text)
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = (4 * d).toInt(); marginEnd = (4 * d).toInt()
            }
        }
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding((8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt(), (24 * d).toInt())
            addView(button(R.string.ar_undo) { undoRequested.set(true) })
            addView(button(R.string.ar_add) { addRequested.set(true) })
            addView(button(R.string.ar_finish) { finishRoom() })
        }
        val root = FrameLayout(this).apply {
            addView(surface)
            addView(measureOverlay)
            addView(info, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP).apply {
                topMargin = (32 * d).toInt()
            })
            addView(buttons, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        }
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.CAMERA)
            return
        }
        if (session == null) {
            try {
                when (ArCoreApk.getInstance().requestInstall(this, !installRequested)) {
                    ArCoreApk.InstallStatus.INSTALL_REQUESTED -> {
                        installRequested = true
                        return
                    }
                    ArCoreApk.InstallStatus.INSTALLED -> Unit
                }
                val s = Session(this)
                val config = Config(s).apply {
                    planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
                    focusMode = Config.FocusMode.AUTO
                    if (s.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) depthMode = Config.DepthMode.AUTOMATIC
                }
                s.configure(config)
                session = s
            } catch (e: UnavailableException) {
                fail(e.javaClass.simpleName)
                return
            } catch (e: Exception) {
                fail(e.message ?: e.javaClass.simpleName)
                return
            }
        }
        try {
            session?.resume()
        } catch (e: CameraNotAvailableException) {
            fail(e.message ?: "camera")
            session = null
            return
        }
        surface.onResume()
        displayChanged = true
    }

    override fun onPause() {
        super.onPause()
        if (session != null) {
            surface.onPause()
            session?.pause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        session?.close()
        session = null
    }

    private fun fail(reason: String) {
        Toast.makeText(this, getString(R.string.ar_unavailable, reason), Toast.LENGTH_LONG).show()
        finish()
    }

    private fun finishRoom() {
        val corners = floorCorners
        if (corners.size < 3) {
            Toast.makeText(this, R.string.ar_need_three, Toast.LENGTH_SHORT).show()
            return
        }
        // Looking down at the floor, ARCore's x runs right and z runs towards the viewer,
        // which matches the plan's x right / y down.
        setResult(RESULT_OK, Intent().apply {
            putExtra(EXTRA_XS, corners.map { it.first }.toFloatArray())
            putExtra(EXTRA_YS, corners.map { it.second }.toFloatArray())
        })
        finish()
    }

    // ---- GL thread ----

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        background.createOnGlThread()
        textureSet = false
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        viewW = width
        viewH = height
        displayChanged = true
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val s = session ?: return
        if (!textureSet) {
            s.setCameraTextureName(background.textureId)
            textureSet = true
        }
        if (displayChanged && viewW > 0) {
            @Suppress("DEPRECATION")
            val rotation = windowManager.defaultDisplay.rotation
            s.setDisplayGeometry(rotation, viewW, viewH)
            displayChanged = false
        }
        val frame = try { s.update() } catch (e: Exception) { return }
        background.draw(frame)

        val camera = frame.camera
        if (camera.trackingState != TrackingState.TRACKING) {
            runOnUiThread { info.setText(R.string.ar_searching) }
            measureOverlay.update(emptyList(), emptyList(), null, false)
            return
        }

        val hit = frame.hitTest(viewW / 2f, viewH / 2f).firstOrNull { h ->
            when (val t = h.trackable) {
                is Plane -> t.isPoseInPolygon(h.hitPose)
                is DepthPoint -> true
                is Point -> t.orientationMode == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL
                else -> false
            }
        }
        if (undoRequested.getAndSet(false) && anchors.isNotEmpty()) {
            anchors.removeAt(anchors.size - 1).detach()
        }
        if (addRequested.getAndSet(false) && hit != null) {
            anchors += hit.createAnchor()
        }

        camera.getViewMatrix(view, 0)
        camera.getProjectionMatrix(proj, 0, 0.05f, 100f)
        Matrix.multiplyMM(viewProj, 0, proj, 0, view, 0)

        val poses = anchors.map { it.pose }
        floorCorners = poses.map { it.tx() to it.tz() }
        val lengths = (0 until poses.size - 1).map { floorDist(poses[it], poses[it + 1]) }
        val aimPose = hit?.hitPose
        val liveLen = if (aimPose != null && poses.isNotEmpty()) floorDist(poses.last(), aimPose) else 0f

        measureOverlay.update(
            poses.map { project(it) },
            lengths,
            aimPose?.let { project(it) },
            hit != null,
        )
        val count = poses.size
        runOnUiThread {
            info.text = if (count == 0) getString(R.string.ar_aim) else getString(R.string.ar_status, count, liveLen)
        }
    }

    /** Horizontal distance only: the plan is a view from above. */
    private fun floorDist(a: Pose, b: Pose) = hypot(a.tx() - b.tx(), a.tz() - b.tz())

    private fun project(p: Pose): PointF? {
        val world = floatArrayOf(p.tx(), p.ty(), p.tz(), 1f)
        val clip = FloatArray(4)
        Matrix.multiplyMV(clip, 0, viewProj, 0, world, 0)
        if (clip[3] <= 0f) return null
        val nx = clip[0] / clip[3]
        val ny = clip[1] / clip[3]
        return PointF((nx + 1f) / 2f * viewW, (1f - ny) / 2f * viewH)
    }
}
