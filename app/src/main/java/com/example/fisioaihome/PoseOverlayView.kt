package com.example.fisioaihome

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult

class PoseOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var results: PoseLandmarkerResult? = null
    private var isFrontCamera: Boolean = false

    private val pointPaint = Paint().apply {
        color = Color.GREEN
        style = Paint.Style.FILL
        strokeWidth = 10f
        isAntiAlias = true
    }

    private val linePaint = Paint().apply {
        color = Color.GREEN
        style = Paint.Style.STROKE
        strokeWidth = 6f
        isAntiAlias = true
    }

    fun setResults(
        result: PoseLandmarkerResult,
        isFrontCamera: Boolean
    ) {
        this.results = result
        this.isFrontCamera = isFrontCamera
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val result = results ?: return
        if (result.landmarks().isEmpty()) return

        val landmarks = result.landmarks()[0]

        // Desenha pontos
        for (landmark in landmarks) {
            val x = mapX(landmark.x())
            val y = landmark.y() * height
            canvas.drawCircle(x, y, 8f, pointPaint)
        }

        // Conexões principais do corpo
        drawLine(canvas, landmarks, 11, 13) // Ombro E - Cotovelo E
        drawLine(canvas, landmarks, 13, 15) // Cotovelo E - Pulso E

        drawLine(canvas, landmarks, 12, 14) // Ombro D - Cotovelo D
        drawLine(canvas, landmarks, 14, 16) // Cotovelo D - Pulso D

        drawLine(canvas, landmarks, 11, 12) // Ombros
        drawLine(canvas, landmarks, 11, 23) // Tronco E
        drawLine(canvas, landmarks, 12, 24) // Tronco D
        drawLine(canvas, landmarks, 23, 24) // Quadris

        drawLine(canvas, landmarks, 23, 25) // Quadril E - Joelho E
        drawLine(canvas, landmarks, 25, 27) // Joelho E - Tornozelo E

        drawLine(canvas, landmarks, 24, 26) // Quadril D - Joelho D
        drawLine(canvas, landmarks, 26, 28) // Joelho D - Tornozelo D
    }

    private fun drawLine(
        canvas: Canvas,
        landmarks: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>,
        start: Int,
        end: Int
    ) {
        val startX = mapX(landmarks[start].x())
        val startY = landmarks[start].y() * height
        val endX = mapX(landmarks[end].x())
        val endY = landmarks[end].y() * height

        canvas.drawLine(
            startX,
            startY,
            endX,
            endY,
            linePaint
        )
    }

    private fun mapX(x: Float): Float {
        return if (isFrontCamera) {
            (1f - x) * width
        } else {
            x * width
        }
    }
}
