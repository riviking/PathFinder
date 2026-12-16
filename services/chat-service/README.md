# Private chat service

The chat service provides private one-to-one text conversations between authenticated students, staff, and administrators. Conversation data is stored in MongoDB database `chat_db`.

## Configuration

Create a local `.env` file in this directory. It is ignored by Git and must never be committed:

```properties
CHAT_MONGODB_URI=mongodb://localhost:27017/chat_db
JWT_SECRET=the-same-secret-used-by-user-service
```

For Atlas, use a `mongodb+srv://` URI and URL-encode special characters in the password. The JWT secret must be identical to the one used by `user-service`.

## Run locally

Requirements: Java 21 and Maven.

```powershell
cd services\chat-service
mvn spring-boot:run
```

The service listens on `http://localhost:8082`.

The frontend development server proxies:

- `/api/chat` to `http://localhost:8082`
- `/ws` to `ws://localhost:8082`
- `/api/directory` to `http://localhost:8081`

## REST API

All endpoints require the JWT issued by `user-service`.

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/chat/conversations` | List conversations for the current user |
| `POST` | `/api/chat/conversations?participantId=<id>` | Create or open a private conversation |
| `GET` | `/api/chat/conversations/{id}/messages` | Load message history |
| `POST` | `/api/chat/conversations/{id}/messages` | Send `{ "content": "..." }` |
| `POST` | `/api/chat/conversations/{id}/read` | Mark received messages as read |

Authorization is checked against both participant IDs for every conversation request. A third user cannot read or send messages in the conversation.

## WebSocket/STOMP

Connect to `/ws/chat` and include the JWT in the STOMP `CONNECT` frame:

```text
CONNECT
accept-version:1.2
Authorization:Bearer <jwt>
```

Subscribe to `/user/queue/messages`. Send messages to `/app/chat.send` using:

```json
{"conversationId":"<conversation-id>","content":"Hello"}
```

## Troubleshooting

- `Unable to load your conversations`: confirm chat-service is running on port `8082` and restart Vite after changing `vite.config.js`.
- `401 Unauthorized`: verify that `JWT_SECRET` exactly matches `user-service`.
- MongoDB connection failures: verify `CHAT_MONGODB_URI`, Atlas Network Access, and database credentials.
- The frontend chat page requires both `chat-service` and `user-service` to be running.
