# Role coverage

The app routes from the authenticated profile. Public registration creates tenants. Staff use an invitation and then sign in. A role opens a module. Property assignments, account ownership, approval limits and workflow state constrain individual actions on the server.

| Role | Main workflows |
| --- | --- |
| Tenant | Search, visits and cancellation, payments, receipts, repairs, move-out and withdrawal |
| Agent | Unit inventory, listing submissions, reservations, visits and repair operations |
| Caretaker | Visits, repairs, work orders, quotes and vacancy clearance |
| Landlord | Property and staff management, reviews, direct verification, departures and settlements |
| Admin | Operational access across properties, invitations, reconciliation and audit |

Run python tools/catalog.py after reviewing changes to tools/openapi.json. The generator checks route coverage and writes core Operation.kt. Authentication is handled separately. The callback belongs to Spring. GET /api/work-items is an extension supplied by backend.patch. Until deployed some services require entering a record ID. The inbox is unpaginated on the server. Load test before large portfolio rollout.
