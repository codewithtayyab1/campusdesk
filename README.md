# CampusDesk

A semester desk for university coursework: courses, deadlines, notes, and a credit-weighted GPA. The Android app is the front end. A Kotlin server is the back end. The phone does not invent the data. It signs in, then reads and writes JSON.

This is a student project, not an official university portal.

## Jaldi shuru karein

1. Computer pe JDK 17 ya 21 hona chahiye, aur Android Studio (Ladybug ya us se naya).
2. Server chalao (neeche wale commands). Pehli dafa demo account khud ban jata hai.
3. Android Studio mein `android` folder kholo, emulator start karo, Run dabao.
4. App mein **Fill the demo account** dabao, phir **Sign in**.
5. Server address emulator ke liye `http://10.0.2.2:8741` hai. App pe **Emulator** chip yahi set karti hai.

Demo login: `demo@campusdesk.app` / `demo1234`

## Run the server

From the `server` folder:

```bash
./gradlew run
```

Windows: `gradlew.bat run`

The API listens on port **8741** and on every network interface, so a phone on the same Wi-Fi can reach it. The database file is `server/data/campusdesk.db`. Delete that file to seed the demo account again.

A single jar, if you do not want Gradle at viva time:

```bash
./gradlew shadowJar
java -jar build/libs/campusdesk-server.jar
```

Optional environment variables:

| Variable | Default | Meaning |
| --- | --- | --- |
| `PORT` | `8741` | HTTP port |
| `DB_PATH` | `data/campusdesk.db` | SQLite file |
| `JWT_SECRET` | a dev value printed in code | HMAC secret for login tokens. Change it before any shared deployment. |

## Run the Android app

1. Install [Android Studio](https://developer.android.com/studio). It will download the Android SDK.
2. **File → Open** and choose the `android` directory (not the repository root).
3. Let Gradle sync. If it asks for a JDK, pick 17.
4. Start a device:
   - **Emulator:** create a phone with API 26 or newer. In the app, leave the **Emulator** chip selected.
   - **USB phone:** plug the phone in, enable USB debugging, then run `adb reverse tcp:8741 tcp:8741`. In the app, select **USB phone** (`http://127.0.0.1:8741`).
   - **Same Wi-Fi:** select **Custom** and type `http://<your computer's LAN IP>:8741`. Allow the port through the computer firewall.

The app allows cleartext HTTP on purpose, so a lab machine can host the server without a certificate. Do not point it at a public server until you serve HTTPS and remove that permission.

## What you can show

- Register an account, or sign in as the demo student Ayesha Khan (BS Computer Science, semester 5).
- Home shows open work, overdue work, and the semester GPA.
- Courses, tasks, notes, and marks are normal create / read / update / delete.
- Mark a task to do, in progress, or done from the task list.
- Notes can belong to a course or stay personal.
- Grades explain the formula: weighted course percentage, a 4.0 band, then a credit-hour mean. Courses with no marks are skipped.
- Signing out drops the token on the phone. The rows stay in SQLite.

A second account cannot open the first account's courses. Passwords are stored as bcrypt hashes. The API checks every row against the user id inside the JWT.

## Layout

```
android/     Jetpack Compose app
server/      Ktor API, Exposed, SQLite
docs/        short project report for the submission
```

```
phone  -- HTTP JSON + Bearer token -->  Ktor
                                         |
                                       SQLite
```

## Tests

Server tests cover auth, isolation between students, the GPA, cascade delete, and the demo seed:

```bash
cd server && ./gradlew test
```

The date helpers on the phone have JVM unit tests:

```bash
cd android && ./gradlew test
```

## API

All routes except health and auth expect `Authorization: Bearer <token>`.

| Method | Path | Role |
| --- | --- | --- |
| GET | `/api/health` | Liveness |
| POST | `/api/auth/register` | Create an account and return a token |
| POST | `/api/auth/login` | Return a token |
| GET, PUT | `/api/me` | Profile |
| GET | `/api/dashboard` | Counts, GPA, next deadlines |
| GET, POST | `/api/courses` | List, create |
| GET, PUT, DELETE | `/api/courses/{id}` | One course. Delete also removes its tasks, notes, and marks |
| GET, POST | `/api/assignments` | List, create. List accepts `courseId` and `status` |
| GET, PUT, DELETE | `/api/assignments/{id}` | One task |
| PATCH | `/api/assignments/{id}/status` | Body `{ "status": "DONE" }` |
| GET, POST | `/api/notes` | List, create. `courseId` may be null |
| GET, PUT, DELETE | `/api/notes/{id}` | One note |
| GET | `/api/grades/summary` | Per-course percentage, points, semester GPA, and the band table |
| GET, POST | `/api/grades` | List, create |
| PUT, DELETE | `/api/grades/{id}` | One mark |

Errors are JSON: `{ "error": "what to tell the student" }`.

Example:

```bash
curl -s http://localhost:8741/api/health
curl -s -X POST http://localhost:8741/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"demo@campusdesk.app","password":"demo1234"}'
```

The printable project report is [docs/CampusDesk-Project-Report.docx](docs/CampusDesk-Project-Report.docx). Fill the cover blanks, then print it. The study sheet for the oral exam is [docs/CampusDesk-Viva-Guide.docx](docs/CampusDesk-Viva-Guide.docx). A shorter design note is in [docs/PROJECT.md](docs/PROJECT.md).
