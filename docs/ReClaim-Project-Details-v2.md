# Semester-Wide Website Project Proposal

## ReClaim: Campus Lost & Found System

**Course:** IT1311L — Web and Applications Development and Emerging Technologies **Group:**  **Proponents:** Samuel Anthonius L. Badillo, Grant Dy

**Revision note 2026-12-01.** This document was brought in line with the app after the instructor's feedback on Milestone 2. Six things changed. First, the board lists only Open items. Claimed and Returned items stay on their owner's My Reports, on the staff list and on the claimant's My claims, and an item page still opens from a link. Second, admins no longer do lost and found work. They manage accounts, read the activity log and see the Smart Match status page, and every board, search, report, claim and match page returns 403 for them. Removing reports belongs to staff. Third, when several students claim one item, staff now see all the claims on the review page, and approving one rejects the others in the same step (Section 2.5). Fourth, dates and the "not in the future" rule use Manila time (UTC+8). Fifth, the academic term was removed from the app (this proposal never asked for it): a report has a type, item name, category, description, an optional location and a date. Sixth, installation is two files, `ReClaim.war` and `db/install.sql`, because the connection pool and the MySQL driver now ship inside the WAR (Section 7). The Smart Match design, the evaluation numbers and the references are unchanged.

## 1\. Introduction

Personal belongings go missing on campus every day — calculators left in a lecture room, IDs dropped near the library turnstile, umbrellas forgotten on the shuttle. What happens next is almost never a process. It is a Facebook group post, a message in a class group chat, a handwritten note taped to a bulletin board, or a plastic bin behind a guard's desk that nobody knows exists. Because the information lives in five different places and none of them talk to each other, two people can be standing on the same campus for a week — one holding an item, one looking for it — and never find each other.

The **Campus Lost & Found Management System** is a web-based platform that puts the entire process in one place. A student reports what they lost or what they found. Anyone can search the board. When a student sees a found item that looks like theirs, they file a claim and explain why it belongs to them. Staff at the custody desk verify the physical item, review the claim against the finder's own description, and release the item. Administrators manage accounts and read the activity log; they do no lost and found work themselves.

Every state change is recorded, so the system does not just display items — it maintains a defensible record of who reported what, who claimed it, who approved the release, and when.

The project also carries an **emerging technology component**: an AI Smart Match Assistant that reads a newly filed report and semantically compares it against open reports of the opposite type, surfacing likely matches that keyword search would miss. It is built as a two-stage retrieval pipeline — vector embeddings for candidate retrieval, a language model for ranking and explanation — and, unlike a decorative API integration, **it is measured**: Section 6.12 defines a seeded ground-truth dataset and reports precision, recall, and latency against it. The retrieval stage and the failure handling have already been built and measured as a proof of concept (Section 6.10). This is described in full in Section 6\.

**Working prototype.** A functional front-end prototype of this system already exists and demonstrates all three roles, the full report–claim–verify–resolve flow, and the activity log. It serves as the visual and behavioural specification for the JSP/Servlet implementation.

## 2\. Main Website Features

### **2.1 Item board with search and filtering**

A single browsable board of every open lost and found report. The board lists only Open items: once an item is claimed or returned it leaves the board, so nobody searches for something that has already been handed over. Free-text search runs across item name, description, and location, and can be narrowed by report type (lost / found) and category. This is the feature students will use most, so it is the landing screen rather than a menu item buried behind a dashboard.

### **2.2 Two-way reporting**

Students can file **lost** reports and **found** reports through the same form. Most campus lost-and-found setups only accept found items from staff; allowing students to report found items means an honest finder who cannot immediately reach the custody desk can still put the item on record. A report records its type, item name, category, description, an optional location and the date it was lost or found. That date cannot be in the future, and "today" means Manila time (Asia/Manila, UTC+8) whatever time zone the server runs in.

### **2.3 Structured claim submission**

A claim is not a button press. The claimant must write an explanation naming a detail that is *not* visible in the public description: a scratch, the contents, a sticker. This is the anti-fraud mechanism, and it is a deliberate design choice — the public description is intentionally kept partial so that the claim explanation carries real evidentiary weight.

### **2.4 Staff verification of physical custody**

A found item is only marked **Verified** when it is physically at the custody desk. The system enforces this as a hard rule: a claim cannot be approved on an unverified item. This closes the gap between "someone posted about it online" and "the item is actually in our hands."

### **2.5 Claim adjudication workflow**

Staff see the claimant's explanation and the finder's original description side by side and approve or reject. Approving a claim automatically marks the item **Claimed** and rejects all competing pending claims on that same item, so one physical object can never be released twice.

Several students may claim the same open found item, one claim each and never on their own report. Each claimant sees only their own explanation. Staff open one claim at a time, and its review page also lists the item's other claims (claimant, time, status, explanation and a link to each) and says how many other pending claims approving will reject. Approving one claim sets it Approved, the item Claimed, and every other pending claim on the item Rejected with the note "Another claim was approved.", all in one database transaction. If two staff approve different claims at the same moment, one wins and the other is told that the claim is no longer pending.

### **2.6 Item lifecycle status**

Every report carries an explicit status — Open, Claimed, Returned, or Removed — so a report is never ambiguous. The board lists only Open reports. Claimed and Returned reports stay on My Reports and on the staff list, and Removed reports are hidden from students but remain in the staff list for accountability. Staff mark a Claimed item Returned when it is handed over.

### **2.7 Role-based access control**

Session-based authentication with server-side authorization checks on every protected servlet. A student cannot reach staff or admin pages by typing the URL directly. The same check keeps admins out of the lost and found pages: the board, search, item, report, claim and match pages all return 403 for an admin, and after login an admin lands on the account list.

### **2.8 User account administration**

Administrators create, view, update, and deactivate accounts. Deactivation is used instead of deletion so that historical reports and claims keep a valid owner reference.

### **2.9 Automatic activity log**

The system writes a log entry whenever an account, report, or claim changes state — verification, approval, rejection, deletion, deactivation. Nobody has to remember to write it down.

### **2.10 AI Smart Match Assistant *(emerging technology)***

Described in Section 6\.

---

## 3\. Website Roles

The system defines **three roles**, assigned per account and enforced on the server.

| Role | Who holds it | Core responsibility |
| :---- | :---- | :---- |
| **Student** | Enrolled students | Report items, search the board, file and manage their own claims |
| **Staff** | Custody desk personnel, security office, building admins | Verify physical items, adjudicate claims, update item status, remove inappropriate reports |
| **Admin** | System administrator under the registrar or IT office | Manage accounts, audit system activity, watch the Smart Match status page. No lost and found work |

**Role boundary rules**

- A student may only modify **their own** reports, and only while the report is still open.  
- A student may only modify **their own** claims, and only while the claim is pending.  
- A student cannot verify an item, decide a claim, or view another student's contact details.  
- Staff cannot create or deactivate accounts.  
- Admin does no lost and found work: no board, no search, no reports, no claims and no match suggestions. Administrators oversee accounts and the activity log; they do not adjudicate ownership disputes or remove reports, and the server refuses those pages with a 403 even if the URL is typed. This separation is deliberate: the person who manages accounts should not also be the person deciding who gets an item.

## 4\. Main Functions by Role

### **4.1 Student**

| \# | Function | CRUD | Notes |
| :---- | :---- | :---- | :---- |
| 1 | Register an account and log in | C / R | Self-registration with institutional email |
| 2 | File a lost item report | C |  |
| 3 | File a found item report | C |  |
| 4 | Browse the item board | R | Open items only |
| 5 | Search and filter reports | R | By keyword, type, category |
| 6 | View full item details | R |  |
| 7 | Edit their own open report | U | Blocked once status ≠ Open |
| 8 | Take down their own open report | D | Cascades to delete related claims |
| 9 | View their own report history | R | Includes claimed and returned reports |
| 10 | File a claim on a found item | C | Requires a written ownership explanation. Several students may claim one item, one claim each |
| 11 | View status of their claims | R | Pending / Approved / Rejected |
| 12 | Edit a pending claim | U |  |
| 13 | Cancel a pending claim | D |  |
| 14 | View AI-suggested matches for their own report | R | Emerging tech feature |

### **4.2 Staff**

| \# | Function | CRUD | Notes |
| :---- | :---- | :---- | :---- |
| 1 | Log in to the staff console | R |  |
| 2 | View all submitted reports | R | All statuses, including removed ones |
| 3 | View found-item details and finder's description | R |  |
| 4 | Mark a found item as Verified | U | Confirms physical custody |
| 5 | Undo verification | U | For items released or re-routed |
| 6 | Update item status | U | Open / Claimed / Returned / Removed |
| 7 | View the pending claims queue | R | A claim's review page also lists the item's other claims |
| 8 | Approve a claim | U | Blocked if item is unverified; auto-rejects competing claims |
| 9 | Reject a claim | U |  |
| 10 | Delete an invalid or duplicate report | D | Logged automatically |
| 11 | View the stored match suggestions attached to an item | R | Report-to-report suggestions surfaced as background context; the AI does not evaluate claims |

### **4.3 Admin**

| \# | Function | CRUD | Notes |
| :---- | :---- | :---- | :---- |
| 1 | Create a user account | C | Used for staff accounts |
| 2 | View all registered accounts | R |  |
| 3 | Update account details and role | U |  |
| 4 | Deactivate / reactivate an account | U (soft D) | Preserves referential integrity |
| 5 | View the activity log | R | Full audit trail |
| 6 | View the Smart Match status page | R | Read only: calls used today, cool-down, queue |

Admins have no report or claim pages. Reports and claims are handled by staff, and the activity log shows them as text.

### **4.4 System (automatic)**

| \# | Function | CRUD |
| :---- | :---- | :---- |
| 1 | Write an activity log entry on every state change | C |
| 2 | Generate and store an embedding vector when a report is filed or edited | C / U |
| 3 | Run bidirectional match generation when a report is filed | C |

### **4.5 Summary matrix**

| Entity | Student | Staff | Admin |
| :---- | :---- | :---- | :---- |
| User accounts | — | — | C / R / U / D\* |
| Item reports | C / R / U / D† | R / U / D | — |
| Claims | C / R / U / D† | R / U | — |
| Match suggestions | R (own reports) | R | — |
| Activity logs | — | — | R |

\* Deactivation, not hard delete. † Own records only, and only while still editable.

## 5\. Existing Websites This Project Is Based On

### **5.1 Crowdfind — the closest institutional model**

Crowdfind is a web-based lost-and-found platform adopted by a number of universities, including Virginia Tech, the University of Nebraska–Lincoln, Texas State University, VCU, the University of Iowa, and the University of North Texas. The model is consistent across all of them: the institution maintains a searchable online catalogue of found items, and a person who recognises their property files a claim online rather than physically visiting an office. UNL's police department has described the specific problem it solved for them before adopting it — they had no good way to display the current lost-and-found inventory for people to claim from, and multiple buildings each maintained their own separate collection.

**What this project borrows:** the searchable public catalogue of found items, the online claim form as the entry point, and the framing of scattered per-building collections as the core problem. **Where this project differs:** Crowdfind deployments are mostly a one-way inventory published *by* the institution. This project lets students file found reports too, and exposes lost reports publicly so that matching can run in both directions.

### **5.2 NotLost — item matching and self-service intake**

NotLost, used by institutions including University College London, has staff register a found item by photographing and uploading it, then directs a student with an enquiry to a self-service form where they enter the item details and where and when it was lost. The system then proposes candidate matches from that description.

**What this project borrows:** the self-service intake form and, most importantly, the idea that the system should *propose candidate matches* from a description rather than making the student scroll through everything. This is the direct conceptual ancestor of the AI Smart Match Assistant in Section 6\. **Where this project differs:** NotLost's matching is image-based. This project matches on written descriptions using vector embeddings and a language model, which suits a campus setting where students file reports from a phone with no photo of an item they no longer possess.

### **5.3 Chargerback — chain of custody and claim discipline**

Chargerback is a cloud-based lost-and-found platform used largely in hospitality and travel. Two things stand out for this project: it maintains a full chain of custody with reporting, and it embeds a self-report form directly into the partner's own website so guests can file at any hour.

**What this project borrows:** the chain-of-custody discipline — the activity log and the verification gate before release are the campus equivalent — and 24/7 self-service reporting. **Where this project differs:** Chargerback's business model centres on paid shipping and returns logistics, which is out of scope here. Campus items are collected in person.

### **5.4 Campus Facebook groups and class group chats — the incumbent**

The honest baseline is not a competitor product. It is the "UA\&P Lost and Found" style Facebook group and the class GC. These are the systems students actually use today, and they are worth studying because of what they do *right*: zero friction to post, everyone already has an account, and posts reach people fast.

**What this project borrows:** the low-friction posting flow — a student should be able to file a report in well under a minute. **Where this project differs:** a Facebook post cannot be searched reliably, has no status, no verification, no claim adjudication, and no record. An item is "claimed" when someone comments "akin yan" and the finder decides to believe them. Replacing that comment thread with a structured, verified, logged claim is the entire justification for this project.

**References**

- Crowdfind deployments: police.unl.edu/services/lost-and-found, police.txst.edu, parking.vcu.edu/lost--found, safety.uiowa.edu/lost-and-found  
- UNL adoption background: news.unl.edu/article/university-police-launch-new-lost-and-found-system  
- Virginia Tech adoption: collegiatetimes.com (Nov 6, 2016\)  
- NotLost for universities: notlost.com/improving-the-process-of-lost-and-found-management-at-university/  
- Chargerback: chargerback.com

## 6\. Emerging Technology Integration

### **6.1 Chosen topic**

**AI — Content Personalization with Machine Learning**, implemented through **Advanced API Integration**.

Specifically: an **AI Smart Match Assistant** that performs semantic matching between lost and found reports, using a two-stage pipeline — a **text embedding model** for candidate retrieval and a **large language model** for ranking and explanation — both accessed over OpenAI-compatible REST APIs from a Java servlet, so the provider is a configuration choice. No AI model runs inside Java or on our server (adviser rule): only remote APIs are used, and every call is rate-controlled (Section 6.5).

Three things distinguish this from a generic "call an AI API" integration:

1. **It is retrieval, not just generation.** Reports are converted to vectors and compared by cosine similarity. The machine-learning component does real work before any text is generated.  
2. **It is constrained.** The language model may only rank candidates the application itself retrieved. Any identifier it returns that was not in the input set is discarded.  
3. **It is measured.** Section 6.12 defines a seeded ground-truth dataset and reports precision, recall, and added latency. The feature is evaluated as an information-retrieval system, not demonstrated as a novelty.

### **6.2 Theoretical grounding**

**What makes this an emerging technology.** Halaweh (2013) defines emerging technology not as recently invented technology but as *the novel application of a technology in a context where it has a profound impact* — an established technology may qualify when applied to a new field. Vector semantics and transformer language models are not new in themselves; their application to campus property recovery, where the failure mode is a vocabulary mismatch between two ordinary people describing the same object, is.

**Assessed against Rotolo, Hicks and Martin's (2015) five attributes of an emerging technology:**

| Attribute | How semantic matching satisfies it |
| :---- | :---- |
| **Radical novelty** | Retrieval shifts from lexical matching (does the string appear?) to semantic matching (do these two descriptions denote the same object?). This is a change in what "search" means, not a faster version of the same operation. |
| **Relatively fast growth** | Embedding-based retrieval and retrieval-augmented generation moved from research to commodity infrastructure within roughly three years; every major model provider now ships a general-purpose embedding endpoint. |
| **Coherence** | Embeddings, vector similarity, and instruction-following language models are converging into a single recognised architecture — two-stage retrieve-then-rank — rather than remaining separate techniques. |
| **Prominent impact** | For this system the impact is decisive: without it, the two failure cases in Section 6.3 are unsolvable, and the platform offers no retrieval advantage over the Facebook group it is meant to replace. |
| **Uncertainty and ambiguity** | Outputs are probabilistic and not reproducible byte-for-byte; free-tier availability, model versioning, and data-handling terms are all outside the project's control. Section 6.9 states what this project does about each. |

**Technological lineage.** Keyword and Boolean retrieval (1960s–2000s) matches strings, and fails whenever two people choose different words for one object — the classic vocabulary problem in information retrieval. Statistical NLP and machine learning introduced learned representations of meaning. Distributed word representations, and later transformer-based sentence and document embeddings, made it possible to place a whole description in a vector space where distance approximates semantic similarity. Instruction-tuned large language models added the ability to *justify* a comparison in natural language. This project uses the last two stages together: embeddings decide *which* reports are plausibly about the same object; the language model decides *how confident* to be and *why*, in a sentence a student can read.

**Why two stages rather than one.** Sending every open report to a language model on every submission is architecturally naive: prompt size grows linearly with the database, cost and latency grow with it, and the model is asked to do retrieval — a task vector search does better, deterministically, and effectively for free. Retrieve-then-rank is the standard resolution of that trade-off and is the design adopted here.

### **6.3 The problem it solves**

Keyword search fails on lost-and-found data, and it fails in a specific, predictable way: **the person who lost an item and the person who found it never describe it the same way.**

| The student who lost it writes | The finder writes |
| :---- | :---- |
| "Casio scientific calculator" | "silver calculator with numbers on the back" |
| "blue tumbler" | "metal water bottle, dented, has a cat sticker" |
| "my dorm keys" | "three keys on a red lanyard" |
| "earphones" | "small white case, no earbuds inside" |

A LIKE '%keyword%' query returns nothing for any of these pairs. The item is in the database. The student is searching the database. They still do not find each other — and this is precisely the situation where the current Facebook-group approach also fails, so without semantic matching the system would offer no retrieval improvement at all over the incumbent.

An embedding model places "blue tumbler" and "metal water bottle, dented, has a cat sticker" close together in vector space because the descriptions denote the same kind of object. A language model then explains the match in a sentence. Neither is decorative. This is the one place in the system where SQL cannot get the right answer no matter how it is written.

### **6.4 Survey of smart search implementations**

Before choosing an architecture, the group surveyed how "smart search" is actually built today, from plain SQL up to managed AI search services. Each option is assessed on whether it solves the vocabulary-mismatch problem in Section 6.3 and whether it fits a JSP/Servlet + MySQL project with no paid services.

| Approach | How it works | Solves vocabulary mismatch? | Fit for this project |
| :---- | :---- | :---- | :---- |
| **SQL `LIKE '%term%'`** | Substring match | No. Measured Recall@3 of 12% on our dataset (Section 6.10) | Baseline only |
| **MySQL `FULLTEXT` / BM25** | Ranked keyword match with term weighting | Partly. Works when the two reports share any word; fails when they share none ("earphones" vs "small white case") | Keep as the board's normal search box |
| **Hosted search engines** (Algolia NeuralSearch, Meilisearch hybrid search, Typesense, Elastic `semantic_text`) | Keyword + vector search as a managed service or separate server | Yes | Adds a second data store to sync, and the semantic features of Algolia/Elastic are paid tiers. Overkill for a few hundred reports |
| **Vector databases** (pgvector, Qdrant, Chroma) | Store vectors, run approximate nearest-neighbour search | Yes | Built for millions of vectors. Our candidate set is in the hundreds, so a Java loop is enough and needs no extra server |
| **MySQL native `VECTOR`** (MySQL 9.x) | `VECTOR` column type | Partly | The type exists in Community, but the `DISTANCE()` function is available only on HeatWave/MySQL AI, not in Community or Commercial MySQL. **Not usable for us**, which is why cosine is computed in Java |
| **MariaDB 11.7+ vector search** | `VECTOR` type + `VEC_DISTANCE_COSINE()` in Community Server | Yes | A real free alternative if the team ever moves off MySQL. Noted, not adopted |
| **Text embeddings + cosine in the app** | Turn each report into a vector once, compare vectors in Java | **Yes**. Measured Recall@10 of 100% (Section 6.10) | **Adopted as Stage 1** |
| **Rerankers** (Cohere Rerank, Jina Reranker) | A model scores query–candidate pairs | Yes, and more precise than raw cosine | Free tiers are trial-only and non-commercial. An LLM does the same job and also writes the reason |
| **LLM ranking over a shortlist** (retrieve-then-rank / RAG-style) | Send top-N candidates to an LLM, get back ranked JSON | Yes, and it handles attribute contradictions such as colour | **Adopted as Stage 2** |
| **Multimodal image matching** (CLIP) | Embed photos and text into the same space | Yes, for photos | Out of scope (Section 8): an owner usually has no photo of what they lost |

**Existing AI lost-and-found implementations.** The two-stage design is consistent with what has already been tried in the field:

- *AI-Driven Lost and Found Management System for Institutions* (Strathmore University, 2025) uses OpenAI's CLIP to embed images and text of reports, computes similarity scores between them, and serves the model through FastAPI behind a Laravel app. It confirms that embedding similarity is the accepted core technique. ReClaim differs by being text-first, because the owner of a lost item rarely has a photo of it.
- *Siren Analytics* built an AI matching proof of concept for a police agency handling over 10,000 lost-and-found reports a month. It combines similarity matching with automatic image captioning and classification, and reports a 95% reduction in matching time against the manual process. It shows that the feature pays off as volume grows.
- *NotLost* (Section 5.2) proposes candidate matches from an enquiry form. This is the same user-facing pattern as ReClaim's "Possible matches" panel.

**Conclusion of the survey.** No single technique is enough. Keyword search misses reports that share no words. Embeddings find the right *kind* of object but are weak on attributes: in our test they ranked a *pink* tumbler above the *blue* one the student lost (Section 6.10). An LLM reads attributes well, but sending it the whole database is slow and expensive. The adopted design pairs each technique with the job it does best: embeddings for recall, the LLM for precision and the explanation, and FULLTEXT for the ordinary search box.

### **6.5 Survey of AI API services**

All of the services below were checked for (a) a free tier with no credit card, (b) whether they offer embeddings, chat, or both, (c) what they do with free-tier data, and (d) whether they speak the **OpenAI-compatible REST format**. Point (d) matters most for an implementation that "actually works": one Java client then talks to every provider, and switching is a change in the properties file.

| Service | Embeddings | Chat / ranking | Free tier, no card | Free-tier data used for training | OpenAI-compatible |
| :---- | :---- | :---- | :---- | :---- | :---- |
| **Google Gemini API** | `gemini-embedding-001` (text, supported until May 2028), `gemini-embedding-2` | Gemini 3.x Flash / Flash-Lite | Yes. Limits are now set per project in AI Studio and are no longer published as fixed numbers | **Yes** | Yes (`/v1beta/openai/`) |
| **Groq** | No | Llama 3.3 70B, Llama 3.1 8B, GPT-OSS | Yes, about 30 RPM / 1,000 requests a day | No | Yes |
| **Cerebras** | No | Open-weight models | Yes, about 1M tokens/day | No | Yes |
| **OpenRouter (free models)** | No | Rotating free model pool | Yes, but only 50 requests a day without a top-up | No | Yes |
| **GitHub Models** | Some | GPT-class and open models | Yes, 150–1,000 requests a day | No | Yes |
| **Cohere** | Embed v3/v4 | Command, **Rerank** | Trial key only, about 1,000 calls a month, non-commercial | No | Partial |
| **Jina AI** | jina-embeddings | Reranker | 10M-token one-time trial, non-commercial | — | No |
| **Mistral** | `mistral-embed` | Mistral models | Experiment tier | **Yes (opt-in required)** | Partial |
| ~~Ollama (local)~~ | `nomic-embed-text` and others | Llama, Qwen, Gemma | Runs on a laptop | Never leaves the machine | Yes (`/v1/`) |
| ~~LangChain4j in-process ONNX~~ | `all-MiniLM-L6-v2` inside the JVM | — | No network at all | Never leaves the server | n/a (Java library) |

The last two rows were surveyed and then **ruled out**: the adviser's rule is that no AI model may run inside Java or on our server, because the server has no capacity for one. They remain here only to show what was considered.

Rate limits are taken from provider documentation and comparison sources in October 2026. They change often and must be re-checked in each console before the defence.

**Selected configuration.**

| Role | Primary | Fallback |
| :---- | :---- | :---- |
| Stage 0 embedding | Gemini `gemini-embedding-001` at 768 dimensions | none (see below) |
| Stage 2 ranking | Gemini Flash-Lite (current free model in AI Studio) | none: since 2026-11-29 both models share one provider address and key |

There is **no AI offline fallback**. When the API key is missing, invalid or out of quota, Smart Match is simply off: filing, searching (FULLTEXT) and claiming work as before and the match panel is hidden. If only ranking fails, the panel shows similarity-only suggestions. Embedding providers are **not** mixed at runtime. Vectors from different models cannot be compared, so changing the embedding provider means re-embedding every report. This is cheap (one call per report) and is why `embedding_model` is stored per row. Ranking fallbacks *can* switch per request, because Stage 2 only receives text.

**Controlling the calls.** The adviser warned that free-tier limits are hit quickly unless calls are controlled, so one class, `AiGovernor`, sits in front of every outbound request (embedding and ranking share it): at most one call per `call.delay.ms` (default 4 s) across all threads; a hard `daily.cap` (default 200), past which calls are refused locally with no request made; a cool-down after a 429 or 503 for the `Retry-After` (default 60 s); one background worker with a queue of 50 (a full queue drops the job and staff can press "Find matches again"); no embedding call when the report's text hash is unchanged; and no ranking call when there are no candidates. A refused call takes the same path as a failed one, so it is never an error to the user. These rules are tested against a fake server (Final criteria F2 to F7).

### **6.6 How it works**

**Stage 0 — Embedding on write.** When a report is created or its description is edited, `Report.canonicalText()` builds one string: `"<name>. <description>. Category: <category>. Location: <location>."` This method is the **only** place text leaves the server, and the `Report` object it is built from has no name, email, or student-number fields. The PII boundary is a type, not a convention. The string is sent to the `/embeddings` endpoint, and the returned vector (768 floats) is normalised to unit length and stored on the row as JSON. Including location improved Recall@3 from 85% to 92% in testing.

**Stage 1 — Retrieval (no API call).** SQL selects open reports of the *opposite* type within a date window (default ±30 days). **Category is not used as a hard SQL filter.** Testing showed that owners and finders put the same object in different categories ("earphones" filed as *Electronics*, the empty case filed as *Accessories*; a rosary filed as *Accessories* vs *Jewelry*), and a hard filter dropped those true pairs completely (Stage 1 recall fell from 100% to 93%). Category stays inside the embedded text, where it acts as a soft signal. Java computes cosine similarity against each candidate's stored vector and keeps the top 10.

**Stage 2 — Ranking and explanation (one API call).** The new report and its 10 candidates go to the LLM through `/chat/completions` at temperature 0. The system prompt tells the model that a **contradiction in a concrete attribute (colour, brand, size, material, count) is evidence against a match**, but vague wording is not. This rule targets the exact weakness measured in Stage 1: embeddings place "blue tumbler" next to "pink tumbler". The model must return only `{"matches":[{"item_id","confidence","reason"}]}`.

**Validation.** The response is parsed tolerantly: code fences are stripped, and both `{"matches":[…]}` and a bare array are accepted. Then any `item_id` not in the shortlist is discarded, duplicates are dropped, confidence is clamped to 0–100, and anything below 60 is removed. Reasons are truncated to 255 characters to fit the column.

**Bidirectional persistence.** Each surviving suggestion is written twice, once on each report, using `INSERT … ON DUPLICATE KEY UPDATE` against the `uq_pair` constraint. A lost report filed on Monday therefore learns about a found report filed on Friday.

**Why a similarity threshold alone does not work.** In testing, true pairs scored a cosine between 0.45 and 0.79 (median 0.64). Non-matching reports had a median of 0.26, but the highest non-match scored **0.85**, higher than any true pair. No cosine cut-off separates the two groups. This is the measured reason Stage 2 exists, and why the similarity-only fallback shows only the top 3 and labels them "possible, unranked".

**Sequence**

```
Student submits report
        │
        ▼
ReportServlet ──▶ MySQL: INSERT item_report            (report is saved FIRST; AI never blocks it)
        │
        ▼
MatchService.tryEmbed ──▶ POST {provider}/embeddings ──▶ 768-d vector   [timeout 8 s; on failure → NULL]
        │
        ▼
MySQL: UPDATE item_reports SET embedding = ?, embedding_model = ?
        │
        ▼
MySQL: SELECT open reports, opposite type, ±30 days, same embedding_model
        │
        ├──▶ cosine similarity in Java ──▶ top-10 shortlist          [no network]
        ▼
POST {provider}/chat/completions (source + 10 candidates) ──▶ JSON   [timeout 8 s; 429/5xx/garbage → similarity-only]
        │
        ▼
Parse · drop ids not in shortlist · dedupe · clamp · drop confidence < 60
        │
        ▼
MySQL: INSERT match_suggestions (both directions, idempotent on uq_pair)
        │
        ▼
JSP + JSTL renders "Possible matches" panel
```

**Running it off the request thread.** The two API calls add a few seconds. To keep "submit report" instant, the servlet saves the report, redirects, and hands matching to a small `ExecutorService` started in a `ServletContextListener`. The match panel then loads its rows with `fetch()` from a `MatchServlet` that returns JSON. If matching has not finished yet, the panel shows "Looking for matches…" and polls once.

**Failure isolation.** Every failure path below is covered by an automated test that already passes (Section 6.10):

| Failure | Behaviour |
| :---- | :---- |
| Embedding API down / times out | Report saved with `embedding = NULL`, re-embedded on next edit or by a staff "retry" button. Panel hidden |
| LLM times out, returns HTTP 429, or returns prose instead of JSON | Top-3 similarity-only suggestions stored with `confidence = NULL`, labelled as unranked |
| LLM returns an `item_id` it was never given | That entry is discarded and logged; real entries are kept |
| LLM returns only low-confidence matches | No suggestions shown |
| Both APIs down | No panel; reporting, searching, claiming, verifying, and resolving are unaffected |

### **6.7 Supporting database schema**

\-- Vector stored as a JSON array of floats. MySQL 8 has no native vector type,

\-- and none is needed: similarity is computed in Java over a candidate set that

\-- SQL has already narrowed by category and date.

ALTER TABLE item\_reports

  ADD COLUMN embedding      JSON     NULL,

  ADD COLUMN embedded\_at    DATETIME NULL,

  ADD COLUMN embedding\_model VARCHAR(64) NULL;

CREATE TABLE match\_suggestions (

  suggestion\_id   INT AUTO\_INCREMENT PRIMARY KEY,

  source\_item\_id  INT NOT NULL,

  matched\_item\_id INT NOT NULL,

  similarity      DECIMAL(5,4) NOT NULL,   \-- Stage 1: cosine similarity

  confidence      INT NULL,                \-- Stage 2: model score, NULL if LLM unavailable

  reason          VARCHAR(255) NULL,

  date\_generated  DATETIME DEFAULT CURRENT\_TIMESTAMP,

  CONSTRAINT uq\_pair UNIQUE (source\_item\_id, matched\_item\_id),

  FOREIGN KEY (source\_item\_id)  REFERENCES item\_reports(item\_id) ON DELETE CASCADE,

  FOREIGN KEY (matched\_item\_id) REFERENCES item\_reports(item\_id) ON DELETE CASCADE

);

Three deliberate choices: the **UNIQUE constraint on the pair** makes re-running match generation idempotent rather than duplicating rows; **confidence and reason are nullable** so a suggestion can exist on similarity alone when the language model is unreachable; and **embedding\_model is recorded** so that a provider change does not silently mix incomparable vectors in one table.

### **6.8 Boundaries — what the AI does not do**

These constraints are part of the design, not caveats.

- **The AI never decides ownership.** It ranks candidates. A human staff member approves every claim, and approval still requires physical verification.  
- **The AI never auto-approves, auto-rejects, or auto-releases an item.** No AI output changes an item's status.  
- **The AI never sees personal data.** Only item attributes — name, description, category, location, date — are sent. Never names, emails, student numbers, or contact details. This is enforced at the point the canonical string is built, not left to convention. See Section 6.9 for why this matters specifically on a free-tier API.  
- **The AI never evaluates a claim.** Claim adjudication compares a claimant's private ownership detail against the finder's description, and that is a human judgement about honesty, not a semantic similarity problem.  
- **The system degrades gracefully.** Every model call is wrapped, timed out, and logged. Reporting, searching, claiming, verifying, and resolving all continue to work when the APIs do not. The AI is an enhancement layer, never a dependency.  
- **Suggestions are advisory and labelled as such** in the interface.

### **6.9 Cost, availability, and data handling**

The entire stack is free to build, run, and demonstrate. No component requires a paid subscription, a credit card, or a trial that expires during the semester.

| Component | Provider | Cost |
| :---- | :---- | :---- |
| Application server | Apache Tomcat 9 | Free, open source |
| Database | MySQL Community 8.x | Free, open source |
| IDE | Apache NetBeans | Free, open source |
| Front end | Bootstrap 5 | Free, open source |
| JSON parsing | Gson | Free, open source |
| Embedding model | `gemini-embedding-001` via Gemini API (OpenAI-compatible endpoint) | Free tier |
| Language model | Gemini Flash-Lite (whichever 3.x Flash-Lite AI Studio lists as free for the project) | Free tier |
| Offline fallback | None for AI (no model may run on our server). The non-AI path is FULLTEXT search with the match panel hidden | n/a |

**Correction to the earlier draft.** The first version of this proposal quoted fixed free-tier figures ("15 RPM, 1,500 requests/day") and named `gemini-2.5-flash`. Both are now out of date. Google no longer publishes fixed free-tier numbers: limits are shown per project in AI Studio and may change. Gemini 2.5 models are also limited to accounts that already used them, and Google recommends 3.5 Flash-Lite or 3.8 Flash for new projects. The proposal therefore (1) names model *families* and sets the exact model ID in the properties file, (2) records the project's actual limits from AI Studio in the defence slides, and (3) does not depend on any one provider's quota.

**Quota arithmetic.** One report submission costs two API calls: one embedding and one ranking. A campus would file a few dozen reports a day. The evaluation in Section 6.12 costs about 180 calls in total (120 embeddings and 60 rankings), spaced by `AiGovernor` to about 15 per minute (`call.delay.ms` = 4000) and capped at 200 a day, which is sized to fit the evaluation. Even at the low end of current free-tier allowances, this fits within a day. If the provider returns HTTP 429 or 503, the governor pauses every call for the `Retry-After` and suggestions fall back to similarity-only until it ends. (Moving ranking alone to another provider such as Groq is no longer possible: since 2026-11-29 both models share one provider address and key.)

**Data handling.** Gemini's free tier may use submitted content to improve Google's products. Groq, Cerebras, and OpenRouter state that they do not train on free-tier input. This is why the PII boundary is enforced by the type system (Section 6.6, Stage 0): nothing that leaves the server identifies a student. Because only item attributes are ever sent, a school objection to Google's terms is answered by that boundary, and moving ranking to Groq is a properties-file change.

**Secrets.** The API key lives in `smartmatch.properties` outside the web root (for example `$CATALINA_BASE/conf/`), is loaded once in a `ServletContextListener`, and is listed in `.gitignore`. A committed `smartmatch.properties.example` shows the format without real keys.

### **6.10 Proof of concept — already built and measured**

In response to the 5.2 feedback, the group built the Smart Match pipeline as a standalone proof of concept before building any UI, to show the technology works. It lives in `smartmatch-poc/`. The Java classes are the same ones that go into the NetBeans web application; the Stage 1 benchmark was first run as a script and was then ported to Java (`LiveEval`, run from the command line), so the delivered system is entirely Java. (An in-browser version on `/admin/smartmatch` was used for the 2026-11-09 clean run below; it was removed on 2026-11-29 to keep the app simple, and `LiveEval` runs the same loop.)

**A. Seeded dataset.** There are 30 lost/found pairs written in deliberately mismatched vocabulary (for example *"my airpods, I think I left them in the shuttle"* vs *"small white case, no earbuds inside"*), including three Taglish reports (*"nawala yung susi ng locker ko…"*). There are also 60 distractors, many of them **hard negatives** in the same category: other calculators, other tumblers, other keys, a second rosary. That makes 120 reports and 60 queries (each half of every pair is used as a query), with 60 candidates per query.

**B. Stage 1 retrieval results** (benchmark with a local model, `all-MiniLM-L6-v2`, **for comparison only**: the app does not ship it, because no model may run on our server. These numbers are replaced by Gemini numbers from `LiveEval` in D below once it has run):

| Method | Recall@1 | Recall@3 | Recall@10 | MRR |
| :---- | :---- | :---- | :---- | :---- |
| SQL `LIKE '%name%'` (current baseline) | 10% | 12% | 12% | 0.11 |
| Keyword any-word overlap | 47% | 70% | 80% | 0.59 |
| BM25 (≈ MySQL FULLTEXT) | 35% | 77% | 93% | 0.57 |
| **Embeddings (cosine)** | **53%** | **85%** | **100%** | **0.71** |
| **Embeddings + location in text** | **53%** | **92%** | **100%** | **0.72** |
| Embeddings + hard SQL category filter | 53% | 83% | 93% | 0.69 |
| Hybrid BM25 + embeddings (RRF) | 48% | 87% | 93% | 0.67 |

**What the numbers decided:**

1. **Embeddings are the right Stage 1.** They are the only method that put every true pair in the top 10 (the Stage 1 target in Section 6.12 is ≥ 90%). `LIKE` finds only 12%, which confirms the problem in Section 6.3 with data instead of an argument.
2. **Category becomes a soft signal, not a SQL filter.** The hard filter lost the earphones and rosary pairs.
3. **Location is included in the embedded text** (Recall@3 rose from 85% to 92%).
4. **Hybrid search was tested and rejected for now.** Adding BM25 brought back keyword-only false positives ("charger" → "USB-C cable") and lowered Recall@10.
5. **Stage 2 is justified by measurement.** Recall@1 is only 53%. Many of the misses are attribute errors: *pink* tumbler ranked above *blue*, *white* power bank above *black*, *Honda* key above *Toyota*, *silver* rosary above *wooden*. These are exactly the contradictions the Stage 2 prompt tells the LLM to catch.
6. **A raw similarity cut-off is not usable.** The highest non-match (0.85) scored higher than the best true pair (0.79).

Local embedding took about 7 ms per report on CPU (batched), with no network.

**C. Failure handling — automated test, 10/10 passing.** `FailureSelfTest.java` starts a fake OpenAI-compatible server on localhost and replays the bad responses real APIs produce, running them through the real `MatchService`:

| Test | Result |
| :---- | :---- |
| Valid JSON → suggestion stored with confidence | PASS |
| Hallucinated `item_id 999` → discarded, real match kept | PASS |
| Response wrapped in ```` ```json ```` fences → still parsed | PASS |
| Confidence < 60 → filtered | PASS |
| Prose instead of JSON → similarity-only fallback | PASS |
| 3-second response vs 1-second timeout → fallback in ~1.0 s | PASS |
| HTTP 429 rate limit → similarity-only fallback | PASS |
| Embedding API returns 503 → report still saveable, vector NULL | PASS |
| NULL vector → no suggestions, no exception | PASS |
| Reciprocal rows generated for both reports | PASS |

**D. Live end-to-end run.** `LiveEval.java` runs the full Stage 0 → 1 → 2 pipeline against a real provider using the same dataset, and prints Stage 1 Recall@10, end-to-end Recall@3, precision above threshold, and p95 latency. It needs only a free Gemini key in `smartmatch.properties`. It was run twice on 2026-11-09 with the group's own free Gemini key (`gemini-embedding-001` at 768 dimensions, the ranking model from `smartmatch.properties`).

- **Stage 1 Recall@10: 100%** in both runs, so the live embedding model matches the local-model benchmark in B.
- **Ranker precision: 100%** on the suggestions it produced (16 shown in run 1; 19 AI-ranked in run 2, all correct).
- In both of those runs the free tier throttled the key part-way through (a 429, then silent failures and 8 s timeouts), so 34 to 40 of the 60 queries fell back to similarity-only ranking and their Recall@3 and latency describe the rate limit, not the model.
- **Clean run, 2026-11-09 (evening), from `/admin/smartmatch`** (same `EvalRunner` code as `LiveEval`; the in-browser run was removed on 2026-11-29 and the loop now lives in `LiveEval`), `call.delay.ms` = 6000 (10 calls a minute, under the ranking model's 15) and `timeout.ms` = 20000. All 60 queries completed, 180 calls, no 429 or 503, and **0 queries fell back** to similarity-only ranking. Stage 1 Recall@10 **100%**; end-to-end Recall@3 **78.3% (47 of 60), below the 90% target**; precision **100% (47 of 47 suggestions at confidence 60 or more)**. One distractor (sample report 96) got no embedding because of a one-off network error, so it was not a candidate in that run: one decoy fewer out of about 60.
- **Latency from that run is not valid.** The page reported 5,997 ms median and 6,496 ms p95, but the timer also counted the wait for the call governor's 6 s slot, so those numbers show our own spacing, not the provider. Single ranking calls took 0.9 to 1.6 s in the earlier runs. A corrected measurement, timing only the provider call, is still to do.

### **6.11 Demonstration plan**

1. File a lost report worded one way ("Casio scientific calculator, silver").
2. Show that the normal search box returns nothing for it against a found report worded differently ("silver calculator, name in marker on the back").
3. Show the two-stage pipeline: the cosine score that retrieved the candidate, then the Smart Match panel with the LLM's confidence and one-line reason.
4. Show the attribute check: a *pink* tumbler that Stage 1 ranked first is dropped or scored low by Stage 2 because the owner said *blue*.
5. Show bidirectionality: open the *earlier* report and confirm the reciprocal suggestion appeared there.
6. Run `FailureSelfTest` live (about 5 seconds), covering hallucinated IDs, timeouts, 429s, and malformed JSON.
7. File the claim from the suggestion, verify the item as staff, approve it, and show the item flip to Claimed with the activity log written.
8. Open `/admin/smartmatch` to show the calls used today, the daily cap and the queue.

### **6.12 Evaluation**

The feature is assessed as an information-retrieval system against the seeded dataset in Section 6.10. It will be expanded to about 60 pairs by collecting real wording from classmates: half the class describes an object, and the other half describes the same object as a finder.

| Metric | Definition | Target | Measured so far |
| :---- | :---- | :---- | :---- |
| **Stage 1 Recall@10** | True pairs that survive the embedding shortlist; an upper bound on end-to-end recall | ≥ 90% | **100%** (live `gemini-embedding-001`@768, `LiveEval`, 2026-11-09; the MiniLM local benchmark also gave 100%) |
| **End-to-end Recall@3** | True pair appears in the top three suggestions after Stage 2 | ≥ 90% | **78.3% (47/60): target missed** (clean live run, 2026-11-09, no fallbacks; Stage 1 alone: 92%) |
| **Precision** | Of suggestions shown above the confidence threshold, how many are genuine | ≥ 70% | **100%** (47 of 47 shown, clean live run, 2026-11-09) |
| **Added latency** | Time for both API calls, measured off the request thread | < 5 s p95 | Not yet valid: the 2026-11-09 clean run's timer included the governor's 6 s spacing (p95 6.5 s is the spacing). Single calls 0.9 to 1.6 s. |
| **Failure behaviour** | Timeout, 429, malformed JSON, hallucinated IDs, embedding outage | All handled | **10/10 tests pass** |

Measuring Stage 1 separately keeps a poor result diagnosable. If end-to-end recall is low but Stage 1 recall is high, the prompt or threshold is at fault. If Stage 1 recall is low, the candidate filter or embedding text is at fault. The confidence threshold of 60 is a starting value and will be tuned on this dataset, with the precision–recall trade-off reported.


**References for Sections 6.4–6.9** (accessed October 2026)

- Gemini API: embeddings (ai.google.dev/gemini-api/docs/embeddings), OpenAI compatibility (ai.google.dev/gemini-api/docs/openai), rate limits (ai.google.dev/gemini-api/docs/rate-limits), deprecations (ai.google.dev/gemini-api/docs/deprecations)
- Groq production models: console.groq.com/docs/models
- Free LLM API comparison (Groq, Cerebras, OpenRouter, GitHub Models, Mistral, Cohere, Gemini): openrouter.ai/blog/tutorials/free-llm-apis-compared
- Cohere and Jina free plans: costbench.com/software/embedding-apis/
- MySQL 9.7 vector functions (DISTANCE() limited to HeatWave/MySQL AI): dev.mysql.com/doc/refman/9.7/en/vector-functions.html
- MariaDB vector search: mariadb.com/docs/server/reference/sql-structure/vectors/vector-overview
- LangChain4j in-process all-MiniLM-L6-v2: docs.langchain4j.dev (surveyed and ruled out; no model may run on our server)
- Strathmore University, *AI-Driven Lost and Found Management System for Institutions* (2025): su-plus.strathmore.edu
- Siren Analytics, *Accelerating lost and found operations using AI*: sirenanalytics.com

## 7\. Technology Stack

| Layer | Technology |
| :---- | :---- |
| Markup and styling | HTML5, CSS3, Bootstrap 5 |
| Client-side interactivity | JavaScript (fetch for the match panel) |
| Presentation | JSP with **JSTL 1.2 and Expression Language — no scriptlets** |
| Application logic | Java Servlets (Servlet 4.0, Jakarta EE 8 Web profile) |
| Data access | JDBC with prepared statements, DAO classes |
| Database | MySQL 8+, reached through a Tomcat connection pool (`jdbc/reclaim`) declared inside the WAR; the pool sets MySQL's session time zone to +08:00 (Manila) |
| Server | Apache Tomcat 9 (on JDK 21) |
| IDE | Apache NetBeans |
| Emerging tech | Embeddings + LLM over OpenAI-compatible REST (Gemini; remote only, no model on our server), called server-side via java.net.http.HttpClient through a rate-controlling `AiGovernor`, JSON parsed with Gson; matching runs on one background worker with a bounded queue |

**Separation of concerns.** All Java logic lives in servlets and service classes. JSPs contain only JSTL tags and EL expressions — no scriptlets, no embedded Java, no business logic in the presentation layer. API calls originate exclusively from the servlet layer; the browser never contacts a model provider.

**Secrets.** The API key is read from a properties file outside the web root and is never present in JSP, JavaScript, the WAR's public directories, or version control.

**Installation.** The app is delivered as two files, `ReClaim.war` and `db/install.sql`. Nothing is set up in Tomcat and no script is run. Step 1: import `install.sql` once with the MySQL root login (or the school server's admin login). It creates the `reclaim` database, a login `reclaim_app` that is limited to that database and can read and write rows but not change tables, the tables, and three demo accounts (one student, one staff, one admin). Step 2: deploy the WAR to Tomcat 9 (from NetBeans, or by copying it into `webapps`) and open `/ReClaim/`. It needs JDK 17 or newer, Tomcat 9 and MySQL 8 or newer on the same machine as Tomcat. The connection pool and the MySQL driver are inside the WAR. The `reclaim_app` password is committed with the project on purpose, with the owner's approval, so the WAR works as delivered; its limited rights are what bound the risk. This is the database login only: the Gemini API key stays outside the WAR as described above. If the database cannot be reached, the visitor sees the "unavailable" page and Tomcat's log records the cause (look in `catalina.<date>.log`).

**Second way to host it: OpenShift (course bonus).** ReClaim can also be hosted on the free Red Hat OpenShift Developer Sandbox, which gives it a public https address that can be opened from outside the campus. OpenShift builds the site from the `Dockerfile` in the Git repository, so there is no WAR to upload, and MySQL runs in the Sandbox with its tables loaded from `db/schema.sql` and `db/seed.sql`. The database address and login come from environment variables (`DB_HOST`, `DB_USER`, `DB_PASSWORD`, and optionally `DB_PORT` and `DB_NAME`) that OpenShift fills in from its MySQL secret, and the Gemini key is the single optional variable `GEMINI_API_KEY`, so no secret is kept in the code, the image or the log. The Sandbox is deleted after 30 days and its pods can be switched off, so it is a place to demonstrate the site and not a production host; the project's `docs/openshift-setup.md` gives the steps, and the site was tried there on 2026-11-30 with login over https and Smart Match working.

## 8\. Scope and Limitations

**Included:** registration and login, role-based access control, lost and found reporting, search and filtering, item status lifecycle, claim submission and adjudication, staff verification, account administration, activity logging, and AI-assisted semantic match suggestions with a documented evaluation.

**Excluded:** online payments, delivery or shipping, GPS tracking, real-time chat, native mobile applications, facial recognition, external social-media integration, email/SMS notification services, automated identity verification, and image-based matching.

The system covers items lost and found within campus grounds only.

## 9\. Expected Output

A deployable Java web application, developed in Apache NetBeans as an Ant web project, delivered as `ReClaim.war` plus one SQL file (`db/install.sql`), and running on Apache Tomcat 9 against a MySQL database, that demonstrates:

- CRUD operations across five entities, exercised by three distinct roles  
- Server-enforced role-based access control and session management  
- A complete, auditable transaction lifecycle: **report → search → claim → verify → resolve**  
- A two-stage semantic retrieval pipeline integrating an external AI service as a functioning, gracefully-degrading feature that solves a real limitation of the system's own search — with measured precision, recall, and latency (Stage 1 and failure handling already measured, Section 6.10)

The accompanying prototype already demonstrates the interface, the role separation, and the full transaction flow, and serves as the reference specification for implementation.  
