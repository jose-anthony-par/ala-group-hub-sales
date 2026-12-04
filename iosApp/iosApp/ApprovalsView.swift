import SwiftUI
import Shared
import KMPObservableViewModelSwiftUI

struct ApprovalsView: View {
    @ObservedViewModel var customerViewModel: CustomerViewModel
    var onRefresh: (() async -> Void)? = nil

    @State private var selectedFilter = "ALL"
    @State private var searchQuery = ""
    @State private var reviewTarget: Customer?
    @State private var feedbackMessage: String?

    private var applications: [Customer] {
        customerViewModel.customers.filter { c in
            !c.isReadOnlyHistorical && (
                c.pipelineStage == "APPLICATION" ||
                c.pipelineStage == "OFFICE_REVIEW" ||
                ["UNDER_REVIEW", "ADDITIONAL_DOCS_NEEDED", "APPROVED", "REJECTED"].contains(c.approvalStatus) ||
                !(c.interestedVehicle?.trimmingCharacters(in: .whitespaces).isEmpty ?? true)
            )
        }
        .sorted { a, b in
            let pa = priority(a.approvalStatus)
            let pb = priority(b.approvalStatus)
            if pa != pb { return pa < pb }
            return (a.id?.int64Value ?? 0) > (b.id?.int64Value ?? 0)
        }
    }

    private func priority(_ status: String) -> Int {
        switch status {
        case "UNDER_REVIEW": return 1
        case "PENDING": return 2
        case "ADDITIONAL_DOCS_NEEDED": return 3
        case "APPROVED": return 4
        default: return 5
        }
    }

    private func filterCount(_ key: String) -> Int {
        switch key {
        case "UNDER_REVIEW":
            return applications.filter { $0.approvalStatus == "UNDER_REVIEW" || ($0.pipelineStage == "OFFICE_REVIEW" && $0.approvalStatus == "PENDING") }.count
        case "ADDITIONAL_DOCS_NEEDED":
            return applications.filter { $0.approvalStatus == "ADDITIONAL_DOCS_NEEDED" }.count
        case "APPROVED":
            return applications.filter { $0.approvalStatus == "APPROVED" }.count
        case "REJECTED":
            return applications.filter { $0.approvalStatus == "REJECTED" }.count
        default:
            return applications.count
        }
    }

    private var filteredApplications: [Customer] {
        let statusFiltered = applications.filter { c in
            switch selectedFilter {
            case "UNDER_REVIEW":
                return c.approvalStatus == "UNDER_REVIEW" || (c.pipelineStage == "OFFICE_REVIEW" && c.approvalStatus == "PENDING")
            case "ADDITIONAL_DOCS_NEEDED":
                return c.approvalStatus == "ADDITIONAL_DOCS_NEEDED"
            case "APPROVED":
                return c.approvalStatus == "APPROVED"
            case "REJECTED":
                return c.approvalStatus == "REJECTED"
            default:
                return true
            }
        }
        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !q.isEmpty else { return statusFiltered }
        return statusFiltered.filter {
            $0.fullName.lowercased().contains(q) ||
            ($0.financingBank ?? "").lowercased().contains(q) ||
            ($0.interestedVehicle ?? "").lowercased().contains(q) ||
            ($0.idCode ?? "").lowercased().contains(q)
        }
    }

    private let filters = [
        ("ALL", "All"),
        ("UNDER_REVIEW", "Under Review"),
        ("ADDITIONAL_DOCS_NEEDED", "Needs Docs"),
        ("APPROVED", "Approved"),
        ("REJECTED", "Declined")
    ]

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 10) {
                if let msg = feedbackMessage {
                    HStack {
                        Text(msg)
                            .font(.caption.weight(.semibold))
                        Spacer()
                        Button { feedbackMessage = nil } label: {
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
                    TextField("Search applicant, vehicle, bank, ID...", text: $searchQuery)
                }
                .padding(10)
                .background(Color.white)
                .cornerRadius(10)
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.gray.opacity(0.25)))

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(filters, id: \.0) { key, title in
                            let selected = selectedFilter == key
                            Button {
                                selectedFilter = key
                            } label: {
                                Text("\(title) (\(filterCount(key)))")
                                    .font(.caption.weight(selected ? .bold : .medium))
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .background(selected ? AlaTheme.primary : Color.white)
                                    .foregroundColor(selected ? .white : AlaTheme.textPrimary)
                                    .clipShape(Capsule())
                                    .overlay(Capsule().stroke(selected ? Color.clear : Color.gray.opacity(0.25)))
                            }
                        }
                    }
                }
            }
            .padding()
            .background(AlaTheme.background)

            if filteredApplications.isEmpty {
                ScrollView {
                    VStack(spacing: 10) {
                        Spacer(minLength: 80)
                        Image(systemName: "checkmark.seal")
                            .font(.system(size: 42))
                            .foregroundColor(AlaTheme.textMuted.opacity(0.5))
                        Text("No Applications in Queue")
                            .font(.headline)
                        Text("Clients with an interested vehicle or financing application will appear here.")
                            .font(.caption)
                            .foregroundColor(AlaTheme.textMuted)
                            .multilineTextAlignment(.center)
                    }
                    .padding()
                    .frame(maxWidth: .infinity)
                }
                .background(AlaTheme.background)
                .refreshable { await onRefresh?() }
            } else {
                List {
                    ForEach(filteredApplications, id: \.self) { app in
                        let isExisting = !app.vehicles.isEmpty
                        VStack(alignment: .leading, spacing: 8) {
                            HStack(alignment: .top) {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(app.fullName)
                                        .font(.headline)
                                    Text(isExisting ? "Existing Client (\(app.vehicles.count))" : "New Lead")
                                        .font(.system(size: 10, weight: .bold))
                                        .padding(.horizontal, 6)
                                        .padding(.vertical, 2)
                                        .background(isExisting ? Color.green.opacity(0.14) : Color.blue.opacity(0.12))
                                        .foregroundColor(isExisting ? .green : AlaTheme.primary)
                                        .cornerRadius(4)
                                }
                                Spacer()
                                ApprovalBadge(status: app.approvalStatus)
                            }

                            if let vehicle = app.interestedVehicle, !vehicle.isEmpty {
                                Label("Model: \(vehicle)", systemImage: "car.fill")
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(AlaTheme.primary)
                            }
                            if let bank = app.financingBank, !bank.isEmpty {
                                Label("Financing Bank: \(bank)", systemImage: "building.columns")
                                    .font(.caption)
                                    .foregroundColor(AlaTheme.textMuted)
                            }

                            let srcTag = (app.contactSource?.isEmpty == false) ? " • Via \(app.contactSource!)" : ""
                            Text("\(app.contactNumber ?? "No contact") • ID: \(app.idCode ?? "CS-\(app.id?.int64Value ?? 0)")\(srcTag)")
                                .font(.caption2)
                                .foregroundColor(AlaTheme.textMuted)

                            if let notes = app.approvalNotes, !notes.isEmpty {
                                Text("Notes: \(notes)")
                                    .font(.caption2)
                                    .foregroundColor(AlaTheme.textPrimary)
                                    .lineLimit(2)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .padding(8)
                                    .background(AlaTheme.background)
                                    .cornerRadius(6)
                            }

                            HStack {
                                NavigationLink {
                                    CustomerDetailView(
                                        initialCustomer: app,
                                        customerViewModel: customerViewModel
                                    )
                                } label: {
                                    Text("Open Full Workflow →")
                                        .font(.caption.weight(.bold))
                                        .foregroundColor(AlaTheme.primary)
                                }
                                .buttonStyle(.plain)

                                Spacer()

                                Button {
                                    reviewTarget = app
                                } label: {
                                    Label("Review Decision", systemImage: "checkmark.circle")
                                        .font(.caption.weight(.bold))
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 6)
                                        .background(AlaTheme.primary)
                                        .foregroundColor(.white)
                                        .cornerRadius(8)
                                }
                                .buttonStyle(.plain)
                            }
                            .padding(.top, 2)
                        }
                        .padding(14)
                        .background(Color.white)
                        .cornerRadius(12)
                        .listRowSeparator(.hidden)
                        .listRowBackground(Color.clear)
                        .listRowInsets(EdgeInsets(top: 6, leading: 16, bottom: 6, trailing: 16))
                    }
                }
                .listStyle(.plain)
                .background(AlaTheme.background)
                .refreshable {
                    await onRefresh?()
                }
            }
        }
        .sheet(item: Binding(
            get: { reviewTarget.map(IdentifiableCustomer.init) },
            set: { reviewTarget = $0?.customer }
        )) { wrapped in
            OfficeReviewSheet(customer: wrapped.customer, customerViewModel: customerViewModel) { msg in
                feedbackMessage = msg
            }
        }
    }
}

private struct IdentifiableCustomer: Identifiable {
    let customer: Customer
    var id: String { "\(customer.id?.int64Value ?? 0)-\(customer.localTempId ?? customer.fullName)" }
}

struct OfficeReviewSheet: View {
    let customer: Customer
    @ObservedViewModel var customerViewModel: CustomerViewModel
    let onComplete: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var decision = "APPROVED"
    @State private var notes = ""

    private let decisions = [
        ("APPROVED", "Approve Application"),
        ("ADDITIONAL_DOCS_NEEDED", "Need More Requirements"),
        ("REJECTED", "Decline Application")
    ]

    var body: some View {
        NavigationStack {
            Form {
                Section("Client: \(customer.fullName)") {
                    Picker("Decision", selection: $decision) {
                        ForEach(decisions, id: \.0) { key, label in
                            Text(label).tag(key)
                        }
                    }
                    TextField("Review Notes / Approval Terms", text: $notes, axis: .vertical)
                        .lineLimit(3...6)
                }
            }
            .navigationTitle("Office Review")
            .navigationBarTitleDisplayMode(.inline)
            .onAppear {
                if customer.approvalStatus != "PENDING" && customer.approvalStatus != "UNDER_REVIEW" {
                    decision = customer.approvalStatus
                }
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Confirm") {
                        if let cid = customer.id?.int64Value {
                            customerViewModel.reviewApplication(
                                customerId: cid,
                                approvalStatus: decision,
                                notes: notes.isEmpty ? nil : notes
                            ) { _, msg in
                                onComplete(msg ?? "Review saved")
                                dismiss()
                            }
                        } else {
                            customerViewModel.updatePipelineForCustomer(
                                customer: customer,
                                pipelineStage: decision == "APPROVED" ? "OFFICE_REVIEW" : nil,
                                approvalStatus: decision,
                                approvalNotes: notes.isEmpty ? nil : notes,
                                interestedVehicle: nil,
                                financingBank: nil,
                                contactSource: nil
                            ) { _, msg in
                                onComplete(msg ?? "Review saved locally")
                                dismiss()
                            }
                        }
                    }
                }
            }
        }
    }
}
