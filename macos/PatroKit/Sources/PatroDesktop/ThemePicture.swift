import AppKit
import ImageIO
import PatroCalendar
import UniformTypeIdentifiers

/// A picture made ready for a theme: small enough to keep and sync, and without the place or camera it came from.
struct ThemePicture: Sendable {
    static let maxSide = 1200
    static let maxBytes = 700_000

    let image: CGImage
    let data: Data
    /// It has see-through parts, so it stands on its own rather than filling the sky.
    let isCutOut: Bool

    var aspect: Double { Double(image.width) / Double(image.height) }

    /// Nil when the data is not a picture.
    init?(_ data: Data) {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil),
            let image = CGImageSourceCreateThumbnailAtIndex(
                source, 0,
                [
                    kCGImageSourceCreateThumbnailFromImageAlways: true,
                    kCGImageSourceThumbnailMaxPixelSize: Self.maxSide,
                    // Turns photos the right way up.
                    kCGImageSourceCreateThumbnailWithTransform: true,
                ] as CFDictionary)
        else { return nil }
        self.init(image)
    }

    /// A drawing, sharp at the largest size.
    init?(drawing: NSImage) {
        let scale = Double(Self.maxSide) / max(drawing.size.width, drawing.size.height)
        let size = CGSize(width: drawing.size.width * scale, height: drawing.size.height * scale)
        guard
            let context = Self.canvas(size),
            let image = {
                NSGraphicsContext.saveGraphicsState()
                defer { NSGraphicsContext.restoreGraphicsState() }
                NSGraphicsContext.current = NSGraphicsContext(cgContext: context, flipped: false)
                drawing.draw(in: CGRect(origin: .zero, size: size))
                return context.makeImage()
            }()
        else { return nil }
        self.init(image)
    }

    /// Whether a file from the account is what it should be. It is checked before it is opened as a picture.
    static func isAcceptable(_ data: Data) -> Bool {
        guard data.count <= maxBytes, let source = CGImageSourceCreateWithData(data as CFData, nil),
            let type = (CGImageSourceGetType(source) as String?).flatMap(UTType.init),
            [.jpeg, .png, .webP].contains(type),
            let info = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any],
            let width = info[kCGImagePropertyPixelWidth] as? Int, let height = info[kCGImagePropertyPixelHeight] as? Int
        else { return false }
        return (1...maxSide).contains(width) && (1...maxSide).contains(height)
    }

    private init?(_ image: CGImage) {
        isCutOut = Self.isCutOut(image)
        var image = image
        while true {
            guard let data = Self.encode(image, as: isCutOut ? .png : .jpeg) else { return nil }
            if data.count <= Self.maxBytes {
                self.image = image
                self.data = data
                return
            }
            let size = CGSize(
                width: (Double(image.width) * 0.8).rounded(), height: (Double(image.height) * 0.8).rounded())
            guard size.width > 40, size.height > 40, let context = Self.canvas(size) else { return nil }
            context.interpolationQuality = .high
            context.draw(image, in: CGRect(origin: .zero, size: size))
            guard let smaller = context.makeImage() else { return nil }
            image = smaller
        }
    }

    private static func canvas(_ size: CGSize) -> CGContext? {
        guard let space = CGColorSpace(name: CGColorSpace.sRGB) else { return nil }
        return CGContext(
            data: nil, width: Int(size.width), height: Int(size.height), bitsPerComponent: 8, bytesPerRow: 0,
            space: space, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)
    }

    private static func encode(_ image: CGImage, as type: UTType) -> Data? {
        let data = NSMutableData()
        guard
            let destination = CGImageDestinationCreateWithData(
                data as CFMutableData, type.identifier as CFString, 1, nil)
        else { return nil }
        CGImageDestinationAddImage(
            destination, image, [kCGImageDestinationLossyCompressionQuality: 0.86] as CFDictionary)
        return CGImageDestinationFinalize(destination) ? data as Data : nil
    }

    /// The colours of a small copy, four bytes each.
    private static func sample(_ image: CGImage) -> [SIMD4<Double>] {
        let side = 48
        guard let context = canvas(CGSize(width: side, height: side)) else { return [] }
        context.draw(image, in: CGRect(x: 0, y: 0, width: side, height: side))
        guard let bytes = context.data?.assumingMemoryBound(to: UInt8.self) else { return [] }
        let row = context.bytesPerRow
        return (0..<side * side).map { i in
            let at = i / side * row + i % side * 4
            return SIMD4(Double(bytes[at]), Double(bytes[at + 1]), Double(bytes[at + 2]), Double(bytes[at + 3])) / 255
        }
    }

    private static func isCutOut(_ image: CGImage) -> Bool {
        let pixels = sample(image)
        return pixels.count { $0.w < 0.16 } * 100 > pixels.count * 3
    }

    /// The strongest colours of the picture, as hues at least 30 degrees apart.
    var hues: [Double] { Self.hues(image) }

    static func hues(_ image: CGImage) -> [Double] {
        var weights = [Double](repeating: 0, count: 24)
        for pixel in sample(image) where pixel.w > 0.5 {
            let (r, g, b) = (pixel.x / pixel.w, pixel.y / pixel.w, pixel.z / pixel.w)
            let (high, low) = (max(r, g, b), min(r, g, b))
            let range = high - low
            // Greys have no hue worth using.
            guard range >= 0.12 else { continue }
            let sector =
                high == r
                ? ((g - b) / range).truncatingRemainder(dividingBy: 6)
                : high == g ? (b - r) / range + 2 : (r - g) / range + 4
            let hue = (sector * 60 + 360).truncatingRemainder(dividingBy: 360)
            weights[Int(hue / 15) % 24] += range
        }
        var hues: [Double] = []
        for bin in weights.indices.sorted(by: { weights[$0] > weights[$1] }) where weights[bin] > 0 && hues.count < 3 {
            let hue = Double(bin) * 15 + 7
            func gap(_ other: Double) -> Double { min(abs(hue - other), 360 - abs(hue - other)) }
            if hues.allSatisfy({ gap($0) >= 30 }) { hues.append(hue) }
        }
        return hues
    }
}
