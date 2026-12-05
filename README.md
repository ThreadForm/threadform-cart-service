# Cart service

Shopping-cart API for the Thread & Form guest checkout flow.

## Current scope

Guest carts are keyed by a namespaced browser-generated UUID. Account carts use
a separate account namespace and require the authenticated account route. The service reads
product details from Catalog when adding an item, so the browser cannot set the
saved product name or price. It validates the requested size and limits each
cart line to 20 items.

| Method | Route | Purpose |
| --- | --- | --- |
| `GET` | `/api/cart/{guestId}` | Read a guest cart |
| `POST` | `/api/cart/{guestId}/items` | Add `{ "productId": "...", "size": "M" }` |
| `PATCH` | `/api/cart/{guestId}/items/{itemId}` | Set quantity with `{ "quantity": 2 }` |
| `DELETE` | `/api/cart/{guestId}/items/{itemId}` | Remove a cart line |
| `DELETE` | `/api/cart/{guestId}` | Clear a guest cart |
| `GET` | `/api/account/cart/{accountId}` | Read an account cart |
| `POST` | `/api/account/cart/{accountId}/items` | Add an item to an account cart |
| `POST` | `/api/account/cart/{accountId}/merge` | Merge `{ "guestId": "..." }` into an account cart |
| `PATCH` / `DELETE` | `/api/account/cart/{accountId}/items/{itemId}` | Update or remove an account cart line |
| `DELETE` | `/api/account/cart/{accountId}` | Clear an account cart |

Guest and account identifiers are stored with distinct prefixes. The Gateway
requires an account JWT whose subject matches `{accountId}` for all account
routes; the guest merge endpoint is not available under `/api/cart`.

## Local development

Prerequisites: Java 21, MongoDB, and a running Catalog API. The default
database is `threadform_cart`; set `MONGODB_URI` to override the connection
string and `CATALOG_SERVICE_URL` to change the Catalog URL.

```powershell
.\mvnw.cmd spring-boot:run
```

The service listens on port `8083`; health is available at
`http://localhost:8083/actuator/health`.

## Checks

```powershell
.\mvnw.cmd test
```
