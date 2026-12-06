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
import android.widget.EditText
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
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
        Option("4K (2160 × 3840), like PureStatus", 2160),
        Option("2K (1440 × 2560)", 1440),
        Option("Full HD (1080 × 1920)", 1080),
        Option("WhatsApp standard (900 × 1600)", -1600),
        Option("Keep original size", 0)
    )

    /** One photo output. seconds > 0 means "turn the photo into a still video of that length". */
    data class PhotoJob(val label: String, val sizeValue: Int, val quality: Int, val seconds: Int, val videoBitrate: Int)

    /** How a photo is delivered: as a still video (value = seconds) or as a JPEG photo (value = 0). */
    private val photoOutputs = listOf(
        Option("Photo (zoomable on status)", 0),
        Option("Still video, 6 seconds", 6),
        Option("Still video, 15 seconds", 15)
    )

    /** Versions made by the test pack. */
    private val testPack = listOf(
        PhotoJob("A", 2160, -1536, 0, 0),
        PhotoJob("B", 2160, -3072, 0, 0),
        PhotoJob("C", 2160, 92, 0, 0),
        PhotoJob("D", 1440, 95, 0, 0)
    )

    /** Positive = fixed JPEG quality. Negative = automatic quality to fit that many kilobytes. */
    private val qualities = listOf(
        Option("Auto: about 1.5 MB (like PureStatus)", -1536),
        Option("Auto: about 3 MB", -3072),
        Option("Auto: about 4.5 MB", -4608)
    ) + listOf(100, 95, 92, 90, 85, 80).map { Option("Fixed $it%", it) }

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
    private lateinit var spPhotoOutput: Spinner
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
    private val outputMimes = mutableListOf<String>()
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
        spPhotoOutput = findViewById(R.id.spPhotoOutput)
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
        setupSpinner(spImageSize, imageSizes, "imageSize2", 0)
        setupSpinner(spQuality, qualities, "quality2", 0)
        setupSpinner(spPhotoOutput, photoOutputs, "photoOutput2", 0)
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
                outputMimes.clear()
                resultBox.visibility = View.GONE
                setBusy(true)
                processPhotoJobs(testPack)
            }
        }
        findViewById<MaterialButton>(R.id.btnWhatsApp).setOnClickListener { share("com.whatsapp") }
        findViewById<MaterialButton>(R.id.btnBusiness).setOnClickListener { share("com.whatsapp.w4b") }
        findViewById<MaterialButton>(R.id.btnShare).setOnClickListener { share(null) }
        findViewById<MaterialButton>(R.id.btnSendBusiness).setOnClickListener { sendThroughBusinessNumber() }
        setupBusinessSettings()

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
        outputMimes.clear()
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
            val kind = if (selected(spPhotoOutput) > 0) "still video (MP4)" else "JPEG photo"
            txtEstimate.text = "Output: ${(imageWidth * scale).roundToInt()} × ${(imageHeight * scale).roundToInt()} $kind"
        }
    }

    // ------------------------------------------------------------------
    // Processing
    // ------------------------------------------------------------------

    private fun process() {
        outputs.clear()
        outputDetails.clear()
        outputMimes.clear()
        resultBox.visibility = View.GONE
        setBusy(true)
        if (isVideo) processVideo()
        else {
            val size = selected(spImageSize)
            val seconds = selected(spPhotoOutput)
            val bitrate = if (size in 1..1080 || size < 0) 8_000_000 else 12_000_000
            processPhotoJobs(listOf(PhotoJob("", size, selected(spQuality), seconds, bitrate)))
        }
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

    /** Runs photo jobs one after another. Photo jobs run in the background; still-video jobs use the video encoder. */
    private fun processPhotoJobs(jobs: List<PhotoJob>) {
        txtStatus.text = if (jobs.size > 1) "Making ${jobs.size} test versions…" else "Processing photo…"
        progress.isIndeterminate = true
        runPhotoJob(jobs, 0)
    }

    private fun runPhotoJob(jobs: List<PhotoJob>, index: Int) {
        if (index >= jobs.size) {
            progress.isIndeterminate = false
            finishAll()
            return
        }
        val uri = inputUri ?: return
        val job = jobs[index]
        val part = if (jobs.size > 1) index + 1 else 0
        if (jobs.size > 1) txtStatus.text = "Making version ${job.label} (${index + 1} of ${jobs.size})…"
        background.execute {
            try {
                val bmp = renderBitmap(uri, job.sizeValue, job.label)
                val w = bmp.width
                val h = bmp.height
                if (job.seconds <= 0) {
                    // Plain JPEG photo
                    val file = File(cacheDir, "photo_out.jpg")
                    val usedQuality = writeJpeg(bmp, file, job.quality)
                    bmp.recycle()
                    val detail = "$w × $h photo, ${formatSize(file.length())}, quality $usedQuality%"
                    val saved = saveToGallery(file, "image/jpeg", false, part)
                    file.delete()
                    handler.post {
                        addOutput(saved, "image/jpeg", label(job, detail))
                        runPhotoJob(jobs, index + 1)
                    }
                } else {
                    // Still video: save a near-lossless frame, then encode it as an MP4
                    val frame = File(cacheDir, "frame_in.jpg")
                    FileOutputStream(frame).use { bmp.compress(Bitmap.CompressFormat.JPEG, 100, it) }
                    bmp.recycle()
                    handler.post { encodeStillVideo(jobs, index, frame, w, h, part) }
                }
            } catch (e: Throwable) {
                handler.post {
                    progress.isIndeterminate = false
                    fail("Photo processing failed: ${e.message}")
                }
            }
        }
    }

    private fun label(job: PhotoJob, detail: String) = if (job.label.isNotEmpty()) "${job.label}: $detail" else detail

    private fun encodeStillVideo(jobs: List<PhotoJob>, index: Int, frame: File, w: Int, h: Int, part: Int) {
        val job = jobs[index]
        val out = File(cacheDir, "still_out.mp4")
        out.delete()
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.fromFile(frame))
            .setMimeType(MimeTypes.IMAGE_JPEG)
            .setImageDurationMs(job.seconds * 1000L)
            .build()
        val edited = EditedMediaItem.Builder(mediaItem)
            .setFrameRate(30)
            .setEffects(Effects(emptyList(), listOf<Effect>(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT))))
            .build()
        val encoderFactory = DefaultEncoderFactory.Builder(this)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(job.videoBitrate).build())
            .setEnableFallback(true)
            .build()
        val t = Transformer.Builder(this)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    try {
                        val saved = saveToGallery(out, "video/mp4", true, part)
                        val detail = "$w × $h still video, ${job.seconds} seconds, ${formatSize(out.length())}"
                        out.delete()
                        frame.delete()
                        addOutput(saved, "video/mp4", label(job, detail))
                        runPhotoJob(jobs, index + 1)
                    } catch (e: Exception) {
                        fail("Could not save the video: ${e.message}")
                    }
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    fail("Making the still video failed: ${exportException.message}")
                }
            })
            .build()
        transformer = t
        t.start(edited, out.absolutePath)
    }

    /**
     * Saves a JPEG. A positive quality is used as is. A negative value means "fit this many kilobytes":
     * the highest quality that stays under the target is chosen. Returns the quality used.
     */
    private fun writeJpeg(bmp: Bitmap, file: File, quality: Int): Int {
        if (quality > 0) {
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it) }
            return quality
        }
        val targetBytes = -quality * 1024L
        var low = 40
        var high = 98
        var best: ByteArray? = null
        var bestQuality = 40
        while (low <= high) {
            val mid = (low + high) / 2
            val buffer = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, mid, buffer)
            if (buffer.size() <= targetBytes) {
                best = buffer.toByteArray()
                bestQuality = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        val bytes = best ?: ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 40, it) }.toByteArray()
        FileOutputStream(file).use { it.write(bytes) }
        return bestQuality
    }

    private fun addOutput(uri: Uri, mime: String, detail: String) {
        outputMimes.add(mime)
        outputs.add(uri)
        outputDetails.add(detail)
        outputMime = when {
            outputs.size == 1 -> mime
            outputMime == mime -> mime
            else -> "*/*"
        }
    }

    /** Decodes, rotates and resizes the photo, flattens it onto white and draws the test label if any. */
    private fun renderBitmap(uri: Uri, sizeValue: Int, label: String): Bitmap {
        val scale = imageScale(imageWidth, imageHeight, sizeValue)
        val wanted = max(1, (max(imageWidth, imageHeight) * scale).roundToInt())
        var bmp = decodeImage(uri, wanted)
        val currentLong = max(bmp.width, bmp.height)
        if (currentLong > wanted) {
            val s = wanted.toFloat() / currentLong
            val scaled = Bitmap.createScaledBitmap(bmp, (bmp.width * s).roundToInt(), (bmp.height * s).roundToInt(), true)
            if (scaled != bmp) bmp.recycle()
            bmp = scaled
        }
        // Even dimensions keep the video encoder happy
        val w = bmp.width / 2 * 2
        val h = bmp.height / 2 * 2
        val flat = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flat)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(bmp, 0f, 0f, null)
        if (label.isNotEmpty()) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = min(w, h) * 0.06f
                typeface = Typeface.DEFAULT_BOLD
                setShadowLayer(textSize * 0.15f, 0f, 0f, Color.BLACK)
            }
            canvas.drawText(label, paint.textSize * 0.6f, paint.textSize * 1.4f, paint)
        }
        bmp.recycle()
        return flat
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
                        addOutput(saved, "video/mp4", "Part ${index + 1}: ${formatDuration(end - start)}, ${formatSize(file.length())}")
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
    // Business number delivery (the PureStatus method)
    // Your own free WhatsApp Cloud API number sends the file to your personal number.
    // A received file can be forwarded to status without WhatsApp shrinking it again.
    // ------------------------------------------------------------------

    private val graphVersion = "v23.0"

    private fun setupBusinessSettings() {
        val box = findViewById<LinearLayout>(R.id.businessBox)
        val edPhoneId = findViewById<EditText>(R.id.edPhoneId)
        val edToken = findViewById<EditText>(R.id.edToken)
        val edMyNumber = findViewById<EditText>(R.id.edMyNumber)
        edPhoneId.setText(prefs.getString("bizPhoneId", ""))
        edToken.setText(prefs.getString("bizToken", ""))
        edMyNumber.setText(prefs.getString("bizMyNumber", ""))
        findViewById<MaterialButton>(R.id.btnBusinessSettings).setOnClickListener {
            box.visibility = if (box.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        findViewById<MaterialButton>(R.id.btnSaveBusiness).setOnClickListener {
            val number = edMyNumber.text.toString().filter { it.isDigit() }
            prefs.edit()
                .putString("bizPhoneId", edPhoneId.text.toString().trim())
                .putString("bizToken", edToken.text.toString().trim())
                .putString("bizMyNumber", number)
                .apply()
            edMyNumber.setText(number)
            box.visibility = View.GONE
            Toast.makeText(this, "Business number settings saved", Toast.LENGTH_SHORT).show()
        }
    }

    private fun sendThroughBusinessNumber() {
        if (outputs.isEmpty() || busy) return
        val phoneId = prefs.getString("bizPhoneId", "") ?: ""
        val token = prefs.getString("bizToken", "") ?: ""
        val myNumber = prefs.getString("bizMyNumber", "") ?: ""
        if (phoneId.isEmpty() || token.isEmpty() || myNumber.isEmpty()) {
            Toast.makeText(this, "Fill in the business number settings first (bottom of the screen)", Toast.LENGTH_LONG).show()
            findViewById<LinearLayout>(R.id.businessBox).visibility = View.VISIBLE
            return
        }
        val items = outputs.indices.map { Pair(outputs[it], outputMimes.getOrElse(it) { outputMime }) }
        val details = outputDetails.toList()
        setBusy(true)
        progress.isIndeterminate = true
        txtStatus.text = "Sending ${items.size} file(s) to your WhatsApp…"
        background.execute {
            var sent = 0
            var error: String? = null
            for ((uri, mime) in items) {
                try {
                    val size = fileSize(uri)
                    val limit = if (mime.startsWith("video")) 16L * 1024 * 1024 else 5L * 1024 * 1024
                    if (size > limit) {
                        throw IllegalStateException(
                            "A file is ${formatSize(size)}, above WhatsApp's limit of ${formatSize(limit)} for this type. Choose a smaller size or lower bitrate."
                        )
                    }
                    val mediaId = uploadMedia(phoneId, token, uri, mime)
                    sendMediaMessage(phoneId, token, myNumber, mediaId, if (mime.startsWith("video")) "video" else "image")
                    sent++
                    handler.post { txtStatus.text = "Sent $sent of ${items.size}…" }
                } catch (e: Exception) {
                    error = e.message ?: e.javaClass.simpleName
                    break
                }
            }
            handler.post {
                progress.isIndeterminate = false
                setBusy(false)
                txtResult.text = details.joinToString("\n")
                resultBox.visibility = View.VISIBLE
                txtStatus.text = if (error == null) {
                    "Sent $sent file(s). Open the chat with your business number in WhatsApp and forward them to your status. " +
                            "If nothing arrives within a minute, send that number a quick \"hi\" (Meta only allows replies within 24 hours of your last message) and try again."
                } else {
                    "Sent $sent of ${items.size}. Problem: $error"
                }
            }
        }
    }

    private fun uploadMedia(phoneId: String, token: String, uri: Uri, mime: String): String {
        val boundary = "NolStatus" + System.currentTimeMillis()
        val connection = URL("https://graph.facebook.com/$graphVersion/$phoneId/media").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = 30_000
        connection.readTimeout = 120_000
        connection.setChunkedStreamingMode(64 * 1024)
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        val extension = if (mime.startsWith("video")) "mp4" else "jpg"
        connection.outputStream.use { out ->
            fun field(name: String, value: String) {
                out.write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n".toByteArray())
            }
            field("messaging_product", "whatsapp")
            field("type", mime)
            out.write(
                ("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"nolstatus.$extension\"\r\n" +
                        "Content-Type: $mime\r\n\r\n").toByteArray()
            )
            contentResolver.openInputStream(uri)?.use { it.copyTo(out) }
                ?: throw IllegalStateException("Could not read the file to send")
            out.write("\r\n--$boundary--\r\n".toByteArray())
        }
        val body = readResponse(connection)
        return JSONObject(body).getString("id")
    }

    private fun sendMediaMessage(phoneId: String, token: String, to: String, mediaId: String, type: String) {
        val payload = JSONObject()
            .put("messaging_product", "whatsapp")
            .put("recipient_type", "individual")
            .put("to", to)
            .put("type", type)
            .put(type, JSONObject().put("id", mediaId))
        val connection = URL("https://graph.facebook.com/$graphVersion/$phoneId/messages").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = 30_000
        connection.readTimeout = 60_000
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.outputStream.use { it.write(payload.toString().toByteArray()) }
        readResponse(connection)
    }

    /** Returns the response body, or throws with Meta's error message in plain words. */
    private fun readResponse(connection: HttpURLConnection): String {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
        connection.disconnect()
        if (code !in 200..299) {
            val err = try {
                JSONObject(body).optJSONObject("error")
            } catch (e: Exception) {
                null
            }
            val message = err?.optString("message") ?: body.take(200)
            val hint = when (err?.optInt("code") ?: 0) {
                190 -> " (Your access token has expired or is wrong. Create a new one and paste it in the settings.)"
                131030 -> " (Your number is not on the test number's allowed list. Add it in the Meta developer dashboard.)"
                100 -> " (Check the Phone number ID in the settings.)"
                else -> ""
            }
            throw IllegalStateException("$message$hint")
        }
        return body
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
