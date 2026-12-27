import Foundation

private let fr = Locale(identifier: "fr_FR")
let doualaZone = TimeZone(identifier: "Africa/Douala")!
let doualaCalendar: Calendar = {
    var c = Calendar(identifier: .gregorian)
    c.timeZone = doualaZone
    c.locale = fr
    return c
}()

/// « 1 725 FCFA ».
func fcfa(_ amount: Int64?) -> String {
    let f = NumberFormatter()
    f.locale = fr
    f.numberStyle = .decimal
    f.maximumFractionDigits = 0
    let s = f.string(from: NSNumber(value: amount ?? 0)) ?? "\(amount ?? 0)"
    return s.replacingOccurrences(of: "\u{202F}", with: "\u{00A0}") + "\u{00A0}FCFA"
}

/// « 4,2 ».
func km(_ value: Double?) -> String {
    String(format: "%.1f", value ?? 0).replacingOccurrences(of: ".", with: ",")
}

func parseInstant(_ iso: String?) -> Date? {
    guard let iso else { return nil }
    let f = ISO8601DateFormatter()
    f.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
    if let d = f.date(from: iso) { return d }
    f.formatOptions = [.withInternetDateTime]
    return f.date(from: iso)
}

private func format(_ iso: String?, _ pattern: String) -> String {
    guard let d = parseInstant(iso) else { return "" }
    let f = DateFormatter()
    f.locale = fr
    f.timeZone = doualaZone
    f.dateFormat = pattern
    return f.string(from: d)
}

func formatDateTime(_ iso: String?) -> String { format(iso, "d MMM 'à' HH:mm") }
func formatTime(_ iso: String?) -> String { format(iso, "HH:mm") }

private func dayFormatter(_ pattern: String, _ locale: Locale) -> DateFormatter {
    let f = DateFormatter()
    f.calendar = doualaCalendar
    f.locale = locale
    f.timeZone = doualaZone
    f.dateFormat = pattern
    return f
}

/// Jour échangé avec le serveur (« 2027-01-04 »).
func isoDay(_ d: Date) -> String { dayFormatter("yyyy-MM-dd", Locale(identifier: "en_US_POSIX")).string(from: d) }
func parseDay(_ iso: String?) -> Date? { iso.flatMap { dayFormatter("yyyy-MM-dd", Locale(identifier: "en_US_POSIX")).date(from: $0) } }
/// « lun. 4 janv. 2027 ».
func formatDay(_ iso: String?) -> String { parseDay(iso).map { dayFormatter("EEE d MMM yyyy", fr).string(from: $0) } ?? "" }

private func localDigits(_ raw: String) -> String {
    let digits = raw.filter(\.isNumber)
    return digits.hasPrefix("237") && digits.count == 12 ? String(digits.dropFirst(3)) : digits
}

/// « +237 6 99 12 34 56 » à partir de n'importe quelle saisie camerounaise.
func formatPhone(_ raw: String?) -> String {
    guard let raw else { return "" }
    let l = Array(localDigits(raw))
    guard l.count == 9 else { return raw }
    return "+237 \(l[0]) \(String(l[1...2])) \(String(l[3...4])) \(String(l[5...6])) \(String(l[7...8]))"
}

/// Numéro camerounais valable : 9 chiffres commençant par 6 ou 2 (avec ou sans +237).
func isCameroonPhone(_ raw: String) -> Bool {
    let l = localDigits(raw)
    return l.count == 9 && (l.first == "6" || l.first == "2")
}

/// « Carrefour Kotto, Douala » à partir d'un résultat de recherche.
func placeLabel(_ p: Place) -> String {
    let city = p.detail.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.last { !$0.isEmpty }
    if let city, city != p.name { return "\(p.name), \(city)" }
    return p.name
}
