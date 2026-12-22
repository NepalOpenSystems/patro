import AppKit
import PatroCalendar
import Testing

@testable import PatroDesktop

@MainActor
struct PagesTests {
    /// The window's own title bar lies over the top of the page. It must not swallow clicks meant for the page.
    @Test func thePageGetsTheClicksBesideTheWindowButtons() throws {
        let settings = SettingsModel(preferences: try preferences())
        let window = PageWindow(content: PageContent(page: .themes, settings: settings)) {}
        let frame = try #require(window.contentView?.superview)
        let hit = try #require(frame.hitTest(CGPoint(x: 100, y: frame.bounds.height - 26)))
        let content = try #require(window.contentView)
        #expect(hit.isDescendant(of: content), "\(type(of: hit))")
        #expect(window.standardWindowButton(.closeButton)?.isHidden == false)
    }
}
