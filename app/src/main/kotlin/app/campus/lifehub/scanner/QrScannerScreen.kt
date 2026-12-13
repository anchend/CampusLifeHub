package app.campus.lifehub.scanner

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect as AndroidRect
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.campus.lifehub.ui.glass.rememberGlassHaptics
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

@Composable
fun QrScannerScreen(
  onDecoded: (String) -> Unit,
  onOpenManualPaste: () -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val haptics = rememberGlassHaptics()
  val scope = rememberCoroutineScope()

  BackHandler { onDismiss() }

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var torchEnabled by remember { mutableStateOf(false) }
  var flashAvailable by remember { mutableStateOf(true) }
  var zoom2x by remember { mutableStateOf(false) }
  var isDecodingGallery by remember { mutableStateOf(false) }
  var statusHint by remember { mutableStateOf("对准胖乖、798、趣智、海尔、U净、悠洗等校园设备二维码") }
  val delivered = remember { AtomicBoolean(false) }
  var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

  fun deliverResult(code: String) {
    if (delivered.compareAndSet(false, true)) {
      haptics.confirm()
      onDecoded(code)
    }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    hasCameraPermission = granted
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null && !isDecodingGallery) {
      isDecodingGallery = true
      statusHint = "正在离线识别相册图片中的二维码…"
      scope.launch {
        val result = try {
          withContext(Dispatchers.IO) {
            QrImageDecoder.decodeUri(context, uri)
          }
        } finally {
          isDecodingGallery = false
        }
        if (result != null) {
          deliverResult(result)
        } else {
          statusHint = "未识别到二维码。若是屏幕上的码，请确保清晰且二维码占画面 1/3 以上，或关闭相册压缩后使用原图"
        }
      }
    }
  }

  LaunchedEffect(Unit) {
    if (!hasCameraPermission) {
      permissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  val controller = remember { Camera2QrController(context) }
  DisposableEffect(lifecycleOwner, hasCameraPermission) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_PAUSE -> controller.stop()
        Lifecycle.Event.ON_RESUME -> {
          val tv = textureViewRef
          if (hasCameraPermission && tv != null && tv.isAvailable && !delivered.get()) {
            controller.start(
              textureView = tv,
              viewWidth = tv.width,
              viewHeight = tv.height,
              onCodeFound = ::deliverResult,
              onFlashCapability = { flashAvailable = it },
              onError = { statusHint = it },
              onHint = { if (!isDecodingGallery) statusHint = it }
            )
          }
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      controller.release()
    }
  }

  LaunchedEffect(torchEnabled) {
    controller.setTorch(torchEnabled)
  }

  LaunchedEffect(zoom2x) {
    controller.setZoomRatio(if (zoom2x) 2f else 1f)
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        enabled = hasCameraPermission
      ) {
        haptics.tick()
        controller.triggerAutoFocus()
        statusHint = "正在重新对焦，请保持画面稳定…"
      }
  ) {
    if (hasCameraPermission) {
      AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
          TextureView(ctx).apply {
            textureViewRef = this
            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
              override fun onSurfaceTextureAvailable(
                surface: SurfaceTexture,
                width: Int,
                height: Int
              ) {
                controller.start(
                  textureView = this@apply,
                  viewWidth = width,
                  viewHeight = height,
                  onCodeFound = ::deliverResult,
                  onFlashCapability = { flashAvailable = it },
                  onError = { err ->
                    statusHint = err
                  },
                  onHint = { hint -> if (!isDecodingGallery) statusHint = hint }
                )
              }

              override fun onSurfaceTextureSizeChanged(
                surface: SurfaceTexture,
                width: Int,
                height: Int
              ) {
                controller.configureTransform(this@apply, width, height)
              }

              override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                controller.stop()
                return true
              }

              override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
          }
        }
      )

      ScannerReticleOverlay()
    } else {
      Column(
        modifier = Modifier
          .align(Alignment.Center)
          .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Text(
          text = "需要相机权限进行扫码",
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
          fontWeight = FontWeight.SemiBold
        )
        Text(
          text = "一码校园仅在本地即时识别设备二维码，绝不拍照留存或上传。也可以直接从相册选图或粘贴链接。",
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White.copy(alpha = 0.78f),
          textAlign = TextAlign.Center
        )
        Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
          Text("授予相机权限")
        }
      }
    }

    // 顶部工具栏
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.45f)
      ) {
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "关闭扫码",
            tint = Color.White
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.45f)
      ) {
        Text(
          text = "统一校园扫一扫",
          color = Color.White,
          style = MaterialTheme.typography.labelLarge,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
      }

      Surface(
        shape = CircleShape,
        color = if (torchEnabled && flashAvailable) Color(0xFF0EA5E9) else Color.Black.copy(alpha = 0.45f)
      ) {
        IconButton(onClick = {
          if (flashAvailable) {
            haptics.tick()
            torchEnabled = !torchEnabled
          } else {
            statusHint = "当前摄像头不支持手电筒补光"
          }
        }) {
          Icon(
            imageVector = if (torchEnabled && flashAvailable) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
            contentDescription = "手电筒",
            tint = if (flashAvailable) Color.White else Color.White.copy(alpha = 0.45f)
          )
        }
      }
    }

    // 底部提示与快捷入口
    Column(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      if (hasCameraPermission) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (!zoom2x) Color(0xFF0EA5E9) else Color.Black.copy(alpha = 0.52f),
            modifier = Modifier.clickable {
              haptics.tick()
              zoom2x = false
            }
          ) {
            Text(
              text = "1x",
              color = Color.White,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
          }
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (zoom2x) Color(0xFF0EA5E9) else Color.Black.copy(alpha = 0.52f),
            modifier = Modifier.clickable {
              haptics.tick()
              zoom2x = true
            }
          ) {
            Text(
              text = "2x 远距扫码",
              color = Color.White,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Black.copy(alpha = 0.56f)
      ) {
        Text(
          text = statusHint,
          color = Color.White.copy(alpha = 0.92f),
          style = MaterialTheme.typography.bodySmall,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        FilledTonalButton(
          onClick = {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          enabled = !isDecodingGallery,
          modifier = Modifier.weight(1f),
          colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = Color.White.copy(alpha = 0.16f),
            contentColor = Color.White
          )
        ) {
          Icon(
            imageVector = Icons.Rounded.PhotoLibrary,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.size(6.dp))
          Text(if (isDecodingGallery) "识别中…" else "相册识码")
        }

        FilledTonalButton(
          onClick = onOpenManualPaste,
          modifier = Modifier.weight(1f),
          colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = Color.White.copy(alpha = 0.16f),
            contentColor = Color.White
          )
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentPaste,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.size(6.dp))
          Text("粘贴链接")
        }
      }
    }
  }
}

@Composable
private fun ScannerReticleOverlay() {
  val transition = rememberInfiniteTransition(label = "scan_line")
  val lineProgress by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2000, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "scan_line_y"
  )

  Canvas(
    modifier = Modifier
      .fillMaxSize()
      .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
  ) {
    val boxSize = minOf(size.width, size.height) * 0.66f
    val left = (size.width - boxSize) / 2f
    val top = (size.height - boxSize) / 2f - size.height * 0.04f
    val rect = Rect(left, top, left + boxSize, top + boxSize)

    // 半透明暗幕 + 镂空扫描窗
    drawRect(color = Color.Black.copy(alpha = 0.52f))
    drawRoundRect(
      color = Color.Transparent,
      topLeft = rect.topLeft,
      size = rect.size,
      cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
      blendMode = BlendMode.Clear
    )

    // 四角高亮描边
    val corner = 26.dp.toPx()
    val strokeW = 4.dp.toPx()
    val accent = Color(0xFF38BDF8)
    val cornersPath = Path().apply {
      moveTo(rect.left, rect.top + corner)
      lineTo(rect.left, rect.top)
      lineTo(rect.left + corner, rect.top)

      moveTo(rect.right - corner, rect.top)
      lineTo(rect.right, rect.top)
      lineTo(rect.right, rect.top + corner)

      moveTo(rect.right, rect.bottom - corner)
      lineTo(rect.right, rect.bottom)
      lineTo(rect.right - corner, rect.bottom)

      moveTo(rect.left + corner, rect.bottom)
      lineTo(rect.left, rect.bottom)
      lineTo(rect.left, rect.bottom - corner)
    }
    drawPath(
      path = cornersPath,
      color = accent,
      style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )

    // 动态激光线
    val laserY = rect.top + 16.dp.toPx() + (rect.height - 32.dp.toPx()) * lineProgress
    drawLine(
      brush = Brush.horizontalGradient(
        colors = listOf(Color.Transparent, accent, Color.White, accent, Color.Transparent),
        startX = rect.left + 12.dp.toPx(),
        endX = rect.right - 12.dp.toPx()
      ),
      start = Offset(rect.left + 12.dp.toPx(), laserY),
      end = Offset(rect.right - 12.dp.toPx(), laserY),
      strokeWidth = 2.5.dp.toPx(),
      cap = StrokeCap.Round
    )
  }
}

private class Camera2QrController(private val context: Context) {

  private var bgThread: HandlerThread? = null
  private var bgHandler: Handler? = null
  private var cameraDevice: CameraDevice? = null
  private var captureSession: CameraCaptureSession? = null
  private var imageReader: ImageReader? = null
  private var previewSurface: Surface? = null
  private var previewBuilder: CaptureRequest.Builder? = null
  private var previewSize: Size = Size(1280, 720)
  private var sensorOrientation: Int = 90
  private var sensorActiveArray: AndroidRect? = null
  private var maxZoomRatio: Float = 1f
  private var currentZoomRatio: Float = 1f
  private var hasFlash: Boolean = false
  private val lastDecodeAt = AtomicLong(0L)
  private var torchOn: Boolean = false

  @SuppressLint("MissingPermission")
  fun start(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    onCodeFound: (String) -> Unit,
    onFlashCapability: (Boolean) -> Unit = {},
    onError: (String) -> Unit,
    onHint: (String) -> Unit = {}
  ) {
    stop()
    val thread = HandlerThread("Camera2QrThread").also { it.start() }
    val handler = Handler(thread.looper)
    bgThread = thread
    bgHandler = handler

    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    if (manager == null) {
      onError("当前设备不支持相机服务")
      return
    }

    val cameraId = runCatching {
      manager.cameraIdList.firstOrNull { id ->
        val chars = manager.getCameraCharacteristics(id)
        chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
      } ?: manager.cameraIdList.firstOrNull()
    }.getOrNull()

    if (cameraId == null) {
      onError("未找到可用摄像头，请使用相册识码或粘贴链接")
      return
    }

    val chars = manager.getCameraCharacteristics(cameraId)
    sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
    sensorActiveArray = chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
    maxZoomRatio = (chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f).coerceAtLeast(1f)
    hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    textureView.post { onFlashCapability(hasFlash) }
    val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
    val choices = streamMap?.getOutputSizes(SurfaceTexture::class.java)?.toList().orEmpty()
    previewSize = chooseOptimalSize(choices)

    textureView.post { configureTransform(textureView, viewWidth, viewHeight) }

    val yuvChoices = streamMap?.getOutputSizes(ImageFormat.YUV_420_888)?.toList().orEmpty()
    // 1920 而不是 1280：脏屏/低对比度设备码要靠像素冗余才能被自适应阈值救回来，
    // 分辨率越高，单个模块的采样点越多，二值化时越不容易把模块和污渍混为一谈。
    val decodeSize = chooseOptimalSize(yuvChoices, maxWidth = 1920)

    val reader = ImageReader.newInstance(
      decodeSize.width,
      decodeSize.height,
      ImageFormat.YUV_420_888,
      2
    )
    var failStreak = 0
    reader.setOnImageAvailableListener({ r ->
      val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
      try {
        val now = System.currentTimeMillis()
        if (now - lastDecodeAt.get() >= 120L) {
          lastDecodeAt.set(now)
          val text = QrImageDecoder.decodeYuvImage(img)
          if (!text.isNullOrBlank()) {
            textureView.post { onCodeFound(text) }
          } else {
            failStreak++
            // 连续约 4 秒（120ms/帧）都读不到，就主动给操作建议，
            // 而不是让用户盯着一条不变的提示一直举着手机。
            if (failStreak == 34) {
              textureView.post {
                onHint("屏幕码请靠近至占满取景框，并避开强光直射或水渍反光")
              }
            } else if (failStreak == 68) {
              textureView.post {
                onHint("可先用系统相机拍清屏幕，再点左下「相册识码」读取原图")
              }
            }
          }
        }
      } finally {
        img.close()
      }
    }, handler)
    imageReader = reader

    runCatching {
      manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
        override fun onOpened(camera: CameraDevice) {
          cameraDevice = camera
          createSession(camera, textureView, reader, handler, onError)
        }

        override fun onDisconnected(camera: CameraDevice) {
          camera.close()
          cameraDevice = null
        }

        override fun onError(camera: CameraDevice, error: Int) {
          camera.close()
          cameraDevice = null
          textureView.post { onError("相机启动失败（错误码 $error），可使用相册识码") }
        }
      }, handler)
    }.onFailure {
      onError("无法打开摄像头：${it.localizedMessage ?: "未知错误"}")
    }
  }

  private fun createSession(
    camera: CameraDevice,
    textureView: TextureView,
    reader: ImageReader,
    handler: Handler,
    onError: (String) -> Unit
  ) {
    val st = textureView.surfaceTexture ?: return
    st.setDefaultBufferSize(previewSize.width, previewSize.height)
    previewSurface?.release()
    val surface = Surface(st)
    previewSurface = surface
    val targets = listOf(surface, reader.surface)

    runCatching {
      val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
        addTarget(surface)
        addTarget(reader.surface)
        set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
        set(
          CaptureRequest.FLASH_MODE,
          if (torchOn && hasFlash) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
        )
        applyZoomToBuilder(this, currentZoomRatio)
      }
      previewBuilder = builder

      @Suppress("DEPRECATION")
      camera.createCaptureSession(targets, object : CameraCaptureSession.StateCallback() {
        override fun onConfigured(session: CameraCaptureSession) {
          if (cameraDevice == null) return
          captureSession = session
          runCatching {
            session.setRepeatingRequest(builder.build(), null, handler)
          }
        }

        override fun onConfigureFailed(session: CameraCaptureSession) {
          textureView.post { onError("相机预览配置失败，请重试或改用相册识码") }
        }
      }, handler)
    }.onFailure {
      textureView.post { onError("相机预览初始化失败") }
    }
  }

  fun setTorch(enabled: Boolean) {
    torchOn = enabled
    if (!hasFlash) return
    val session = captureSession ?: return
    val builder = previewBuilder ?: return
    val handler = bgHandler ?: return
    runCatching {
      builder.set(
        CaptureRequest.FLASH_MODE,
        if (enabled) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
      )
      session.setRepeatingRequest(builder.build(), null, handler)
    }
  }

  fun setZoomRatio(ratio: Float) {
    currentZoomRatio = ratio.coerceIn(1f, maxZoomRatio)
    val session = captureSession ?: return
    val builder = previewBuilder ?: return
    val handler = bgHandler ?: return
    runCatching {
      applyZoomToBuilder(builder, currentZoomRatio)
      session.setRepeatingRequest(builder.build(), null, handler)
    }
  }

  fun triggerAutoFocus() {
    val session = captureSession ?: return
    val builder = previewBuilder ?: return
    val handler = bgHandler ?: return
    runCatching {
      builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_START)
      session.capture(builder.build(), null, handler)
      builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_IDLE)
      session.setRepeatingRequest(builder.build(), null, handler)
    }
  }

  private fun applyZoomToBuilder(builder: CaptureRequest.Builder, ratio: Float) {
    val safeRatio = ratio.coerceIn(1f, maxZoomRatio)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, safeRatio)
    } else {
      val active = sensorActiveArray ?: return
      val cropW = (active.width() / safeRatio).toInt().coerceAtLeast(1)
      val cropH = (active.height() / safeRatio).toInt().coerceAtLeast(1)
      val dx = (active.width() - cropW) / 2
      val dy = (active.height() - cropH) / 2
      builder.set(
        CaptureRequest.SCALER_CROP_REGION,
        AndroidRect(active.left + dx, active.top + dy, active.left + dx + cropW, active.top + dy + cropH)
      )
    }
  }

  fun configureTransform(textureView: TextureView, viewWidth: Int, viewHeight: Int) {
    if (viewWidth <= 0 || viewHeight <= 0) return
    val matrix = Matrix()
    val viewRect = RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat())
    val rotated = sensorOrientation == 90 || sensorOrientation == 270
    val bufferW = if (rotated) previewSize.height.toFloat() else previewSize.width.toFloat()
    val bufferH = if (rotated) previewSize.width.toFloat() else previewSize.height.toFloat()

    val scaleX = viewWidth / bufferW
    val scaleY = viewHeight / bufferH
    val scale = maxOf(scaleX, scaleY)
    val scaledW = bufferW * scale
    val scaledH = bufferH * scale

    matrix.setScale(scaledW / viewWidth, scaledH / viewHeight, viewRect.centerX(), viewRect.centerY())
    textureView.setTransform(matrix)
  }

  fun stop() {
    runCatching { captureSession?.close() }
    captureSession = null
    runCatching { cameraDevice?.close() }
    cameraDevice = null
    runCatching { imageReader?.close() }
    imageReader = null
    runCatching { previewSurface?.release() }
    previewSurface = null
    previewBuilder = null
    bgThread?.quitSafely()
    bgThread = null
    bgHandler = null
  }

  fun release() = stop()

  private fun chooseOptimalSize(choices: List<Size>, maxWidth: Int = 1920): Size {
    if (choices.isEmpty()) return Size(1280, 720)
    val candidates = choices.filter { it.width <= maxWidth && it.height <= maxWidth }
    val pool = if (candidates.isNotEmpty()) candidates else choices
    return pool.minByOrNull { size ->
      val ratioDiff = kotlin.math.abs((size.width.toFloat() / size.height) - (16f / 9f))
      val areaDiff = kotlin.math.abs(size.width - 1280) / 1280f
      ratioDiff * 2f + areaDiff
    } ?: Size(1280, 720)
  }
}
