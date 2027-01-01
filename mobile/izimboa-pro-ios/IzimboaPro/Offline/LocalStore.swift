import Foundation
import SQLite3

/**
 Base du téléphone : rien n'est perdu sans réseau, même si le téléphone s'éteint (décision 62).
 Le fichier est chiffré par iOS (Data Protection) et illisible tant que le téléphone n'a pas été déverrouillé une fois
 depuis son démarrage ; il est exclu des sauvegardes iCloud.

 - positions : points GPS pas encore envoyés ;
 - outbox    : actions du livreur (ramassé, parti, échec…) à envoyer, dans l'ordre ;
 - state     : dernière course connue, pour l'afficher même hors réseau après un redémarrage.
 */
@MainActor
final class LocalStore: SyncQueue {
    private var db: OpaquePointer?
    private static let transient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

    /// `path` nil : base en mémoire (tests, démonstration).
    init(path: String?) {
        if !open(path) {
            // Fichier abîmé : on repart d'une base vide plutôt que de bloquer le livreur.
            sqlite3_close(db)
            db = nil
            if let path { for suffix in ["", "-wal", "-shm"] { try? FileManager.default.removeItem(atPath: path + suffix) } }
            _ = open(path)
        }
    }

    deinit { sqlite3_close(db) }

    static func onDevice() -> LocalStore {
        let fm = FileManager.default
        var dir = fm.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0].appendingPathComponent("izimboa-pro", isDirectory: true)
        try? fm.createDirectory(at: dir, withIntermediateDirectories: true)
        #if os(iOS)
        try? fm.setAttributes([.protectionKey: FileProtectionType.completeUntilFirstUserAuthentication], ofItemAtPath: dir.path)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? dir.setResourceValues(values)
        #endif
        return LocalStore(path: dir.appendingPathComponent("izimboa-pro.db").path)
    }

    private func open(_ path: String?) -> Bool {
        guard sqlite3_open(path ?? ":memory:", &db) == SQLITE_OK else { return false }
        return exec("""
            PRAGMA journal_mode = WAL;
            CREATE TABLE IF NOT EXISTS positions (
              id INTEGER PRIMARY KEY AUTOINCREMENT, lat REAL NOT NULL, lng REAL NOT NULL,
              accuracy REAL, speed REAL, heading REAL, recorded_at TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS outbox (
              id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, delivery_id TEXT, body BLOB NOT NULL);
            CREATE TABLE IF NOT EXISTS state (name TEXT PRIMARY KEY, value BLOB);
            """)
    }

    // ---- Positions ----

    func addPosition(_ p: PointBody) {
        run("INSERT INTO positions (lat, lng, accuracy, speed, heading, recorded_at) VALUES (?, ?, ?, ?, ?, ?)",
            [p.lat, p.lng, p.accuracy, p.speed, p.heading, p.recordedAt])
    }

    func oldestPositions(_ limit: Int) -> [StoredPoint] {
        query("SELECT id, lat, lng, accuracy, speed, heading, recorded_at FROM positions ORDER BY id LIMIT ?", [Int64(limit)]) { s in
            func real(_ i: Int32) -> Double? { sqlite3_column_type(s, i) == SQLITE_NULL ? nil : sqlite3_column_double(s, i) }
            return StoredPoint(id: sqlite3_column_int64(s, 0), point: PointBody(
                lat: sqlite3_column_double(s, 1), lng: sqlite3_column_double(s, 2), accuracy: real(3), speed: real(4), heading: real(5),
                recordedAt: Self.text(s, 6) ?? ""))
        }
    }

    func deletePositions(upTo id: Int64) { run("DELETE FROM positions WHERE id <= ?", [id]) }
    func pendingPositions() -> Int { count("positions") }

    /// Garde les points les plus récents (le serveur refuse au-delà de 24 h) : le téléphone ne se remplit jamais.
    func trimPositions(max: Int) {
        run("DELETE FROM positions WHERE id <= (SELECT id FROM positions ORDER BY id DESC LIMIT 1 OFFSET ?)", [Int64(max)])
    }

    // ---- Actions à envoyer ----

    func enqueue(_ kind: String, deliveryId: String?, body: Data) {
        run("INSERT INTO outbox (kind, delivery_id, body) VALUES (?, ?, ?)", [kind, deliveryId, body])
    }

    func nextOutgoing() -> Outgoing? {
        query("SELECT id, kind, delivery_id, body FROM outbox ORDER BY id LIMIT 1") { s in
            Outgoing(id: sqlite3_column_int64(s, 0), kind: Self.text(s, 1) ?? "", deliveryId: Self.text(s, 2), body: Self.blob(s, 3))
        }.first
    }

    func done(_ id: Int64) { run("DELETE FROM outbox WHERE id = ?", [id]) }
    func pendingActions() -> Int { count("outbox") }

    // ---- État ----

    func put<T: Encodable>(_ name: String, _ value: T?) {
        if let value, let data = try? JSONEncoder().encode(value) {
            run("INSERT OR REPLACE INTO state (name, value) VALUES (?, ?)", [name, data])
        } else {
            run("DELETE FROM state WHERE name = ?", [name])
        }
    }

    func get<T: Decodable>(_ name: String, _ type: T.Type) -> T? {
        query("SELECT value FROM state WHERE name = ?", [name]) { Self.blob($0, 0) }.first
            .flatMap { try? JSONDecoder().decode(T.self, from: $0) }
    }

    /// Déconnexion : on efface tout ce qui concerne le livreur, y compris dans le journal de la base.
    func clear() {
        _ = exec("DELETE FROM positions; DELETE FROM outbox; DELETE FROM state;")
        _ = exec("VACUUM; PRAGMA wal_checkpoint(TRUNCATE);")
    }

    // ---- SQLite ----

    private func exec(_ sql: String) -> Bool { sqlite3_exec(db, sql, nil, nil, nil) == SQLITE_OK }

    private func count(_ table: String) -> Int { query("SELECT COUNT(*) FROM \(table)") { Int(sqlite3_column_int64($0, 0)) }.first ?? 0 }

    private func run(_ sql: String, _ args: [Any?] = []) { _ = query(sql, args) { _ in () } }

    private func query<T>(_ sql: String, _ args: [Any?] = [], _ row: (OpaquePointer?) -> T) -> [T] {
        var s: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &s, nil) == SQLITE_OK else { return [] }
        defer { sqlite3_finalize(s) }
        for (i, arg) in args.enumerated() {
            let n = Int32(i + 1)
            switch arg {
            case let v as Double: sqlite3_bind_double(s, n, v)
            case let v as Int64: sqlite3_bind_int64(s, n, v)
            case let v as String: sqlite3_bind_text(s, n, v, -1, Self.transient)
            case let v as Data: _ = v.withUnsafeBytes { sqlite3_bind_blob(s, n, $0.baseAddress, Int32(v.count), Self.transient) }
            default: sqlite3_bind_null(s, n)
            }
        }
        var out: [T] = []
        while sqlite3_step(s) == SQLITE_ROW { out.append(row(s)) }
        return out
    }

    private static func text(_ s: OpaquePointer?, _ i: Int32) -> String? { sqlite3_column_text(s, i).map { String(cString: $0) } }
    private static func blob(_ s: OpaquePointer?, _ i: Int32) -> Data {
        sqlite3_column_blob(s, i).map { Data(bytes: $0, count: Int(sqlite3_column_bytes(s, i))) } ?? Data()
    }
}
