# Smart Campus Ops Hub - API Documentation

Base URL: `http://localhost:8080`
All successful responses (except file downloads) are wrapped in a generic [ApiResponse](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/common/dto/ApiResponse.java#12-60) format:
```json
{
  "success": true,
  "message": "...",
  "data": { ... }
}
```

---

## 1. Authentication (`/api/v1/auth`)

### 1.1 Sign Up
- **Method**: `POST`
- **Path**: `/api/v1/auth/signup`
- **Headers**: `Content-Type: application/json`
- **Body**:
  ```json
  {
    "name": "Jane Doe",
    "email": "jane@campus.edu",
    "password": "SecurePassword123!"
  }
  ```
- **Response Data**: Returns [AuthResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/auth/dto/AuthResponseDto.java#8-19) containing an `accessToken` and user info.

### 1.2 Login
- **Method**: `POST`
- **Path**: `/api/v1/auth/login`
- **Headers**: `Content-Type: application/json`
- **Body**:
  ```json
  {
    "email": "jane@campus.edu",
    "password": "SecurePassword123!"
  }
  ```
- **Response Data**: Returns [AuthResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/auth/dto/AuthResponseDto.java#8-19) containing an `accessToken`.

### 1.3 Get Current User
- **Method**: `GET`
- **Path**: `/api/v1/auth/me`
- **Headers**: `Authorization: Bearer <your_jwt_token>`
- **Response Data**: Returns user details (id, name, email, role).

---

## 2. User Administration (`/api/v1/users`)
*Note: Requires `ADMIN` role.*

### 2.1 Get All Users
- **Method**: `GET`
- **Path**: `/api/v1/users`
- **Headers**: `Authorization: Bearer <your_jwt_token>`
- **Response Data**: Array of users.

### 2.2 Update User Role
- **Method**: `PATCH`
- **Path**: `/api/v1/users/{uuid}/role`
- **Headers**: `Authorization: Bearer <your_jwt_token>`, `Content-Type: application/json`
- **Body**:
  ```json
  {
    "role": "TECHNICIAN" // Must be USER, TECHNICIAN, or ADMIN
  }
  ```
- **Response Data**: Updated user details.

---

## 3. Incident Tickets (`/api/v1/tickets`)

### 3.1 Create Ticket
- **Method**: `POST`
- **Path**: `/api/v1/tickets`
- **Headers**: `Authorization: Bearer <your_jwt_token>`
- **Content-Type**: `multipart/form-data`
- **Form Data Parameters**:
  - `ticket`: (Required) JSON string containing ticket details. Example:
    ```json
    {
      "title": "Projector not displaying colors correctly",
      "description": "The projector in Room 302 has a purple tint.",
      "category": "IT_EQUIPMENT", // ELECTRICAL, PLUMBING, IT_EQUIPMENT, FURNITURE, HVAC, CLEANING, SECURITY, OTHER
      "priority": "HIGH",         // LOW, MEDIUM, HIGH, CRITICAL
      "location": "Building A, Room 302",
      "contactPhone": "555-0192",
      "contactEmail": "jane@campus.edu"
    }
    ```
  - `files`: (Optional) Up to 3 multipart files.
- **Response Data**: Full [TicketResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/ticket/dto/TicketResponseDto.java#13-40).

### 3.2 Get Ticket by ID
- **Method**: `GET`
- **Path**: `/api/v1/tickets/{uuid}`
- **Headers**: `Authorization: Bearer <your_jwt_token>`
- **Response Data**: Full [TicketResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/ticket/dto/TicketResponseDto.java#13-40) including SLA times, attachments, and user details.

### 3.3 List/Filter Tickets
- **Method**: `GET`
- **Path**: `/api/v1/tickets`
- **Headers**: `Authorization: Bearer <your_jwt_token>`
- **Query Parameters**: (All optional)
  - `status`: OPEN, IN_PROGRESS, RESOLVED, CLOSED, REJECTED
  - `priority`: LOW, MEDIUM, HIGH, CRITICAL
  - `category`: TicketCategory enum value
  - `reporterId`: UUID
  - `assigneeId`: UUID
  - `page`: default 0
  - `size`: default 10
- **Response Data**: [PagedResponse](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/common/dto/PagedResponse.java#10-23) wrapping an array of [TicketSummaryResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/ticket/dto/TicketSummaryResponseDto.java#11-28).

### 3.4 Update Ticket (Partial)
- **Method**: `PATCH`
- **Path**: `/api/v1/tickets/{uuid}`
- **Headers**: `Authorization: Bearer <your_jwt_token>`, `Content-Type: application/json`
- **Body**:
  ```json
  {
    "title": "Projector completely dead",
    "description": "It stopped turning on altogether."
  }
  ```
- **Response Data**: Updated [TicketResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/ticket/dto/TicketResponseDto.java#13-40).

### 3.5 Update Ticket Status (Workflow)
- **Method**: `PATCH`
- **Path**: `/api/v1/tickets/{uuid}/status`
- **Headers**: `Authorization: Bearer <your_jwt_token>`, `Content-Type: application/json`
- **Body**:
  ```json
  {
    "status": "REJECTED", // OPEN, IN_PROGRESS, RESOLVED, CLOSED, REJECTED
    "reason": "Duplicate ticket", // Required if REJECTED
    "resolutionNotes": "Replaced bulb." // Optional/used if RESOLVED
  }
  ```
- **Response Data**: Updated [TicketResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/ticket/dto/TicketResponseDto.java#13-40).

### 3.6 Assign Ticket
*Note: Requires `ADMIN` role.*
- **Method**: `PATCH`
- **Path**: `/api/v1/tickets/{uuid}/assign`
- **Headers**: `Authorization: Bearer <your_jwt_token>`, `Content-Type: application/json`
- **Body**:
  ```json
  {
    "assigneeId": "user-uuid-here"
  }
  ```
- **Response Data**: Updated [TicketResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/ticket/dto/TicketResponseDto.java#13-40).

### 3.7 Upload Attachment
- **Method**: `POST`
- **Path**: `/api/v1/tickets/{uuid}/attachments`
- **Headers**: `Authorization: Bearer <your_jwt_token>`, `Content-Type: multipart/form-data`
- **Form Data Parameters**:
  - `file`: (Required) File to upload.
- **Response Data**: [TicketAttachmentResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/ticket/dto/TicketAttachmentResponseDto.java#11-24).

### 3.8 Download Attachment
- **Method**: `GET`
- **Path**: `/api/v1/tickets/{uuid}/attachments/{attachmentId}`
- **Headers**: `Authorization: Bearer <your_jwt_token>`
- **Response**: Missing [ApiResponse](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/common/dto/ApiResponse.java#12-60) wrapper; returns raw binary file stream (`application/octet-stream`).

---

## 4. Ticket Comments (`/api/v1/tickets/{ticketId}/comments`)

### 4.1 Add Comment
- **Method**: `POST`
- **Path**: `/api/v1/tickets/{ticketId}/comments`
- **Headers**: `Authorization: Bearer <your_jwt_token>`, `Content-Type: application/json`
- **Body**:
  ```json
  {
    "content": "I will go check on this projector shortly."
  }
  ```
- **Response Data**: [CommentResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/ticket/dto/CommentResponseDto.java#11-25).

### 4.2 List Comments
- **Method**: `GET`
- **Path**: `/api/v1/tickets/{ticketId}/comments`
- **Headers**: `Authorization: Bearer <your_jwt_token>`
- **Query Parameters**:
  - `page`: default 0
  - `size`: default 20
- **Response Data**: [PagedResponse](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/common/dto/PagedResponse.java#10-23) wrapping an array of [CommentResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/ticket/dto/CommentResponseDto.java#11-25) (ordered oldest to newest).

### 4.3 Update Comment
*Note: Only the author can update their comment.*
- **Method**: `PATCH`
- **Path**: `/api/v1/tickets/{ticketId}/comments/{commentId}`
- **Headers**: `Authorization: Bearer <your_jwt_token>`, `Content-Type: application/json`
- **Body**:
  ```json
  {
    "content": "I checked it, parts ordered."
  }
  ```
- **Response Data**: [CommentResponseDto](file:///Users/afaafhariri/Developer/Projects/Personal/smart-campus-ops-hub/server/src/main/java/com/smartcampusopshub/server/ticket/dto/CommentResponseDto.java#11-25).

### 4.4 Delete Comment
*Note: Only the author or an `ADMIN` can delete a comment.*
- **Method**: `DELETE`
- **Path**: `/api/v1/tickets/{ticketId}/comments/{commentId}`
- **Headers**: `Authorization: Bearer <your_jwt_token>`
- **Response Data**: Null data/Empty Success format.
