<h1><img src="frontend/src/logo.svg" width="32" alt=""> Producting</h1>

**Chat with your PDFs and see where every answer comes from.**

[**Live demo → producting.online**](https://producting.online) (no account needed) · [Türkçe README](README.tr.md)

![A question answered from a PDF, with the source passage open next to it](docs/images/chat.png)

## What is it for?

Reading a long report, contract or paper to find one fact takes time, and a general chatbot may
invent an answer. Producting answers **only from the documents you upload** and marks each statement
with a numbered source. One click shows the original passage and opens the PDF at that page, so you
can check it yourself. When the documents do not contain the answer, it is told to say so.

It suits research papers, contracts, course notes, manuals and reports.

## Features

- **Answers with page references** that open the original PDF at the right page
- **Scanned PDFs** are read with OCR, in Turkish and English
- **Any number of documents at once:** a question searches the whole workspace
- **Follow-up questions** such as "and why?" are understood from the conversation
- **Live answers** that appear while they are being written, in the language of the question
- **Workspaces** keep topics apart, and saved chats can be continued later
- **Demo without sign-up:** each visitor gets a private space that is deleted after 24 hours
- Works on phones and in dark mode

| Documents | Scanned Turkish contract, dark mode | Phone |
|---|---|---|
| ![Document list](docs/images/documents.png) | ![Answer from a scanned contract](docs/images/scan-dark.png) | ![Phone view](docs/images/mobile.png) |

*The documents in the screenshots are made up.*

## What I built

This is a complete product, from the database to the public website:

- **A RAG pipeline** (retrieval-augmented generation): text extraction, OCR, splitting, embeddings,
  vector search, prompting and citations
- **A REST API** with Spring Boot: accounts, workspaces, documents and streamed chat
- **A web app** with React and TypeScript
- **Security and cost control:** separated user data, rate limits and demo quotas
- **Production hosting** with Docker, published through Cloudflare Tunnel on my own domain

## Architecture

```mermaid
flowchart LR
    U([Visitor]) -->|HTTPS| CF[Cloudflare Tunnel]
    CF --> W[Caddy<br/>React app and /api proxy]
    W --> A[Spring Boot API]
    A --> DB[(PostgreSQL<br/>with pgvector)]
    A --> B2[(Backblaze B2<br/>PDF files)]
    A --> T[Tesseract<br/>OCR]
    A --> AI[OpenAI<br/>embeddings and chat]
```

### 1. When a PDF is uploaded

```mermaid
flowchart LR
    P[PDF] --> V[Check type,<br/>size and pages] --> S[Store in B2] --> X{Page has text?}
    X -->|yes| C[Split into chunks<br/>of about 500 tokens]
    X -->|scanned| O[OCR] --> C
    C --> E[Create embeddings] --> R[(pgvector)]
```

After the file is stored, the work runs in the background and the page shows its status. Every chunk
stays within one page, which is what makes exact page references possible. Work interrupted by a
restart continues when the server starts again.

### 2. When a question is asked

```mermaid
sequenceDiagram
    actor U as User
    participant A as API
    participant V as pgvector
    participant O as OpenAI
    U->>A: Question
    A->>O: Rewrite a follow-up as a full question
    A->>V: Find the 8 closest chunks in this workspace
    V-->>A: Chunks with document and page
    A->>O: Question and numbered sources
    O-->>A: Answer with [1], [2]
    A-->>U: Live text and clickable sources
```

### Design decisions

| Decision | Reason |
|---|---|
| Vectors in PostgreSQL (pgvector) | One database to run and back up instead of a separate vector store |
| Background processing | An upload returns quickly even when a scan takes longer |
| Server-Sent Events | Streams answers over plain HTTP, simpler than WebSockets |
| OCR only for pages without text | Normal PDFs stay fast, and OCR runs on the server at no extra cost |
| Files in object storage | The database stays small, and downloads use short-lived links |

### Security

- Passwords are stored as hashes, and sessions use signed tokens (JWT).
- Every request is limited to the user's own workspaces, documents and chats.
- Text inside documents is treated as quoted material, so the model is told to ignore instructions in it.
- Sign-in, registration, chat and demo use have rate limits.
- Deleting a document also removes its file and vectors.

Question text and matching passages are sent to OpenAI to create the answers.

## Tech stack

| Part | Technology |
|---|---|
| Backend | Java 17, Spring Boot 4, Spring AI, Spring Security, JPA |
| AI | OpenAI `gpt-4o-mini` and `text-embedding-3-small`, Tesseract OCR |
| Data | PostgreSQL 16 with pgvector (HNSW index), Backblaze B2 |
| Frontend | React, TypeScript, Vite |
| Hosting | Docker Compose, Caddy, Cloudflare Tunnel |

```
src/main/java/com/producing/global/
  ai/          splitting, token counting and embeddings
  chat/        search, prompts, citations and streaming
  demo/        guest sessions and their limits
  document/    upload, text extraction, OCR and storage
  security/    sign-in tokens and rate limits
  user/  workspace/
frontend/      React app and web server settings
```

## Run it locally

Needs Java 17, Node 22, Docker, an OpenAI key and a Backblaze B2 bucket. Set your bucket under
`app.storage` in `src/main/resources/application.yaml`, then create `config/application.yaml`
(ignored by git) with the secrets:

```yaml
app:
  jwt:
    secret: <openssl rand -base64 48>
  storage:
    key-id: <Backblaze key id>
    application-key: <Backblaze application key>
spring:
  ai:
    openai:
      api-key: <OpenAI key>
```

```
docker compose up -d                        # database on port 5442
./mvnw spring-boot:run                      # API on http://localhost:5000
cd frontend && npm install && npm run dev   # website on http://localhost:5173
```

To read scanned PDFs locally, install Tesseract with Turkish and English and, if it is not on the
PATH, set `TESSERACT_COMMAND`. The Docker image already includes it.

Model, search and demo settings are in `application.yaml` (`spring.ai.openai`, `app.chat`,
`app.demo`). `DEMO_ENABLED=false` turns the demo off. To publish your own copy, from your computer or
a server, see [DEPLOY.md](DEPLOY.md).

## Current limits

- PDF only, up to 25 MB and 800 pages, of which 100 may be scanned.
- OCR can misread handwriting and blurry scans.
- Runs as a single API instance: rate limits and the processing queue live in memory.
- No email verification or password reset yet.
