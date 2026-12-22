import AppKit
import AuthenticationServices
import PatroCalendar
import PatroSync
import PatroUI
import SwiftUI

/// Google's page in the person's own browser. macOS brings the answer straight back to Patro.
@MainActor
final class GoogleSignIn: NSObject, ASWebAuthenticationPresentationContextProviding {
    private var session: ASWebAuthenticationSession?

    /// Nil if the person changed their mind.
    func token(language: Language, email: String? = nil) async throws(CloudError) -> GoogleToken? {
        let google = Google()
        let answer = await withCheckedContinuation { (done: CheckedContinuation<URL?, Never>) in
            let session = ASWebAuthenticationSession(
                url: google.page(language: language.rawValue, email: email), callback: .customScheme(Google.scheme)
            ) { @Sendable url, _ in done.resume(returning: url) }
            session.presentationContextProvider = self
            self.session = session
            // When it cannot start, it still calls back.
            session.start()
        }
        session = nil
        guard let answer else { return nil }
        return try await google.token(from: answer)
    }

    func cancel() { session?.cancel() }

    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        NSApp.keyWindow ?? NSApp.windows.first { $0.isVisible } ?? ASPresentationAnchor()
    }
}

/// Google's mark, in the colours it asks for.
struct GoogleMark: View {
    private static let parts: [(path: Path, color: Color)] = [
        (
            Path(
                svg:
                    "M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"
            ), Color(hex: 0x4285F4)
        ),
        (
            Path(
                svg:
                    "M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"
            ), Color(hex: 0x34A853)
        ),
        (
            Path(
                svg:
                    "M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z"
            ), Color(hex: 0xFBBC05)
        ),
        (
            Path(
                svg:
                    "M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z"
            ), Color(hex: 0xEA4335)
        ),
    ]

    var body: some View {
        Canvas { context, size in
            context.scaleBy(x: size.width / 24, y: size.height / 24)
            for part in Self.parts { context.fill(part.path, with: .color(part.color)) }
        }
        .frame(width: 20, height: 20)
        .accessibilityHidden(true)
    }
}
