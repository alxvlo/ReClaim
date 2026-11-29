# ReClaim: Deploy and Prepare the Live Demo

Written 2026-11-11. This is the one document for getting from "the site isn't deployed yet" to "ready to demo on **Escriva**", the UA&P class server. Follow it from top to bottom. It replaces `docs/deployment.md` and the earlier `docs/live-demo-guide.md`, which have both been removed. Deploying *without* the demo data, or to a different server, is in Appendix B.

At the end you'll have:

- the site running on Escriva with the demo data, the AI's work already done;
- a copy of the same site on the laptop, as a backup;
- a test result telling you which path of the demo script (`docs/demo-script.md`) to use: "AI on" if the AI works on Escriva, "AI off" if it doesn't.

None of this has been tried end to end, and nothing here has been tried on Escriva. Steps that rely on a guess are marked *(unverified)*. When one turns out wrong, fix it here.

---

## Why there is a setup at all

On stage you'll follow one lost calculator from "I lost it" to "I got it back", switching between a student, a staff member and an admin. For that to work, these things must be true before you start, and each step makes one of them true:

| On stage you need… | Without it… | Step |
| :-- | :-- | :-- |
| The demo data: a lost "Casio scientific calculator", a found "silver calculator…", three demo accounts | There's nothing to claim and nobody to log in as | 1 |
| The AI's work already done for those reports | The "Possible matches" panel is empty and Smart Search finds nothing, even when the AI works | 1 |
| Screenshots of the AI features | If the AI doesn't work on Escriva, you can't show what it does at all | 2 |
| The site running on Escriva with that data | There's no deployed site to demo | 3 |
| Knowing whether the AI works on Escriva | You find out on stage, in front of everyone | 4 |
| The calculator back at the start after each practice run | The second run fails at "Claim this item", because the item is already returned | 5 |
| Three logged-in windows and a backup plan on the day | You lose a minute logging in, or have nothing to fall back on | 6 |

In short: you build the demo data once on the laptop, where you can fix things easily, and let the AI do its work there. Then you deploy to Escriva with a copy of that finished data, test whether the AI works there, practise, and reset after each practice.

**Why the AI's work happens on the laptop.** The AI runs on Google's servers. Escriva may not be allowed to reach Google, and the free tier has a daily limit. For each report, the AI produces a list of numbers describing its meaning (an "embedding"), which is saved in the database. A report without these numbers is invisible to Smart Search and Smart Match. The sample data comes **without** them. Produce them on the laptop and copy the database to Escriva, and they come along, so Escriva never has to call the AI just to get ready.

---

## Before you begin

### What you need

- The laptop with the project, MySQL, Tomcat and NetBeans: the one you'll present from.
- The MySQL **root** password for the laptop.
- From the course handout ("Deploying your Website"): the Escriva login, the MySQL login on Escriva, and their passwords. They aren't written here because this file is in git. Below, `<login>` and `<mysql-login>` stand for them.
- Two Gemini keys from Google AI Studio: the laptop's existing one, and **a new one only for Escriva** (see "Escriva is shared" below).
- The campus network, from Step 3 on. Escriva can't be reached from anywhere else, including over `ssh`.

### Who does what

Steps marked **[owner]** need the laptop, the passwords and some comfort with PowerShell. The team member who deploys should do them. Everything else is clicking in a browser.

### Time needed

| Steps | When | How long |
| :-- | :-- | :-- |
| 1 to 4 | At least two days before, so there's time to fix problems | About 2 hours |
| 5 | Each rehearsal | 15 minutes, plus 2 minutes to reset |
| 6 | 30 minutes before the demo | 20 minutes |

### How commands are written

Commands marked **PC** run in PowerShell on the laptop. Commands marked **server** run on Escriva, after you sign in from PowerShell with `ssh <login>@172.16.10.146`. Type `exit` to leave the server.

### Escriva is shared

Every student logs in to Escriva as the same Linux user and deploys to the same Tomcat. That has two consequences:

- **Anyone who can log in can read your files**, including the AI key and the database password. `chmod` doesn't help, because they log in as the same user you do. That's why Escriva gets its own key, with a low daily limit, revoked after grading.
- **Don't edit `/opt/tomcat/conf/context.xml`.** Every group's app uses it, so a typo breaks all of them, and a change there needs a Tomcat restart you probably can't do. That's why Step 3d puts the database connection inside your own app.

---

## Step 1. Prepare the laptop copy [owner]

**What this does for the demo:** it creates the exact data the demo scripts use, with the AI's work already done. The same laptop copy is also **Plan B**: if Escriva can't be reached on the day, you demo from the laptop instead.

### 1a. Load the demo data

> **Warning:** the first command deletes everything in the laptop's local `reclaim` database: every account, report and claim, including smoke-test leftovers. It doesn't touch Escriva. There's no undo, except loading the files again.

If you already ran these on 2026-11-11 and they finished without errors, skip to 1b.

**PC:**

```powershell
$mysql = "C:\Program Files\MySQL\MySQL Server 26.7\bin\mysql.exe"
& $mysql -u root -p -e "DROP DATABASE reclaim; CREATE DATABASE reclaim CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
& $mysql --commands -u root -p -D reclaim -e "source C:/Users/alxvlo/Documents/NetBeansProjects/ReClaim/db/schema.sql"
& $mysql --commands -u root -p -D reclaim -e "source C:/Users/alxvlo/Documents/NetBeansProjects/ReClaim/db/seed.sql"
& $mysql --commands -u root -p -D reclaim -e "source C:/Users/alxvlo/Documents/NetBeansProjects/ReClaim/db/seed-demo.sql"
```

Each line asks for the MySQL root password. `--commands` is required: this MySQL client ignores `source` without it.

Then **restart the laptop's Tomcat**, because its open connections pointed at the old database. In NetBeans: the *Services* tab → *Servers* → right-click the Tomcat server → *Restart*.

- **Check:** open `http://localhost:8080/ReClaim/` and log in as `student@reclaim.test` with password `password123`. The board shows reports, the newest at the top numbered No. 0124.
- A 503 ("service unavailable") page instead means the app's database user lost its permissions in the drop *(unverified whether that can happen)*. Run `& $mysql --commands -u root -p -e "source C:/Users/alxvlo/Documents/NetBeansProjects/ReClaim/db/setup-local.sql"`, then restart Tomcat again.

**Don't run `scripts\smoke-m2.ps1` from now until after the demo.** It adds test accounts and reports to this database, which is about to become the demo data.

### 1b. Turn on the AI on the laptop

The laptop's Tomcat needs `C:\Users\alxvlo\Downloads\apache-tomcat-9.0.121\conf\smartmatch.properties` holding a Gemini key. If it isn't there, copy `smartmatch.properties.example` from the project folder to that place, and put the key in `apiKey`. The comments in the example explain the other settings. (A file from before 2026-11-29 has `embed.apiKey` and `rank.apiKey` instead: rename `embed.baseUrl` to `baseUrl` and `embed.apiKey` to `apiKey`, and delete the `rank.baseUrl`, `rank.apiKey` and `rank.jsonMode` lines, or Smart Match stays off.)

- **Check:** log in as `admin@reclaim.test`, click **Smart Match** in the navbar. It says "Smart Match is on" in green.

### 1c. Let the AI do its work (the "warm-up")

This step produces the AI's numbers for the reports the demo uses. Found items go first, because a lost report can only be matched against found items that already have numbers.

1. Log in as `staff@reclaim.test` (password `password123`).
2. On the **Board**, use the **lower** search box ("Search name, description or location"), not the AI box at the top. Type `calculator`, set the second drop-down to **Found only**, press **Go**.
3. Open each of these four, press **Find matches again** on each, and go back:
   - silver calculator with a name written in marker on the back
   - large calculator with a screen that shows graphs
   - calculator (the gray one with a solar panel)
   - calculator case
4. Search `umbrella`, **Found only**, open **compact dark umbrella with a broken rib**, press **Find matches again**. On stage this gives Smart Search an obvious wrong answer to rank low, and gives the umbrella you file something to match.
5. Wait one minute. The AI takes one call every 6 seconds.
6. Search `Casio` (**Lost and found**), open **Casio scientific calculator** (not the Casio watch), press **Find matches again**. Wait 30 seconds, then reload the page.

- **Check:** a **Possible matches** section lists "silver calculator with a name written in marker on the back", with "AI confidence NN%" and a one-line reason. Write the % and the reason down.
- If it's missing, wait 30 seconds more and reload. Still missing? Open admin **Smart Match**: a "Rate-limit cool-down" means Google asked us to slow down. Wait it out and repeat item 6.
- If it says "Text similarity NN%" with no reason, the AI's ranking step failed and only a simpler comparison was saved. Wait a few minutes and repeat item 6: a successful run replaces it.

This uses about 8 of the day's AI calls.

### 1d. Write down the report numbers

On the board, find the numbers (No. 00xx) of the Casio and the silver calculator, usually No. 0005 and No. 0006. On stage, if you get lost, `…/ReClaim/app/items/view?id=6` (with your number) opens that report directly.

---

## Step 2. Take the AI screenshots

**What this does for the demo:** the no-AI script shows these in place of the live AI features, and the AI script uses them as a backup. Take them on the laptop now, while the AI's results are fresh.

| Save as | Window | What to capture |
| :-- | :-- | :-- |
| `ai-1-smart-search.png` | Student | **Smart Search**, **I lost something**, type `silver calculator, lost after my exam in room 304`, Where and When empty, **Find matches**. The results with their gold "% match" badges. |
| `ai-2-possible-matches.png` | Student | Board, lower search box `Casio`, open **Casio scientific calculator**, scrolled so **Possible matches** and its reason are visible. |
| `ai-3-status.png` | Admin | The **Smart Match** page: "Smart Match is on" and "AI calls today". |

Screenshots of the other scenes (Plan C, if the whole site fails) are taken during a rehearsal in Step 5.

---

## Step 3. Deploy to Escriva with the demo data [owner]

**What this does for the demo:** it gives you the deployed site to demo on, already holding the laptop's demo data, AI work included.

A running ReClaim is four pieces, and each one goes in a different place on the server:

| Piece | Where it goes on Escriva | Part |
| :-- | :-- | :-- |
| The database: tables and the demo data | MySQL on the server | 3b |
| The AI key (`smartmatch.properties`) | `/opt/tomcat/conf/` | 3c |
| The database password | Inside the app, in `META-INF/context.xml` | 3d |
| The app (`ReClaim.war`) | `/opt/tomcat/webapps/` | 3e |

Only the app changes when you update it later (Appendix A). The database and the key stay where they are.

### 3a. Check the server

**Server:** sign in and run each command. If one doesn't give the expected result, stop and fix that first.

| Command | What you want to see | If not |
| :-- | :-- | :-- |
| `java -version` | 17 or higher | The handout says OpenJDK 25, but its sample error came from Java 11. ReClaim can't run on 11, so ask the instructor. |
| `ls /opt/tomcat/lib \| grep -i mysql` | a `mysql-connector-j-….jar` | See the driver note in 3d. |
| `ls -ld /opt/tomcat/conf` | that you can write to it | You can't do 3c: the AI will be off on Escriva and you'll use the no-AI script. Everything else still works. |
| `ps aux \| grep -o 'catalina.base=[^ ]*'` | `catalina.base=/opt/tomcat` | Use the folder it shows instead of `/opt/tomcat` everywhere below. |
| `curl -sI https://generativelanguage.googleapis.com \| head -1` | a line starting with `HTTP` | Escriva can't reach Google, so the AI won't work there. Carry on anyway: Step 4 will confirm it and send you to the no-AI script. |

### 3b. Create the database and load the demo data

1. **PC:** make your own copy of the database setup file in your home folder (outside the project, so the password you put in it can't be committed), and open it:

   ```powershell
   Copy-Item db\setup-local.sql "$HOME\setup-local.sql"
   notepad "$HOME\setup-local.sql"
   ```

   Change `'Password'` to a strong password and save. Write the password down somewhere safe: 3d needs it.
2. **PC:** make a copy of the laptop's database, the demo data from Step 1, and upload it with the two scripts:

   ```powershell
   & "C:\Program Files\MySQL\MySQL Server 26.7\bin\mysqldump.exe" -u root -p --single-transaction --result-file="$HOME\reclaim-demo.sql" reclaim
   scp "$HOME\setup-local.sql" "$HOME\reclaim-demo.sql" db\demo-reset.sql <login>@172.16.10.146:~/
   ```

   `reclaim-demo.sql` holds every account, report and AI number from the laptop, including the demo password hashes. `demo-reset.sql` is for Step 5.
3. **Server:** run these. Each asks for the MySQL password from the handout.

   ```sh
   mysql -u <mysql-login> -p < setup-local.sql              # creates the empty reclaim database and the app's database user
   mysql -u <mysql-login> -p reclaim < reclaim-demo.sql     # creates the tables and fills them with the demo data
   rm ~/setup-local.sql                                     # it holds the database password, and other students can read it
   ```

   - If it complains about `GTID_PURGED`, make the copy again with `--set-gtid-purged=OFF` added to the `mysqldump` line, upload it, and rerun the second line.
   - If it says access denied, your MySQL login can't create databases or tables: ask the instructor.
   - Running the second line again later **replaces every table** on the server with the laptop's copy. That's a full reset, AI work included. For an ordinary reset after a rehearsal, use Step 5 instead.

### 3c. Add the AI key on Escriva

The app reads its key from exactly one place: the `conf` folder of the Tomcat it runs in, `/opt/tomcat/conf/` on Escriva. Skip this part if 3a showed that folder isn't writable.

1. **PC:** copy the laptop's own settings file and open it:

   ```powershell
   Copy-Item "C:\Users\alxvlo\Downloads\apache-tomcat-9.0.121\conf\smartmatch.properties" "$HOME\smartmatch-escriva.properties"
   notepad "$HOME\smartmatch-escriva.properties"
   ```

2. Change **only** these lines:
   - `apiKey=`: the new Escriva key.
   - `daily.cap=50`: enough for the AI test, the rehearsals and the demo, and never above the limit AI Studio shows for the key. Smart Search stops using the AI once 20 or fewer calls are left today, so don't go lower.

   Leave everything else exactly as it is, above all `embed.model` and `embed.dimensions`. Each saved embedding is labelled with the model that made it, and Smart Search ignores embeddings from a different model. With a different model, Smart Search finds nothing in the demo data, even when the AI works.
3. **PC, then server:**

   ```powershell
   scp "$HOME\smartmatch-escriva.properties" <login>@172.16.10.146:~/smartmatch.properties
   ```

   ```sh
   cp ~/smartmatch.properties /opt/tomcat/conf/ && rm ~/smartmatch.properties
   ```

No restart is needed: the app notices when the file appears or changes.

### 3d. Put the database connection in the app

The app reaches MySQL through a connection pool named `jdbc/reclaim`. On Escriva you define it inside your own app, in `web/META-INF/context.xml`. **PC:** open that file and replace its contents with this, putting in the password from 3b:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<Context path="/ReClaim">
  <Resource name="jdbc/reclaim" auth="Container" type="javax.sql.DataSource"
            driverClassName="com.mysql.cj.jdbc.Driver"
            url="jdbc:mysql://localhost:3306/reclaim?useSSL=false&amp;allowPublicKeyRetrieval=true&amp;characterEncoding=UTF-8"
            username="reclaim_app" password="THE_PASSWORD_FROM_3B"
            maxTotal="20" maxIdle="5" maxWaitMillis="10000" validationQuery="SELECT 1" testOnBorrow="true"/>
</Context>
```

Git ignores this file, so the password isn't committed. Don't force-add it.

**Driver note.** If 3a found no MySQL driver in `/opt/tomcat/lib`, copy `mysql-connector-j-*.jar` from `C:\Users\alxvlo\Downloads\apache-tomcat-9.0.121\lib` into `web\WEB-INF\lib`, and don't commit it. *(Unverified: Tomcat's documentation says the driver belongs in `tomcat/lib`, so it may not find the copy in `WEB-INF/lib`. If the log shows `Cannot load JDBC driver class`, ask the instructor to put the jar in `/opt/tomcat/lib`.)*

### 3e. Build and upload the app

1. **PC:** build the app file, `dist\ReClaim.war`. In NetBeans: right-click the project → **Clean and Build**. Or in PowerShell, from the project folder (`ant` isn't on this laptop's PATH):

   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"
   & "C:\Program Files\Apache NetBeans\extide\ant\bin\ant.bat" clean dist
   ```

2. **PC:** upload it.

   ```powershell
   scp dist\ReClaim.war <login>@172.16.10.146:~/
   ```

3. **Server:** put it into Tomcat and watch the log while it starts.

   ```sh
   cp ~/ReClaim.war /opt/tomcat/webapps/
   tail -f /opt/tomcat/logs/catalina.out        # press Ctrl+C to stop watching
   ```

   After a few seconds the log should show a line like `Deployment of web application archive [.../ReClaim.war] has finished`.
4. **PC:** set `web/META-INF/context.xml` back to its two-line version:

   ```xml
   <?xml version="1.0" encoding="UTF-8"?>
   <Context path="/ReClaim"/>
   ```

   If you leave the Escriva version there, the laptop copy (Plan B) will try to use Escriva's password the next time you build it.

### 3f. Check the deployed site

1. Open `http://172.16.10.146:8080/ReClaim/` *(unverified: the handout gives no port, and 8080 is Tomcat's default)*. Write the address that works here: ______________________. The demo scripts' cheat sheets assume the one above, so correct them if it differs.
2. Log in as `student@reclaim.test` / `password123`. The board shows the same reports as the laptop, with No. 0124 at the top.
3. Board, lower search box `Casio`, open **Casio scientific calculator**. If the key went in (3c), **Possible matches** shows the same suggestion as on the laptop. If not, see "Problems while deploying" below.

**Never run `scripts/smoke-m2.ps1` against Escriva.** It creates test accounts and reports on every run, and it temporarily replaces `smartmatch.properties`.

---

## Step 4. Test whether the AI works on Escriva

**What this does for the demo:** it decides which script you use. Two of the demo's 14 scenes depend on the AI: Smart Search and Possible matches. Run this test now, and again on the day (Step 6), because the AI can work one day and not the next.

> **Don't press "Find matches again" on Escriva**, not in this test and not in rehearsal. The Casio's text hasn't changed, so the app only redoes the AI's ranking step. If that step fails, the app replaces the saved AI suggestion with a plain text-similarity one: no confidence, no reason.

**Test 1. Is the AI switched on?** As admin, click **Smart Match**.
- Pass: green "Smart Match is on".
- Fail: yellow "Smart Match is off: no AI key is configured". The key file isn't on Escriva (3c). **Stop here** and use the no-AI script.

**Test 2. Can Escriva reach the AI?** As student, click **Smart Search**, keep **I lost something**, type exactly `silver calculator, lost after my exam in room 304`, leave Where and When empty, press **Find matches**, and count the seconds.
- Pass: "Closest found items", cards with a gold "% match", the silver calculator at or near the top.
- Fail: a grey box, "The AI is not available right now, so these are keyword matches". Escriva couldn't use the AI.
- Half-pass: "Nothing matches yet." with **no** grey box. The AI works, but `embed.model` or `embed.dimensions` on Escriva differ from the laptop's. Fix 3c and run Test 2 again.

Test 2 checks the AI connection Smart Search uses. The background matching (when you file the umbrella on stage) uses the same Google key, so it very likely works when Test 2 passes *(unverified: it uses a different model with its own limits)*. Nothing in either script waits for it.

### Which script to use

| Result | Use | Then |
| :-- | :-- | :-- |
| Both pass | `docs/demo-script.md`, "AI on" | Nothing. Test 2 also warmed up the search: the site remembers it, so on stage it answers instantly. |
| Test 1 fails | `docs/demo-script.md`, "AI off" | Nothing. The AI is already off. |
| Test 2 fails | `docs/demo-script.md`, "AI off" | Turn the AI off [owner] (below). |

**Why turn a broken AI off instead of leaving it on.** A half-working AI doesn't fail quickly. Smart Search waits for Google for up to about 20 seconds before it gives up and shows keyword results, which is a long silence on stage. With the AI off, the site goes straight to keyword results, and the "AI off" path of the script expects exactly that.

**Server:** to turn it off, move the key file out of the way. To turn it back on, move it back. Neither needs a restart.

```sh
mv /opt/tomcat/conf/smartmatch.properties ~/smartmatch.properties.off      # off: the Smart Match page now says "Smart Match is off"
mv ~/smartmatch.properties.off /opt/tomcat/conf/smartmatch.properties      # back on
```

---

## Step 5. Rehearse, and reset after every run

**What this does for the demo:** practice, plus the screenshots for Plan C. Each run uses up the calculator: it ends RETURNED, with an approved claim and a filed "Black umbrella". The reset puts it back, so the next run, and the real demo, starts the same way.

1. Run the chosen script on Escriva with a stopwatch, saying the lines out loud. From the presentation room if you can: the room's network is part of the test.
2. During one run, take a screenshot of each scene (Plan C).
3. After **every** run, reset [owner]. **Server:**

   ```sh
   mysql -u <mysql-login> -p reclaim < demo-reset.sql
   ```

   It deletes only the claims on the demo calculator, sets the calculator back to open and not checked in, and marks the "Black umbrella" reports as removed. It doesn't touch the AI's saved work, any other report, any account or the activity log, and it's safe to run twice.

   - **Check its output:** one row, `status` OPEN, `verified` 0, `claims` 0, `suggestions` above 0.
   - `suggestions` 0 means the AI's work isn't in Escriva's database: redo 3b steps 2 and 3.
4. Rehearse twice. Read the other script once, in case the test result changes on the day.

If you rehearse on the laptop instead, reset it the same way. **PC:**

```powershell
& "C:\Program Files\MySQL\MySQL Server 26.7\bin\mysql.exe" --commands -u root -p -D reclaim -e "source C:/Users/alxvlo/Documents/NetBeansProjects/ReClaim/db/demo-reset.sql"
```

**On the morning of the demo, reset Escriva once more**, even if nobody rehearsed. The demo accounts use `password123` on a site anyone on campus can open, so someone else may have used the calculator.

---

## Step 6. On the day, 30 minutes before

**What this does for the demo:** you walk on with the site open, the right script in hand, and nothing to type except what the script says.

- [ ] **Network.** The laptop is on the campus network in the room (Escriva can't be reached from a phone hotspot). The Escriva address opens the ReClaim login page with its navy bar and styling. Unstyled means the room can't reach the internet (the styling comes from a CDN): the demo still works, it just looks plain. If the address doesn't load at all, use Plan B (below).
- [ ] **AI test, again** (Step 4, Tests 1 and 2). Check that the result still matches the script you rehearsed. If it changed, switch scripts. If the AI worked before and fails now, ask the owner to turn it off (end of Step 4).
- [ ] **Three windows**, each logged in as one role. Each window keeps its own login, so you never log in or out on stage:

  | Window | Open it with | Log in as |
  | :-- | :-- | :-- |
  | Student | Chrome, normal window | `student@reclaim.test` |
  | Staff | Chrome, *New Incognito window* (Ctrl+Shift+N) | `staff@reclaim.test` |
  | Admin | Microsoft Edge | `admin@reclaim.test` |

  All passwords are `password123`. Zoom each window to 125% (Ctrl and +).
- [ ] **The calculator is untouched.** Student window, board, lower search box `marker`, open the silver calculator. It shows "Awaiting custody desk check" and a **Claim this item** button. If not, ask the owner to reset (Step 5).
- [ ] **Park each window:** Student on **Board**, Staff on **Claims queue**, Admin on **Activity log**.
- [ ] **Screenshots open:** the three AI ones (Step 2), plus the Plan C set.
- [ ] **Plan B ready:** on the laptop, MySQL and Tomcat running, `http://localhost:8080/ReClaim/` opens. Leave it in the background.
- [ ] **5 minutes before:** click any navbar link in each window. A login expires after 30 minutes idle.
- [ ] Phone on silent, notifications off, other apps closed.

**Plan B, if Escriva won't load:** open the three windows on `http://localhost:8080/ReClaim/` instead, and run the AI test (Step 4) there. The laptop can usually reach the AI, so you'll probably use the AI script. Say at the start: "The class server isn't reachable from this room, so I'm running the same build on this laptop."

**Plan C, if both fail:** present the screenshots in order, saying the script's lines.

---

## After the demo [owner]

- If you turned the AI off, you can leave it off, or move the file back (end of Step 4).
- Once grading is over: in admin **Accounts**, suspend the demo student and staff accounts (the app can't change passwords, and `password123` is public), and revoke the Escriva key in Google AI Studio.
- Delete the copies that hold secrets. **PC:** `Remove-Item "$HOME\reclaim-demo.sql", "$HOME\setup-local.sql", "$HOME\smartmatch-escriva.properties"`. **Server:** `rm ~/reclaim-demo.sql`.
- You can run `scripts\smoke-m2.ps1` on the laptop again.

---

## When something goes wrong during setup

### Problems while deploying

The server's log is `/opt/tomcat/logs/catalina.out`. Read it with `less /opt/tomcat/logs/catalina.out` (press `G` to jump to the end and `q` to quit).

| What you see | Likely cause | Fix |
| :-- | :-- | :-- |
| `UnsupportedClassVersionError` in the log | The server's Java is older than 17 | Ask the instructor. ReClaim needs Java 17 or newer. |
| `Cannot load JDBC driver class 'com.mysql.cj.jdbc.Driver'` | Tomcat can't find the MySQL driver | See the driver note in 3d. |
| A "service unavailable" (503) page after signing in | The app can't reach the database | Check the password in `context.xml` against 3b (it must be in the WAR you uploaded), and that MySQL is running. |
| A 404 at `/ReClaim/` | The app isn't deployed | Check that `ReClaim.war` is in `/opt/tomcat/webapps` and look for errors in the log. |
| Pages show without any styling | The browser can't reach the jsDelivr CDN, where the styling comes from | Use a network with internet access. The site works either way. |
| No match panel on item pages | The AI is off, or the demo data didn't load | `/admin/smartmatch` says whether it's on (3c). If it's on, redo 3b steps 2 and 3. |
| The board is empty or has only 4 reports | `schema.sql`/`seed.sql` were loaded instead of the demo copy | Redo 3b steps 2 and 3. |

### When the AI doesn't work

Smart Match is an extra. Filing reports, the board, keyword search, claims and the admin pages never depend on it, and each part falls back on its own:

| What goes wrong | What the app does |
| :-- | :-- |
| No `smartmatch.properties`, or the key is blank or still `YOUR_…` | Smart Match is off. Item pages have no match panel, and Smart Search answers with keyword matches. |
| The key is installed but Google can't be reached | Every call waits for its timeout (`timeout.ms`) before failing, and Smart Search also waits for the next call slot (`call.delay.ms`). With `timeout.ms=20000`, a new search can take over 20 seconds before it shows keyword matches. If it stays that way, turn the AI off (Step 4). |
| The ranking call fails (timeout, HTTP 429, a reply that isn't JSON, daily cap reached) | The report still gets its 3 closest items by text similarity, saved without a confidence or a reason. This **replaces** any earlier AI suggestion for the same pair, and the job counts as finished, not failed. That's why you don't press "Find matches again" on Escriva. |
| The embedding call fails | That report stays unmatched and isn't retried automatically. Staff press **Find matches again** once the AI is back. |
| Smart Search can't use the AI (it's off or failing, or 20 or fewer calls are left today) | Smart Search shows keyword matches (any word, best first) under a grey note. |
| The model returns an item it wasn't given | That item is dropped before anything is saved. |
| HTTP 429 or 503 from Google | All AI calls pause for the `Retry-After` time (or `cool.default.ms`), then resume. |
| More than 50 reports waiting to be matched | The report is saved, but its match job is dropped. Staff press **Find matches again**. |

`/admin/smartmatch` shows the call count, any cool-down, and the finished, failed and dropped jobs, so you can tell which of these is happening.

### Things to watch

- **A restart resets the daily count.** The count of calls made today is kept in memory, so it goes back to zero when Tomcat restarts and whenever `smartmatch.properties` changes (including turning the AI off and on). After several restarts in one day, the app can go over `daily.cap`, and Google's own limit then answers with 429s, which the app handles as failed calls. A restart also makes the site forget the warmed-up Smart Search, so the first search after it is slower.
- **Leftover descriptors.** A file at `conf/Catalina/localhost/ReClaim.xml` overrides the WAR. NetBeans leaves one behind when it deploys, so if a server has one, delete it.
- **Backups.** Back up the database with `mysqldump --single-transaction reclaim`. Back up `smartmatch.properties` and the `context.xml` that holds the password separately, since they contain the secrets.

---

## Appendix A. Updating the app later

Repeat 3d and 3e: the app needs the Escriva `context.xml` every time you build it for the server, and you set it back afterwards. Your data stays in MySQL and the key stays in `conf`. If Tomcat doesn't pick up the new WAR, it needs a restart, which on Escriva you have to ask the instructor for. On a server you control: stop Tomcat, delete `webapps/ReClaim` and `work/Catalina/localhost/ReClaim`, and start it again. No data is lost.

## Appendix B. Deploying without the demo data, or to another server

**Without the demo data** (a clean site, e.g. after grading): follow Step 3, but in 3b skip the `mysqldump` line, upload `db\schema.sql` and `db\seed.sql` instead of `reclaim-demo.sql`, and on the server run:

```sh
mysql -u <mysql-login> -p < setup-local.sql          # creates the reclaim database and the app's database user
mysql -u <mysql-login> -p reclaim < schema.sql       # creates the tables
mysql -u <mysql-login> -p reclaim < seed.sql         # adds the three starting accounts (password123: suspend them once real accounts exist)
```

In 3c, start from `smartmatch.properties.example` instead of the laptop's file. Put the key in `apiKey`, set `daily.cap` to at most the limit AI Studio shows for the key, and keep `call.delay.ms=6000`. Don't copy your everyday local database to a server: it's full of smoke-test accounts and reports.

**On a server you control** (your own Tomcat 9, JDK 17 or newer, MySQL 8 or newer), the steps are the same, except:

- **Keep the database password out of the WAR.** Put the MySQL driver jar in `<tomcat>/lib`, and put the `<Resource …/>` element from 3d inside `<Context>` in `<tomcat>/conf/context.xml`. Leave the WAR's `context.xml` as the two-line version. On Windows, `pwsh scripts\configure-tomcat.ps1` does both for you.
- **Lock down the key.** Only the account Tomcat runs as should be able to read it. On Linux: `chown tomcat:tomcat <tomcat>/conf/smartmatch.properties`, then `chmod 600 <tomcat>/conf/smartmatch.properties`.
- **MySQL on another machine.** `setup-local.sql` creates `'reclaim_app'@'localhost'`. If MySQL runs on a different machine from Tomcat, create the user for the Tomcat host instead (for example `'reclaim_app'@'10.0.0.%'`) with the same grants, use that host in the URL, and set `useSSL=true` so the password isn't sent unencrypted.
- **Address.** The app is at `http://<server>:8080/ReClaim/`. For HTTPS or another port, configure Tomcat's connector or put a reverse proxy in front of it.

## Appendix C. What `db/demo-reset.sql` must do

These were written before the script and haven't been checked against a database yet. To check: rehearse on the laptop, run the reset, and confirm each line.

1. The silver calculator ends OPEN, not verified, with no claims.
2. The AI's saved work is unchanged: the Casio page still shows the same Possible matches.
3. The demo student's "Black umbrella" reports become REMOVED with the reason "Demo reset", and filing `Black umbrella` again the same day works.
4. Nothing else changes: other reports, accounts and the activity log stay as they were.
5. Running it twice is harmless, and on a database without the demo data it changes nothing.
6. It never deletes a report or an account.
