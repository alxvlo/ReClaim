# ReClaim — 10-Minute Presentation Guide (Milestone 1)

> **Milestone 1 snapshot.** The storage answers below are superseded: since Milestone 2 all reports live in MySQL and every user sees the same board. See `docs/milestone-2.md`.

Draft, 2026-10-12. Written for presenters who are comfortable with the *idea* of the project but not with the code. Nothing here requires you to read Java aloud. Every technical point comes with a plain-language version you can say as-is, and a "if asked" line for when someone digs deeper.

Assumptions to confirm: three presenters (A, B, C), a live demo on a laptop with Tomcat already running, and a mixed audience (instructor plus classmates). If you are two or four people, merge or split the segments; the time budget stays the same.

## The one sentence everyone must be able to say

"ReClaim is a campus lost-and-found website where a student reports an item they lost or found, and anyone signed in can search the board to match it."

If a presenter forgets everything else, they say that sentence and move on.

## Time budget

| # | Segment | Time | Who | Goal |
| :-- | :-- | :-- | :-- | :-- |
| 1 | Problem and what we built | 1:30 | A | Audience knows why this exists and what Milestone 1 covers |
| 2 | How it is put together | 2:00 | B | Audience can picture the pieces and how a request travels |
| 3 | Live demo | 3:30 | C (A or B drives the narration) | Audience sees register → report → search → view work |
| 4 | Technical decisions and safety | 1:30 | B | Audience trusts the design choices, including the honest limits |
| 5 | What is next and close | 1:30 | A | Audience knows Milestone 2 and the final plan |

Total 10:00. Rehearse once with a timer; segment 3 is the one that overruns, so cut a demo step before you cut anything else (see "If you are running late").

## Segment 1 — Problem and what we built (A, 1:30)

Say, in your own words:

- On campus, lost items go to a guard desk, a group chat, or nowhere. There is no single place to look, and no record of who got what back.
- ReClaim is that single place. The full idea is *report → search → claim → verify → resolve*, with three kinds of user: Student, Staff, Admin.
- Milestone 1 is the first slice, on purpose small: **register, log in, file a lost or found report, search the board, open an item.** Claims, staff and admin tools come in Milestone 2 and the final.
- It is built the way the course asked: JSP pages and Servlets running on Tomcat, with sessions and cookies as storage instead of a database for now.

Plain-language gloss for "JSP and Servlets": *the JSP is the page the user sees; the Servlet is the code that decides what page to show and what to save.*

## Segment 2 — How it is put together (B, 2:00)

Show one slide: the picture below, drawn as boxes and arrows. This is the only architecture slide you need.

```
Browser  →  Filter (gatekeeper)  →  Servlet (decides)  →  DAO (stores/finds data)
                                          │
                                          └──→  JSP (the page that comes back)
```

Walk left to right, one sentence each:

1. **Browser** sends a request, for example "show me the board".
2. **Filter** is the security guard at the door. Anything under `/app/` needs you to be logged in; if you are not, you are sent to the login page. (`AuthFilter`)
3. **Servlet** is the manager. It reads what you asked for, asks the DAO for data, and picks the page to show. (`BoardServlet`, `LoginServlet`, and so on: six in total.)
4. **DAO** is the filing clerk. It is the only code that touches stored data: save a report, find a report, find a user. (`ItemReportDAO`, `UserDAO`)
5. **JSP** is the page template that turns the data into HTML. The pages sit in a protected folder, so you cannot type their address directly; you can only reach them through a servlet.

The name for this arrangement is **MVC** (Model, View, Controller): the models are the data shapes (an item report, a user), the views are the JSPs, the controllers are the servlets. Say the term once, then use the plain words.

The point to land: *because the DAO is the only part that knows where data lives, Milestone 2 can swap in a real MySQL database by changing the DAO and leaving the servlets and pages alone.*

If asked: "Why no service layer?" — Milestone 1 has no business rules beyond checking the form, so a service would be an empty middle step. It arrives in Milestone 2 when claims bring real rules.

## Segment 3 — Live demo (C, 3:30)

Before you present: Tomcat running, app open at `http://localhost:8080/ReClaim/`, browser on the login page, zoom the browser to 125% so the back row can read it. Have the demo login ready: `student@reclaim.test` / `password123`. Use a fresh registration email you have not used before (for example `presenter1@reclaim.test`).

Narrate what is happening, not what you are clicking. Each step has the sentence to say.

| Step | Do | Say | ~Time |
| :-- | :-- | :-- | :-- |
| 1 | Open the site address while logged out | "We typed the board address but landed on login. That is the gatekeeper sending us away because we are not signed in." | 0:20 |
| 2 | Register a new account | "A new user signs up. Rules are checked here: valid email, names filled in, password at least 8 characters." Submit a bad form first (short password) to show the error list, then fix it. | 0:50 |
| 3 | Land on the board | "We are in. Top right shows who is signed in and their role. The green message is a one-time confirmation." Point at the four sample reports. | 0:20 |
| 4 | File a report | Click Report an item. "Lost or found, what it is, a description, where, and when." Submit. | 0:50 |
| 5 | Item page opens | "We were sent to the new item page with 'Report filed'. Note it shows 'Reported by' with a short name only, so we do not publish full names." | 0:20 |
| 6 | Search the board | Type a word from the new item, then switch the Lost/Found filter. "Search covers the name, the description and the location." | 0:30 |
| 7 | Log out | "Logging out sends us back to login with a confirmation." | 0:10 |

Two optional moments if time allows (cut them first if not):

- Submit the same report twice: the second is refused as "already filed". Say: "The app stops accidental double posts."
- Press the browser's refresh after filing a report. Nothing is filed twice. Say: "After every form submit the server redirects, so refreshing is safe."

**Backup if the demo breaks:** take screenshots of steps 2, 3, 4 and 6 beforehand and put them in the slide deck. If Tomcat will not start or the page errors, say "let us show you the recorded screens" and carry on. Do not debug live.

## Segment 4 — Technical decisions and safety (B, 1:30)

Pick three, say each in two sentences, and stop. They are ordered so the first is the most impressive to a non-technical audience.

1. **Passwords are never stored as typed.** "We store a scrambled version, produced by a slow, salted method called PBKDF2, so even we cannot read anyone's password. 'Salted' means two people with the same password get different scrambles." (`Passwords.java`, built into Java, no extra library.)
2. **User text cannot attack other users.** "Anything a user types is shown as plain text, not run as code. We tested it by typing a script tag into a report: it appears on the page as text and does nothing." (Acceptance check 10.)
3. **Storage follows the instructor's rule.** "Data is kept per browser session and in cookies, never in one shared place on the server. That came from instructor feedback: shared server memory is not where data belongs. The cost is that each browser sees only its own reports plus four sample ones."

Say the honest limits in one breath, because owning them reads as maturity, not weakness: "Reports disappear when the session ends after 30 minutes idle, and a second browser cannot see them. That is a known limit of using sessions and cookies, and it ends when MySQL arrives in Milestone 2."

If you have a spare ten seconds: the project is checked by a script of 29 acceptance checks written before the code, covering login, validation, search, the script-tag test and the cookie handling. Do not read the checks out. The sentence is enough: "Our requirements were written as checks before we built, and the script runs them against the live site."

Be careful here: only say the script passes if someone has run it against the deployed app this week. If nobody has, say "we wrote 29 checks" and not "all 29 pass".

## Segment 5 — What is next and close (A, 1:30)

- **Milestone 2:** a real MySQL database, so reports are shared between everyone; the claim flow (someone says "that is mine" and proves it); Staff who review claims; Admins who manage users. Instructor requests already on the list: a claim button on the item page, suspend users, record a reason when anything is deleted, pagination and sorting on admin tables.
- **Final:** an AI "Smart Match" that suggests likely matches between lost and found reports, using only item descriptions and never personal data.
- Close with the one sentence from the top, then "Questions?"

## Plain-language glossary (keep on a cue card)

| Term | Say it as |
| :-- | :-- |
| Servlet | Code that receives a request and decides what happens |
| JSP | The page template the user sees |
| Filter | A gatekeeper every request passes through first |
| DAO | The one piece of code allowed to read and write data |
| Session | The server's short-term memory of one browser, expires after 30 minutes idle |
| Cookie | A small note the browser keeps and sends back each time |
| Tomcat | The program that runs the website on a computer |
| WAR file | The packaged website, one file, ready to drop onto Tomcat |
| PBKDF2 | A deliberately slow way of scrambling passwords |
| Validation | Checking the form before accepting it |
| Redirect after submit | After a form is saved, the server sends you to a fresh page so refresh cannot repeat the action |

## Likely questions and safe answers

**Why does a different browser not see my report?** Because storage is per browser session, as the assignment allows and the instructor asked. Milestone 2 moves reports into MySQL so everyone sees the same board.

**Is the password in the cookie safe?** The cookie holds only the scrambled password, not the real one, and it is marked HttpOnly, so page scripts cannot read it. It lacks the Secure setting because we run on plain localhost. It goes away with the database.

**Can a student make themselves an admin?** No. Every self-registered account is a Student, and the cookie has no role field at all, so there is nothing to tamper with.

**What stops someone opening the board without logging in?** The gatekeeper filter. Logged out, any address under `/app/` redirects to login. The page files themselves are also unreachable by direct address.

**Why Ant and not Maven?** The course uses NetBeans' Ant web project; we switched on 2026-10-11 to match it.

**Is any AI used now?** No. AI Smart Match is planned for the final submission and is proven separately in a proof of concept.

**What did you not finish?** Edit or delete a report, My Reports, claims, staff and admin screens. All are deliberately Milestone 2.

If you do not know the answer: "Good question, we will check and follow up." Never guess about security.

## If you are running late

Cut in this order: the optional demo moments, step 6's filter switch, the third decision in segment 4, the glossary mention in segment 2 ("MVC"). Never cut the demo's register → report → search path or the limits sentence.

## Rehearsal checklist

- [ ] Time a full run-through with a stopwatch; target 9:30 so there is slack.
- [ ] Each presenter says their segment once without reading it.
- [ ] Demo run twice on the actual presentation laptop, with the server freshly started.
- [ ] Screenshots of the demo saved in the deck as backup.
- [ ] Everyone can say the one-sentence summary.
- [ ] Decide who answers which question type (A: product and plans, B: technical, C: demo behaviour).
