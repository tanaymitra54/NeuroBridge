package com.neurobridge.app

import android.content.Context
import android.util.Log
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CameraManager(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val previewView: PreviewView,
    private val onFacesDetected: (List<FaceData>) -> Unit
) {
    private var cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var camera: Camera? = null
    
    // ML Kit Face Detector Configuration
    private val faceDetectorOptions = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
        .setMinFaceSize(0.15f) // Minimum face size to detect (15% of image)
        .build()
    
    private val faceDetector = FaceDetection.getClient(faceDetectorOptions)
    
    /**
     * Start the camera and begin face detection
     */
    fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                
                // Preview Use Case
                val preview = Preview.Builder()
                    .build()
                    .also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                
                // Image Analysis Use Case (for face detection)
                val imageAnalyzer = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(cameraExecutor, FaceAnalyzer())
                    }
                
                // Use back camera (chest-mounted)
                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                
                // Unbind any previous use cases
                cameraProvider.unbindAll()
                
                // Bind use cases to camera
                camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalyzer
                )
                
                Log.d("CameraManager", "✅ Camera started successfully")
                
            } catch (e: Exception) {
                Log.e("CameraManager", "❌ Camera initialization failed", e)
            }
            
        }, ContextCompat.getMainExecutor(context))
    }
    
    /**
     * Stop the camera and release resources
     */
    fun stopCamera() {
        camera = null
        cameraExecutor.shutdown()
        faceDetector.close()
        Log.d("CameraManager", "🛑 Camera stopped")
    }
    
    /**
     * Inner class that analyzes each camera frame for faces
     */
    private inner class FaceAnalyzer : ImageAnalysis.Analyzer {
        private var lastAnalyzedTimestamp = 0L
        private val analysisIntervalMs = 500L // Analyze every 500ms
        
        @androidx.camera.core.ExperimentalGetImage
        override fun analyze(imageProxy: ImageProxy) {
            val currentTimestamp = System.currentTimeMillis()
            
            // Throttle analysis to avoid overwhelming the system
            if (currentTimestamp - lastAnalyzedTimestamp >= analysisIntervalMs) {
                lastAnalyzedTimestamp = currentTimestamp
                
                val mediaImage = imageProxy.image
                if (mediaImage != null) {
                    val image = InputImage.fromMediaImage(
                        mediaImage,
                        imageProxy.imageInfo.rotationDegrees
                    )
                    
                    // Process with ML Kit
                    faceDetector.process(image)
                        .addOnSuccessListener { faces ->
                            if (faces.isNotEmpty()) {
                                Log.d("FaceAnalyzer", "👤 Detected ${faces.size} face(s)")
                                
                                val faceDataList = faces.map { face ->
                                    FaceData(
                                        boundingBox = face.boundingBox,
                                        smilingProbability = face.smilingProbability ?: 0f,
                                        leftEyeOpenProbability = face.leftEyeOpenProbability ?: 0f,
                                        rightEyeOpenProbability = face.rightEyeOpenProbability ?: 0f,
                                        headEulerAngleY = face.headEulerAngleY, // Left/right turn
                                        headEulerAngleZ = face.headEulerAngleZ  // Tilt
                                    )
                                }
                                
                                // Send face data to callback
                                onFacesDetected(faceDataList)
                            }
                        }
                        .addOnFailureListener { e ->
                            Log.e("FaceAnalyzer", "❌ Face detection failed", e)
                        }
                        .addOnCompleteListener {
                            imageProxy.close()
                        }
                } else {
                    imageProxy.close()
                }
            } else {
                imageProxy.close()
            }
        }
    }
}

/**
 * Data class representing detected face information
 */
data class FaceData(
    val boundingBox: android.graphics.Rect,
    val smilingProbability: Float,
    val leftEyeOpenProbability: Float,
    val rightEyeOpenProbability: Float,
    val headEulerAngleY: Float = 0f,  // Head rotation (looking left/right)
    val headEulerAngleZ: Float = 0f   // Head tilt
) {
    /**
     * Helper function: Is the person smiling?
     */
    fun isSmiling(): Boolean = smilingProbability > 0.7f
    
    /**
     * Helper function: Are eyes open?
     */
    fun hasEyesOpen(): Boolean = 
        (leftEyeOpenProbability + rightEyeOpenProbability) / 2 > 0.5f
    
    /**
     * Helper function: Is the person looking at the camera?
     * (Head angle close to center)
     */
    fun isLookingAtCamera(): Boolean = 
        Math.abs(headEulerAngleY) < 15f // Within 15 degrees
}