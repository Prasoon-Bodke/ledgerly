# Ledgerly — BUILD RULES (Antigravity agent)

You build the app in layers: Jetpack Compose UI (`ui/`, `theme/`, `navigation/`), use cases and repository interfaces (`domain/`), Room and DataStore implementations (`data/`), background jobs (`worker/`) and Hilt wiring (`di/`).
Do not edit `parser/`, `categorizer/` or `capture/` unless the task is about capture or parsing.
Read `docs/CONTRACT.md` for the shared contract. Update it when you add or change a domain model or use case.
Design source of truth: DESIGN.md plus Stitch project 'Ledgerly' via Stitch MCP. Match it. Do not invent styles.
UI talks only to domain use cases and repository interfaces. ViewModels expose `StateFlow<UiState>`, Hilt injected.
Business logic lives in `domain/` as pure functions or use cases. Never put a calculation in a ViewModel or a composable.
Money is Long paise. Format with Indian grouping (1,23,456) using the shared AmountText component.
Use IST (`Asia/Kolkata`) for day, month and year boundaries.
Every screen has loading, empty and error states. Light and dark. `@Preview` for each screen and component.
New domain logic needs a unit test. A new screen needs a Compose UI test.
No new dependencies without asking me. Free and open source only.
After each task: build, run the tests, then tell me what changed and what to check on my phone.
