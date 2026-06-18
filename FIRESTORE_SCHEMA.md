# Firestore Database Schema Specification

This document details the Firebase Firestore database layout, collection hierarchies, document data models, composite indexes, and data security rules designed for the Offline-First Attendance Tracking and Geolocation Telemetry system.

---

## 1. Database Collections Overview

We model our data using three primary collections at the root level of Firestore to ensure flat, performant indexing and high-throughput queries:

1.  **`users`**: Contains profiles, schedule configurations, and biometric metadata of village officers.
2.  **`attendance_records`**: Tracks state changes in clock-in and clock-out registrations for each officer.
3.  **`geolocation_logs`**: Holds real-time streams of high-frequency GPS coordinate telemetry logs.

```
Firestore Root
 ├── users/ (Collection)
 │    └── [userId] (Document)
 ├── attendance_records/ (Collection)
 │    └── [recordId] (Document)
 └── geolocation_logs/ (Collection)
      └── [logId] (Document)
```

---

## 2. Document Attributes & Schema Specifications

### 2.1 Collection: `users`
*   **Purpose**: Manages access list, biometric face credentials, work schedule thresholds, and basic profile info.
*   **Document ID**: Matches the individual user's serial reference or generated ID string (e.g., `"1"`, `"2"`).

| Field Name | Type | Description |
| :--- | :--- | :--- |
| `id` | `String` | Unique profile ID |
| `name` | `String` | Full name of the user |
| `position` | `String` | Job title (e.g. "Kepala Desa", "Kaur Keuangan") |
| `role` | `String` | Role category: `"Officer"` or `"Manager"` |
| `faceTemplate` | `String` (Nullable) | Simulated high-precision face biometric feature array string |
| `profilePic` | `String` (Nullable) | Base64 encoded portrait image or selected asset identifier |
| `workScheduleStart`| `String` | Default work hours start threshold (`"HH:mm"`, e.g. `"08:00"`) |
| `workScheduleEnd` | `String` | Default work hours end threshold (`"HH:mm"`, e.g. `"16:00"`) |
| `createdAt` | `Timestamp` | System time when the profile was added |
| `updatedAt` | `Timestamp` | System time of last profile modification |

*JSON Schema Sample*:
```json
{
  "id": "4",
  "name": "Budi Santoso",
  "position": "Kaur Kemasyarakatan",
  "role": "Officer",
  "faceTemplate": "FEATURE_VECTOR_512_F32_...",
  "profilePic": "avatar_classic_male",
  "workScheduleStart": "08:00",
  "workScheduleEnd": "16:00",
  "createdAt": "2026-06-18T08:00:00.000Z",
  "updatedAt": "2026-06-18T08:00:00.000Z"
}
```

---

### 2.2 Collection: `attendance_records`
*   **Purpose**: Records individual attendance transactions (Check-in, Check-out, Permissions, Medical leaves).
*   **Document ID**: Composite slug or unique UUID mapping the transaction (e.g., `"userId_date"` or incremented ID).

| Field Name | Type | Description |
| :--- | :--- | :--- |
| `id` | `String` | Unique record record ID |
| `userId` | `String` | Reference ID matching the `users.id` |
| `userName` | `String` | Cached user name representation |
| `userPosition` | `String` | Cached user position for fast listing / exports |
| `date` | `String` | Calendar date (`"YYYY-MM-DD"`) |
| `clockInTime` | `String` (Nullable) | Registration time of clock-in (`"HH:mm:ss"`) |
| `clockOutTime` | `String` (Nullable) | Registration time of clock-out (`"HH:mm:ss"`) |
| `clockInLat` | `Double` (Nullable) | Latitude coordinate captured at Clock In |
| `clockInLng` | `Double` (Nullable) | Longitude coordinate captured at Clock In |
| `clockOutLat` | `Double` (Nullable) | Latitude coordinate captured at Clock Out |
| `clockOutLng` | `Double` (Nullable) | Longitude coordinate captured at Clock Out |
| `status` | `String` | State: `"Hadir"`, `"Terlambat"`, `"Izin"`, `"Sakit"`, `"Alpa"` |
| `faceAuthScore` | `Float` | Biometric face similarity matching confidence (0.0 to 1.0) |
| `faceMatched` | `Boolean` | True if facial structure is verified against templates |
| `faceBase64` | `String` (Nullable) | Captured check-in facial frame data |
| `offlineRecorded` | `Boolean` | True if the event was captured during local network blackouts |
| `notes` | `String` (Nullable) | Custom check-in comments, check-out annotations, or leaf reasons |
| `timestamp` | `Timestamp` | Exact transaction write event time |

*JSON Schema Sample*:
```json
{
  "id": "18",
  "userId": "4",
  "userName": "Budi Santoso",
  "userPosition": "Kaur Kemasyarakatan",
  "date": "2026-06-18",
  "clockInTime": "07:58:12",
  "clockOutTime": "16:03:45",
  "clockInLat": -6.2088,
  "clockInLng": 106.8456,
  "clockOutLat": -6.2089,
  "clockOutLng": 106.8457,
  "status": "Hadir",
  "faceAuthScore": 0.945,
  "faceMatched": true,
  "faceBase64": "data:image/jpeg;base64,...",
  "offlineRecorded": false,
  "notes": "Presensi lancar",
  "timestamp": "2026-06-18T00:58:12.000Z"
}
```

---

### 2.3 Collection: `geolocation_logs`
*   **Purpose**: Logs spatial tracking and movement audit telemetry of devices, ensuring compliance with village radius restrictions.
*   **Document ID**: Generated random UUID string.

| Field Name | Type | Description |
| :--- | :--- | :--- |
| `id` | `String` | Unique random telemetry log reference |
| `userId` | `String` | Identifier matching individual `users` ID |
| `userName` | `String` | Cached user name |
| `latitude` | `Double` | Spatial Latitude coordinate |
| `longitude` | `Double` | Spatial Longitude coordinate |
| `accuracyMeters` | `Double` | GPS signal precision error radius (in meters) |
| `distanceToOfficeMeters` | `Double` | Physical distance to village headquarters center (in meters) |
| `isWithinOfficeBoundaries`| `Boolean` | True if the captured coordinate is within the 100-meter radius |
| `timestamp` | `Timestamp` | System capture date and time |
| `activityType` | `String` | Capture contextual label: `"PERIODIC"` (Auto-tracking), `"CLOCK_IN"`, `"CLOCK_OUT"`, `"MOCK_LOCATION_CHANGE"` |

*JSON Schema Sample*:
```json
{
  "id": "e44d852e-50db-449e-b9ee-3b03666f2898",
  "userId": "4",
  "userName": "Budi Santoso",
  "latitude": -6.2088,
  "longitude": 106.8456,
  "accuracyMeters": 5.0,
  "distanceToOfficeMeters": 0.0,
  "isWithinOfficeBoundaries": true,
  "timestamp": "2026-06-18T01:00:00.000Z",
  "activityType": "CLOCK_IN"
}
```

---

## 3. Recommended Security Rules (`firestore.rules`)

To enforce strict role-based access control and prevent staff manipulation of historical logs, we configure the following Firebase Security Rules:

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {

    // Helper: Checks if the requesting user is authenticated
    function isAuthenticated() {
      return request.auth != null;
    }

    // Helper: Fetches the role of the current user from the 'users' collection
    function getUserRole() {
      return get(/databases/$(database)/documents/users/$(request.auth.uid)).data.role;
    }

    // Helper: Validates if the requesting user is a Manager (Admin)
    function isManager() {
      return isAuthenticated() && (getUserRole() == "Manager");
    }

    // 1. Users Collection Rules
    match /users/{userId} {
      // Anyone logged in can read profile registers
      allow read: if isAuthenticated();
      
      // Only Managers can register, modify, or delete profiles
      allow create, update, delete: if isManager();
    }

    // 2. Attendance Records Rules
    match /attendance_records/{recordId} {
      // Staff can read their own attendance records; Managers can read all records
      allow read: if isAuthenticated() && (resource.data.userId == request.auth.uid || isManager());
      
      // An authenticated user can record their own check-in/out data
      allow create: if isAuthenticated() && (request.resource.data.userId == request.auth.uid || isManager());
      
      // Prevent editing existing historical attendance unless modified by a Manager (e.g., admin override)
      allow update: if isAuthenticated() && (resource.data.userId == request.auth.uid || isManager());
      
      // Only managers can hard-delete logs
      allow delete: if isManager();
    }

    // 3. Geolocation Logs Rules
    match /geolocation_logs/{logId} {
      // High-audit data: Only Managers can read GPS coordinates
      allow read: if isManager();
      
      // Authenticated staff devices can append/write their periodic location coordinate logs
      allow create: if isAuthenticated() && request.resource.data.userId == request.auth.uid;
      
      // Prevent revisionist edits or deletes of spatial telemetry logs
      allow update, delete: if false;
    }
  }
}
```

---

## 4. Required Composite Indexes

To build responsive administrator dashboards with sortable maps and historical timelines, the following composite indexes must be defined in the Firebase Console:

### 4.1 Collection: `attendance_records`

| Index Type | Field Name | Direction | Field Name | Direction | Field Name | Direction |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Composite** | `userId` | `Ascending` | `date` | `Descending` | — | — |
| **Composite** | `status` | `Ascending` | `timestamp` | `Descending` | — | — |

### 4.2 Collection: `geolocation_logs`

| Index Type | Field Name | Direction | Field Name | Direction | Field Name | Direction |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Composite** | `userId` | `Ascending` | `timestamp` | `Descending` | — | — |
| **Composite** | `activityType` | `Ascending`| `timestamp` | `Descending` | — | — |
