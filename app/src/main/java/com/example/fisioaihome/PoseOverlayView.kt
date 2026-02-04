package com.example.fisioaihome

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult

class PoseOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var poseResult: PoseLandmarkerResult? = null
    private var isFrontCamera: Boolean = true

    private val pointPaint: Paint
    private val linePaint: Paint

    init {
        // 🔹 PONTOS (landmarks)
        pointPaint = Paint().apply {
            color = Color.GREEN
            style = Paint.Style.FILL
            strokeWidth = 8f
            isAntiAlias = true
        }

        // 🔹 LINHAS (conexões)
        linePaint = Paint().apply {
            color = Color.GREEN
            style = Paint.Style.STROKE
            strokeWidth = 4f
            isAntiAlias = true
        }
    }

    // ===================== PUBLIC =====================

    fun setResults(
        result: PoseLandmarkerResult,
        isFrontCamera: Boolean
    ) {
        this.poseResult = result
        this.isFrontCamera = isFrontCamera
        invalidate()
    }

    fun clear() {
        poseResult = null
        invalidate()
    }

    // ===================== DRAW =====================

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val result = poseResult ?: return
        val landmarks = result.landmarks()
        if (landmarks.isEmpty()) return

        val poseLandmarks = landmarks[0]

        // 🔹 Desenha pontos
        for (landmark in poseLandmarks) {
            val x = translateX(landmark.x())
            val y = translateY(landmark.y())
            canvas.drawCircle(x, y, 6f, pointPaint)
        }

        // 🔹 Desenha conexões
        drawConnections(canvas, poseLandmarks)
    }

    // ===================== HELPERS =====================

    private fun translateX(x: Float): Float {
        return if (isFrontCamera) {
            width - x * width
        } else {
            x * width
        }
    }

    private fun translateY(y: Float): Float {
        return y * height
    }

    private fun drawConnections(
        canvas: Canvas,
        lm: List<NormalizedLandmark>
    ) {

        fun line(a: Int, b: Int) {
            if (a >= lm.size || b >= lm.size) return

            val x1 = translateX(lm[a].x())
            val y1 = translateY(lm[a].y())
            val x2 = translateX(lm[b].x())
            val y2 = translateY(lm[b].y())

            canvas.drawLine(x1, y1, x2, y2, linePaint)
        }

        // Tronco
        line(11, 12)
        line(11, 23)
        line(12, 24)
        line(23, 24)

        // Braços
        line(11, 13)
        line(13, 15)
        line(12, 14)
        line(14, 16)

        // Pernas
        line(23, 25)
        line(25, 27)
        line(24, 26)
        line(26, 28)
    }
}
