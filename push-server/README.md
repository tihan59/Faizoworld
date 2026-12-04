# FaizoWorld Free Push Server (No Firebase Blaze Card Needed)

Firebase Cloud Messaging (FCM) and Firestore listeners via `firebase-admin` work on the **100% Free Firebase Spark Plan** when run as a standard Node.js process on any free host (such as Render, Koyeb, Fly.io, or your own server/PC).

## Setup (Free)
1. In Firebase Console -> **Project settings -> Service accounts -> Generate new private key**, download the JSON file.
2. Host `push-server/` on any free Node.js host (`npm install && npm start`) and set the environment variable:
   - `FIREBASE_SERVICE_ACCOUNT_JSON` = full contents of the downloaded service account JSON.
3. Also note: FaizoWorld Android already ships built-in **Instant Background Alerts (`remoteMessaging` service)** + **15-minute `JobScheduler` backup** on-device for $0, even without deploying any server.
