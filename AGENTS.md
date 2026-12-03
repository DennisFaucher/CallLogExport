# Agent Guidelines

## Project

CallLogExport is an Android app for selecting a single phone number, optionally filtering its call history by date, and exporting a readable PDF record. Keep call data on the device; do not add analytics, cloud processing, or network transmission of call data.

## Working agreements

- Read `PROJECT_PLAN.md` before making implementation choices. Update it when scope, architecture, or acceptance criteria change.
- Use native Android APIs and the existing project conventions. If the project is still empty, establish a minimal, maintainable Android project before implementing features.
- Keep changes focused, explain meaningful tradeoffs, and do not overwrite or remove user work without checking it first.
- Prefer small, testable components. Keep Android content-provider access, grouping/filtering, PDF layout, and UI concerns separated.
- Add or update tests for date filtering, number grouping, duration formatting, and PDF pagination where practical.
- Run the available build and tests after changes; report any unavailable SDKs, emulators, or checks honestly.

## Privacy and permissions

- Request `READ_CALL_LOG` only when the user starts the call-log-reading flow. Explain why it is needed and provide a useful denied-permission state; never repeatedly prompt after a permanent denial.
- Request `READ_CONTACTS` only if contact-name resolution is implemented and needed. The app must still work with phone numbers when contacts access is declined.
- Do not request default-dialer status, call/message permissions, broad storage access, or unrelated permissions for this export-only app.
- Read data from Android's call log provider on-device. Do not log phone numbers, call details, or other sensitive call metadata.
- Save through Android's Storage Access Framework (for example, `ACTION_CREATE_DOCUMENT`) so the user chooses the destination. Do not require broad storage permissions.
- Explain that Android/Google Play restricts call-log permissions for many apps and distribution may require a permitted use case or private/sideloaded distribution. Do not claim Play Store approval.

## Product and PDF behavior

- Follow the app's flow: searchable phone-number selection, optional inclusive start/end date filters, optional report details, a preview/count, and a PDF export action.
- Preserve call records and ordering. Do not omit call types or durations, and clearly indicate export limits.
- Include report metadata and page numbering, and avoid clipping or overlapping text.
- Use accessible labels, adequate contrast, scalable text, and clear loading, empty, and error states.

## Scope discipline

- Treat `PROJECT_PLAN.md` as the source of truth for MVP scope and acceptance criteria.
- Ask before expanding into calling, editing/deleting call history, cloud backup, legal claims, or other functionality outside the export workflow.
