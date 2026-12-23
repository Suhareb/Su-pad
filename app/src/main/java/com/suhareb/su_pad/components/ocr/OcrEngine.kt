package com.suhareb.su_pad.components.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.googlecode.tesseract.android.TessBaseAPI
import com.suhareb.su_pad.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import kotlin.coroutines.resume

enum class OcrLanguage(@StringRes val labelRes: Int, val tessCode: String?) {
    LATIN(R.string.ocr_lang_latin, null),
    CHINESE_SIMPLIFIED(R.string.ocr_lang_chinese_simplified, "chi_sim"),
    CHINESE_TRADITIONAL(R.string.ocr_lang_chinese_traditional, "chi_tra"),
    ARABIC(R.string.ocr_lang_arabic, "ara"),
}

sealed class OcrResult {
    data class Success(val text: String) : OcrResult()
    object Empty : OcrResult()
    object DownloadFailed : OcrResult()
    object Failed : OcrResult()
}

/**
 * Text extraction from images. Latin text uses the bundled ML Kit model.
 * Chinese and Arabic use Tesseract with language data downloaded once on first use,
 * which keeps the APK small.
 */
object OcrEngine {
    private const val PREFS = "ocr_prefs"
    private const val KEY_LANG = "last_language"
    private const val DATA_URL = "https://github.com/tesseract-ocr/tessdata_fast/raw/main/%s.traineddata"
    private const val MAX_SIDE = 2800

    private val client by lazy { OkHttpClient() }

    fun lastLanguage(context: Context): OcrLanguage {
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANG, null)
        return OcrLanguage.entries.firstOrNull { it.name == name } ?: OcrLanguage.LATIN
    }

    private fun rememberLanguage(context: Context, language: OcrLanguage) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_LANG, language.name) }
    }

    private fun tessDir(context: Context) = File(context.filesDir, "tessdata")

    fun isDataAvailable(context: Context, language: OcrLanguage): Boolean {
        val code = language.tessCode ?: return true
        return File(tessDir(context), "$code.traineddata").let { it.exists() && it.length() > 0 }
    }

    suspend fun recognize(context: Context, uri: Uri, language: OcrLanguage): OcrResult {
        val appContext = context.applicationContext
        rememberLanguage(appContext, language)
        return try {
            if (language.tessCode == null) recognizeLatin(appContext, uri) else recognizeTesseract(appContext, uri, language.tessCode)
        } catch (e: Exception) {
            OcrResult.Failed
        }
    }

    private suspend fun recognizeLatin(context: Context, uri: Uri): OcrResult {
        val image = withContext(Dispatchers.IO) { runCatching { InputImage.fromFilePath(context, uri) }.getOrNull() }
            ?: return OcrResult.Failed
        val text = suspendCancellableCoroutine<String?> { cont ->
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                .process(image)
                .addOnSuccessListener { cont.resume(it.text) }
                .addOnFailureListener { cont.resume(null) }
        } ?: return OcrResult.Failed
        return if (text.isBlank()) OcrResult.Empty else OcrResult.Success(text)
    }

    private suspend fun recognizeTesseract(context: Context, uri: Uri, code: String): OcrResult =
        withContext(Dispatchers.IO) {
            if (!ensureData(context, code)) return@withContext OcrResult.DownloadFailed
            val bitmap = loadBitmap(context, uri) ?: return@withContext OcrResult.Failed
            val api = TessBaseAPI()
            try {
                if (!api.init(context.filesDir.absolutePath, code)) return@withContext OcrResult.Failed
                api.setImage(bitmap)
                val text = api.utF8Text.orEmpty().trim()
                if (text.isBlank()) OcrResult.Empty else OcrResult.Success(text)
            } finally {
                api.recycle()
                bitmap.recycle()
            }
        }

    private fun ensureData(context: Context, code: String): Boolean {
        val dir = tessDir(context).apply { mkdirs() }
        val target = File(dir, "$code.traineddata")
        if (target.exists() && target.length() > 0) return true
        val tmp = File(dir, "$code.traineddata.part")
        return try {
            val request = Request.Builder().url(DATA_URL.format(code)).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return false
                val body = response.body ?: return false
                tmp.outputStream().use { out -> body.byteStream().copyTo(out) }
            }
            tmp.length() > 0 && tmp.renameTo(target)
        } catch (e: Exception) {
            tmp.delete()
            false
        }
    }

    private fun loadBitmap(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }
}
