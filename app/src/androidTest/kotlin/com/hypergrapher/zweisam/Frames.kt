package com.hypergrapher.zweisam

import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.FrameMetrics
import androidx.test.core.app.ActivityScenario
import java.util.Collections

/**
 * How long the app itself needed for each frame. The emulator draws without a graphics chip, so drawing isn't counted,
 * and this is a debug build: only for seeing where it stands.
 */
class Frames(
    activity: ActivityScenario<MainActivity>,
) {
    private val millis = Collections.synchronizedList(mutableListOf<Long>())

    init {
        val thread = HandlerThread("frames").apply { start() }
        activity.onActivity {
            it.window.addOnFrameMetricsAvailableListener({ _, frame, _ ->
                val own =
                    frame.getMetric(FrameMetrics.INPUT_HANDLING_DURATION) +
                        frame.getMetric(FrameMetrics.ANIMATION_DURATION) +
                        frame.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION) +
                        frame.getMetric(FrameMetrics.DRAW_DURATION)
                millis += own / 1_000_000
            }, Handler(thread.looper))
        }
    }

    fun report(what: String) {
        val sorted = synchronized(millis) { millis.sorted() }
        if (sorted.isEmpty()) return

        fun at(percent: Int) = sorted[(sorted.size - 1) * percent / 100]
        Log.i(
            "zweisam-frames",
            "$what: ${sorted.size} frames, half under ${at(50)} ms, 90 % under ${at(90)} ms, " +
                "99 % under ${at(99)} ms, longest ${sorted.last()} ms",
        )
    }
}
