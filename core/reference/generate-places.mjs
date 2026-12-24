// Writes the table of places for Kotlin and Swift from core/places/places.json. The web app reads the JSON itself.
// Run: node core/reference/generate-places.mjs
import { writeFileSync } from 'node:fs';
import { places, popular, zoneAliases } from './places.mjs';

const root = new URL('../../', import.meta.url);
const note = '// Written by core/reference/generate-places.mjs from core/places/places.json. Do not edit.';
const q = JSON.stringify;

const kotlin = `${note}
@file:Suppress("ktlint:standard:max-line-length")

package io.github.nepalopensystems.patro.calendar

internal const val POPULAR_PLACES: Int = ${popular}

internal val zoneAliases: Map<String, String> = mapOf(
${Object.entries(zoneAliases).map(([from, to]) => `    ${q(from)} to ${q(to)},`).join('\n')}
)

internal fun placeTable(): List<Place> = listOf(
${places.map((p) => `    Place(${[p.id, p.ne, p.en, p.countryNe, p.countryEn, p.zone].map(q).join(', ')}, ${kotlinNumber(p.latitude)}, ${kotlinNumber(p.longitude)}, Skyline.${p.skyline.toUpperCase()}, ${q(p.also)}, ${q(p.countryAlso)}),`).join('\n')}
)
`;

const swift = `${note}
// swift-format-ignore-file

let popularPlaces = ${popular}

let zoneAliases: [String: String] = [
${Object.entries(zoneAliases).map(([from, to]) => `    ${q(from)}: ${q(to)},`).join('\n')}
]

let placeTable: [Place] = [
${places.map((p) => `    Place(${[p.id, p.ne, p.en, p.countryNe, p.countryEn, p.zone].map(q).join(', ')}, ${p.latitude}, ${p.longitude}, .${p.skyline}, ${q(p.also)}, ${q(p.countryAlso)}),`).join('\n')}
]
`;

function kotlinNumber(value) {
  return Number.isInteger(value) ? `${value}.0` : `${value}`;
}

writeFileSync(
  new URL('android/calendar/src/main/kotlin/io/github/nepalopensystems/patro/calendar/PlaceTable.kt', root),
  kotlin,
);
writeFileSync(new URL('macos/PatroKit/Sources/PatroCalendar/PlaceTable.swift', root), swift);
