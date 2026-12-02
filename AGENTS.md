# Ledgerly - FRONTEND RULES (Antigravity agent)
You build UI only: Jetpack Compose, Material 3. Folders: ui/, theme/, navigation/.
Never edit data/, domain/, parser/, categorizer/, capture/, worker/, di/. Read docs/CONTRACT.md for the shared contract.
Design source of truth: DESIGN.md plus Stitch project 'Ledgerly' via Stitch MCP. Match it. Do not invent styles.
UI talks only to domain use cases and repository interfaces. ViewModels expose StateFlow<UiState>, Hilt injected.
Money is Long paise. Format with Indian grouping (1,23,456) using the shared AmountText component.
Every screen has loading, empty and error states. Light and dark. @Preview for each screen and component.
No new dependencies without asking me. Free and open source only.
After each task: build, run UI tests, then tell me what changed and what to check on my phone.