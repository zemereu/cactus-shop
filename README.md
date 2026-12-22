# Cactus Shop

Online store for cacti, succulents and seeds. The interface is in Romanian, prices are in RON, and orders are paid by bank transfer.

It is a single Spring Boot application: it exposes the REST API and also serves the frontend (HTML, CSS and compiled TypeScript).

## Contents

- [Features](#features)
- [Tech stack](#tech-stack)
- [Project structure](#project-structure)
- [Running locally](#running-locally)
- [Environment variables](#environment-variables)
- [Working on the frontend](#working-on-the-frontend)
- [How orders work](#how-orders-work)
- [API](#api)
- [Security](#security)
- [Database](#database)
- [Deploying to Railway](#deploying-to-railway)
- [Before going live](#before-going-live)

## Features

**Customers**

- Catalogue with search, category and price filters, sorting, pagination and three view modes
- Product page with image zoom, reviews and similar products
- Cart, wishlist and recently viewed products, stored in the browser
- Checkout with or without an account
- Order history for accounts, and order lookup by code and email for guests
- Accounts with email verification, password reset and editable delivery details
- Reviews for the shop and for purchased products
- Online withdrawal from the contract (`/withdrawal.html`), with an email receipt

**Admin** (`/admin.html`)

- Add, edit, deactivate, reactivate and permanently delete products
- Image upload: photos are resized in the browser, then stored as JPEG, 800×800 px at most
- Subcategory management
- Orders with search, filters, status changes and withdrawal requests
- Review moderation
- Quick stats: active products, orders, out-of-stock products, pending reviews

**Emails** (through Brevo)

- Account verification and password reset
- Order confirmation with payment details
- Order status changes
- Withdrawal receipt for the customer
- New order and withdrawal notifications for the shop owner

## Tech stack

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1 (Web MVC, Data JPA, Security, Validation, Cache) |
| Database | PostgreSQL |
| Authentication | JWT in an HttpOnly cookie, BCrypt password hashes |
| Images | Thumbnailator |
| Email | Brevo HTTP API |
| Frontend | TypeScript without a framework, plain HTML and CSS |
| Hosting | Railway |

## Project structure

```text
.
├── src/                          TypeScript source
│   ├── shared.ts                 Code used by every page (API calls, cart, account menu)
│   ├── index.ts                  Shop page (shop.html)
│   ├── landing.ts                Home page (index.html)
│   ├── product.ts, checkout.ts, orders.ts, account.ts, reviews.ts
│   ├── withdrawal.ts             Online withdrawal form
│   ├── footer.ts                 Contact details in the footer, loaded on every public page
│   └── admin.ts                  Admin panel
├── backend/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/cactusshop/backend/
│       │   ├── controller/       REST endpoints and sitemap.xml
│       │   ├── service/          Business logic, emails, scheduled job
│       │   ├── repository/       Database queries
│       │   ├── model/            JPA entities
│       │   ├── dto/              Request and response objects, with validation
│       │   ├── security/         JWT, access rules, rate limiting
│       │   └── exception/        Error responses
│       └── resources/
│           ├── application.properties
│           └── static/           HTML pages, images and dist/ (compiled JS and styles.css)
├── package.json
└── tsconfig.json
```

`src/index.ts` belongs to `shop.html`, not to `index.html`. The home page uses `src/landing.ts`.

## Running locally

### Requirements

- JDK 21
- PostgreSQL
- Node.js, only if you change the TypeScript code

Maven does not need to be installed, because the project includes the Maven Wrapper.

### 1. Create the database

```sql
CREATE DATABASE cactus_shop;
```

The tables are created when the application starts.

### 2. Create the `.env` file

Put it in the folder the application starts from: `backend/` if you use the commands below, or usually the project root if you start it from IntelliJ. The file is ignored by git.

```properties
SPRING_DATASOURCE_PASSWORD=your_postgres_password
JWT_SECRET=a_random_string_of_at_least_32_characters
ADMIN_USERNAME=admin
ADMIN_PASSWORD_HASH=the_bcrypt_hash_of_your_password
APP_PUBLIC_URL=http://localhost:8080
```

Generate a value for `JWT_SECRET`:

```bash
node -e "console.log(require('crypto').randomBytes(48).toString('base64'))"
```

Generate the BCrypt hash for the admin password:

```bash
npx bcryptjs "your-password"
```

### 3. Start the application

Windows:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

macOS or Linux:

```bash
cd backend
sh mvnw spring-boot:run
```

- Shop: <http://localhost:8080>
- Admin: <http://localhost:8080/admin.html>

A new database has no products or categories. Add a subcategory in the admin panel first, then a product.

Use Chrome or Firefox locally. The login cookie is marked `Secure`, and Safari does not accept it over plain `http://localhost`.

### Building the jar

```powershell
cd backend
.\mvnw.cmd -DskipTests package
```

The result is in `backend/target/`. The only test starts the whole application, so without `-DskipTests` the build needs a database and the required variables.

## Environment variables

**Required.** The application does not start without them.

| Variable | Description |
|---|---|
| `SPRING_DATASOURCE_PASSWORD` | Database password |
| `JWT_SECRET` | Key that signs login tokens, at least 32 characters. Changing it logs everyone out |
| `ADMIN_USERNAME` | Admin username |
| `ADMIN_PASSWORD_HASH` | BCrypt hash of the admin password, not the password itself |

**Database and hosting**

| Variable | Default | Description |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/cactus_shop` | JDBC address, starting with `jdbc:postgresql://` |
| `SPRING_DATASOURCE_USERNAME` | `postgres` | Database user |
| `PORT` | `8080` | HTTP port |
| `APP_PUBLIC_URL` | `https://` + `RAILWAY_PUBLIC_DOMAIN` | Public address, used in email links and the sitemap |
| `UPLOAD_DIR` | `/tmp/uploads` | Folder for uploaded images. Must be persistent in production |
| `TRUST_RAILWAY_PROXY` | `false` | Set to `true` on Railway, so rate limits use the visitor's real IP |
| `ADMIN_TOKEN_VERSION` | `0` | Change the value to end all admin sessions |

**Shop**

| Variable | Default | Description |
|---|---|---|
| `SHIPPING_COST` | `0` | Delivery cost in RON, with a dot for decimals (`19.99`). `0` is shown as free delivery |
| `BANK_IBAN` | empty | Account for bank transfers. If empty, customers are asked to contact the shop |
| `BANK_NAME` | empty | Bank name |
| `BANK_HOLDER` | empty | Account holder |
| `UNPAID_ORDER_DAYS` | `5` | Days until an unpaid order is cancelled. `0` disables this |

**Email**

| Variable | Default | Description |
|---|---|---|
| `BREVO_API_KEY` | empty | Brevo API key. Without it, no email is sent |
| `MAIL_FROM` | empty | Sender address, verified in Brevo. Without it, no email is sent |
| `ORDER_NOTIFY_EMAIL` | empty | Address that receives a message for each new order and withdrawal |

**Contact**

| Variable | Default | Description |
|---|---|---|
| `CONTACT_EMAIL` | empty | Public email, shown in the footer and in order emails |
| `CONTACT_PHONE` | empty | Public phone number, shown in the same places |

## Working on the frontend

The files in `src/` are compiled into `backend/src/main/resources/static/dist/`:

```bash
npm install
npx tsc
```

**Commit the compiled files too.** Railway does not run the TypeScript compiler, so a change that exists only in `src/` never reaches the live site.

Things to know:

- `styles.css` is in `dist/`, but it is written by hand. Edit it there.
- Pages use plain `<script>` tags, not modules. `shared.js` loads first, and its functions are available globally.
- Text that comes from the database or from users must go through `escapeHtml()` before it is put in `innerHTML`.

## How orders work

### Statuses

```mermaid
stateDiagram-v2
    state "Neplătită" as unpaid
    state "Plătită - în pregătire" as paid
    state "Expediată" as shipped
    state "Livrată" as delivered
    state "Anulată" as cancelled
    state "Returnată" as returned
    [*] --> unpaid
    unpaid --> paid
    unpaid --> cancelled
    paid --> shipped
    paid --> cancelled
    shipped --> delivered
    shipped --> returned
    delivered --> returned
```

No other transitions are allowed. The rules are in `OrderService.STATUS_TRANSITIONS` and are repeated in `src/shared.ts` for the admin panel, so change both.

### Stock

- Stock goes down when the order is placed, not when it is paid.
- Cancelling an order puts the stock back. For a returned order, the admin chooses whether it goes back.
- A job runs every 15 minutes and cancels unpaid orders that are past their deadline.
- A product that appears in an order not yet shipped cannot be permanently deleted.

### Payment

The customer sees the bank details after checkout, in the confirmation email and on the orders page while the order is unpaid. The payment reference is `Comanda <number>`, the same number shown in the admin panel. Payments are confirmed by hand, by changing the order status.

### Duplicate protection

Each checkout sends a unique `Idempotency-Key`. If the connection drops and the customer tries again, the server returns the existing order instead of creating another one. The server also recalculates the total and rejects the order if a price or the delivery cost has changed.

### Withdrawal

Customers can withdraw from the contract on `/withdrawal.html`, which is linked in every footer, on the orders page and in the confirmation email. They fill in the order number and email, then confirm in a second step.

The request is saved on the order and shown in the admin panel. It does not cancel the order, restore stock or refund anything: the shop owner decides and does that by hand. Each order can have one request.

The labels "Retrageți-vă din contract aici" and "Confirmați retragerea" come from the law (OUG 34/2014, changed by OUG 18/2026), so do not reword them.

### Limits

At most 10 order attempts in 15 minutes per IP address and per email, and at most 100 items per order.

## API

All endpoints start with `/api`. Request and response bodies are JSON, except for image upload.

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/config` | Public | Delivery cost, bank details and contact |
| GET | `/cacti` | Public | Active products, filtered and paginated |
| GET | `/cacti/{id}` | Public | One active product |
| GET | `/cacti/all` | Admin | All products, including inactive ones |
| POST | `/cacti` | Admin | Add a product |
| PUT | `/cacti/{id}` | Admin | Update a product. Needs the current `version` |
| DELETE | `/cacti/{id}` | Admin | Deactivate a product |
| PUT | `/cacti/{id}/reactivate` | Admin | Reactivate a product |
| DELETE | `/cacti/{id}/permanent` | Admin | Permanently delete an inactive product |
| GET | `/categories` | Public | Subcategories, optionally by `mainCategory` |
| POST | `/categories` | Admin | Add a subcategory |
| DELETE | `/categories/{id}` | Admin | Delete an unused subcategory |
| POST | `/orders` | Public | Place an order. Needs an `Idempotency-Key` header (UUID) |
| GET | `/orders/lookup` | Public | Find an order by `orderToken` and `email` |
| GET | `/orders/attempt/{key}` | Public | Check whether a checkout attempt created an order |
| POST | `/orders/withdrawal` | Public | Send a withdrawal request for an order |
| GET | `/orders/my` | Customer | Orders of the logged-in customer |
| GET | `/orders` | Admin | All orders, newest first |
| PUT | `/orders/{id}/status` | Admin | Change the order status |
| GET | `/reviews/general` | Public | Approved reviews of the shop |
| GET | `/reviews/product/{id}` | Public | Approved reviews of a product |
| POST | `/reviews` | Customer | Submit a review. Needs a verified email |
| GET | `/reviews/pending` | Admin | Reviews waiting for approval |
| PUT | `/reviews/{id}/approve` | Admin | Approve a review |
| DELETE | `/reviews/{id}` | Admin | Delete a review |
| GET | `/images/{fileName}` | Public | An uploaded image |
| POST | `/images/upload` | Admin | Upload an image (multipart, field `file`, up to 5 MB) |
| POST | `/customers/register` | Public | Create an account |
| POST | `/customers/login` | Public | Log in |
| POST | `/customers/logout` | Public | Log out |
| GET | `/customers/verify` | Public | Confirm the email address with a `token` |
| POST | `/customers/resend-verification` | Customer | Send the verification email again |
| POST | `/customers/forgot-password` | Public | Request a password reset link |
| POST | `/customers/reset-password` | Public | Set a new password |
| GET | `/customers/me` | Customer | Account details |
| PUT | `/customers/me` | Customer | Update account details |
| POST | `/auth/login` | Public | Admin login |
| POST | `/auth/logout` | Public | Admin logout |
| GET | `/auth/me` | Admin | Check the admin session |

Query parameters for `GET /cacti`:

| Parameter | Values |
|---|---|
| `productType` | `Plante`, `Semințe` |
| `mainCategory` | `Cactuși`, `Suculente` |
| `category` | Subcategory name |
| `search` | Part of the product name |
| `priceMin`, `priceMax` | Price range in RON |
| `ids` | Product ids separated by commas |
| `sort` | `name-asc` (default), `name-desc`, `price-asc`, `price-desc`, `stock-desc` |
| `page`, `size` | Page number from 0, and page size (default 12, at most 50) |

The application also generates `/sitemap.xml`.

## Security

- Login tokens are kept in an HttpOnly, Secure, SameSite=Lax cookie, so page scripts cannot read them.
- Customer sessions last 7 days and admin sessions last 1 hour. Resetting a password ends all sessions of that account.
- Login, registration, password reset and orders are rate limited. The counters are kept in memory, so they reset on restart and are not shared between several instances.
- Product reviews need a verified email and a paid order that contains the product.
- Customer and admin logins share the same cookie, so logging in as one logs out the other in that browser.

## Database

Tables and columns are created and updated by Hibernate (`spring.jpa.hibernate.ddl-auto=update`). It adds new columns, but it does not remove or rename old ones. There are no versioned migrations yet.

The checkout uses PostgreSQL advisory locks, so the application does not work fully on another database.

## Deploying to Railway

1. Create a project with a PostgreSQL database and a service connected to this repository. The Maven project is in `backend/`.
2. Add a volume to the service and set `UPLOAD_DIR` to a folder on it, for example `/data/uploads`. Without a volume, uploaded images are lost on every deploy.
3. Set the [environment variables](#environment-variables): the required ones, the database, `TRUST_RAILWAY_PROXY=true`, the shop settings and the email settings.
4. Set `APP_PUBLIC_URL` if you use your own domain.

Railway deploys from `main`, so every push goes live. Before pushing:

- run `npx tsc` if you changed anything in `src/`, and commit `dist/`
- check that the backend builds
- start the application and place a test order

## Before going live

- [ ] Fill in the `[DE COMPLETAT]` sections in `terms.html`
- [ ] Add the official ANPC SAL pictogram (250×50 px) to the home page, linked to <https://reclamatiisal.anpc.ro>
- [ ] Add a privacy policy
- [ ] Set the real delivery cost, bank details and contact details
- [ ] Replace the stock photos on the home page
- [ ] Set up database backups
