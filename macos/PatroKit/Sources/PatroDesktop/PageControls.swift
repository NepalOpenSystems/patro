import PatroCalendar
import PatroUI
import SwiftUI

extension EnvironmentValues {
    @Entry var pagePalette = PagePalette.of(.light, .himal)
}

/// One choice out of a few, as wide as it can be, with a thumb that slides between them.
struct PageSegments<Value: Hashable>: View {
    struct Option {
        let value: Value
        let label: String
        /// Shown in place of the label.
        var icon: String?
    }

    let title: String
    let options: [Option]
    @Binding var selection: Value
    @Environment(\.pagePalette) private var palette
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Namespace private var thumb

    var body: some View {
        HStack(spacing: 0) {
            ForEach(options, id: \.value) { option in
                let isOn = option.value == selection
                Button {
                    selection = option.value
                } label: {
                    Group {
                        if let icon = option.icon {
                            LineIcon(icon, box: 24, width: 2).frame(width: 22, height: 22)
                        } else {
                            Text(option.label).type(16, .semibold).minimumScaleFactor(0.75).padding(.top, 4)
                        }
                    }
                    .foregroundStyle(isOn ? palette.ink : palette.mute)
                    .padding(.horizontal, 4)
                    .frame(maxWidth: .infinity)
                    .frame(height: 36)
                    .background {
                        if isOn {
                            RoundedRectangle(cornerRadius: 12).fill(palette.thumb)
                                .shadow(color: Color(hex: 0x0A1024, opacity: 0.12), radius: 2, y: 1)
                                .matchedGeometryEffect(id: 0, in: thumb)
                        }
                    }
                    .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(option.label)
                .accessibilityAddTraits(isOn ? .isSelected : [])
            }
        }
        .padding(4)
        .background(palette.bar, in: .rect(cornerRadius: 15))
        .animation(reduceMotion ? nil : .spring(duration: 0.34, bounce: 0.2), value: selection)
        .accessibilityElement(children: .contain)
        .accessibilityLabel(title)
    }
}

struct PageSlider: View {
    let title: String
    @Binding var value: Double
    let range: ClosedRange<Double>
    /// The track's colours, from left to right.
    let track: [Color]
    @Environment(\.pagePalette) private var palette

    var body: some View {
        GeometryReader { proxy in
            let room = proxy.size.width - 26
            let share = (value - range.lowerBound) / (range.upperBound - range.lowerBound)
            ZStack(alignment: .leading) {
                Capsule().fill(LinearGradient(colors: track, startPoint: .leading, endPoint: .trailing))
                    .frame(height: 8)
                Circle().fill(palette.accent)
                    .overlay { Circle().strokeBorder(.white, lineWidth: 3) }
                    .shadow(color: Color(hex: 0x0A1024, opacity: 0.35), radius: 3, y: 1)
                    .frame(width: 26, height: 26)
                    .offset(x: room * min(max(share, 0), 1))
            }
            .frame(maxHeight: .infinity)
            .contentShape(.rect)
            .gesture(
                DragGesture(minimumDistance: 0).onChanged { drag in
                    set(range.lowerBound + (drag.location.x - 13) / room * (range.upperBound - range.lowerBound))
                })
        }
        .frame(height: 44)
        .accessibilityElement()
        .accessibilityLabel(title)
        .accessibilityValue(Text(value, format: .number.precision(.fractionLength(0))))
        .accessibilityAdjustableAction { direction in
            let step = (range.upperBound - range.lowerBound) / 20
            set(value + (direction == .increment ? step : -step))
        }
    }

    private func set(_ new: Double) { value = min(max(new.rounded(), range.lowerBound), range.upperBound) }
}

struct PageSwitch: View {
    let title: String
    @Binding var isOn: Bool
    @Environment(\.pagePalette) private var palette

    var body: some View {
        Button {
            isOn.toggle()
        } label: {
            HStack(spacing: 6) {
                Text(title).type(15.5, .semibold).minimumScaleFactor(0.75).padding(.top, 3)
                Spacer(minLength: 0)
                Capsule().fill(isOn ? palette.accent : palette.off).frame(width: 44, height: 27)
                    .overlay(alignment: .leading) {
                        Circle().fill(.white).frame(width: 21, height: 21)
                            .shadow(color: Color(hex: 0x0A1024, opacity: 0.3), radius: 2, y: 1)
                            .offset(x: isOn ? 20 : 3)
                    }
                    .animation(.spring(duration: 0.3, bounce: 0.2), value: isOn)
            }
            .padding(.leading, 14)
            .padding(.trailing, 9)
            .frame(height: 48)
            .background(palette.bar, in: .rect(cornerRadius: 16))
        }
        .buttonStyle(.plain)
        .accessibilityRepresentation { Toggle(title, isOn: $isOn) }
    }
}
