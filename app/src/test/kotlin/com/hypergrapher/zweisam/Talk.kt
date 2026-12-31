package com.hypergrapher.zweisam

import com.hypergrapher.zweisam.store.MessageRow
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

val TODAY: LocalDate = LocalDate.of(2026, 12, 30)

/** Made-up messages, those of the mockups. */
fun message(
    number: Int,
    author: Person,
    turkish: String,
    german: String,
    time: String,
    voice: Boolean = false,
    day: LocalDate = TODAY,
    rating: String? = null,
    read: Boolean = true,
) = MessageRow(
    clientId = "m$number",
    id = "id$number",
    createdAt =
        day
            .atTime(LocalTime.parse(time))
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
            .toDouble(),
    author = author.id,
    sourceLang = if (author == Person.Burak) "tr" else "de",
    original = if (author == Person.Burak) turkish else german,
    translated = if (author == Person.Burak) german else turkish,
    engine = "gemma",
    input = if (voice) "voice" else "typed",
    readAt = if (read) 1.0 else null,
    rating = rating,
)

/** Newest first, as the conversation holds them. */
val TALK =
    listOf(
        message(1, Person.Burak, "Günaydın! İyi uyudun mu?", "Guten Morgen! Hast du gut geschlafen?", "08:12"),
        message(
            2,
            Person.Susi,
            "Evet, çok iyi. Burada şu an kar yağıyor.",
            "Ja, sehr gut. Hier schneit es gerade.",
            "08:20",
            true,
        ),
        message(
            3,
            Person.Susi,
            "Hava aydınlanınca fotoğraf çekerim.",
            "Ich mach ein Foto, wenn es heller ist.",
            "08:21",
        ),
        message(4, Person.Burak, "Ne güzel! Bekliyorum.", "Wie schön! Ich warte.", "08:24", true, rating = "good"),
    ).reversed()

/** Sent without a translation, from both. */
val AS_IS =
    listOf(
        message(5, Person.Susi, "❤️", "❤️", "08:30").copy(original = "❤️", translated = "❤️"),
        message(6, Person.Burak, "😘👍", "😘👍", "08:31"),
    ).reversed()

private val LONG_TURKISH =
    "Günaydın canım! Dün akşam anlatamadım, şimdi uzun uzun anlatayım. Sabah erkenden pazara gittim, portakallar " +
        "tam mevsiminde, tezgâhlar rengârenkti. Yaşlı bir amca bana üç portakal hediye etti.\n\nSonra nehrin " +
        "kenarında yürüdüm. Hava o kadar güzeldi ki montumu çıkardım."

private val LONG_GERMAN =
    "Guten Morgen, Schatz! Gestern Abend kam ich nicht dazu, deshalb erzähle ich es dir jetzt in Ruhe. Ich war " +
        "ganz früh auf dem Markt, die Orangen sind gerade richtig reif und die Stände waren kunterbunt.\n\n" +
        "Danach bin ich am Fluss entlangspaziert."

val LONG = listOf(message(9, Person.Burak, LONG_TURKISH, LONG_GERMAN, "08:40", true, read = false))
