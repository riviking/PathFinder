# PathFinder Decisions

## Confirmed by Source

1. **Separate services**
   - User-service owns accounts, profiles, saved posts and notifications.
   - Intern-service owns internship notices, categories and flyers.

2. **Separate databases**
   - `user_db` is used by user-service.
   - `intern_db` is used by intern-service.
   - Local development shares one MongoDB container, not one database.

3. **Shared identifiers**
   - Category IDs are slugs such as `software-it`.
   - Notice IDs are UUID strings.
   - User IDs are MongoDB ObjectId strings.

4. **Shared JWT contract**
   - User-service signs HS256/HMAC JWTs.
   - The subject is the user ID.
   - Role, email and name are claims.

5. **Flyer/notice association**
   - Flyer's `noticeId` field associates flyer metadata with a Notice.
   - There is no enforced database relationship or coordinated lifecycle in source.

## Resolved for Implementation

- Active categories are read from `job_categories`.
- Published notices are read only where `status == "PUBLISHED"`.
- Frontend text/category filtering is currently client-side.

## Pending Confirmation

- `intern-service` runtime port: README/Vite say `8080`; project context says `8082`.
- Target Java package: actual source uses `com.example.intern_service`, while planned documentation uses `com.pathfinder.intern`.
- Required notice-management endpoint paths and schemas.
- Supported flyer types and maximum upload size.
- GridFS bucket name and filename naming policy.
- Whether every Notice must have exactly one Flyer.
- Whether closed notices are visible publicly.
- Whether NoticeView counts one record per student or per view request.
- Whether user-service notification failures should be retried or surfaced.
- Whether `targetedCount` belongs on Notice or only in email-dispatch records.

## Technical Risks Requiring a Decision

1. **Port mismatch**
   - Runtime and frontend proxy cannot be confirmed until the port is fixed.

2. **Security gap**
   - No intern-service JWT validation exists, so future staff endpoints should not be exposed by guessing claims or prefixes.

3. **Flyer lifecycle**
   - Notice and flyer deletions/uploads need an explicit consistency policy.

4. **Data-model drift**
   - Seed notice fields and Java model fields do not match completely.

5. **Service notification**
   - Publication should define behavior for user-service downtime and repeated publication attempts.

6. **Credential handling**
   - Local `.env` credentials must remain uncommitted and deployment values must be environment-supplied.
