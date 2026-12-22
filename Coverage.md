# Backlog coverage and boundaries

These are interactive client scenarios, with shared local state for one sample organization. They are suitable for reviewing navigation and decisions. The 43 stories include server-side and operational requirements that still need integration.

| Stories | Where to exercise the flow | What remains |
|---|---|---|
| T01, AD01 | Account, role selection, Staff access invite, approve and revoke | Live identity, actual invitations, session revocation and property scope enforcement |
| T02, AG01, AD02 | Properties, Listing, landlord endorsement, admin publication | Rich property media, inventory versioning and pricing controls |
| T03, AG02–03, C01 | Enquiry and Viewing, response, confirmation, cancellation, no-show | Host is selected manually in demo. Automatic assignment, enforced time changes, calendar conflicts and expiry jobs need the server. |
| T04–05, AG04–05, AD03 | Application, screening, recommendation, reservation, Lease offer | Evidence and signatures are references. Screening integrations, expiring holds, binding e-signatures and locked versions remain external. |
| T06–07, AG06, AD04–06 | Direct payment, M-Pesa, Statement, Dispute, Arrears, Rent invoice | Offline attempts simulate provider outcomes. Server must reconcile real money, allocate receipts to invoices and handle ambiguous or duplicate callbacks. Totals are gross receipts, not an accounting balance. |
| T08, C02 | Handover and tenant correction | Capture of signed evidence and attachments |
| T09, C03–05, AD08–09 | Repair, Repair quote, approval, work and verification | One optional photo link in demo. Vendor integrations, automatic routing, formal expense limits and separate work order documents remain external. |
| T10–11, AD07 | Payment plan and Renewal | Scheduling recurring instalments and enforcing effective contract dates |
| T12, AG07, C07–08, AD10 | Move-out, key return, inspection and clearance | Appointment scheduling uses a note. No automatic date enforcement on staff completion. Relisting requires a settlement record if funds are held. |
| T13, AD11–13 | Settlement, Dispute, Reversal, transfer failure and retry | Single final refund in demo. Partial release during a dispute, actual payouts, balanced journal entries, multiple approvers and provider reconciliation remain external. |
| AG08 | Commission and approval | Eligibility computation and provider-confirmed remittance |
| C06 | Utility meter delta and rate | Meter history and tariff versioning |
| AD14 | Overdue work, escalation, activity log | Local two-day due dates. Server notifications, escalation policies, immutable logs and exports remain external. |

The additional Landlord workspace includes occupancy, receipts, listing and spending review, lease signing, settlement confirmation and owner instructions. The demo uses one persona per role. Dashboard filters do not implement a production security boundary. Use fictional values for all fields.

Testing covers the local domain engine. Device rendering, accessibility, credential flows and staging API behaviour need verification before deployment.
