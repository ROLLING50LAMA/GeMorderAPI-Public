# GeM Order Extraction API

A self-hosted Java Spring Boot REST API and Web UI for extracting structured JSON data from **Government e-Marketplace (GeM)** Contract PDFs and Purchase Order PDFs — supporting both digital PDFs and scanned documents.

For detailed step-by-step setup, architecture walkthroughs, API examples, and security configuration, see the **[User Manual](USER_MANUAL.md)**.

---

## Key Features

- **Dual Extraction Pipeline (Digital + OCR):** Uses **Apache PDFBox** for instant text extraction from digital PDFs, and automatically falls back to **Tesseract OCR** (rendering pages at 2.0x scale) when a PDF is scanned or image-based.
- **Bilingual GeM Contract & PO Parsing:** Extracts contract numbers, dates, Bid/RA references, buyer/seller/consignee details, GSTINs, line items, financials, and delivery/payment terms from bilingual (`Hindi | English`) GeM contracts and Purchase Orders.
- **Zero-Persistence Privacy:** Uploaded PDFs are written to a temporary directory under random UUID filenames, verified by `%PDF` header bytes, and deleted immediately in a `finally` block once extraction finishes.
- **Configurable Security Controls:**
  - **API Key Authentication (`X-API-KEY`)** with constant-time comparison and a fail-closed guard that rejects `/api/*` requests if the placeholder key has not been replaced.
  - **IP Whitelisting** (prefix-based, toggleable, with opt-in `X-Forwarded-For` proxy trust).
  - **Configurable CORS** and hardened HTTP security headers (`X-Frame-Options: DENY`, Content Security Policy).
- **Interactive Web UI:** Drag-and-drop PDF upload, in-browser API key entry, confidence score meter, extraction method badge (`Digital` vs `OCR`), and one-click `.json` download.
- **Organization-Agnostic Configuration:** Buyer name, GSTIN fallback, consignee email domain filter, and PO classification keywords can all be customized via environment variables or `application-local.properties` without editing code.

---

## Quick Start

### 1. Prerequisites
- **Java 17+** JDK (`java -version`)
- **Maven 3.8+** (`mvn -version`)
- **Tesseract OCR** (`tesseract --version`) — required for scanned PDFs

### 2. Configure Your Own API Key & Security Settings
Never hardcode secrets in tracked files. Copy `.env.example` or `application-local.properties.example`:

```bash
cp application-local.properties.example src/main/resources/application-local.properties
```

Edit `src/main/resources/application-local.properties` (git-ignored) and replace `app.security.api-key` with a strong random secret:

```bash
# Example: generate a 32-byte hex key on Linux/macOS/Git Bash
openssl rand -hex 32
```

Or pass via environment variables:

```powershell
# PowerShell (Windows)
$env:GEM_API_KEY = "your-strong-random-api-key"
```

```bash
# Bash (Linux/macOS)
export GEM_API_KEY="your-strong-random-api-key"
```

### 3. Build, Test & Run

```bash
mvn test
mvn clean package
java -jar target/gem-order-api-1.0.0.jar --spring.profiles.active=local
```

Open **`http://localhost:3000/`** in your browser, paste your `X-API-KEY` into the header input, and upload a GeM Contract PDF (or try the included demo files in `samples/`):

- [`samples/demo-digital-gem-contract.pdf`](samples/demo-digital-gem-contract.pdf) — Digital PDF with an embedded text layer (`digital_pdf`)
- [`samples/demo-scanned-gem-contract.pdf`](samples/demo-scanned-gem-contract.pdf) — Image-only scanned PDF with no text layer (`ocr_scanned` via Tesseract OCR)

---

## Testing & Deployment

- **Verify a fresh GitHub clone locally:**
  ```bash
  git clone https://github.com/ROLLING50LAMA/GeMorderAPI-Public.git
  cd GeMorderAPI-Public
  mvn test
  ```
- **Automated CI:** [`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs `mvn -B test` (including both Digital PDFBox and Scanned Tesseract OCR tests) and builds the JAR on every push to `main`.
- **Live Cloud Deployment (Docker / Render):** GitHub Pages only hosts static HTML/CSS/JS and cannot run a Java + Tesseract server. Use the included [`Dockerfile`](Dockerfile) and [`render.yaml`](render.yaml) to deploy directly on **Render**, **Railway**, **Fly.io**, or any Docker host (setting `GEM_API_KEY` and `GEM_IP_WHITELIST_ENABLED=false` for public cloud access).

---

## Documentation

- **[User Manual (`USER_MANUAL.md`)](USER_MANUAL.md)** — Full setup guide, how the system works, configuration reference, REST API documentation, and troubleshooting.
- **[`.env.example`](.env.example)** — Environment variable template.
- **[`application-local.properties.example`](application-local.properties.example)** — Local Spring profile template.

---

## License & Attribution

Licensed under the **[Apache License 2.0](LICENSE)** — Copyright © 2026 **Prabhleen Kaur** ([@ROLLING50LAMA](https://github.com/ROLLING50LAMA)).

If you use, fork, or redistribute this project or build derivative works from it, you must retain the copyright notice, [`LICENSE`](LICENSE), and [`NOTICE`](NOTICE) attribution file, and clearly credit the original author (**Prabhleen Kaur / ROLLING50LAMA**) with a link to this repository.

