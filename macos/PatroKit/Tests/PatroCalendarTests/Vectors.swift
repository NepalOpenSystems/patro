import Foundation

@testable import PatroCalendar

let degrees = 1e-6
let minutes = 1e-4

/// The shared test vectors written by core/reference/generate-vectors.mjs.
enum Vectors {
    private static let folder = URL(filePath: #filePath).appending(path: "../../../../../core/test-vectors")
        .standardized

    static func file(_ name: String) throws -> [String: Any] {
        let json = try JSONSerialization.jsonObject(with: Data(contentsOf: folder.appending(path: name)))
        guard let object = json as? [String: Any] else { throw CocoaError(.fileReadCorruptFile) }
        return object
    }

    static func rows(_ name: String, _ section: String) throws -> [Row] {
        guard let rows = try file(name)[section] as? [[Any]], !rows.isEmpty else {
            throw CocoaError(.fileReadCorruptFile)
        }
        return rows.map(Row.init)
    }
}

struct Row {
    let cells: [Any]

    func double(_ i: Int) -> Double { (cells[i] as? NSNumber)?.doubleValue ?? .nan }
    func optional(_ i: Int) -> Double? { (cells[i] as? NSNumber)?.doubleValue }
    func int(_ i: Int) -> Int { (cells[i] as? NSNumber)?.intValue ?? .min }
    func string(_ i: Int) -> String { cells[i] as? String ?? "" }
    func row(_ i: Int) -> Row? { (cells[i] as? [Any]).map(Row.init) }
    func place(_ i: Int) -> Place? { Place.byID(string(i)) }
}

func near(_ a: Double?, _ b: Double?, _ tolerance: Double) -> Bool {
    switch (a, b) {
    case (nil, nil): true
    case (let a?, let b?): abs(a - b) <= tolerance
    default: false
    }
}
