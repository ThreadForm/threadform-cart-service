# Cart service

Shopping-cart API for the Thread & Form guest checkout flow.

## Current scope

Cart documents are keyed by a browser-generated guest UUID. The service reads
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
