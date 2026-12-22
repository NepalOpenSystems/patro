import Foundation

/// A field of a stored document, in the shape the server speaks.
public indirect enum Value: Hashable, Sendable {
    case string(String)
    case int(Int)
    case double(Double)
    case bool(Bool)
    case bytes(Data)
    case map([String: Value])
    /// Read by nothing here, such as times and lists.
    case other

    public var string: String? { if case .string(let value) = self { value } else { nil } }
    public var bool: Bool? { if case .bool(let value) = self { value } else { nil } }
    public var bytes: Data? { if case .bytes(let value) = self { value } else { nil } }
    public var map: [String: Value]? { if case .map(let value) = self { value } else { nil } }
    public var number: Double? {
        switch self {
        case .int(let value): Double(value)
        case .double(let value): value
        default: nil
        }
    }
}

extension Value: Codable {
    private enum Kind: String, CodingKey {
        case stringValue, integerValue, doubleValue, booleanValue, bytesValue, mapValue
    }
    private struct Fields: Codable { var fields: [String: Value]? }

    public init(from decoder: any Decoder) throws {
        let box = try decoder.container(keyedBy: Kind.self)
        self =
            switch box.allKeys.first {
            case .stringValue: .string(try box.decode(String.self, forKey: .stringValue))
            // Whole numbers travel as text.
            case .integerValue: .int(Int(try box.decode(String.self, forKey: .integerValue)) ?? 0)
            case .doubleValue: .double(try box.decode(Double.self, forKey: .doubleValue))
            case .booleanValue: .bool(try box.decode(Bool.self, forKey: .booleanValue))
            case .bytesValue: .bytes(try box.decode(Data.self, forKey: .bytesValue))
            case .mapValue: .map(try box.decode(Fields.self, forKey: .mapValue).fields ?? [:])
            case nil: .other
            }
    }

    public func encode(to encoder: any Encoder) throws {
        var box = encoder.container(keyedBy: Kind.self)
        switch self {
        case .string(let value): try box.encode(value, forKey: .stringValue)
        case .int(let value): try box.encode(String(value), forKey: .integerValue)
        case .double(let value): try box.encode(value, forKey: .doubleValue)
        case .bool(let value): try box.encode(value, forKey: .booleanValue)
        case .bytes(let value): try box.encode(value, forKey: .bytesValue)
        case .map(let value): try box.encode(Fields(fields: value), forKey: .mapValue)
        case .other: break
        }
    }
}

public struct Document: Sendable {
    public let id: String
    public let fields: [String: Value]
}

/// One change. All changes sent together succeed or fail together.
public struct Write: Sendable {
    enum Kind { case set, create, update, delete }

    let kind: Kind
    /// Below the person's own document. Empty for the document itself.
    let path: String
    let fields: [String: Value]
    /// The fields that change. One without a value is removed. Nil replaces the document.
    let mask: [String]?
    /// Fields that take the server's time.
    let stamps: [String]

    private init(
        _ kind: Kind, _ path: String, _ fields: [String: Value] = [:], mask: [String]? = nil, stamps: [String] = []
    ) {
        self.kind = kind
        self.path = path
        self.fields = fields
        self.mask = mask
        self.stamps = stamps
    }

    public static func create(_ path: String, _ fields: [String: Value], stamps: [String]) -> Write {
        Write(.create, path, fields, stamps: stamps)
    }

    public static func replace(_ path: String, _ fields: [String: Value]) -> Write {
        Write(.set, path, fields, stamps: ["updatedAt"])
    }

    /// Makes the document if it is missing.
    public static func merge(_ path: String, _ changes: [String: Value?]) -> Write {
        Write(.set, path, changes.compactMapValues { $0 }, mask: changes.keys.sorted(), stamps: ["updatedAt"])
    }

    /// Fails if the document is gone.
    public static func update(_ path: String, _ changes: [String: Value?]) -> Write {
        Write(.update, path, changes.compactMapValues { $0 }, mask: changes.keys.sorted(), stamps: ["updatedAt"])
    }

    public static func delete(_ path: String) -> Write { Write(.delete, path) }
}
