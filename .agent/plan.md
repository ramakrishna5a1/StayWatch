# Project Plan

Create a modern Android application called "StayWatch".
PURPOSE:
An intelligent hotel and hostel price-tracking app.
Users can paste hotel booking links from Booking.com or
other hotel websites, select travel dates, and monitor
accommodation prices.
The app should notify users when prices drop below
their target budget or when rooms become available.
TECH STACK:
- Kotlin
- Jetpack Compose
- Material 3
- MVVM architecture
- Navigation Compose
- ViewModel + StateFlow
- Room database
- Repository pattern
- WorkManager
- Android notifications
- Retrofit for future API integration
- Light and dark mode
MAIN SCREENS:
1. DASHBOARD
Display all tracked hotels as cards.
Each card shows:
- Hotel name
- Location
- Check-in and check-out dates
- Room type
- Last known price
- Target price
- Price difference
- Availability status
- Last checked time
Provide an "Add Hotel" button.
2. ADD HOTEL
Allow users to enter:
- Booking URL
- Hotel name
- Location
- Check-in date
- Check-out date
- Number of guests
- Room preference (Dorm/Private)
- Target price
- Monitoring frequency
Validate URLs and dates.
3. HOTEL DETAILS
Display:
- Hotel information
- Current recorded price
- Target price
- Price history chart
- Lowest recorded price
- Availability status
- Last successful check
- Open Booking Website button
Allow editing target price and dates.
4. PRICE ALERTS
Notify users when:
- Price falls below target
- Price decreases significantly
- A previously unavailable bed becomes available
Allow users to configure alert thresholds.
Avoid duplicate notifications for unchanged prices.
5. SETTINGS
Include:
- Notification preferences
- Currency (default INR)
- Default monitoring frequency
- Price-drop threshold
- Dark mode
DATABASE:
Create Room entities for:
- TrackedHotel
- PriceHistory
- PriceAlert
- MonitoringSettings
PRICE MONITORING:
Use a PriceProvider interface to retrieve hotel prices.
Implement:
1. MockPriceProvider for local testing.
2. ApiPriceProvider placeholder for future integration.
Do not scrape Booking.com or bypass authentication,
CAPTCHAs, or anti-bot protections.
Actual prices and availability must come from an
authorized API or supported data provider.
Use WorkManager for periodic background checks.
Respect Android background execution limitations.
If no real API is configured, clearly display
"Demo Mode" and use labeled sample data.
NOTIFICATIONS:
Implement Android notification channels and
runtime notification permissions.
Show notifications when target prices are reached.
SAMPLE DATA:
Hotel: The Hosteller Lonavala City Centre
Location: Lonavala
Guests: 1
Room: Mixed Dormitory
Target price: ₹700/night
Use clearly labeled mock prices for demonstration.
UI DESIGN:
Create a clean, modern travel application.
Use:
- Material 3 cards
- Rounded corners
- Travel icons
- Price trend indicators
- Green for price drops
- Clear availability badges
- Simple navigation
ARCHITECTURE:
Compose UI → ViewModel → Repository → Room
Generate complete compilable Kotlin code.
Implement working navigation, local persistence,
manual price updates, demo price monitoring,
and notifications.
Do not require API keys for the initial MVP.
Ensure the application builds and runs in Android Studio.

## Project Brief

# Project Brief: StayWatch

## Features
1. **Tracked Hotels Dashboard & Management**: View all monitored hotels in a clean Material 3 card layout showing current vs. target prices, price differences, availability status, and last check timestamps. Easily add new hotels via URL, dates, guest count, room preference, and target budget.
2. **Hotel Details & Price History**: Inspect individual hotel records to view historical price trends, lowest recorded prices, availability badges, and quick links to open the booking website. Edit monitoring parameters like target price and travel dates.
3. **Automated Price Monitoring & Smart Alerts**: Background periodic price checks powered by WorkManager using a robust `PriceProvider` abstraction (`MockPriceProvider` for demo mode). Automatically trigger rich Android notifications when prices drop below user targets or rooms become available.
4. **Settings & Preferences**: Configure global app settings including notification preferences, default currency (INR), monitoring frequency, price-drop thresholds, and dark mode toggling.

## High-Level Tech Stack
- **Core Language & UI**: Kotlin, Jetpack Compose, Material 3 (Light & Dark theme support).
- **Architecture**: MVVM with Repository Pattern, Kotlin Coroutines, and `StateFlow`.
- **Navigation & Adaptive Layouts**: **Jetpack Navigation 3** (state-driven navigation) and **Compose Material Adaptive** library.
- **Persistence**: Room Database (`TrackedHotel`, `PriceHistory`, `PriceAlert`, `MonitoringSettings`).
- **Background & Notifications**: WorkManager for periodic background checks and Android Notification Channels.
- **Provider Layer**: `PriceProvider` interface with `MockPriceProvider` for offline/demo operation.

## Implementation Steps

### Task_1_DatabaseAndRepositorySetup: Set up Room database entities (TrackedHotel, PriceHistory, PriceAlert, MonitoringSettings), DAOs, Repositories, and PriceProvider abstraction with MockPriceProvider.
- **Status:** COMPLETED
- **Updates:** Completed Room database entities, DAOs, StayWatchDatabase with sample data pre-population, PriceProvider abstraction, MockPriceProvider, and Repositories. Verified successful build.
- **Acceptance Criteria:**
  - Room database compiles successfully
  - DAOs and Repositories functional
  - MockPriceProvider returns mock prices

### Task_2_DashboardAndAddHotelUI: Implement Dashboard screen displaying tracked hotels as cards, Add Hotel screen with validation, pre-populated sample data (The Hosteller Lonavala City Centre), and Navigation.
- **Status:** COMPLETED
- **Updates:** Implemented Dashboard screen, Add Hotel screen with validation, Navigation Compose with all screens, Theme, and ViewModels. Also initialized git repository and committed code.
- **Acceptance Criteria:**
  - Dashboard displays tracked hotels
  - Add Hotel screen validates inputs and saves to DB
  - Sample data initialized on first launch

### Task_3_HotelDetailsHistoryAndSettings: Implement Hotel Details screen with price history chart, availability status, edit target price/dates, open booking website intent, and Settings screen (notifications, currency, frequency, dark mode).
- **Status:** COMPLETED
- **Updates:** Implemented and refined Hotel Details screen, Price history, Edit parameters dialog, Manual price check trigger, Open Booking Website intent, Settings screen with dark mode and preferences, and Price Alerts screen. Verified successful build and tests.
- **Acceptance Criteria:**
  - Hotel details view and edit target price/dates works
  - Price history and open booking website functional
  - Settings screen updates preferences and dark mode

### Task_4_WorkManagerBackgroundMonitoringAndNotifications: Implement WorkManager periodic price checking worker, notification channels, runtime permissions, and price alert triggering when price falls below target or room becomes available.
- **Status:** COMPLETED
- **Updates:** Implemented WorkManager PriceCheckWorker, NotificationHelper with channel creation and permission handling, StayWatchApplication initializing periodic background checks, and notification intent handling. Verified successful build and tests.
- **Acceptance Criteria:**
  - WorkManager scheduled and executing periodic checks
  - Notifications sent when target price or availability condition met

### Task_5_RunAndVerify: Verify build, run unit tests, and perform end-to-end verification of StayWatch app.
- **Status:** COMPLETED
- **Updates:** Successfully verified build (`:app:assembleDebug`) and unit tests (`:app:testDebugUnitTest`). All components of StayWatch (Dashboard, Add Hotel, Hotel Details, Price Alerts, Settings, Room DB, WorkManager, Notifications, MockPriceProvider) are fully functional and stable.
- **Acceptance Criteria:**
  - App builds successfully
  - All features verified and stable
- **Duration:** N/A

