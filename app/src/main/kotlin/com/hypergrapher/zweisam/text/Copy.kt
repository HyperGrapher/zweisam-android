package com.hypergrapher.zweisam.text

import com.hypergrapher.zweisam.asr.Lang
import java.util.Locale

/**
 * All text on screen, in both languages. Names and wording are those of the web app's `src/lib/copy.ts`, and what only
 * this app says is in `docs/plan/design.md`. The compiler checks that no language misses one.
 */
data class Copy(
    val tryAgain: String,
    val cancel: String,
    val done: String,
    val copied: String,
    val listening: String,
    val writingDown: String,
    val nothingHeard: String,
    val speakCloser: String,
    val micBlocked: String,
    val micAllow: String,
    val micBroken: String,
    val openSettings: String,
    val writingFailed: String,
    val modelLoading: String,
    val modelFailed: String,
    val testing: String,
    val crashed: String,
    val crashedText: String,
    val copyDetails: String,
    val close: String,
    // The speed page, only until A4.
    val speedTitle: String,
    val speedBefore: (mega: Int) -> String,
    val speedStart: String,
    val speedIntro: String,
    val speedFailed: String,
    val addressMissing: String,
    val cores: String,
    val allCores: String,
    val fastCores: String,
    /** With one digit after the comma. */
    val shortSeconds: (seconds: Double) -> String,
    val ownVoice: (clock: String) -> String,
    val speakTen: String,
    val copyResults: String,
    val resultsHead: String,
    val writtenAfter: (clock: String, seconds: String) -> String,
)

private val turkish =
    Copy(
        tryAgain = "Tekrar dene",
        cancel = "Vazgeç",
        done = "Bitir",
        copied = "Kopyalandı",
        listening = "Dinliyorum",
        writingDown = "Yazıya dökülüyor",
        nothingHeard = "Bir şey duyamadım",
        speakCloser = "Telefona biraz daha yakın konuş.",
        micBlocked = "Mikrofona izin yok",
        micAllow = "Telefonun ayarlarından mikrofona izin ver ya da yazarak devam et.",
        micBroken = "Mikrofon açılmadı",
        openSettings = "Ayarları aç",
        writingFailed = "Yazıya dökemedim",
        modelLoading = "Türkçe konuşma modeli iniyor",
        modelFailed = "Konuşma modeli inmedi",
        testing = "Test ediliyor",
        crashed = "Zweisam geçen sefer kapandı",
        crashedText = "Ayrıntıları kopyalayıp geliştiren ajana gönderebilirsin. İçinde mesaj yok.",
        copyDetails = "Ayrıntıları kopyala",
        close = "Kapat",
        speedTitle = "Hız denemesi",
        speedBefore = {
            "Türkçe konuşma modeli bir kez iner, $it MB. Sonra deneme başlar. Bitene kadar uygulamayı açık tut."
        },
        speedStart = "Denemeyi başlat",
        speedIntro = "Türkçe konuşma modeli hazır. 10 saniyelik konuşma için geçen süre:",
        speedFailed = "Deneme olmadı",
        addressMissing = "Bu sürümde web uygulamasının adresi eksik, bu yüzden konuşma modeli inemez.",
        cores = "Çekirdekler",
        allCores = "Hepsi",
        fastCores = "Hızlılar",
        shortSeconds = { "%.1f sn".format(Locale.forLanguageTag("tr"), it) },
        ownVoice = { "Kendi sesinle, $it" },
        speakTen = "10 saniye konuş",
        copyResults = "Sonuçları kopyala",
        resultsHead = "10 saniyelik konuşma için geçen süre",
        writtenAfter = { clock, seconds -> "Kendi sesimle $clock, konuşma bittikten $seconds sonra yazıldı" },
    )

private val german =
    Copy(
        tryAgain = "Nochmal versuchen",
        cancel = "Abbrechen",
        done = "Fertig",
        copied = "Kopiert",
        listening = "Ich höre zu",
        writingDown = "Wird aufgeschrieben",
        nothingHeard = "Ich habe nichts gehört",
        speakCloser = "Sprich etwas näher am Handy.",
        micBlocked = "Kein Zugriff aufs Mikrofon",
        micAllow = "Erlaube das Mikrofon in den Handy-Einstellungen oder schreib einfach.",
        micBroken = "Das Mikrofon geht gerade nicht",
        openSettings = "Einstellungen öffnen",
        writingFailed = "Das Aufschreiben hat nicht geklappt",
        modelLoading = "Türkisches Sprachmodell wird geladen",
        modelFailed = "Das Sprachmodell konnte nicht geladen werden",
        testing = "Wird getestet",
        crashed = "Zweisam wurde letztes Mal beendet",
        crashedText = "Du kannst die Details kopieren und weitergeben. Es stehen keine Nachrichten darin.",
        copyDetails = "Details kopieren",
        close = "Schließen",
        speedTitle = "Tempotest",
        speedBefore = {
            "Das türkische Sprachmodell wird einmal geladen, $it MB. Dann beginnt der Test. " +
                "Lass die App so lange offen."
        },
        speedStart = "Test starten",
        speedIntro = "Das türkische Sprachmodell ist bereit. So lange dauern 10 Sekunden Sprache:",
        speedFailed = "Der Test hat nicht geklappt",
        addressMissing =
            "In dieser Version fehlt die Adresse der Web-App, deshalb kann das Sprachmodell nicht geladen werden.",
        cores = "Kerne",
        allCores = "Alle",
        fastCores = "Schnelle",
        shortSeconds = { "%.1f s".format(Locale.GERMAN, it) },
        ownVoice = { "Mit deiner Stimme, $it" },
        speakTen = "10 Sekunden sprechen",
        copyResults = "Ergebnisse kopieren",
        resultsHead = "Zeit für 10 Sekunden Sprache",
        writtenAfter = { clock, seconds -> "Mit meiner Stimme $clock, aufgeschrieben $seconds nach dem Ende" },
    )

fun copyFor(lang: Lang): Copy =
    when (lang) {
        Lang.Turkish -> turkish
        Lang.German -> german
    }

/** 130 seconds are 2:10. */
fun clock(seconds: Int): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
