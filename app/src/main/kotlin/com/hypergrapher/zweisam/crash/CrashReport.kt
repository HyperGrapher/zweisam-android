package com.hypergrapher.zweisam.crash

import android.content.Context
import android.os.Build
import com.hypergrapher.zweisam.BuildConfig
import java.io.File
import java.io.IOException

private const val MAX_FRAMES = 40
private const val MAX_CAUSES = 5

/** What a crash leaves for the next start, because there is no cable on Burak's phone. */
class CrashReport(
    private val context: Context,
) {
    // Asked for late, so installing it can't fail.
    private val file get() = File(context.filesDir, "crash.txt")

    fun read(): String? =
        try {
            file.takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
        } catch (_: IOException) {
            null
        }

    fun delete() {
        file.delete()
    }

    fun write(error: Throwable) = file.writeText("$device\n${describe(error)}")

    companion object {
        /** Which app on which phone. */
        val device get() = "Zweisam ${BuildConfig.VERSION_NAME}, ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"

        fun install(context: Context) {
            val report = CrashReport(context)
            val before = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                // Whatever goes wrong in here must not hide the crash itself.
                runCatching { report.write(error) }
                before?.uncaughtException(thread, error)
            }
        }
    }
}

/**
 * The stack trace. A message can hold private text, so only linkage errors keep theirs: those name a class or a
 * function that is missing on this Android version.
 */
internal fun describe(error: Throwable): String =
    buildString {
        var next: Throwable? = error
        repeat(MAX_CAUSES) { depth ->
            val now = next ?: return@buildString
            if (depth > 0) append("\nCaused by: ")
            append(now.javaClass.name)
            if (now is LinkageError && now.message != null) append(": ").append(now.message)
            val frames = now.stackTrace
            frames.take(MAX_FRAMES).forEach { append("\n  at ").append(line(it)) }
            if (frames.size > MAX_FRAMES) append("\n  … ").append(frames.size - MAX_FRAMES)
            next = now.cause
        }
    }

/** Not `toString()`, because newer Java versions write the class loader in front. */
private fun line(frame: StackTraceElement) =
    with(frame) { "$className.$methodName(${fileName ?: "?"}${if (lineNumber > 0) ":$lineNumber" else ""})" }
