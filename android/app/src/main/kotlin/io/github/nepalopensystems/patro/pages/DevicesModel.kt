package io.github.nepalopensystems.patro.pages

import io.github.nepalopensystems.patro.calendar.Language

/** Where a device stands on the page: its top left corner and how much of its full size it takes. */
internal data class Stance(val x: Float, val y: Float, val scale: Float)

/**
 * The six screens of design/Devices, in design pixels. [overview] is its place among the others and [front] its place
 * once chosen. A device that is [soon] has no app to show yet.
 */
internal enum class Device(
    val width: Float,
    val height: Float,
    val corner: Float,
    val overview: Stance,
    val front: Stance,
    val icon: String,
    val soon: Boolean = false,
) {
    IPHONE(
        132f,
        264f,
        23f,
        Stance(44f, 267f, 0.42f),
        Stance(56f, 124f, 1f),
        "M10 3.500h8a3.500 3.500 0 0 1 3.500 3.500v14a3.500 3.500 0 0 1-3.500 3.500h-8A3.500 3.500 0 0 1 6.500 21V7" +
            "A3.500 3.500 0 0 1 10 3.500zM12 7.500h4",
    ),
    ANDROID(
        132f,
        264f,
        15f,
        Stance(291f, 267f, 0.42f),
        Stance(56f, 124f, 1f),
        "M9 3.500h10a2.500 2.500 0 0 1 2.500 2.500v16a2.500 2.500 0 0 1-2.500 2.500H9A2.500 2.500 0 0 1 6.500 22V6" +
            "A2.500 2.500 0 0 1 9 3.500zM14 7.300v.1M11.500 21h5",
    ),
    MAC(
        280f,
        176f,
        5f,
        Stance(119f, 278f, 0.54f),
        Stance(55f, 154f, 1f),
        "M7 6.500h14A1.500 1.500 0 0 1 22.500 8v10h-17V8A1.500 1.500 0 0 1 7 6.500zM2.500 21.500h23",
    ),
    WEB(
        280f,
        176f,
        5f,
        Stance(142.5f, 160f, 0.375f),
        Stance(55f, 154f, 1f),
        "M6.500 5h15A2.500 2.500 0 0 1 24 7.500v13a2.500 2.500 0 0 1-2.500 2.500h-15A2.500 2.500 0 0 1 4 20.500v-13" +
            "A2.500 2.500 0 0 1 6.500 5zM4 10.500h20M7.500 7.800v.1M10.500 7.800v.1",
    ),
    WINDOWS(
        280f,
        176f,
        5f,
        Stance(20f, 160f, 0.375f),
        Stance(55f, 140f, 1f),
        "M5.500 5h17A1.500 1.500 0 0 1 24 6.500v11a1.500 1.500 0 0 1-1.500 1.500h-17A1.500 1.500 0 0 1 4 17.500v-11" +
            "A1.500 1.500 0 0 1 5.500 5zM14 19v4.500M9.500 23.500h9",
        soon = true,
    ),
    LINUX(
        280f,
        176f,
        5f,
        Stance(265f, 160f, 0.375f),
        Stance(55f, 140f, 1f),
        "M6.500 5h15A2.500 2.500 0 0 1 24 7.500v13a2.500 2.500 0 0 1-2.500 2.500h-15A2.500 2.500 0 0 1 4 20.500v-13" +
            "A2.500 2.500 0 0 1 6.500 5zM8.500 10.500l3.500 3.500-3.500 3.500M14.500 17.500H19",
        soon = true,
    ),
    ;

    val isPhone: Boolean get() = width < 200f

    /**
     * Where it stands: small in the middle before the page is [up], among the others when nothing is [chosen], in front
     * when it is the chosen one, and else off the side it was nearest to.
     */
    fun stance(chosen: Device?, up: Boolean): Stance = when {
        !up -> Stance(195f - width * 0.06f, 330f - height * 0.06f, 0.12f)

        chosen == null -> overview

        chosen == this -> front

        else ->
            Stance(
                if (ordinal <
                    chosen.ordinal
                ) {
                    -40f - width * overview.scale
                } else {
                    430f
                },
                overview.y,
                overview.scale,
            )
    }

    fun label(language: Language): String {
        val nepali = language == Language.NEPALI
        return when (this) {
            IPHONE -> "iPhone"
            ANDROID -> "Android"
            MAC -> "Mac"
            WEB -> if (nepali) "वेब" else "Web"
            WINDOWS -> "Windows"
            LINUX -> "Linux"
        }
    }

    fun title(language: Language): String {
        val nepali = language == Language.NEPALI
        return when (this) {
            ANDROID -> if (nepali) "Android फोन" else "Android phone"
            WEB -> if (nepali) "ब्राउजर" else "Any browser"
            else -> label(language)
        }
    }

    /**
     * The three steps to Patro on this device; empty while there is nothing to walk through. No app is published yet,
     * so the steps say so where the design spoke of stores and downloads.
     */
    fun steps(language: Language): List<String> {
        val nepali = language == Language.NEPALI
        val open = if (nepali) "खोल्नुहोस्, आजको मिति अगाडि छ" else "Open it, and today is right there"
        return when (this) {
            IPHONE -> if (nepali) {
                listOf(
                    "नयाँ iPhone को क्यामेराले कोड हेर्नुहोस्, GitHub खुल्छ",
                    "App Store मा अझै छैन, iPhone एप योजनामा छ",
                    "आएपछि खोल्नुहोस्, आजको मिति अगाडि हुन्छ",
                )
            } else {
                listOf(
                    "Point the new iPhone’s camera at the code to open GitHub",
                    "Not in the App Store yet: the iPhone app is planned",
                    "When it arrives, open it and today is right there",
                )
            }

            ANDROID -> if (nepali) {
                listOf(
                    "नयाँ फोनको क्यामेराले कोड हेर्नुहोस्, GitHub खुल्छ",
                    "Play Store मा अझै छैन, अहिले कोडबाट आफैँ बनाउनुपर्छ",
                    open,
                )
            } else {
                listOf(
                    "Point the new phone’s camera at the code to open GitHub",
                    "Not in the Play Store yet: for now, build it from the code",
                    open,
                )
            }

            MAC -> if (nepali) {
                listOf("Mac मा GitHub को लिङ्क खोल्नुहोस्", "अझै डाउनलोड छैन, Xcode मा कोडबाट बनाउनुहोस्", open)
            } else {
                listOf("Open the GitHub link on your Mac", "No download yet: build it from the code in Xcode", open)
            }

            WEB -> if (nepali) {
                listOf(
                    "वेब एप अझै अनलाइन छैन",
                    "कहाँ पुग्यो, GitHub मा हेर्न सकिन्छ",
                    "आएपछि Dock वा होम स्क्रिनमा पनि राख्न सकिनेछ",
                )
            } else {
                listOf(
                    "The web app is not online yet",
                    "You can follow how it is going on GitHub",
                    "Once it is, you can add it to your dock or home screen",
                )
            }

            WINDOWS, LINUX -> emptyList()
        }
    }
}

internal const val STEP_MILLIS = 3600L

private const val DAY_MILLIS = 26_000.0

/** The minute the page's sky shows before the clock starts and when animations are off: twenty to eleven. */
internal const val STILL_MINUTE = 640.0

/** The minute of the day [elapsed] milliseconds into the 26 second loop: slow daylight, then a quick night. */
internal fun loopMinute(elapsed: Long): Double {
    val u = (elapsed / DAY_MILLIS + 0.02) % 1
    val minute = if (u < 0.78) 385 + u / 0.78 * 690 else 1075 + (u - 0.78) / 0.22 * 750
    return minute % 1440
}
