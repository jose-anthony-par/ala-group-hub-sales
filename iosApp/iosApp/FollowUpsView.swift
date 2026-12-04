import SwiftUI
import Shared
import KMPObservableViewModelSwiftUI

struct FollowUpsView: View {
    @ObservedViewModel var followUpViewModel: FollowUpViewModel
    var onRefresh: (() async -> Void)? = nil

    @State private var selectedFilter = "ALL"
    @State private var showScheduleSheet = false
    @State private var completingItem: SalesFollowUp?

    private var filteredFollowUps: [SalesFollowUp] {
        switch selectedFilter {
        case "PENDING":
            return followUpViewModel.followUps.filter {
                let s = $0.status.uppercased()
                return s != "COMPLETED" && s != "HANDED_OVER"
            }
        case "COMPLETED":
            return followUpViewModel.followUps.filter { $0.status.uppercased() == "COMPLETED" }
        default:
            return followUpViewModel.followUps
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            Picker("Filter", selection: $selectedFilter) {
                Text("All (\(followUpViewModel.followUps.count))").tag("ALL")
                Text("Pending").tag("PENDING")
                Text("Completed").tag("COMPLETED")
            }
            .pickerStyle(.segmented)
            .padding()
            .background(AlaTheme.background)

            if filteredFollowUps.isEmpty {
                ScrollView {
                    VStack(spacing: 12) {
                        Spacer(minLength: 80)
                        Image(systemName: "calendar.badge.clock")
                            .font(.system(size: 42))
                            .foregroundColor(AlaTheme.textMuted.opacity(0.5))
                        Text("No Follow-ups Scheduled")
                            .font(.headline)
                        Text("Keep track of client calls, test drives, KYC pickups, and renewals.")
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
                    ForEach(filteredFollowUps, id: \.self) { item in
                        VStack(alignment: .leading, spacing: 8) {
                            let upperStatus = item.status.uppercased()
                            let isCompleted = upperStatus == "COMPLETED"
                            let isHandedOver = upperStatus == "HANDED_OVER"
                            HStack {
                                Text(item.customerName ?? "Client #\(item.customerId)")
                                    .font(.headline)
                                Spacer()
                                Text(isHandedOver ? "HANDED OVER" : item.status)
                                    .font(.caption2.weight(.bold))
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(isCompleted ? Color.green.opacity(0.15) : (isHandedOver ? AlaTheme.amber.opacity(0.15) : Color.orange.opacity(0.15)))
                                    .foregroundColor(isCompleted ? .green : (isHandedOver ? AlaTheme.amber : .orange))
                                    .clipShape(Capsule())
                            }

                            HStack(spacing: 12) {
                                Label(item.followUpType.replacingOccurrences(of: "_", with: " "), systemImage: "bell.fill")
                                    .font(.caption.weight(.medium))
                                    .foregroundColor(AlaTheme.primary)
                                Label(item.scheduledDate, systemImage: "calendar")
                                    .font(.caption)
                                    .foregroundColor(AlaTheme.textMuted)
                            }

                            if let notes = item.notes, !notes.isEmpty {
                                Text(notes)
                                    .font(.caption)
                                    .foregroundColor(AlaTheme.textMuted)
                            }

                            if let outcome = item.resultNotes, !outcome.isEmpty {
                                Text("Outcome: \(outcome)")
                                    .font(.caption.weight(.medium))
                                    .foregroundColor(AlaTheme.secondary)
                            }

                            if !isCompleted && !isHandedOver {
                                Button {
                                    completingItem = item
                                } label: {
                                    Label("Mark Completed", systemImage: "checkmark.circle")
                                        .font(.caption.weight(.semibold))
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 6)
                                        .background(AlaTheme.secondary.opacity(0.12))
                                        .foregroundColor(AlaTheme.secondary)
                                        .cornerRadius(8)
                                }
                                .buttonStyle(.plain)
                            }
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
        .overlay(alignment: .bottomTrailing) {
            Button {
                showScheduleSheet = true
            } label: {
                Label("Schedule", systemImage: "plus")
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
        .sheet(isPresented: $showScheduleSheet) {
            GeneralScheduleFollowUpSheet(followUpViewModel: followUpViewModel)
        }
        .sheet(item: Binding(
            get: { completingItem.map(IdentifiableFollowUp.init) },
            set: { completingItem = $0?.item }
        )) { wrapped in
            CompleteFollowUpSheet(item: wrapped.item, followUpViewModel: followUpViewModel)
        }
    }
}

private struct IdentifiableFollowUp: Identifiable {
    let item: SalesFollowUp
    var id: String { "\(item.id?.int64Value ?? 0)-\(item.localTempId ?? item.scheduledDate)" }
}

struct GeneralScheduleFollowUpSheet: View {
    @ObservedViewModel var followUpViewModel: FollowUpViewModel
    @Environment(\.dismiss) private var dismiss

    @State private var selectedCustomerIndex = 0
    @State private var manualClientName = ""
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

    private var activeCustomers: [Customer] {
        followUpViewModel.customers.filter { !$0.isReadOnlyHistorical }
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Client") {
                    if activeCustomers.isEmpty {
                        TextField("Client Name", text: $manualClientName)
                    } else {
                        Picker("Select Client", selection: $selectedCustomerIndex) {
                            ForEach(activeCustomers.indices, id: \.self) { idx in
                                Text(activeCustomers[idx].fullName).tag(idx)
                            }
                        }
                    }
                }
                Section("Follow-up Details") {
                    Picker("Activity", selection: $followUpType) {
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
                    Button("Save") {
                        let cust = activeCustomers.indices.contains(selectedCustomerIndex)
                            ? activeCustomers[selectedCustomerIndex]
                            : nil
                        let fu = SalesFollowUp(
                            id: nil,
                            localTempId: nil,
                            customerId: cust?.id?.int64Value ?? 0,
                            customerName: cust?.fullName ?? (manualClientName.isEmpty ? "Walk-in Client" : manualClientName),
                            salespersonId: nil,
                            salespersonName: nil,
                            vehicleId: nil,
                            vehicleDisplay: cust?.interestedVehicle,
                            scheduledDate: df.string(from: scheduledDate),
                            followUpType: followUpType,
                            status: "PENDING",
                            notes: notes.isEmpty ? nil : notes,
                            resultNotes: nil,
                            completedAt: nil,
                            isSynced: false
                        )
                        followUpViewModel.scheduleFollowUp(followUp: fu) { _, _ in
                            dismiss()
                        }
                    }
                }
            }
        }
    }
}

struct CompleteFollowUpSheet: View {
    let item: SalesFollowUp
    @ObservedViewModel var followUpViewModel: FollowUpViewModel
    @Environment(\.dismiss) private var dismiss

    @State private var outcomeNotes = ""

    var body: some View {
        NavigationStack {
            Form {
                Section("Outcome for \(item.customerName ?? "Client")") {
                    TextField("Enter call / visit outcome notes...", text: $outcomeNotes, axis: .vertical)
                        .lineLimit(3...6)
                }
            }
            .navigationTitle("Complete Follow-up")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Complete") {
                        let targetId = item.id?.int64Value ?? 0
                        followUpViewModel.completeFollowUp(id: targetId, resultNotes: outcomeNotes) { _ in
                            dismiss()
                        }
                    }
                    .disabled(outcomeNotes.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
    }
}
