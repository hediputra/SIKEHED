package com.example.ui

import android.graphics.Rect
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

data class FaceResult(
    val faceCount: Int,
    val boundingBox: Rect,
    val smilingProbability: Float,
    val leftEyeOpenProbability: Float,
    val rightEyeOpenProbability: Float,
    val headEulerAngleY: Float, // Yaw (Turn left/right)
    val headEulerAngleZ: Float  // Roll (Tilt)
)

class FaceAnalyzer(
    private val onFaceDetected: (FaceResult) -> Unit,
    private val onNoFaceDetected: () -> Unit
) : ImageAnalysis.Analyzer {

    private val options = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
        .build()

    private val detector = FaceDetection.getClient(options)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage != null) {
            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            detector.process(image)
                .addOnSuccessListener { faces ->
                    if (faces.isNotEmpty()) {
                        val face = faces[0]
                        val result = FaceResult(
                            faceCount = faces.size,
                            boundingBox = face.boundingBox,
                            smilingProbability = face.smilingProbability ?: -1f,
                            leftEyeOpenProbability = face.leftEyeOpenProbability ?: -1f,
                            rightEyeOpenProbability = face.rightEyeOpenProbability ?: -1f,
                            headEulerAngleY = face.headEulerAngleY,
                            headEulerAngleZ = face.headEulerAngleZ
                        )
                        onFaceDetected(result)
                    } else {
                        onNoFaceDetected()
                    }
                }
                .addOnFailureListener {
                    onNoFaceDetected()
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        } else {
            imageProxy.close()
        }
    }
}
