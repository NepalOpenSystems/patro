import PatroUI
import SwiftUI

/// The settings window's colours. Names follow the design.
struct SettingsPalette {
    let background: Color
    let box: Color
    let edge: Color
    let ink: Color
    let mute: Color
    let line: Color
    let well: Color
    let thumb: Color
    let off: Color
    let red: Color
    let gold: Color
    let pick: Color

    static let light = SettingsPalette(
        background: Color(hex: 0xF3F5FA), box: .white, edge: Color(hex: 0x16213E, opacity: 0.08),
        ink: Color(hex: 0x16213E), mute: Color(hex: 0x56617F), line: Color(hex: 0xE3E8F1), well: Color(hex: 0xE2E7F1),
        thumb: .white, off: Color(hex: 0xB4BDD0), red: .simrik, gold: Color(hex: 0x8A5A00), pick: Color(hex: 0xEFF4FB))

    static let dark = SettingsPalette(
        background: Color(hex: 0x16203F), box: Color(hex: 0x1F2B52), edge: .white.opacity(0.07),
        ink: Color(hex: 0xEEF2FB), mute: Color(hex: 0xA9B4D2), line: .white.opacity(0.1), well: .white.opacity(0.1),
        thumb: Color(hex: 0x46568A), off: Color(hex: 0x4C5988), red: Color(hex: 0xFF8A92), gold: Color(hex: 0xFFD25E),
        pick: .white.opacity(0.07))
}

extension EnvironmentValues {
    @Entry var settingsPalette = SettingsPalette.light
}

/// A rounded box of rows with a line between each two.
struct SettingsBox<Content: View>: View {
    @Environment(\.settingsPalette) private var palette
    @ViewBuilder let content: Content

    var body: some View {
        VStack(spacing: 0) {
            Group(subviews: content) { rows in
                ForEach(rows) { row in
                    if row.id != rows.first?.id { palette.line.frame(height: 1) }
                    row
                }
            }
        }
        .background(palette.box)
        .clipShape(.rect(cornerRadius: 12))
        .overlay { RoundedRectangle(cornerRadius: 12).inset(by: -0.5).stroke(palette.edge) }
    }
}

struct SettingsRow<Control: View>: View {
    @Environment(\.settingsPalette) private var palette
    let title: String
    var note: String?
    @ViewBuilder let control: Control

    var body: some View {
        HStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 0) {
                Text(title).type(16, .medium, line: 20)
                if let note { Text(note).type(13.5, line: 17).foregroundStyle(palette.mute) }
            }
            .padding(.top, 3)
            Spacer(minLength: 0)
            control
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 7)
        .frame(minHeight: 50)
    }
}

/// One choice out of a few, with a thumb that slides between them.
struct SegmentedChoice<Value: Hashable>: View {
    struct Option {
        let value: Value
        let label: String
        var typeface: Typeface?
    }

    @Environment(\.settingsPalette) private var palette
    @Environment(\.typeface) private var typeface
    let title: String
    let width: Double
    let options: [Option]
    @Binding var selection: Value

    var body: some View {
        let step = (width - 4) / Double(options.count)
        let index = options.firstIndex { $0.value == selection } ?? 0
        ZStack(alignment: .leading) {
            RoundedRectangle(cornerRadius: 7).fill(palette.thumb)
                .shadow(color: Color(hex: 0x080E28, opacity: 0.22), radius: 1.5, y: 1)
                .frame(width: step, height: 26)
                .offset(x: Double(index) * step)
                .animation(.spring(duration: 0.28, bounce: 0.2), value: index)
            HStack(spacing: 0) {
                ForEach(Array(options.enumerated()), id: \.offset) { i, option in
                    Button {
                        selection = option.value
                    } label: {
                        Text(option.label).type(14, i == index ? .bold : .medium)
                            .environment(\.typeface, option.typeface ?? typeface)
                            .minimumScaleFactor(0.8)
                            .padding(.top, 3)
                            .padding(.horizontal, 6)
                            .frame(width: step, height: 26)
                            .contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(i == index ? .isSelected : [])
                }
            }
        }
        .padding(2)
        .frame(width: width, height: 30)
        .background(palette.well, in: .rect(cornerRadius: 9))
        .accessibilityElement(children: .contain)
        .accessibilityLabel(title)
    }
}

struct PatroSwitchStyle: ToggleStyle {
    @Environment(\.settingsPalette) private var palette

    func makeBody(configuration: Configuration) -> some View {
        Button {
            configuration.isOn.toggle()
        } label: {
            Capsule().fill(configuration.isOn ? .simrik : palette.off)
                .frame(width: 42, height: 25)
                .overlay(alignment: .leading) {
                    Circle().fill(.white)
                        .shadow(color: Color(hex: 0x080E28, opacity: 0.3), radius: 1.5, y: 1)
                        .frame(width: 20, height: 20)
                        .offset(x: configuration.isOn ? 19.5 : 2.5)
                }
                .animation(.spring(duration: 0.26, bounce: 0.2), value: configuration.isOn)
        }
        .buttonStyle(.plain)
        .accessibilityRepresentation { Toggle(isOn: configuration.$isOn) { configuration.label } }
    }
}

struct SwitchRow: View {
    let title: String
    var note: String?
    @Binding var isOn: Bool

    var body: some View {
        SettingsRow(title: title, note: note) {
            Toggle(title, isOn: $isOn).toggleStyle(PatroSwitchStyle())
        }
    }
}
