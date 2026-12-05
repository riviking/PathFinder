# PathFinder Implementation Status

## User Service

| Area | Status | Evidence |
|---|---|---|
| User registration and login | COMPLETED | Auth controllers, service and JWT implementation |
| Current-user endpoint | COMPLETED | `/api/users/me` |
| Student profiles/categories | COMPLETED | Profile controller and MongoDB repository |
| Saved internships | COMPLETED | Save, unsave and list endpoints |
| Reminder fields | COMPLETED | Reminder timestamp is stored and validated |
| Staff account administration | COMPLETED | Create, list and activate/deactivate staff |
| JWT authentication | COMPLETED | HS256 service and filter |
| Internal publication endpoint | IN PROGRESS | Endpoint exists, email dispatch is implemented; intern-service caller is absent |
| Tests | IN PROGRESS | Auth, feature and JWT unit/API tests exist |

## Intern Service

| Area | Status | Evidence |
|---|---|---|
| Published notice list/detail | COMPLETED | Notice repository and controller/service flow |
| Active categories | COMPLETED | Category repository and public endpoint |
| Flyer metadata | COMPLETED | Flyer repository lookup |
| Flyer image retrieval | COMPLETED | GridFS filename lookup and streaming |
| Notice draft create/edit | NOT STARTED | No controllers/services/repositories methods |
| Notice publish/close/delete | NOT STARTED | No mutation endpoints or lifecycle methods |
| Server-side search/filter | NOT STARTED | Frontend currently performs local category/text filtering |
| Notice views | NOT STARTED | Seed collection exists; no Java entity/repository |
| Flyer upload/replace/delete | NOT STARTED | Read-only flyer service |
| Intern JWT security | NOT STARTED | No JWT filter/service/dependencies |
| Internal publication client | NOT STARTED | No RestClient/WebClient implementation |
| Targeted-count storage | NOT STARTED | Notice Java model has no `targetedCount` field |

## Frontend

| Area | Status | Evidence |
|---|---|---|
| Login/register | COMPLETED | Auth context and auth pages |
| Student dashboard | IN PROGRESS | Notice/category integration works; filtering is client-side |
| Internship detail | COMPLETED | Notice detail and saved-post integration |
| Profile and category preferences | COMPLETED | Profile APIs integrated |
| Saved internships/reminders | COMPLETED | User-service APIs integrated |
| Staff account management | COMPLETED | Admin API integration |

## Infrastructure

| Area | Status | Evidence |
|---|---|---|
| Local MongoDB | COMPLETED | Docker Compose MongoDB container |
| User database isolation | COMPLETED | `user_db` configuration |
| Intern database configuration | IN PROGRESS | URI property exists; local/Atlas configuration is not unified |
| Dockerized intern-service | NOT STARTED | No Dockerfile or Compose entry |
| Production configuration | NOT STARTED | Development values and optional local environment are used |

## Known Technical Issues

- Intern-service port is conflicting/unclear: README says `8080`, task context says `8082`, Vite proxies to `8080`.
- Intern-service and project documentation use different Java packages.
- `fileStructure.md` describes many classes that do not exist in source.
- Seed notices contain fields absent from the Java `Notice` model.
- Intern-service has no enum-backed compensation/status/work-mode model.
- No intern-service JWT or internal-key filter exists.
- GridFS is identified by filename rather than an immutable file ID.
- Flyer's `noticeId` relationship is not enforced by source.
- No intern-service repository/index setup for notice views or flyer uniqueness.
- The `.env` file can hold a real database credential; it must remain uncommitted.

## Integration Gaps

- Intern-service cannot publish or notify user-service.
- Intern-service cannot authorize staff/admin JWTs.
- Server-side notice filtering is absent.
- Notice and flyer lifecycle operations are disconnected.
- No end-to-end test covers publication, emails and browse visibility.
