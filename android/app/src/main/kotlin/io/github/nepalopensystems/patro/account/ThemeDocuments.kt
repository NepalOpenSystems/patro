package io.github.nepalopensystems.patro.account

import io.github.nepalopensystems.patro.theme.OwnTheme
import io.github.nepalopensystems.patro.theme.PictureWidths

// A theme as the account stores it, as firebase/CONTRACT.md describes it.

private val LongId = Regex("[A-Za-z0-9_-]{8,40}")
private const val LONGEST_NAME = 40

private fun OwnTheme.placementFields() = mapOf(
    "x" to x.toDouble(),
    "y" to y.toDouble(),
    "width" to width.toDouble(),
    "inFront" to inFront,
    "softEdges" to softEdges,
)

/** Everything but the times, which only the server may set. */
internal fun OwnTheme.fields(): Map<String, Any> = buildMap {
    put("name", name)
    put("hue", hue)
    put("skyline", skyline)
    put("visibility", "private")
    if (picture != null) {
        put("pictureVersion", picture)
        put("placement", placementFields())
    }
}

/** Only what differs from [before]. A null means that the field goes. */
internal fun OwnTheme.changedFields(before: OwnTheme): Map<String, Any?> {
    val old = before.fields()
    val new = fields()
    return (old.keys + new.keys).filter { old[it] != new[it] }.associateWith { new[it] }
}

/**
 * The theme in a document, or null if it makes no sense. Its ids name files on this device, so they are checked here
 * again even though the rules check them too.
 */
internal fun ownTheme(id: String, owner: String, fields: Map<String, Any?>): OwnTheme? {
    val name = (fields["name"] as? String)?.trim()?.take(LONGEST_NAME)
    val hue = (fields["hue"] as? Number)?.toInt()
    if (!LongId.matches(id) || name.isNullOrEmpty() || hue == null) return null
    val theme = OwnTheme(id, name, hue.mod(360), fields["skyline"] as? Boolean ?: true, owner = owner)
    val version = (fields["pictureVersion"] as? String)?.takeIf(LongId::matches) ?: return theme
    val placement = fields["placement"] as? Map<*, *> ?: return theme
    fun number(key: String, default: Float) =
        (placement[key] as? Number)?.toFloat()?.takeIf { it.isFinite() } ?: default
    return theme.copy(
        picture = version,
        x = number("x", theme.x).coerceIn(-310f, 700f),
        y = number("y", theme.y).coerceIn(-1600f, 2000f),
        width = number("width", theme.width).coerceIn(PictureWidths),
        inFront = placement["inFront"] as? Boolean ?: true,
        softEdges = placement["softEdges"] as? Boolean ?: false,
    )
}
