> **Superseded 2026-11-29** by `docs/demo-script.md`, which merges this guide and the two demo scripts into one. Kept as history.

# ReClaim — 10-Minute Presentation Script (Final)

Draft, 2026-11-10. One presenter. The script follows one lost calculator from "I lost it" to "I got it back", so the website tells the story. Every line under **Say** can be read as is. Nothing here needs you to read code aloud.

## The one sentence

"ReClaim is a campus lost-and-found website: you report what you lost or found, the AI suggests matches, staff check the item and the claim, and the owner gets it back."

If you lose your place, say that sentence and move on to the next step.

## Time budget

| # | Part | Time | Goal |
| :-- | :-- | :-- | :-- |
| 1 | The problem | 1:00 | Why this exists |
| 2 | How it works | 1:00 | One picture of the pieces |
| 3 | Live demo | 6:00 | One item, from lost to returned |
| 4 | The AI, honestly | 1:15 | What it does, what it scored, how it stays safe |
| 5 | Close | 0:45 | Limits, next steps, questions |

Aim for 9:30 in rehearsal. The demo is what runs over; see "If you are running late".

## Before you start (do this the day before and again 30 minutes before)

> **Superseded for the Escriva demo (2026-11-11):** use `docs/demo-setup.md` instead of the steps below. Its AI test then points you to `docs/demo-script-ai.md` or `docs/demo-script-no-ai.md`. The warm-up below skips a step: the found items must be matched first, or the "Possible matches" panel stays empty on fresh data.

1. **Data.** Load `db/seed.sql`, then `db/seed-demo.sql` (the 120 sample reports). The demo student owns the LOST reports; the demo staff user owns the FOUND ones, so the student can claim them.
2. **Smart Match on.** `<tomcat>\conf\smartmatch.properties` has the key. Open `/admin/smartmatch` and check it says on, with calls left today (you need about 20).
3. **Warm up the AI** (so nothing waits on stage):
   - As staff, open the student's LOST report **"Casio scientific calculator"** and press **Find matches again**. Wait about 30 seconds and reload: the "Possible matches" panel should list the silver calculator.
   - As the student, run the exact Smart Search from demo step 3 once. Repeats are cached, so on stage it answers at once. **Do not restart Tomcat after this**, or the cache is gone.
4. **Three windows, already logged in** (each keeps its own session):
   - Chrome: **Student** `student@reclaim.test`
   - Chrome incognito: **Staff** `staff@reclaim.test`
   - Edge (or Firefox): **Admin** `admin@reclaim.test`
   - All passwords: `password123`. Zoom each window to 125%.
5. **Item to claim:** the FOUND report **"silver calculator with a name written in marker on the back"**. It must still be OPEN and not verified. If you rehearsed with it, reload the database.
6. **Backup:** screenshots of every demo step in the slide deck.

## Part 1 — The problem (1:00)

**Say:**

- "When you lose something on campus, where do you look? The guard house, a group chat, a Facebook post. There's no single place."
- "And when something is handed over, there's no record of who got it, or why."
- "ReClaim is that single place. Students report what they lost or found. Staff hold the item and check every claim. Admins manage accounts and see everything that happened."
- "The flow is: report, search, claim, verify, return."
- "On top of that we added AI Smart Match. It reads the descriptions and suggests which lost report goes with which found report."

## Part 2 — How it works (1:00)

Show one slide with this picture:

```
Browser → Filter → Servlet → Service → DAO → MySQL
                      │
                      └→ JSP (the page you see)

Smart Match:  report saved → background worker → Gemini (remote) → suggestions saved
```

**Say:**

- "The browser asks for a page."
- "The filter is the guard at the door. You must be logged in, and staff and admin pages check your role."
- "The servlet decides what to do. The service holds the rules, like 'you can't claim your own item'. The DAO is the only part that talks to the database."
- "The JSP is the page that comes back."
- "Smart Match runs on the side. Saving a report never waits for the AI."
- "Built on JSP, Servlets, Tomcat 9 and MySQL, as the course asks."

## Part 3 — Live demo (6:00)

Talk about what is happening, not about what you click. Keep each line short.

| # | Window | Do | Say | ~Time |
| :-- | :-- | :-- | :-- | :-- |
| 1 | Student | Show the **Board**. Point at a card's LOST or FOUND label, "No. 0123", the filters. | "This is the board, everything reported on campus. Each card says lost or found in words, and has a number, like a tag on an item." | 0:30 |
| 2 | Student | Click **Report an item**. Lost. "black umbrella with a wooden handle", Umbrellas, library, today. **File report**. | "I lost an umbrella. I say what it is, where and when." Point at the card: "After filing, the site tells me what happens next. No guessing." | 0:45 |
| 3 | Student | Click **Smart Search**. "I lost something". Type: `silver calculator, lost after my exam in room 304`. **Find matches**. | "Now the calculator. I describe it in my own words. The AI looks for found items that mean the same thing, even with different words. The closest ones come first, with a percentage." | 0:45 |
| 4 | Student | Open **My reports** → "Casio scientific calculator". Scroll to **Possible matches**. | "I had already reported my calculator. In the background, Smart Match found these. It gives a confidence and a reason in plain words." Point at the reason. "It only suggests. It never decides who owns anything." | 0:45 |
| 5 | Student | Click the silver calculator match. Point at the rail: **Reported → At the desk → Claimed → Returned**. | "This rail shows where the item is. Right now it's only reported. Staff haven't checked it in yet." | 0:20 |
| 6 | Student | **Claim this item**. Type: `It's a silver Casio fx-991. My name is written in black marker on the back.` **Submit claim**. | "To claim it, I say something only the owner would know. Only staff see this. Other students don't." | 0:40 |
| 7 | Staff | Open the same item. Press **Item is at the desk: verify**. | "Now I'm staff. The finder brought it to the custody desk, so I check it in." Point: "The rail moves to At the desk." | 0:30 |
| 8 | Staff | **Claims queue** → **Review**. Point at the report on one side, the explanation on the other. Note: `Bring your school ID.` **Approve**. | "Staff see the claim next to the report. The name in marker matches, so I approve. Approving marks the item claimed and turns down any other claims, all at once." | 0:45 |
| 9 | Student | **My claims**. Point at **Approved** and **Where to go**. | "Back as the student. My claim is approved, and it tells me where to pick it up: ACB 1.5, weekdays, 8 to 4:30." | 0:20 |
| 10 | Staff | Back on the item: **Mark as returned**. | "The owner picked it up. Returned. The rail is complete." | 0:15 |
| 11 | Admin | **Activity log**. Then **Smart Match**. | "The admin sees every step we just did, with who did it and when. Nothing is ever deleted. And this page shows how many AI calls we used today against our daily limit." | 0:45 |

Optional, only if you are ahead of time:

- Before step 7, as staff, press **Approve** first. It is refused: "Verify the item is at the custody desk before approving." **Say:** "The rules are on the server. Staff can't approve an item nobody has seen."
- On the board, search a word that matches nothing. **Say:** "No dead end. It offers Smart Search or to file a report, already filled in."

**If the AI is slow or down on the day:** Smart Search shows keyword matches with a note ("The AI is not available right now..."). **Say:** "That's the fallback working. The AI is extra. Reporting, searching and claiming never depend on it." Then continue.

**If the site breaks:** say "Let me show you the recorded screens" and use the screenshots. Don't debug live.

## Part 4 — The AI, honestly (1:15)

**Say:**

- "Smart Match works in two steps. First it turns each description into numbers and finds the 10 closest reports. Then a language model ranks those 10 and explains why."
- "We tested it on 120 sample reports: 30 matching lost-and-found pairs, plus 60 look-alikes meant to trick it."
- "The right item was in the top 10 every time: 100%. In the top 3, 78%. Our target was 90%, so we missed that one. Every match the AI kept was correct: 47 out of 47."
- "Safety. Our adviser said no AI model runs on our server, so we call Gemini remotely. Only item details are sent. Never a name, email or student ID."
- "Free tiers have limits, so every call goes through one gatekeeper: one call every 6 seconds, a daily cap, and a pause when Google says slow down."
- "If the AI fails, the site still works. It falls back to normal search."

## Part 5 — Close (0:45)

**Say:**

- "Honest limits: the top-3 score is below target, and our test set is still sample data. Next, we'd collect real wording from students and improve the ranking."
- "To sum up:" then say **the one sentence**.
- "Questions?"

## Cue card: plain words

| Term | Say it as |
| :-- | :-- |
| Servlet | Code that gets the request and decides what happens |
| JSP | The page template you see |
| Filter | The guard every request passes first |
| Service | Where the rules live |
| DAO | The only code that reads and writes the database |
| Embedding | Turning a description into numbers, so similar meanings sit close together |
| Ranking model | The AI that orders the shortlist and gives a reason |
| Governor | Our limit on how often we call the AI |
| Soft delete | "Removed" items are hidden, not erased, so the record stays |
| Custody desk | Where found items are kept until the owner claims them |

## Likely questions and safe answers

**Does the AI decide who gets the item?** No. It only suggests. Staff see the item and the claim, and they decide.

**What do you send to Google?** Only item details: name, category, description, place, date. No name, email or ID. That is enforced in the code, not just promised.

**What if Gemini is down or you hit the limit?** The site keeps working. Smart Search uses keyword search, Smart Match falls back to text similarity or waits, and staff can press "Find matches again" later.

**Why not run the AI on your own server?** Our adviser ruled it out: the server can't run AI models. So we call a remote API and control how often.

**How do you stay inside the free limit?** One call every 6 seconds, a daily cap, a pause after "too many requests", and no call when a report hasn't changed.

**Why is top-3 only 78%?** 47 of 60 were in the top 3, and all 60 in the top 10, so the right item is always on the list, just not always near the top. Real student wording and a better ranking prompt are the next step.

**Can a student make themselves admin?** No. Sign-ups are always students, and the role is checked against the database on every click.

**What if two staff approve claims on the same item at once?** The database locks the item first, so the second one waits and then sees it's already claimed.

**Can students see other people's claims or matches?** No. Claims are visible to the claimant and staff. Matches only to the report's owner, staff and admin.

**Is anything deleted?** No. Accounts are suspended, reports are removed with a reason, and everything is in the activity log.

If you don't know: "Good question, I'll check and follow up." Never guess about security or numbers.

## If you are running late

Cut in this order: the optional demo moments, step 2 (filing the umbrella), step 10 (mark returned), the Smart Match status page in step 11. Never cut steps 3 to 9: search, matches, claim, verify, approve, pick-up.

## Rehearsal checklist

- [ ] Full run with a stopwatch. Target 9:30.
- [ ] Demo run twice on the presentation laptop, then reload the database so the calculator is OPEN again.
- [ ] Warm-up done (step 3 of "Before you start") and Tomcat not restarted after.
- [ ] Three windows logged in as student, staff and admin.
- [ ] Screenshots of every demo step in the deck.
- [ ] You can say the one sentence without looking.
