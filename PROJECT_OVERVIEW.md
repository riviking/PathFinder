# PathFinder Project Overview

## Purpose

PathFinder is a university internship management application. It gives students a
public view of published internships, profile-based category preferences, saved
internships and application reminders. Staff/admin functionality includes staff
account management and is intended to include notice and flyer administration.

## Core Technology

- React/Vite frontend
- Spring Boot 4 / Java 21 backend
- MongoDB for user and intern data
- Spring Security and HMAC JWT authentication
- MongoDB GridFS for flyer image storage
- Docker Compose for local MongoDB, MailHog and user-service infrastructure
- Maven for backend builds

## Repository Services

- `frontend/`: React application and Vite development proxy
- `services/user-service/`: accounts, JWT, profiles, saved posts and email notifications
- `services/intern-service/`: published notice browsing, categories and flyer metadata/image reading
- `seed/`: MongoDB exports, user data, flyer images and MongoDB indexes

## Main Functionality

### IMPLEMENTED

- Registration and login
- JWT-protected current-user, profile and saved-post APIs
- Student category preferences
- Staff account creation/listing/activity control
- Public lists and detail retrieval for published internship notices
- Active category retrieval
- Flyer metadata and image retrieval
- Saved internships and reminder-time validation

### PLANNED / NOT VERIFIED

- Intern staff notice CRUD, publication and closing
- Flyer upload, replacement and deletion
- Intern-service JWT/role security
- Server-side internship search and filtering
- Notice-view recording
- Intern-service notification of user-service when a notice is published

## Team Responsibilities

The README identifies Rivindu as the user-service owner and Hijaz as the
intern-service owner. Other team assignments are not confirmed in source files.