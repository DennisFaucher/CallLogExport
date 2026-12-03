# CallLogExport — Project Plan

## Goal

Create a native Android app named **CallLogExport** that lets a user select one phone number, optionally filter that number's calls by date, review the export details, and save a locally generated PDF. It mirrors the SMSExport workflow but works with the Android call log and a single phone number instead of a message conversation.

## Product flow

1. **Welcome / permission** — On first use of call-log features, explain that call-log access is needed to list phone numbers and export calls, then request Android's `READ_CALL_LOG` runtime permission. If declined, explain how to continue or enable access in Settings without repeatedly prompting.
2. **Choose phone number** — Show phone numbers aggregated from the call log, ordered by most recent activity, with a search field, contact name (when available), number, call count, and the type of the latest call. A phone number is an acceptable fallback when a contact name is unavailable.
3. **Choose export range and details** — Show optional "From" and "To" dates. With both blank, include the entire selected number's call history. Filters are inclusive by calendar date in the selected display time zone. Validate invalid/reversed ranges. Offer optional report title and the user's display name (default "Me").
4. **Preview and export** — Show the number of matching calls, total call time, and a useful preview. Let the user choose a destination/name through Android's document picker, then generate and save the PDF locally. Confirm success.

## PDF output

The report should include:

- A clear title (default: "Call Log Record") and the selected contact/number.
- Selected date range (or "All dates"), call count, total duration, time zone, generation date/time, and optional report details.
- A numbered table with date/time, call type (incoming, outgoing, missed, voicemail, rejected, blocked, answered elsewhere), duration, and location/notes, in chronological order.
- Readable multi-line content; long details must wrap and continue safely over page boundaries.
- Page numbers and a restrained footer noting that the report was generated from the call log selected by the user. Do not make legal-advice or evidentiary-validity claims.

The PDF should not include app branding or a "prepared with" claim.

## MVP scope

- Native Android app, Kotlin, Jetpack Compose, Material 3, and a single-activity architecture.
- Read call-log metadata from Android's call log content provider on-device.
- Search and select one phone number (addresses are grouped by normalized number).
- Optional start/end date filtering, call count, duration summary, basic preview, and PDF creation.
- Save with the Storage Access Framework; no broad file-storage permission.
- Clear permission-denied, loading, empty, no-results, and export-failure states.
- No network access, analytics, calling, or call-log editing/deletion.

## Permission and distribution considerations

- `READ_CALL_LOG` is a sensitive/restricted Android permission. Request it at runtime only when needed and explain its purpose before the system prompt.
- Android and Google Play impose restrictions on apps requesting call-log permissions. Assess current platform and Play policy before choosing a public distribution path; sideloading/private distribution may be needed. This project does not assume Play approval.
- `READ_CONTACTS` is optional and is requested only if the user chooses "Show contact names". Continue to work with phone numbers if declined.
- Use the Storage Access Framework for PDF output rather than requesting broad storage access.

## Suggested architecture

- **UI layer:** Compose screens and state for permission, number selection, filtering, preview, and export result.
- **Repository layer:** A small repository wrapping `ContentResolver` queries against `CallLog.Calls`, plus optional contact-name lookup. Keep provider-specific details out of UI code.
- **Domain layer:** Models for calls and grouped numbers, deterministic filtering, duration/type formatting, and export metadata.
- **PDF layer:** A renderer based on Android `PdfDocument`, with measured text wrapping, repeated table headers, and page-boundary handling.
- **File handoff:** Create the PDF after the user chooses a destination URI and write via `ContentResolver`; do not expose raw filesystem paths.

## Data and behavior notes

- Group call-log rows by `PhoneNumberUtils.normalizeNumber(number)`. Rows with a blank number (private/unknown) are omitted from the picker in the MVP.
- Order numbers by latest call and calls chronologically; handle equal timestamps deterministically by date and then id.
- Store/query timestamps in their native epoch representation and format for display/export using the selected time zone. Define date boundaries consistently and test daylight-saving transitions.
- Duration is stored by Android in seconds. Show "—" for zero-duration rows (typically missed/rejected/blocked) while still including them.
- Use `CallLog.Calls.CACHED_NAME` when available; fall back to phone numbers. Contact lookup is optional.
- Do not put phone numbers, call details, or other sensitive content in logs, crash reports, or analytics.

## Milestones

1. **Project foundation:** Create/verify Gradle Android project, app identity, SDK setup, and basic app shell.
2. **Permission and number list:** Explain/request permission, query call-log numbers, display counts/previews, and implement search/selection.
3. **Filtering and preview:** Add optional inclusive date filters, metadata options, and matching-call preview/count.
4. **PDF/export:** Implement the report layout and pagination; save using the document picker and show success/failure feedback.
5. **Validation:** Unit-test filtering/formatting and verify permissions, real-device provider behavior, PDF readability, and accessibility.

## Implementation status

- Initial scaffold is in place: native Kotlin/Compose app, runtime `READ_CALL_LOG` permission flow with optional `READ_CONTACTS` name lookup, searchable phone-number list grouped by normalized number, inclusive calendar-date filtering, call count and total duration, preview, and local PDF save via the document picker. Date range is retained across activity recreation via the ViewModel and the export snapshot is captured before opening the save picker.
- The PDF lists date/time, type, duration, and location/notes with repeated table headers, page numbers, and wrapped multi-line details.
- Unit tests cover filtering, snapshot creation, duration formatting, type mapping, and title resolution. An instrumentation test renders a long call list across multiple PDF pages.
- Needs validation on a physical device or emulator: provider behavior for grouped numbers, contact-name resolution, date-filtered export, and PDF readability.

## Acceptance criteria

- On first use, the user receives a clear explanation and Android permission prompt before call-log data is read.
- After permission is granted, phone numbers are searchable and selectable; useful number fallbacks work without contact access.
- The user can export a number's full call history or an inclusive date-filtered subset, and the preview count matches the exported call count.
- The saved PDF contains the requested report metadata and complete, correctly ordered call rows, with readable pagination and page numbers.
- The user chooses the save location; the app needs no broad storage permission and does not transmit call data.
- Permission denial, no call records, no matching calls, and save failures are handled with clear, recoverable UI.
- Automated tests cover date-boundary behavior and core formatting; a build/test result is recorded for the target environment.

## Open decisions

- Confirm minimum Android version and distribution path (Play Store versus private/sideloaded). Call-log permission policy can affect both.
- Decide whether to include private/unknown-number calls in a future release.
- Confirm whether call location/notes should be shown by default in the PDF or made optional.
- Confirm whether the user's name should be manually entered or always labeled "Me".
