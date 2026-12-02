# UPI Expense Tracker (Ledgerly) - Project Documentation

## Overview
Local-first Android app for tracking UPI expenses from bank SMS, notifications, manual entry, and CSV import. No backend by default. No paid services.

## Stack
- **Language**: Kotlin
- **UI**: Jetpack Compose (Material 3)
- **Architecture**: MVVM + Repository pattern
- **DI**: Hilt
- **Database**: Room
- **Preferences**: DataStore
- **Background Work**: WorkManager
- **Async**: Coroutines/Flow
- **Charts**: Vico
- **Auth**: AndroidX Biometric
- **Testing**: JUnit, MockK
- **minSdk**: 26

## Project Structure
```
app/src/main/java/com/prasoon/ledgerly/
├── data/
│   ├── db/              # Room database, DAOs, entities
│   ├── entity/          # Room entities (Transaction, Account, Category)
│   ├── dao/             # Data Access Objects
│   ├── repository/      # Repository implementations
│   └── util/            # Type converters
├── domain/
│   └── model/           # Domain models
├── ui/
│   ├── components/      # Reusable Compose components
│   ├── home/            # Home/Dashboard screen
│   ├── transactions/    # Transaction list, detail, add/edit
│   ├── accounts/        # Account management
│   ├── categories/      # Category management
│   ├── settings/        # Settings screen
│   ├── theme/           # Material 3 theme
│   └── navigation/      # Navigation graph
├── capture/
│   ├── SmsReceiver      # SMS broadcast receiver
│   └── UpiNotificationListener  # Notification listener service
├── parser/
│   ├── UpiParser        # Parser interface & base class
│   ├── HdfcParser       # HDFC Bank parser
│   ├── IciciParser      # ICICI Bank parser
│   ├── SbiParser        # State Bank of India parser
│   ├── AxisParser       # Axis Bank parser
│   ├── KotakParser      # Kotak Mahindra Bank parser
│   ├── GenericUpiParser # Fallback parser
│   └── ParserManager    # Routes to appropriate parser
├── categorizer/
│   └── TransactionCategorizer  # Auto-categorization logic
├── worker/
│   └── TransactionProcessWorker  # Background transaction processing
└── di/
    └── AppModule        # Hilt modules
```

## Core Rules

### 1. Money Handling
- **Always store money as Long paise** (1₹ = 100 paise)
- Never use Float/Double for monetary values
- Use `Transaction.parseAmount()` and `Transaction.formatAmount()` for conversions

### 2. Deduplication
- Transactions deduplicated by **UPI reference number** (unique index in Room)
- Use `OnConflictStrategy.IGNORE` on insert

### 3. Privacy & Security
- **Never log raw SMS or notification text in release builds**
- Never commit secrets, keystore, or real SMS
- Use `sample-sms/masked.txt` for test fixtures
- Hash raw text with SHA-256 for dedupe tracking

### 4. Parser Architecture
- One class per bank, implementing `UpiParser` interface
- Common `BaseUpiParser` with shared regex patterns
- All parsers unit tested with fixtures
- Generic parser as fallback

### 5. UI Guidelines
- Match screenshots in `docs/design/` when present
- Material 3 theming with dynamic colors
- Responsive layouts for phone/tablet

### 6. Development Practices
- Small, focused commits with clear messages
- Explain what changed after each task
- Run unit tests after changes and report results
- Ask before adding any new dependency
- Free and open source dependencies only

## Key Components

### Database Entities
- **TransactionEntity**: Core transaction with UPI ref, amount (paise), timestamp, accounts, categories
- **AccountEntity**: User's bank accounts/VPA with bank name, type, default flag
- **CategoryEntity**: Hierarchical categories with icons, colors, system/custom flag

### Parsers (Bank-Specific)
| Parser | Sender Patterns |
|--------|-----------------|
| HdfcParser | HDFC, HDFCBANK |
| IciciParser | ICICI, ICICIBANK |
| SbiParser | SBI, STATE BANK |
| AxisParser | AXIS, AXISBANK |
| KotakParser | KOTAK, KOTAKBANK |
| GenericUpiParser | Any "UPI" in body |

### Capture Sources
1. **SMS Receiver** - `android.provider.Telephony.SMS_RECEIVED`
2. **Notification Listener** - `NotificationListenerService`
3. **Manual Entry** - User input form
4. **CSV Import** - File picker + parser

### Background Processing
- `TransactionProcessWorker` (WorkManager) handles:
  - Parsing SMS/notification
  - Categorization
  - Database insertion
  - Deduplication check

## Testing
- Unit tests in `app/src/test/`
- Parser tests with fixtures in `app/src/test/resources/sample-sms/`
- Run with: `./gradlew test`

## Build Commands
```bash
# Build debug APK
./gradlew assembleDebug

# Run unit tests
./gradlew test

# Run lint
./gradlew lint

# Clean build
./gradlew clean
```

## Adding New Bank Parser
1. Create `NewBankParser.kt` extending `BaseUpiParser`
2. Implement `canParse()` and `parse()`
3. Add to `ParserManager` constructor and parsers list
4. Add unit tests with sample SMS in `sample-sms/`
5. Run tests to verify

## Adding New Category
1. Add to default categories in `CategoryRepository` init
2. Include icon (Material Icons name), color, sort order
3. Add keywords to `TransactionCategorizer.categoryKeywords`

## Dependencies Policy
- Only free, open-source libraries
- Prefer AndroidX/Jetpack libraries
- Ask before adding new dependencies
- Check license compatibility (Apache 2.0, MIT, BSD preferred)

## Git Workflow
- Main branch: `main`
- Small focused commits
- Commit message format: `type(scope): description`
  - Types: feat, fix, refactor, test, docs, chore
- No direct commits to main (use PRs in team setting)

## Important Files
- `app/build.gradle.kts` - Dependencies
- `app/src/main/AndroidManifest.xml` - Permissions, services
- `gradle.properties` - Gradle config
- `settings.gradle.kts` - Project config

## Sample SMS Fixtures
Located at `app/src/test/resources/sample-sms/masked.txt`
Format: `SENDER|BODY|EXPECTED_UPI_REF|EXPECTED_AMOUNT_PAISE|EXPECTED_IS_EXPENSE`

## Debugging
- Use `logcat` with tag filters: `SmsReceiver`, `ParserManager`, `TransactionProcessWorker`
- Database inspector in Android Studio for Room data
- DataStore preferences via `adb shell cmd datastore`

## Release Checklist
- [ ] ProGuard/R8 rules for release
- [ ] No debug logs with sensitive data
- [ ] Version code/name bumped
- [ ] Keystore configured (local only)
- [ ] All tests passing
- [ ] Lint clean