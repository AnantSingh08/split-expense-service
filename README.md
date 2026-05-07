# SplitEZ Expense Server

Kotlin **Ktor** backend for **shared group expenses**, **per-user balances**, **group settlement suggestions**, and **personal (non-group) expenses**. Data lives in **PostgreSQL** (via **Exposed**). A separate **user service** resolves emails to user IDs for groups and authentication.

---

## What this service does

| Area | Responsibility |
|------|----------------|
| **Groups** | Create groups, list groups for the signed-in user, invite members by email (user service lookup). |
| **Group expenses** | **EQUAL** split among **`participants`** (payer **may** be included); **`paidByEmail`** is who paid. |
| **Balances** | Global balance view for the current user across all their expenses; **group-scoped** pairwise “who owes whom” inside one group. |
| **Settlement** | Minimal transfer list to settle a group’s net positions (greedy algorithm on signed nets). |
| **Personal expenses** | CRUD for private expenses not tied to a group. |

Business rules follow `skills_ktor.md` in the repo (splits, payer vs participants, etc.).

---

## Tech stack

- **Kotlin**, JVM **21**
- **Ktor** 3.x (Netty), **kotlinx.serialization** (JSON), **CORS**, **StatusPages**
- **PostgreSQL** + **Exposed** (tables created/updated on startup with `createMissingTablesAndColumns`)
- **Gradle** (Kotlin DSL)

**Package:** `com.splitEz`  
**Entry:** `application.yaml` → `com.splitEz.ApplicationKt.module`  
**Gradle `run`** sets JVM property **`com.devAnant.projectDir`** so `.env` is found next to `build.gradle.kts` (see `DatabaseConfig`).

---

## Architecture (strict layering)

```
routes/     → HTTP only (receive JSON, call services, respond status + body)
service/    → Business logic, orchestration
repository/ → DB access (Exposed transactions)
models/     → Domain + API DTOs
auth/       → AuthProvider (email header → user id via user service)
integration/→ Outbound HTTP (user lookup client)
plugins/    → Serialization, DB, CORS, StatusPages, Http
db/         → Schema, config, transactions
```

---

## Configuration

### Database

When **`database.enabled: true`** in `application.yaml` (default), the app connects to Postgres.

**JDBC URL** (first non-blank wins):

1. `DATABASE_JDBC_URL`, `DATABASE_URL`, or `NEON_DATABASE_URL` (OS env)
2. JVM `-Ddatabase.jdbc.url=...`
3. `.env` (same keys)
4. `local.properties` → `database.jdbc.url`

Neon-style `postgresql://...` is accepted; the app normalizes to JDBC. Use **`sslmode=require`** (not `req`).

Optional: `DATABASE_DRIVER` (default `org.postgresql.Driver`).

### User service (required for DB mode)

Group creation and **every authenticated request** resolve **`X-User-Email`** → user id via:

`GET {USER_SERVICE_BASE_URL}/users/email/{email}`

- **200** + JSON `{ "userId": "..." }` or `{ "id": "..." }` → user exists  
- **404** → treated as “no user” where applicable (e.g. invited group member)

Set **`USER_SERVICE_BASE_URL`** in `.env` or env (e.g. `http://127.0.0.1:8081`). Optional HOCON: `userService.baseUrl`.

### `database.enabled: false`

Only **`GET /`** is registered; no DB, no auth-backed APIs.

---

## Authentication (all protected APIs)

There is **no** `X-User-Id` header. The client sends:

| Header | Required | Purpose |
|--------|----------|---------|
| **`X-User-Email`** | Yes | Identity; server resolves **user id** via user service. |
| **`X-Request-Id`** | No | Correlation id; echoed to user-service calls when present. |

Implementation: **`AuthProvider`** → today **`EmailHeaderAuthProvider`** (short-lived in-memory cache for email→userId, striped lock, optional eviction). Designed to be replaced later with **JWT / Firebase** without rewriting routes.

**Typical failure mapping** (via `StatusPages`):

- Missing/invalid email, bad JSON → **400** `ApiError { "message": "..." }`
- Not a group member where required → **403** (`NotGroupMemberException`)
- User service down / bad response → **502** + `code: "USER_SERVICE_UNAVAILABLE"` when applicable
- Ledger / settlement inconsistency → **422** (`DataIntegrityException`)

**JSON errors:** `amount` fields in responses are **numbers**, not strings (`@Contextual BigDecimal`).

---

## Base URL

Default **http://localhost:8080** (see `application.yaml` → `ktor.deployment.port`).

For endpoints that return JSON, clients may send **`Accept: application/json`** (optional; server still negotiates via Content Negotiation).

---

## API — common conventions

### Headers (authenticated endpoints)

| Header | Required | Description |
|--------|----------|-------------|
| **`X-User-Email`** | **Yes** | Email of the caller; must exist in the user service. Normalized (trim, lowercase). |
| **`X-Request-Id`** | No | Correlation id for logs and forwarded to the user service when set. |
| **`Content-Type`** | **Yes** on POST/PUT with a body | Must be **`application/json`**. |

There is **no** `X-User-Id` header; the server resolves the user id from **`X-User-Email`**.

### Error response body (JSON)

Most errors return **`application/json`** with this shape:

```json
{
  "message": "Human-readable explanation",
  "code": "OPTIONAL_MACHINE_CODE"
}
```

`code` may be omitted (`null` is not serialized when using defaults). Example for user-service failures:

```json
{
  "message": "user service unavailable",
  "code": "USER_SERVICE_UNAVAILABLE"
}
```

Typical status codes: **400** (bad request, invalid JSON, validation), **403** (forbidden / not allowed for resource), **404** (not found), **422** (ledger / settlement integrity), **500** (unexpected server error), **502** (user service dependency failure).

---

## API reference (all endpoints)

---

### `GET /`

**Description:** Health check; no database or auth required.

| Item | Value |
|------|--------|
| **Auth** | None |
| **Headers** | None required |
| **Body** | None |

**Response `200`** — **`text/plain`**

```
SplitEZ expense service
```

---

### `GET /groups`

**Description:** List every group where the caller is an **ACTIVE** member. Each item includes **all** members of that group.

| Item | Value |
|------|--------|
| **Auth** | Required |

**Headers**

```http
X-User-Email: alice@example.com
Accept: application/json
```

Optional: `X-Request-Id: my-correlation-id`

**Body:** None

**Response `200`** — JSON array of **`GroupListItemResponse`**

```json
[
  {
    "id": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
    "name": "Weekend Trip",
    "members": [
      {
        "email": "alice@example.com",
        "userId": "11111111-1111-1111-1111-111111111111",
        "status": "ACTIVE"
      },
      {
        "email": "bob@example.com",
        "userId": "22222222-2222-2222-2222-222222222222",
        "status": "ACTIVE"
      },
      {
        "email": "carol@example.com",
        "userId": null,
        "status": "INVITED"
      }
    ]
  }
]
```

**Example errors**

- **400** — missing/unknown email, invalid identity (e.g. `{ "message": "no user registered for this email" }`)
- **502** — user service unavailable (`code`: `USER_SERVICE_UNAVAILABLE` when mapped)

---

### `POST /groups`

**Description:** Create a group. The authenticated user is the creator and is added as an **ACTIVE** member.

| Item | Value |
|------|--------|
| **Auth** | Required |

**Headers**

```http
X-User-Email: alice@example.com
Content-Type: application/json
Accept: application/json
```

**Body** — **`CreateGroupRequest`**

| Field | Type | Required | Notes |
|-------|------|----------|--------|
| `name` | string | Yes | Trimmed; non-blank; max 255 chars. |
| `memberEmails` | string[] | No (default `[]`) | Emails to invite/add. **Alias JSON key:** `members` (same field). Creator’s email is deduplicated server-side. |

```json
{
  "name": "Goa Trip",
  "memberEmails": ["bob@example.com", "carol@example.com"]
}
```

Equivalent using the alias:

```json
{
  "name": "Goa Trip",
  "members": ["bob@example.com"]
}
```

**Response `201`** — **`CreateGroupResponse`**

```json
{
  "id": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "name": "Goa Trip",
  "createdBy": "11111111-1111-1111-1111-111111111111",
  "members": [
    {
      "email": "alice@example.com",
      "userId": "11111111-1111-1111-1111-111111111111",
      "status": "ACTIVE"
    },
    {
      "email": "bob@example.com",
      "userId": "22222222-2222-2222-2222-222222222222",
      "status": "ACTIVE"
    },
    {
      "email": "carol@example.com",
      "userId": null,
      "status": "INVITED"
    }
  ]
}
```

Known users get **`ACTIVE`** with `userId`; unknown emails get **`INVITED`** with `userId: null`.

**Example errors**

- **400** — `{ "message": "name must not be blank" }`, invalid creator/member email format, etc.
- **502** — user service failure while resolving members

---

### `GET /groups/{groupId}/balances`

**Description:** Pairwise “who should pay whom” inside one group (derived from all expenses in that group). Caller must be an **ACTIVE** member.

| Item | Value |
|------|--------|
| **Auth** | Required |

**Headers**

```http
X-User-Email: alice@example.com
Accept: application/json
```

**Path parameters**

| Param | Format |
|-------|--------|
| `groupId` | UUID string |

**Body:** None

**Response `200`** — **`GroupBalancesResponseDto`**

```json
{
  "groupId": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "balances": [
    {
      "fromUserId": "22222222-2222-2222-2222-222222222222",
      "toUserId": "11111111-1111-1111-1111-111111111111",
      "amount": 125.5
    }
  ]
}
```

- **`amount`:** JSON number (decimal). Only **non-zero** lines are included; `balances` may be `[]` if nothing is owed.
- **`fromUserId` → `toUserId`:** `from` pays `to` this `amount`.

**Example errors**

- **400** — invalid `groupId` UUID: `{ "message": "invalid groupId" }`; or e.g. `{ "message": "group does not exist" }`
- **403** — caller not an active member: `{ "message": "not a member of this group" }`
- **422** — inconsistent ledger (splits vs expense totals)

---

### `POST /expenses`

**Description:** Create a group expense. **`paidByEmail`** is who paid (resolved to `paidBy`). **`participants`** lists everyone who shares the cost **equally** — the payer **may** be included (e.g. 3-way: Bob, Carol, Dave with Bob as `paidByEmail`). The submitter must be on the group. **`EQUAL`**: HALF_UP share, remainder on the last listed participant.

| Item | Value |
|------|--------|
| **Auth** | Required |

**Headers**

```http
X-User-Email: alice@example.com
Content-Type: application/json
Accept: application/json
```

**Body** — **`CreateExpenseRequest`**

| Field | Type | Required | Notes |
|-------|------|----------|--------|
| `groupId` | string | Yes | Must be a valid UUID string. |
| `paidByEmail` | string | Yes | Email of the member who paid; must be on the group and resolve in the user service. |
| `amount` | number | Yes | JSON number; must be **> 0**. Serialized as a number, not a string. |
| `participants` | string[] | Yes | Non-empty, unique emails for everyone splitting equally (**may** include **`paidByEmail`**). Each must resolve and appear on a **group membership row** (**ACTIVE** or **INVITED**). |
| `splitType` | string | Yes | Only **`EQUAL`** accepted (case-insensitive, e.g. `equal`). |

```json
{
  "groupId": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "paidByEmail": "bob@example.com",
  "amount": 1000,
  "participants": ["bob@example.com", "carol@example.com", "dave@example.com"],
  "splitType": "EQUAL"
}
```

3-way equal split: Bob paid; Bob, Carol, and Dave each get a split row (~333.33 / 333.33 / 333.34).

**Response `201`** — **`CreateExpenseResponse`**

```json
{
  "expenseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
  "groupId": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "paidBy": "22222222-2222-2222-2222-222222222222",
  "amount": 1000,
  "splits": [
    { "userId": "22222222-2222-2222-2222-222222222222", "amount": 333.33 },
    { "userId": "33333333-3333-3333-3333-333333333333", "amount": 333.33 },
    { "userId": "44444444-4444-4444-4444-444444444444", "amount": 333.34 }
  ]
}
```

You can also omit the payer from `participants` (only others owe), e.g. `["carol@example.com","dave@example.com"]` → two split rows of 500 each.

**Balances / “still owed 166.67” (troubleshooting)**  
`GET /balances` is **ledger-correct**: for each expense, your share is your split row; you owe the **payer** that amount when you did not pay. If **xyz previously owed you 500** and xyz then **pays 1000** for dinner split **three ways** because the client sent **`participants` including xyz** (you + abc + xyz), each split is **1000 ÷ 3 ≈ 333.33**. You only “return” **333.33** of the old 500 debt via that expense, leaving **≈166.67** unsettled with xyz — **not** a balance bug. For “xyz covered me and abc only” with **no share for xyz**, send **two** participants (you + abc) only — **do not** include `paidByEmail` in `participants`. The server logs a **WARN** when `paidByEmail` is present in `participants` to help spot this client mistake.

**Example errors**

- **400** — invalid `groupId`, unknown **`paidByEmail`**, payer not on group, unknown participant email, etc.: `{ "message": "..." }`
- **403** — caller’s email is not on the group (cannot create expense on this group): `{ "message": "not a member of this group" }`
- **422** — ledger integrity (e.g. split sum mismatch), duplicate split constraint
- **500** — unexpected failure (message may be generic)
- **502** — user lookup / user service failure (`code`: `USER_SERVICE_UNAVAILABLE` when applicable)

---

### `GET /balances`

**Description:** Net balance between the authenticated user and every **other** user across **all** groups (any expense where the user is payer or appears on a split).

| Item | Value |
|------|--------|
| **Auth** | Required |

**Headers**

```http
X-User-Email: alice@example.com
Accept: application/json
```

**Body:** None

**Response `200`** — **`BalancesResponseDto`**

```json
{
  "userId": "11111111-1111-1111-1111-111111111111",
  "balances": [
    {
      "otherUserId": "22222222-2222-2222-2222-222222222222",
      "amount": 45.25
    },
    {
      "otherUserId": "33333333-3333-3333-3333-333333333333",
      "amount": -12
    }
  ]
}
```

**Semantics:** **positive** `amount` ⇒ **`otherUserId` owes** the viewer; **negative** ⇒ the **viewer owes** `otherUserId`. Zero lines are omitted.

**Example errors**

- **400** / **502** — same auth/user-service patterns as other authenticated `GET`s
- **422** — ledger inconsistency detected while computing

---

### `POST /settle/smart`

**Description:** Suggested minimal transfers to settle everyone’s net position in a group. Requester must be an **ACTIVE** member (same rule as `GET /groups/{groupId}/balances`).

| Item | Value |
|------|--------|
| **Auth** | Required |

**Headers**

```http
X-User-Email: alice@example.com
Content-Type: application/json
Accept: application/json
```

**Body** — **`SmartSettleRequest`**

| Field | Type | Required |
|-------|------|----------|
| `groupId` | string | Yes — UUID string |

```json
{
  "groupId": "f47ac10b-58cc-4372-a567-0e02b2c3d479"
}
```

**Response `200`** — **`SmartSettleResponseDto`**

```json
{
  "groupId": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "settlements": [
    {
      "fromUserId": "22222222-2222-2222-2222-222222222222",
      "toUserId": "11111111-1111-1111-1111-111111111111",
      "amount": 75.25
    }
  ]
}
```

Meaning: **`fromUserId` pays `toUserId`** the **`amount`**. List may be empty when nets are already zero.

**Example errors**

- **400** — invalid `groupId`, group missing, etc.
- **403** — caller is not an **ACTIVE** member of the group
- **422** — settlement / net imbalance (credits ≠ debits or greedy settlement integrity)

---

### `POST /personal-expenses`

**Description:** Create a **personal** (non-group) expense owned by the authenticated user.

| Item | Value |
|------|--------|
| **Auth** | Required |

**Headers**

```http
X-User-Email: alice@example.com
Content-Type: application/json
Accept: application/json
```

**Body** — **`CreatePersonalExpenseRequest`**

| Field | Type | Required | Notes |
|-------|------|----------|--------|
| `amount` | string | Yes | Parsed as decimal (e.g. `"99.50"`). Must be **> 0**. |
| `note` | string \| null | No | Stored trimmed (max length enforced server-side). |
| `date` | string | Yes | ISO **date**: `yyyy-MM-dd`. |

```json
{
  "amount": "99.50",
  "note": "Coffee",
  "date": "2026-04-27"
}
```

**Response `201`** — **`PersonalExpenseResponseDto`** (`amount` is a **JSON number** in the response)

```json
{
  "id": "6ba7b810-9dad-11d1-80b4-00c04fd430c8",
  "userId": "11111111-1111-1111-1111-111111111111",
  "amount": 99.5,
  "note": "Coffee",
  "date": "2026-04-27"
}
```

**Example errors**

- **400** — `{ "message": "invalid amount" }`, `{ "message": "invalid date (use ISO-8601 yyyy-MM-dd)" }`, validation failures from service
- **500** — unexpected error during create

---

### `GET /personal-expenses`

**Description:** List all personal expenses for the authenticated user.

| Item | Value |
|------|--------|
| **Auth** | Required |

**Headers**

```http
X-User-Email: alice@example.com
Accept: application/json
```

**Body:** None

**Response `200`** — **`PersonalExpenseListResponseDto`**

```json
{
  "expenses": [
    {
      "id": "6ba7b810-9dad-11d1-80b4-00c04fd430c8",
      "userId": "11111111-1111-1111-1111-111111111111",
      "amount": 99.5,
      "note": "Coffee",
      "date": "2026-04-27"
    },
    {
      "id": "7c9e6679-7425-40de-944b-e07fc1f90ae7",
      "userId": "11111111-1111-1111-1111-111111111111",
      "amount": 42,
      "note": "",
      "date": "2026-04-20"
    }
  ]
}
```

---

### `PUT /personal-expenses/expense/{id}`

**Description:** Update one personal expense; only the **owner** may update.

| Item | Value |
|------|--------|
| **Auth** | Required |

**Headers**

```http
X-User-Email: alice@example.com
Content-Type: application/json
Accept: application/json
```

**Path parameters**

| Param | Format |
|-------|--------|
| `id` | UUID of the personal expense |

**Body** — **`UpdatePersonalExpenseRequest`** (same fields as create)

| Field | Type | Required |
|-------|------|----------|
| `amount` | string | Yes |
| `note` | string \| null | No |
| `date` | string | Yes — `yyyy-MM-dd` |

```json
{
  "amount": "105.00",
  "note": "Coffee + pastry",
  "date": "2026-04-27"
}
```

**Response `200`** — **`PersonalExpenseResponseDto`**

```json
{
  "id": "6ba7b810-9dad-11d1-80b4-00c04fd430c8",
  "userId": "11111111-1111-1111-1111-111111111111",
  "amount": 105,
  "note": "Coffee + pastry",
  "date": "2026-04-27"
}
```

**Example errors**

- **400** — invalid amount/date
- **404** — `{ "message": "personal expense not found" }` (wrong id or not owned by caller)

---

### `DELETE /personal-expenses/expense/{id}`

**Description:** Delete one personal expense; only the **owner** may delete.

| Item | Value |
|------|--------|
| **Auth** | Required |

**Headers**

```http
X-User-Email: alice@example.com
```

**Path parameters**

| Param | Format |
|-------|--------|
| `id` | UUID |

**Body:** None

**Response `204`** — **No body** (No Content)

**Example errors**

- **400** — invalid expense id UUID
- **404** — `{ "message": "personal expense not found" }`

---

## Example: curl (all flows)

```bash
export EMAIL='alice@example.com'
export BASE='http://localhost:8080'
export REQ_ID="$(uuidgen 2>/dev/null || echo manual-req-id)"

# Health (no auth)
curl -sS "$BASE/"

# List groups
curl -sS "$BASE/groups" \
  -H "X-User-Email: $EMAIL" \
  -H "X-Request-Id: $REQ_ID" \
  -H "Accept: application/json"

# Create group
curl -sS -X POST "$BASE/groups" \
  -H "X-User-Email: $EMAIL" \
  -H "Content-Type: application/json" \
  -d '{"name":"Trip","memberEmails":["bob@example.com"]}'

GROUP_ID='f47ac10b-58cc-4372-a567-0e02b2c3d479'

# Group balances
curl -sS "$BASE/groups/$GROUP_ID/balances" \
  -H "X-User-Email: $EMAIL" \
  -H "Accept: application/json"

# Create group expense (paidByEmail = who paid; X-User-Email = who submits)
curl -sS -X POST "$BASE/expenses" \
  -H "X-User-Email: $EMAIL" \
  -H "Content-Type: application/json" \
  -d "{\"groupId\":\"$GROUP_ID\",\"paidByEmail\":\"bob@example.com\",\"amount\":1000,\"participants\":[\"bob@example.com\",\"carol@example.com\",\"dave@example.com\"],\"splitType\":\"EQUAL\"}"

# My global balances
curl -sS "$BASE/balances" \
  -H "X-User-Email: $EMAIL" \
  -H "Accept: application/json"

# Smart settle for group
curl -sS -X POST "$BASE/settle/smart" \
  -H "X-User-Email: $EMAIL" \
  -H "Content-Type: application/json" \
  -d "{\"groupId\":\"$GROUP_ID\"}"

# Personal expense CRUD
curl -sS -X POST "$BASE/personal-expenses" \
  -H "X-User-Email: $EMAIL" \
  -H "Content-Type: application/json" \
  -d '{"amount":"25.00","note":"Lunch","date":"2026-04-27"}'

PE_ID='6ba7b810-9dad-11d1-80b4-00c04fd430c8'

curl -sS "$BASE/personal-expenses" \
  -H "X-User-Email: $EMAIL" \
  -H "Accept: application/json"

curl -sS -X PUT "$BASE/personal-expenses/expense/$PE_ID" \
  -H "X-User-Email: $EMAIL" \
  -H "Content-Type: application/json" \
  -d '{"amount":"30.00","note":"Lunch tip","date":"2026-04-27"}'

curl -sS -o /dev/null -w "%{http_code}\n" -X DELETE "$BASE/personal-expenses/expense/$PE_ID" \
  -H "X-User-Email: $EMAIL"
```

---

## Building & running

```bash
./gradlew build          # compile + tests
./gradlew run            # start server (needs DB + user service when database.enabled is true)
```

**Dev auto-reload:** `application.yaml` enables Ktor development + watch. Run continuous compile in another terminal:

```bash
./gradlew -t compileKotlin
```

Copy **`.env.example`** → **`.env`** for local secrets (`DATABASE_JDBC_URL`, `USER_SERVICE_BASE_URL`, …). See **`local.properties.example`** for JDBC in Gradle-style properties.

---

## Tests

```bash
./gradlew test
```

`ServerTest` hits `GET /` with `database.enabled: false` in test config.

---

## Further reading

- **`skills_ktor.md`** — product rules and split semantics  
- [Ktor docs](https://ktor.io/docs/home.html)
