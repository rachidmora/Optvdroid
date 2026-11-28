package com.atvplayer.data

data class BoxConfig(
    val host: String = "",
    val httpPort: Int = 80,
    val streamPort: Int = 8001,
    val user: String = "",
    val pass: String = "",
    val tmdbKey: String = "",
)

/** kind : 0 = bouquet, 1 = satellite, 2 = favoris (locaux). */
data class Bouquet(val ref: String, val name: String, val kind: Int = 0) {
    companion object {
        const val FAV_REF = "__favorites__"
        val Favorites = Bouquet(FAV_REF, "★ Favoris", 2)
    }
}

data class Channel(val ref: String, val name: String, val number: Int) {
    /** Clé normalisée pour faire correspondre les refs (avec/sans ':' final). */
    val key: String get() = ref.trimEnd(':')
}

data class EpgEvent(
    val title: String,
    val shortDesc: String,
    val longDesc: String,
    val begin: Long,      // secondes epoch
    val duration: Long,   // secondes
) {
    val end: Long get() = begin + duration
    fun progress(nowSec: Long): Float =
        if (duration <= 0) 0f else ((nowSec - begin).toFloat() / duration).coerceIn(0f, 1f)

    fun remainingMin(nowSec: Long): Long = ((end - nowSec) / 60).coerceAtLeast(0)
    val description: String get() = longDesc.ifBlank { shortDesc }
}

data class ImageSettings(
    val saturation: Float = 1f,   // 0..2
    val contrast: Float = 1f,     // 0.5..1.5
    val brightness: Float = 0f,   // -0.5..0.5
    val sharpness: Float = 0f,    // 0..2 (Android 13+)
) {
    val isDefault get() = this == ImageSettings()
}

/** Source audio IP enregistrée par l'utilisateur (ex. commentaire d'un match). */
data class AudioSource(val name: String, val url: String)

/** Position orbitale lue dans la référence du service (namespace) : « 19,2°E », « 0,8°O »… ; null pour câble/terrestre/IPTV. */
fun satPosition(ref: String): String? {
    val ns = ref.split(":").getOrNull(6)?.toLongOrNull(16) ?: return null
    val orb = ((ns shr 16) and 0xFFFF).toInt()
    if (orb == 0 || orb > 3600) return null
    val west = orb > 1800
    val v = if (west) 3600 - orb else orb
    val name = when (orb) {
        192 -> "Astra 1"; 282 -> "Astra 2"; 235 -> "Astra 3"; 130 -> "Hot Bird"; 90 -> "Eutelsat 9"; 160 -> "Eutelsat 16"
        260 -> "Badr"; 3592 -> "Thor"; 3530 -> "Nilesat"; 3560 -> "Atlantic Bird"; 70 -> "Eutelsat 7"; 100 -> "Eutelsat 10"; 360 -> "Eutelsat 36"
        else -> ""
    }
    val pos = "%d,%d°%s".format(v / 10, v % 10, if (west) "O" else "E")
    return if (name.isEmpty()) pos else "$pos · $name"
}
