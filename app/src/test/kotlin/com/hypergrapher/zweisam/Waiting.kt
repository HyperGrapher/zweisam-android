package com.hypergrapher.zweisam

/** For what happens on the database's own threads. */
fun waitUntil(condition: () -> Boolean) {
    val end = System.nanoTime() + 5_000_000_000
    while (!condition()) {
        check(System.nanoTime() < end) { "Not within 5 seconds" }
        Thread.sleep(5)
    }
}
