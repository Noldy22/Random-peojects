package com.noldy.nolstatus

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.View
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    /** A dropdown choice: what the user sees, and the number behind it. */
    data class Option(val label: String, val value: Int) {
        override fun toString() = label
    }

    data class VideoInfo(val width: Int, val height: Int, val durationMs: Long, val bitrate: Int)

    // ---- Settings choices (easy to change while we test) ----
    private val resolutions = listOf(
        Option("720p (720 × 1280)", 720),
        Option("1080p (1080 × 1920)", 1080),
        Option("Keep original size", 0)
    )
    private val bitrates = listOf(1_500_000, 2_000_000, 2_500_000, 3_000_000, 4_000_000, 5_000_000, 6_000_000, 8_000_000)
        .map { Option(String.format(Locale.US, "%.1f Mbps", it / 1_000_000.0), it) }
    private val partLengths = listOf(
        Option("60 seconds", 60),
        Option("90 seconds", 90),
        Option("30 seconds", 30),
        Option("Do not split", 0)
    )
    // Positive value = target for the SHORT side, negative = target for the LONG side, 0 = original.
    private val imageSizes = listOf(
        Option("Full HD (1080 × 1920)", 1080),
        Option("2K (1440 × 2560)", 1440),
        Option("4K (2160 × 3840)", 2160),
        Option("WhatsApp standard (900 × 1600)", -1600),
        Option("Keep original size", 0)
    )

    /** Versions made by the test pack: label, size value, JPEG quality. */
    private val testPack = listOf(
        Triple("A", 1080, 95),
        Triple("B", 1440, 92),
        Triple("C", 2160, 90),
        Triple("D", -1600, 95)
    )
    private val qualities = listOf(100, 95, 92, 90, 85, 80).map { Option("$it%", it) }

    // ---- Views ----
    private lateinit var btnPick: MaterialButton
    private lateinit var preview: ImageView
    private lateinit var txtInfo: TextView
    private lateinit var videoSettings: LinearLayout
    private lateinit var imageSettings: LinearLayout
    private lateinit var spResolution: Spinner
    private lateinit var spBitrate: Spinner
    private lateinit var spParts: Spinner
    private lateinit var cbFps: CheckBox
    private lateinit var spImageSize: Spinner
    private lateinit var spQuality: Spinner
    private lateinit var txtEstimate: TextView
    private lateinit var btnProcess: MaterialButton
    private lateinit var btnTestPack: MaterialButton
    private lateinit var progress: LinearProgressIndicator
    private lateinit var txtStatus: TextView
    private lateinit var resultBox: LinearLayout
    private lateinit var txtResult: TextView

    // ---- State ----
    private var inputUri: Uri? = null
    private var isVideo = false
    private var videoInfo: VideoInfo? = null
    private var imageWidth = 0
    private var imageHeight = 0
    private val outputs = mutableListOf<Uri>()
    private val outputDetails = mutableListOf<String>()
    private var outputMime = ""
    private var transformer: Transformer? = null
    private var busy = false
    private val handler = Handler(Looper.getMainLooper())
    private val background = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }

    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) loadInput(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        btnPick = findViewById(R.id.btnPick)
        preview = findViewById(R.id.preview)
        txtInfo = findViewById(R.id.txtInfo)
        videoSettings = findViewById(R.id.videoSettings)
        imageSettings = findViewById(R.id.imageSettings)
        spResolution = findViewById(R.id.spResolution)
        spBitrate = findViewById(R.id.spBitrate)
        spParts = findViewById(R.id.spParts)
        cbFps = findViewById(R.id.cbFps)
        spImageSize = findViewById(R.id.spImageSize)
        spQuality = findViewById(R.id.spQuality)
        txtEstimate = findViewById(R.id.txtEstimate)
        btnProcess = findViewById(R.id.btnProcess)
        btnTestPack = findViewById(R.id.btnTestPack)
        progress = findViewById(R.id.progress)
        txtStatus = findViewById(R.id.txtStatus)
        resultBox = findViewById(R.id.resultBox)
        txtResult = findViewById(R.id.txtResult)

        setupSpinner(spResolution, resolutions, "resolution", 0)
        setupSpinner(spBitrate, bitrates, "bitrate", 1)
        setupSpinner(spParts, partLengths, "parts", 0)
        setupSpinner(spImageSize, imageSizes, "imageSize", 0)
        setupSpinner(spQuality, qualities, "quality", 2)
        cbFps.isChecked = prefs.getBoolean("limitFps", true)
        cbFps.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("limitFps", checked).apply() }

        btnPick.setOnClickListener {
            if (!busy) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        }
        btnProcess.setOnClickListener { if (!busy) process() }
        btnTestPack.setOnClickListener {
            if (!busy) {
                outputs.clear()
                outputDetails.clear()
                resultBox.visibility = View.GONE
                setBusy(true)
                processImages(testPack)
            }
        }
        findViewById<MaterialButton>(R.id.btnWhatsApp).setOnClickListener { share("com.whatsapp") }
        findViewById<MaterialButton>(R.id.btnBusiness).setOnClickListener { share("com.whatsapp.w4b") }
        findViewById<MaterialButton>(R.id.btnShare).setOnClickListener { share(null) }

        handleIncoming(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncoming(intent)
    }

    override fun onDestroy() {
        transformer?.cancel()
        background.shutdown()
        super.onDestroy()
    }

    /** Media shared into the app from the gallery or another app. */
    private fun handleIncoming(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && !busy) {
            val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            if (uri != null) loadInput(uri)
        }
    }

    private fun setupSpinner(spinner: Spinner, options: List<Option>, key: String, defaultIndex: Int) {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, options)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        spinner.setSelection(prefs.getInt(key, defaultIndex).coerceIn(0, options.size - 1))
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                prefs.edit().putInt(key, position).apply()
                updateEstimate()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun selected(spinner: Spinner): Int = (spinner.selectedItem as Option).value

    // ------------------------------------------------------------------
    // Loading the chosen file
    // ------------------------------------------------------------------

    private fun loadInput(uri: Uri) {
        inputUri = uri
        outputs.clear()
        outputDetails.clear()
        resultBox.visibility = View.GONE
        txtStatus.text = ""
        val mime = contentResolver.getType(uri) ?: ""
        isVideo = mime.startsWith("video")
        val sizeBytes = fileSize(uri)

        try {
            if (isVideo) {
                val r = MediaMetadataRetriever()
                r.setDataSource(this, uri)
                val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rotation = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val bitrate = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
                val frame = r.getFrameAtTime(0)
                r.release()
                val rotated = rotation == 90 || rotation == 270
                val info = VideoInfo(if (rotated) h else w, if (rotated) w else h, duration, bitrate)
                videoInfo = info
                preview.setImageBitmap(frame)
                txtInfo.text = "Original video: ${info.width} × ${info.height}, " +
                        "${formatDuration(info.durationMs)}, ${formatSize(sizeBytes)}" +
                        (if (info.bitrate > 0) ", ${String.format(Locale.US, "%.1f", info.bitrate / 1_000_000.0)} Mbps" else "")
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                val rotation = exifRotation(uri)
                val swap = rotation == 90 || rotation == 270
                imageWidth = if (swap) bounds.outHeight else bounds.outWidth
                imageHeight = if (swap) bounds.outWidth else bounds.outHeight
                preview.setImageBitmap(decodeImage(uri, 1080))
                txtInfo.text = "Original photo: $imageWidth × $imageHeight, ${formatSize(sizeBytes)}"
            }
        } catch (e: Exception) {
            txtInfo.text = "Could not read this file: ${e.message}"
            btnProcess.isEnabled = false
            return
        }

        preview.visibility = View.VISIBLE
        videoSettings.visibility = if (isVideo) View.VISIBLE else View.GONE
        imageSettings.visibility = if (isVideo) View.GONE else View.VISIBLE
        btnTestPack.visibility = if (isVideo) View.GONE else View.VISIBLE
        btnProcess.isEnabled = true
        btnTestPack.isEnabled = true
        updateEstimate()
    }

    private fun updateEstimate() {
        if (inputUri == null) return
        if (isVideo) {
            val info = videoInfo ?: return
            val parts = splitParts(info.durationMs, selected(spParts))
            val longestSec = parts.maxOf { it.second - it.first } / 1000.0
            val bytes = ((selected(spBitrate) + 128_000) * longestSec / 8).toLong()
            val (w, h) = targetSize(info.width, info.height, selected(spResolution))
            txtEstimate.text = "Output: $w × $h, ${parts.size} part(s), about ${formatSize(bytes)} per part"
        } else {
            val scale = imageScale(imageWidth, imageHeight, selected(spImageSize))
            txtEstimate.text = "Output: ${(imageWidth * scale).roundToInt()} × ${(imageHeight * scale).roundToInt()} JPEG"
        }
    }

    // ------------------------------------------------------------------
    // Processing
    // ------------------------------------------------------------------

    private fun process() {
        outputs.clear()
        outputDetails.clear()
        resultBox.visibility = View.GONE
        setBusy(true)
        if (isVideo) processVideo()
        else processImages(listOf(Triple("", selected(spImageSize), selected(spQuality))))
    }

    private fun setBusy(value: Boolean) {
        busy = value
        btnProcess.isEnabled = !value
        btnTestPack.isEnabled = !value
        btnPick.isEnabled = !value
        progress.visibility = if (value) View.VISIBLE else View.GONE
        progress.progress = 0
        if (value) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /**
     * Makes one photo per entry: (label, size value, JPEG quality).
     * A non-empty label is drawn small in the top-left corner so test versions can be told apart.
     */
    private fun processImages(jobs: List<Triple<String, Int, Int>>) {
        val uri = inputUri ?: return
        outputMime = "image/jpeg"
        progress.isIndeterminate = true
        txtStatus.text = if (jobs.size > 1) "Making ${jobs.size} test versions…" else "Processing photo…"
        background.execute {
            try {
                jobs.forEachIndexed { i, (label, sizeValue, quality) ->
                    val (saved, detail) = renderImage(uri, sizeValue, quality, label, if (jobs.size > 1) i + 1 else 0)
                    handler.post {
                        outputs.add(saved)
                        outputDetails.add(if (label.isNotEmpty()) "$label: $detail, quality $quality%" else detail)
                    }
                }
                handler.post {
                    progress.isIndeterminate = false
                    finishAll()
                }
            } catch (e: Throwable) {
                handler.post {
                    progress.isIndeterminate = false
                    fail("Photo processing failed: ${e.message}")
                }
            }
        }
    }

    private fun renderImage(uri: Uri, sizeValue: Int, quality: Int, label: String, part: Int): Pair<Uri, String> {
        val scale = imageScale(imageWidth, imageHeight, sizeValue)
        val wanted = max(1, (max(imageWidth, imageHeight) * scale).roundToInt())
        var bmp = decodeImage(uri, wanted)
        // Exact final size with smooth scaling
        val currentLong = max(bmp.width, bmp.height)
        if (currentLong > wanted) {
            val s = wanted.toFloat() / currentLong
            val scaled = Bitmap.createScaledBitmap(bmp, (bmp.width * s).roundToInt(), (bmp.height * s).roundToInt(), true)
            if (scaled != bmp) bmp.recycle()
            bmp = scaled
        }
        // Flatten onto white (fixes transparent PNGs) and draw the test label if any
        if (bmp.hasAlpha() || label.isNotEmpty() || !bmp.isMutable) {
            val flat = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(flat)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(bmp, 0f, 0f, null)
            if (label.isNotEmpty()) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = min(flat.width, flat.height) * 0.06f
                    typeface = Typeface.DEFAULT_BOLD
                    setShadowLayer(textSize * 0.15f, 0f, 0f, Color.BLACK)
                }
                canvas.drawText(label, paint.textSize * 0.6f, paint.textSize * 1.4f, paint)
            }
            bmp.recycle()
            bmp = flat
        }
        val file = File(cacheDir, "photo_out.jpg")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        val detail = "${bmp.width} × ${bmp.height}, ${formatSize(file.length())}"
        bmp.recycle()
        val saved = saveToGallery(file, "image/jpeg", false, part)
        file.delete()
        return Pair(saved, detail)
    }

    private fun processVideo() {
        val info = videoInfo ?: return
        val (w, h) = targetSize(info.width, info.height, selected(spResolution))
        val parts = splitParts(info.durationMs, selected(spParts))
        outputMime = "video/mp4"
        progress.isIndeterminate = false
        runPart(0, parts, w, h, selected(spBitrate), cbFps.isChecked)
    }

    private fun runPart(index: Int, parts: List<Pair<Long, Long>>, w: Int, h: Int, bitrate: Int, limitFps: Boolean) {
        if (index >= parts.size) {
            finishAll()
            return
        }
        val uri = inputUri ?: return
        val (start, end) = parts[index]
        val file = File(cacheDir, "part_$index.mp4")
        file.delete()

        val clipping = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(start)
            .setEndPositionMs(end)
            .build()
        val mediaItem = MediaItem.Builder().setUri(uri).setClippingConfiguration(clipping).build()

        val videoEffects = mutableListOf<Effect>()
        if (limitFps) videoEffects.add(FrameDropEffect.createDefaultFrameDropEffect(30f))
        videoEffects.add(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT))

        val edited = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val encoderFactory = DefaultEncoderFactory.Builder(this)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build())
            .setEnableFallback(true)
            .build()

        val t = Transformer.Builder(this)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    try {
                        val saved = saveToGallery(file, "video/mp4", true, index + 1)
                        outputs.add(saved)
                        outputDetails.add(
                            "Part ${index + 1}: ${formatDuration(end - start)}, ${formatSize(file.length())}"
                        )
                        file.delete()
                        runPart(index + 1, parts, w, h, bitrate, limitFps)
                    } catch (e: Exception) {
                        fail("Could not save part ${index + 1}: ${e.message}")
                    }
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    fail("Video processing failed: ${exportException.message}")
                }
            })
            .build()
        transformer = t
        txtStatus.text = "Processing part ${index + 1} of ${parts.size}…"
        t.start(edited, file.absolutePath)
        pollProgress(t, index, parts.size)
    }

    private fun pollProgress(t: Transformer, index: Int, total: Int) {
        val holder = ProgressHolder()
        handler.postDelayed(object : Runnable {
            override fun run() {
                if (transformer !== t || !busy) return
                val state = t.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    progress.progress = ((index * 100 + holder.progress) / total)
                }
                handler.postDelayed(this, 300)
            }
        }, 300)
    }

    private fun finishAll() {
        transformer = null
        setBusy(false)
        txtStatus.text = "Done. Saved to your gallery in the NolStatus folder."
        txtResult.text = outputDetails.joinToString("\n")
        resultBox.visibility = View.VISIBLE
    }

    private fun fail(message: String) {
        transformer = null
        setBusy(false)
        txtStatus.text = message
        if (outputs.isNotEmpty()) {
            txtResult.text = outputDetails.joinToString("\n")
            resultBox.visibility = View.VISIBLE
        }
    }

    // ------------------------------------------------------------------
    // Saving and sharing
    // ------------------------------------------------------------------

    private fun saveToGallery(file: File, mime: String, video: Boolean, part: Int): Uri {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val ext = if (video) "mp4" else "jpg"
        val name = if (part > 0) "NolStatus_${stamp}_part$part.$ext" else "NolStatus_$stamp.$ext"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                (if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/NolStatus"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = if (video) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = contentResolver.insert(collection, values) ?: throw IllegalStateException("Gallery refused the file")
        contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        contentResolver.update(uri, values, null, null)
        return uri
    }

    private fun share(packageName: String?) {
        if (outputs.isEmpty()) return
        val intent = if (outputs.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, outputs[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(outputs))
        }
        intent.type = outputMime
        val clip = ClipData.newRawUri("", outputs[0])
        outputs.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        intent.clipData = clip
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        if (packageName != null) {
            intent.setPackage(packageName)
            try {
                startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, "That WhatsApp is not installed", Toast.LENGTH_SHORT).show()
            }
        } else {
            startActivity(Intent.createChooser(intent, "Share"))
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /** Scale factor for a photo: positive value = short side target, negative = long side target, 0 = keep. Never upscales. */
    private fun imageScale(w: Int, h: Int, value: Int): Double {
        if (value == 0 || w <= 0 || h <= 0) return 1.0
        val side = if (value > 0) min(w, h) else max(w, h)
        val target = kotlin.math.abs(value)
        return if (side <= target) 1.0 else target.toDouble() / side
    }

    /** Keeps the shape, makes the short side match the target, never upscales. Even numbers for the encoder. */
    private fun targetSize(w: Int, h: Int, shortTarget: Int): Pair<Int, Int> {
        if (w <= 0 || h <= 0) return Pair(720, 1280)
        val shortSide = min(w, h)
        val scale = if (shortTarget == 0 || shortSide <= shortTarget) 1.0 else shortTarget.toDouble() / shortSide
        fun even(v: Double) = max(2, (v / 2).roundToInt() * 2)
        return Pair(even(w * scale), even(h * scale))
    }

    private fun splitParts(durationMs: Long, partSeconds: Int): List<Pair<Long, Long>> {
        if (partSeconds <= 0 || durationMs <= partSeconds * 1000L) return listOf(Pair(0L, max(durationMs, 1L)))
        val partMs = partSeconds * 1000L
        val result = mutableListOf<Pair<Long, Long>>()
        var start = 0L
        while (start < durationMs) {
            var end = min(start + partMs, durationMs)
            // Avoid a tiny last part: fold anything under 3 seconds into the previous part
            if (durationMs - end in 1 until 3000) end = durationMs
            result.add(Pair(start, end))
            start = end
        }
        return result
    }

    /** Decodes a photo with the right rotation, roughly at the wanted longest side (never much smaller). */
    private fun decodeImage(uri: Uri, wantedLongSide: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longSide = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longSide / (sample * 2) >= wantedLongSide) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: throw IllegalStateException("Could not decode the photo")
        val rotation = exifRotation(uri)
        if (rotation == 0) return bmp
        val m = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        if (rotated != bmp) bmp.recycle()
        return rotated
    }

    private fun exifRotation(uri: Uri): Int = try {
        contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
    } catch (e: Exception) {
        0
    }

    private fun fileSize(uri: Uri): Long = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
        } ?: 0L
    } catch (e: Exception) {
        0L
    }

    private fun formatSize(bytes: Long): String = when {
        bytes <= 0 -> "unknown size"
        bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%d KB", bytes / 1024)
    }

    private fun formatDuration(ms: Long): String {
        val total = (ms / 1000.0).roundToInt()
        return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
    }
}
