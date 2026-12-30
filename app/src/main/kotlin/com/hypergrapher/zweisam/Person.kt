package com.hypergrapher.zweisam

import com.hypergrapher.zweisam.asr.Lang
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The two of them, with the names the backend uses. */
@Serializable
enum class Person(
    val id: String,
    val lang: Lang,
) {
    @SerialName("burak")
    Burak("burak", Lang.Turkish),

    @SerialName("susi")
    Susi("susi", Lang.German),
}
