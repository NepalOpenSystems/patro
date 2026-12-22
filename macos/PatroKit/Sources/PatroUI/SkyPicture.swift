import PatroCalendar
import SwiftUI

/// One moment of the sky. Moving `minute` or `moon` inside an animation redraws every frame between.
@Animatable
struct SkyPicture: View {
    var minute: Double
    var moon: MoonPose
    /// How far the scenery and its colours have faded in from `oldLook`.
    var arrival: Double
    @AnimatableIgnored var day: SkyDay
    /// The minute right now in the place, or nil when another day is shown.
    @AnimatableIgnored var now: Double?
    @AnimatableIgnored var look: SkyLook
    @AnimatableIgnored var oldLook: SkyLook
    @AnimatableIgnored var language: Language
    @AnimatableIgnored var typeface: Typeface
    @AnimatableIgnored var style: SkyStyle
    @AnimatableIgnored var isLive: Bool
    @AnimatableIgnored var bounce: MoonBounce

    private var colors: SkyColors {
        let colors = SkyColors(day.sun, minute: minute, tones: look.theme.colors?.sky)
        guard arrival < 1, oldLook.theme.colors != look.theme.colors else { return colors }
        return SkyColors(day.sun, minute: minute, tones: oldLook.theme.colors?.sky).mix(colors, arrival)
    }

    var body: some View {
        let colors = colors
        // A picture may stand in front of the moon. Nothing else ever does.
        let art = style.isFlat || style.isCalm || look.theme.picture == nil ? nil : look.theme.art
        GeometryReader { proxy in
            let frame = SkyFrame(size: proxy.size, crop: style.crop)
            Canvas { context, _ in
                context.concatenate(frame.transform)
                drawSky(context, colors)
                drawBack(context, colors)
                if art == nil {
                    drawFront(context, colors)
                    drawGlow(context, colors)
                }
            }
            if moon.opacity > 0.02, moon.y < 345 {
                MoonView(moon: moon, colors: colors, isFlat: style.isFlat, isLive: isLive, bounce: bounce)
                    .scaleEffect(frame.scale)
                    .position(frame.point(CGPoint(x: moon.x, y: moon.y)))
            }
            if let art {
                Canvas { context, _ in
                    context.concatenate(frame.transform)
                    if !art.isInFront { drawArt(context, art, colors) }
                    drawFront(context, colors)
                    if art.isInFront {
                        drawArt(context, art, colors)
                        if !style.isQuiet { drawVeil(context, colors) }
                    }
                    drawGlow(context, colors)
                }
            }
            if style.showsPath {
                Canvas { context, _ in
                    context.concatenate(frame.transform)
                    drawPath(context, colors)
                    if style.showsLabels { drawLabels(context, colors) }
                }
                sun(frame, colors)
            }
        }
        .accessibilityHidden(true)
    }

    // MARK: Sky and land

    private var low: (SkyColors) -> RGB {
        { colors in style.isCalm ? colors.top.mix(colors.low, 0.34 + 0.66 * colors.stars) : colors.low }
    }

    private func drawSky(_ context: GraphicsContext, _ colors: SkyColors) {
        guard !style.isFlat else { return }
        let top = style.isQuiet || style.isCalm ? style.crop.minY : 0
        // Wide enough for any crop, and a little above it for shapes that show more.
        let sky = CGRect(x: -400, y: top - 200, width: 1190, height: 524 - top)
        context.fill(
            Path(sky),
            with: .linearGradient(
                Gradient(stops: [
                    .init(color: Color(colors.top), location: 0.3), .init(color: Color(low(colors)), location: 1),
                ]), startPoint: CGPoint(x: 0, y: top), endPoint: CGPoint(x: 0, y: 324)))

        // Text sits on a calm sky, where stars look like specks on the letters.
        let strength = style.isCalm ? 0 : colors.stars * (moon.isSeen ? 1 - 0.45 * moon.lit : 1)
        guard strength > 0 else { return }
        let ceiling = min(0, style.crop.minY)
        var stars = Path()
        for star in Scenery.stars {
            let (x, y, r) = (star.x * 390, star.y * (250 - ceiling) + ceiling, 0.5 + star.r * 0.9)
            // No star shows this close to the moon, not even through its unlit part.
            if moon.opacity > 0.3, hypot(x - moon.x, y - moon.y) <= 24 { continue }
            stars.addEllipse(in: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r))
        }
        context.fill(stars, with: .color(.white.opacity(strength)))
    }

    /// Far hills and mountains, up to where a picture would stand.
    private func drawBack(_ context: GraphicsContext, _ colors: SkyColors) {
        if arrival < 1 { drawFar(context, colors, oldLook.scene, 1) }
        drawFar(context, colors, look.scene, arrival)
    }

    private func drawFront(_ context: GraphicsContext, _ colors: SkyColors) {
        let scene = look.scene
        var hill = context
        // See-through shapes must not overlap, or a seam shows.
        if style.isFlat { hill.clip(to: Path(CGRect(x: -400, y: 0, width: 1190, height: Scenery.horizon))) }
        hill.opacity = (scene.hasHill ? arrival : 0) + (oldLook.scene.hasHill ? 1 - arrival : 0)
        if hill.opacity > 0 {
            hill.fill(
                Scenery.hill,
                with: .color(style.isFlat ? .white.opacity(0.11) : Color(colors.land.mix(low(colors), 0.32))))
        }
        let ground = Path(CGRect(x: -400, y: Scenery.horizon, width: 1190, height: 700))
        guard !style.isFlat else {
            var context = context
            context.opacity = 0.19
            return context.drawLayer { layer in
                layer.fill(ground, with: .color(.white))
                drawTown(layer, scene, colors, .white, 1)
            }
        }
        let land = Color(colors.land)
        context.fill(ground, with: .color(land))
        if arrival < 1 { drawTown(context, oldLook.scene, colors, land, 1 - arrival) }
        drawTown(context, scene, colors, land, arrival)
    }

    private func drawFar(
        _ context: GraphicsContext, _ colors: SkyColors, _ scene: Landscape, _ opacity: Double
    ) {
        var context = context
        context.opacity = opacity
        let low = low(colors)
        if case .drawn(let theme) = scene {
            return draw(ThemeScenery.layers(theme, colors).back, of: theme, context)
        }
        guard scene.hasMountains else {
            let hills = style.isFlat ? Color.white.opacity(0.11) : Color(low.mix(colors.top, 0.3))
            context.fill(Scenery.farHills, with: .color(hills))
            return
        }
        if style.isFlat { return context.fill(Scenery.mountains, with: .color(.white.opacity(0.14))) }
        if style.isCalm { return }
        let moonlit = RGB(0x5F70A6).mix(RGB(0xA9B8E4), moon.isSeen ? moon.lit : 0)
        let snow = low.mix(colors.stars > 0.5 ? moonlit : RGB(0xFFFFFF), 0.6)
        context.fill(Scenery.mountains, with: .color(Color(snow)))
        context.fill(Scenery.snowShade, with: .color(Color(low.mix(colors.top, 0.4), opacity: 0.7)))
    }

    private func draw(
        _ layers: [ThemeScenery.Layer], of theme: DrawnTheme, _ context: GraphicsContext
    ) {
        let scenery = ThemeScenery.of(theme, wide: style.crop.minX < 0 || style.crop.maxX > 390)
        for layer in layers {
            context.fill(scenery[layer.part], with: .color(Color(layer.color, opacity: layer.opacity)))
        }
    }

    /// A picture dims with the sky at night.
    private func drawArt(_ context: GraphicsContext, _ art: ThemeArt, _ colors: SkyColors) {
        guard let picture = look.theme.picture else { return }
        let box = CGRect(x: art.x - art.width / 2, y: art.y - art.height / 2, width: art.width, height: art.height)
        var context = context
        context.opacity = arrival
        if art.isSoft {
            context.clipToLayer { mask in
                mask.fill(
                    Path(box),
                    with: .linearGradient(
                        Gradient(colors: [.clear, .black]), startPoint: box.origin,
                        endPoint: CGPoint(x: box.minX, y: box.minY + box.height * 0.45)))
            }
            // A photo as wide as the sky needs no soft sides.
            if art.width < 388 {
                context.clipToLayer { mask in
                    mask.fill(
                        Path(box),
                        with: .linearGradient(
                            Gradient(stops: [
                                .init(color: .clear, location: 0), .init(color: .black, location: 0.12),
                                .init(color: .black, location: 0.88), .init(color: .clear, location: 1),
                            ]), startPoint: box.origin, endPoint: CGPoint(x: box.maxX, y: box.minY)))
                }
            }
        }
        if colors.stars > 0 {
            context.addFilter(.saturation(1 - 0.25 * colors.stars))
            context.addFilter(.colorMultiply(Color(white: 1 - 0.5 * colors.stars)))
        }
        context.draw(picture, in: box)
    }

    /// Keeps the sunrise and sunset times readable over a picture.
    private func drawVeil(_ context: GraphicsContext, _ colors: SkyColors) {
        let land = colors.land
        context.fill(
            Path(CGRect(x: -400, y: 316, width: 1190, height: 140)),
            with: .linearGradient(
                Gradient(stops: [
                    .init(color: Color(land, opacity: 0), location: 0),
                    .init(color: Color(land, opacity: 0.66), location: 0.24),
                    .init(color: Color(land, opacity: 0.8), location: 1),
                ]), startPoint: CGPoint(x: 0, y: 316), endPoint: CGPoint(x: 0, y: 456)))
    }

    private func drawTown(
        _ context: GraphicsContext, _ scene: Landscape, _ colors: SkyColors, _ land: Color, _ opacity: Double
    ) {
        guard !style.isSmall else { return }
        var context = context
        context.opacity = opacity
        let skyline: Skyline
        switch scene {
        case .plain: return
        case .drawn(let theme): return draw(ThemeScenery.layers(theme, colors).front, of: theme, context)
        case .town(let town): skyline = town
        }
        switch skyline {
        case .kathmandu: context.fill(Scenery.kathmandu, with: .color(land))
        case .sydney:
            context.fill(Scenery.bridge, with: .color(land))
            context.stroke(Scenery.cables, with: .color(land), lineWidth: 1.6)
            context.fill(Scenery.shells, with: .color(land))
        case .gulf: context.fill(Scenery.gulf, with: .color(land))
        case .city: context.fill(Scenery.city, with: .color(land))
        }
    }

    private func drawGlow(_ context: GraphicsContext, _ colors: SkyColors) {
        let strength = moon.opacity * moon.lit * colors.stars
        guard strength > 0.01, !style.isFlat else { return }
        let glow = Color(hex: 0xFFF1C4)
        let centre = CGPoint(x: moon.x, y: moon.y)
        var context = context
        context.opacity = strength
        context.fill(
            Path(ellipseIn: CGRect(x: moon.x - 84, y: moon.y - 84, width: 168, height: 168)),
            with: .radialGradient(
                Gradient(stops: [
                    .init(color: glow.opacity(0.38), location: 0.2), .init(color: glow.opacity(0.16), location: 0.5),
                    .init(color: glow.opacity(0), location: 1),
                ]), center: centre, startRadius: 0, endRadius: 84))
    }

    // MARK: The day's path

    private var gold: Color { style.isFlat ? .white : Color(hex: 0xFFD25E) }

    private func drawPath(_ context: GraphicsContext, _ colors: SkyColors) {
        let night = colors.stars
        let (rise, set) = (day.sun.rise, day.sun.set)
        var masked = context
        if moon.opacity > 0.5 {
            // The line passes behind the moon.
            let turn = CGAffineTransform(translationX: moon.x, y: moon.y)
                .rotated(by: MoonPose.degrees(moon.face) * .pi / 180)
            let hole = Path(moon: min(max(moon.elongation, 0.5), 179.9), radius: MoonShape.radius + 3)
            masked.clip(to: hole.applying(turn), options: .inverse)
        }
        let dots =
            style.isFlat
            ? Color.white : Color(night > 0.3 ? RGB(0xA9B7E6) : colors.top.mix(RGB(0xFFFFFF), 0.12))
        masked.stroke(
            day.arc(from: rise, to: set), with: .color(dots.opacity(1 - 0.68 * night)),
            style: StrokeStyle(lineWidth: 3, lineCap: .round, dash: [0.1, 7]))
        masked.stroke(
            day.arc(from: rise, to: min(max(minute, rise), set)), with: .color(gold.opacity(1 - 0.75 * night)),
            style: StrokeStyle(lineWidth: 3, lineCap: .round))
        if !style.isQuiet {
            context.stroke(day.arc(from: 0, to: rise), with: .color(.white.opacity(0.3)), lineWidth: 1.5)
            context.stroke(day.arc(from: set, to: 1440), with: .color(.white.opacity(0.3)), lineWidth: 1.5)
        }
        if let now, abs(now - minute) > 6 { drawGhost(context, colors, now) }
    }

    /// Marks the time right now while the sun is somewhere else.
    private func drawGhost(_ context: GraphicsContext, _ colors: SkyColors, _ now: Double) {
        let at = day.point(now)
        let ring = Path(ellipseIn: CGRect(x: at.x - 9, y: at.y - 9, width: 18, height: 18))
        context.fill(ring, with: .color(.white.opacity(0.22)))
        context.stroke(ring, with: .color(.white), style: StrokeStyle(lineWidth: 2, dash: [3.5, 3.57]))
        let below = abs(at.x - SkyDay.x(minute)) < 100
        let text = (language == .nepali ? "अहिले " : "Now ") + Names.clock(now, language)
        let place = CGPoint(x: min(max(at.x, 56), 334), y: at.y + (below ? 27 : -17))
        var shaded = context
        shaded.addFilter(.shadow(color: Color(colors.land, opacity: 0.6), radius: 1.5))
        label(shaded, text, 13.5, .semibold, baseline: place, anchor: 0.5)
    }

    private func drawLabels(_ context: GraphicsContext, _ colors: SkyColors) {
        let nepali = language == .nepali
        let sides = [
            (day.sun.rise, nepali ? "सूर्योदय" : "Sunrise", 0.0), (day.sun.set, nepali ? "सूर्यास्त" : "Sunset", 1.0),
        ]
        for (minute, name, anchor) in sides {
            let x = SkyDay.x(minute)
            context.fill(Path(ellipseIn: CGRect(x: x - 4, y: 318, width: 8, height: 8)), with: .color(.white))
            let edge = anchor == 0 ? x + 6 : x - 6
            label(
                context, Names.clock(minute, language), 15, .semibold, baseline: CGPoint(x: edge, y: 355),
                anchor: anchor)
            label(context, name, 13, .regular, baseline: CGPoint(x: edge, y: 372), anchor: anchor, opacity: 0.85)
        }
    }

    private func label(
        _ context: GraphicsContext, _ text: String, _ size: Double, _ weight: Typeface.Weight, baseline: CGPoint,
        anchor: Double, opacity: Double = 1
    ) {
        let text = context.resolve(
            Text(text).font(typeface.font(size, weight)).foregroundStyle(.white.opacity(opacity)))
        let box = text.measure(in: CGSize(width: 400, height: 100))
        let origin = CGPoint(x: baseline.x - box.width * anchor, y: baseline.y - text.firstBaseline(in: box))
        context.draw(text, in: CGRect(origin: origin, size: box))
    }

    // MARK: The sun

    @ViewBuilder
    private func sun(_ frame: SkyFrame, _ colors: SkyColors) -> some View {
        let at = day.point(minute)
        let isDay = minute >= day.sun.rise && minute <= day.sun.set
        if isDay {
            Group {
                if isLive {
                    Breath().frame(width: 60, height: 60)
                } else {
                    Circle().fill(gold.opacity(0.28)).frame(width: 44, height: 44)
                }
                Circle()
                    .fill(style.isFlat ? .white : Color(hex: 0xFFC93C))
                    .strokeBorder(Color(hex: 0xFFF3C9), lineWidth: 2)
                    .frame(width: 28, height: 28)
            }
            .scaleEffect(frame.scale)
            .position(frame.point(at))
        } else if !style.isQuiet {
            Circle()
                .fill(Color(colors.land))
                .strokeBorder(gold, lineWidth: 2.5)
                .frame(width: 20.5, height: 20.5)
                .scaleEffect(frame.scale)
                .position(frame.point(at))
        }
        if style.showsPill {
            Text(Names.clock(minute, language))
                .font(typeface.font(16, .bold))
                .foregroundStyle(Color(hex: 0x16213E))
                .padding(.top, 3)
                .frame(width: 100, height: 30)
                .background(.white, in: .capsule)
                .scaleEffect(frame.scale)
                .position(frame.point(pill(at)))
        }
    }
}

extension SkyPicture {
    /// The time stands over the sun, or slides round to its left when the sun is too high for that.
    private func pill(_ sun: CGPoint) -> CGPoint {
        let y = max(sun.y - 40, style.pillTop + 15)
        let climb = min(max((sun.y - y) / 40, 0), 1)
        let aside = (1 - climb * climb).squareRoot() * 82
        return CGPoint(x: min(max(sun.x - aside, 58), 332), y: y)
    }
}

/// Fits the crop to a view the way the design does: fill it, centred, held to the bottom.
struct SkyFrame {
    let scale: Double
    let origin: CGPoint

    init(size: CGSize, crop: CGRect) {
        scale = max(size.width / crop.width, size.height / crop.height)
        origin = CGPoint(
            x: (size.width - crop.width * scale) / 2 - crop.minX * scale, y: size.height - crop.maxY * scale)
    }

    var transform: CGAffineTransform {
        CGAffineTransform(a: scale, b: 0, c: 0, d: scale, tx: origin.x, ty: origin.y)
    }

    func point(_ p: CGPoint) -> CGPoint { p.applying(transform) }
}
