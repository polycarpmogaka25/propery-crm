### Assumed contract to compare with your DTOs

Paths below are relative to /api. Api.kt handles Bearer headers, plain JSON objects, arrays, a data envelope or content page (first page only). IDs should be path-safe. Entry.kt builds request bodies. Records.kt maps response fields and active status names. Confirm these before testing against staging.

| Resource | Request and response assumptions |
| --- | --- |
| users/register, users/login, users/google | POST fullName/phoneNumber/email/password/role TENANT, email/password, or idToken/role TENANT respectively. token or accessToken in response. Registration without token falls back to password login. GET users/me returns role TENANT or ROLE_TENANT, name or fullName and email. |
| units | GET is an additional lookup assumption. Supply id, name, status, assignedToMe boolean and agentId or caretakerId on unit or property for available listings. Return only public available inventory and the current user's assigned units. Replace with your actual listings and tenancy endpoints if separate. |
| viewings | POST unitId, scheduledAt (local ISO date-time, agree property time zone). PATCH viewings/{id}/status with status CANCELLED. |
| payments | POST unitId, amount, paymentType DEPOSIT / INITIAL_RENT / RENT, paymentMethod MPESA with phoneNumber and empty transactionReference, or BANK_TRANSFER with transactionReference. Both 202 and other 2xx accepted. GET payments/{id} should expose checkoutRequestId, status and transactionReference or mpesaReceiptNumber. GET payments/mpesa/query/{checkoutRequestId} followed by fresh detail. Server must persist callback result. |
| maintenance | POST unitId, category, priority, description, photoUrls array. Check enum choices in Entry.kt. No upload service assumed. |
| vacation-notices | POST unitId, intendedMoveOutDate YYYY-MM-DD and reason. PATCH vacation-notices/{id} with status WITHDRAWN. Read shortNotice from response. |

All four record collections require tenant-scoped GET, id, unitId and status. Confirm any additional active states. The payment form includes occupied units for monthly rent. Server must validate balances, unit eligibility, references and duplicate payments. A bank reference entered by a user alone is insufficient proof of funds.

