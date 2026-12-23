import AppKit
import CoreImage
import CoreImage.CIFilterBuiltins
import PatroCalendar
import PatroUI
import SwiftUI

/// The devices around the sky. Numbers are the design's, on a page 390 wide.
enum Device: String, CaseIterable, Sendable {
    case iphone, android, mac, web, windows, linux

    var isPhone: Bool { self == .iphone || self == .android }
    /// Not built yet.
    var isSoon: Bool { self == .windows || self == .linux }

    var screen: CGSize { isPhone ? CGSize(width: 132, height: 264) : CGSize(width: 280, height: 176) }
    var radius: Double { self == .iphone ? 23 : self == .android ? 15 : 5 }

    /// Where it stands among the others.
    private var among: DeviceBox {
        switch self {
        case .iphone: DeviceBox(x: 44, y: 267, scale: 0.42)
        case .android: DeviceBox(x: 291, y: 267, scale: 0.42)
        case .mac: DeviceBox(x: 119, y: 278, scale: 0.54)
        case .web: DeviceBox(x: 142.5, y: 160, scale: 0.375)
        case .windows: DeviceBox(x: 20, y: 160, scale: 0.375)
        case .linux: DeviceBox(x: 265, y: 160, scale: 0.375)
        }
    }

    private var alone: DeviceBox { DeviceBox(x: isPhone ? 56 : 55, y: isPhone ? 124 : isSoon ? 140 : 154, scale: 1) }

    /// The chosen device comes forward and the others leave by the nearer side.
    func box(chosen: Device?, isUp: Bool) -> DeviceBox {
        guard isUp else { return DeviceBox(x: 195 - screen.width * 0.06, y: 330 - screen.height * 0.06, scale: 0.12) }
        guard let chosen else { return among }
        if chosen == self { return alone }
        let order = Self.allCases
        let isBefore = order.firstIndex(of: self) ?? 0 < order.firstIndex(of: chosen) ?? 0
        return DeviceBox(x: isBefore ? -40 - screen.width * among.scale : 430, y: among.y, scale: among.scale)
    }

    var icon: String {
        switch self {
        case .iphone:
            "M10 3.500h8a3.500 3.500 0 0 1 3.500 3.500v14a3.500 3.500 0 0 1-3.500 3.500h-8"
                + "A3.500 3.500 0 0 1 6.500 21V7A3.500 3.500 0 0 1 10 3.500zM12 7.500h4"
        case .android:
            "M9 3.500h10a2.500 2.500 0 0 1 2.500 2.500v16a2.500 2.500 0 0 1-2.500 2.500H9"
                + "A2.500 2.500 0 0 1 6.500 22V6A2.500 2.500 0 0 1 9 3.500zM14 7.300v.1M11.500 21h5"
        case .mac: "M7 6.500h14A1.500 1.500 0 0 1 22.500 8v10h-17V8A1.500 1.500 0 0 1 7 6.500zM2.500 21.500h23"
        case .web:
            "M6.500 5h15A2.500 2.500 0 0 1 24 7.500v13a2.500 2.500 0 0 1-2.500 2.500h-15"
                + "A2.500 2.500 0 0 1 4 20.500v-13A2.500 2.500 0 0 1 6.500 5zM4 10.500h20M7.500 7.800v.1M10.500 7.800v.1"
        case .windows:
            "M5.500 5h17A1.500 1.500 0 0 1 24 6.500v11a1.500 1.500 0 0 1-1.500 1.500h-17"
                + "A1.500 1.500 0 0 1 4 17.500v-11A1.500 1.500 0 0 1 5.500 5zM14 19v4.500M9.500 23.500h9"
        case .linux:
            "M6.500 5h15A2.500 2.500 0 0 1 24 7.500v13a2.500 2.500 0 0 1-2.500 2.500h-15"
                + "A2.500 2.500 0 0 1 4 20.500v-13A2.500 2.500 0 0 1 6.500 5zM8.500 10.500l3.500 3.500-3.500 3.500M14.500 17.500H19"
        }
    }
}

struct DeviceBox: Equatable {
    var x: Double
    var y: Double
    var scale: Double
}

extension View {
    /// Moved by transforms alone, so a change of device costs no new layout.
    func placed(_ box: DeviceBox) -> some View {
        scaleEffect(box.scale, anchor: .topLeading).offset(x: box.x, y: box.y)
    }
}

/// The colours of the page that the palette of the other pages does not have.
struct DeviceColors {
    let page: PagePalette
    let grab: Color
    /// The dot for today.
    let today: Color

    init(_ scheme: ColorScheme, _ theme: SkyTheme) {
        page = PagePalette.of(scheme, theme)
        let tones = theme.colors?.tones(dark: scheme == .dark)
        grab = tones.map { Color($0.grab) } ?? Color(hex: scheme == .dark ? 0x46547F : 0xC3CBDB)
        today = tones == nil ? .simrik : page.accent
    }

    var shell: Color { Color(hex: page.isDark ? 0x2C3860 : 0x141B38) }
    var metal: Color { Color(hex: page.isDark ? 0x5D6B98 : 0xBFC8DA) }
}

/// The case around a screen. It stands behind the sky.
struct DeviceBody: View {
    let device: Device
    let colors: DeviceColors
    /// How near the sun is, 0 to 1.
    let glow: Double

    var body: some View {
        let size = device.screen
        let isWeb = device == .web
        let side = isWeb ? -2.0 : -6
        let top = isWeb ? -24.0 : -6
        let bottom = isWeb ? -2.0 : device == .mac ? -4 : -6
        ZStack(alignment: .topLeading) {
            shape.fill(isWeb ? colors.page.bar : colors.shell).stroke(
                isWeb ? colors.grab : colors.page.isDark ? Color(hex: 0x4A5A8C) : .clear, lineWidth: 1.5
            )
            .frame(width: size.width - 2 * side, height: size.height - top - bottom)
            .shadow(color: Color(hex: 0x0A1028, opacity: colors.page.isDark ? 0.5 : 0.24), radius: 17, y: 14)
            .background {
                if glow > 0.01 {
                    shape.fill(colors.shell)
                        .shadow(color: Color(hex: 0xFFBE3C, opacity: 0.8), radius: 30)
                        .opacity(glow)
                }
            }
            .offset(x: side, y: top)
            if device == .mac { part(-26, 180, 332, 11, UnevenRoundedRectangle(cornerRadii: corners(2, 12))) }
            if device.isSoon {
                part(126, 182, 28, 25, Rectangle())
                part(92, 206, 96, 7, UnevenRoundedRectangle(cornerRadii: corners(7, 2)))
            }
            if isWeb { bar.offset(x: 10, y: -17) }
        }
        .frame(width: size.width, height: size.height, alignment: .topLeading)
    }

    private var shape: UnevenRoundedRectangle {
        let radii =
            switch device {
            case .iphone, .android: corners(device.radius + 6, device.radius + 6)
            case .web: corners(11, 7)
            case .mac: corners(12, 2)
            case .windows, .linux: corners(11, 11)
            }
        return UnevenRoundedRectangle(cornerRadii: radii)
    }

    private func corners(_ top: Double, _ bottom: Double) -> RectangleCornerRadii {
        RectangleCornerRadii(topLeading: top, bottomLeading: bottom, bottomTrailing: bottom, topTrailing: top)
    }

    private func part(_ x: Double, _ y: Double, _ width: Double, _ height: Double, _ shape: some Shape) -> some View {
        shape.fill(colors.metal)
            .frame(width: width, height: height)
            .offset(x: x, y: y)
    }

    private var bar: some View {
        HStack(spacing: 5) {
            ForEach([0xF0616D, 0xF6BF4F, 0x5CC46A] as [UInt32], id: \.self) {
                Circle()
                    .fill(Color(hex: $0))
                    .frame(width: 8, height: 8)
            }
            Capsule()
                .fill(colors.page.selected)
                .frame(width: 196, height: 14)
                .padding(.leading, 8)
        }
    }
}

/// The small calendar on every screen: today, and this month as dots.
struct DeviceDate: Equatable {
    let day: String
    let month: String
    let dayAndMonth: String
    /// The weekday the month begins on.
    let first: Int
    let length: Int
    let today: Int

    init(serial: Int, language: Language) {
        let day = PatroCalendar.day(serial)
        let index = day?.monthIndex ?? 0
        today = day?.day ?? 1
        first = PatroCalendar.day(PatroCalendar.monthStart(index))?.weekday ?? 0
        length = PatroCalendar.monthLength(index)
        let nepali = language == .nepali
        self.day = Names.number(nepali ? today : day?.adDay ?? 1, language)
        month = nepali ? Names.month(day?.month ?? 0, language) : Names.adMonthShort(day?.adMonth ?? 0)
        dayAndMonth = Names.number(today, language) + " " + Names.month(day?.month ?? 0, language)
    }
}

/// What a screen shows over the sky.
struct DeviceScreen: View {
    let device: Device
    let colors: DeviceColors
    let language: Language
    let date: DeviceDate
    let isOn: Bool
    let step: Int
    /// The date swells as the sun passes.
    let pop: Double
    /// Seconds into the step on show, or nil for a still picture.
    let elapsed: Double?

    @Environment(\.typeface) private var typeface

    var body: some View {
        let size = device.screen
        ZStack(alignment: .topLeading) {
            Color.clear
            if device.isPhone { phone } else { wide }
            if device.isSoon { soon }
            if isOn, !device.isSoon { steps.transition(.opacity) }
        }
        .frame(width: size.width, height: size.height)
        .foregroundStyle(.white)
    }

    private func bigDate(_ size: Double, _ small: Double) -> some View {
        VStack(spacing: 0) {
            Text(date.day).type(size, .bold, line: size)
            Text(date.month).type(small, .semibold, line: small + 3)
        }
        .fixedSize()
        .shadow(color: Color(hex: 0x0A1024, opacity: 0.5), radius: 7, y: 2)
        .scaleEffect(pop)
    }

    @ViewBuilder private var phone: some View {
        Capsule()
            .fill(Color(hex: 0x0A0F22))
            .frame(width: device == .iphone ? 38 : 9, height: device == .iphone ? 11 : 9)
            .offset(x: device == .iphone ? 47 : 61.5, y: 7)
        bigDate(58, 17)
            .frame(width: 132)
            .offset(y: 40)
        Canvas { context, _ in
            context.fill(
                Path(roundedRect: CGRect(x: 56, y: 7, width: 20, height: 3), cornerRadius: 1.5),
                with: .color(colors.grab))
            drawMonth(context, x: 18, y: 25, gap: CGSize(width: 16, height: 15), radius: 3.6, weeks: 5)
        }
        .frame(width: 132, height: 96)
        .background(colors.page.background, in: .rect(topLeadingRadius: 18, topTrailingRadius: 18))
        .offset(y: 168)
    }

    @ViewBuilder private var wide: some View {
        let isMac = device == .mac
        bigDate(62, 19).offset(x: 26, y: 46)
        Canvas { context, _ in
            context.fill(
                Path(roundedRect: CGRect(x: 12, y: 12, width: 44, height: 7), cornerRadius: 3.5),
                with: .color(colors.page.accent))
            drawMonth(context, x: 16, y: 36, gap: CGSize(width: 15, height: 14), radius: 3.2, weeks: 6)
        }
        .frame(width: 122, height: 116)
        .background(colors.page.background, in: .rect(cornerRadius: isMac ? 12 : 14))
        .shadow(color: Color(hex: 0x0A1024, opacity: 0.28), radius: 12, y: 8).offset(
            x: 280 - (isMac ? 10 : 14) - 122, y: isMac ? 25 : 32)
        if device != .web {
            let isBelow = device == .windows
            let height = isBelow ? 20.0 : 18
            Text(isMac ? date.dayAndMonth : "")
                .type(11, .semibold, line: height)
                .padding(.horizontal, 10)
                .frame(width: 280, height: height, alignment: .trailing)
                .background(Color(hex: 0x0A1024, opacity: isMac ? 0.34 : 0.5))
                .offset(y: isBelow ? 176 - height : 0)
        }
    }

    /// Dots for the days, Saturdays red, today larger.
    private func drawMonth(_ context: GraphicsContext, x: Double, y: Double, gap: CGSize, radius: Double, weeks: Int) {
        // A month of six weeks starts a row late when today would fall off.
        let skipped = max(0, (date.first + date.today - 1) / 7 - (weeks - 1))
        for index in 0..<date.length {
            let cell = date.first + index
            let week = cell / 7 - skipped
            guard week >= 0, week < weeks else { continue }
            let isToday = index == date.today - 1
            let r = isToday ? radius * 2.1 : radius
            let dot = CGRect(
                x: x + Double(cell % 7) * gap.width - r, y: y + Double(week) * gap.height - r, width: 2 * r,
                height: 2 * r)
            let color = isToday ? colors.today : cell % 7 == 6 ? colors.page.red : colors.grab
            context.fill(Path(ellipseIn: dot), with: .color(color))
        }
    }

    private var soon: some View {
        let size = isOn ? 24.0 : 44
        return ZStack {
            Color(hex: 0x0C122A, opacity: 0.9)
            Text(language("बन्दैछ", "Soon"))
                .type(size, .semibold)
                .padding(EdgeInsets(top: 7, leading: 18, bottom: 4, trailing: 18))
                .overlay {
                    Capsule()
                        .strokeBorder(.white.opacity(0.6), style: StrokeStyle(lineWidth: 2, dash: [6, 4]))
                }
        }
    }

    // MARK: The install steps

    /// The third step is the calendar itself, so nothing covers it.
    private var steps: some View {
        ZStack {
            first.frame(width: device.screen.width, height: device.screen.height).background(
                device.isPhone ? Color(hex: 0x0B1022) : colors.page.background
            )
            .opacity(step == 0 ? 1 : 0)
            if device != .web {
                second.frame(width: device.screen.width, height: device.screen.height).background(
                    colors.page.background
                )
                .foregroundStyle(colors.page.ink)
                .opacity(step == 1 ? 1 : 0)
            } else if step == 2 {
                dock
            }
        }
        .animation(.easeInOut(duration: 0.4), value: step)
    }

    @ViewBuilder private var first: some View {
        if device.isPhone {
            camera
        } else if device == .mac {
            VStack(spacing: 12) {
                icon(62)
                codeMark.frame(width: 104, height: 30).background(colors.page.accent, in: .capsule)
            }
        } else {
            VStack(spacing: 16) {
                icon(56)
                soonPill
            }
            .foregroundStyle(colors.page.ink)
        }
    }

    private var soonPill: some View {
        Text(language("बन्दैछ", "Soon"))
            .type(16, .semibold)
            .padding(EdgeInsets(top: 5, leading: 14, bottom: 3, trailing: 14))
            .overlay {
                Capsule()
                    .strokeBorder(colors.grab, style: StrokeStyle(lineWidth: 2, dash: [5, 3]))
            }
    }

    private var camera: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 7)
                .fill(.white)
                .frame(width: 60, height: 60)
            QRCode().frame(width: 52, height: 52)
            LineIcon(
                "M2 20V9a7 7 0 0 1 7-7h11M64 2h11a7 7 0 0 1 7 7v11M82 64v11a7 7 0 0 1-7 7H64M20 82H9a7 7 0 0 1-7-7V64",
                box: 84, width: 3.5
            )
            .foregroundStyle(Color(hex: 0xFFD25E))
            // The line that reads the code goes up and down.
            Capsule()
                .fill(Color(hex: 0xFFD25E))
                .frame(width: 68, height: 2)
                .shadow(color: Color(hex: 0xFFD25E), radius: 5)
                .offset(y: elapsed.map { -26 * cos($0 * .pi / 1.3) } ?? 0)
        }
        .frame(width: 84, height: 84)
    }

    @ViewBuilder private var second: some View {
        if device == .mac {
            drag
        } else {
            VStack(spacing: 0) {
                icon(64)
                Text(language("पात्रो", "Patro"))
                    .type(18, .bold, line: 24)
                    .padding(.top, 10)
                if device == .android {
                    progress(width: 92, height: 28).padding(.top, 10)
                    codeMark.foregroundStyle(colors.page.mute).padding(.top, 22)
                } else {
                    soonPill.padding(.top, 14)
                }
            }
            .padding(.bottom, 24)
        }
    }

    /// The icon goes into the folder, then starts again.
    private var drag: some View {
        let turn = (elapsed ?? 0).truncatingRemainder(dividingBy: 3.6) / 2.8
        let travel = smooth((turn - 0.12) / 0.5)
        let sink = smooth((turn - 0.62) / 0.16)
        return ZStack(alignment: .topLeading) {
            Color.clear
            Path(svg: "M124 88h30M146 80l8 8-8 8").stroke(
                colors.grab, style: StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round))
            Path(svg: "M168 66a7 7 0 0 1 7-7h17l7 8h27a7 7 0 0 1 7 7v34a7 7 0 0 1-7 7h-51a7 7 0 0 1-7-7z")
                .fill(Color(hex: 0x5FA8EC))
            Path(svg: "M168 78h65v30a7 7 0 0 1-7 7h-51a7 7 0 0 1-7-7z").fill(Color(hex: 0x86C2F7))
            Path(svg: "M192 107l8.500-20 8.500 20M195 101h11").stroke(
                .white, style: StrokeStyle(lineWidth: 2.6, lineCap: .round, lineJoin: .round))
            icon(66)
                .scaleEffect(1 + 0.06 * travel - 0.71 * sink)
                .opacity(1 - sink)
                .offset(x: 50 + 118 * travel, y: 55)
        }
    }

    private var dock: some View {
        let t = elapsed.map { min(max(($0 - 0.3) / 0.9, 0), 1) } ?? 1
        let lift = t < 0.6 ? 44 - 51 * smooth(t / 0.6) : -7 + 7 * smooth((t - 0.6) / 0.4)
        return HStack(spacing: 7) {
            RoundedRectangle(cornerRadius: 7)
                .fill(Color(hex: 0xA9B8D6))
                .frame(width: 26, height: 26)
            RoundedRectangle(cornerRadius: 7)
                .fill(Color(hex: 0xC9B4D8))
                .frame(width: 26, height: 26)
            icon(26)
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 5)
        .background(.white.opacity(0.82), in: .rect(cornerRadius: 13))
        .offset(y: lift)
        .padding(.bottom, 6)
        .frame(width: 280, height: 176, alignment: .bottom)
    }

    private var codeMark: some View {
        LineIcon("M6 5 2 9l4 4M12 5l4 4-4 4", box: 18, width: 2.4).frame(width: 18, height: 18)
    }

    private func icon(_ size: Double) -> some View {
        Image(nsImage: NSApplication.shared.applicationIconImage)
            .resizable()
            .frame(width: size, height: size)
    }

    private func progress(width: Double, height: Double) -> some View {
        let done = elapsed.map { smooth(($0 - 0.3) / 2.4) } ?? 0.7
        return Capsule()
            .fill(colors.page.selected)
            .overlay(alignment: .leading) {
                Rectangle()
                    .fill(colors.page.accent)
                    .scaleEffect(x: done, anchor: .leading)
            }
            .frame(width: width, height: height)
            .clipShape(.capsule)
    }

    private func smooth(_ t: Double) -> Double {
        let t = min(max(t, 0), 1)
        return t * t * (3 - 2 * t)
    }
}

/// The link to the source, for a phone's camera. Drawn as squares, so it stays sharp at any size.
struct QRCode: View {
    /// Dark squares in a box `side` wide.
    static let code = draw(Links.source)

    static func draw(_ link: URL) -> (path: Path, side: Int) {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(link.absoluteString.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage,
            let image = CIContext()
                .createCGImage(output, from: output.extent)
        else {
            return (Path(), 1)
        }
        let side = image.width
        var pixels = [UInt8](repeating: 255, count: side * side)
        pixels.withUnsafeMutableBytes { bytes in
            let context = CGContext(
                data: bytes.baseAddress, width: side, height: side, bitsPerComponent: 8, bytesPerRow: side,
                space: CGColorSpaceCreateDeviceGray(), bitmapInfo: CGImageAlphaInfo.none.rawValue)
            context?.draw(image, in: CGRect(x: 0, y: 0, width: side, height: side))
        }
        var path = Path()
        for (index, pixel) in pixels.enumerated() where pixel < 128 {
            path.addRect(CGRect(x: index % side, y: index / side, width: 1, height: 1))
        }
        return (path, side)
    }

    var body: some View {
        Canvas { context, size in
            context.scaleBy(x: size.width / Double(Self.code.side), y: size.height / Double(Self.code.side))
            context.fill(Self.code.path, with: .color(Color(hex: 0x101B40)))
        }
    }
}
