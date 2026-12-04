import SwiftUI
import Shared

enum AlaOptions {
    static let contactSources = [
        "Walk-in",
        "Facebook",
        "Phone Call",
        "Referral",
        "Event / Mall Display",
        "Website / Online",
        "Repeat Client",
        "Others"
    ]

    static let banks = [
        "BDO Unibank",
        "BPI",
        "Metrobank",
        "Security Bank",
        "RCBC",
        "EastWest",
        "Cash/In-house"
    ]

    static let colors = ["White", "Black", "Silver", "Gray", "Red", "Blue"]

    static let insurers = [
        "Standard Insurance",
        "Malayan",
        "Pioneer",
        "Charter Ping An",
        "FPG Insurance"
    ]

    static let followUpTypes: [(String, String)] = [
        ("CALL", "Phone Call"),
        ("VISIT", "Showroom / Client Visit"),
        ("TEST_DRIVE", "Test Drive Appointment"),
        ("DOCUMENT_COLLECTION", "Document / KYC Collection"),
        ("INSURANCE_RENEWAL", "Insurance Policy Renewal"),
        ("PAYMENT_FOLLOW_UP", "Payment / Downpayment Reminder")
    ]

    static let docTypes: [(String, String)] = [
        ("GOV_ID", "Government ID (Passport / License / UMID)"),
        ("INSURANCE_POLICY", "Vehicle Insurance Policy / Cover Note"),
        ("PROOF_OF_INCOME", "Proof of Income (Payslip / ITR)"),
        ("BANK_APPLICATION", "Bank Approval / Application Form"),
        ("OR_CR", "Official Receipt & Certificate of Registration"),
        ("OTHER", "Sales Contract / Supporting Document")
    ]

    static func catalogueFullName(_ item: VehicleCatalogueMaster) -> String {
        if let variant = item.variant, !variant.trimmingCharacters(in: .whitespaces).isEmpty {
            return "\(item.make) \(item.model) \(variant)".trimmingCharacters(in: .whitespaces)
        }
        return "\(item.make) \(item.model)".trimmingCharacters(in: .whitespaces)
    }

    static func parseInterestedVehicle(_ interested: String?, catalogue: [VehicleCatalogueMaster]) -> (make: String?, model: String?, matched: VehicleCatalogueMaster?) {
        guard let raw = interested?.trimmingCharacters(in: .whitespacesAndNewlines), !raw.isEmpty else {
            return (nil, nil, nil)
        }
        let list = catalogue.isEmpty ? AlaSalesRepository.companion.DEFAULT_SHOWROOM_CATALOGUE : catalogue
        if let match = list.first(where: { item in
            let full = catalogueFullName(item)
            let makeModel = "\(item.make) \(item.model)"
            return full.caseInsensitiveCompare(raw) == .orderedSame ||
                makeModel.caseInsensitiveCompare(raw) == .orderedSame ||
                item.displayTitle.caseInsensitiveCompare(raw) == .orderedSame ||
                item.model.caseInsensitiveCompare(raw) == .orderedSame ||
                raw.localizedCaseInsensitiveContains(item.model)
        }) {
            let modelWithVariant = [match.model, match.variant].compactMap { $0?.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }.joined(separator: " ")
            return (match.make, modelWithVariant, match)
        }
        let parts = raw.split(separator: " ", maxSplits: 1).map(String.init)
        if parts.count == 2 {
            return (parts[0], parts[1], nil)
        }
        return (nil, raw, nil)
    }
}

struct CataloguePickerSheet: View {
    let catalogueList: [VehicleCatalogueMaster]
    let onSelect: (VehicleCatalogueMaster) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var searchQuery = ""
    @State private var selectedBrand = "All"

    private var effectiveList: [VehicleCatalogueMaster] {
        catalogueList.isEmpty ? AlaSalesRepository.companion.DEFAULT_SHOWROOM_CATALOGUE : catalogueList
    }

    private var brands: [String] {
        var unique = Set<String>()
        var list = ["All"]
        for item in effectiveList {
            let b = item.make.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
            if !b.isEmpty && !unique.contains(b) {
                unique.insert(b)
                list.append(b)
            }
        }
        return list
    }

    private var filteredList: [VehicleCatalogueMaster] {
        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return effectiveList.filter { item in
            let matchBrand = selectedBrand == "All" || item.make.caseInsensitiveCompare(selectedBrand) == .orderedSame
            let matchQuery = q.isEmpty ||
                item.model.lowercased().contains(q) ||
                (item.variant ?? "").lowercased().contains(q) ||
                item.make.lowercased().contains(q) ||
                (item.bodyType ?? "").lowercased().contains(q)
            return matchBrand && matchQuery
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                VStack(spacing: 10) {
                    HStack {
                        Image(systemName: "magnifyingglass")
                            .foregroundColor(AlaTheme.textMuted)
                        TextField("Search model, variant, body type...", text: $searchQuery)
                            .textInputAutocapitalization(.never)
                        if !searchQuery.isEmpty {
                            Button { searchQuery = "" } label: {
                                Image(systemName: "xmark.circle.fill")
                                    .foregroundColor(AlaTheme.textMuted)
                            }
                        }
                    }
                    .padding(10)
                    .background(Color.white)
                    .cornerRadius(10)
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.gray.opacity(0.25)))

                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(brands, id: \.self) { brand in
                                let isSelected = selectedBrand == brand
                                Button {
                                    selectedBrand = brand
                                } label: {
                                    Text(brand)
                                        .font(.caption.weight(isSelected ? .bold : .medium))
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 6)
                                        .background(isSelected ? AlaTheme.primary : Color.white)
                                        .foregroundColor(isSelected ? .white : AlaTheme.textPrimary)
                                        .clipShape(Capsule())
                                        .overlay(Capsule().stroke(isSelected ? Color.clear : Color.gray.opacity(0.25)))
                                }
                            }
                        }
                    }
                }
                .padding()
                .background(AlaTheme.background)

                List {
                    let cleanQuery = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !cleanQuery.isEmpty {
                        Button {
                            let parts = cleanQuery.split(separator: " ", maxSplits: 1).map(String.init)
                            let customMake = selectedBrand != "All" ? selectedBrand : (parts.first?.uppercased() ?? "VEHICLE")
                            let customModel = (parts.count > 1 && selectedBrand == "All") ? parts[1] : cleanQuery
                            let custom = VehicleCatalogueMaster(
                                id: nil,
                                make: customMake,
                                model: customModel,
                                variant: nil,
                                bodyType: "Vehicle",
                                srp: 0.0,
                                downpaymentPromo: nil,
                                monthlyAmortEstimate: nil,
                                transmission: nil,
                                fuelType: nil,
                                engine: nil,
                                seatingCapacity: nil,
                                heroImageUrl: nil,
                                featuresJson: nil,
                                promoTag: nil,
                                availableStockUnits: nil
                            )
                            onSelect(custom)
                            dismiss()
                        } label: {
                            HStack {
                                Image(systemName: "plus.circle.fill")
                                    .foregroundColor(AlaTheme.primary)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Use custom: \"\(cleanQuery)\"")
                                        .font(.subheadline.weight(.bold))
                                        .foregroundColor(AlaTheme.primary)
                                    Text("Select as vehicle of interest")
                                        .font(.caption)
                                        .foregroundColor(AlaTheme.textMuted)
                                }
                                Spacer()
                                Text("Select")
                                    .font(.caption.weight(.bold))
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 5)
                                    .background(AlaTheme.primary)
                                    .foregroundColor(.white)
                                    .cornerRadius(6)
                            }
                            .padding(.vertical, 4)
                        }
                    }

                    if filteredList.isEmpty && cleanQuery.isEmpty {
                        Text("No matching vehicles found")
                            .font(.subheadline)
                            .foregroundColor(AlaTheme.textMuted)
                            .frame(maxWidth: .infinity, alignment: .center)
                            .padding(.vertical, 24)
                    } else {
                        ForEach(filteredList, id: \.self) { item in
                            Button {
                                onSelect(item)
                                dismiss()
                            } label: {
                                HStack(alignment: .center, spacing: 10) {
                                    VStack(alignment: .leading, spacing: 4) {
                                        HStack(spacing: 6) {
                                            Text(item.make.uppercased())
                                                .font(.caption2.weight(.bold))
                                                .foregroundColor(.white)
                                                .padding(.horizontal, 6)
                                                .padding(.vertical, 2)
                                                .background(AlaTheme.primary)
                                                .cornerRadius(4)
                                            Text(item.model)
                                                .font(.subheadline.weight(.bold))
                                                .foregroundColor(AlaTheme.textPrimary)
                                        }
                                        if let variant = item.variant, !variant.isEmpty {
                                            Text(variant)
                                                .font(.caption)
                                                .foregroundColor(AlaTheme.textMuted)
                                        }
                                        HStack(spacing: 8) {
                                            Text(item.formattedSrp)
                                                .font(.caption.weight(.bold))
                                                .foregroundColor(AlaTheme.secondary)
                                            let stock = item.availableStockUnits?.intValue ?? 0
                                            Text(stock > 0 ? "\(stock) available" : "Showroom unit")
                                                .font(.caption2.weight(.semibold))
                                                .padding(.horizontal, 6)
                                                .padding(.vertical, 2)
                                                .background(stock > 0 ? Color.green.opacity(0.14) : Color.gray.opacity(0.14))
                                                .foregroundColor(stock > 0 ? .green : AlaTheme.textMuted)
                                                .cornerRadius(4)
                                        }
                                    }
                                    Spacer()
                                    Text("Select")
                                        .font(.caption.weight(.bold))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 6)
                                        .background(AlaTheme.primary)
                                        .foregroundColor(.white)
                                        .cornerRadius(6)
                                }
                                .padding(.vertical, 4)
                            }
                        }
                    }
                }
                .listStyle(.plain)
            }
            .navigationTitle("Select Vehicle")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { dismiss() }
                }
            }
        }
    }
}

struct SelectCustomerForSaleSheet: View {
    let customers: [Customer]
    let vehicleTitle: String
    let onSelectCustomer: (Customer) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var query = ""

    private var activeCustomers: [Customer] {
        customers.filter { !$0.isReadOnlyHistorical }
    }

    private var filtered: [Customer] {
        let q = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !q.isEmpty else { return activeCustomers }
        return activeCustomers.filter {
            $0.fullName.lowercased().contains(q) ||
            ($0.contactNumber ?? "").lowercased().contains(q) ||
            ($0.email ?? "").lowercased().contains(q)
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                VStack(alignment: .leading, spacing: 8) {
                    Label(vehicleTitle, systemImage: "car.fill")
                        .font(.caption.weight(.bold))
                        .foregroundColor(AlaTheme.primary)

                    HStack {
                        Image(systemName: "magnifyingglass").foregroundColor(AlaTheme.textMuted)
                        TextField("Search customer name, phone...", text: $query)
                    }
                    .padding(10)
                    .background(Color.white)
                    .cornerRadius(10)
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.gray.opacity(0.25)))
                }
                .padding()
                .background(AlaTheme.background)

                if filtered.isEmpty {
                    VStack(spacing: 10) {
                        Spacer()
                        Image(systemName: "person.slash")
                            .font(.system(size: 36))
                            .foregroundColor(AlaTheme.textMuted.opacity(0.5))
                        Text("No customers found")
                            .font(.subheadline)
                            .foregroundColor(AlaTheme.textMuted)
                        Spacer()
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(AlaTheme.background)
                } else {
                    List {
                        ForEach(filtered, id: \.self) { customer in
                            Button {
                                onSelectCustomer(customer)
                                dismiss()
                            } label: {
                                HStack(spacing: 12) {
                                    Image(systemName: "person.circle.fill")
                                        .font(.title2)
                                        .foregroundColor(AlaTheme.primary)
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(customer.fullName)
                                            .font(.subheadline.weight(.bold))
                                            .foregroundColor(AlaTheme.textPrimary)
                                        if let phone = customer.contactNumber, !phone.isEmpty {
                                            Text(phone)
                                                .font(.caption)
                                                .foregroundColor(AlaTheme.textMuted)
                                        }
                                    }
                                    Spacer()
                                    Text("Select")
                                        .font(.caption.weight(.bold))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(AlaTheme.primary)
                                        .foregroundColor(.white)
                                        .cornerRadius(6)
                                }
                                .padding(.vertical, 4)
                            }
                        }
                    }
                    .listStyle(.plain)
                }
            }
            .navigationTitle("Select Customer for Sale")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
    }
}
