package com.example.fisioaihome

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.fisioaihome.data.AppDatabase
import com.example.fisioaihome.data.SessionEntity
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.atan2

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var poseOverlayView: PoseOverlayView
    private lateinit var playerView: PlayerView
    private lateinit var exoPlayer: ExoPlayer
    private lateinit var tvStatus: TextView
    private lateinit var btnReset: Button
    private lateinit var btnHistory: Button
    private lateinit var btnEndSession: Button

    private lateinit var cameraExecutor: ExecutorService
    private var cameraProvider: ProcessCameraProvider? = null
    private var poseLandmarker: PoseLandmarker? = null

    private val toneGenerator =
        ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)

    private var moveCount = 0
    private var isDown = false
    private var sessionStartTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        previewView = findViewById(R.id.previewView)
        poseOverlayView = findViewById(R.id.poseOverlay)
        playerView = findViewById(R.id.playerExercise)
        tvStatus = findViewById(R.id.tvStatus)
        btnReset = findViewById(R.id.btnReset)
        btnHistory = findViewById(R.id.btnHistory)
        btnEndSession = findViewById(R.id.btnEndSession)

        previewView.implementationMode =
            PreviewView.ImplementationMode.COMPATIBLE

        setupExoPlayer()

        tvStatus.text = "Movimentos: 0"
        sessionStartTime = System.currentTimeMillis()

        cameraExecutor = Executors.newSingleThreadExecutor()
        setupPoseLandmarker()

        btnReset.setOnClickListener {
            salvarSessao()
            resetarSessao()
        }

        btnEndSession.setOnClickListener {
            salvarSessao()
            resetarSessao()
        }

        btnHistory.setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }

        if (!hasCameraPermission()) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA),
                1001
            )
        }
    }

    // ===================== EXOPLAYER =====================
    private fun setupExoPlayer() {
        exoPlayer = ExoPlayer.Builder(this).build()

        val mediaItem = MediaItem.fromUri(
            Uri.parse(
                "android.resource://$packageName/${R.raw.flexao_joelho}"
            )
        )

        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.repeatMode = Player.REPEAT_MODE_ALL
        exoPlayer.volume = 0f
        exoPlayer.prepare()
        exoPlayer.play()

        playerView.player = exoPlayer
        playerView.useController = false
    }

    override fun onResume() {
        super.onResume()
        if (hasCameraPermission()) startCamera()
        exoPlayer.play()
    }

    override fun onPause() {
        super.onPause()
        cameraProvider?.unbindAll()
        exoPlayer.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        poseLandmarker?.close()
        toneGenerator.release()
        exoPlayer.release()
    }

    // ===================== CAMERA =====================
    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            cameraProvider = providerFuture.get()

            val preview = Preview.Builder().build().apply {
                setSurfaceProvider(previewView.surfaceProvider)
            }

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(
                    ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                )
                .setOutputImageFormat(
                    ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888
                )
                .build()

            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                val bitmap = imageProxy.toBitmap()
                val rotated =
                    rotateBitmap(
                        bitmap,
                        imageProxy.imageInfo.rotationDegrees
                    )

                val mpImage =
                    BitmapImageBuilder(rotated).build()

                poseLandmarker?.detectAsync(
                    mpImage,
                    System.currentTimeMillis()
                )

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

    // ===================== MEDIAPIPE =====================
    private fun setupPoseLandmarker() {
        val options =
            PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(
                    BaseOptions.builder()
                        .setModelAssetPath(
                            "pose_landmarker_lite.task"
                        )
                        .build()
                )
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setResultListener { result, _ ->
                    runOnUiThread {
                        poseOverlayView.setResults(result, true)

                        if (result.landmarks().isNotEmpty()) {
                            val lm = result.landmarks()[0]

                            val angle =
                                calculateAngle(
                                    lm[24].x(), lm[24].y(),
                                    lm[26].x(), lm[26].y(),
                                    lm[28].x(), lm[28].y()
                                )

                            if (angle < 110) isDown = true
                            if (isDown && angle > 150) {
                                moveCount++
                                isDown = false
                                tvStatus.text =
                                    "Movimentos: $moveCount"
                                toneGenerator.startTone(
                                    ToneGenerator.TONE_PROP_BEEP,
                                    120
                                )
                            }
                        }
                    }
                }
                .build()

        poseLandmarker =
            PoseLandmarker.createFromOptions(this, options)
    }

    // ===================== SESSÃO =====================
    private fun salvarSessao() {
        if (moveCount == 0) return

        val session = SessionEntity(
            reps = moveCount,
            durationSeconds =
                ((System.currentTimeMillis()
                        - sessionStartTime) / 1000),
            timestamp = System.currentTimeMillis()
        )

        lifecycleScope.launch(Dispatchers.IO) {
            AppDatabase.getDatabase(this@MainActivity)
                .sessionDao()
                .insert(session)
        }
    }

    private fun resetarSessao() {
        moveCount = 0
        isDown = false
        sessionStartTime = System.currentTimeMillis()
        tvStatus.text = "Movimentos: 0"
    }

    // ===================== UTILS =====================
    private fun rotateBitmap(
        bitmap: Bitmap,
        rotation: Int
    ): Bitmap {
        if (rotation == 0) return bitmap
        val matrix = Matrix().apply {
            postRotate(rotation.toFloat())
        }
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
            atan2(
                (cy - by).toDouble(),
                (cx - bx).toDouble()
            ) -
                    atan2(
                        (ay - by).toDouble(),
                        (ax - bx).toDouble()
                    )
        )
        val result = abs(angle)
        return if (result > 180)
            360 - result else result
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
}
