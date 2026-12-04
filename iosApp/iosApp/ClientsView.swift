import SwiftUI
import PhotosUI
import UniformTypeIdentifiers
import Shared
import KMPObservableViewModelSwiftUI

struct ClientsView: View {
    @ObservedViewModel var customerViewModel: CustomerViewModel
    var onRefresh: (() async -> Void)? = nil

    @State private var universeTab = "ACTIVE" // ACTIVE, HISTORICAL, REQUESTS
    @State private var searchQuery = ""
    @State private var selectedFilter = "ALL"
    @State private var showAddLead = false
    @State private var presentedConflict: DuplicateCustomerConflict?
    @State private var feedbackMessage: String?
    @State private var feedbackIsError = false

    private let stageFilters: [(String, String)] = [
        ("ALL", "All"),
        ("INQUIRY", "1. Inquiry"),
        ("APPLICATION", "2. Application"),
        ("OFFICE_REVIEW", "3. Review"),
        ("SALES_FINAL", "4. Sales Final")
    ]

    private var activeUniverse: [Customer] {
        customerViewModel.customers.filter { !$0.isReadOnlyHistorical }
    }

    private var historicalCustomers: [Customer] {
        customerViewModel.customers.filter { $0.isReadOnlyHistorical }
    }

    private var pendingRequestCount: Int {
        customerViewModel.myHandlingRequests.filter { $0.status.uppercased() == "PENDING" }.count
    }

    private var baseList: [Customer] {
        universeTab == "HISTORICAL" ? historicalCustomers : activeUniverse
    }

    private var filteredCustomers: [Customer] {
        let byStage: [Customer]
        if universeTab == "HISTORICAL" || selectedFilter == "ALL" {
            byStage = baseList
        } else {
            byStage = baseList.filter { $0.pipelineStage == selectedFilter }
        }
        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !q.isEmpty else { return byStage }
        return byStage.filter { c in
            c.fullName.lowercased().contains(q) ||
            (c.contactNumber ?? "").lowercased().contains(q) ||
            (c.idCode ?? "").lowercased().contains(q) ||
            (c.interestedVehicle ?? "").lowercased().contains(q) ||
            (c.contactSource ?? "").lowercased().contains(q) ||
            (c.address ?? "").lowercased().contains(q) ||
            (c.city ?? "").lowercased().contains(q)
        }
    }

    private var scopeTitle: String {
        switch universeTab {
        case "HISTORICAL": return "Past / Handed Over (\(historicalCustomers.count))"
        case "REQUESTS": return "Handling Requests (\(customerViewModel.myHandlingRequests.count))"
        default: return "My Customer Universe (\(activeUniverse.count))"
        }
    }

    private var scopeSubtitle: String {
        switch universeTab {
        case "HISTORICAL": return "Read-only historical transactions from handed-over accounts"
        case "REQUESTS": return "Cross-account handling requests awaiting Web Admin approval"
        default: return "Clients entered by you or endorsed to your account"
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 10) {
                if let msg = feedbackMessage {
                    HStack(spacing: 8) {
                        Image(systemName: feedbackIsError ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                        Text(msg)
                            .font(.caption.weight(.semibold))
                        Spacer()
                        Button { feedbackMessage = nil } label: {
                            Image(systemName: "xmark").font(.caption2)
                        }
                    }
                    .foregroundColor(.white)
                    .padding(10)
                    .background(feedbackIsError ? Color.red : AlaTheme.secondary)
                    .cornerRadius(8)
                }

                VStack(alignment: .leading, spacing: 2) {
                    Text(scopeTitle)
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(AlaTheme.textPrimary)
                    Text(scopeSubtitle)
                        .font(.caption2)
                        .foregroundColor(AlaTheme.textMuted)
                }

                // Universe Scope Switcher: My Universe / Handed Over / Requests
                HStack(spacing: 6) {
                    universeTabButton(
                        key: "ACTIVE",
                        label: "My Universe (\(activeUniverse.count))",
                        activeColor: AlaTheme.primary
                    )
                    universeTabButton(
                        key: "HISTORICAL",
                        label: "Handed Over (\(historicalCustomers.count))",
                        activeColor: AlaTheme.amber
                    )
                    universeTabButton(
                        key: "REQUESTS",
                        label: pendingRequestCount > 0 ? "Requests (\(pendingRequestCount))" : "Requests",
                        activeColor: AlaTheme.tealDark
                    )
                }

                if universeTab != "REQUESTS" {
                    HStack {
                        Image(systemName: "magnifyingglass")
                            .foregroundColor(AlaTheme.textMuted)
                        TextField("Search name, phone, vehicle, address...", text: $searchQuery)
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

                    if universeTab == "ACTIVE" {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(stageFilters, id: \.0) { key, title in
                                    let count = key == "ALL"
                                        ? baseList.count
                                        : baseList.filter { $0.pipelineStage == key }.count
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
                }
            }
            .padding()
            .background(AlaTheme.background)

            if universeTab == "REQUESTS" {
                handlingRequestsSection
            } else if filteredCustomers.isEmpty {
                ScrollView {
                    VStack(spacing: 12) {
                        Spacer(minLength: 70)
                        Image(systemName: universeTab == "HISTORICAL" ? "clock.arrow.circlepath" : "person.crop.circle.badge.plus")
                            .font(.system(size: 44))
                            .foregroundColor(AlaTheme.textMuted.opacity(0.5))
                        Text(
                            universeTab == "HISTORICAL"
                                ? "No handed-over customers yet."
                                : (selectedFilter == "ALL" ? "No customers in your universe yet." : "No clients in this stage")
                        )
                            .font(.headline)
                            .foregroundColor(AlaTheme.textPrimary)
                        if universeTab == "ACTIVE" {
                            Text("Tap + New Lead to register a walk-in or field inquiry.")
                                .font(.caption)
                                .foregroundColor(AlaTheme.textMuted)
                                .multilineTextAlignment(.center)
                            Button {
                                showAddLead = true
                            } label: {
                                Label("Record New Lead", systemImage: "plus")
                                    .font(.subheadline.weight(.semibold))
                                    .padding(.horizontal, 18)
                                    .padding(.vertical, 10)
                                    .background(AlaTheme.primary)
                                    .foregroundColor(.white)
                                    .cornerRadius(10)
                            }
                        }
                    }
                    .padding()
                    .frame(maxWidth: .infinity)
                }
                .background(AlaTheme.background)
                .refreshable {
                    await onRefresh?()
                    customerViewModel.loadMyHandlingRequests()
                }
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
                .refreshable {
                    await onRefresh?()
                    customerViewModel.loadMyHandlingRequests()
                }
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
        .onAppear {
            customerViewModel.loadMyHandlingRequests()
        }
        .onChange(of: customerViewModel.duplicateConflict) { newConflict in
            if !showAddLead {
                presentedConflict = newConflict
            }
        }
        .sheet(isPresented: $showAddLead, onDismiss: {
            if let conflict = customerViewModel.duplicateConflict {
                presentedConflict = conflict
            }
        }) {
            AddCustomerSheet(customerViewModel: customerViewModel) { savedMsg in
                feedbackIsError = false
                feedbackMessage = savedMsg
            }
        }
        .sheet(item: Binding(
            get: { presentedConflict.map(IdentifiableConflict.init) },
            set: { newVal in
                if newVal == nil {
                    presentedConflict = nil
                    customerViewModel.clearDuplicateConflict()
                }
            }
        )) { wrapped in
            DuplicateCustomerWarningSheet(
                conflict: wrapped.conflict,
                onDismiss: {
                    presentedConflict = nil
                    customerViewModel.clearDuplicateConflict()
                },
                onSubmitRequest: { reason, onFinished in
                    customerViewModel.submitHandlingRequest(
                        customerId: wrapped.conflict.existingCustomerId,
                        reason: reason,
                        matchedPhone: wrapped.conflict.matchedPhone
                    ) { ok, msg in
                        let success = ok.boolValue
                        if success {
                            feedbackIsError = false
                            feedbackMessage = msg
                            universeTab = "REQUESTS"
                            presentedConflict = nil
                        }
                        onFinished(success, msg)
                    }
                }
            )
        }
    }

    private func universeTabButton(key: String, label: String, activeColor: Color) -> some View {
        let selected = universeTab == key
        return Button {
            universeTab = key
            if key == "REQUESTS" {
                customerViewModel.loadMyHandlingRequests()
            }
        } label: {
            Text(label)
                .font(.system(size: 11, weight: selected ? .bold : .medium))
                .lineLimit(1)
                .minimumScaleFactor(0.85)
                .frame(maxWidth: .infinity)
                .padding(.horizontal, 6)
                .padding(.vertical, 8)
                .background(selected ? activeColor : Color(red: 0.945, green: 0.961, blue: 0.976))
                .foregroundColor(selected ? .white : Color(red: 0.2, green: 0.255, blue: 0.333))
                .cornerRadius(8)
                .overlay(
                    RoundedRectangle(cornerRadius: 8)
                        .stroke(selected ? Color.clear : Color.gray.opacity(0.25))
                )
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder
    private var handlingRequestsSection: some View {
        HStack {
            Text("Submitted Requests")
                .font(.caption.weight(.bold))
                .foregroundColor(AlaTheme.textPrimary)
            Spacer()
            Button {
                customerViewModel.loadMyHandlingRequests()
            } label: {
                Label("Refresh", systemImage: "arrow.clockwise")
                    .font(.caption.weight(.semibold))
                    .foregroundColor(AlaTheme.primary)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .background(AlaTheme.background)

        if customerViewModel.myHandlingRequests.isEmpty {
            ScrollView {
                VStack(spacing: 10) {
                    Spacer(minLength: 70)
                    Image(systemName: "doc.text.magnifyingglass")
                        .font(.system(size: 42))
                        .foregroundColor(AlaTheme.textMuted.opacity(0.5))
                    Text("No handling requests filed yet.")
                        .font(.headline)
                        .foregroundColor(AlaTheme.textPrimary)
                    Text("When you enter a phone number handled by another salesperson, you can submit a transfer request here.")
                        .font(.caption)
                        .foregroundColor(AlaTheme.textMuted)
                        .multilineTextAlignment(.center)
                }
                .padding()
                .frame(maxWidth: .infinity)
            }
            .background(AlaTheme.background)
            .refreshable {
                customerViewModel.loadMyHandlingRequests()
                await onRefresh?()
            }
        } else {
            List {
                ForEach(customerViewModel.myHandlingRequests, id: \.self) { req in
                    HandlingRequestCard(request: req)
                        .listRowSeparator(.hidden)
                        .listRowBackground(Color.clear)
                        .listRowInsets(EdgeInsets(top: 6, leading: 16, bottom: 6, trailing: 16))
                }
            }
            .listStyle(.plain)
            .background(AlaTheme.background)
            .refreshable {
                customerViewModel.loadMyHandlingRequests()
                await onRefresh?()
            }
        }
    }
}

private struct IdentifiableConflict: Identifiable {
    let conflict: DuplicateCustomerConflict
    var id: String { "\(conflict.existingCustomerId)-\(conflict.matchedPhone ?? "")-\(conflict.message)" }
}

struct HandlingRequestCard: View {
    let request: HandlingRequestItem

    private var statusStyle: (Color, Color) {
        switch request.status.uppercased() {
        case "APPROVED":
            return (Color.green.opacity(0.15), Color(red: 0.082, green: 0.502, blue: 0.239))
        case "REJECTED":
            return (Color.red.opacity(0.15), Color(red: 0.725, green: 0.110, blue: 0.110))
        default:
            return (Color.orange.opacity(0.16), AlaTheme.amber)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(alignment: .center) {
                Text(request.customerName ?? "Customer #\(request.customerId)")
                    .font(.headline)
                    .foregroundColor(AlaTheme.textPrimary)
                Spacer()
                Text(request.status)
                    .font(.system(size: 10, weight: .bold))
                    .padding(.horizontal, 7)
                    .padding(.vertical, 3)
                    .background(statusStyle.0)
                    .foregroundColor(statusStyle.1)
                    .cornerRadius(5)
            }

            if let phone = request.matchedPhone, !phone.isEmpty {
                Label(phone, systemImage: "phone.fill")
                    .font(.caption)
                    .foregroundColor(AlaTheme.textMuted)
            }

            Text("Reason: \(request.reason)")
                .font(.caption)
                .foregroundColor(AlaTheme.textPrimary)

            if let adminNote = request.reviewNotes, !adminNote.isEmpty {
                Text("Admin Note: \(adminNote)")
                    .font(.caption.weight(.medium))
                    .foregroundColor(AlaTheme.primary)
            }

            if let created = request.createdAt, !created.isEmpty {
                let formatted = String(created.replacingOccurrences(of: "T", with: " ").prefix(16))
                Text("Filed: \(formatted)")
                    .font(.caption2)
                    .foregroundColor(AlaTheme.textMuted)
            }
        }
        .padding(14)
        .background(Color.white)
        .cornerRadius(12)
        .shadow(color: .black.opacity(0.04), radius: 4, y: 2)
    }
}

struct CustomerRowCard: View {
    let customer: Customer

    var body: some View {
        let isHistorical = customer.isReadOnlyHistorical
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(customer.fullName.isEmpty ? "Unnamed Client" : customer.fullName)
                            .font(.headline)
                            .foregroundColor(AlaTheme.textPrimary)
                        if isHistorical {
                            Text("Historical • Read-Only")
                                .font(.caption2.weight(.bold))
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(Color.orange.opacity(0.18))
                                .foregroundColor(AlaTheme.amber)
                                .cornerRadius(4)
                        } else if !customer.isSynced {
                            Text("Offline")
                                .font(.caption2.weight(.bold))
                                .padding(.horizontal, 5)
                                .padding(.vertical, 2)
                                .background(Color.orange.opacity(0.16))
                                .foregroundColor(.orange)
                                .cornerRadius(4)
                        }
                    }

                    if isHistorical {
                        Text("Handed over to \(customer.handedOverToName ?? customer.ownerName ?? "another salesperson")")
                            .font(.caption.weight(.semibold))
                            .foregroundColor(AlaTheme.amberText)
                            .padding(.top, 2)
                    } else {
                        HStack(spacing: 6) {
                            StageBadge(stage: customer.pipelineStage)
                            if customer.pipelineStage == "OFFICE_REVIEW" || customer.approvalStatus != "PENDING" {
                                ApprovalBadge(status: customer.approvalStatus)
                            }
                        }
                        .padding(.top, 2)
                    }
                }
                Spacer()
            }

            if let vehicle = customer.interestedVehicle, !vehicle.isEmpty {
                Label("Interested: \(vehicle)", systemImage: "car.fill")
                    .font(.caption.weight(.semibold))
                    .foregroundColor(AlaTheme.primary)
            }

            let sourceTag = (customer.contactSource?.isEmpty == false) ? " • Via \(customer.contactSource!)" : ""
            Text("\(customer.contactNumber ?? "No contact") • \(customer.customerType)\(sourceTag)")
                .font(.caption)
                .foregroundColor(AlaTheme.textMuted)

            if let addr = customer.address, !addr.isEmpty {
                Label(addr, systemImage: "mappin.and.ellipse")
                    .font(.caption2)
                    .foregroundColor(AlaTheme.textMuted)
                    .lineLimit(1)
            }

            Text(isHistorical ? "View Historical Transactions →" : "Open Step-by-Step Workflow →")
                .font(.caption2.weight(.semibold))
                .foregroundColor(isHistorical ? AlaTheme.amber : AlaTheme.primary)
        }
        .padding(14)
        .background(isHistorical ? AlaTheme.amberBg : Color.white)
        .cornerRadius(12)
        .overlay(
            RoundedRectangle(cornerRadius: 12)
                .stroke(isHistorical ? AlaTheme.amberBorder : Color.clear, lineWidth: 1)
        )
        .shadow(color: .black.opacity(0.04), radius: 4, y: 2)
    }
}

struct StageBadge: View {
    let stage: String

    private var config: (Color, String) {
        switch stage {
        case "INQUIRY": return (.blue, "Stage 1: Inquiry")
        case "APPLICATION": return (.orange, "Stage 2: Application")
        case "OFFICE_REVIEW": return (.purple, "Stage 3: Office Review")
        case "SALES_FINAL": return (.green, "Stage 4: Sales Final")
        default: return (.gray, stage)
        }
    }

    var body: some View {
        Text(config.1)
            .font(.caption2.weight(.bold))
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .background(config.0.opacity(0.14))
            .foregroundColor(config.0)
            .cornerRadius(5)
    }
}

struct ApprovalBadge: View {
    let status: String

    private var config: (Color, String) {
        switch status {
        case "APPROVED": return (.green, "Approved")
        case "UNDER_REVIEW": return (.orange, "Under Review")
        case "ADDITIONAL_DOCS_NEEDED": return (.orange, "Needs Docs")
        case "REJECTED": return (.red, "Declined")
        default: return (.gray, status)
        }
    }

    var body: some View {
        Text(config.1)
            .font(.caption2.weight(.bold))
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .background(config.0.opacity(0.14))
            .foregroundColor(config.0)
            .cornerRadius(5)
    }
}

// =========================================================================
// 4-STEP PROGRESSIVE PIPELINE CUSTOMER DETAIL SCREEN (Parity with Android)
// =========================================================================
struct CustomerDetailView: View {
    let initialCustomer: Customer
    @ObservedViewModel var customerViewModel: CustomerViewModel

    @State private var activeStageTab: String = "INQUIRY"
    @State private var statusBanner: String?
    @State private var statusBannerIsError = false
    @State private var showCataloguePicker = false
    @State private var showRecordSale = false
    @State private var showUploadDoc = false
    @State private var uploadDocType = "GOV_ID"
    @State private var showScheduleFollowUp = false
    @State private var followUpTypeToSet = "CALL"
    @State private var followUpDefaultNotes = ""
    @State private var showReviewSheet = false
    @State private var showEndorseSheet = false
    @State private var insuranceVehicle: Vehicle?

    private var customer: Customer {
        if let selected = customerViewModel.selectedCustomer,
           (selected.id == initialCustomer.id && selected.id != nil) ||
            (selected.localTempId == initialCustomer.localTempId && selected.localTempId != nil) {
            return selected
        }
        return initialCustomer
    }

    private var isReadOnly: Bool {
        customer.isReadOnlyHistorical
    }

    private let stageTabs: [(String, String)] = [
        ("INQUIRY", "1. Inquiry"),
        ("APPLICATION", "2. Apply"),
        ("OFFICE_REVIEW", "3. Review"),
        ("SALES_FINAL", "4. Sale")
    ]

    var body: some View {
        VStack(spacing: 0) {
            // Header + 4-Step Progressive Pipeline Stepper (or Read-Only Historical Banner)
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .top, spacing: 8) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(customer.fullName)
                            .font(.title3.bold())
                            .foregroundColor(.white)
                        let src = (customer.contactSource?.isEmpty == false) ? " • Via \(customer.contactSource!)" : ""
                        Text("\(customer.idCode ?? "Client Lead") • \(customer.contactNumber ?? "No Phone")\(src)")
                            .font(.caption)
                            .foregroundColor(.white.opacity(0.85))
                        if let addr = customer.address, !addr.isEmpty {
                            Label(addr, systemImage: "mappin.and.ellipse")
                                .font(.caption2)
                                .foregroundColor(.white.opacity(0.9))
                        }
                    }

                    Spacer()

                    if !isReadOnly, let cid = customer.id?.int64Value, cid > 0 {
                        Button {
                            customerViewModel.loadSalespersonDirectory()
                            showEndorseSheet = true
                        } label: {
                            Label("Endorse", systemImage: "paperplane.fill")
                                .font(.caption.weight(.bold))
                                .foregroundColor(.white)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(Color.white.opacity(0.14))
                                .cornerRadius(8)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 8)
                                        .stroke(Color.white.opacity(0.7), lineWidth: 1)
                                )
                        }
                    }
                }

                if isReadOnly {
                    let targetName = customer.handedOverToName ?? customer.ownerName ?? "another salesperson"
                    let dateSuffix: String = {
                        guard let dt = customer.handedOverAt, !dt.isEmpty else { return "" }
                        let shortDate = String(dt.replacingOccurrences(of: "T", with: " ").prefix(10))
                        return " on \(shortDate)"
                    }()
                    Text("Read-Only Historical Record • Handed over to \(targetName)\(dateSuffix)")
                        .font(.caption.weight(.semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 8)
                        .background(Color.white.opacity(0.18))
                        .cornerRadius(8)
                } else {
                    HStack(spacing: 4) {
                        ForEach(stageTabs, id: \.0) { key, label in
                            let isSelected = activeStageTab == key
                            let isActiveStage = customer.pipelineStage == key
                            Button {
                                activeStageTab = key
                            } label: {
                                VStack(spacing: 2) {
                                    Text(label)
                                        .font(.caption2.weight(isSelected ? .bold : .medium))
                                        .lineLimit(1)
                                        .foregroundColor(isSelected ? AlaTheme.primary : .white)
                                    if isActiveStage {
                                        Text("ACTIVE")
                                            .font(.system(size: 8, weight: .heavy))
                                            .padding(.horizontal, 4)
                                            .padding(.vertical, 1)
                                            .background(isSelected ? AlaTheme.primary : Color.yellow)
                                            .foregroundColor(isSelected ? .white : AlaTheme.textPrimary)
                                            .cornerRadius(3)
                                    }
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 7)
                                .background(isSelected ? Color.white : Color.clear)
                                .cornerRadius(8)
                            }
                        }
                    }
                    .padding(4)
                    .background(Color.white.opacity(0.16))
                    .cornerRadius(10)
                }
            }
            .padding()
            .background(isReadOnly ? AlaTheme.amber : AlaTheme.primary)

            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if let banner = statusBanner {
                        HStack {
                            Image(systemName: statusBannerIsError ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                            Text(banner)
                                .font(.caption.weight(.semibold))
                            Spacer()
                            Button {
                                statusBanner = nil
                                statusBannerIsError = false
                            } label: {
                                Image(systemName: "xmark").font(.caption2)
                            }
                        }
                        .foregroundColor(.white)
                        .padding(10)
                        .background(statusBannerIsError ? Color.red : AlaTheme.secondary)
                        .cornerRadius(8)
                    }

                    if isReadOnly {
                        readOnlyHistoricalContent
                    } else {
                        switch activeStageTab {
                        case "INQUIRY":
                            step1InquiryContent
                        case "APPLICATION":
                            step2ApplicationContent
                        case "OFFICE_REVIEW":
                            step3ReviewContent
                        default:
                            step4SalesFinalContent
                        }
                    }
                }
                .padding()
            }
            .background(AlaTheme.background)
        }
        .navigationTitle(isReadOnly ? "Historical Record" : "Client Workflow")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            activeStageTab = initialCustomer.pipelineStage
            customerViewModel.selectCustomer(customer: initialCustomer)
            if customerViewModel.catalogueMaster.isEmpty {
                customerViewModel.loadCatalogueMaster()
            }
        }
        .sheet(isPresented: $showEndorseSheet) {
            if let cid = customer.id?.int64Value, cid > 0 {
                EndorseCustomerSheet(
                    customerName: customer.fullName,
                    customerViewModel: customerViewModel
                ) { targetSp, notes, onFinished in
                    customerViewModel.endorseCustomer(
                        customerId: cid,
                        targetSalesperson: targetSp,
                        notes: notes
                    ) { ok, msg in
                        let success = ok.boolValue
                        statusBannerIsError = !success
                        statusBanner = msg
                        showEndorseSheet = false
                        onFinished(success)
                    }
                }
            }
        }
        .sheet(isPresented: $showCataloguePicker) {
            CataloguePickerSheet(catalogueList: customerViewModel.catalogueMaster) { selectedModel in
                let fullName = AlaOptions.catalogueFullName(selectedModel)
                customerViewModel.updatePipelineForCustomer(
                    customer: customer,
                    pipelineStage: nil,
                    approvalStatus: nil,
                    approvalNotes: nil,
                    interestedVehicle: fullName,
                    financingBank: nil,
                    contactSource: nil
                ) { _, msg in
                    statusBanner = msg ?? "Interested model set to \(fullName)"
                }
            }
        }
        .sheet(isPresented: $showRecordSale) {
            let parsed = AlaOptions.parseInterestedVehicle(customer.interestedVehicle, catalogue: customerViewModel.catalogueMaster)
            RecordSaleSheet(
                customer: customer,
                customerViewModel: customerViewModel,
                preSelectedMake: parsed.make,
                preSelectedModel: parsed.model,
                preSelectedBank: customer.financingBank
            ) { msg in
                statusBanner = msg
            }
        }
        .sheet(isPresented: $showUploadDoc) {
            UploadDocumentSheet(
                customer: customer,
                customerViewModel: customerViewModel,
                initialDocType: uploadDocType
            ) { msg in
                statusBanner = msg
            }
        }
        .sheet(isPresented: $showScheduleFollowUp) {
            CustomerFollowUpSheet(
                customer: customer,
                customerViewModel: customerViewModel,
                initialFollowUpType: followUpTypeToSet,
                initialNotes: followUpDefaultNotes
            ) { msg in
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

    // MARK: - Read-Only Historical Transactions View (Handed-Over Accounts)
    @ViewBuilder
    private var readOnlyHistoricalContent: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("Historical Transactions Only")
                .font(.subheadline.weight(.bold))
                .foregroundColor(AlaTheme.amberText)
            Text("Active tracking for this customer has been transferred. Editing, follow-ups, and new sales are disabled, while your past transactions remain viewable below.")
                .font(.caption)
                .foregroundColor(Color(red: 0.471, green: 0.208, blue: 0.059))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(AlaTheme.amberBg)
        .cornerRadius(10)
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(AlaTheme.amberBorder, lineWidth: 1))

        if customerViewModel.isLoadingDetails {
            HStack {
                Spacer()
                ProgressView()
                    .tint(AlaTheme.amber)
                    .padding(.vertical, 16)
                Spacer()
            }
        }

        // Historical Vehicle Sales
        VStack(alignment: .leading, spacing: 10) {
            Text("Your Historical Vehicle Sales (\(customerViewModel.customerVehicles.count))")
                .font(.subheadline.weight(.bold))
                .foregroundColor(AlaTheme.textPrimary)

            if customerViewModel.customerVehicles.isEmpty {
                Text("No historical vehicle sales recorded under your account.")
                    .font(.caption)
                    .foregroundColor(AlaTheme.textMuted)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(14)
                    .background(Color.white)
                    .cornerRadius(10)
            } else {
                ForEach(customerViewModel.customerVehicles, id: \.self) { v in
                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            Text("\(v.make) \(v.model)")
                                .font(.subheadline.weight(.bold))
                                .foregroundColor(AlaTheme.textPrimary)
                            Spacer()
                            if let sold = v.soldDate, !sold.isEmpty {
                                Text("Sold: \(sold)")
                                    .font(.caption2.weight(.bold))
                                    .padding(.horizontal, 6)
                                    .padding(.vertical, 2)
                                    .background(Color.green.opacity(0.15))
                                    .foregroundColor(Color(red: 0.082, green: 0.502, blue: 0.239))
                                    .cornerRadius(4)
                            }
                        }
                        let plateOrCs = (v.plateNumber?.isEmpty == false)
                            ? "Plate: \(v.plateNumber!)"
                            : ((v.conductionSticker?.isEmpty == false) ? "CS: \(v.conductionSticker!)" : "No CS / Plate")
                        Text("\(plateOrCs) • Color: \(v.color ?? "N/A") • VSI: \(v.vsiNumber ?? "N/A")")
                            .font(.caption)
                            .foregroundColor(AlaTheme.textMuted)
                        if let bank = v.bank, !bank.isEmpty {
                            Text("Financing Bank: \(bank)")
                                .font(.caption)
                                .foregroundColor(AlaTheme.textMuted)
                        }
                        if let ins = v.insurance, !ins.isEmpty {
                            Text("Insurance: \(ins) (\(v.insuranceDate ?? "—") to \(v.insuranceExpiry ?? "—"))")
                                .font(.caption2)
                                .foregroundColor(AlaTheme.tealDark)
                        }
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color.white)
                    .cornerRadius(10)
                }
            }
        }

        // Historical Documents
        VStack(alignment: .leading, spacing: 10) {
            Text("Your Historical Documents (\(customerViewModel.customerDocuments.count))")
                .font(.subheadline.weight(.bold))
                .foregroundColor(AlaTheme.textPrimary)

            if customerViewModel.customerDocuments.isEmpty {
                Text("No historical documents from your handling period.")
                    .font(.caption)
                    .foregroundColor(AlaTheme.textMuted)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(14)
                    .background(Color.white)
                    .cornerRadius(10)
            } else {
                ForEach(customerViewModel.customerDocuments, id: \.self) { doc in
                    HStack(spacing: 10) {
                        Image(systemName: "doc.text.fill")
                            .foregroundColor(AlaTheme.amber)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(doc.fileName)
                                .font(.caption.weight(.semibold))
                                .foregroundColor(AlaTheme.textPrimary)
                                .lineLimit(1)
                            Text("\(doc.docType) • \(doc.fileSize / 1024) KB")
                                .font(.caption2)
                                .foregroundColor(AlaTheme.textMuted)
                        }
                        Spacer()
                    }
                    .padding(12)
                    .background(Color.white)
                    .cornerRadius(8)
                }
            }
        }
    }

    // MARK: - Step 1: Inquiry
    @ViewBuilder
    private var step1InquiryContent: some View {
        stageIntroCard(
            title: "Step 1: Customer Inquiry & Showroom Selection",
            subtitle: "Select the vehicle model the client is interested in, record lead channel, and schedule test drives or calls.",
            bg: Color.blue.opacity(0.09),
            accent: AlaTheme.primary
        )

        // Lead Source Chips
        VStack(alignment: .leading, spacing: 8) {
            Text("How Client Was Contacted (Lead Source)")
                .font(.subheadline.weight(.bold))
                .foregroundColor(AlaTheme.textPrimary)
            Text("Current: \(customer.contactSource ?? "Walk-in")")
                .font(.caption.weight(.semibold))
                .foregroundColor(AlaTheme.secondary)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 6) {
                    ForEach(AlaOptions.contactSources, id: \.self) { src in
                        let chosen = (customer.contactSource ?? "Walk-in").caseInsensitiveCompare(src) == .orderedSame
                        Button {
                            customerViewModel.updatePipelineForCustomer(
                                customer: customer,
                                pipelineStage: nil,
                                approvalStatus: nil,
                                approvalNotes: nil,
                                interestedVehicle: nil,
                                financingBank: nil,
                                contactSource: src
                            ) { _, _ in
                                statusBanner = "Contact source set to \(src)"
                            }
                        } label: {
                            Text(src)
                                .font(.caption.weight(chosen ? .bold : .medium))
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(chosen ? AlaTheme.secondary : AlaTheme.background)
                                .foregroundColor(chosen ? .white : AlaTheme.textPrimary)
                                .clipShape(Capsule())
                        }
                    }
                }
            }
        }
        .padding(14)
        .background(Color.white)
        .cornerRadius(12)

        // Vehicle of Interest Card (with Catalogue Picker!)
        VStack(alignment: .leading, spacing: 8) {
            Text("Vehicle of Interest")
                .font(.subheadline.weight(.bold))
                .foregroundColor(AlaTheme.textPrimary)

            if let interest = customer.interestedVehicle, !interest.isEmpty {
                let matched = AlaOptions.parseInterestedVehicle(interest, catalogue: customerViewModel.catalogueMaster).matched
                VStack(alignment: .leading, spacing: 6) {
                    HStack {
                        Text(interest)
                            .font(.headline)
                            .foregroundColor(AlaTheme.textPrimary)
                        Spacer()
                        Button("Change Model") {
                            showCataloguePicker = true
                        }
                        .font(.caption.weight(.bold))
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                        .background(AlaTheme.primary.opacity(0.1))
                        .foregroundColor(AlaTheme.primary)
                        .cornerRadius(8)
                    }

                    if let cat = matched {
                        HStack(spacing: 8) {
                            Text(cat.formattedSrp)
                                .font(.subheadline.weight(.heavy))
                                .foregroundColor(AlaTheme.secondary)
                            let stock = cat.availableStockUnits?.intValue ?? 0
                            Text(stock > 0 ? "\(stock) units available" : "Stock on indent")
                                .font(.caption2.weight(.bold))
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(stock > 0 ? Color.green.opacity(0.14) : Color.gray.opacity(0.14))
                                .foregroundColor(stock > 0 ? .green : AlaTheme.textMuted)
                                .cornerRadius(4)
                        }
                        if let promo = cat.promoTag, !promo.isEmpty {
                            Text("Promo: \(promo)")
                                .font(.caption.weight(.medium))
                                .foregroundColor(.orange)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 4)
                                .background(Color.orange.opacity(0.12))
                                .cornerRadius(6)
                        }
                    }
                }
                .padding(14)
                .background(Color.white)
                .cornerRadius(12)
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(AlaTheme.primary.opacity(0.3)))
            } else {
                Button {
                    showCataloguePicker = true
                } label: {
                    HStack(spacing: 12) {
                        Image(systemName: "car.2.fill")
                            .font(.title2)
                            .foregroundColor(AlaTheme.primary)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("No vehicle selected yet")
                                .font(.subheadline.weight(.bold))
                                .foregroundColor(AlaTheme.textPrimary)
                            Text("Tap to browse catalogue & choose vehicle of interest")
                                .font(.caption)
                                .foregroundColor(AlaTheme.textMuted)
                        }
                        Spacer()
                        Text("Browse")
                            .font(.caption.weight(.bold))
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(AlaTheme.primary)
                            .foregroundColor(.white)
                            .cornerRadius(6)
                    }
                    .padding(14)
                    .background(Color.white)
                    .cornerRadius(12)
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(AlaTheme.primary.opacity(0.35)))
                }
            }
        }

        // Inquiry Activities (Test Drive / Call Follow-Up)
        VStack(alignment: .leading, spacing: 10) {
            Text("Inquiry Activities")
                .font(.subheadline.weight(.bold))
            Text("Schedule a phone consultation, showroom visit, or test drive with this client.")
                .font(.caption)
                .foregroundColor(AlaTheme.textMuted)
            HStack(spacing: 10) {
                Button {
                    followUpTypeToSet = "TEST_DRIVE"
                    followUpDefaultNotes = "Test drive appointment for \(customer.interestedVehicle ?? "vehicle")"
                    showScheduleFollowUp = true
                } label: {
                    Label("Test Drive", systemImage: "calendar.badge.plus")
                        .font(.caption.weight(.bold))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(AlaTheme.secondary)
                        .foregroundColor(.white)
                        .cornerRadius(8)
                }

                Button {
                    followUpTypeToSet = "CALL"
                    followUpDefaultNotes = "Call to follow up inquiry on \(customer.interestedVehicle ?? "vehicle")"
                    showScheduleFollowUp = true
                } label: {
                    Label("Call Follow-Up", systemImage: "phone.fill")
                        .font(.caption.weight(.bold))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(AlaTheme.primary)
                        .foregroundColor(.white)
                        .cornerRadius(8)
                }
            }
        }
        .padding(14)
        .background(Color.white)
        .cornerRadius(12)

        // Advance to Step 2
        Button {
            customerViewModel.updatePipelineForCustomer(
                customer: customer,
                pipelineStage: "APPLICATION",
                approvalStatus: nil,
                approvalNotes: nil,
                interestedVehicle: nil,
                financingBank: nil,
                contactSource: nil
            ) { ok, _ in
                if ok.boolValue {
                    activeStageTab = "APPLICATION"
                    statusBanner = "Advanced to Step 2: Financing Application!"
                }
            }
        } label: {
            Text("Advance to Step 2: Financing Application →")
                .font(.subheadline.weight(.bold))
                .frame(maxWidth: .infinity)
                .padding(.vertical, 14)
                .background(AlaTheme.primary)
                .foregroundColor(.white)
                .cornerRadius(10)
        }
    }

    // MARK: - Step 2: Application (Mandatory KYC Checklist & Bank Picker)
    @ViewBuilder
    private var step2ApplicationContent: some View {
        let docs = customerViewModel.customerDocuments
        let hasGovId = docs.contains { $0.docType == "GOV_ID" }
        let hasIncome = docs.contains { $0.docType == "PROOF_OF_INCOME" }
        let hasBankApp = docs.contains { $0.docType == "BANK_APPLICATION" }
        let completedCount = [hasGovId, hasIncome, hasBankApp].filter { $0 }.count

        stageIntroCard(
            title: "Step 2: Financing Application & Requirements",
            subtitle: "Collect and attach mandatory financing documents before submitting to the office for credit evaluation.",
            bg: Color.orange.opacity(0.12),
            accent: .orange
        )

        // Mandatory 3-Item Checklist
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Mandatory Financing Checklist")
                    .font(.subheadline.weight(.bold))
                Spacer()
                Text("\(completedCount) of 3 Complete")
                    .font(.caption.weight(.bold))
                    .foregroundColor(completedCount == 3 ? .green : .orange)
            }

            RequirementRowCard(
                title: "Government-Issued Valid ID",
                subtitle: "Passport, Driver's License, or UMID",
                isUploaded: hasGovId,
                docFileName: docs.first(where: { $0.docType == "GOV_ID" })?.fileName
            ) {
                uploadDocType = "GOV_ID"
                showUploadDoc = true
            }

            RequirementRowCard(
                title: "Proof of Income / ITR",
                subtitle: "Latest 3 months payslips or BIR Form 2316",
                isUploaded: hasIncome,
                docFileName: docs.first(where: { $0.docType == "PROOF_OF_INCOME" })?.fileName
            ) {
                uploadDocType = "PROOF_OF_INCOME"
                showUploadDoc = true
            }

            RequirementRowCard(
                title: "Bank Financing Application",
                subtitle: "Signed auto loan application form",
                isUploaded: hasBankApp,
                docFileName: docs.first(where: { $0.docType == "BANK_APPLICATION" })?.fileName
            ) {
                uploadDocType = "BANK_APPLICATION"
                showUploadDoc = true
            }

            Button {
                uploadDocType = "OTHER"
                showUploadDoc = true
            } label: {
                Text("+ Upload Supporting Documents (Proof of Billing, Co-Maker)")
                    .font(.caption.weight(.bold))
                    .foregroundColor(AlaTheme.primary)
            }
            .padding(.top, 2)
        }
        .padding(14)
        .background(Color.white)
        .cornerRadius(12)

        // Attached Documents List
        documentsListCard(title: "Attached Documents (\(docs.count))", badge: "UPLOADED", allowUpload: true)

        // Preferred Financing Bank Chips
        VStack(alignment: .leading, spacing: 8) {
            Text("Preferred Financing Bank")
                .font(.subheadline.weight(.bold))
            Text("Current: \(customer.financingBank ?? "No bank selected")")
                .font(.caption.weight(.semibold))
                .foregroundColor(AlaTheme.primary)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 6) {
                    ForEach(AlaOptions.banks, id: \.self) { bank in
                        let chosen = (customer.financingBank ?? "").caseInsensitiveCompare(bank) == .orderedSame
                        Button {
                            customerViewModel.updatePipelineForCustomer(
                                customer: customer,
                                pipelineStage: nil,
                                approvalStatus: nil,
                                approvalNotes: nil,
                                interestedVehicle: nil,
                                financingBank: bank,
                                contactSource: nil
                            ) { _, _ in
                                statusBanner = "Bank set to \(bank)"
                            }
                        } label: {
                            Text(bank)
                                .font(.caption.weight(chosen ? .bold : .medium))
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(chosen ? AlaTheme.primary : AlaTheme.background)
                                .foregroundColor(chosen ? .white : AlaTheme.textPrimary)
                                .clipShape(Capsule())
                        }
                    }
                }
            }
        }
        .padding(14)
        .background(Color.white)
        .cornerRadius(12)

        // Submit to Office Review
        Button {
            customerViewModel.updatePipelineForCustomer(
                customer: customer,
                pipelineStage: "OFFICE_REVIEW",
                approvalStatus: "UNDER_REVIEW",
                approvalNotes: "Submitted for credit committee review",
                interestedVehicle: nil,
                financingBank: nil,
                contactSource: nil
            ) { ok, _ in
                if ok.boolValue {
                    activeStageTab = "OFFICE_REVIEW"
                    statusBanner = "Submitted to Office for Review!"
                }
            }
        } label: {
            Text("Submit Application for Office Review →")
                .font(.subheadline.weight(.bold))
                .frame(maxWidth: .infinity)
                .padding(.vertical, 14)
                .background(Color.orange)
                .foregroundColor(.white)
                .cornerRadius(10)
        }
    }

    // MARK: - Step 3: Office Review
    @ViewBuilder
    private var step3ReviewContent: some View {
        let isApproved = customer.approvalStatus == "APPROVED"
        let statusInfo: (Color, String, String) = {
            switch customer.approvalStatus {
            case "APPROVED":
                return (.green, "APPLICATION APPROVED", "Credit committee has approved this application. You may now finalize vehicle assignment and release.")
            case "ADDITIONAL_DOCS_NEEDED":
                return (.orange, "ADDITIONAL DOCUMENTS NEEDED", "The office requested further documents or guarantor details before approval can be granted.")
            case "REJECTED":
                return (.red, "APPLICATION DECLINED", "The financing application was not approved by the credit committee.")
            default:
                return (AlaTheme.primary, "UNDER OFFICE REVIEW", "Financing documents are currently being evaluated by credit officers.")
            }
        }()

        stageIntroCard(
            title: "Step 3: Office Review & Approval",
            subtitle: "The branch credit committee reviews submitted KYC & financing requirements and decides on application approval.",
            bg: Color.purple.opacity(0.1),
            accent: .purple
        )

        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(statusInfo.1)
                    .font(.subheadline.weight(.heavy))
                    .foregroundColor(statusInfo.0)
                Spacer()
                Button("Change Status") {
                    showReviewSheet = true
                }
                .font(.caption.weight(.bold))
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(statusInfo.0)
                .foregroundColor(.white)
                .cornerRadius(6)
            }
            Text(statusInfo.2)
                .font(.caption)
                .foregroundColor(AlaTheme.textPrimary)
        }
        .padding(14)
        .background(statusInfo.0.opacity(0.1))
        .cornerRadius(12)
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(statusInfo.0.opacity(0.45), lineWidth: 1.5))

        VStack(alignment: .leading, spacing: 6) {
            Text("Office Review Notes & Instructions")
                .font(.subheadline.weight(.bold))
            Text((customer.approvalNotes?.isEmpty == false) ? customer.approvalNotes! : "No review notes logged yet.")
                .font(.caption)
                .foregroundColor((customer.approvalNotes?.isEmpty == false) ? AlaTheme.textPrimary : AlaTheme.textMuted)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(10)
                .background(AlaTheme.background)
                .cornerRadius(8)
        }
        .padding(14)
        .background(Color.white)
        .cornerRadius(12)

        documentsListCard(title: "Uploaded KYC & Financing Documents (\(customerViewModel.customerDocuments.count))", badge: "VERIFIED", allowUpload: false)

        Button {
            customerViewModel.updatePipelineForCustomer(
                customer: customer,
                pipelineStage: "SALES_FINAL",
                approvalStatus: nil,
                approvalNotes: nil,
                interestedVehicle: nil,
                financingBank: nil,
                contactSource: nil
            ) { ok, _ in
                if ok.boolValue {
                    activeStageTab = "SALES_FINAL"
                    statusBanner = "Proceeding to Step 4: Final Sale!"
                }
            }
        } label: {
            Text(isApproved ? "Proceed to Step 4: Final Sale & Unit Release →" : "Approval Required to Proceed to Final Sale")
                .font(.subheadline.weight(.bold))
                .frame(maxWidth: .infinity)
                .padding(.vertical, 14)
                .background(isApproved ? Color.green : Color.gray.opacity(0.4))
                .foregroundColor(.white)
                .cornerRadius(10)
        }
        .disabled(!isApproved)
    }

    // MARK: - Step 4: Sales Final
    @ViewBuilder
    private var step4SalesFinalContent: some View {
        stageIntroCard(
            title: "Step 4: Sales Final & Vehicle Delivery",
            subtitle: "Release details, CS/Plate numbers, and comprehensive insurance policies for this client.",
            bg: Color.green.opacity(0.12),
            accent: .green
        )

        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Purchased Vehicles (\(customerViewModel.customerVehicles.count))")
                    .font(.subheadline.weight(.bold))
                Spacer()
                if customerViewModel.isLoadingDetails {
                    ProgressView()
                }
                Button {
                    showRecordSale = true
                } label: {
                    Label("Record Sale", systemImage: "plus")
                        .font(.caption.weight(.bold))
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                        .background(AlaTheme.secondary)
                        .foregroundColor(.white)
                        .cornerRadius(8)
                }
            }

            if customerViewModel.customerVehicles.isEmpty {
                VStack(spacing: 8) {
                    Image(systemName: "car.fill")
                        .font(.title2)
                        .foregroundColor(AlaTheme.textMuted.opacity(0.5))
                    Text("No vehicle sale recorded yet for this client.")
                        .font(.caption)
                        .foregroundColor(AlaTheme.textMuted)
                    Button("Record Final Vehicle Sale") {
                        showRecordSale = true
                    }
                    .font(.caption.weight(.bold))
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(AlaTheme.secondary)
                    .foregroundColor(.white)
                    .cornerRadius(8)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 16)
            } else {
                ForEach(customerViewModel.customerVehicles, id: \.self) { v in
                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            Text("\(v.make) \(v.model)")
                                .font(.subheadline.weight(.bold))
                                .foregroundColor(AlaTheme.primary)
                            Spacer()
                            if let sold = v.soldDate, !sold.isEmpty {
                                Text("Sold: \(sold)")
                                    .font(.caption2.weight(.bold))
                                    .padding(.horizontal, 6)
                                    .padding(.vertical, 2)
                                    .background(Color.green.opacity(0.15))
                                    .foregroundColor(.green)
                                    .cornerRadius(4)
                            }
                        }
                        let idTag = (v.plateNumber?.isEmpty == false)
                            ? "Plate: \(v.plateNumber!)"
                            : ((v.conductionSticker?.isEmpty == false) ? "CS: \(v.conductionSticker!)" : "No CS / Plate")
                        Text("\(idTag) • Color: \(v.color ?? "N/A") • VSI: \(v.vsiNumber ?? "Pending")")
                            .font(.caption)
                            .foregroundColor(AlaTheme.textMuted)
                        if let bank = v.bank, !bank.isEmpty {
                            Text("Bank: \(bank)")
                                .font(.caption)
                                .foregroundColor(AlaTheme.textMuted)
                        }
                        if let ins = v.insurance, !ins.isEmpty {
                            Text("Insurance: \(ins) (Exp: \(v.insuranceExpiry ?? "N/A"))")
                                .font(.caption)
                                .foregroundColor(AlaTheme.secondary)
                        }
                        Button("Update Insurance") {
                            insuranceVehicle = v
                        }
                        .font(.caption.weight(.bold))
                        .foregroundColor(AlaTheme.primary)
                    }
                    .padding(12)
                    .background(AlaTheme.background)
                    .cornerRadius(10)
                }
            }
        }
        .padding(14)
        .background(Color.white)
        .cornerRadius(12)

        documentsListCard(title: "Documents & Delivery Records (\(customerViewModel.customerDocuments.count))", badge: "UPLOADED", allowUpload: true)

        Button {
            followUpTypeToSet = "INSURANCE_RENEWAL"
            followUpDefaultNotes = "Post-delivery follow-up for \(customer.fullName)"
            showScheduleFollowUp = true
        } label: {
            Label("Schedule Post-Sale Follow-Up", systemImage: "calendar.badge.plus")
                .font(.subheadline.weight(.semibold))
                .frame(maxWidth: .infinity)
                .padding(.vertical, 12)
                .background(Color.white)
                .foregroundColor(AlaTheme.primary)
                .cornerRadius(10)
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(AlaTheme.primary.opacity(0.4)))
        }
    }

    private func stageIntroCard(title: String, subtitle: String, bg: Color, accent: Color) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.subheadline.weight(.bold))
                .foregroundColor(accent)
            Text(subtitle)
                .font(.caption)
                .foregroundColor(AlaTheme.textPrimary.opacity(0.8))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(bg)
        .cornerRadius(10)
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(accent.opacity(0.3)))
    }

    private func documentsListCard(title: String, badge: String, allowUpload: Bool) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(title)
                    .font(.subheadline.weight(.bold))
                Spacer()
                if allowUpload {
                    Button("+ Upload File") {
                        uploadDocType = "OTHER"
                        showUploadDoc = true
                    }
                    .font(.caption.weight(.bold))
                    .foregroundColor(AlaTheme.primary)
                }
            }
            if customerViewModel.customerDocuments.isEmpty {
                Text("No documents uploaded yet.")
                    .font(.caption)
                    .foregroundColor(AlaTheme.textMuted)
            } else {
                ForEach(customerViewModel.customerDocuments, id: \.self) { doc in
                    HStack {
                        Image(systemName: "checkmark.circle.fill")
                            .foregroundColor(.green)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(doc.fileName)
                                .font(.caption.weight(.semibold))
                                .lineLimit(1)
                            Text("\(doc.docType) • \(doc.fileSize / 1024) KB")
                                .font(.caption2)
                                .foregroundColor(AlaTheme.textMuted)
                        }
                        Spacer()
                        Text(badge)
                            .font(.system(size: 9, weight: .bold))
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(Color.green.opacity(0.14))
                            .foregroundColor(.green)
                            .cornerRadius(4)
                    }
                    .padding(10)
                    .background(AlaTheme.background)
                    .cornerRadius(8)
                }
            }
        }
        .padding(14)
        .background(Color.white)
        .cornerRadius(12)
    }
}

struct RequirementRowCard: View {
    let title: String
    let subtitle: String
    let isUploaded: Bool
    let docFileName: String?
    let onUpload: () -> Void

    var body: some View {
        HStack(spacing: 10) {
            Image(systemName: isUploaded ? "checkmark.circle.fill" : "info.circle")
                .foregroundColor(isUploaded ? .green : AlaTheme.textMuted)
                .font(.title3)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.caption.weight(.bold))
                    .foregroundColor(isUploaded ? .green : AlaTheme.textPrimary)
                Text(isUploaded && !nullOrEmpty ? "Attached: \(docFileName!)" : subtitle)
                    .font(.caption2)
                    .foregroundColor(isUploaded ? .green.opacity(0.85) : AlaTheme.textMuted)
                    .lineLimit(1)
            }
            Spacer()
            Button(isUploaded ? "Re-upload" : "Upload", action: onUpload)
                .font(.caption2.weight(.bold))
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(isUploaded ? Color.green : AlaTheme.primary)
                .foregroundColor(.white)
                .cornerRadius(6)
        }
        .padding(10)
        .background(isUploaded ? Color.green.opacity(0.08) : AlaTheme.background)
        .cornerRadius(8)
        .overlay(RoundedRectangle(cornerRadius: 8).stroke(isUploaded ? Color.green.opacity(0.35) : Color.gray.opacity(0.2)))
    }

    private var nullOrEmpty: Bool {
        docFileName?.isEmpty ?? true
    }
}

private struct IdentifiableVehicle: Identifiable {
    let vehicle: Vehicle
    var id: String { "\(vehicle.id?.int64Value ?? 0)-\(vehicle.displayTitle)" }
}

// =========================================================================
// ADD NEW CLIENT LEAD SHEET (with Car Selection Catalogue Picker & Chips!)
// =========================================================================
struct AddCustomerSheet: View {
    @ObservedViewModel var customerViewModel: CustomerViewModel
    var onSaved: ((String) -> Void)? = nil
    @Environment(\.dismiss) private var dismiss

    @State private var firstName = ""
    @State private var lastName = ""
    @State private var contactNumber = ""
    @State private var email = ""
    @State private var address = ""
    @State private var selectedCatalogueItem: VehicleCatalogueMaster?
    @State private var interestedVehicle = ""
    @State private var showCataloguePicker = false
    @State private var financingBank = ""
    @State private var contactSource = "Walk-in"
    @State private var customContactSource = ""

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

                Section("Vehicle of Interest") {
                    if let item = selectedCatalogueItem {
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text(item.make.uppercased())
                                    .font(.caption2.weight(.bold))
                                    .foregroundColor(.white)
                                    .padding(.horizontal, 6)
                                    .padding(.vertical, 2)
                                    .background(AlaTheme.primary)
                                    .cornerRadius(4)
                                Text(item.model + (item.variant.map { " \($0)" } ?? ""))
                                    .font(.subheadline.weight(.bold))
                                Spacer()
                                Button("Change") {
                                    showCataloguePicker = true
                                }
                                .font(.caption.weight(.bold))
                            }
                            if item.srp > 0 {
                                HStack(spacing: 8) {
                                    Text(item.formattedSrp)
                                        .font(.caption.weight(.bold))
                                        .foregroundColor(AlaTheme.secondary)
                                    let stock = item.availableStockUnits?.intValue ?? 0
                                    Text(stock > 0 ? "\(stock) in stock" : "Showroom unit")
                                        .font(.caption2)
                                        .foregroundColor(AlaTheme.textMuted)
                                }
                            }
                        }
                        .padding(.vertical, 2)

                        Button("Clear Vehicle Selection", role: .destructive) {
                            selectedCatalogueItem = nil
                            interestedVehicle = ""
                        }
                        .font(.caption)
                    } else {
                        Button {
                            showCataloguePicker = true
                        } label: {
                            HStack {
                                Image(systemName: "car.2.fill")
                                    .foregroundColor(AlaTheme.primary)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Select Vehicle from Catalogue")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(AlaTheme.primary)
                                    Text("Browse brands, models, SRP & live stock")
                                        .font(.caption)
                                        .foregroundColor(AlaTheme.textMuted)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.caption)
                                    .foregroundColor(AlaTheme.textMuted)
                            }
                        }
                        TextField("Or type vehicle manually", text: $interestedVehicle)
                    }
                }

                Section("How was client contacted? *") {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(AlaOptions.contactSources, id: \.self) { src in
                                let selected = contactSource == src
                                Button {
                                    contactSource = src
                                } label: {
                                    Text(src)
                                        .font(.caption.weight(selected ? .bold : .medium))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 6)
                                        .background(selected ? AlaTheme.primary : AlaTheme.background)
                                        .foregroundColor(selected ? .white : AlaTheme.textPrimary)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(.vertical, 4)
                    }
                    if contactSource == "Others" {
                        TextField("Specify source (e.g. Viber, Instagram)", text: $customContactSource)
                    }
                }

                Section("Preferred Financing Bank") {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(AlaOptions.banks, id: \.self) { b in
                                let selected = financingBank.caseInsensitiveCompare(b) == .orderedSame
                                Button {
                                    financingBank = selected ? "" : b
                                } label: {
                                    Text(b)
                                        .font(.caption.weight(selected ? .bold : .medium))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 6)
                                        .background(selected ? AlaTheme.secondary : AlaTheme.background)
                                        .foregroundColor(selected ? .white : AlaTheme.textPrimary)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(.vertical, 4)
                    }
                    TextField("Or type bank name", text: $financingBank)
                }
            }
            .navigationTitle("Record New Client Lead")
            .navigationBarTitleDisplayMode(.inline)
            .onAppear {
                if customerViewModel.catalogueMaster.isEmpty {
                    customerViewModel.loadCatalogueMaster()
                }
            }
            .sheet(isPresented: $showCataloguePicker) {
                CataloguePickerSheet(catalogueList: customerViewModel.catalogueMaster) { item in
                    selectedCatalogueItem = item
                    interestedVehicle = AlaOptions.catalogueFullName(item)
                }
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save Lead") {
                        let finalSource = (contactSource == "Others" && !customContactSource.trimmingCharacters(in: .whitespaces).isEmpty)
                            ? customContactSource.trimmingCharacters(in: .whitespaces)
                            : contactSource
                        let trimmedVehicle = interestedVehicle.trimmingCharacters(in: .whitespaces)
                        let trimmedBank = financingBank.trimmingCharacters(in: .whitespaces)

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
                            address: address.trimmingCharacters(in: .whitespaces).isEmpty ? nil : address.trimmingCharacters(in: .whitespaces),
                            address2: nil,
                            city: nil,
                            province: nil,
                            postal: nil,
                            email: email.trimmingCharacters(in: .whitespaces).isEmpty ? nil : email.trimmingCharacters(in: .whitespaces),
                            contactNumber: contactNumber.trimmingCharacters(in: .whitespaces).isEmpty ? nil : contactNumber.trimmingCharacters(in: .whitespaces),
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
                            interestedVehicle: trimmedVehicle.isEmpty ? nil : trimmedVehicle,
                            financingBank: trimmedBank.isEmpty ? nil : trimmedBank,
                            contactSource: finalSource,
                            createdByUserId: nil,
                            ownerUserId: nil,
                            ownerSalespersonId: nil,
                            accessLevel: "ACTIVE_OWNER",
                            ownerName: nil,
                            handedOverAt: nil,
                            handedOverToName: nil,
                            vehicles: [],
                            isSynced: false
                        )
                        customerViewModel.saveCustomer(
                            customer: newCust,
                            onConflict: { _ in
                                dismiss()
                            },
                            onDone: { _ in
                                onSaved?("Client lead saved to your universe!")
                                dismiss()
                            }
                        )
                    }
                    .disabled(firstName.trimmingCharacters(in: .whitespaces).isEmpty || lastName.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
    }
}

// =========================================================================
// DUPLICATE CUSTOMER WARNING & REQUEST FOR HANDLING SHEET (Parity w/ Android)
// =========================================================================
struct DuplicateCustomerWarningSheet: View {
    let conflict: DuplicateCustomerConflict
    let onDismiss: () -> Void
    let onSubmitRequest: (String, @escaping (Bool, String) -> Void) -> Void

    @State private var reason = ""
    @State private var isSubmitting = false
    @State private var submitError: String?

    private var canRequest: Bool {
        conflict.canRequestHandling && conflict.existingCustomerId > 0
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    HStack(alignment: .top, spacing: 10) {
                        Image(systemName: "exclamationmark.triangle.fill")
                            .font(.title3)
                            .foregroundColor(.orange)
                        VStack(alignment: .leading, spacing: 6) {
                            Text("Customer Already Handled")
                                .font(.headline)
                                .foregroundColor(AlaTheme.amberText)
                            Text(conflict.message)
                                .font(.subheadline)
                                .foregroundColor(Color(red: 0.471, green: 0.208, blue: 0.059))
                        }
                    }
                    .padding(.vertical, 4)
                    .listRowBackground(AlaTheme.amberBg)

                    if let phone = conflict.matchedPhone, !phone.isEmpty {
                        LabeledContent("Matched Phone", value: phone)
                    }
                }

                if let err = submitError {
                    Section {
                        Text(err)
                            .font(.footnote)
                            .foregroundColor(.red)
                    }
                }

                if canRequest {
                    Section(
                        header: Text("Request for Handling"),
                        footer: Text("Need to handle this customer (e.g., customer visited your branch)? File a Request for Handling for Web Admin authorization.")
                    ) {
                        TextField("Reason for Handling Request *", text: $reason, axis: .vertical)
                            .lineLimit(3...6)
                            .disabled(isSubmitting)
                    }
                }
            }
            .navigationTitle("Duplicate Customer")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if canRequest {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Close", action: onDismiss)
                            .disabled(isSubmitting)
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(isSubmitting ? "Filing..." : "File Request") {
                            let trimmed = reason.trimmingCharacters(in: .whitespacesAndNewlines)
                            guard !trimmed.isEmpty else { return }
                            submitError = nil
                            isSubmitting = true
                            onSubmitRequest(trimmed) { ok, msg in
                                isSubmitting = false
                                if !ok {
                                    submitError = msg
                                }
                            }
                        }
                        .disabled(reason.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || isSubmitting)
                    }
                } else {
                    ToolbarItem(placement: .confirmationAction) {
                        Button("OK", action: onDismiss)
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}

// =========================================================================
// ENDORSE CUSTOMER HANDOVER SHEET (Parity w/ Android)
// =========================================================================
struct EndorseCustomerSheet: View {
    let customerName: String
    @ObservedViewModel var customerViewModel: CustomerViewModel
    let onConfirm: (SalespersonDirectoryItem, String?, @escaping (Bool) -> Void) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var search = ""
    @State private var selectedSp: SalespersonDirectoryItem?
    @State private var notes = ""
    @State private var isSubmitting = false

    private var filteredSalespeople: [SalespersonDirectoryItem] {
        let q = search.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if q.isEmpty { return customerViewModel.salespersonDirectory }
        return customerViewModel.salespersonDirectory.filter { sp in
            sp.fullName.lowercased().contains(q) ||
            (sp.branchName ?? "").lowercased().contains(q)
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                VStack(alignment: .leading, spacing: 10) {
                    Text(customerName)
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(AlaTheme.primary)

                    Text("Single-owner handover: Active tracking will move to the chosen salesperson. Your past transactions will remain viewable in Read-Only mode.")
                        .font(.caption)
                        .foregroundColor(Color(red: 0.471, green: 0.208, blue: 0.059))
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(10)
                        .background(AlaTheme.amberBg)
                        .cornerRadius(8)
                        .overlay(RoundedRectangle(cornerRadius: 8).stroke(AlaTheme.amberBorder, lineWidth: 1))

                    HStack {
                        Image(systemName: "magnifyingglass")
                            .foregroundColor(AlaTheme.textMuted)
                        TextField("Search salesperson or branch...", text: $search)
                            .textInputAutocapitalization(.never)
                        if !search.isEmpty {
                            Button { search = "" } label: {
                                Image(systemName: "xmark.circle.fill")
                                    .foregroundColor(AlaTheme.textMuted)
                            }
                        }
                    }
                    .padding(10)
                    .background(Color.white)
                    .cornerRadius(10)
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.gray.opacity(0.25)))
                }
                .padding()
                .background(AlaTheme.background)

                if filteredSalespeople.isEmpty {
                    VStack(spacing: 10) {
                        Spacer()
                        Image(systemName: "person.2.slash")
                            .font(.system(size: 36))
                            .foregroundColor(AlaTheme.textMuted.opacity(0.5))
                        Text("No other active salespeople found.")
                            .font(.subheadline)
                            .foregroundColor(AlaTheme.textMuted)
                        Button {
                            customerViewModel.loadSalespersonDirectory()
                        } label: {
                            Label("Refresh Directory", systemImage: "arrow.clockwise")
                                .font(.caption.weight(.semibold))
                        }
                        Spacer()
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(AlaTheme.background)
                } else {
                    List {
                        ForEach(filteredSalespeople, id: \.id) { sp in
                            let isSelected = selectedSp?.id == sp.id
                            Button {
                                selectedSp = sp
                            } label: {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(sp.fullName)
                                            .font(.subheadline.weight(.bold))
                                            .foregroundColor(AlaTheme.textPrimary)
                                        Text(sp.branchName ?? "Branch")
                                            .font(.caption)
                                            .foregroundColor(AlaTheme.textMuted)
                                    }
                                    Spacer()
                                    if isSelected {
                                        Image(systemName: "checkmark.circle.fill")
                                            .foregroundColor(AlaTheme.primary)
                                    }
                                }
                                .padding(10)
                                .background(isSelected ? AlaTheme.primary.opacity(0.12) : Color.white)
                                .cornerRadius(8)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 8)
                                        .stroke(isSelected ? AlaTheme.primary : Color.gray.opacity(0.2), lineWidth: 1)
                                )
                            }
                            .buttonStyle(.plain)
                            .listRowSeparator(.hidden)
                            .listRowBackground(Color.clear)
                            .listRowInsets(EdgeInsets(top: 4, leading: 16, bottom: 4, trailing: 16))
                        }
                    }
                    .listStyle(.plain)
                    .background(AlaTheme.background)
                }

                VStack(alignment: .leading, spacing: 6) {
                    Text("Handover Notes (Optional)")
                        .font(.caption.weight(.semibold))
                        .foregroundColor(AlaTheme.textMuted)
                    TextField("e.g., Transferred per client request", text: $notes)
                        .padding(10)
                        .background(Color.white)
                        .cornerRadius(8)
                        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.gray.opacity(0.25)))
                }
                .padding()
                .background(AlaTheme.background)
            }
            .navigationTitle("Endorse Customer Handover")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                        .disabled(isSubmitting)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(isSubmitting ? "Transferring..." : "Confirm Handover") {
                        guard let sp = selectedSp else { return }
                        isSubmitting = true
                        let trimmedNotes = notes.trimmingCharacters(in: .whitespacesAndNewlines)
                        onConfirm(sp, trimmedNotes.isEmpty ? nil : trimmedNotes) { _ in
                            isSubmitting = false
                        }
                    }
                    .disabled(selectedSp == nil || isSubmitting)
                }
            }
        }
    }
}

// =========================================================================
// RECORD VEHICLE SALE SHEET (with Catalogue Picker & Quick Chips!)
// =========================================================================
struct RecordSaleSheet: View {
    let customer: Customer
    @ObservedViewModel var customerViewModel: CustomerViewModel
    var preSelectedMake: String? = nil
    var preSelectedModel: String? = nil
    var preSelectedBank: String? = nil
    let onComplete: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var selectedCatalogueItem: VehicleCatalogueMaster?
    @State private var showCataloguePicker = false
    @State private var isManualEntry = false
    @State private var make = ""
    @State private var model = ""
    @State private var color = "White"
    @State private var conductionSticker = ""
    @State private var plateNumber = ""
    @State private var vsiNumber = ""
    @State private var bank = "BDO Unibank"
    @State private var soldDate = Date()
    @State private var insurance = "Standard Insurance"
    @State private var insuranceDate = Date()
    @State private var insuranceExpiry = Calendar.current.date(byAdding: .year, value: 1, to: Date()) ?? Date()
    @State private var notes = ""
    @State private var isSubmitting = false

    private let dateFormatter: DateFormatter = {
        let df = DateFormatter()
        df.dateFormat = "yyyy-MM-dd"
        return df
    }()

    var body: some View {
        NavigationStack {
            Form {
                Section("Client: \(customer.fullName)") {
                    if let item = selectedCatalogueItem {
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text(item.make.uppercased())
                                    .font(.caption2.weight(.bold))
                                    .foregroundColor(.white)
                                    .padding(.horizontal, 6)
                                    .padding(.vertical, 2)
                                    .background(AlaTheme.primary)
                                    .cornerRadius(4)
                                Text("\(item.model) \(item.variant ?? "")".trimmingCharacters(in: .whitespaces))
                                    .font(.subheadline.weight(.bold))
                                Spacer()
                                Button("Change") { showCataloguePicker = true }
                                    .font(.caption.weight(.bold))
                            }
                            if item.srp > 0 {
                                HStack(spacing: 8) {
                                    Text(item.formattedSrp)
                                        .font(.caption.weight(.bold))
                                        .foregroundColor(AlaTheme.secondary)
                                    let stock = item.availableStockUnits?.intValue ?? 0
                                    Text(stock > 0 ? "\(stock) in stock" : "Showroom unit")
                                        .font(.caption2)
                                        .foregroundColor(AlaTheme.textMuted)
                                }
                            }
                        }
                        Toggle("Edit make/model manually", isOn: $isManualEntry)
                            .font(.caption)
                    } else {
                        Button {
                            showCataloguePicker = true
                        } label: {
                            HStack {
                                Image(systemName: "car.2.fill").foregroundColor(AlaTheme.primary)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Select Vehicle from Catalogue *")
                                        .font(.subheadline.weight(.bold))
                                        .foregroundColor(AlaTheme.primary)
                                    Text("Tap to choose model, variant & live stock")
                                        .font(.caption)
                                        .foregroundColor(AlaTheme.textMuted)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").font(.caption)
                            }
                        }
                        Toggle("Enter vehicle manually", isOn: $isManualEntry)
                            .font(.caption)
                    }

                    if isManualEntry {
                        TextField("Make / Brand * (e.g. CHERY)", text: $make)
                        TextField("Model Name * (e.g. Tiggo 7 Pro)", text: $model)
                    }
                }

                Section("Unit & Registration") {
                    TextField("Conduction Sticker (CS #)", text: $conductionSticker)
                    TextField("Plate Number (if available)", text: $plateNumber)
                    TextField("Color", text: $color)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(AlaOptions.colors, id: \.self) { c in
                                Button { color = c } label: {
                                    Text(c)
                                        .font(.caption2.weight(.semibold))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(color.caseInsensitiveCompare(c) == .orderedSame ? AlaTheme.primary : AlaTheme.background)
                                        .foregroundColor(color.caseInsensitiveCompare(c) == .orderedSame ? .white : AlaTheme.textPrimary)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                    TextField("Vehicle Sales Invoice (VSI #)", text: $vsiNumber)
                    DatePicker("Sold Date", selection: $soldDate, displayedComponents: .date)
                }

                Section("Financing Bank") {
                    TextField("Financing Bank / Cash", text: $bank)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(AlaOptions.banks, id: \.self) { b in
                                Button { bank = b } label: {
                                    Text(b)
                                        .font(.caption2.weight(.semibold))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(bank.caseInsensitiveCompare(b) == .orderedSame ? AlaTheme.primary : AlaTheme.background)
                                        .foregroundColor(bank.caseInsensitiveCompare(b) == .orderedSame ? .white : AlaTheme.textPrimary)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }

                Section("Insurance & Notes") {
                    TextField("Insurance Provider", text: $insurance)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(AlaOptions.insurers, id: \.self) { ins in
                                Button { insurance = ins } label: {
                                    Text(ins)
                                        .font(.caption2.weight(.semibold))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(insurance.caseInsensitiveCompare(ins) == .orderedSame ? AlaTheme.secondary : AlaTheme.background)
                                        .foregroundColor(insurance.caseInsensitiveCompare(ins) == .orderedSame ? .white : AlaTheme.textPrimary)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                    DatePicker("Insurance Start Date", selection: $insuranceDate, displayedComponents: .date)
                    DatePicker("Insurance Expiry", selection: $insuranceExpiry, displayedComponents: .date)
                    TextField("Delivery Notes", text: $notes, axis: .vertical)
                        .lineLimit(2...4)
                }
            }
            .navigationTitle("Record Vehicle Sale")
            .navigationBarTitleDisplayMode(.inline)
            .sheet(isPresented: $showCataloguePicker) {
                CataloguePickerSheet(catalogueList: customerViewModel.catalogueMaster) { item in
                    selectedCatalogueItem = item
                    make = item.make
                    model = [item.model, item.variant].compactMap { $0?.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }.joined(separator: " ")
                }
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(isSubmitting ? "Saving..." : "Submit") {
                        guard let cid = customer.id?.int64Value else {
                            onComplete("Sync customer online before recording sale.")
                            dismiss()
                            return
                        }
                        isSubmitting = true
                        let soldStr = dateFormatter.string(from: soldDate)
                        let insStartStr = dateFormatter.string(from: insuranceDate)
                        let expStr = dateFormatter.string(from: insuranceExpiry)
                        let req = VehicleSaleRequest(
                            customerId: cid,
                            vehicleId: nil,
                            make: make.trimmingCharacters(in: .whitespaces),
                            model: model.trimmingCharacters(in: .whitespaces),
                            year: nil,
                            color: color.trimmingCharacters(in: .whitespaces).isEmpty ? nil : color.trimmingCharacters(in: .whitespaces),
                            bodyType: selectedCatalogueItem?.bodyType,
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
                            insuranceDate: insurance.isEmpty ? nil : insStartStr,
                            insuranceExpiry: insurance.isEmpty ? nil : expStr,
                            notes: notes.isEmpty ? nil : notes
                        )
                        customerViewModel.recordSale(request: req) { _, msg in
                            isSubmitting = false
                            onComplete(msg ?? "Sale recorded")
                            dismiss()
                        }
                    }
                    .disabled(isSubmitting || make.trimmingCharacters(in: .whitespaces).isEmpty || model.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .onAppear {
                let allCatalogue = customerViewModel.catalogueMaster.isEmpty
                    ? AlaSalesRepository.companion.DEFAULT_SHOWROOM_CATALOGUE
                    : customerViewModel.catalogueMaster
                if let pm = preSelectedMake, let pmod = preSelectedModel {
                    make = pm
                    model = pmod
                    selectedCatalogueItem = allCatalogue.first { item in
                        item.make.caseInsensitiveCompare(pm) == .orderedSame &&
                        (item.model.caseInsensitiveCompare(pmod) == .orderedSame ||
                         "\(item.model) \(item.variant ?? "")".trimmingCharacters(in: .whitespaces).caseInsensitiveCompare(pmod) == .orderedSame)
                    }
                }
                if let pb = preSelectedBank, !pb.isEmpty {
                    bank = pb
                } else if let cb = customer.financingBank, !cb.isEmpty {
                    bank = cb
                }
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
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(AlaOptions.insurers, id: \.self) { ins in
                                Button { insurance = ins } label: {
                                    Text(ins)
                                        .font(.caption2.weight(.semibold))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(insurance.caseInsensitiveCompare(ins) == .orderedSame ? AlaTheme.secondary : AlaTheme.background)
                                        .foregroundColor(insurance.caseInsensitiveCompare(ins) == .orderedSame ? .white : AlaTheme.textPrimary)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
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
    var initialDocType: String = "GOV_ID"
    let onComplete: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var docType = "GOV_ID"
    @State private var selectedPhoto: PhotosPickerItem?
    @State private var showFileImporter = false
    @State private var selectedFileName: String?
    @State private var selectedData: Data?
    @State private var isUploading = false

    var body: some View {
        NavigationStack {
            Form {
                Section("Client: \(customer.fullName)") {
                    Picker("Document Type", selection: $docType) {
                        ForEach(AlaOptions.docTypes, id: \.0) { key, label in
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
            .onAppear {
                docType = initialDocType
            }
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
    var initialFollowUpType: String = "CALL"
    var initialNotes: String = ""
    let onComplete: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var followUpType = "CALL"
    @State private var scheduledDate = Calendar.current.date(byAdding: .day, value: 1, to: Date()) ?? Date()
    @State private var notes = ""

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
                        ForEach(AlaOptions.followUpTypes, id: \.0) { key, label in
                            Text(label).tag(key)
                        }
                    }
                    DatePicker("Date", selection: $scheduledDate, displayedComponents: .date)
                    TextField("Agenda / Notes", text: $notes, axis: .vertical)
                        .lineLimit(3...5)
                }
            }
            .navigationTitle("Schedule Follow-up")
            .navigationBarTitleDisplayMode(.inline)
            .onAppear {
                followUpType = initialFollowUpType
                if !initialNotes.isEmpty {
                    notes = initialNotes
                }
            }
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
