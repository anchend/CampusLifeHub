package app.campus.lifehub.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.Image
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import java.util.Arrays
import java.util.concurrent.atomic.AtomicLong

/**
 * 离线二维码解码与重生成。
 *
 * 针对校园设备屏幕常见的反光、贴膜、点阵 LCD 网点与局部污渍，采用从轻量到重度的多策略流水线：
 * 任意一级成功即立刻返回；相机实时帧仅在专用线程上复用紧凑缓冲区，相册大图解码使用局部缓冲区，
 * 避免在 Dispatchers.IO 线程池长期驻留大块堆内存。
 */
object QrImageDecoder {

  private val qrOnlyHints: Map<DecodeHintType, Any> = mapOf(
    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
    DecodeHintType.TRY_HARDER to true,
    DecodeHintType.CHARACTER_SET to "UTF-8"
  )

  private val anyFormatHints: Map<DecodeHintType, Any> = mapOf(
    DecodeHintType.POSSIBLE_FORMATS to listOf(
      BarcodeFormat.QR_CODE,
      BarcodeFormat.DATA_MATRIX,
      BarcodeFormat.AZTEC,
      BarcodeFormat.CODE_128
    ),
    DecodeHintType.TRY_HARDER to true,
    DecodeHintType.CHARACTER_SET to "UTF-8"
  )

  // 仅用于 Camera2 单线程实时帧（≤1920px）的轻量缓冲复用；相册大图不写入 ThreadLocal，防止线程池内存驻留
  private val cameraYuvBuffer = ThreadLocal<ByteArray>()
  private val cameraRowBuffer = ThreadLocal<ByteArray>()
  private val cameraDenoiseA = ThreadLocal<ByteArray>()
  private val cameraDenoiseB = ThreadLocal<ByteArray>()
  private val cameraIntegralBuffer = ThreadLocal<LongArray>()
  private val cameraBinarizedBuffer = ThreadLocal<ByteArray>()

  private val lastExhaustiveAt = AtomicLong(0L)
  private const val EXHAUSTIVE_INTERVAL_MS = 350L

  private const val MAX_DENOISE_PIXELS = 9_000_000
  private const val MAX_GALLERY_SIDE = 4096
  private const val MAX_DECODE_PIXELS = 9_000_000

  // ---------------------------------------------------------------- 相机帧

  fun decodeYuvImage(image: Image): String? {
    val plane = image.planes.firstOrNull() ?: return null
    val width = image.width
    val height = image.height
    val rowStride = plane.rowStride
    val buffer = plane.buffer
    val neededSize = width * height
    val data = cameraYuvBuffer.get()?.takeIf { it.size >= neededSize }
      ?: ByteArray(neededSize).also { cameraYuvBuffer.set(it) }

    if (rowStride == width) {
      buffer.get(data, 0, neededSize)
    } else {
      // 慢路径先清零，防止复用缓冲残留上一帧像素导致串帧
      Arrays.fill(data, 0, neededSize, 0)
      val rowBytes = cameraRowBuffer.get()?.takeIf { it.size >= rowStride }
        ?: ByteArray(rowStride).also { cameraRowBuffer.set(it) }
      for (row in 0 until height) {
        val remaining = buffer.remaining()
        if (remaining <= 0) break
        val toRead = minOf(rowStride, remaining)
        buffer.get(rowBytes, 0, toRead)
        System.arraycopy(rowBytes, 0, data, row * width, minOf(width, toRead))
      }
    }

    return decodeLuminance(data, width, height, forceExhaustive = false, reuseCameraBuffers = true)
  }

  // ---------------------------------------------------------------- 相册图片

  fun decodeUri(context: Context, uri: Uri): String? {
    // 两档分辨率重试：普通清晰照片在 2048 档即可快速解出；点阵 LCD 屏上的码退到 4096 档保留网点细节
    decodeBand(context, uri, maxSide = 2048)?.let { return it }
    return decodeBand(context, uri, maxSide = MAX_GALLERY_SIDE)
  }

  private fun decodeBand(context: Context, uri: Uri, maxSide: Int): String? {
    val bitmap = loadScaledBitmap(context, uri, maxSide) ?: return null
    return try {
      val width = bitmap.width
      val height = bitmap.height
      val luma = ByteArray(width * height)
      val row = IntArray(width)
      for (y in 0 until height) {
        bitmap.getPixels(row, 0, width, 0, y, width, 1)
        val base = y * width
        for (x in 0 until width) {
          val c = row[x]
          val r = (c shr 16) and 0xFF
          val g = (c shr 8) and 0xFF
          val b = c and 0xFF
          // 标准 BT.601 亮度，与相机 Y 平面保持同一量纲
          luma[base + x] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).toByte()
        }
      }
      decodeLuminance(luma, width, height, forceExhaustive = true, reuseCameraBuffers = false)
    } finally {
      bitmap.recycle()
    }
  }

  // ---------------------------------------------------------------- 核心流水线

  private fun decodeLuminance(
    data: ByteArray,
    width: Int,
    height: Int,
    forceExhaustive: Boolean = false,
    reuseCameraBuffers: Boolean = false
  ): String? {
    val cropW = (width * 0.78f).toInt().coerceAtLeast(1)
    val cropH = (height * 0.78f).toInt().coerceAtLeast(1)
    val left = (width - cropW) / 2
    val top = (height - cropH) / 2

    // ① 中心裁剪 + 局部阈值
    decodeRegion(data, width, height, left, top, cropW, cropH, qrOnlyHints, useGlobal = false)
      ?.let { return it }

    // ② 整帧 + 局部阈值
    decodeRegion(data, width, height, 0, 0, width, height, qrOnlyHints, useGlobal = false)
      ?.let { return it }

    // ③ 反色
    decodeInverted(data, width, height)?.let { return it }

    val now = System.currentTimeMillis()
    val exhaustive = forceExhaustive || now - lastExhaustiveAt.get() >= EXHAUSTIVE_INTERVAL_MS
    if (!exhaustive) return null
    lastExhaustiveAt.set(now)

    // ④ 轻度低通去网点（2 遍分离式 [1,2,1]/4，等效 σ≈1.4）
    val smooth = denoise(data, width, height, passes = 2, reuseCameraBuffers = reuseCameraBuffers)
    if (smooth != null) {
      decodeRegion(smooth, width, height, 0, 0, width, height, qrOnlyHints, useGlobal = false)
        ?.let { return it }
      decodeRegion(smooth, width, height, 0, 0, width, height, qrOnlyHints, useGlobal = true)
        ?.let { return it }
      decodeRegion(smooth, width, height, left, top, cropW, cropH, qrOnlyHints, useGlobal = false)
        ?.let { return it }
      adaptiveBinarize(smooth, width, height, reuseCameraBuffers = reuseCameraBuffers)?.let { bin ->
        decodeRegion(bin, width, height, 0, 0, width, height, qrOnlyHints, useGlobal = false)
          ?.let { return it }
      }
    }

    // ④b 相册重模糊 + 对比度拉伸（4 遍，等效 σ≈2.8）：保留预计算结果供后续网格扫描直接复用
    var heavyStretched: ByteArray? = null
    var heavyBin: ByteArray? = null
    if (forceExhaustive) {
      val heavy = denoise(data, width, height, passes = 4, reuseCameraBuffers = false)
      if (heavy != null) {
        val stretched = stretchContrast(heavy, width, height)
        heavyStretched = stretched
        decodeRegion(stretched, width, height, 0, 0, width, height, qrOnlyHints, useGlobal = false)
          ?.let { return it }
        decodeRegion(stretched, width, height, 0, 0, width, height, qrOnlyHints, useGlobal = true)
          ?.let { return it }
        decodeRegion(stretched, width, height, left, top, cropW, cropH, qrOnlyHints, useGlobal = false)
          ?.let { return it }
        heavyBin = adaptiveBinarize(stretched, width, height, reuseCameraBuffers = false)
        heavyBin?.let { bin ->
          decodeRegion(bin, width, height, 0, 0, width, height, qrOnlyHints, useGlobal = false)
            ?.let { return it }
        }
      }
    }

    // ⑤ 全局阈值
    decodeRegion(data, width, height, left, top, cropW, cropH, qrOnlyHints, useGlobal = true)
      ?.let { return it }
    decodeRegion(data, width, height, 0, 0, width, height, qrOnlyHints, useGlobal = true)
      ?.let { return it }

    // ⑥ 自适应二值化（积分图局部均值）
    val rawBin = adaptiveBinarize(data, width, height, reuseCameraBuffers = reuseCameraBuffers)
    if (rawBin != null) {
      decodeRegion(rawBin, width, height, 0, 0, width, height, qrOnlyHints, useGlobal = false)
        ?.let { return it }
      decodeRegion(rawBin, width, height, 0, 0, width, height, anyFormatHints, useGlobal = true)
        ?.let { return it }
    }

    // ⑦ 半分辨率降采样
    downscaleHalf(data, width, height)?.let { half ->
      val hw = width / 2
      val hh = height / 2
      decodeRegion(half, hw, hh, 0, 0, hw, hh, anyFormatHints, useGlobal = false)
        ?.let { return it }
    }

    // ⑧ 全格式兜底
    decodeRegion(data, width, height, 0, 0, width, height, anyFormatHints, useGlobal = false)
      ?.let { return it }

    // ⑨ 相册重叠网格扫描：直接复用上方已算好的 smooth / heavyStretched / heavyBin / rawBin，零重复全图滤波
    if (forceExhaustive && width >= 200 && height >= 200) {
      decodeGridRegions(
        raw = data,
        smooth = smooth,
        heavyStretched = heavyStretched,
        heavyBin = heavyBin,
        rawBin = rawBin,
        width = width,
        height = height
      )?.let { return it }
    }

    return null
  }

  private fun decodeGridRegions(
    raw: ByteArray,
    smooth: ByteArray?,
    heavyStretched: ByteArray?,
    heavyBin: ByteArray?,
    rawBin: ByteArray?,
    width: Int,
    height: Int
  ): String? {
    val cols = 2
    val rows = 3
    val tileW = (width * 0.6f).toInt().coerceAtLeast(100)
    val tileH = (height * 0.6f).toInt().coerceAtLeast(100)
    val stepX = ((width - tileW).toFloat() / (cols - 1).coerceAtLeast(1)).toInt()
    val stepY = ((height - tileH).toFloat() / (rows - 1).coerceAtLeast(1)).toInt()

    for (idx in 0 until cols * rows) {
      val row = idx / cols
      val col = idx % cols
      val left = (col * stepX).coerceIn(0, (width - tileW).coerceAtLeast(0))
      val top = (row * stepY).coerceIn(0, (height - tileH).coerceAtLeast(0))

      decodeRegion(raw, width, height, left, top, tileW, tileH, qrOnlyHints, useGlobal = false)
        ?.let { return it }
      decodeRegion(raw, width, height, left, top, tileW, tileH, qrOnlyHints, useGlobal = true)
        ?.let { return it }

      if (smooth != null) {
        decodeRegion(smooth, width, height, left, top, tileW, tileH, qrOnlyHints, useGlobal = false)
          ?.let { return it }
        decodeRegion(smooth, width, height, left, top, tileW, tileH, qrOnlyHints, useGlobal = true)
          ?.let { return it }
      }

      if (heavyStretched != null) {
        decodeRegion(heavyStretched, width, height, left, top, tileW, tileH, qrOnlyHints, useGlobal = false)
          ?.let { return it }
        decodeRegion(heavyStretched, width, height, left, top, tileW, tileH, qrOnlyHints, useGlobal = true)
          ?.let { return it }
      }

      if (heavyBin != null) {
        decodeRegion(heavyBin, width, height, left, top, tileW, tileH, qrOnlyHints, useGlobal = false)
          ?.let { return it }
      }

      if (rawBin != null) {
        decodeRegion(rawBin, width, height, left, top, tileW, tileH, qrOnlyHints, useGlobal = false)
          ?.let { return it }
      }
    }
    return null
  }

  private fun source(
    data: ByteArray,
    dataWidth: Int,
    dataHeight: Int,
    left: Int,
    top: Int,
    width: Int,
    height: Int
  ): LuminanceSource = PlanarYUVLuminanceSource(
    data, dataWidth, dataHeight, left, top, width, height, false
  )

  private fun decodeRegion(
    data: ByteArray,
    dataWidth: Int,
    dataHeight: Int,
    left: Int,
    top: Int,
    width: Int,
    height: Int,
    hints: Map<DecodeHintType, Any>,
    useGlobal: Boolean
  ): String? {
    if (width < 21 || height < 21) return null
    val src = source(data, dataWidth, dataHeight, left, top, width, height)
    val binarizer = if (useGlobal) GlobalHistogramBinarizer(src) else HybridBinarizer(src)
    return tryDecode(BinaryBitmap(binarizer), hints)
  }

  private fun decodeInverted(data: ByteArray, width: Int, height: Int): String? {
    val src = source(data, width, height, 0, 0, width, height)
    val inverted = try {
      src.invert()
    } catch (_: Throwable) {
      return null
    }
    return tryDecode(BinaryBitmap(HybridBinarizer(inverted)), qrOnlyHints)
  }

  private fun tryDecode(bitmap: BinaryBitmap, hints: Map<DecodeHintType, Any>): String? {
    val reader = MultiFormatReader()
    reader.setHints(hints)
    return try {
      reader.decodeWithState(bitmap)?.text?.takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
      null
    } finally {
      reader.reset()
    }
  }

  // ---------------------------------------------------------------- 预处理

  /**
   * 用 64 位积分图做局部均值自适应二值化（避免高分辨率亮图在 32 位 Int 下溢出）。
   */
  private fun adaptiveBinarize(
    data: ByteArray,
    width: Int,
    height: Int,
    reuseCameraBuffers: Boolean
  ): ByteArray? {
    if (width < 32 || height < 32) return null
    val size = width * height
    val out = if (reuseCameraBuffers) {
      cameraBinarizedBuffer.get()?.takeIf { it.size >= size }
        ?: ByteArray(size).also { cameraBinarizedBuffer.set(it) }
    } else {
      ByteArray(size)
    }

    val stride = width + 1
    val integralSize = stride * (height + 1)
    val integral = if (reuseCameraBuffers) {
      cameraIntegralBuffer.get()?.takeIf { it.size >= integralSize }
        ?: LongArray(integralSize).also { cameraIntegralBuffer.set(it) }
    } else {
      LongArray(integralSize)
    }
    Arrays.fill(integral, 0, integralSize, 0L)

    for (y in 0 until height) {
      var rowSum = 0L
      val srcOff = y * width
      val curOff = (y + 1) * stride
      val prevOff = y * stride
      for (x in 0 until width) {
        rowSum += (data[srcOff + x].toInt() and 0xFF).toLong()
        integral[curOff + x + 1] = integral[prevOff + x + 1] + rowSum
      }
    }

    val radius = maxOf(6, minOf(width, height) / 32)

    for (y in 0 until height) {
      val y0 = maxOf(0, y - radius)
      val y1 = minOf(height - 1, y + radius)
      val rowBottom = (y1 + 1) * stride
      val rowTop = y0 * stride
      val srcOff = y * width
      for (x in 0 until width) {
        val x0 = maxOf(0, x - radius)
        val x1 = minOf(width - 1, x + radius)
        val area = (x1 - x0 + 1).toLong() * (y1 - y0 + 1).toLong()
        val sum = integral[rowBottom + x1 + 1] - integral[rowTop + x1 + 1] -
          integral[rowBottom + x0] + integral[rowTop + x0]
        val mean = sum / area
        val value = (data[srcOff + x].toInt() and 0xFF).toLong()
        out[srcOff + x] = if (value * 100L < mean * 92L) 0.toByte() else 0xFF.toByte()
      }
    }
    return out
  }

  /**
   * 分离式低通滤波：横 [1,2,1]/4 再纵 [1,2,1]/4，重复 [passes] 遍（2 遍等效 σ≈1.4，4 遍等效 σ≈2.8）。
   */
  private fun denoise(
    data: ByteArray,
    width: Int,
    height: Int,
    passes: Int,
    reuseCameraBuffers: Boolean
  ): ByteArray? {
    if (width < 32 || height < 32) return null
    val size = width * height
    if (size > MAX_DENOISE_PIXELS) return null
    val a = if (reuseCameraBuffers) {
      cameraDenoiseA.get()?.takeIf { it.size >= size }
        ?: ByteArray(size).also { cameraDenoiseA.set(it) }
    } else {
      ByteArray(size)
    }
    val b = if (reuseCameraBuffers) {
      cameraDenoiseB.get()?.takeIf { it.size >= size }
        ?: ByteArray(size).also { cameraDenoiseB.set(it) }
    } else {
      ByteArray(size)
    }
    System.arraycopy(data, 0, a, 0, size)
    repeat(passes) {
      for (y in 0 until height) {
        val row = y * width
        b[row] = a[row]
        b[row + width - 1] = a[row + width - 1]
        for (x in 1 until width - 1) {
          val i = row + x
          b[i] = (((a[i - 1].toInt() and 0xFF) +
            2 * (a[i].toInt() and 0xFF) +
            (a[i + 1].toInt() and 0xFF)) shr 2).toByte()
        }
      }
      for (x in 0 until width) {
        a[x] = b[x]
        a[(height - 1) * width + x] = b[(height - 1) * width + x]
      }
      for (y in 1 until height - 1) {
        val row = y * width
        val up = row - width
        val down = row + width
        for (x in 0 until width) {
          a[row + x] = (((b[up + x].toInt() and 0xFF) +
            2 * (b[row + x].toInt() and 0xFF) +
            (b[down + x].toInt() and 0xFF)) shr 2).toByte()
        }
      }
    }
    return a
  }

  /**
   * 对比度拉伸：将实际亮度区间线性映射到 0-255，返回独立缓冲区避免与二值化缓冲别名冲突。
   */
  private fun stretchContrast(data: ByteArray, width: Int, height: Int): ByteArray {
    val size = width * height
    var min = 255
    var max = 0
    for (i in 0 until size) {
      val v = data[i].toInt() and 0xFF
      if (v < min) min = v
      if (v > max) max = v
    }
    if (max <= min) return data
    val range = max - min
    val out = ByteArray(size)
    for (i in 0 until size) {
      out[i] = (((data[i].toInt() and 0xFF) - min) * 255 / range).coerceIn(0, 255).toByte()
    }
    return out
  }

  private fun downscaleHalf(data: ByteArray, width: Int, height: Int): ByteArray? {
    val hw = width / 2
    val hh = height / 2
    if (hw < 32 || hh < 32) return null
    val out = ByteArray(hw * hh)
    for (y in 0 until hh) {
      val srcRow = y * 2 * width
      val dstRow = y * hw
      for (x in 0 until hw) {
        val i = srcRow + x * 2
        val sum = (data[i].toInt() and 0xFF) + (data[i + 1].toInt() and 0xFF) +
          (data[i + width].toInt() and 0xFF) + (data[i + width + 1].toInt() and 0xFF)
        out[dstRow + x] = (sum / 4).toByte()
      }
    }
    return out
  }

  // ---------------------------------------------------------------- 编码 / 读取

  fun encodeQrBitmap(content: String, sizePx: Int = 640): Bitmap? {
    val clean = content.trim()
    if (clean.isBlank()) return null
    return runCatching {
      val encodeHints = mapOf(
        EncodeHintType.CHARACTER_SET to "UTF-8",
        EncodeHintType.MARGIN to 1
      )
      val matrix = QRCodeWriter().encode(clean, BarcodeFormat.QR_CODE, sizePx, sizePx, encodeHints)
      val pixels = IntArray(sizePx * sizePx)
      for (y in 0 until sizePx) {
        val offset = y * sizePx
        for (x in 0 until sizePx) {
          pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
        }
      }
      Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
      }
    }.getOrNull()
  }

  private fun loadScaledBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxSide || bounds.outHeight / sampleSize > maxSide) {
      sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, opts)
    } ?: return@runCatching null

    val pixels = decoded.width * decoded.height
    if (pixels <= MAX_DECODE_PIXELS) return@runCatching decoded

    val scale = kotlin.math.sqrt(MAX_DECODE_PIXELS.toDouble() / pixels)
    val w = (decoded.width * scale).toInt().coerceAtLeast(1)
    val h = (decoded.height * scale).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(decoded, w, h, true)
    if (scaled !== decoded) decoded.recycle()
    scaled
  }.getOrElse { e ->
    if (e is OutOfMemoryError) throw e else null
  }
}
