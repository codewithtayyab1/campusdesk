# CampusDesk — project note

## Problem

A semester is scattered across a chat thread, a notes app, and a spreadsheet of marks. CampusDesk puts the timetable, the deadlines, the notes, and the running GPA in one place, with the data stored on a server the student can explain.

## Objectives

- Sign a student in and keep later requests tied to that account.
- Let them manage courses, assignments, notes, and marks.
- Compute a semester GPA from the marks they actually entered.
- Keep one student from reading another student's rows.

## Stack

| Part | Choice | Why it is here |
| --- | --- | --- |
| Phone UI | Kotlin, Jetpack Compose, Material 3 | One language with the server, and a current Android UI toolkit |
| Navigation and state | Navigation Compose, ViewModel, DataStore | Token survives process death. Screens stay separate |
| HTTP | Ktor client on the phone, Ktor server on the desktop | Same JSON stack on both sides |
| Database | SQLite through JetBrains Exposed | A single file, no database server to install on a lab PC |
| Passwords | bcrypt, cost 12 | The database never stores the password |
| Session | HMAC JWT, 7 days, claim `uid` | The server does not keep a session table |

Package name on the phone: `app.campusdesk`. Minimum Android version: 8.0 (API 26), because `java.time` is available there.

## Data

`users` — id, name, email (unique), password hash, program, semester

`courses` — id, user id, code, title, instructor, credit hours, color

`assignments` — id, user id, course id, title, details, due instant, priority, status, created instant

`notes` — id, user id, course id (nullable), title, body, updated instant

`grades` — id, user id, course id, title, score, max score, weight

There is no database-level foreign key. When a course is deleted, the service deletes that course's assignments, notes, and grades in the same transaction. Every query also filters on `user_id` taken from the token, not from the request body.

## GPA

For one course:

```
percentage = sum((score / maxScore) * weight) / sum(weight) * 100
```

The percentage is rounded to two decimal places, then mapped:

| Percentage | Points |
| --- | --- |
| 85 and above | 4.0 |
| 80 – 84.99 | 3.7 |
| 75 – 79.99 | 3.3 |
| 70 – 74.99 | 3.0 |
| 65 – 69.99 | 2.7 |
| 60 – 64.99 | 2.3 |
| 55 – 59.99 | 2.0 |
| 50 – 54.99 | 1.0 |
| Below 50 | 0.0 |

Semester GPA is the credit-hour weighted mean of those points. A course with no marks is ignored, so an empty course does not drag the average to zero. `weight` is the item's share of the course (a midterm might be 30). The server rejects a weight outside (0, 100], and a score outside [0, max].

This is a documented teaching scale. It is not a specific university's official transcript rule. The grades screen prints the bands it received from the server, so the phone and the server cannot drift apart.

## Request path

1. The sign-in screen stores the server address (emulator, USB reverse, or a LAN IP).
2. `POST /api/auth/login` checks the bcrypt hash and returns a JWT plus the profile.
3. DataStore stores the token. Later calls send `Authorization: Bearer …`.
4. If the server answers 401, the phone drops the token and returns to sign-in.
5. ViewModels load one screen at a time. Editors send the whole record on save; the status chip on the task list sends only the new status.

## Security choices a viva can press on

- Wrong email and wrong password return the same sentence, so the form does not reveal which accounts exist.
- Email is stored in lower case.
- A missing or expired token is 401. A course id that belongs to someone else is 404, the same as a missing id.
- The dev JWT secret is obvious in source. `JWT_SECRET` replaces it.
- HTTP is cleartext so the project runs in a lab. The manifest says so. A real deployment would terminate TLS and turn cleartext off.

## What was left out on purpose

- The phone has no offline copy. If the server is down, the screens say they cannot reach it.
- There is no push reminder and no attachment upload.
- The GPA scale is not configurable per university.

## How the demo is seeded

If `users` is empty at startup, the server inserts Ayesha Khan, four courses (Data Structures, Operating Systems, Database Systems, Discrete Mathematics), five tasks including one overdue item, three notes, and enough marks for a GPA in the low-to-mid 3s. Registering a new account does not wipe that data.

## Tests worth mentioning

`server/src/test` boots the real routes against a temporary SQLite file. The suite registers two students and checks that one cannot read or delete the other's course, checks validation (short password, duplicate email), checks that deleting a course removes its children, checks a 90/100 mark becomes a 4.0, and signs in as the demo account. `GpaTest` checks the band edges without HTTP. `TimeFmtTest` checks the phone's date labels in Asia/Karachi, including the UTC-midnight conversion the Material date picker requires.
