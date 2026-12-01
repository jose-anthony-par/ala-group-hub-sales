import SwiftUI
import Shared
import KMPObservableViewModelSwiftUI

struct ApprovalsView: View {
    @ObservedViewModel var customerViewModel: CustomerViewModel

    @State private var selectedFilter = "ALL"
    @State private var searchQuery = ""
    @State private var reviewTarget: Customer?
    @State private var feedbackMessage: String?

    private var applications: [Customer] {
        customerViewModel.customers.filter { c in
            c.pipelineStage == "APPLICATION" ||
            c.pipelineStage == "OFFICE_REVIEW" ||
            ["UNDER_REVIEW", "ADDITIONAL_DOCS_NEEDED", "APPROVED", "REJECTED"].contains(c.approvalStatus)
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
            ($0.interestedVehicle ?? "").lowercased().contains(q)
        }
    }

    private let filters = [
        ("ALL", "All"),
        ("UNDER_REVIEW", "Under Review"),
        ("ADDITIONAL_DOCS_NEEDED", "Needs Docs"),
        ("APPROVED", "Approved"),
        ("REJECTED", "Rejected")
    ]

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 10) {
                if let msg = feedbackMessage {
                    Text(msg)
                        .font(.caption.weight(.semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(8)
                        .background(AlaTheme.secondary)
                        .cornerRadius(8)
                }

                HStack {
                    Image(systemName: "magnifyingglass").foregroundColor(AlaTheme.textMuted)
                    TextField("Search client, bank, vehicle...", text: $searchQuery)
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
                                Text(title)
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
                VStack(spacing: 10) {
                    Spacer()
                    Image(systemName: "checkmark.seal")
                        .font(.system(size: 42))
                        .foregroundColor(AlaTheme.textMuted.opacity(0.5))
                    Text("No Applications in Queue")
                        .font(.headline)
                    Text("Clients moved to Application or Office Review will appear here.")
                        .font(.caption)
                        .foregroundColor(AlaTheme.textMuted)
                        .multilineTextAlignment(.center)
                    Spacer()
                }
                .padding()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(AlaTheme.background)
            } else {
                List {
                    ForEach(filteredApplications, id: \.self) { app in
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text(app.fullName)
                                    .font(.headline)
                                Spacer()
                                ApprovalBadge(status: app.approvalStatus)
                            }
                            if let vehicle = app.interestedVehicle, !vehicle.isEmpty {
                                Label(vehicle, systemImage: "car.fill")
                                    .font(.caption)
                                    .foregroundColor(AlaTheme.primary)
                            }
                            if let bank = app.financingBank, !bank.isEmpty {
                                Label("Financing: \(bank)", systemImage: "building.columns")
                                    .font(.caption)
                                    .foregroundColor(AlaTheme.textMuted)
                            }
                            Button {
                                reviewTarget = app
                            } label: {
                                Text("Review Application")
                                    .font(.caption.weight(.semibold))
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 6)
                                    .background(AlaTheme.primary.opacity(0.1))
                                    .foregroundColor(AlaTheme.primary)
                                    .cornerRadius(8)
                            }
                            .buttonStyle(.plain)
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
        ("ADDITIONAL_DOCS_NEEDED", "Request Additional Docs"),
        ("REJECTED", "Reject Application")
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
                    TextField("Review Remarks / Notes", text: $notes, axis: .vertical)
                        .lineLimit(3...6)
                }
            }
            .navigationTitle("Office Review")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Submit") {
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
