package io.github.nepalopensystems.patro.calendar

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal const val DEGREES = 1e-6
internal const val MINUTES = 1e-4

/** The shared test vectors written by core/reference/generate-vectors.mjs. */
internal object Vectors {
    fun file(name: String): Map<String, JsonElement> {
        val folder = requireNotNull(System.getProperty("patro.vectors")) { "patro.vectors is not set" }
        return Json.parseToJsonElement(File(folder, name).readText()).jsonObject
    }

    fun rows(file: String, section: String): List<JsonArray> =
        file(file).getValue(section).jsonArray.map { it.jsonArray }

    /** Looks a place up the way the reference does, by id. */
    fun place(id: String): Place = requireNotNull(Places.byId(id)) { "unknown place $id" }
}

internal fun JsonArray.int(i: Int): Int = this[i].jsonPrimitive.content.toInt()

internal fun JsonArray.double(i: Int): Double = this[i].jsonPrimitive.content.toDouble()

internal fun JsonArray.doubleOrNull(i: Int): Double? = if (this[i] is JsonNull) null else double(i)

internal fun JsonArray.string(i: Int): String = this[i].jsonPrimitive.content
