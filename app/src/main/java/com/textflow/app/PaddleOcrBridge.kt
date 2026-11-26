package com.textflow.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.util.Log
import com.paddle.ocr.EngineConfig
import com.paddle.ocr.PaddleOCR
import com.paddle.ocr.PaddleOCRConfig
import com.paddle.ocr.util.OpenCVUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.security.MessageDigest
import java.util.function.Consumer

data class PaddleTextLine(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float
)

object PaddleOcrBridge {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loading = AtomicBoolean(false)
    @Volatile private var engine: PaddleOCR? = null

    @JvmStatic fun isReady(): Boolean = engine != null

    private fun downloadIfNeeded(url: String, target: File, expectedSha256: String?) {
        if (target.isFile && target.length() > 1000L &&
            (expectedSha256 == null || sha256(target) == expectedSha256)) return
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".part")
        try {
            URL(url).openConnection().apply {
                connectTimeout = 20000
                readTimeout = 60000
                setRequestProperty("User-Agent", "TextFlow-Android")
            }.getInputStream().use { input ->
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            }
            if (!temp.isFile || temp.length() < 1000L) {
                throw IllegalStateException("تنزيل ملف النموذج غير مكتمل: ${target.name}")
            }
            if (expectedSha256 != null && sha256(temp) != expectedSha256) {
                throw IllegalStateException("فشل التحقق من سلامة ملف النموذج: ${target.name}")
            }
            if (target.exists() && !target.delete()) {
                throw IllegalStateException("تعذر استبدال ملف النموذج: ${target.name}")
            }
            if (!temp.renameTo(target)) {
                throw IllegalStateException("تعذر حفظ ملف النموذج: ${target.name}")
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @JvmStatic
    fun initialize(context: Context, onReady: Runnable, onError: Consumer<String>) {
        if (engine != null) { onReady.run(); return }
        if (!loading.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        scope.launch {
            try {
                val modelDir = File(appContext.filesDir, "textflow-ocr-models")
                val detModel = File(modelDir, "det/inference.onnx")
                val recModel = File(modelDir, "rec/inference.onnx")
                val recConfig = File(modelDir, "rec/inference.yml")
                downloadIfNeeded(
                    "https://huggingface.co/vladadu/pp-ocrv5-arabic-mobile-onnx/resolve/main/PP-OCRv5_mobile_det.onnx",
                    detModel,
                    "c8d9b07063420ce5365c74e42532de48238feeeedcdb7a330b195708bc38a93f"
                )
                downloadIfNeeded(
                    "https://huggingface.co/PaddlePaddle/arabic_PP-OCRv5_mobile_rec_onnx/resolve/main/inference.onnx",
                    recModel,
                    "799113ebf267fbe742deb99eb36e8d42c9ddc5291ceacf92add41b4d52a59110"
                )
                downloadIfNeeded(
                    "https://huggingface.co/PaddlePaddle/arabic_PP-OCRv5_mobile_rec/resolve/main/inference.yml",
                    recConfig,
                    null
                )
                if (!OpenCVUtils.init(appContext)) throw IllegalStateException("تعذر تحميل مكتبة OpenCV")
                val loaded = PaddleOCR.create(
                    context = appContext,
                    config = PaddleOCRConfig(
                        detThresh = 0.25f, detBoxThresh = 0.50f,
                        recScoreThresh = 0.0f, recBatchSize = 1
                    ),
                    engineConfig = EngineConfig(numThreads = 2),
                    detModelAssetPath = detModel.absolutePath,
                    recModelAssetPath = recModel.absolutePath,
                    recConfigAssetPath = recConfig.absolutePath
                )
                engine = loaded
                withContext(Dispatchers.Main) { onReady.run() }
            } catch (t: Throwable) {
                Log.e("TextFlowPaddle", "PaddleOCR initialization failed", t)
                withContext(Dispatchers.Main) { onError.accept(t.message ?: t.javaClass.simpleName) }
            } finally { loading.set(false) }
        }
    }

    @JvmStatic
    fun recognize(bitmap: Bitmap, onSuccess: Consumer<List<PaddleTextLine>>, onError: Consumer<String>) {
        scope.launch {
            try {
                val active = engine ?: throw IllegalStateException("محرك OCR لم يكتمل تحميله بعد")
                val result = active.recognize(bitmap)
                val lines = result.results.mapNotNull { item ->
                    val points: List<PointF> = item.box.points
                    if (points.isEmpty() || item.text.isBlank()) null else PaddleTextLine(
                        item.text,
                        points.minOf { it.x }, points.minOf { it.y },
                        points.maxOf { it.x }, points.maxOf { it.y },
                        item.confidence
                    )
                }
                withContext(Dispatchers.Main) { onSuccess.accept(lines) }
            } catch (t: Throwable) {
                Log.e("TextFlowPaddle", "PaddleOCR recognition failed", t)
                withContext(Dispatchers.Main) { onError.accept(t.message ?: t.javaClass.simpleName) }
            }
        }
    }

    @JvmStatic
    fun release() {
        val old = engine
        engine = null
        if (old != null) scope.launch { try { old.release() } catch (_: Throwable) {} }
    }
}
