# Tenant acceptance checks

1. Register by email or Google. Verify the profile and sign out. Confirm the server rejects public administrator and staff registration.
2. Book an available unit. Check the assigned host. Cancel a live appointment and verify terminal records cannot be edited.
3. Reserve the unit as authorized staff. Verify the tenant sees the reservation. Review each move-in payment separately. Amounts use integer minor units. The app generates an invoice UUID and a separate idempotency key. A matching retry retains both until an accepted response. Check receipts before initiating another payment. These UUIDs identify payment requests and do not constitute a billing ledger.
4. In sandbox, submit whole KES using 2547 or 2541, check pending status and query the checkout. Replay the callback and verify a single posting. A bank or cheque reference enters VERIFYING until authorized review. Move-in requires initial rent and any required deposit. Confirm occupancy before monthly rent.
5. Report a fault and follow progress. Test ticket triage, work completion, review and feedback using separate accounts.
6. Submit a notice under 30 days and check the short notice label. Withdraw it. Complete a separate notice as authorized staff. A cleared unit returns to available and an uncleared unit enters maintenance. Verify the settlement separately.
