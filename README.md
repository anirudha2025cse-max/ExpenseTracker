# Expense Tracker

Expense Tracker is a personal, offline Android app for recording expenses in INR and incoming UPI payments. It starts with an empty transaction history and zero balances.

- Home shows spending by period and payment method, available balances, UPI activity, and five recent transactions.
- History combines purpose search with period, payment method, and transaction type filters. Open a transaction to edit or delete it.
- Add records expenses or incoming UPI payments. It can save the current time or a custom date and time.
- Analytics includes a payment-method doughnut chart, spending trends, and net recorded UPI activity.
- Settings adjusts credit card and cash balances, switches themes, and exports CSV or Excel files.

The app targets Android 15 and supports Android 8.0 and later. It uses Kotlin, Jetpack Compose Material 3, Navigation Compose, Android ViewModel, Room, DataStore, coroutines, and Gradle Kotlin DSL. Charts use Compose Canvas. CSV and XLSX files are created locally through Android's document picker.

## Project layout

| Location | Contents |
| --- | --- |
| app/src/main/java/com/personal/expensetracker/data | Room entities and DAO, repository, and appearance preferences |
| app/src/main/java/com/personal/expensetracker/domain | Money, calendar filters, and analytics calculations |
| app/src/main/java/com/personal/expensetracker/ui | ViewModel, screens, navigation, and theme |
| app/src/main/java/com/personal/expensetracker/util/export | CSV and Excel writers |
| app/src/test | Tests that run on a JVM |
| app/src/androidTest | Tests that require Android |
| .github/workflows/android-build.yml | Private GitHub Actions builds |

## Financial rules

Room stores one transaction row per record, one current balance row, and an internal log of manual balance replacements. Money is stored as whole paise. Spending totals come from transaction records, and incoming UPI payments are calculated separately. Credit card and cash expenses reduce their corresponding balances. UPI transactions leave both balances unchanged.

An edit reverses the original expense and applies its replacement. Deleting an expense reverses its deduction. A manual adjustment replaces the current balance, and later edits and deletions apply their differences to the current balance. Associated writes commit together in a Room transaction. Saves that would take a tracked balance further below zero require confirmation.

The week starts on Sunday and ends on Saturday. Filters include both dates in a custom range. Home, History, Analytics, and Export use device-local calendar boundaries. Room stores UTC epoch milliseconds so records sort by the actual transaction time.

## Build on GitHub without Android Studio

1. Create an empty **private** GitHub repository with main as the default branch.
2. Add the project files, including the hidden .github directory and the Gradle wrapper. Keep personal exports, local build output, and signing material out of Git. You can use Git initially from the Codex terminal after authorizing repository operations.
3. Push to main. GitHub Actions runs the debug workflow on pushes and pull requests to main. You can also open **Actions**, select **Android build**, and choose **Run workflow**.
4. Open the completed run. Under **Artifacts**, download **expense-tracker-debug** for initial testing, or **expense-tracker-release** when a signed release build was requested. Extract the APK from the downloaded archive.

The workflow uses Java 17, Android SDK 35, and Gradle 8.11.1. It runs unit tests and Android lint before uploading the debug APK. Android instrumented tests are a separate device check.

## Set up permanent release signing

Set up your release key before storing important financial records. Keep the keystore and a secure copy of its passwords under your control. Losing the key prevents in-place updates signed with that key.

On a trusted computer with a JDK, choose a secure location outside the Git repository and run the following command there. The tool prompts for the key and store passwords.

    keytool -genkeypair -v -keystore expense-tracker-release.p12 -storetype PKCS12 -alias expense-tracker -keyalg RSA -keysize 2048 -validity 10000

Use the same store and key password if your JDK requires this for PKCS12. Convert the keystore to Base64 locally. Base64 is an encoding, so handle the output like the keystore itself. On PowerShell the following command puts that value on the clipboard for pasting directly into GitHub. Clear the clipboard after saving the secret.

    [Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path -LiteralPath 'expense-tracker-release.p12').Path)) | Set-Clipboard

In the private repository, open **Settings**, then **Environments**, and create **personal-release**. Under that environment, add these secrets.

| Secret | Value |
| --- | --- |
| EXPENSE_KEYSTORE_BASE64 | Base64 of the complete keystore file |
| EXPENSE_KEYSTORE_PASSWORD | Keystore password |
| EXPENSE_KEY_ALIAS | The key alias, such as expense-tracker |
| EXPENSE_KEY_PASSWORD | Private key password |

Select **Actions → Android build → Run workflow** on main and enable the signed release input. The release job runs only for a manual run on main after the debug checks succeed. It writes the keystore into a temporary file on the runner and verifies the APK signature before upload. Pull request jobs only build the debug APK.

## Install and update on Android

Transfer the APK to your phone, open it, then follow Android's prompts to allow installation from the app opening the APK. For routine updates, increment versionCode in app/build.gradle.kts and install the newly signed release over the existing app. Keep the application ID and release signing key the same to preserve the app's data.

The debug and release builds share the same application ID. Switching from a debug-signed APK to a release signed with a different key may require uninstalling the debug app. Uninstalling or clearing app data erases its local records.

## Tests and limitations

The GitHub workflow runs these checks. Use gradlew.bat on Windows if you later choose to configure a compatible local SDK.

    bash ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

For database and Compose checks, connect a dedicated test device or start an emulator and use the following task.

    bash ./gradlew :app:connectedDebugAndroidTest

The JVM tests cover balance math, precision, date filtering, statistics, chart buckets, and CSV/XLSX contents. Instrumented checks cover transaction atomicity, duplicate saves, reopening the database, and navigation. The database is at schema version 1. When changing the schema, retain the exported schema and add a tested migration before distributing the update.

CSV uses UTF-8 with a BOM and quotes fields. XLSX stores descriptions as text and stores amounts that exceed Excel's numeric precision as exact text. The export contains transactions for the chosen range. It is a report, and the app has no restore function.

## Privacy

The app has no Internet permission, telemetry, or account. The manifest disables Android cloud backup and excludes files from device transfer where supported. Financial data stays on-device. An export goes to the location you choose in Android's picker, which can also list cloud storage providers. Choose a local folder for an offline export. Protect exports separately because they contain your transaction data.
