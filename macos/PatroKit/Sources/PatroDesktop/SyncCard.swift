import PatroCalendar
import PatroUI
import SwiftUI

/// Invites to sign up, and says so when everything is in sync.
struct SyncCard: View {
    let preferences: Preferences
    let isSignedIn: Bool
    var isWaiting = false
    let action: () -> Void

    var body: some View {
        let language = preferences.language
        HStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 0) {
                Text(
                    isSignedIn
                        ? language("सबै उपकरण जोडिएका छन्", "Your devices are in sync")
                        : language("पात्रो सबैतिर लैजानुहोस्", "Take Patro everywhere")
                )
                .type(19, .bold, line: 25)
                Text(
                    isSignedIn
                        ? isWaiting
                            ? language("इन्टरनेट आएपछि आफैँ मिल्छ", "Changes are sent when you are online")
                            : language("थिम, ठाउँ र सेटिङ मिलेका छन्", "Theme, places and settings, up to date")
                        : language(
                            "खाता खोल्नुहोस्। थिम, ठाउँ र सेटिङ हरेक फोन र Mac मा पुग्छ।",
                            "Sign up, and your theme, places and settings follow you to every phone.")
                )
                .type(14.5, line: 19)
                .lineLimit(2)
            }
            .padding(.top, 4)
            Spacer(minLength: 0)
            Button(action: action) {
                Text(isSignedIn ? language("खाता", "Account") : language("निःशुल्क खाता", "Sign up free"))
                    .type(16, .bold)
                    .padding(.top, 4)
                    .padding(.horizontal, 18)
                    .frame(minWidth: 126)
                    .frame(height: 40)
                    .foregroundStyle(isSignedIn ? .white : Color(hex: 0x16213E))
                    .background(isSignedIn ? .white.opacity(0.22) : .white, in: .rect(cornerRadius: 12))
            }
            .buttonStyle(PressStyle())
            .fixedSize()
        }
        .padding(.horizontal, 16)
        .frame(height: 92)
        .foregroundStyle(.white)
        .background { sky }
        .clipShape(.rect(cornerRadius: 14))
        .accessibilityElement(children: .contain)
    }

    private var sky: some View {
        ThemeSample(
            theme: preferences.themes.current, crop: CGRect(x: 0, y: 222, width: 580, height: 100.3), minute: 470
        )
        .overlay {
            LinearGradient(
                stops: [
                    .init(color: Color(hex: 0x081238, opacity: 0.78), location: 0),
                    .init(color: Color(hex: 0x081238, opacity: 0.66), location: 0.62),
                    .init(color: Color(hex: 0x081238, opacity: 0.3), location: 1),
                ], startPoint: .leading, endPoint: .trailing)
        }
    }
}
