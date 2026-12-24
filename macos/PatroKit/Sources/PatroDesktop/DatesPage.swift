import PatroCalendar
import PatroUI
import SwiftUI

/// Where Patro can differ from the official patro.
struct DatesPage: View {
    let preferences: Preferences
    @Environment(\.colorScheme) private var scheme
    @Environment(\.typeface) private var typeface
    @Environment(\.openURL) private var openURL

    private var language: Language { preferences.language }
    private var palette: PagePalette { PagePalette.of(scheme, preferences.themes.current) }

    var body: some View {
        VStack(spacing: 0) {
            PageTitle(title: language("मिति कत्तिको पक्का छ?", "How sure are the dates?"))
            ScrollView { content }
                .scrollBounceBehavior(.basedOnSize)
        }
        .frame(width: 390)
        .foregroundStyle(palette.ink)
        .background(palette.page)
    }

    var content: some View {
        let year = Names.number(PatroCalendar.lastOfficialYear, language)
        return VStack(spacing: 0) {
            paragraph(
                language(
                    "पात्रो स्वयंसेवकले बनाएको हो, सरकारी होइन। पूजाआजा, कानुनी काम वा अरू महत्त्वपूर्ण कुराका लागि आधिकारिक पात्रो पनि हेर्नुहोस्।",
                    "Patro is made by volunteers, not the government. For a puja, legal work or anything else that matters, check the official patro too."
                ), 17.5, line: 26
            )
            .padding(.horizontal, 4)
            VStack(spacing: 0) {
                item(
                    language("मिति", "Dates"),
                    language(
                        "\(year) सालपछिका मिति अनुमान हुन्। आधिकारिक पात्रो आएपछि महिना एक दिन घटीबढी हुन सक्छ।",
                        "Years after \(year) BS are forecasts. A month can turn out a day longer or shorter once the official patro is out."
                    ))
                divider
                item(
                    language("तिथि", "Tithi"),
                    language(
                        "काठमाडौंको सूर्योदयमा चलिरहेको तिथि देखाइन्छ। सूर्योदयतिर तिथि फेरिँदा अर्को पात्रोमा एक दिन फरक देखिन सक्छ।",
                        "Each day shows the tithi at sunrise in Kathmandu. When it changes close to sunrise, another patro can be a day apart."
                    ))
                divider
                item(
                    language("चाडपर्व र बिदा", "Festivals and holidays"),
                    language(
                        "अहिले \(year) सालका बिदा मात्र छन्। इद र कुनै ठाउँ वा समुदायका बिदा नहुन सक्छन्। सरकारले बिदा थप्न वा सार्न पनि सक्छ।",
                        "Only \(year) BS is in so far. Eid, and holidays for one area or community, may be missing. The government can also add or move a day."
                    ))
                divider
                item(
                    language("सूर्य र चन्द्रमा", "Sun and moon"),
                    language(
                        "समथर, खुला ठाउँका लागि हिसाब गरिएको समय हो। डाँडाले गर्दा ढिलो वा चाँडो देखिन सक्छ।",
                        "Times are worked out for flat, open land. Hills can make them look earlier or later."))
            }
            .background(palette.card, in: .rect(cornerRadius: 20))
            .padding(.top, 16)
            Button {
                openURL(Links.wrongDate)
            } label: {
                Text(language("मिलेन? हामीलाई भन्नुहोस्", "Looks wrong? Tell us"))
                    .font(typeface.font(17.5, .bold))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity)
                    .padding(EdgeInsets(top: 16, leading: 10, bottom: 12, trailing: 10))
                    .frame(minHeight: 52)
                    .foregroundStyle(.white)
                    .background(palette.accent, in: .rect(cornerRadius: 17))
            }
            .buttonStyle(PagePressStyle())
            .accessibilityHint(language("GitHub खोल्छ", "Opens GitHub"))
            .padding(.top, 18)
        }
        .padding(EdgeInsets(top: 6, leading: 20, bottom: 24, trailing: 20))
    }

    private var divider: some View { palette.line.frame(height: 1).padding(.horizontal, 16) }

    private func item(_ title: String, _ detail: String) -> some View {
        VStack(spacing: 2) {
            paragraph(title, 17, .semibold, line: 23).accessibilityAddTraits(.isHeader)
            paragraph(detail, 15.5, line: 22).foregroundStyle(palette.mute)
        }
        .padding(EdgeInsets(top: 14, leading: 16, bottom: 12, trailing: 16))
    }

    /// Text that wraps. `type` keeps to one line.
    private func paragraph(_ text: String, _ size: Double, _ weight: Typeface.Weight = .regular, line: Double)
        -> some View
    {
        Text(text).font(typeface.font(size, weight)).lineHeight(.exact(points: line))
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
    }
}
