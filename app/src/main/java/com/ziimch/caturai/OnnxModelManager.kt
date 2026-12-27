package com.ziimch.caturai

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import java.nio.FloatBuffer
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ModelException(message: String) : Exception(message)

/** Semua akses ke OrtSession lewat mutex supaya tidak ditutup saat sedang dipakai. */
class OnnxModelManager(context: Context) {
    private val app = context.applicationContext
    private val modelFile = File(app.filesDir, "model.onnx")
    private val tempFile = File(app.filesDir, "model.tmp")
    private val mutex = Mutex()
    private var session: OrtSession? = null
    private var inputName = ""
    private var outputName = ""

    suspend fun loadSaved(): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!modelFile.exists()) return@withLock false
            guarded { activate(open(modelFile)) }
            true
        }
    }

    /** Mengembalikan nama file. Model lama tetap aman bila gagal. */
    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        mutex.withLock {
            guarded {
                val name = displayName(uri)
                if (!name.lowercase(Locale.ROOT).endsWith(".onnx")) {
                    throw ModelException("Format salah: pilih file berakhiran .onnx")
                }
                try {
                    copyWithLimit(uri)
                    val opened = open(tempFile)
                    if (!tempFile.renameTo(modelFile)) {
                        opened.first.close()
                        throw ModelException("Gagal menyimpan model ke penyimpanan aplikasi")
                    }
                    activate(opened)
                    name
                } finally {
                    tempFile.delete()
                }
            }
        }
    }

    suspend fun delete() = withContext(Dispatchers.IO) {
        mutex.withLock {
            closeSession()
            modelFile.delete()
        }
    }

    suspend fun evaluate(board: FloatArray): Float = mutex.withLock {
        val active = session ?: throw ModelException("Model kustom belum dimuat")
        guarded { run(active, inputName, outputName, board) }
    }

    suspend fun diagnostics(): String = withContext(Dispatchers.Default) {
        val failures = FenEncoder.selfTest()
        val text = StringBuilder()
        text.appendLine(if (failures.isEmpty()) "Encoder FEN: LULUS" else "Encoder FEN: GAGAL\n" + failures.joinToString("\n"))
        val useModel = mutex.withLock { session != null }
        text.appendLine(if (useModel) "Sumber: model kustom" else "Sumber: evaluasi bawaan (belum ada model)")
        for ((label, fen) in FenEncoder.GOLDEN) {
            val input = FenEncoder.encode(fen)
            val start = System.nanoTime()
            val score = if (useModel) evaluate(input) else BuiltInEvaluator.evaluate(input)
            val ms = (System.nanoTime() - start) / 1_000_000.0
            text.appendLine(String.format(Locale.US, "%s\n  skor %+.6f (%.3f ms)", label, score, ms))
        }
        text.toString()
    }

    fun close() {
        CoroutineScope(Dispatchers.IO).launch { mutex.withLock { closeSession() } }
    }

    private fun closeSession() {
        session?.close()
        session = null
    }

    private fun activate(opened: Triple<OrtSession, String, String>) {
        closeSession()
        session = opened.first
        inputName = opened.second
        outputName = opened.third
    }

    private fun displayName(uri: Uri): String {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0 && cursor.moveToFirst()) return cursor.getString(column) ?: ""
        }
        return ""
    }

    private fun copyWithLimit(uri: Uri) {
        val source = app.contentResolver.openInputStream(uri) ?: throw ModelException("File tidak bisa dibuka")
        source.use { input ->
            tempFile.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_BYTES) throw ModelException("File terlalu besar (maksimum 50 MB)")
                    output.write(buffer, 0, count)
                }
            }
        }
    }

    /** Membuka sesi, memeriksa input/output, lalu mencoba satu inferensi. */
    private fun open(file: File): Triple<OrtSession, String, String> {
        val env = OrtEnvironment.getEnvironment()
        val opened = OrtSession.SessionOptions().use { env.createSession(file.absolutePath, it) }
        var valid = false
        try {
            val input = if ("board" in opened.inputNames) "board" else opened.inputNames.first()
            val output = if ("eval" in opened.outputNames) "eval" else opened.outputNames.first()
            if (opened.inputNames.size != 1) throw ModelException("Model harus punya tepat satu input")
            val inInfo = opened.inputInfo[input]?.info as? TensorInfo
                ?: throw ModelException("Input model bukan tensor")
            val shape = inInfo.shape
            if (inInfo.type != OnnxJavaType.FLOAT || shape.size != 4 || (shape[0] != 1L && shape[0] != -1L) ||
                shape[1] != 12L || shape[2] != 8L || shape[3] != 8L
            ) {
                throw ModelException("Shape input tidak cocok: ${shape.contentToString()} ${inInfo.type}, harus [1,12,8,8] float32")
            }
            val outInfo = opened.outputInfo[output]?.info as? TensorInfo
                ?: throw ModelException("Output model bukan tensor")
            val outShape = outInfo.shape
            val okShape = (outShape.size == 1 || outShape.size == 2) && outShape.all { it == 1L || it == -1L }
            if (outInfo.type != OnnxJavaType.FLOAT || !okShape) {
                throw ModelException("Shape output tidak cocok: ${outShape.contentToString()} ${outInfo.type}, harus [1,1] atau [1] float32")
            }
            run(opened, input, output, FenEncoder.encode(FenEncoder.GOLDEN[0].second))
            valid = true
            return Triple(opened, input, output)
        } finally {
            if (!valid) opened.close()
        }
    }

    private fun run(active: OrtSession, input: String, output: String, board: FloatArray): Float {
        val env = OrtEnvironment.getEnvironment()
        OnnxTensor.createTensor(env, FloatBuffer.wrap(board), longArrayOf(1, 12, 8, 8)).use { tensor ->
            active.run(mapOf(input to tensor), setOf(output)).use { result ->
                val buffer = (result.get(0) as? OnnxTensor)?.floatBuffer
                    ?: throw ModelException("Output model bukan float32")
                if (buffer.remaining() != 1) throw ModelException("Output model harus berisi satu angka")
                val score = buffer.get()
                if (!score.isFinite()) throw ModelException("Model menghasilkan angka tidak valid")
                return score
            }
        }
    }

    private inline fun <T> guarded(block: () -> T): T {
        try {
            return block()
        } catch (e: ModelException) {
            throw e
        } catch (e: OrtException) {
            val detail = e.message.orEmpty()
            val reason = if (detail.contains("opset", true) || detail.contains("IR version", true)) {
                "Versi opset/IR model tidak didukung"
            } else {
                "File model rusak atau bukan ONNX yang valid"
            }
            throw ModelException("$reason. Detail: ${detail.take(200)}")
        } catch (e: IOException) {
            throw ModelException("Gagal membaca file: ${e.message}")
        } catch (e: SecurityException) {
            throw ModelException("Tidak ada izin membaca file")
        } catch (e: OutOfMemoryError) {
            throw ModelException("Memori HP tidak cukup untuk model ini")
        } catch (e: RuntimeException) {
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            throw ModelException("Model gagal diproses: ${e.message}")
        }
    }

    private companion object {
        const val MAX_BYTES = 50L * 1024 * 1024
    }
}
