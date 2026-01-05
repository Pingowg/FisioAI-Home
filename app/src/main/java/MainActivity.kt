package com.example.fisioaihome

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.fisioaihome.data.AppDatabase
import com.example.fisioaihome.data.SessionEntity
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.atan2

class MainActivity : AppCompatActivity() {

    private lateinit var viewFinder: PreviewView
    private lateinit var poseOverlayView: PoseOverlayView
    private lateinit var tvStatus: TextView
    private lateinit var btnReset: FloatingActionButton
    private lateinit var btnHistory: FloatingActionButton
    private lateinit var btnEndSession: Button

    private lateinit var cameraExecutor: ExecutorService
    private var cameraProvider: ProcessCameraProvider? = null
    private var poseLandmarker: PoseLandmarker? = null

    private val toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)

    private var movementCount = 0
    private var isDown = false
    private var sessionStartTime = 0L

    private var isCameraActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        viewFinder = findViewById(R.id.viewFinder)
        poseOverlayView = findViewById(R.id.poseOverlayView)
        tvStatus = findViewById(R.id.tvStatus)
        btnReset = findViewById(R.id.btnReset)
        btnHistory = findViewById(R.id.btnHistory)
        btnEndSession = findViewById(R.id.btnEndSession)

        tvStatus.text = "Movimentos: 0"
        sessionStartTime = System.currentTimeMillis()

        btnReset.setOnClickListener {
            salvarSessao()
            resetarSessao()
        }

        btnEndSession.setOnClickListener {
            encerrarSessao()
        }

        btnHistory.setOnClickListener {
            encerrarCamera()
            startActivity(Intent(this, HistoryActivity::class.java))
        }

        cameraExecutor = Executors.newSingleThreadExecutor()

        if (hasCameraPermission()) {
            setupPoseLandmarker()
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA),
                1001
            )
        }
    }

    // ==================== MEDIAPIPE ====================

    private fun setupPoseLandmarker() {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("pose_landmarker_lite.task")
            .build()

        val options = PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setResultListener { result, _ ->
                runOnUiThread {
                    poseOverlayView.setResults(result, true)

                    if (result.landmarks().isNotEmpty()) {
                        val lm = result.landmarks()[0]

                        val angle = calculateAngle(
                            lm[24].x(), lm[24].y(),
                            lm[26].x(), lm[26].y(),
                            lm[28].x(), lm[28].y()
                        )

                        if (angle < 110) {
                            isDown = true
                            btnReset.visibility = View.INVISIBLE
                        }

                        if (isDown && angle > 150) {
                            movementCount++
                            isDown = false
                            tvStatus.text = "Movimentos: $movementCount"

                            toneGenerator.startTone(
                                ToneGenerator.TONE_PROP_BEEP,
                                150
                            )

                            btnReset.visibility = View.VISIBLE
                        }
                    }
                }
            }
            .build()

        poseLandmarker = PoseLandmarker.createFromOptions(this, options)
    }

    // ==================== CÂMERA ====================

    private fun startCamera() {
        isCameraActive = true

        val providerFuture = ProcessCameraProvider.getInstance(this)

        providerFuture.addListener({
            if (!isCameraActive || isDestroyed || isFinishing) return@addListener

            cameraProvider = providerFuture.get()

            val preview = Preview.Builder().build().apply {
                setSurfaceProvider(viewFinder.surfaceProvider)
            }

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()

            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                if (!isCameraActive) {
                    imageProxy.close()
                    return@setAnalyzer
                }

                val bitmap = imageProxy.toBitmap()
                val rotation = imageProxy.imageInfo.rotationDegrees
                val rotatedBitmap = rotateBitmap(bitmap, rotation)

                val mpImage = BitmapImageBuilder(rotatedBitmap).build()
                poseLandmarker?.detectAsync(mpImage, System.currentTimeMillis())

                imageProxy.close()
            }

            cameraProvider?.unbindAll()
            cameraProvider?.bindToLifecycle(
                this,
                CameraSelector.DEFAULT_FRONT_CAMERA,
                preview,
                analysis
            )

        }, ContextCompat.getMainExecutor(this))
    }

    private fun encerrarCamera() {
        isCameraActive = false
        cameraProvider?.unbindAll()
    }

    // ==================== SESSÃO ====================

    private fun salvarSessao() {
        val durationSeconds =
            (System.currentTimeMillis() - sessionStartTime) / 1000

        val session = SessionEntity(
            reps = movementCount,
            durationSeconds = durationSeconds,
            timestamp = System.currentTimeMillis()
        )

        CoroutineScope(Dispatchers.IO).launch {
            AppDatabase.getDatabase(this@MainActivity)
                .sessionDao()
                .insert(session)
        }
    }

    private fun encerrarSessao() {
        salvarSessao()
        encerrarCamera()
        finish()
    }

    private fun resetarSessao() {
        movementCount = 0
        isDown = false
        sessionStartTime = System.currentTimeMillis()
        tvStatus.text = "Movimentos: 0"
    }

    // ==================== UTIL ====================

    private fun rotateBitmap(bitmap: Bitmap, rotation: Int): Bitmap {
        if (rotation == 0) return bitmap
        val matrix = Matrix()
        matrix.postRotate(rotation.toFloat())
        return Bitmap.createBitmap(
            bitmap, 0, 0,
            bitmap.width, bitmap.height,
            matrix, true
        )
    }

    private fun calculateAngle(
        ax: Float, ay: Float,
        bx: Float, by: Float,
        cx: Float, cy: Float
    ): Double {
        val angle = Math.toDegrees(
            atan2((cy - by).toDouble(), (cx - bx).toDouble()) -
                    atan2((ay - by).toDouble(), (ax - bx).toDouble())
        )
        var result = abs(angle)
        if (result > 180) result = 360 - result
        return result
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

    override fun onStop() {
        super.onStop()
        encerrarCamera()
    }

    override fun onDestroy() {
        super.onDestroy()
        encerrarCamera()
        cameraExecutor.shutdown()
        poseLandmarker?.close()
        toneGenerator.release()
    }
}
