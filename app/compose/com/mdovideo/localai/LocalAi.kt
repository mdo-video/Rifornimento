package com.mdovideo.localai

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/** Local inference only; all calls must be made from a worker thread. */
object LocalAi {
    const val MODEL_NAME = "Gemma 4 E2B"
    const val MODEL_URL = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/7fa1d78473894f7e736a21d920c3aa80f950c0db/gemma-4-E2B-it.litertlm"
    private const val EXPECTED_BYTES = 2583085056L
    private fun file(c: Context) = File(c.filesDir, "gemma-4-E2B-v1.litertlm")
    @JvmStatic fun supported(c: Context): Boolean {
        val info = ActivityManager.MemoryInfo()
        (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        return Build.SUPPORTED_64_BIT_ABIS.contains("arm64-v8a") && info.totalMem >= 7L * 1024 * 1024 * 1024
    }
    @JvmStatic fun ready(c: Context) = supported(c) && file(c).length() == EXPECTED_BYTES
    @JvmStatic @Synchronized fun remove(c: Context) { file(c).delete() }
    @JvmStatic @Synchronized fun importModel(c: Context, uri: Uri, progress: (Int) -> Unit) {
        require(supported(c)) { "Serve Android ARM64 e almeno 8 GB di RAM nominali." }
        require(c.filesDir.usableSpace > EXPECTED_BYTES + 512L * 1024 * 1024) { "Spazio insufficiente per il modello." }
        val tmp = File(c.filesDir, "gemma-download.partial")
        try {
            var count = 0L
            val stream = c.contentResolver.openInputStream(uri) ?: error("File non leggibile")
            stream.use { input -> FileOutputStream(tmp).use { output ->
                val buffer = ByteArray(256 * 1024)
                var last = -1
                while (true) {
                    if (Thread.currentThread().isInterrupted) error("Importazione annullata")
                    val n = input.read(buffer)
                    if (n < 0) break
                    count += n
                    require(count <= EXPECTED_BYTES) { "File modello non corrispondente alla versione supportata." }
                    output.write(buffer, 0, n)
                    val pct = (count * 100 / EXPECTED_BYTES).toInt()
                    if (pct != last) { last = pct; progress(pct) }
                }
                output.fd.sync()
            } }
            require(count == EXPECTED_BYTES) { "Download incompleto o versione del modello diversa." }
            require(tmp.renameTo(file(c))) { "Impossibile salvare il modello." }
        } finally { tmp.delete() }
    }
    @JvmStatic @Synchronized fun ask(c: Context, prompt: String, bitmap: Bitmap?): String {
        check(ready(c)) { "Installa prima il modello AI locale." }
        val parts = mutableListOf<Content>()
        if (bitmap != null) {
            val scale = minOf(1f, 1600f / maxOf(bitmap.width, bitmap.height))
            val image = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width*scale).toInt().coerceAtLeast(1), (bitmap.height*scale).toInt().coerceAtLeast(1), true) else bitmap
            try {
                val out = ByteArrayOutputStream()
                check(image.compress(Bitmap.CompressFormat.JPEG, 92, out))
                parts.add(Content.ImageBytes(out.toByteArray()))
            } finally { if (image !== bitmap) image.recycle() }
        }
        parts.add(Content.Text(prompt.take(16000)))
        val config = EngineConfig(modelPath = file(c).absolutePath, backend = Backend.CPU(), visionBackend = if (bitmap != null) Backend.CPU() else null, maxNumTokens = 4096)
        return Engine(config).use { engine ->
            engine.initialize()
            engine.createConversation().use { conversation ->
                conversation.sendMessage(Contents.of(*parts.toTypedArray())).toString().trim()
            }
        }
    }
}
