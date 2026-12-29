# 🏗️ Simplified Queue Logic — Self-Hosted Single-User App

Since you're self-hosting the backend and this is a single-user app, we can strip away all the complexity. Here is the **clean, minimal, perfect logic**.

---

## 🎯 Core Principles (Simplified)

1. **One User, One Queue**: No multi-user isolation needed.
2. **One PDF at a Time**: Sequential processing only. No batch.
3. **Self-Hosted Backend = Trusted**: Backend confirmation is lightweight (you control both sides).
4. **History Over Time**: User can import PDFs multiple times across days/weeks/months.
5. **Privacy First**: PDFs never leave the device until user explicitly confirms sync.

---

## 📋 Layer 1: The Simple Queue

### Structure

```
Queue {
    currentJob: ImportJob | null
    history: List<ImportSession>
    passwordCache: Map<BankId, EncryptedPassword>
}
```

### Logic Flow

1. User selects **one PDF** → creates a single `ImportJob`.
2. Job processes immediately (no waiting queue).
3. On completion → job moves to `history` as an `ImportSession`.
4. User can start a new import anytime (old ones are safely in history).

### Why No Batch?

- Self-hosted = user is the only consumer.
- Simpler UX: clear focus on one statement at a time.
- Easier debugging and error handling.
- User can always import another PDF after finishing one.

---

## 🔄 Layer 2: Job State Machine (Clean & Linear)

```
IDLE
  ↓ (user selects PDF)
FILE_SELECTED
  ↓
VALIDATING_FILE
  ↓
  ├─→ NEEDS_PASSWORD ──→ WAITING_USER_INPUT ──→ DECRYPTING
  │                                                  ↓
  └─→ NO_PASSWORD_NEEDED ─────────────────────→ EXTRACTING_TEXT
                                                      ↓
                                                 DETECTING_BANK
                                                      ↓
                                                 PARSING
                                                      ↓
                                                 VALIDATING_MATH
                                                      ↓
                                                 BACKEND_CONFIRMATION
                                                      ↓
                                                 SAVING_TO_DB
                                                      ↓
                                                ✅ COMPLETED
```

### Failure Branches

- `WRONG_PASSWORD` → back to `WAITING_USER_INPUT` (retry)
- `CORRUPTED_FILE` → `FAILED` (show error, return to IDLE)
- `UNSUPPORTED_BANK` → `NEEDS_MANUAL_MAPPING` (user maps columns)
- `BACKEND_REJECTED` → `NEEDS_USER_REVIEW` (show why backend rejected)

---

## 🔐 Layer 3: Password Handling (Ethical & Simple)

### Decision Tree

```
VALIDATING_FILE
      ↓
Can open without password?
      ↓
   ┌──┴──┐
  YES     NO
   ↓       ↓
EXTRACT  Check local password cache for this bank
             ↓
      Has cached password?
             ↓
        ┌──┴──┐
       YES     NO
        ↓       ↓
    Try cached  PAUSE → Show password dialog
    password        ↓
        ↓      User options:
    Success?   ├─ Enter password
     ↓   ↓     ├─ "Remember for this bank" checkbox
    YES  NO    └─ Cancel import
     ↓    ↓
 EXTRACT  Clear bad cache entry
          → Show dialog again
```

### Password Cache Rules

- Stored encrypted in local storage (Android Keystore / SQLCipher).
- Keyed by `bankId` (e.g., "HDFC").
- User can view/delete cached passwords in Settings.
- Never sent to backend.

---

## ⚙️ Layer 4: Processing Pipeline (Per PDF)

1. **Extract Text**: PDFBox → text layer. If empty → OCR fallback (ML Kit implement if its light weight or we need to use regeax option ).
2. **Detect Bank**: Scan first 2 pages for bank identifiers.
3. **Route to Parser**: Match bank to specific regex parser.
4. **Parse Transactions**: Extract date, amount, description, balance, type.
5. **Mathematical Validation**: `Opening + Credits − Debits = Closing`.
6. **Backend Confirmation** (lightweight, self-hosted):
   - Send: `userId`, `bankId`, `fileHash`, `transactionCount`, `totalCredits`, `totalDebits`, `openingBalance`, `closingBalance`, `transactionHashes`.
   - **Never send**: Raw PDF, passwords, personal data.
   - Backend responds:
     - `CONFIRMED` → proceed
     - `DUPLICATES_FOUND` → show list, let user choose which to keep
     - `MATH_MISMATCH` → flag for review
     - `OFFLINE` → proceed with local validation only
7. **Deduplication**: Check against local history (hash of date+amount+description).
8. **Save to DB**: Insert in single Room transaction.
9. **Cleanup**: Delete temp files, close PDF, free memory.

---

## 📊 Layer 5: History & "Add More Over Time"

### Import Session Record

Each completed import saves:

```
ImportSession {
    sessionId: UUID
    timestamp: DateTime
    bankId: String
    fileName: String
    fileHash: String
    transactionCount: Int
    totalCredits: Double
    totalDebits: Double
    openingBalance: Double
    closingBalance: Double
    status: COMPLETED | PARTIAL | FAILED
    backendConfirmed: Boolean
}
```

### User Experience Over Time

- User imports January statement → saved to history.
- Next week → imports February statement → backend checks for overlap with January.
- Next month → imports March statement → deduplication runs against all previous sessions.
- User can view history: "Imported 12 statements over 6 months, 3,456 total transactions."

### Re-Import Protection

- If user tries to import the **exact same PDF** (same file hash) → warn: "You already imported this on [date]. Import again?"
- If user imports a **newer statement from same bank** → backend checks for date overlap → warn if transactions overlap.

---

## 🌐 Layer 6: Backend Confirmation (Self-Hosted, Lightweight)

Since you control the backend, the confirmation is simple:

### What Backend Does

1. **Duplicate Detection**: Check if `fileHash` or `transactionHashes` already exist for this user.
2. **Math Verification**: Re-verify `Opening + Credits − Debits = Closing` (defense in depth).
3. **Bank Format Validation**: Confirm the bank's parser produced valid output.
4. **Overlap Detection**: Check if new transactions overlap in date range with existing ones.

### What Backend Does NOT Do

- ❌ Store raw PDFs
- ❌ Store passwords
- ❌ Store personal details
- ❌ Process data without user consent

### Backend Response Format

```
{
    "status": "CONFIRMED" | "DUPLICATES_FOUND" | "MATH_MISMATCH" | "OFFLINE",
    "duplicates": [list of duplicate transaction hashes],
    "overlappingSessions": [list of session IDs with date overlap],
    "warnings": [list of human-readable warnings]
}
```

---

## 🛡️ Layer 7: Security Guardrails

1. **No Auto-Guessing**: Passwords are user-provided only.
2. **Ephemeral Decryption**: Decrypted PDF exists only in RAM during processing.
3. **Temp File Cleanup**: Always deleted in `finally` block.
4. **Local-First**: App works 100% offline. Backend is optional confirmation layer.
5. **User Control**: User can delete any import session from history.
6. **Audit Trail**: User sees exactly what was imported and when.

---

## 🚨 Edge Cases (Simplified Handling)

| Edge Case | Handling |
| ----------- | ---------- |
| App killed during import | Resume from last checkpoint on restart |
| PDF is scanned image | Auto-fallback to OCR |
| Same PDF imported twice | File hash check → warn user |
| Backend offline | Proceed with local validation only |
| User cancels mid-import | Clean up temp files, return to IDLE |
| Bank changes PDF format | Parser fails → user maps columns manually → save mapping |
| Very large PDF (500+ pages) | Process in chunks, update progress |
| Wrong password 3 times | Mark job FAILED, user can retry later |

---

## 🎯 The Final User Experience

1. User taps **"Import Statement"** → selects one PDF.
2. App detects bank, checks password cache.
3. If password needed → clean dialog with help text.
4. PDF parses → backend confirms (if online).
5. Success screen: "✅ Imported 247 transactions from HDFC statement (Jan 2026)."
6. Job moves to history.
7. User can import another PDF anytime.
8. History shows: "12 statements imported, 3,456 transactions total."

---

## 💡 Why This Logic is Perfect for Self-Hosted

- **Simple**: One user, one PDF at a time, clear state machine.
- **Ethical**: No password guessing, full user consent.
- **Private**: PDFs never leave device unless user confirms.
- **Resilient**: Survives crashes, offline mode, cancellations.
- **Scalable Over Time**: History tracks all imports across months/years.
- **Lightweight Backend**: Self-hosted backend does minimal confirmation work.
- **User-Controlled**: User owns everything — data, passwords, history.

This is the cleanest possible architecture for a self-hosted finance app. No over-engineering, no unnecessary complexity — just a solid, ethical, professional import system.
