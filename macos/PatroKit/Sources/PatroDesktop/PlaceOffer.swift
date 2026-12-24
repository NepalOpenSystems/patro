import PatroCalendar
import PatroUI
import SwiftUI

/// The question on the first opening away from Nepal. Nothing is added until it is answered.
struct PlaceOffer: View {
    let model: PopoverModel
    let palette: Palette
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack(alignment: .bottom) {
            if model.isOpen, let place = model.preferences.offeredPlace {
                card(place)
                    .padding(10)
                    .transition(reduceMotion ? .opacity : .opacity.combined(with: .offset(y: 30)))
            }
        }
        .animation(.spring(duration: 0.45, bounce: 0.15), value: model.isOpen)
        .animation(.spring(duration: 0.35, bounce: 0), value: model.preferences.offeredPlace)
    }

    private func card(_ place: Place) -> some View {
        let language = model.preferences.language
        let name = place.name(language)
        return VStack(spacing: 0) {
            sky(place, language)
            VStack(alignment: .leading, spacing: 0) {
                Text(language("तपाईं \(name)मा हुनुहुन्छ जस्तो छ", "Looks like you are in \(name)"))
                    .type(18, .bold, line: 24).minimumScaleFactor(0.8)
                    .accessibilityAddTraits(.isHeader)
                Text(
                    model.isListFull
                        ? PlaceSection.full(language)
                        : language("पात्रोमा थप्ने? नेपालको समयसँगै देखिन्छ।", "Add it to your calendar, beside Nepal time?")
                )
                .type(14.5, line: 19).minimumScaleFactor(0.85)
                .foregroundStyle(palette.mute)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 6)
            .padding(.top, 10)
            Button {
                model.answerOffer(true)
            } label: {
                Text(language("\(name) थप्नुहोस्", "Add \(name)")).type(16, .bold).padding(.top, 3)
                    .frame(maxWidth: .infinity)
                    .frame(height: 38)
                    .foregroundStyle(.white)
                    .background(palette.accent, in: .rect(cornerRadius: 11))
            }
            .buttonStyle(PressStyle())
            .padding(.top, 10)
            HStack(spacing: 6) {
                choice(language("अरू ठाउँ", "Other places"), palette.ink) {
                    model.answerOffer(false)
                    model.openSettings(.places)
                }
                choice(language("अहिले होइन", "Not now"), palette.mute) { model.answerOffer(false) }
            }
        }
        .padding(EdgeInsets(top: 10, leading: 10, bottom: 6, trailing: 10))
        .background {
            RoundedRectangle(cornerRadius: 18).fill(palette.menu)
                .shadow(color: Color(hex: 0x080E28, opacity: 0.42), radius: 20, y: -2)
            RoundedRectangle(cornerRadius: 18).stroke(palette.line)
        }
        .accessibilityElement(children: .contain)
    }

    private func sky(_ place: Place, _ language: Language) -> some View {
        let local = place.local(at: model.now)
        return SkyView(
            serial: local.serial, minute: local.minute, place: place, theme: model.preferences.themes.current,
            language: language, style: .plain(crop: CGRect(x: 60, y: 232, width: 330, height: 101))
        )
        .frame(height: 92)
        .overlay(alignment: .topLeading) {
            Text(Names.clock(local.minute, language)).type(21, .bold, line: 26)
                .foregroundStyle(.white)
                .shadow(color: Color(hex: 0x0A1436, opacity: 0.45), radius: 4, y: 1)
                .padding(.leading, 13)
                .padding(.top, 11)
        }
        .clipShape(.rect(cornerRadius: 12))
        .accessibilityHidden(true)
    }

    private func choice(_ title: String, _ color: Color, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).type(14.5, .semibold).padding(.top, 4).padding(.horizontal, 12).frame(height: 34)
                .foregroundStyle(color)
        }
        .buttonStyle(PressStyle())
    }
}
