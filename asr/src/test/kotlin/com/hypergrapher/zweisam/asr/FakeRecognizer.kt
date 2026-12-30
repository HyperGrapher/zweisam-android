package com.hypergrapher.zweisam.asr

import java.util.Collections

/** Writes down every call, in order, and checks what would crash the real library. */
internal class FakeRecognizer : Recognizer {
    val calls: MutableList<String> = Collections.synchronizedList(mutableListOf())
    val threads: MutableSet<Thread> = Collections.synchronizedSet(mutableSetOf())
    private var models = 0L
    private var recording = 0L
    private var next = 1L

    private fun note(call: String) {
        calls += call
        threads += Thread.currentThread()
    }

    override fun load(
        model: String,
        voice: String,
        paragraphs: String,
        threads: Int,
    ): Long {
        note("load")
        models = next++
        return models
    }

    override fun setThreads(
        models: Long,
        threads: Int,
    ) {
        note("threads $threads")
        check(models == this.models && recording == 0L) { "crash" }
    }

    override fun useFastCores(on: Boolean): Int {
        note("fast $on")
        return if (on) 4 else 8
    }

    override fun start(
        models: Long,
        lang: String,
        names: String,
    ): Long {
        note("start $lang [$names]")
        check(models == this.models && recording == 0L) { "crash" }
        recording = next++
        return recording
    }

    override fun push(
        recording: Long,
        pcm: FloatArray,
        count: Int,
    ): String? {
        note("push $count")
        check(recording == this.recording) { "crash" }
        return if (count > 1) " word$count" else null
    }

    override fun finish(recording: Long): String? {
        note("finish")
        check(recording == this.recording) { "crash" }
        return " end."
    }

    override fun position(recording: Long) = 1.5f

    override fun end(recording: Long) {
        note("end")
        check(recording == this.recording) { "crash" }
        this.recording = 0
    }

    override fun unload(models: Long) {
        note("unload")
        check(models == this.models && recording == 0L) { "crash" }
        this.models = 0
    }
}
