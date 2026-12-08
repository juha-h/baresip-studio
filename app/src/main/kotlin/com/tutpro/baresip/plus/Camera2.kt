package com.tutpro.baresip.plus

import android.Manifest
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.*
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Range
import android.view.OrientationEventListener
import android.view.Surface
import androidx.annotation.RequiresPermission
import java.nio.ByteBuffer
import java.util.concurrent.Executor

class Camera2(
    private val w: Int,
    private val h: Int,
    private val fps: Int,
    private val userData: Long
) {

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var imageReader: ImageReader? = null
    private var previewSurface: Surface? = null
    @Volatile
    private var isRunning = false
    private var orientationListener: OrientationEventListener? = null
    private var sensorOrientation = 0
    private var isFrontFacing = false

    fun startBackground() {
        bgThread = HandlerThread("CameraBg").apply { start() }
        bgHandler = Handler(bgThread!!.looper)
    }

    fun stopBackground() {
        val thread = bgThread ?: return
        bgThread = null
        bgHandler = null
        if (Thread.currentThread() != thread) {
            thread.quitSafely()
            try {
                thread.join()
            } catch (_: InterruptedException) {
            }
        }
        else
            thread.quitSafely()
        Log.d("Camera2", "stopBackground")
    }

    @RequiresPermission(Manifest.permission.CAMERA)
    @Suppress("unused")
    fun startCamera(previewSurface: Surface?, facing: Int) {
        val width = if (w > 0) w else 640
        val height = if (h > 0) h else 480
        this.previewSurface = previewSurface
        isFrontFacing = (facing == CameraCharacteristics.LENS_FACING_FRONT)
        startBackground()
        try {
            imageReader = ImageReader.newInstance(width, height, ImageFormat.YUV_420_888, 3).apply {
                setOnImageAvailableListener(imageAvailListener, bgHandler)
            }
        } catch (e: Exception) {
            Log.e("Camera2", "Failed to create ImageReader: ${e.message}")
            return
        }
        isRunning = true
        try {
            val cameraId = getCameraId(facing)
            cameraId?.let  { id ->
                val characteristics = cameraManager?.getCameraCharacteristics(id)
                sensorOrientation = characteristics?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
                cameraManager?.openCamera(id, camStateCallback, bgHandler)
            }
        } catch (e: Exception) {
            Log.e("Camera2", "Exception opening camera: ${e.message}")
            e.printStackTrace()
        }

        if (orientationListener == null && appContext != null) {
            orientationListener = object : OrientationEventListener(appContext) {
                override fun onOrientationChanged(orientation: Int) {
                    if (orientation == ORIENTATION_UNKNOWN) return
                    val rotation = when (orientation) {
                        in 45 until 135 -> 270
                        in 135 until 225 -> 180
                        in 225 until 315 -> 90
                        else -> 0
                    }
                    val degrees = if (isFrontFacing)
                        (sensorOrientation + rotation) % 360
                    else
                        (sensorOrientation - rotation + 360) % 360
                    if (isRunning)
                        setRotation(userData, degrees)
                }
            }
        }
        orientationListener?.enable()
    }

    @Throws(CameraAccessException::class)
    private fun getCameraId(facing: Int): String? {
        cameraManager?.cameraIdList?.forEach { id ->
            val c = cameraManager!!.getCameraCharacteristics(id)
            val lensFacing = c.get(CameraCharacteristics.LENS_FACING)
            if (lensFacing != null && lensFacing == facing) return id
        }
        return null
    }

    @Suppress("unused")
    fun stopCamera() {
        Log.d("Camera2", "stopCamera")
        if (!isRunning) return
        isRunning = false
        orientationListener?.disable()
        try {
            imageReader?.setOnImageAvailableListener(null, null)
        } catch (e: Exception) {
            Log.e("Camera2", "Exception clearing imageReader listener: ${e.message}")
        }
        try {
            bgHandler?.removeCallbacksAndMessages(null)
        } catch (e: Exception) {
            Log.e("Camera2", "Exception clearing bgHandler callbacks: ${e.message}")
        }
        try {
            captureSession?.close()
        } catch (e: Exception) {
            Log.e("Camera2", "Exception closing captureSession: ${e.message}")
        }
        captureSession = null
        try {
            cameraDevice?.close()
        } catch (e: Exception) {
            Log.e("Camera2", "Exception closing cameraDevice: ${e.message}")
        }
        cameraDevice = null
        try {
            imageReader?.close()
        } catch (e: Exception) {
            Log.e("Camera2", "Exception closing imageReader: ${e.message}")
        }
        imageReader = null
        stopBackground()
    }

    private val imageAvailListener = ImageReader.OnImageAvailableListener { reader ->
        if (!isRunning) return@OnImageAvailableListener
        val image = try {
            reader.acquireLatestImage()
        } catch (_: Exception) {
            null
        } ?: return@OnImageAvailableListener

        try {
            if (!isRunning) return@OnImageAvailableListener
            val planes = image.planes
            if (planes != null && planes.isNotEmpty()) {
                val plane0: ByteBuffer = planes[0].buffer
                val plane1: ByteBuffer? = if (planes.size > 1) planes[1].buffer else null
                val plane2: ByteBuffer? = if (planes.size > 2) planes[2].buffer else null

                pushFrame(
                    userData,
                    plane0,
                    planes[0].rowStride,
                    planes[0].pixelStride,
                    plane1,
                    plane1?.let { planes[1].rowStride } ?: 0,
                    plane1?.let { planes[1].pixelStride } ?: 0,
                    plane2,
                    plane2?.let { planes[2].rowStride } ?: 0,
                    plane2?.let { planes[2].pixelStride } ?: 0
                )
            }
        } catch (e: Exception) {
            Log.e("Camera2", "Exception in imageAvailListener: ${e.message}")
        } finally {
            try {
                image.close()
            } catch (_: Exception) {
            }
        }
    }

    private val camStateCallback = object : CameraDevice.StateCallback() {
        override fun onOpened(camera: CameraDevice) {
            if (!isRunning) {
                camera.close()
                return
            }
            cameraDevice = camera

            try {
                val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                val targets = mutableListOf<Surface>()

                previewSurface?.let {
                    builder.addTarget(it)
                    targets.add(it)
                }

                imageReader?.surface?.let {
                    builder.addTarget(it)
                    targets.add(it)
                }

                builder.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(fps, fps))

                val outputConfigs = targets.map { OutputConfiguration(it) }
                val executor = Executor { command -> bgHandler?.post(command) }
                val sessionConfig = SessionConfiguration(
                    SessionConfiguration.SESSION_REGULAR,
                    outputConfigs,
                    executor,
                    object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(session: CameraCaptureSession) {
                            if (!isRunning) {
                                session.close()
                                return
                            }
                            captureSession = session
                            try {
                                session.setRepeatingRequest(builder.build(), null, bgHandler)
                            } catch (e: CameraAccessException) {
                                Log.e("Camera2", "CameraAccessException in setRepeatingRequest: ${e.message}")
                            } catch (e: IllegalStateException) {
                                Log.e("Camera2", "CameraDevice closed in setRepeatingRequest: ${e.message}")
                            } catch (e: Exception) {
                                Log.e("Camera2", "Exception in setRepeatingRequest: ${e.message}")
                            }
                        }
                        override fun onConfigureFailed(session: CameraCaptureSession) {
                            // You can add callbacks or logs
                        }
                    }
                )

                camera.createCaptureSession(sessionConfig)

            } catch (e: Exception) {
                Log.e("Camera2", "Exception in onOpened: ${e.message}")
                e.printStackTrace()
            } catch (e: IllegalStateException) {
                Log.e(TAG, "IllegalStateException: ${e.message}")
                e.printStackTrace()
            }

        }

        override fun onDisconnected(camera: CameraDevice) {
            camera.close()
        }

        override fun onError(camera: CameraDevice, error: Int) {
            camera.close()
        }

        override fun onClosed(camera: CameraDevice) {
            Log.d("Camera2", "onClosed")
        }
    }

    @Suppress("KotlinJniMissingFunction")
    external fun pushFrame(
        userData: Long,
        plane0: ByteBuffer, rowStride0: Int, pixStride0: Int,
        plane1: ByteBuffer?, rowStride1: Int, pixStride1: Int,
        plane2: ByteBuffer?, rowStride2: Int, pixStride2: Int
    )

    @Suppress("KotlinJniMissingFunction")
    external fun setRotation(userData: Long, degrees: Int)

    companion object {
        private var cameraManager: CameraManager? = null
        private var appContext: Context? = null

        @JvmStatic
        fun setCameraManager(cm: CameraManager) {
            cameraManager = cm
        }

        @JvmStatic
        fun setContext(ctx: Context) {
            appContext = ctx.applicationContext
        }
    }
}
