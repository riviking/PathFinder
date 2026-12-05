# PathFinder API Contracts

## Status Definitions

- `IMPLEMENTED`: source controller and service flow exists
- `PLANNED`: documented or referenced, but no complete intern-service implementation
- `UNVERIFIED`: contract may exist in documentation but runtime behavior is not confirmed

## User Service

Base URL: `http://localhost:8081`

| Method | Endpoint | Access | Request | Response | Status |
|---|---|---|---|---|---|
| POST | `/api/auth/register` | Public | `{email, password}` | `{message}` | IMPLEMENTED |
| POST | `/api/auth/login` | Public | `{email, password}` | `{token, user}` shape should be confirmed in `LoginResponse` | IMPLEMENTED |
| GET | `/api/users/me` | Authenticated | Bearer JWT | `{id,email,name,role}` | IMPLEMENTED |
| GET | `/api/profile` | STUDENT | Bearer JWT | Profile/category response | IMPLEMENTED |
| PUT | `/api/profile/categories` | STUDENT | `{categoryIds:string[]}` | Updated profile | IMPLEMENTED |
| PUT | `/api/saved/{noticeId}` | STUDENT | `{title,company,deadline,reminderAt}` | Saved-post response | IMPLEMENTED |
| DELETE | `/api/saved/{noticeId}` | STUDENT | None | `204` | IMPLEMENTED |
| GET | `/api/profile/saved` | STUDENT | None | Saved-post array | IMPLEMENTED |
| POST | `/api/admin/staff` | ADMIN | `{name,email,password}` | `{id,email,role}` | IMPLEMENTED |
| GET | `/api/admin/staff` | ADMIN | None | Staff array | IMPLEMENTED |
| PATCH | `/api/admin/staff/{id}/active` | ADMIN | `{active:boolean}` | Staff response | IMPLEMENTED |
| POST | `/internal/notices/published` | Internal key | `{noticeId,title,categoryIds}` | `{targetedCount}` | IMPLEMENTED in user-service |

The internal endpoint requires `X-Internal-Key`. JWT role authorization follows
the user-service `SecurityConfig`: admin, student and authenticated routes.

## Intern Service

Base URL: `http://localhost:8082`

Existing intern-service APIs:

| Method | Endpoint | Access | Request | Response | Status |
|---|---|---|---|---|---|
| GET | `/api/notices` | Public | None | `NoticeResponse[]` | IMPLEMENTED |
| GET | `/api/notices/{noticeId}` | Public | Path ID | `NoticeResponse` or `404` | IMPLEMENTED |
| GET | `/api/categories` | Public | None | `{id,name}[]` | IMPLEMENTED |
| GET | `/api/flyers/{noticeId}` | Public | Path ID | `{noticeId,contentType,size,imageUrl}` | IMPLEMENTED |
| GET | `/api/flyers/{noticeId}/image` | Public | Path ID | Inline image stream | IMPLEMENTED |

All existing intern endpoints are currently permitted by
`SecurityConfig`; there is no JWT filter in the actual source package.

## Notice Response

The existing `NoticeResponse` contains ID, title, company, description,
category ID/name, work mode, location, duration, compensation fields, deadline,
application fields, eligible years/faculties, published timestamp and optional
flyer image URL.

## Proposed Intern Contracts

The following are **PLANNED**, not implemented:

- Notice create/edit/delete
- Notice publish/close
- Staff flyer upload/replace/delete
- Server-side search and category/location/compensation/work-mode/deadline filters
- Internal notice summary
- Notice-view recording

The required staff endpoint paths and request schemas are not confirmed.

## JWT Integration Contract

Intern-service should be compatible with user-service tokens if it validates:

- HMAC secret from `APP_JWT_SECRET`
- `sub` as user ID
- `role` claim with `STUDENT`, `STAFF` or `ADMIN`
- `email` and `name` claims
- HS256 signatures

This is **PLANNED**, because intern-service currently has no JWT filter.
