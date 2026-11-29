> **Superseded 2026-11-29** by `docs/demo-script.md` (its "AI off" path). Kept as history.

# ReClaim Live Demo Script: AI not working

Written 2026-11-11. A 10-minute live demo of ReClaim on Escriva. **This is the script to use:** the AI doesn't work on Escriva (see "Why the AI is off" below). Everything you need on stage is in this document. Setup isn't: before you start, someone must have finished `docs/demo-setup.md` up to Step 6, including turning the AI off on Escriva.

The live site shows the whole lost-and-found workflow. The two AI features are shown from **screenshots taken on the laptop copy**, where the AI could be reached, and you say so. The point to land: the AI is an extra, and the site works fully without it.

Target 9:30, hard stop 10:00. Not yet rehearsed from this script.

### Why the AI is off

- The AI runs on Google's servers. To use it, Escriva has to open a secure (HTTPS) connection **out** to Google.
- Escriva can't make that connection, so every AI call fails. That's why the AI is switched off there.
- Our site being plain `http://` is not the cause. The AI calls come from the server, not from the browser, so putting the site on HTTPS wouldn't fix it.
- Nothing else depends on the AI. Without it, Smart Search falls back to keyword search on its own.
- The AI **does** work on the laptop. The screenshots were taken there, from the real AI results: the lost "Casio scientific calculator" was matched to the found "silver calculator". They are real results, not mock-ups.

---

## 1. What you're showing

ReClaim is a lost-and-found website for a campus. Someone who **lost** something files a *lost report*. Someone who **found** something files a *found report* and hands the item to the custody desk. The owner proves the item is theirs with a *claim*, staff check it, and the owner picks it up. When it can reach Google's AI, it also suggests which lost and found reports belong together.

The one sentence to remember, and to say if you ever lose your place:

> "ReClaim is a campus lost-and-found website: you report what you lost or found, the AI suggests matches, staff check the item and the claim, and the owner gets it back."

**The story.** The demo follows one lost calculator from "I lost it" to "I got it back". The site already holds a **LOST** report, **"Casio scientific calculator"**, filed by the demo student, and a **FOUND** report, **"silver calculator with a name written in marker on the back"**, filed by the demo staff user. It's the same calculator, described in different words by two people.

**The three roles,** one browser window each:

| Window | Role | Signed in as |
| :-- | :-- | :-- |
| Chrome | **Student**: reports, searches, claims | Demo Student |
| Chrome Incognito | **Staff**: the custody desk; checks items and claims | Demo Staff |
| Edge | **Admin**: sees everything, decides nothing | Demo Admin |

The top right of every page says "Signed in as …". That's how you check which window you're in.

**Words on screen:**

| Word | Meaning |
| :-- | :-- |
| Board | The home page: every report, newest first |
| No. 0123 | The report's number, like a tag on the item |
| Custody desk | Where found items are kept: ACB 1.5, weekdays 8:00 am to 4:30 pm |
| Verify | Staff confirm the item is physically at the desk. Claims can't be approved before this |
| Custody rail | The 4 steps on a found item: Reported → At the desk → Claimed → Returned |
| Smart Search | Describe an item in your own words. With the AI it lists the closest reports with a % match; without it, keyword matches |
| Grey box on Smart Search | "The AI is not available right now, so these are keyword matches…" The fallback working, not an error |
| Green box, top right | Success. It disappears after about 4 seconds |
| Red box, top of page | The site refused something and says why. Usually a rule working |

## 2. Before you start (one minute)

- [ ] `docs/demo-setup.md` Step 6 is ticked off. Admin **Smart Match** says "Smart Match is off".
- [ ] Student window on **Board**, Staff on **Claims queue**, Admin on **Activity log**.
- [ ] The three AI screenshots are open and in order, ready to switch to: `ai-1-smart-search.png`, `ai-2-possible-matches.png`, `ai-3-status.png`. Also the Plan C screenshots.
- [ ] Stopwatch ready.

## 3. How to present

- **Narrate what's happening, not what you click.** "I'm reporting my umbrella", not "now I click the button".
- The **Say** lines can be read word for word. Slow and short beats complete.
- After each click, wait for the page, then **point at what you're talking about** with the mouse.
- **Read green and red boxes out loud.** They prove the step worked, or show a rule working.
- Switch windows with **Alt+Tab** and name the role: "Now I'm staff."
- **Be plain about the AI.** Say once, early, that the class server can't connect to Google's AI, and that what you show of it is from screenshots. Don't apologise again after that. The fallback is a feature.
- "Clock" is what the stopwatch should read when the scene ends. More than 30 seconds behind? See "If you're running late" after Scene 14.

---

## 4. The script

### Scene 0. Opening (0:30, clock 0:30)

**Window:** Student, on the Board.

**Say:**
"ReClaim is a campus lost-and-found website, and this is the live version on the class server. When you lose something on campus today, you ask the guard, post in a group chat, and hope. There's no single place, and no record of who got what. ReClaim is that place. I'll follow one lost calculator from 'I lost it' to 'I got it back', and switch between a student, a staff member at the custody desk, and an admin. One note up front: our AI runs on Google's servers, and this class server can't open a secure connection to Google, so the AI is off here. You'll see the site keep working without it, and I'll show the AI from screenshots of our laptop copy, where it works."

### Scene 1. The board (0:45, clock 1:15)

**Window:** Student. **Do:** stay on the Board. Point at, in order:

1. the first card's top line, e.g. "**FOUND** · No. 0124";
2. the red dashed edge on a lost card, then the solid navy edge on a found card;
3. the filter row (Lost and found, Any category, Any term, status);
4. the "Lost something? Describe it…" box at the top.

**Say:**
"This is the board: everything reported on campus, newest first. Each card says LOST or FOUND in words, not just a colour, and has a number, like the tag on an item at a lost-and-found desk. I can filter by lost or found, category and term. And up here is the search where you describe the item in your own words."

### Scene 2. File a lost report (1:00, clock 2:15)

**Window:** Student. **Do:**

1. Click **Report an item**.
2. Keep **Lost something** selected.
3. Fill in:
   - Item name: `Black umbrella`
   - Category: **Umbrellas**
   - Description: `black umbrella with a wooden handle, left on a library table`
   - Location: `Library, 2nd floor`
   - Date and Academic term: leave them as they are.
4. Point at the grey hint under Description, then click **File report**.

**You should see:** the green box "Report filed." and the new report, with a **What happens next** card. It has no Smart Match line today, because the AI is off.

**Say** (while typing): "Say I lost my umbrella. I say what it is, where and when." Point at the hint: "The form reminds the finder to leave one detail out, so only the real owner can prove it's theirs later."

**Say** (on the result): "Filed. Instead of leaving me guessing, the site tells me what happens next: I can search what's been found, and I can follow it under My reports."

### Scene 3. Smart Search, falling back (0:45, clock 3:00)

**Window:** Student. **Do:**

1. Click **Smart Search** in the navbar.
2. Keep **I lost something** selected.
3. Type `silver calculator, lost after my exam in room 304`. Leave Where and When empty.
4. Click **Find matches**.

**You should see:** at once, the grey box "The AI is not available right now, so these are keyword matches for your description", and cards without a % badge. The silver calculator should be at or near the top.

**Say:**
"Now the calculator. I describe it in my own words. Normally the AI compares the *meaning* of what I wrote with every found report. Today it can't be reached, so instead of an error, the site falls back to keyword search on its own, and tells me so." Point at the grey box, then at the silver calculator: "And because my words share 'silver' and 'calculator' with the finder's report, it's still here."

Point at **File it as a report** at the bottom: "If it's not here, one click turns this into a report, already filled in."

**Leave this page open**: you come back to it in Scene 5.

### Scene 4. What the AI adds, from the screenshots (1:15, clock 4:15)

**Do:** switch to the screenshots.

1. Show `ai-1-smart-search.png`.

   **Say:** "This is the same search on our laptop copy, where the AI could be reached. Each result has a percentage: how close its meaning is to what I wrote. The calculators come first, and an umbrella scores low, as it should. The AI matches meaning, so it would find the right report even if the finder had used completely different words."

2. Show `ai-2-possible-matches.png`.

   **Say:** "And this is Smart Match. When I filed my lost calculator, the AI compared it with every found report in the background and saved this suggestion: the silver calculator, with a confidence and a reason in plain words." Read the reason out loud. "Two important things: it only *suggests*, it never decides who owns anything. And only the owner, staff and admin see it."

3. **Say:** "Without the AI, those two extras disappear, and everything else works the same, as you'll see now."

Switch back to the browser.

### Scene 5. The found item and the custody rail (0:30, clock 4:45)

**Window:** Student, still on the Smart Search results. **Do:** click the **silver calculator** card. (Not in the results? Board, lower search box `marker`, **Go**, open it.) Point at the rail, **Reported → At the desk → Claimed → Returned**, then at "Where to go".

**You should see:** a FOUND badge, "Awaiting custody desk check", the rail on step 1, and a **Claim this item** button.

**Say:**
"This is what the finder reported. The rail shows where the item is: reported, but staff haven't checked it in at the desk yet. And it tells me exactly where to go: ACB 1.5, weekdays, 8 to 4:30."

### Scene 6. Claim it (0:45, clock 5:30)

**Window:** Student. **Do:**

1. Click **Claim this item**.
2. In "How do you know this is yours?", type:
   `It's a silver Casio fx-991. My name is written in black marker on the back.`
3. Click **Submit claim**.

**You should see:** the green box "Claim submitted. Staff will review it." and **My claims**, with the claim **PENDING**.

**Say:**
"To claim it I have to say something only the owner would know, like the name in marker. The found report deliberately didn't say *whose* name. Only staff can read this; other students never see it." On My claims: "It's pending. I can still edit or cancel it until staff decide."

### Scene 7. Staff: the rule that protects the owner (0:30, clock 6:00)

*Cut this scene first if you're late.*

**Window:** Staff (Alt+Tab). **Do:**

1. Click **Claims queue** (it refreshes the list). The silver calculator row shows "Demo Student" and **PENDING**.
2. Click **Review**. Point at "The finder's report" on the left and "The claimant's explanation" on the right.
3. Click **Approve**.

**You should see:** a red box, "Verify the item is at the custody desk before approving."

**Say:**
"Now I'm staff at the custody desk. I see the finder's report next to the claim. Watch what happens if I approve too early." Read the red box. "Refused. Nobody can approve a claim on an item that isn't physically at the desk, and that rule is on the server, not just a hidden button."

### Scene 8. Staff checks the item in (0:30, clock 6:30)

**Window:** Staff. **Do:**

1. On the review page, click the item name at the top of the left card.
2. On the rail, under **At the desk**, click **Item is at the desk: verify**.

**You should see:** the green box "Marked as verified at the custody desk.", the badge "Verified at custody desk", and the rail on step 2.

**Say:**
"The finder dropped it off, so I check it in. The rail moves to 'At the desk'."

### Scene 9. Staff approves the claim (0:45, clock 7:15)

**Window:** Staff. **Do:**

1. Click **Claims queue**, then **Review** on the silver calculator row.
2. In "Note to the claimant", type `Bring your school ID.`
3. Click **Approve**.

**You should see:** the green box "Claim approved. The item is now claimed." and the badge **APPROVED**, with "Decided by Demo Staff on …".

**Say:**
"The name in marker matches the claim, so I approve and leave a note. Approving does three things at once: the claim is approved, the item is marked claimed, and any other claims on it are turned down automatically. If two staff approve at the same moment, the database makes the second one wait, so the item can't go to two people."

### Scene 10. The student sees the result (0:30, clock 7:45)

**Window:** Student. **Do:** click **My claims**.

**You should see:** **APPROVED**, the note "Bring your school ID.", and **Where to go: Custody desk, ACB 1.5 · Monday to Friday, 8:00 am to 4:30 pm**.

**Say:**
"Back as the student. My claim is approved, I can see the note, and it tells me where and when to pick it up."

### Scene 11. Returned (0:20, clock 8:05)

**Window:** Staff. **Do:** open the item again (on the review page, click the item name) and click **Mark as returned** on the last step of the rail.

**You should see:** the green box "Marked as returned." and all four steps done.

**Say:**
"The owner picks it up with their ID. Staff mark it returned, and the rail is complete. From lost to returned, and no step needed the AI."

### Scene 12. Admin: the activity log (0:45, clock 8:50)

**Window:** Admin. **Do:** click **Activity log** (it refreshes the list). The demo's rows are at the top, newest first. Point at them from the bottom up:

| Action | What it was |
| :-- | :-- |
| `REPORT_CREATED` | The umbrella ("LOST: Black umbrella") |
| `CLAIM_CREATED` | The student's claim |
| `REPORT_VERIFIED` | Staff checked the calculator in |
| `CLAIM_APPROVED` | The approval |
| `REPORT_STATUS_CHANGED` | "CLAIMED to RETURNED" |

The refused approval from Scene 7 isn't there, because nothing changed. Rows further down are from rehearsals.

**Say:**
"The admin sees every step we just took: what happened, who did it and when. Every change and its log entry are saved together, so there's never a change without a record. Nothing is deleted, either. Accounts are suspended, not erased, and removed reports keep their reason."

### Scene 13. Admin: the AI status (0:30, clock 9:20)

**Window:** Admin. **Do:** click **Smart Match**. Point at the yellow box: "Smart Match is off … Filing, searching and claiming work as usual; the match panel is hidden."

**Say:**
"This page tells the admin how the AI is doing. Today it's off on the class server, and the page says exactly what that means: filing, searching and claiming work as usual. When it's on, the AI runs on Google's servers, never ours: that's our adviser's rule. We only ever send item details, never a name, email or student ID, and every call goes through one gatekeeper with a daily cap and a pause when Google says slow down." Optionally show `ai-3-status.png`: "This is the same page on our laptop copy, with the AI on."

### Scene 14. Close (0:20, clock 9:40)

**Say:**
"So: report, search, claim, verify, return. The AI suggests matches when it can be reached, and the site works fully when it can't. People make every decision." Then the one sentence from section 1, and: "Thank you. Questions?"

### Extras, only if the clock is under 8:30 at Scene 12

Use at most one, between Scenes 11 and 12.

- **No dead end (0:30).** Student window, Board, lower search box `ukulele`, **Go**. You'll see "Nobody has reported 'ukulele' yet." with **Ask Smart Search** and **File a found report**. **Say:** "When search finds nothing, you're never stuck: it offers the description search, or a report already filled in with what you typed."
- **Students can't open staff pages (0:20).** Student window: add `/staff/claims` to the end of the site address (e.g. `http://172.16.10.146:8080/ReClaim/staff/claims`), press Enter. You'll see "Not allowed". **Say:** "A student who guesses the staff address is turned away. The role is checked against the database on every click." Click **Board** to go back.

### If you're running late

Cut in this order: Extras, Scene 7 (in Scene 8, open the item from **Claims queue** → **Review** → item name), Scene 13, Scene 2, Scene 11. Shorten Scene 4 to the second screenshot only. **Never cut Scenes 3, 5, 6 and 8 to 10.**

---

## 5. When something goes wrong

Keep talking. One sentence and move on beats fixing it live. If two scenes fail, say "Let me show you the screenshots" and switch to them.

| What you see | Why | What to do |
| :-- | :-- | :-- |
| Smart Search takes a long time before the grey box appears | The AI wasn't turned off on Escriva, so the site waits for Google before giving up | Keep talking about what it does. It answers within about 20 seconds. |
| Smart Search shows % results instead of the grey box | The AI started working again | Lucky you. Say "the AI is back, so here it is live": point at the % and skip the `ai-1` screenshot in Scene 4. |
| The silver calculator isn't in the keyword results | Fewer shared words than expected | Board, lower box `marker`, **Go**, open it. |
| The site address doesn't load, or shows a 404 | Escriva is down, being redeployed, or unreachable from this room | Wait 30 seconds, reload once, then Plan B: the laptop copy at `http://localhost:8080/ReClaim/`. Say "I'll switch to the same build on this laptop." The AI may work there: if Smart Search shows %, switch to `docs/demo-script-ai.md` from Scene 3. |
| Pages have no colours or layout | The room can't reach the internet, where the page style comes from | Carry on: everything works. "The styling comes from the internet; the site itself is fine." |
| The login page appears mid-demo | That window's login expired, or the shared server restarted | Log in again (`password123`), then click the navbar link you needed. |
| "Not allowed" (403) | Wrong window | Check "Signed in as…", then Alt+Tab. |
| "Service unavailable" (503) | The database can't be reached | Plan B, or screenshots. |
| "You already filed this report." | The umbrella wasn't reset after rehearsal | Change the name to `Black umbrella with wooden handle`, or skip to Scene 3. |
| Claim form error about length | The explanation needs at least 20 characters | Paste the full sentence from Scene 6. |
| No **Claim this item** button | Wrong window; or it's already claimed or returned from a rehearsal | Check the window. Otherwise use the screenshots for Scenes 6 to 11. |
| Red "Verify the item…" outside Scene 7 | Scene 8 was skipped | Do Scene 8, then Scene 9. |
| No "Where to go" on My claims | The item is already returned, or not approved yet | "After pick-up the directions disappear, because there's nothing left to collect." |
| A page looks frozen | Waiting for the server | Wait 5 seconds, press F5 once. Never press a button twice. |

---

## 6. Questions people ask

Answer in one or two sentences. If you don't know: "Good question, I'll check and follow up." Never guess about security or numbers.

- **Why isn't the AI working?** The AI runs on Google's servers, and the class server can't open a secure (HTTPS) connection out to Google. On our laptop it works, and that's where the screenshots come from. Running the AI on our own server instead isn't allowed by our adviser's rule.
- **Would putting your site on HTTPS fix it?** No. The AI calls go from the server to Google, not from your browser, so how you connect to our site doesn't matter.
- **Are the screenshots real?** Yes. They're from the same build and the same data on our laptop copy, where the AI could be reached. The numbers in them are what the AI actually returned.
- **Does the AI decide who gets the item?** No. It only suggests. Staff look at the item and the claim, and decide.
- **What do you send to the AI?** Only item details: name, category, description, place, date. Never a name, email or student ID. That's enforced in the code.
- **How good is it?** On 120 sample reports, the right item was in the top 10 every time (100%), in the top 3 for 78% (the target was 90%, so we missed it), and every suggestion it kept was correct (47 of 47).
- **Can a student see someone else's claim?** No. Only the claimant and staff.
- **What stops someone claiming everything?** Each claim needs an explanation staff check against the real item, nothing is approved before the item is at the desk, and approving one claim rejects the others.
- **Can a student make themselves admin?** No. Sign-ups are always students, and the role is read from the database on every click.
- **Is anything deleted?** No. Accounts are suspended, reports are removed with a reason and kept, and every change is logged.

---

## Cheat sheet (print this)

| Clock | Scene | Window | Click | Look for |
| :-- | :-- | :-- | :-- | :-- |
| 0:30 | 0 Opening | Student | — | Say "the server can't connect to Google's AI" |
| 1:15 | 1 Board | Student | — | FOUND · No. 0124 |
| 2:15 | 2 Umbrella | Student | Report an item → File report | "Report filed." |
| 3:00 | 3 Smart Search | Student | Smart Search → Find matches | Grey box, silver calculator listed |
| 4:15 | 4 Screenshots | Screenshots | `ai-1`, then `ai-2` | % match; AI confidence + reason |
| 4:45 | 5 Found item | Student | silver calculator card | Rail on "Reported" |
| 5:30 | 6 Claim | Student | Claim this item → Submit claim | PENDING |
| 6:00 | 7 Too early | Staff | Claims queue → Review → Approve | Red "Verify the item…" |
| 6:30 | 8 Verify | Staff | item name → Item is at the desk: verify | Rail on "At the desk" |
| 7:15 | 9 Approve | Staff | Claims queue → Review → note → Approve | APPROVED |
| 7:45 | 10 Result | Student | My claims | Where to go |
| 8:05 | 11 Returned | Staff | item name → Mark as returned | Rail complete |
| 8:50 | 12 Log | Admin | Activity log | 5 newest rows |
| 9:20 | 13 AI status | Admin | Smart Match | Yellow "Smart Match is off" |
| 9:40 | 14 Close | — | — | "Questions?" |

**Typed text:** `Black umbrella` · `black umbrella with a wooden handle, left on a library table` · `Library, 2nd floor` · `silver calculator, lost after my exam in room 304` · `It's a silver Casio fx-991. My name is written in black marker on the back.` · `Bring your school ID.`

**Accounts:** `student@reclaim.test`, `staff@reclaim.test`, `admin@reclaim.test`, all `password123`. **Site:** Escriva `http://172.16.10.146:8080/ReClaim/` · Plan B `http://localhost:8080/ReClaim/`
