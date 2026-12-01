import SwiftUI
import PhotosUI
import UniformTypeIdentifiers
import Shared
import KMPObservableViewModelSwiftUI

struct ClientsView: View {
    @ObservedViewModel var customerViewModel: CustomerViewModel

    @State private var searchQuery = ""
    @State private var selectedFilter = "ALL"
    @State private var showAddLead = false

    private let stageFilters: [(String, String)] = [
        ("ALL", "All"),
        ("INQUIRY", "1. Inquiry"),
        ("APPLICATION", "2. Application"),
        ("OFFICE_REVIEW", "3. Review"),
        ("SALES_FINAL", "4. Sales Final")
    ]

    private var filteredCustomers: [Customer] {
        let byStage: [Customer]
        if selectedFilter == "ALL" {
            byStage = customerViewModel.customers
        } else {
            byStage = customerViewModel.customers.filter { $0.pipelineStage == selectedFilter }
        }
        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !q.isEmpty else { return byStage }
        return byStage.filter { c in
            c.fullName.lowercased().contains(q) ||
            (c.contactNumber ?? "").lowercased().contains(q) ||
            (c.interestedVehicle ?? "").lowercased().contains(q) ||
            (c.address ?? "").lowercased().contains(q)
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 10) {
                HStack {
                    Image(systemName: "magnifyingglass")
                        .foregroundColor(AlaTheme.textMuted)
                    TextField("Search name, phone, vehicle...", text: $searchQuery)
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
                        ForEach(stageFilters, id: \.0) { key, title in
                            let count = key == "ALL"
                                ? customerViewModel.customers.count
                                : customerViewModel.customers.filter { $0.pipelineStage == key }.count
                            let isSelected = selectedFilter == key
                            Button {
                                selectedFilter = key
                            } label: {
                                Text("\(title) (\(count))")
                                    .font(.caption.weight(isSelected ? .bold : .medium))
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .background(isSelected ? AlaTheme.primary : Color.white)
                                    .foregroundColor(isSelected ? .white : AlaTheme.textPrimary)
                                    .clipShape(Capsule())
                                    .overlay(
                                        Capsule().stroke(isSelected ? Color.clear : Color.gray.opacity(0.25))
                                    )
                            }
                        }
                    }
                }
            }
            .padding()
            .background(AlaTheme.background)

            if filteredCustomers.isEmpty {
                VStack(spacing: 12) {
                    Spacer()
                    Image(systemName: "person.crop.circle.badge.plus")
                        .font(.system(size: 44))
                        .foregroundColor(AlaTheme.textMuted.opacity(0.5))
                    Text("No clients found")
                        .font(.headline)
                        .foregroundColor(AlaTheme.textPrimary)
                    Text("Tap + New Lead to register a walk-in or field inquiry.")
                        .font(.caption)
                        .foregroundColor(AlaTheme.textMuted)
                        .multilineTextAlignment(.center)
                    Button {
                        showAddLead = true
                    } label: {
                        Label("New Lead", systemImage: "plus")
                            .font(.subheadline.weight(.semibold))
                            .padding(.horizontal, 18)
                            .padding(.vertical, 10)
                            .background(AlaTheme.primary)
                            .foregroundColor(.white)
                            .cornerRadius(10)
                    }
                    Spacer()
                }
                .padding()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(AlaTheme.background)
            } else {
                List {
                    ForEach(filteredCustomers, id: \.self) { customer in
                        NavigationLink {
                            CustomerDetailView(
                                initialCustomer: customer,
                                customerViewModel: customerViewModel
                            )
                        } label: {
                            CustomerRowCard(customer: customer)
                        }
                        .listRowSeparator(.hidden)
                        .listRowBackground(Color.clear)
                        .listRowInsets(EdgeInsets(top: 6, leading: 16, bottom: 6, trailing: 16))
                    }
                }
                .listStyle(.plain)
                .background(AlaTheme.background)
            }
        }
        .overlay(alignment: .bottomTrailing) {
            Button {
                showAddLead = true
            } label: {
                Label("New Lead", systemImage: "plus")
                    .font(.subheadline.weight(.semibold))
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .background(AlaTheme.primary)
                    .foregroundColor(.white)
                    .clipShape(Capsule())
                    .shadow(color: AlaTheme.primary.opacity(0.35), radius: 6, y: 3)
            }
            .padding()
        }
        .sheet(isPresented: $showAddLead) {
            AddCustomerSheet(customerViewModel: customerViewModel)
        }
    }
}

struct CustomerRowCard: View {
    let customer: Customer

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(customer.fullName.isEmpty ? "Unnamed Client" : customer.fullName)
                        .font(.headline)
                        .foregroundColor(AlaTheme.textPrimary)
                    if let phone = customer.contactNumber, !phone.isEmpty {
                        Label(phone, systemImage: "phone.fill")
                            .font(.caption)
                            .foregroundColor(AlaTheme.textMuted)
                    }
                }
                Spacer()
                StageBadge(stage: customer.pipelineStage)
            }

            if let vehicle = customer.interestedVehicle, !vehicle.isEmpty {
                Label(vehicle, systemImage: "car.fill")
                    .font(.caption.weight(.medium))
                    .foregroundColor(AlaTheme.primary)
            }

            HStack {
                if customer.pipelineStage == "OFFICE_REVIEW" || customer.approvalStatus != "PENDING" {
                    ApprovalBadge(status: customer.approvalStatus)
                }
                if let bank = customer.financingBank, !bank.isEmpty {
                    Text(bank)
                        .font(.caption2)
                        .foregroundColor(AlaTheme.textMuted)
                }
                Spacer()
                if !customer.isSynced {
                    Label("Offline", systemImage: "icloud.slash")
                        .font(.caption2)
                        .foregroundColor(.orange)
                }
            }
        }
        .padding(14)
        .background(Color.white)
        .cornerRadius(12)
        .shadow(color: .black.opacity(0.04), radius: 4, y: 2)
    }
}

struct StageBadge: View {
    let stage: String

    private var config: (Color, String) {
        switch stage {
        case "INQUIRY": return (.blue, "Inquiry")
        case "APPLICATION": return (.indigo, "Application")
        case "OFFICE_REVIEW": return (.orange, "Office Review")
        case "SALES_FINAL": return (.green, "Sales Final")
        default: return (.gray, stage)
        }
    }

    var body: some View {
        Text(config.1)
            .font(.caption2.weight(.bold))
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .background(config.0.opacity(0.14))
            .foregroundColor(config.0)
            .clipShape(Capsule())
    }
}

struct ApprovalBadge: View {
    let status: String

    private var config: (Color, String) {
        switch status {
        case "APPROVED": return (.green, "Approved")
        case "UNDER_REVIEW": return (.orange, "Under Review")
        case "ADDITIONAL_DOCS_NEEDED": return (.purple, "Needs Docs")
        case "REJECTED": return (.red, "Rejected")
        default: return (.gray, status)
        }
    }

    var body: some View {
        Text(config.1)
            .font(.caption2.weight(.semibold))
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(config.0.opacity(0.14))
            .foregroundColor(config.0)
            .clipShape(Capsule())
    }
}

struct CustomerDetailView: View {
    let initialCustomer: Customer
    @ObservedViewModel var customerViewModel: CustomerViewModel

    @State private var statusBanner: String?
    @State private var showRecordSale = false
    @State private var showUploadDoc = false
    @State private var showScheduleFollowUp = false
    @State private var showReviewSheet = false
    @State private var insuranceVehicle: Vehicle?

    private var customer: Customer {
        if let selected = customerViewModel.selectedCustomer,
           (selected.id == initialCustomer.id && selected.id != nil) ||
            (selected.localTempId == initialCustomer.localTempId && selected.localTempId != nil) {
            return selected
        }
        return initialCustomer
    }

    private let stages = ["INQUIRY", "APPLICATION", "OFFICE_REVIEW", "SALES_FINAL"]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if let banner = statusBanner {
                    Text(banner)
                        .font(.caption.weight(.semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(10)
                        .background(AlaTheme.secondary)
                        .cornerRadius(8)
                }

                // Profile Header
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text(customer.fullName)
                            .font(.title3.bold())
                            .foregroundColor(AlaTheme.textPrimary)
                        Spacer()
                        StageBadge(stage: customer.pipelineStage)
                    }
                    if let phone = customer.contactNumber, !phone.isEmpty {
                        Label(phone, systemImage: "phone.fill")
                            .font(.subheadline)
                            .foregroundColor(AlaTheme.textMuted)
                    }
                    if let email = customer.email, !email.isEmpty {
                        Label(email, systemImage: "envelope.fill")
                            .font(.subheadline)
                            .foregroundColor(AlaTheme.textMuted)
                    }
                    if let vehicle = customer.interestedVehicle, !vehicle.isEmpty {
                        Label("Interested: \(vehicle)", systemImage: "car.fill")
                            .font(.subheadline.weight(.medium))
                            .foregroundColor(AlaTheme.primary)
                    }
                    if let bank = customer.financingBank, !bank.isEmpty {
                        Label("Bank: \(bank)", systemImage: "building.columns.fill")
                            .font(.caption)
                            .foregroundColor(AlaTheme.textMuted)
                    }
                    HStack {
                        ApprovalBadge(status: customer.approvalStatus)
                        if let source = customer.contactSource, !source.isEmpty {
                            Text("Source: \(source)")
                                .font(.caption)
                                .foregroundColor(AlaTheme.textMuted)
                        }
                    }
                }
                .padding(16)
                .background(Color.white)
                .cornerRadius(14)

                // Pipeline Stage Controls
                VStack(alignment: .leading, spacing: 10) {
                    Text("Pipeline Stage")
                        .font(.headline)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(stages, id: \.self) { stage in
                                let active = customer.pipelineStage == stage
                                Button {
                                    customerViewModel.updatePipelineForCustomer(
                                        customer: customer,
                                        pipelineStage: stage,
                                        approvalStatus: stage == "OFFICE_REVIEW" ? "UNDER_REVIEW" : nil,
                                        approvalNotes: nil,
                                        interestedVehicle: nil,
                                        financingBank: nil,
                                        contactSource: nil
                                    ) { _, msg in
                                        statusBanner = msg ?? "Updated stage"
                                    }
                                } label: {
                                    Text(stage.replacingOccurrences(of: "_", with: " "))
                                        .font(.caption.weight(.semibold))
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 8)
                                        .background(active ? AlaTheme.primary : Color.gray.opacity(0.12))
                                        .foregroundColor(active ? .white : AlaTheme.textPrimary)
                                        .cornerRadius(8)
                                }
                            }
                        }
                    }
                }
                .padding(16)
                .background(Color.white)
                .cornerRadius(14)

                // Quick Actions
                LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                    ActionTileButton(title: "Record Sale", icon: "checkmark.circle.fill", color: AlaTheme.secondary) {
                        showRecordSale = true
                    }
                    ActionTileButton(title: "Upload KYC / Doc", icon: "doc.badge.plus", color: AlaTheme.primary) {
                        showUploadDoc = true
                    }
                    ActionTileButton(title: "Schedule Follow-up", icon: "calendar.badge.plus", color: .orange) {
                        showScheduleFollowUp = true
                    }
                    ActionTileButton(title: "Office Review", icon: "checkmark.shield.fill", color: .purple) {
                        showReviewSheet = true
                    }
                }

                // Vehicles Section
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Text("Purchased Vehicles (\(customerViewModel.customerVehicles.count))")
                            .font(.headline)
                        Spacer()
                        if customerViewModel.isLoadingDetails {
                            ProgressView()
                        }
                    }
                    if customerViewModel.customerVehicles.isEmpty {
                        Text("No recorded vehicle sales yet.")
                            .font(.caption)
                            .foregroundColor(AlaTheme.textMuted)
                    } else {
                        ForEach(customerViewModel.customerVehicles, id: \.self) { vehicle in
                            VStack(alignment: .leading, spacing: 6) {
                                HStack {
                                    Text(vehicle.displayTitle)
                                        .font(.subheadline.weight(.semibold))
                                    Spacer()
                                    if let sold = vehicle.soldDate, !sold.isEmpty {
                                        Text(sold)
                                            .font(.caption2)
                                            .foregroundColor(AlaTheme.textMuted)
                                    }
                                }
                                if let ins = vehicle.insurance, !ins.isEmpty {
                                    Text("Insurance: \(ins) (Exp: \(vehicle.insuranceExpiry ?? "N/A"))")
                                        .font(.caption)
                                        .foregroundColor(AlaTheme.textMuted)
                                }
                                Button("Update Insurance") {
                                    insuranceVehicle = vehicle
                                }
                                .font(.caption.weight(.semibold))
                                .foregroundColor(AlaTheme.primary)
                            }
                            .padding(12)
                            .background(AlaTheme.background)
                            .cornerRadius(10)
                        }
                    }
                }
                .padding(16)
                .background(Color.white)
                .cornerRadius(14)

                // Documents Section
                VStack(alignment: .leading, spacing: 10) {
                    Text("Documents & KYC (\(customerViewModel.customerDocuments.count))")
                        .font(.headline)
                    if customerViewModel.customerDocuments.isEmpty {
                        Text("No uploaded documents yet.")
                            .font(.caption)
                            .foregroundColor(AlaTheme.textMuted)
                    } else {
                        ForEach(customerViewModel.customerDocuments, id: \.self) { doc in
                            HStack {
                                Image(systemName: "doc.fill")
                                    .foregroundColor(AlaTheme.primary)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(doc.fileName)
                                        .font(.subheadline.weight(.medium))
                                        .lineLimit(1)
                                    Text("\(doc.docType) • \(doc.fileSize / 1024) KB")
                                        .font(.caption2)
                                        .foregroundColor(AlaTheme.textMuted)
                                }
                                Spacer()
                            }
                            .padding(10)
                            .background(AlaTheme.background)
                            .cornerRadius(8)
                        }
                    }
                }
                .padding(16)
                .background(Color.white)
                .cornerRadius(14)
            }
            .padding()
        }
        .background(AlaTheme.background)
        .navigationTitle("Client Profile")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            customerViewModel.selectCustomer(customer: initialCustomer)
        }
        .sheet(isPresented: $showRecordSale) {
            RecordSaleSheet(customer: customer, customerViewModel: customerViewModel) { msg in
                statusBanner = msg
            }
        }
        .sheet(isPresented: $showUploadDoc) {
            UploadDocumentSheet(customer: customer, customerViewModel: customerViewModel) { msg in
                statusBanner = msg
            }
        }
        .sheet(isPresented: $showScheduleFollowUp) {
            CustomerFollowUpSheet(customer: customer, customerViewModel: customerViewModel) { msg in
                statusBanner = msg
            }
        }
        .sheet(isPresented: $showReviewSheet) {
            OfficeReviewSheet(customer: customer, customerViewModel: customerViewModel) { msg in
                statusBanner = msg
            }
        }
        .sheet(item: Binding(
            get: { insuranceVehicle.map(IdentifiableVehicle.init) },
            set: { insuranceVehicle = $0?.vehicle }
        )) { wrapped in
            UpdateInsuranceSheet(vehicle: wrapped.vehicle, customerViewModel: customerViewModel) { msg in
                statusBanner = msg
            }
        }
    }
}

private struct IdentifiableVehicle: Identifiable {
    let vehicle: Vehicle
    var id: String { "\(vehicle.id?.int64Value ?? 0)-\(vehicle.displayTitle)" }
}

struct ActionTileButton: View {
    let title: String
    let icon: String
    let color: Color
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: icon)
                    .foregroundColor(color)
                Text(title)
                    .font(.caption.weight(.semibold))
                    .foregroundColor(AlaTheme.textPrimary)
                    .lineLimit(1)
                Spacer()
            }
            .padding(12)
            .background(Color.white)
            .cornerRadius(12)
            .shadow(color: .black.opacity(0.03), radius: 3, y: 1)
        }
    }
}

struct AddCustomerSheet: View {
    @ObservedViewModel var customerViewModel: CustomerViewModel
    @Environment(\.dismiss) private var dismiss

    @State private var firstName = ""
    @State private var lastName = ""
    @State private var contactNumber = ""
    @State private var email = ""
    @State private var address = ""
    @State private var interestedVehicle = ""
    @State private var financingBank = ""
    @State private var contactSource = "Walk-in"

    private let sources = ["Walk-in", "Facebook", "Referral", "Phone Inquiry", "Showroom Event"]

    var body: some View {
        NavigationStack {
            Form {
                Section("Client Information") {
                    TextField("First Name *", text: $firstName)
                    TextField("Last Name *", text: $lastName)
                    TextField("Contact Number", text: $contactNumber)
                        .keyboardType(.phonePad)
                    TextField("Email", text: $email)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                    TextField("Address", text: $address)
                }

                Section("Lead Details") {
                    TextField("Interested Vehicle (e.g. CHERY Tiggo 7 Pro)", text: $interestedVehicle)
                    TextField("Financing Bank (e.g. BDO, BPI, Cash)", text: $financingBank)
                    Picker("Contact Source", selection: $contactSource) {
                        ForEach(sources, id: \.self) { src in
                            Text(src).tag(src)
                        }
                    }
                }
            }
            .navigationTitle("New Sales Lead")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let newCust = Customer(
                            id: nil,
                            localTempId: nil,
                            idCode: nil,
                            firstName: firstName.trimmingCharacters(in: .whitespaces),
                            lastName: lastName.trimmingCharacters(in: .whitespaces),
                            middleName: nil,
                            suffix: nil,
                            gender: 1,
                            birthday: nil,
                            address: address.isEmpty ? nil : address,
                            address2: nil,
                            city: nil,
                            province: nil,
                            postal: nil,
                            email: email.isEmpty ? nil : email,
                            contactNumber: contactNumber.isEmpty ? nil : contactNumber,
                            customerType: "Private/Personal",
                            tinNumber: nil,
                            facebook: nil,
                            occupation: nil,
                            branchId: nil,
                            branchName: nil,
                            sellingDealer: nil,
                            status: 1,
                            pipelineStage: "INQUIRY",
                            approvalStatus: "PENDING",
                            approvalNotes: nil,
                            interestedVehicle: interestedVehicle.isEmpty ? nil : interestedVehicle,
                            financingBank: financingBank.isEmpty ? nil : financingBank,
                            contactSource: contactSource,
                            vehicles: [],
                            isSynced: false
                        )
                        customerViewModel.saveCustomer(customer: newCust) { _ in
                            dismiss()
                        }
                    }
                    .disabled(firstName.trimmingCharacters(in: .whitespaces).isEmpty || lastName.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
    }
}

struct RecordSaleSheet: View {
    let customer: Customer
    @ObservedViewModel var customerViewModel: CustomerViewModel
    let onComplete: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var make = ""
    @State private var model = ""
    @State private var conductionSticker = ""
    @State private var plateNumber = ""
    @State private var vsiNumber = ""
    @State private var bank = ""
    @State private var soldDate = Date()
    @State private var insurance = ""
    @State private var insuranceExpiry = Calendar.current.date(byAdding: .year, value: 1, to: Date()) ?? Date()
    @State private var isSubmitting = false

    private let dateFormatter: DateFormatter = {
        let df = DateFormatter()
        df.dateFormat = "yyyy-MM-dd"
        return df
    }()

    var body: some View {
        NavigationStack {
            Form {
                Section("Vehicle Details") {
                    TextField("Make * (e.g. CHERY)", text: $make)
                    TextField("Model * (e.g. Tiggo 7 Pro)", text: $model)
                    TextField("Conduction Sticker (CS#)", text: $conductionSticker)
                    TextField("Plate Number", text: $plateNumber)
                    TextField("VSI Number", text: $vsiNumber)
                    TextField("Financing Bank", text: $bank)
                    DatePicker("Sold Date", selection: $soldDate, displayedComponents: .date)
                }
                Section("Insurance") {
                    TextField("Insurance Provider", text: $insurance)
                    DatePicker("Insurance Expiry", selection: $insuranceExpiry, displayedComponents: .date)
                }
            }
            .navigationTitle("Record Vehicle Sale")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Submit") {
                        guard let cid = customer.id?.int64Value else {
                            onComplete("Sync customer online before recording sale.")
                            dismiss()
                            return
                        }
                        isSubmitting = true
                        let soldStr = dateFormatter.string(from: soldDate)
                        let expStr = dateFormatter.string(from: insuranceExpiry)
                        let req = VehicleSaleRequest(
                            customerId: cid,
                            vehicleId: nil,
                            make: make,
                            model: model,
                            year: nil,
                            color: nil,
                            bodyType: nil,
                            plateNumber: plateNumber.isEmpty ? nil : plateNumber,
                            conductionSticker: conductionSticker.isEmpty ? nil : conductionSticker,
                            engineNumber: nil,
                            chassisNumber: nil,
                            vsiNumber: vsiNumber.isEmpty ? nil : vsiNumber,
                            bank: bank.isEmpty ? nil : bank,
                            salesBranch: nil,
                            salespersonId: nil,
                            soldDate: soldStr,
                            soldFollowUpDate: nil,
                            insurance: insurance.isEmpty ? nil : insurance,
                            insuranceDate: soldStr,
                            insuranceExpiry: insurance.isEmpty ? nil : expStr,
                            notes: nil
                        )
                        customerViewModel.recordSale(request: req) { _, msg in
                            isSubmitting = false
                            onComplete(msg ?? "Sale recorded")
                            dismiss()
                        }
                    }
                    .disabled(isSubmitting || make.isEmpty || model.isEmpty)
                }
            }
            .onAppear {
                bank = customer.financingBank ?? ""
            }
        }
    }
}

struct UpdateInsuranceSheet: View {
    let vehicle: Vehicle
    @ObservedViewModel var customerViewModel: CustomerViewModel
    let onComplete: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var insurance = ""
    @State private var startDate = Date()
    @State private var expiryDate = Calendar.current.date(byAdding: .year, value: 1, to: Date()) ?? Date()

    private let df: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "yyyy-MM-dd"
        return f
    }()

    var body: some View {
        NavigationStack {
            Form {
                Section(vehicle.displayTitle) {
                    TextField("Insurance Provider *", text: $insurance)
                    DatePicker("Policy Date", selection: $startDate, displayedComponents: .date)
                    DatePicker("Expiry Date", selection: $expiryDate, displayedComponents: .date)
                }
            }
            .navigationTitle("Update Insurance")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        guard let vid = vehicle.id?.int64Value else { dismiss(); return }
                        customerViewModel.updateInsurance(
                            vehicleId: vid,
                            insurance: insurance,
                            insuranceDate: df.string(from: startDate),
                            insuranceExpiry: df.string(from: expiryDate)
                        ) { _, msg in
                            onComplete(msg ?? "Insurance updated")
                            dismiss()
                        }
                    }
                    .disabled(insurance.isEmpty)
                }
            }
            .onAppear {
                insurance = vehicle.insurance ?? ""
            }
        }
    }
}

struct UploadDocumentSheet: View {
    let customer: Customer
    @ObservedViewModel var customerViewModel: CustomerViewModel
    let onComplete: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var docType = "GOV_ID"
    @State private var selectedPhoto: PhotosPickerItem?
    @State private var showFileImporter = false
    @State private var selectedFileName: String?
    @State private var selectedData: Data?
    @State private var isUploading = false

    private let docTypes: [(String, String)] = [
        ("GOV_ID", "Government ID"),
        ("INSURANCE_POLICY", "Insurance Policy"),
        ("PROOF_OF_INCOME", "Proof of Income"),
        ("BANK_APPLICATION", "Bank Application"),
        ("OR_CR", "OR / CR"),
        ("OTHER", "Other / Contract")
    ]

    var body: some View {
        NavigationStack {
            Form {
                Section("Document Type") {
                    Picker("Type", selection: $docType) {
                        ForEach(docTypes, id: \.0) { key, label in
                            Text(label).tag(key)
                        }
                    }
                }

                Section("Select File") {
                    PhotosPicker(selection: $selectedPhoto, matching: .images) {
                        Label("Choose from Photo Library", systemImage: "photo.on.rectangle")
                    }
                    Button {
                        showFileImporter = true
                    } label: {
                        Label("Choose PDF / Document", systemImage: "folder")
                    }
                    if let name = selectedFileName, let data = selectedData {
                        HStack {
                            Image(systemName: "checkmark.circle.fill").foregroundColor(.green)
                            Text("\(name) (\(data.count / 1024) KB)")
                                .font(.caption)
                        }
                    }
                }
            }
            .navigationTitle("Upload Document")
            .navigationBarTitleDisplayMode(.inline)
            .onChange(of: selectedPhoto) { newItem in
                guard let newItem else { return }
                Task {
                    if let data = try? await newItem.loadTransferable(type: Data.self) {
                        selectedData = data
                        selectedFileName = "\(docType.lowercased())_\(Int(Date().timeIntervalSince1970)).jpg"
                    }
                }
            }
            .fileImporter(
                isPresented: $showFileImporter,
                allowedContentTypes: [.pdf, .image],
                allowsMultipleSelection: false
            ) { result in
                if case .success(let urls) = result, let url = urls.first {
                    let accessed = url.startAccessingSecurityScopedResource()
                    defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                    if let data = try? Data(contentsOf: url) {
                        selectedData = data
                        selectedFileName = url.lastPathComponent
                    }
                }
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(isUploading ? "Uploading..." : "Upload") {
                        guard let data = selectedData, let fileName = selectedFileName else { return }
                        isUploading = true
                        let bytes = KoinDependenciesKt.nsDataToByteArray(data: data)
                        customerViewModel.uploadDocumentForCustomer(
                            customer: customer,
                            vehicleId: nil,
                            docType: docType,
                            fileName: fileName,
                            fileBytes: bytes
                        ) { _, msg in
                            isUploading = false
                            onComplete(msg ?? "Upload complete")
                            dismiss()
                        }
                    }
                    .disabled(isUploading || selectedData == nil)
                }
            }
        }
    }
}

struct CustomerFollowUpSheet: View {
    let customer: Customer
    @ObservedViewModel var customerViewModel: CustomerViewModel
    let onComplete: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var followUpType = "CALL"
    @State private var scheduledDate = Calendar.current.date(byAdding: .day, value: 1, to: Date()) ?? Date()
    @State private var notes = ""

    private let types = [
        ("CALL", "Phone Call"),
        ("VISIT", "Showroom / Client Visit"),
        ("TEST_DRIVE", "Test Drive"),
        ("DOCUMENT_COLLECTION", "KYC Collection"),
        ("INSURANCE_RENEWAL", "Insurance Renewal"),
        ("PAYMENT_FOLLOW_UP", "Payment Reminder")
    ]

    private let df: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "yyyy-MM-dd"
        return f
    }()

    var body: some View {
        NavigationStack {
            Form {
                Section("Client: \(customer.fullName)") {
                    Picker("Activity Type", selection: $followUpType) {
                        ForEach(types, id: \.0) { key, label in
                            Text(label).tag(key)
                        }
                    }
                    DatePicker("Date", selection: $scheduledDate, displayedComponents: .date)
                    TextField("Notes", text: $notes, axis: .vertical)
                        .lineLimit(3...5)
                }
            }
            .navigationTitle("Schedule Follow-up")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Schedule") {
                        customerViewModel.scheduleFollowUpForCustomer(
                            customer: customer,
                            scheduledDate: df.string(from: scheduledDate),
                            followUpType: followUpType,
                            notes: notes.isEmpty ? nil : notes
                        ) { _, msg in
                            onComplete(msg ?? "Follow-up scheduled")
                            dismiss()
                        }
                    }
                }
            }
        }
    }
}
