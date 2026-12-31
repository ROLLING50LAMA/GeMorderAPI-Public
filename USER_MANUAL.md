# GeM Order Extraction API — User Manual

Welcome to the **GeM Order Extraction API** user manual. This guide explains the project's features, internal architecture, step-by-step installation, security configuration (how to set your own API keys and network rules), and API usage.

---

## Table of Contents

1. [Project Overview & Features](#1-project-overview--features)
2. [How It Works (Architecture & Pipeline)](#2-how-it-works-architecture--pipeline)
3. [Prerequisites & Installation](#3-prerequisites--installation)
4. [Configuration & Security Setup](#4-configuration--security-setup)
5. [Building, Testing & Running](#5-building-testing--running)
6. [Using the Web Interface](#6-using-the-web-interface)
7. [REST API Reference](#7-rest-api-reference)
8. [Customizing Parser Defaults for Your Organization](#8-customizing-parser-defaults-for-your-organization)
9. [Troubleshooting](#9-troubleshooting)
10. [Pre-Deployment Security Checklist](#10-pre-deployment-security-checklist)

---

## 1. Project Overview & Features

Government e-Marketplace (GeM) contracts and Purchase Orders are distributed as PDFs, often containing bilingual (`Hindi | English`) labels or scanned image pages. Manually copying fields into ERP/procurement systems is slow and error-prone.

This application solves that with:

| Feature | Description |
|---|---|
| **Digital PDF Extraction** | Uses Apache PDFBox (`PDFTextStripper`) to read embedded text layers directly with high speed and accuracy. |
| **Automatic OCR Fallback** | Detects scanned/image-only PDFs (when extracted text is below `50` characters), renders each page to a PNG via `PDFRenderer`, and invokes Tesseract OCR via `ProcessBuilder`. |
| **Structured Data Parsing** | Classifies documents (`GeM Contract` vs `Purchase Order`) and extracts order metadata, buyer, seller, consignee, line items, financials, and delivery/payment terms into a normalized `OrderData` JSON object. |
| **Confidence Score** | Evaluates 5 critical fields (`gemOrderNumber`, `orderDate`, `buyer.gstin`, `seller.name`, `financials.totalAmount`) to produce a `0.0`–`1.0` quality score. |
| **Browser-Based Web UI** | Single-page UI (`src/main/resources/static/index.html`) for uploading PDFs, entering your API key, inspecting extracted fields, and downloading `<order-number>.json`. |
| **Zero Data Retention** | Validates `%PDF` magic bytes, saves uploads to an OS temp directory using a random UUID filename, and deletes the temporary PDF and OCR PNGs immediately in `finally` blocks. |
| **Bring-Your-Own-Security** | Configurable API key authentication, toggleable IP prefix whitelisting, opt-in proxy header trust, configurable CORS, and security headers (`X-Frame-Options: DENY`, CSP). |

---

## 2. How It Works (Architecture & Pipeline)

Every HTTP request passes through the security filter chain before reaching the extraction pipeline:

```text
Client / Web UI
   │
   ▼
[1. IpWhitelistFilter] ──(blocked IP)──► 403 Forbidden (JSON)
   │ (allowed or disabled)
   ▼
[2. ApiKeyFilter] ───────(placeholder key)──► 503 Service Unavailable
   │                     (bad/missing key)──► 401 Unauthorized
   ▼
[3. OrderController (/api/extract)]
   │  • Checks non-empty file, .pdf / application/pdf, and %PDF magic bytes
   │  • Writes to <java.io.tmpdir>/gem-order-uploads/<UUID>.pdf
   ▼
[4. ExtractionService]
   ├──► [PdfBoxService] ──(>= 50 chars)──► extractionMethod = "digital_pdf"
   └──► (< 50 chars) ──► [TesseractOcrService] ──► extractionMethod = "ocr_scanned"
   │
   ▼
[5. FieldParserService]
   │  • Classifies GeM Contract vs Purchase Order
   │  • Runs compiled Java Regex patterns into OrderData POJO
   ▼
[6. Cleanup & Response]
   │  • Temp PDF and page PNGs deleted in finally blocks
   └──► 200 OK JSON { "success": true, "data": { ... } }
```

### Key Components
- `SecurityConfig.java` — Wires `IpWhitelistFilter`, `ApiKeyFilter`, CORS rules, stateless sessions, and HTTP response security headers.
- `OrderController.java` — Handles `/health` and `/api/extract`, input validation, and temporary file lifecycle.
- `ExtractionService.java` — Orchestrates digital vs OCR extraction and computes `confidenceScore`.
- `PdfBoxService.java` & `TesseractOcrService.java` — Low-level PDF text and OCR engines.
- `FieldParserService.java` — Regex extraction engine for GeM contracts and Purchase Orders.

---

## 3. Prerequisites & Installation

### 3.1 Java Development Kit (JDK 17 or newer)
- **Windows:** Install Eclipse Temurin JDK 17+ or 21+ from [adoptium.net](https://adoptium.net/) and ensure `java -version` works in PowerShell/CMD.
- **Linux (Debian/Ubuntu):**
  ```bash
  sudo apt-get update && sudo apt-get install -y openjdk-17-jdk
  ```
- **macOS:**
  ```bash
  brew install openjdk@17
  ```

### 3.2 Apache Maven (3.8+)
- **Windows:** Download Maven from [maven.apache.org](https://maven.apache.org/download.cgi), extract it, and add its `bin` folder to your system `PATH`.
- **Linux:** `sudo apt-get install -y maven`
- **macOS:** `brew install maven`

### 3.3 Tesseract OCR Engine (Required for Scanned PDFs)
- **Windows:**
  1. Download the installer from [UB-Mannheim Tesseract Wiki](https://github.com/UB-Mannheim/tesseract/wiki).
  2. Install and add the installation directory (e.g. `C:\Program Files\Tesseract-OCR`) to your `PATH`, **or** set `TESSERACT_CMD` to the full path of `tesseract.exe`.
- **Linux (Debian/Ubuntu):**
  ```bash
  sudo apt-get install -y tesseract-ocr tesseract-ocr-eng
  ```
- **macOS:**
  ```bash
  brew install tesseract
  ```
- Verify installation:
  ```bash
  tesseract --version
  ```

---

## 4. Configuration & Security Setup

All defaults live in `src/main/resources/application.properties` and use safe placeholders. **Do not commit real API keys or internal network rules to Git.**

You can configure the server in **either** of two ways:

### Option A: Environment Variables (Recommended for Production / Docker)
See `.env.example` for the full list.

| Environment Variable | Property Equivalent | Default | Description |
|---|---|---|---|
| `SERVER_PORT` | `server.port` | `3000` | HTTP port the server listens on. |
| `GEM_API_KEY_ENABLED` | `app.security.api-key.enabled` | `true` | Enable/disable `X-API-KEY` enforcement. |
| `GEM_API_KEY` | `app.security.api-key` | `CHANGE_ME_REPLACE_WITH_YOUR_SECRET_KEY` | **Required when enabled.** Server returns `503` on `/api/*` until changed. |
| `GEM_API_KEY_ALLOW_QUERY_PARAM` | `app.security.api-key.allow-query-param` | `false` | Allow `?apiKey=` fallback (keep `false` in production). |
| `GEM_IP_WHITELIST_ENABLED` | `app.security.ip-whitelist.enabled` | `true` | Restrict requests to matching IP prefixes. |
| `GEM_ALLOWED_IP_PREFIXES` | `app.security.ip-whitelist.allowed-prefixes` | `127.0.0.1,::1,::ffff:127.0.0.1,0:0:0:0:0:0:0:1,192.168.,10.` | Comma-separated IP prefixes allowed to reach the API and UI. |
| `GEM_TRUST_PROXY_HEADERS` | `app.security.ip-whitelist.trust-proxy-headers` | `false` | Read `X-Forwarded-For` / `X-Real-IP`. Enable **only** behind a trusted reverse proxy. |
| `GEM_CORS_ALLOWED_ORIGINS` | `app.security.cors.allowed-origins` | `http://localhost:3000` | Comma-separated allowed browser origins (or `*`). |
| `TESSERACT_CMD` | `app.ocr.tesseract-cmd` | `tesseract` | Path or command name for Tesseract binary. |
| `TESSERACT_LANG` | `app.ocr.language` | `eng` | Tesseract `-l` language pack (e.g., `eng` or `eng+hin`). |
| `TESSERACT_RENDER_SCALE` | `app.ocr.render-scale` | `2.0` | PDF page render scale before OCR. |

### Option B: Local Profile File (`application-local.properties`)
1. Copy the template:
   ```bash
   cp application-local.properties.example src/main/resources/application-local.properties
   ```
2. Edit `src/main/resources/application-local.properties` with your own strong API key and network rules. (This filename is already listed in `.gitignore`.)
3. Start the app with `--spring.profiles.active=local`.

### Common Deployment Scenarios

- **Local Workstation / Office LAN:**
  Keep `GEM_IP_WHITELIST_ENABLED=true` and `GEM_API_KEY_ENABLED=true`, and set `GEM_API_KEY` to a random 32+ character string.
- **Public Cloud / Reverse Proxy (Nginx, Caddy, AWS ALB):**
  - If users access from anywhere with an API key: set `GEM_IP_WHITELIST_ENABLED=false`, put HTTPS/TLS in front of the app, and set a strong `GEM_API_KEY`.
  - If restricting to office VPN IPs behind a proxy: set `GEM_TRUST_PROXY_HEADERS=true`, `GEM_ALLOWED_IP_PREFIXES=<your-office-ip-or-prefix>`, and configure your reverse proxy to overwrite (not append blindly to) `X-Forwarded-For`.

---

## 5. Building, Testing & Running

### Run Automated Tests
```bash
mvn test
```

### Build Runnable JAR
```bash
mvn clean package
```
This produces `target/gem-order-api-1.0.0.jar`.

### Start the Server

**Windows PowerShell (using environment variable):**
```powershell
$env:GEM_API_KEY = "replace-with-your-generated-secret-key"
java -jar target/gem-order-api-1.0.0.jar
```

**Linux / macOS (using environment variable):**
```bash
export GEM_API_KEY="replace-with-your-generated-secret-key"
java -jar target/gem-order-api-1.0.0.jar
```

**Using a local profile file:**
```bash
java -jar target/gem-order-api-1.0.0.jar --spring.profiles.active=local
```

---

## 6. Using the Web Interface

1. Open `http://localhost:3000/` (or `http://<server-ip>:3000/`).
2. Enter your configured API key in the **API Key** input at the top right. It is saved in your browser's `localStorage` (`gem_order_api_key`) for convenience.
3. Drag and drop a GeM Contract or Purchase Order `.pdf` (max 20 MB) onto the upload box, or click to browse.
4. Click **Extract Contract Data**.
5. Review the extracted fields, confidence score, and method badge (`⚡ Digital` or `🔍 OCR`).
6. Click **⬇ Download JSON** to save `<order-number>.json`.

---

## 7. REST API Reference

### `GET /health`
Uptime check endpoint. Does **not** require `X-API-KEY` (still subject to IP whitelist if enabled).

**Response (`200 OK`):**
```json
{
  "success": true,
  "service": "GeM Order Extraction API",
  "version": "1.0.0",
  "timestamp": "2026-06-08T10:15:30.123Z"
}
```

### `POST /api/extract`
Extracts structured data from an uploaded PDF.

- **Headers:** `X-API-KEY: <your-configured-api-key>`
- **Content-Type:** `multipart/form-data`
- **Form Field:** `pdf` (`.pdf` file, max 20 MB)

**cURL Example:**
```bash
curl -X POST http://localhost:3000/api/extract \
  -H "X-API-KEY: your-strong-random-api-key" \
  -F "pdf=@/path/to/contract.pdf"
```

**PowerShell Example:**
```powershell
$headers = @{ "X-API-KEY" = "your-strong-random-api-key" }
$form = @{ pdf = Get-Item "C:\path\to\contract.pdf" }
Invoke-RestMethod -Uri "http://localhost:3000/api/extract" -Method Post -Headers $headers -Form $form
```

**Success Response (`200 OK`):**
```json
{
  "success": true,
  "data": {
    "orderInfo": {
      "gemOrderNumber": "GEMC-000000000000001",
      "bidRaNumber": "GEM/2026/B/0000001",
      "gemInvoiceNumber": null,
      "gemInvoiceDate": null,
      "orderDate": "15-Jan-2026",
      "orderType": "BID/RA",
      "contractNumber": "GEMC-000000000000001"
    },
    "buyer": {
      "organization": "Example Engineering Corporation",
      "gstin": "07AAAAA0000A1Z5",
      "paoCode": "PAO",
      "email": "buyer@example.gov.in"
    },
    "seller": {
      "name": "ACME INDUSTRIAL SUPPLIES PVT LTD",
      "gstin": "27BBBBB1111B1Z9",
      "gemId": "GEMSELLER000123",
      "email": "vendor@example.com",
      "address": "Plot 10, Industrial Estate, Example City, MAHARASHTRA-400001",
      "contactNumber": "09999999999"
    },
    "consignee": {
      "name": "stores.lead",
      "address": "Central Receiving Stores, Example Plant, New Delhi-110001",
      "email": "stores.lead@example.org",
      "contactNumber": "011-22334455"
    },
    "items": [
      {
        "serialNumber": "1",
        "itemDescription": "INDUSTRIAL GATE VALVE (Brand: SampleBrand)",
        "hsnCode": "84810000",
        "quantity": "20",
        "unit": "pieces",
        "unitPrice": "1,500",
        "gstRate": "18%",
        "totalPrice": "30,000"
      }
    ],
    "financials": {
      "baseAmount": null,
      "subtotalAmount": "30,000",
      "cgstAmount": "0",
      "sgstAmount": "0",
      "igstAmount": "4,576.27",
      "totalAmount": "30,000",
      "totalAmountInWords": "N/A — not present in GeM contracts"
    },
    "deliveryTerms": {
      "deliveryPeriod": "15-Mar-2026",
      "paymentTerms": "Payments shall be made...",
      "warrantyPeriod": "N/A — refer to GeM GTC clause 14"
    },
    "extractionMethod": "digital_pdf",
    "confidenceScore": 1.0,
    "meta": {
      "originalFilename": "contract.pdf",
      "processedAt": "2026-01-15T10:15:31.045Z",
      "fileSizeBytes": 184320
    }
  }
}
```

### Error Status Codes
| Status | Meaning |
|---|---|
| `400 Bad Request` | Missing file, non-PDF extension/MIME, or invalid `%PDF` header. |
| `401 Unauthorized` | Missing or incorrect `X-API-KEY` header. |
| `403 Forbidden` | Client IP is not in `app.security.ip-whitelist.allowed-prefixes`. |
| `500 Internal Server Error` | PDF parsing or Tesseract OCR failure. |
| `503 Service Unavailable` | Server API key is blank or still set to the default placeholder. |

---

## 8. Customizing Parser Defaults for Your Organization

While GeM Contract PDFs share a standard format across all buyers, you can configure optional fallbacks and internal Purchase Order settings in `application-local.properties` or environment variables:

```properties
app.parser.buyer.organization-name=Your Organization Name
app.parser.buyer.gstin=00AAAAA0000A1Z5
app.parser.buyer.consignee-email-domain=yourorg.gov.in
app.parser.buyer.default-consignee-name=Central Receiving Stores
app.parser.po.header-keyword=YOUR ORGANIZATION
app.parser.po.default-consignee-address=Stores Building, Your City - 100001
```

- `app.parser.buyer.gstin`: Used as a fallback if the PDF hides the buyer's GSTIN, and excluded when scanning for the seller's GSTIN.
- `app.parser.buyer.consignee-email-domain`: Leave blank to match any valid email address in the Consignee block, or set a domain (e.g. `example.org`) to restrict matching.
- `app.parser.po.header-keyword`: Optional keyword required alongside `PURCHASE ORDER` to trigger the Purchase Order parser branch.

---

## 9. Troubleshooting

- **`503 Server API key is not configured`:**
  Set `GEM_API_KEY` or `app.security.api-key` to a value other than `CHANGE_ME_REPLACE_WITH_YOUR_SECRET_KEY`.
- **`403 Access denied. Your IP address is not in the configured whitelist`:**
  Add your client IP prefix to `app.security.ip-whitelist.allowed-prefixes`, or set `app.security.ip-whitelist.enabled=false`. If behind Nginx/ALB, set `app.security.ip-whitelist.trust-proxy-headers=true`.
- **Tesseract OCR errors (`Cannot run program "tesseract"`):**
  Ensure Tesseract is installed and on `PATH`, or configure `app.ocr.tesseract-cmd=/full/path/to/tesseract`.
- **Confidence score is low on a scanned PDF:**
  Try increasing `app.ocr.render-scale=3.0` for sharper OCR images, or verify the PDF scan orientation/quality.

---

## 10. Pre-Deployment Security Checklist

- [ ] Replaced `CHANGE_ME_REPLACE_WITH_YOUR_SECRET_KEY` with a strong randomly generated API key.
- [ ] Verified `.env` / `application-local.properties` are not committed to Git.
- [ ] Reviewed `app.security.ip-whitelist.allowed-prefixes` (or disabled IP whitelist if using external gateway/TLS + API key).
- [ ] Kept `app.security.ip-whitelist.trust-proxy-headers=false` unless running behind a trusted reverse proxy.
- [ ] Restricted `app.security.cors.allowed-origins` to your actual frontend domain(s).
- [ ] Placed the API behind HTTPS (TLS termination via Nginx, Caddy, or cloud load balancer) when used over non-local networks.
