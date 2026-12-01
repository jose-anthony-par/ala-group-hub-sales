import SwiftUI
import Shared
import KMPObservableViewModelSwiftUI

struct CatalogueView: View {
    @ObservedViewModel var catalogueViewModel: CatalogueViewModel
    @ObservedViewModel var customerViewModel: CustomerViewModel

    @State private var searchQuery = ""
    @State private var selectedMake: String? = nil
    @State private var detailVehicle: VehicleCatalogueMaster?
    @State private var calculatorVehicle: VehicleCatalogueMaster?

    // Direct sell from catalogue
    @State private var vehicleToSell: VehicleCatalogueMaster?
    @State private var customerForDirectSale: Customer?
    @State private var showDirectSaleSheet = false
    @State private var saleBanner: String?

    private var availableMakes: [String] {
        var seen = Set<String>()
        var result: [String] = []
        for item in catalogueViewModel.catalogueMaster {
            let m = item.make.trimmingCharacters(in: .whitespacesAndNewlines)
            if !m.isEmpty && !seen.contains(m) {
                seen.insert(m)
                result.append(m)
            }
        }
        return result
    }

    private var filteredVehicles: [VehicleCatalogueMaster] {
        catalogueViewModel.catalogueMaster.filter { item in
            let matchesMake = selectedMake == nil || item.make.caseInsensitiveCompare(selectedMake!) == .orderedSame
            let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let matchesQuery = q.isEmpty ||
                item.displayTitle.lowercased().contains(q) ||
                (item.bodyType ?? "").lowercased().contains(q) ||
                (item.promoTag ?? "").lowercased().contains(q)
            return matchesMake && matchesQuery
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 10) {
                if let banner = saleBanner {
                    HStack {
                        Text(banner).font(.caption.weight(.semibold))
                        Spacer()
                        Button { saleBanner = nil } label: {
                            Image(systemName: "xmark").font(.caption2)
                        }
                    }
                    .foregroundColor(.white)
                    .padding(8)
                    .background(AlaTheme.secondary)
                    .cornerRadius(8)
                }

                HStack {
                    Image(systemName: "magnifyingglass").foregroundColor(AlaTheme.textMuted)
                    TextField("Search brand, model, variant...", text: $searchQuery)
                    if !searchQuery.isEmpty {
                        Button { searchQuery = "" } label: {
                            Image(systemName: "xmark.circle.fill").foregroundColor(AlaTheme.textMuted)
                        }
                    }
                }
                .padding(10)
                .background(Color.white)
                .cornerRadius(10)
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.gray.opacity(0.25)))

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        makeChip(title: "All (\(catalogueViewModel.catalogueMaster.count))", isSelected: selectedMake == nil) {
                            selectedMake = nil
                        }
                        ForEach(availableMakes, id: \.self) { make in
                            makeChip(title: make, isSelected: selectedMake == make) {
                                selectedMake = make
                            }
                        }
                    }
                }
            }
            .padding()
            .background(AlaTheme.background)

            ScrollView {
                LazyVStack(spacing: 14) {
                    ForEach(filteredVehicles, id: \.self) { item in
                        VehicleShowroomCard(
                            item: item,
                            baseUrl: catalogueViewModel.getApiBaseUrl(),
                            onViewDetails: { detailVehicle = item },
                            onCalculateLoan: { calculatorVehicle = item },
                            onSellVehicle: {
                                vehicleToSell = item
                            }
                        )
                    }
                }
                .padding()
            }
            .background(AlaTheme.background)
            .refreshable {
                catalogueViewModel.loadCatalogue(make: nil)
            }
        }
        .sheet(item: Binding(
            get: { detailVehicle.map(IdentifiableCatalogueItem.init) },
            set: { detailVehicle = $0?.item }
        )) { wrapped in
            VehicleDetailSheet(
                vehicle: wrapped.item,
                baseUrl: catalogueViewModel.getApiBaseUrl(),
                onOpenCalculator: {
                    detailVehicle = nil
                    calculatorVehicle = wrapped.item
                }
            )
        }
        .sheet(item: Binding(
            get: { calculatorVehicle.map(IdentifiableCatalogueItem.init) },
            set: { calculatorVehicle = $0?.item }
        )) { wrapped in
            LoanCalculatorSheet(
                vehicle: wrapped.item,
                catalogueViewModel: catalogueViewModel
            )
        }
        .sheet(item: Binding(
            get: { vehicleToSell.map(IdentifiableCatalogueItem.init) },
            set: { newVal in
                if newVal == nil && !showDirectSaleSheet {
                    vehicleToSell = nil
                }
            }
        )) { wrapped in
            SelectCustomerForSaleSheet(
                customers: customerViewModel.customers,
                vehicleTitle: wrapped.item.displayTitle
            ) { selectedCustomer in
                customerForDirectSale = selectedCustomer
                showDirectSaleSheet = true
            }
        }
        .sheet(isPresented: $showDirectSaleSheet, onDismiss: {
            vehicleToSell = nil
            customerForDirectSale = nil
        }) {
            if let cust = customerForDirectSale, let veh = vehicleToSell {
                RecordSaleSheet(
                    customer: cust,
                    customerViewModel: customerViewModel,
                    preSelectedMake: veh.make,
                    preSelectedModel: [veh.model, veh.variant].compactMap { $0?.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }.joined(separator: " "),
                    preSelectedBank: cust.financingBank
                ) { msg in
                    saleBanner = msg
                }
            }
        }
    }

    private func makeChip(title: String, isSelected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.caption.weight(isSelected ? .bold : .medium))
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
                .background(isSelected ? AlaTheme.primary : Color.white)
                .foregroundColor(isSelected ? .white : AlaTheme.textPrimary)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(isSelected ? Color.clear : Color.gray.opacity(0.25)))
        }
    }
}

private struct IdentifiableCatalogueItem: Identifiable {
    let item: VehicleCatalogueMaster
    var id: String { "\(item.id?.int64Value ?? 0)-\(item.displayTitle)" }
}

struct VehicleShowroomCard: View {
    let item: VehicleCatalogueMaster
    let baseUrl: String
    let onViewDetails: () -> Void
    let onCalculateLoan: () -> Void
    let onSellVehicle: () -> Void

    private var heroUrl: URL? {
        guard let raw = item.heroImageUrl, !raw.isEmpty else { return nil }
        if raw.hasPrefix("http") {
            return URL(string: raw)
        }
        return URL(string: baseUrl + raw)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ZStack(alignment: .topLeading) {
                if let url = heroUrl {
                    AsyncImage(url: url) { phase in
                        switch phase {
                        case .success(let image):
                            image.resizable().scaledToFill()
                        case .empty:
                            Color(red: 0.118, green: 0.161, blue: 0.231)
                                .overlay(ProgressView().tint(.white))
                        default:
                            placeholderHero
                        }
                    }
                    .frame(height: 185)
                    .clipped()
                } else {
                    placeholderHero
                        .frame(height: 155)
                }

                HStack {
                    if let promo = item.promoTag, !promo.isEmpty {
                        Text(promo)
                            .font(.caption2.weight(.bold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(Color.orange)
                            .cornerRadius(6)
                    }
                    Spacer()
                    let stock = item.availableStockUnits?.intValue ?? 0
                    Text(stock > 0 ? "\(stock) in stock" : "Indent Order")
                        .font(.caption2.weight(.bold))
                        .foregroundColor(.white)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(stock > 0 ? AlaTheme.secondary : Color.gray)
                        .cornerRadius(6)
                }
                .padding(10)
            }

            VStack(alignment: .leading, spacing: 8) {
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(item.make)
                            .font(.caption.weight(.bold))
                            .foregroundColor(AlaTheme.primary)
                        Text(item.model + (item.variant.map { " (\($0))" } ?? ""))
                            .font(.headline)
                            .foregroundColor(AlaTheme.textPrimary)
                    }
                    Spacer()
                    Text(item.formattedSrp)
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(AlaTheme.textPrimary)
                }

                HStack(spacing: 12) {
                    if let bodyType = item.bodyType {
                        Label(bodyType, systemImage: "car.side")
                    }
                    if let trans = item.transmission {
                        Label(trans, systemImage: "gearshape")
                    }
                    if let fuel = item.fuelType {
                        Label(fuel, systemImage: "fuelpump")
                    }
                }
                .font(.caption2)
                .foregroundColor(AlaTheme.textMuted)

                HStack {
                    if let dp = item.formattedLowDp {
                        Text(dp)
                            .font(.caption.weight(.semibold))
                            .foregroundColor(AlaTheme.secondary)
                    }
                    Spacer()
                    if let mo = item.formattedMonthly {
                        Text("Est. \(mo)")
                            .font(.caption.weight(.medium))
                            .foregroundColor(AlaTheme.textMuted)
                    }
                }

                Divider()

                HStack(spacing: 8) {
                    Button(action: onViewDetails) {
                        Label("Specs", systemImage: "info.circle")
                            .font(.caption.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                            .background(AlaTheme.background)
                            .foregroundColor(AlaTheme.textPrimary)
                            .cornerRadius(8)
                    }
                    Button(action: onCalculateLoan) {
                        Label("Loan", systemImage: "percent")
                            .font(.caption.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                            .background(AlaTheme.primary.opacity(0.12))
                            .foregroundColor(AlaTheme.primary)
                            .cornerRadius(8)
                    }
                    Button(action: onSellVehicle) {
                        Label("Sell", systemImage: "cart.fill")
                            .font(.caption.weight(.bold))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                            .background(AlaTheme.secondary)
                            .foregroundColor(.white)
                            .cornerRadius(8)
                    }
                }
            }
            .padding(14)
        }
        .background(Color.white)
        .cornerRadius(14)
        .shadow(color: .black.opacity(0.05), radius: 6, y: 2)
    }

    private var placeholderHero: some View {
        ZStack {
            LinearGradient(
                colors: [Color(red: 0.118, green: 0.161, blue: 0.231), AlaTheme.primary],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            VStack(spacing: 4) {
                Image(systemName: "car.fill")
                    .font(.system(size: 32))
                    .foregroundColor(.white.opacity(0.8))
                Text(item.displayTitle)
                    .font(.subheadline.weight(.bold))
                    .foregroundColor(.white)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal)
            }
        }
    }
}

struct VehicleDetailSheet: View {
    let vehicle: VehicleCatalogueMaster
    let baseUrl: String
    let onOpenCalculator: () -> Void
    @Environment(\.dismiss) private var dismiss

    private var heroUrl: URL? {
        guard let raw = vehicle.heroImageUrl, !raw.isEmpty else { return nil }
        return URL(string: raw.hasPrefix("http") ? raw : baseUrl + raw)
    }

    private var parsedFeatures: [String] {
        guard let json = vehicle.featuresJson, let data = json.data(using: .utf8),
              let arr = try? JSONSerialization.jsonObject(with: data) as? [String] else {
            return []
        }
        return arr
    }

    var body: some View {
        NavigationStack {
            List {
                if let url = heroUrl {
                    Section {
                        AsyncImage(url: url) { phase in
                            if case .success(let image) = phase {
                                image.resizable().scaledToFill()
                            } else {
                                Color(red: 0.118, green: 0.161, blue: 0.231)
                                    .overlay(ProgressView().tint(.white))
                            }
                        }
                        .frame(height: 180)
                        .clipped()
                        .listRowInsets(EdgeInsets())
                    }
                }

                Section("Overview") {
                    LabeledContent("Brand", value: vehicle.make)
                    LabeledContent("Model", value: vehicle.model)
                    if let v = vehicle.variant { LabeledContent("Variant", value: v) }
                    LabeledContent("SRP", value: vehicle.formattedSrp)
                    if let dp = vehicle.formattedLowDp { LabeledContent("Promo", value: dp) }
                    if let mo = vehicle.formattedMonthly { LabeledContent("Est. Monthly", value: mo) }
                }

                Section("Specifications") {
                    if let bodyType = vehicle.bodyType { LabeledContent("Body Type", value: bodyType) }
                    if let trans = vehicle.transmission { LabeledContent("Transmission", value: trans) }
                    if let fuel = vehicle.fuelType { LabeledContent("Fuel Type", value: fuel) }
                    if let engine = vehicle.engine, !engine.isEmpty { LabeledContent("Engine", value: engine) }
                    if let seats = vehicle.seatingCapacity { LabeledContent("Seating", value: "\(seats) seats") }
                    LabeledContent("Available Stock", value: "\(vehicle.availableStockUnits?.intValue ?? 0) units")
                }

                if !parsedFeatures.isEmpty {
                    Section("Key Features") {
                        ForEach(parsedFeatures, id: \.self) { feature in
                            Label(feature, systemImage: "checkmark.circle.fill")
                                .font(.subheadline)
                                .foregroundColor(AlaTheme.textPrimary)
                        }
                    }
                }

                Section {
                    Button {
                        onOpenCalculator()
                    } label: {
                        Label("Open Auto Loan Calculator", systemImage: "percent")
                            .frame(maxWidth: .infinity)
                            .fontWeight(.semibold)
                    }
                }
            }
            .navigationTitle(vehicle.displayTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }
}

struct LoanCalculatorSheet: View {
    let vehicle: VehicleCatalogueMaster
    @ObservedViewModel var catalogueViewModel: CatalogueViewModel
    @Environment(\.dismiss) private var dismiss

    @State private var downPaymentPercent: Double = 20
    @State private var termMonths: Int32 = 60
    @State private var annualRatePercent: Double = 9.0

    private let quickDps: [Double] = [15, 20, 30, 40]
    private let terms: [Int32] = [24, 36, 48, 60]

    private var calculation: LoanCalculation {
        catalogueViewModel.calculateLoan(
            srp: vehicle.srp,
            downPaymentPercent: downPaymentPercent,
            termMonths: termMonths,
            annualInterestRate: annualRatePercent / 100.0
        )
    }

    var body: some View {
        NavigationStack {
            Form {
                Section(vehicle.displayTitle) {
                    LabeledContent("Unit SRP", value: vehicle.formattedSrp)
                }

                Section("Financing Parameters") {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Text("Downpayment")
                            Spacer()
                            Text("\(Int(downPaymentPercent))%")
                                .fontWeight(.bold)
                                .foregroundColor(AlaTheme.primary)
                        }
                        HStack(spacing: 8) {
                            ForEach(quickDps, id: \.self) { dp in
                                Button { downPaymentPercent = dp } label: {
                                    Text("\(Int(dp))%")
                                        .font(.caption.weight(.bold))
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 6)
                                        .background(downPaymentPercent == dp ? AlaTheme.primary : AlaTheme.background)
                                        .foregroundColor(downPaymentPercent == dp ? .white : AlaTheme.textPrimary)
                                        .cornerRadius(6)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        Slider(value: $downPaymentPercent, in: 10...50, step: 5)
                    }

                    Picker("Term (Months)", selection: $termMonths) {
                        ForEach(terms, id: \.self) { m in
                            Text("\(m) mos").tag(m)
                        }
                    }
                    .pickerStyle(.segmented)

                    VStack(alignment: .leading) {
                        HStack {
                            Text("Est. Annual Interest")
                            Spacer()
                            Text(String(format: "%.1f%%", annualRatePercent))
                                .fontWeight(.bold)
                        }
                        Slider(value: $annualRatePercent, in: 5...15, step: 0.5)
                    }
                }

                Section("Estimated Computation") {
                    LabeledContent("Downpayment Amount", value: "₱ \(VehicleCatalogueMaster.companion.formatNumber(number: calculation.downPaymentAmount))")
                    LabeledContent("Amount Financed", value: "₱ \(VehicleCatalogueMaster.companion.formatNumber(number: calculation.amountFinanced))")
                    HStack {
                        Text("Monthly Amortization")
                            .fontWeight(.bold)
                        Spacer()
                        Text("₱ \(VehicleCatalogueMaster.companion.formatNumber(number: calculation.monthlyAmortization))/mo")
                            .font(.title3.bold())
                            .foregroundColor(AlaTheme.primary)
                    }
                }
            }
            .navigationTitle("Auto Loan Calculator")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }
}
