# BuildConnect
A Sri Lankan construction professional directory web application. House owners can find local contractors; contractors can publish their experience, services and contact details.

## Technologies
- Java 17+ / Spring Boot 3.5.8 (embedded Tomcat)
- HTML and CSS; server-rendered pages, no JavaScript or PHP
- Firebase Authentication (email/password) and Cloud Firestore
- Maven

## Run on Windows (Firebase mode)
1. Extract this ZIP to a new folder. Keep your original project and private key.
2. Open the extracted **BuildConnect** folder in VS Code (the folder containing pom.xml).
3. Ensure Java and Maven work: `java -version`, `mvn -version`.
4. Your previously tested Firebase private key should be at `C:\BuildConnectSecrets\firebase-key.json`. Never put it in the project or GitHub.
5. In https://console.firebase.google.com/ select **buildconnectnew**, then **Settings → General**. Copy **Web API Key**. If missing, register a Web app under **Your apps** and copy only the `apiKey` from its Firebase configuration. Keep the existing Email/Password provider enabled, Firestore created in production mode.
6. Double-click **START-BUILDCONNECT.bat**; paste the Web API key when asked. It is only set for the running process, not committed to source. Wait for Spring Boot to start.
7. Open **http://localhost:8080** in Chrome. No Live Server, XAMPP or external Tomcat required.
8. Check http://localhost:8080/firebase-test to verify Firestore connectivity. Close the server with Ctrl+C.

Alternatively, in VS Code PowerShell:
```powershell
$env:GOOGLE_APPLICATION_CREDENTIALS = "C:\BuildConnectSecrets\firebase-key.json"
$env:FIREBASE_PROJECT_ID = "buildconnectnew"
$env:FIREBASE_WEB_API_KEY = "PASTE_YOUR_WEB_API_KEY_HERE"
mvn spring-boot:run
```

If port 8080 is occupied, stop the old server first. The Java server binds to loopback for local demonstration. Do not expose it externally without HTTPS, deployment security and operational review.

## Temporary offline demonstration (not Firebase)
Double-click **START-DEMO.bat** or run `mvn spring-boot:run "-Dspring-boot.run.profiles=demo"`.
No Firebase key is required. The application explicitly displays a DEMO banner. Accounts/profiles are stored in memory, and are lost on stop. Maven dependencies must already be installed or downloaded. Real Firebase mode is the default.

## Presentation / test sequence
1. Register a CONTRACTOR with a test email and phone number, city Gampaha. Log in.
2. Select Mason (or another service), enter experience and description, check the publication consent box, save.
3. Log out. Register a HOUSE OWNER with a different test email. Log in.
4. Open Find professionals. Search for Gampaha and Mason. Verify the new contractor appears.
5. Click Call or WhatsApp to see the contact option; do not contact real people using test numbers.
6. Search a different city to see no matches. Log out and verify contact details are hidden.
7. Log in as the contractor, uncheck publication and save. Verify the contractor disappears from search.
8. In Firebase console, inspect Authentication → Users and Firestore → users / contractors. Never expose test passwords or credentials.
9. Verify wrong password, mismatched registration passwords, and duplicate email are rejected.

## Data model
- `users/{uid}`: fullname, email, phone, city, role (owner or contractor), createdAt.
- `contractors/{uid}`: fullname, phone, city, cityKey, service, experience, description, availability, updatedAt.
- UID is assigned by Firebase Authentication. Passwords are managed by Firebase Authentication, not Firestore.
- Profiles are initially unpublished until a contractor explicitly saves with publish enabled. Contractor can update service, years of experience, description and availability. Users' account fields are fixed in this MVP.
- Firebase server authentication uses Application Default Credentials from the external service-account file. Login uses Firebase's Identity Toolkit signInWithPassword REST API and verifies the returned ID token via Firebase Admin SDK.
- Firestore security rules deny direct browser access. Keep production rules; Java checks account role, sessions and per-session CSRF token. Firebase Admin bypasses client rules, therefore never share the private key.
- Search queries published records only and filters city/service in Java. This is appropriate for a small academic project; large deployments need pagination and indexed search.
- Phone is shown only to signed-in users when contractor explicitly publishes. No messaging, reviews, verification or booking/payment system is included.

## Source structure
```
BuildConnect/
  pom.xml
  START-BUILDCONNECT.bat
  START-DEMO.bat
  firestore.rules
  src/main/java/com/buildconnect/
      BuildConnectApplication.java
      FirebaseConfig.java
      FirebaseStore.java
      DemoStore.java
      WebController.java
      Models.java
      Pages.java
      Validation.java
  src/main/resources/
      application.properties
      templates/       HTML pages
      static/css/      CSS
```

## Implementation and verification
The original Spring Boot/Firebase dependencies and the account schema have been retained. The root has been reorganized into a standard Maven project; Java now serves the HTML and CSS on the same port, replacing the separate Live Server and JavaScript registration script with standard Java form endpoints. For verification details, see TEST-RESULTS.md. The demo smoke test is optional and requires Python 3.
