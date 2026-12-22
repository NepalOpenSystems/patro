// swift-tools-version: 6.4
import PackageDescription

let settings: [SwiftSetting] = [
    .swiftLanguageMode(.v6),
    .treatAllWarnings(as: .error),
    .enableUpcomingFeature("ExistentialAny"),
    .enableUpcomingFeature("MemberImportVisibility"),
]

let package = Package(
    name: "PatroKit",
    platforms: [.macOS(.v26)],
    products: [
        .library(name: "PatroUI", targets: ["PatroUI"]),
        .library(name: "PatroDesktop", targets: ["PatroDesktop"]),
        .library(name: "PatroWidgetViews", targets: ["PatroWidgetViews"]),
    ],
    targets: [
        .target(name: "PatroCalendar", swiftSettings: settings),
        .target(name: "PatroUI", dependencies: ["PatroCalendar"], swiftSettings: settings),
        .target(name: "PatroSync", dependencies: ["PatroCalendar"], swiftSettings: settings),
        .target(name: "PatroDesktop", dependencies: ["PatroUI", "PatroSync"], swiftSettings: settings),
        .target(name: "PatroWidgetViews", dependencies: ["PatroUI"], swiftSettings: settings),
        .testTarget(name: "PatroCalendarTests", dependencies: ["PatroCalendar"], swiftSettings: settings),
        .testTarget(name: "PatroUITests", dependencies: ["PatroUI"], swiftSettings: settings),
        .testTarget(name: "PatroSyncTests", dependencies: ["PatroSync"], swiftSettings: settings),
        .testTarget(name: "PatroDesktopTests", dependencies: ["PatroDesktop"], swiftSettings: settings),
        .testTarget(name: "PatroWidgetViewsTests", dependencies: ["PatroWidgetViews"], swiftSettings: settings),
    ]
)
