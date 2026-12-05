# PathFinder Architecture

## Implemented Components

```text
React/Vite frontend
  ├── /api/auth/**
  ├── /api/users/**
  ├── /api/profile/**
  ├── /api/saved/**
  └── /api/admin/**
          │
          ▼
  user-service :8081
  MongoDB user_db

React/Vite frontend
  ├── /api/notices/**
  ├── /api/categories/**
  └── /api/flyers/**
          │
          ▼
  intern-service: port UNCONFIRMED
  MongoDB intern_db
```

## User Service

**IMPLEMENTED**

- Spring Boot application on port `8081`
- User registration/login
- JWT issuance and validation
- Student profile category preferences
- Saved posts and reminder fields
- Staff account management
- Internal notice-publication endpoint
- Email dispatch handling and MailHog integration

It uses MongoDB collections for users, student profiles, saved posts and email
dispatches. JWT subjects contain the MongoDB user ID.

## Intern Service

**IMPLEMENTED**

- Read published notices
- Read active categories
- Read flyer metadata
- Stream an image from GridFS

**NOT IMPLEMENTED**

- Notice mutation
- Publication/closing workflows
- Flyer mutation
- Staff/internal security filters
- Search/filter queries
- View tracking

The Java package is `com.example.intern_service`. The existing
`fileStructure.md` describes a planned `com.pathfinder.intern` package and larger
architecture; it is not the actual source structure.

## Database Separation

- `user_db`: accounts, profiles, saved posts and email dispatches
- `intern_db`: notices, categories, flyer metadata and planned/seeded notice views
- Both database names share the same MongoDB container in local development.
- GridFS belongs to the MongoDB intern database unless a bucket is explicitly configured.

## Authentication

JWT:

- Algorithm: HS256/HMAC
- Shared secret configuration name: `APP_JWT_SECRET` / `app.jwt.secret`
- Subject: MongoDB user ID
- Claims: `sub`, `role`, `email`, `name`
- Roles: `STUDENT`, `STAFF`, `ADMIN`
- User-service adds `ROLE_` when creating Spring authorities

Intern-service does not currently validate JWTs.

## Service Communication

**IMPLEMENTED in user-service**

`POST /internal/notices/published` expects `X-Internal-Key` and a JSON
`noticeId`, `title`, and `categoryIds`. It responds with `targetedCount`.

**NOT IMPLEMENTED in intern-service**

- HTTP client
- Publication trigger
- Notification retry/error handling
- Target-count storage

## Docker and Deployment

**IMPLEMENTED**

- MongoDB 7 container
- PostgreSQL/notice-db container
- MailHog
- user-service container
- Seed scripts and MongoDB export data

**NOT IMPLEMENTED / UNCONFIRMED**

- intern-service Dockerfile
- intern-service Docker Compose service
- Production separation/configuration for intern-service
- Confirmed intern-service runtime port
