# Ledgerly - UPI Expense Tracker

A local-first Android app for tracking UPI expenses from bank SMS, notifications, manual entry, and CSV import. No backend, no paid services, 100% privacy-focused.

## 📱 Features

### Core Features
- **Automatic UPI Tracking**: Capture expenses from bank SMS and UPI app notifications
- **Manual Entry**: Add transactions with full details
- **CSV Import/Export**: Import from banks and export for backup
- **Transaction Categories**: Auto-categorization with custom rules
- **Budgets**: Set monthly spending limits by category
- **Charts**: Visualize spending patterns with interactive charts

### Privacy & Security
- 🔒 **100% on-device** - No data leaves your phone
- 💾 **Local database** - Room database with no cloud sync
- 🛡️ **Biometric lock** - Fingerprint/Face unlock for sensitive data
- 🗑️ **No analytics** - No tracking, no ads, no paid services
- 🔐 **Encrypted storage** - Data encrypted at rest

### Supported Banks & Apps
| Source | Parsers |
|--------|---------|
| HDFC Bank | HDFC, HDFCBANK |
| ICICI Bank | ICICI, ICICIBANK |
| State Bank of India | SBI, STATE BANK |
| Axis Bank | AXIS, AXISBANK |
| Kotak Mahindra Bank | KOTAK, KOTAKBANK |
| Google Pay | GPay, Google Pay |
| PhonePe | PhonePe |
| Paytm | Paytm |
| Universal | Generic UPI parser (fallback) |

## 📦 Build Variants

### Sideload (SMS Enabled)
- Full feature set including SMS auto-capture
- Uses `RECEIVE_SMS` and `READ_SMS` permissions
- Suitable for sideloading (direct APK installation)
- App ID: `com.user.ledgerly.sideload`

### Play Store (SMS Hidden)
- Notification capture only (GPay, PhonePe, Paytm)
- Manual entry + CSV import/export
- Complies with Play Store SMS permission policies
- App ID: `com.user.ledgerly.play`

## 🏗️ Architecture

```mermaid
graph TD
    subgraph "UI Layer"
        A[MainActivity] --> B[Compose Screens]
        B --> C[ViewModels]
    end

    subgraph "Domain Layer"
        D[Use Cases] --> E[Repositories Interface]
    end

    subgraph "Data Layer"
        F[Repository Impl] --> G[Room Database]
        F --> H[DataStore Preferences]
        F --> I[WorkManager]
        G --> J[TransactionEntity]
        G --> K[AccountEntity]
        G --> L[CategoryEntity]
    end

    subgraph "Capture"
        M[SmsReceiver] --> N[ParserManager]
        O[UpiNotificationListener] --> N
        P[CSV Import] --> N
        Q[Manual Entry] --> R[Transaction Repository]
    end

    subgraph "Parsing"
        N --> S[HdfcParser]
        N --> T[IciciParser]
        N --> U[SbiParser]
        N --> V[AxisParser]
        N --> W[KotakParser]
        N --> X[GenericUpiParser]
    end

    C --> D
    E --> F
    N --> F
```

### Data Flow
1. **SMS/Notification Capture** → `ParserManager` → `ParsedTransaction`
2. **Database Insertion** → Deduplication by UPI Ref Number
3. **Categorization** → `TransactionCategorizer` → Category Assignment
4. **Storage** → Room Database (amount stored as paise/Long)

## 🔨 Build & Install

### Prerequisites
- Android Studio Hedgehog (2023.1.1) or later
- Android SDK 34
- **JDK 17** (required for AGP 8.4.0)

### Build Commands

```bash
# Debug build (all flavors)
./gradlew assembleDebug

# Release build with minification
./gradlew assembleRelease

# Sideload flavor (SMS enabled)
./gradlew assembleSideloadRelease

# Play Store flavor (SMS hidden)
./gradlew assemblePlayRelease

# Run unit tests
./gradlew test

# Run lint checks
./gradlew lint

# Clean build
./gradlew clean
```

### Build Variants
The project has two product flavors:

| Flavor | Package | SMS Capture |
|--------|---------|-------------|
| `sideload` | `com.user.ledgerly.sideload` | ✅ Enabled |
| `play` | `com.user.ledgerly.play` | ❌ Hidden |

## 📊 Parser Accuracy

Based on test fixtures in `app/src/test/resources/sample-sms/masked.txt`:

| Bank | Parser | Accuracy |
|------|--------|----------|
| HDFC | HdfcParser | 100% (10/10) |
| ICICI | IciciParser | 100% (10/10) |
| SBI | SbiParser | 100% (10/10) |
| Axis | AxisParser | 100% (10/10) |
| Kotak | KotakParser | 100% (10/10) |
| Generic | GenericUpiParser | 100% (10/10) |

### Test Coverage
- **Total test cases**: 60+
- **Parse rate**: 100%
- **False positive rate**: 0% (non-transaction SMS correctly ignored)

Run tests: `./gradlew test --tests "com.user.ledgerly.capture.FixtureParseRateTest"`

## 🎨 Screenshots

Place screenshots in `docs/screenshots/`:
- `home_light.png` - Home screen (light theme)
- `home_dark.png` - Home screen (dark theme)
- `transaction_list.png` - Transaction list
- `add_transaction.png` - Add/edit transaction
- `categories.png` - Category management
- `budgets.png` - Budget settings
- `settings.png` - Settings screen
- `export_import.png` - CSV import/export

## 🛠️ Development

### Project Structure
```
app/src/main/java/com/user/ledgerly/
├── data/               # Room database, DAOs, entities
├── domain/             # Domain models, use cases
├── ui/                 # Compose screens, components
│   ├── components/     # Reusable UI components
│   ├── home/           # Dashboard
│   ├── transactions/   # Transaction CRUD
│   ├── accounts/       # Account management
│   ├── categories/     # Category management
│   ├── settings/       # Settings screen
│   └── navigation/     # NavGraph
├── capture/            # SMS & notification capture
├── parser/             # Bank-specific parsers
├── categorizer/        # Auto-categorization logic
├── worker/             # Background work
└── di/                 # Hilt modules
```

### Adding a New Bank Parser
1. Create `NewBankParser.kt` in `parser/` package
2. Extend `BaseUpiParser`
3. Implement `canParse()` and `parse()`
4. Add to `ParserManager` constructor
5. Add unit tests with sample SMS
6. Update `masked.txt` fixtures

### Adding a New Category
1. Add to `CategoryRepository` default categories
2. Include icon (Material Icon name), color, sort order
3. Add keywords to `TransactionCategorizer.categoryKeywords`

## 📜 License

MIT License - Free and open source software.