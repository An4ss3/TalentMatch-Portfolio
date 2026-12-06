# TalentMatch REST API

The full specification is exported from the running backend (springdoc) to [openapi.json](openapi.json). Swagger UI: http://localhost:8080/swagger-ui.html (click **Authorize** and paste the `accessToken` returned by login).

## Coverage

- Operations documented: **37**; operations implemented in the controllers: **37**.
- Missing from the spec: none. Extra: none.
- Security: global `bearerAuth` (HTTP bearer, JWT). Public operations (security overridden to none): POST /api/auth/register, POST /api/auth/login. Role rules (`@PreAuthorize`) and ownership checks are listed in ARCHITECTURE §4.
- Errors use RFC 9457 `ProblemDetail`: 400 (with `fieldErrors`), 401, 403, 404 (also for records outside the caller's scope), 409.

## Representative examples

Captured on 2026-12-05 from the local backend with the demo data. Only read-only calls and requests rejected before any write were used, so no data was changed.

### Login

`POST /api/auth/login`

```json
{"email":"sara.benali@talentmatch.local","password":"Demo@2026"}
```

Response **200**

```json
{
  "accessToken": "eyJraWQiOiJaQ1JkR050dkc4...(truncated)",
  "tokenType": "Bearer",
  "expiresAt": "2026-12-05T02:58:45.633245900Z",
  "user": {
    "id": 2,
    "email": "sara.benali@talentmatch.local",
    "firstName": "Sara",
    "lastName": "Benali",
    "phone": "+212 600 000 002",
    "role": "RECRUITER",
    "active": true,
    "createdAt": "2026-05-16T19:54:13.180689Z"
  }
}
```

### Wrong password

`POST /api/auth/login`

```json
{"email":"sara.benali@talentmatch.local","password":"wrong-pass1"}
```

Response **401**

```json
{
  "detail": "Invalid email or password",
  "instance": "/api/auth/login",
  "status": 401,
  "title": "Unauthorized"
}
```

### Current user

`GET /api/auth/me` with `Authorization: Bearer <token>`

Response **200**

```json
{
  "id": 7,
  "email": "omar.tazi@mail.local",
  "firstName": "Omar",
  "lastName": "Tazi",
  "phone": null,
  "role": "CANDIDATE",
  "active": true,
  "createdAt": "2026-06-07T19:54:13.180689Z"
}
```

### Search published offers (candidate)

`GET /api/jobs?q=developer&contractType=CDI&sort=title,asc&size=2` with `Authorization: Bearer <token>`

Response **200**

```json
{
  "content": [
    {
      "id": 2,
      "reference": "JOB-2026-0002",
      "title": "Angular Front-End Developer",
      "description": "Build responsive Angular interfaces with Angular Material, write unit tests and work closely with designers.",
      "department": "Engineering",
      "location": "Rabat",
      "contractType": "CDI",
      "workMode": "REMOTE",
      "salaryMin": 14000,
      "salaryMax": 20000,
      "positions": 1,
      "deadline": "2026-12-22",
      "status": "PUBLISHED",
      "publishedAt": "2026-07-05T19:54:13.180689Z",
      "recruiterId": 2,
      "recruiterName": "Sara Benali",
      "openForApplications": true,
      "createdAt": "2026-07-02T19:54:13.180689Z",
      "updatedAt": "2026-07-05T19:54:13.180689Z"
    },
    {
      "id": 1,
      "reference": "JOB-2026-0001",
      "title": "Senior Java Developer",
      "description": "Design and build Spring Boot services for our recruitment and HR products. Mentor junior developers and take part in architecture decisions.",
      "department": "Engineering",
      "location": "Casablanca",
      "contractType": "CDI",
      "workMode": "HYBRID",
      "salaryMin": 18000,
      "salaryMax": 25000,
      "positions": 2,
      "deadline": "2027-01-01",
      "status": "PUBLISHED",
      "publishedAt": "2026-06-15T19:54:13.180689Z",
      "recruiterId": 2,
      "recruiterName": "Sara Benali",
      "openForApplications": true,
      "createdAt": "2026-06-12T19:54:13.180689Z",
      "updatedAt": "2026-06-15T19:54:13.180689Z"
    }
  ],
  ... (truncated)
```

### Application detail (recruiter owner)

`GET /api/applications/12` with `Authorization: Bearer <token>`

Response **200**

```json
{
  "application": {
    "id": 12,
    "status": "INTERVIEW",
    "submittedAt": "2026-08-24T19:54:13.180689Z",
    "updatedAt": "2026-09-01T10:00:00Z",
    "candidateId": 7,
    "candidateName": "Omar Tazi",
    "candidateEmail": "omar.tazi@mail.local",
    "jobOfferId": 1,
    "jobReference": "JOB-2026-0001",
    "jobTitle": "Senior Java Developer",
    "jobStatus": "PUBLISHED",
    "recruiterId": 2,
    "recruiterName": "Sara Benali"
  },
  "coverLetter": "I am very interested in this position and believe my experience matches your needs.",
  "history": [
    {
      "fromStatus": null,
      "toStatus": "SUBMITTED",
      "comment": null,
      "changedById": 7,
      "changedByName": "Omar Tazi",
      "changedAt": "2026-08-24T19:54:13.180689Z"
    },
    {
      "fromStatus": "SUBMITTED",
      "toStatus": "IN_REVIEW",
      "comment": null,
      "changedById": 2,
      "changedByName": "Sara Benali",
      "changedAt": "2026-08-26T19:54:13.180689Z"
    },
    {
      "fromStatus": "IN_REVIEW",
      "toStatus": "INTERVIEW",
      "comment": "First interview scheduled",
      "changedById": 2,
      "changedByName": "Sara Benali",
      "changedAt": "2026-09-01T10:00:00Z"
    }
  ],
  "interviews": [
    {
  ... (truncated)
```

### Same application, other recruiter

`GET /api/applications/12` with `Authorization: Bearer <token>`

Response **404**

```json
{
  "detail": "Application not found",
  "instance": "/api/applications/12",
  "status": 404,
  "title": "Not found"
}
```

### Duplicate application (rejected before any write)

`POST /api/applications` with `Authorization: Bearer <token>`

```json
{"jobOfferId":1}
```

Response **409**

```json
{
  "detail": "You have already applied to this job offer",
  "instance": "/api/applications",
  "status": 409,
  "title": "Operation not allowed"
}
```

### Invalid job offer (validation, nothing saved)

`POST /api/jobs` with `Authorization: Bearer <token>`

```json
{"title":"","description":"x","location":"Rabat","contractType":"CDI","workMode":"REMOTE","salaryMin":5000,"salaryMax":1000,"positions":0}
```

Response **400**

```json
{
  "detail": "One or more fields are invalid",
  "instance": "/api/jobs",
  "status": 400,
  "title": "Validation failed",
  "fieldErrors": {
    "title": "must not be blank",
    "positions": "must be greater than or equal to 1",
    "salaryRangeValid": "salaryMin must be less than or equal to salaryMax"
  }
}
```

### Candidate calling an admin endpoint

`GET /api/users` with `Authorization: Bearer <token>`

Response **403**

```json
{
  "detail": "You are not allowed to perform this operation",
  "instance": "/api/users",
  "status": 403,
  "title": "Forbidden"
}
```

### Missing token

`GET /api/dashboard`

Response **401**

```json
{
  "type": "about:blank",
  "title": "Unauthorized",
  "status": 401,
  "detail": "Authentication is required or the token is invalid, expired or revoked"
}
```

### Candidate dashboard

`GET /api/dashboard` with `Authorization: Bearer <token>`

Response **200**

```json
{
  "role": "CANDIDATE",
  "indicators": [
    {
      "key": "submittedApplications",
      "label": "Applications sent",
      "value": 5
    },
    {
      "key": "inProgress",
      "label": "In progress",
      "value": 4
    },
    {
      "key": "upcomingInterviews",
      "label": "Upcoming interviews",
      "value": 2
    },
    {
      "key": "acceptedApplications",
      "label": "Accepted",
      "value": 0
    },
    {
      "key": "unreadNotifications",
      "label": "Unread notifications",
      "value": 1
    }
  ],
  "charts": [
    {
      "key": "applicationsByStatus",
      "label": "Applications by status",
      "type": "doughnut",
      "points": [
        {
          "label": "SUBMITTED",
          "value": 2
        },
        {
          "label": "IN_REVIEW",
          "value": 0
        },
        {
          "label": "INTERVIEW",
  ... (truncated)
```

### Unread notifications (admin)

`GET /api/notifications/unread-count` with `Authorization: Bearer <token>`

Response **200**

```json
{
  "count": 0
}
```
