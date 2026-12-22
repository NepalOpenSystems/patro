import CoreImage
import Foundation
import PatroCalendar
import SwiftUI
import Testing

@testable import PatroDesktop
@testable import PatroUI

@MainActor struct DevicesPageTests {
    /// 22 December 2026, 9:41 in the morning in Kathmandu.
    private let morning = Date(timeIntervalSince1970: (20809 * 1440 + 581 - 345) * 60)

    private func picture(
        _ settings: SettingsModel, _ name: String, chosen: Device? = nil, step: Int? = nil, minute: Double = 640,
        height: Double = 844, dark: Bool = false
    ) throws {
        let page = DevicesPage(settings: settings, chosen: chosen, step: step, minute: minute, now: morning)
            .environment(\.typeface, settings.preferences.typeface)
            .frame(width: 390, height: height)
        try render(page, dark: dark, to: "devices-" + name)
    }

    @Test func pictures() throws {
        let preferences = try preferences()
        let settings = SettingsModel(
            preferences: preferences, account: try account(preferences, isSignedIn: false), now: morning)
        let signedIn = SettingsModel(
            preferences: preferences, account: try account(preferences, isSignedIn: true), now: morning)
        try picture(settings, "ne")
        try picture(settings, "ne-short", height: 640)
        try picture(settings, "night", minute: 1300)
        for device in Device.allCases { try picture(settings, "ne-\(device)", chosen: device) }
        for device in [Device.iphone, .android, .mac, .web] {
            for step in 1...2 { try picture(settings, "step-\(device)-\(step)", chosen: device, step: step) }
        }
        preferences.language = .english
        try picture(settings, "en-dark", dark: true)
        for device in Device.allCases { try picture(settings, "en-dark-\(device)", chosen: device, dark: true) }
        preferences.themes.use(.drawn(.phewa))
        try picture(settings, "phewa")
        try picture(settings, "phewa-dark-mac", chosen: .mac, dark: true)
        preferences.themes.use(.drawn(.himal))
        try picture(signedIn, "signed-in")
        try picture(signedIn, "signed-in-iphone", chosen: .iphone)
        try picture(SettingsModel(preferences: preferences, now: morning), "no-server")
    }

    @Test func fonts() throws {
        let preferences = try preferences()
        let settings = SettingsModel(
            preferences: preferences, account: try account(preferences, isSignedIn: false), now: morning)
        let signedIn = SettingsModel(
            preferences: preferences, account: try account(preferences, isSignedIn: true), now: morning)
        for face in Typeface.allCases {
            preferences.typeface = face
            for language in Language.allCases {
                preferences.language = language
                let name = "font-\(face)-\(language.rawValue)"
                try picture(settings, name)
                for device in [Device.iphone, .mac, .android, .linux] {
                    try picture(settings, name + "-\(device)", chosen: device, height: 940)
                }
                try picture(signedIn, name + "-signed-in")
            }
        }
    }

    @Test func codeLeadsToTheSource() throws {
        // A camera wants a quiet border round the code.
        let view = QRCode()
            .frame(width: 232, height: 232)
            .padding(32)
            .background(.white)
        let renderer = ImageRenderer(content: view)
        let image = try #require(renderer.cgImage)
        let detector = try #require(CIDetector(ofType: CIDetectorTypeQRCode, context: nil, options: nil))
        let found = detector.features(in: CIImage(cgImage: image)).compactMap {
            ($0 as? CIQRCodeFeature)?.messageString
        }
        #expect(found == [Links.source.absoluteString])
    }
}
