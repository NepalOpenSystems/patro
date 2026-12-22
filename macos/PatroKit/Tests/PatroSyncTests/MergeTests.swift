import Foundation
import PatroCalendar
import PatroSync
import Testing

@testable import PatroSync

struct MergeTests {
    private let base = OwnTheme(
        id: "theme-0001", name: "Village", hue: 22, showsSkyline: false,
        art: ThemeArt(picture: "picture-1", aspect: 1.5, x: 195, y: 280, width: 390, isSoft: true))

    @Test func theAccountWinsTheFirstTimeAndOnlyFillsInAfter() {
        let local: Merge.Settings = ["font": .string("baloo"), "look": .string("dark")]
        let remote: Merge.Settings = ["font": .string("mukta"), "language": .string("en")]
        let first = Merge.settings(local: local, base: nil, remote: remote)
        #expect(first == ["font": .string("mukta"), "look": .string("dark"), "language": .string("en")])

        // Changed here, changed there, and removed there.
        let changed = first.merging(["font": .string("noto")]) { $1 }
        let later: Merge.Settings = ["font": .string("mukta"), "look": .string("light")]
        let merged = Merge.settings(local: changed, base: first, remote: later)
        #expect(merged == ["font": .string("noto"), "look": .string("light")])
    }

    @Test func listsKeepWhatEitherSideDid() {
        #expect(Merge.list(["a", "b", "c"], ["a", "b"], ["a", "b", "d"]) == ["a", "b", "d", "c"])
        #expect(Merge.list(["b"], ["a", "b"], ["a", "b", "c"]) == ["b", "c"])
        #expect(Merge.list(["a", "b"], ["a", "b"], ["b", "a"]) == ["b", "a"])
        #expect(Merge.list(["b", "a"], ["a", "b"], ["a", "b"]) == ["b", "a"])
        #expect(Merge.list(["c"], nil, ["a"]) == ["a", "c"])
        #expect(Merge.list(nil, nil, ["a"]) == ["a"])
        #expect(Merge.list(nil, ["a"], ["a"]) == nil)
        #expect(Merge.listChange(from: ["a"], to: ["a", "b"]) == .append(["b"]))
        #expect(Merge.listChange(from: ["a", "b"], to: ["b"]) == .remove(["a"]))
        #expect(Merge.listChange(from: ["a", "b"], to: ["b", "a"]) == nil)
        #expect(Merge.listChange(from: nil, to: ["a"]) == nil)
    }

    @Test func theStreamIsCutByLettersAndNotBytes() {
        var chunks = Chunks()
        // Counted as JavaScript does: क is one, 😀 is two.
        let found = Array("5\n[\"क\"]6\n[\"😀\"]2\n[]".utf8).compactMap { chunks.add($0) }
        #expect(found.map { String(decoding: $0, as: UTF8.self) } == ["[\"क\"]", "[\"😀\"]", "[]"])
    }

    @Test func timesCompareWithAnyNumberOfDigits() {
        #expect(ServerTime("2026-12-22T12:29:32.9Z") > ServerTime("2026-12-22T12:29:32.872Z"))
        #expect(ServerTime("2026-12-22T12:29:33Z") > ServerTime("2026-12-22T12:29:32.872918Z"))
    }

    @Test func onlyWhatChangedIsSent() {
        let changes = Merge.changes(
            from: ["look": .string("dark"), "font": .string("anek")], to: ["look": .string("dark")])
        #expect(changes.keys.sorted() == ["font"])
        #expect(changes["font"] == .some(nil))
    }

    @Test func aThemeEditedOnTwoDevicesKeepsBoth() {
        var local = base
        local.art?.x = 100
        var remote = base
        remote.name = "My village"
        remote.art?.picture = "picture-2"
        remote.art?.aspect = 0.5
        let merged = Merge.theme(local: local, base: base, remote: remote)
        #expect(merged.name == "My village")
        #expect(merged.art?.x == 100 && merged.art?.picture == "picture-2" && merged.art?.aspect == 0.5)
    }

    @Test func deletedThemesStayDeletedAndNewOnesStay() {
        let new = OwnTheme(id: "theme-0002", name: "New")
        let other = OwnTheme(id: "theme-0003", name: "From the phone")
        // Deleted on the phone.
        #expect(Merge.themes(local: [base, new], base: [base.id: base], remote: [other]) == [new, other])
        // Deleted here.
        #expect(Merge.themes(local: [], base: [base.id: base], remote: [base]).isEmpty)
    }

    @Test func aVersionCannotNameAnotherFile() {
        var fields = base.fields
        fields["pictureVersion"] = .string("../../secrets")
        #expect(OwnTheme(Document(id: "theme-0001", fields: fields))?.art == nil)
        #expect(OwnTheme(Document(id: "theme-0001", fields: base.fields))?.art?.picture == "picture-1")
    }

    @Test func valuesSurviveTheWire() throws {
        let value = Value.map([
            "a": .int(359), "b": .double(-1.5), "c": .bool(true), "d": .string("कमल"), "e": .bytes(Data([1, 2, 255])),
        ])
        #expect(try JSONDecoder().decode(Value.self, from: JSONEncoder().encode(value)) == value)
        let time = Data(#"{"timestampValue":"2026-12-22T00:00:00Z"}"#.utf8)
        #expect(try JSONDecoder().decode(Value.self, from: time) == .other)
    }

    @Test(arguments: [
        ("INVALID_LOGIN_CREDENTIALS", 400, CloudError.wrongPassword), ("EMAIL_EXISTS", 400, .emailTaken),
        ("WEAK_PASSWORD : Password should be at least 6 characters", 400, .weakPassword),
        ("TOKEN_EXPIRED", 400, .sessionEnded), ("USER_NOT_FOUND", 400, .accountGone),
        ("Missing or insufficient permissions.", 403, .refused), ("", 503, .unavailable),
        ("Quota exceeded.", 429, .unavailable),
    ])
    func saysWhatWentWrong(message: String, status: Int, problem: CloudError) {
        let body = Data(#"{"error":{"message":"\#(message)"}}"#.utf8)
        #expect(Firebase.problem(status, body) == problem)
    }
}

struct GoogleTests {
    @Test func onlyItsOwnAnswerCounts() throws {
        let google = Google()
        #expect(google.verifier.count == 43 && google.verifier != Google().verifier)
        func answer(_ query: String) throws -> URL {
            try #require(URL(string: Google.scheme + ":/oauth2redirect?" + query))
        }
        #expect(try google.code(in: answer("state=\(google.state)&code=4%2Fabc")) == "4/abc")
        #expect(try google.code(in: answer("state=\(google.state)&error=access_denied")) == nil)
        #expect(throws: CloudError.refused) { try google.code(in: answer("state=other&code=4")) }
        #expect(throws: CloudError.refused) { try google.code(in: answer("code=4")) }
    }

    @Test func theFormKeepsEveryCharacter() {
        #expect(Google.form(["b": "a+b&c=d", "a": "x y"]) == "a=x%20y&b=a%2Bb%26c%3Dd")
    }
}
