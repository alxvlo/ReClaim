# ReClaim: Put It on the OpenShift Developer Sandbox

Written 2026-11-30 as a single A-to-H checklist, and corrected the same day after the steps were followed on a real Sandbox. This is the course bonus: ReClaim running on a public `https://` address on Red Hat's free OpenShift Developer Sandbox. The design is in `docs/superpowers/specs/2026-11-30-openshift-deploy-design.md`.

**What has been tried.** On 2026-11-30 Steps B to G were followed on a real Sandbox (the console says "Red Hat OpenShift Service on AWS", OpenShift 4.22), and the screens below are what it really looked like. The site came up and these checks passed from a laptop: the login page over https, plain `http://` redirecting to `https://`, the three demo logins, a student getting 403 on `/staff/claims`, the sample reports on the board, a `Secure` session cookie, and a pod log with no password in it. Step H (the AI) was followed too: with the key in the secret `reclaim-ai`, the admin Smart Match page said "Smart Match is on", and pressing **Find matches again** on the four sample reports made 7 real Gemini calls, with 4 matches finished, 0 failed and no cool-down. Not yet tried on the Sandbox: filing a report, deleting the pods to see the data survive, and the Manila-time check (Step G, checks 3, 4, 5 and 8). Steps that rely on a guess are marked *(unverified)*. When one turns out wrong, fix it here.

**Changed on 2026-11-30.** The image no longer keeps the WAR's own database pool and driver, and the database lost one column. A Sandbox set up earlier needs the migration in "Updating an existing Sandbox install". Neither change has been tried on the real Sandbox.

**How to read it.** Do the steps in order, A to G (H is optional). Each step ends with **You should see**. If you don't see it, go to "When something goes wrong" at the bottom, or copy the exact words on the screen when you ask for help. The console is slow: a page can show grey bars or a spinner for 5 to 10 seconds. Wait before clicking again.

At the end you'll have:

- a public `https://...` address that shows the ReClaim login page;
- a real MySQL database behind it, with the three demo accounts and four sample reports;
- the AI (Smart Match) switched off, unless you do the optional Step H.

---

## How it fits together (one minute)

OpenShift runs programs in **containers**, small sealed boxes. Three things matter here:

| Piece | What it is | In this project |
| :-- | :-- | :-- |
| **Dockerfile** | A recipe: "start from Tomcat, add the MySQL driver, compile ReClaim, copy the settings". | `Dockerfile` in the repo. OpenShift reads it and builds the app on its own servers, so **you don't need Docker for any step below**. |
| **Secret** | A place OpenShift keeps passwords, so they are not in the code. | The database password lives in the secret OpenShift makes for MySQL. The app reads it as `DB_PASSWORD`. |
| **Route** | The public address of the app. | OpenShift gives you an `https://...` address. |

The settings the app needs from OpenShift (you set them in Step F):

| Variable | Needed? | Meaning | Where it comes from |
| :-- | :-- | :-- | :-- |
| `DB_HOST` | yes | Where MySQL is | the value `mysql` (the database's service name) |
| `DB_USER` | yes | Database user | the MySQL secret, key `database-user` |
| `DB_PASSWORD` | yes | Database password | the MySQL secret, key `database-password` |
| `DB_NAME` | no (default `reclaim`) | Database name | the MySQL secret, key `database-name` |
| `DB_PORT` | no (default `3306`) | Database port | leave it out |

If `DB_HOST`, `DB_USER` or `DB_PASSWORD` is missing, the app stops at start-up and its log says which one (seen for real: `ReClaim: DB_HOST is not set (see docs/openshift-setup.md)`). That is on purpose: it's easier to read than a half-working site.

The password is also kept out of the log on purpose. Tomcat prints its Java options when it starts, and anyone in the project can read the log, so the settings go through the environment and not through Java options. The app and the database use Manila time (`-Duser.timezone` in `openshift/setenv.sh`, `connectionTimeZone` in `openshift/context.xml`; the database half is *(unverified)* on a real MySQL pod).

---

## What we did, in plain words (the whole story)

This is how ReClaim got onto the Sandbox, in the order it happened. The clicks for each part are in Steps A to H below.

1. **We got a free space on Red Hat's cloud.** Red Hat gives students a "Developer Sandbox": a small slice of a big shared computer, free for 30 days. We made a free account (a phone code, no card) and pressed **Try it** on the OpenShift card. That opened the control panel, called the **console**, with one empty **project** already made for us. A project is just a folder that keeps all our parts together.
2. **We put the database in first.** ReClaim needs MySQL to remember accounts, reports and claims. OpenShift has a ready-made MySQL in its catalog. We chose the one with permanent storage, so the data survives restarts, named it `mysql`, and named the database `reclaim`. OpenShift made the database user and passwords by itself and locked them in a **Secret**, which is a locked box for passwords. Nobody typed them and nobody has to see them.
3. **We made the tables.** A new database is empty. We opened a terminal inside the database's **pod** (a pod is one running copy of a program) and ran our two SQL files. `schema.sql` builds the five tables. `seed.sql` adds the three demo accounts and four sample reports.
4. **We told OpenShift where our code is.** In **Import from Git** we gave the GitHub address and the branch. OpenShift downloaded the code, read our `Dockerfile` (a recipe: start from Tomcat, add the MySQL driver, compile ReClaim, copy the settings) and built a ready-to-run package called an **image**. That took about a minute. We had to change three wrong defaults on the way: use the Dockerfile (not "Builder Image"), use a plain Deployment (not "Serverless"), and name it `reclaim`. OpenShift also made the public https address, called a **route**, with the padlock switched on.
5. **We connected the app to the database.** At first the app stopped on purpose, because it had no database settings. Its log said `DB_HOST is not set`, which is the message we wrote for exactly that case. We gave it four settings: the database's address (`mysql`), and the database name, user and password, all taken from that same Secret so the password is never copied by hand. The app restarted and worked. (We paused the app first, because while it was crashing the console kept wiping the form.)
6. **We checked it from the outside.** We opened the public address from a laptop: the login page came up over https, plain `http://` jumped to `https://`, all three demo accounts logged in, a student was blocked from staff pages (403), and the app's log held no password.
7. **The AI goes in the same way.** The Gemini key goes in a second Secret, `reclaim-ai`, and the app receives it as the setting `GEMINI_API_KEY`. When the app starts it writes its own AI settings file from that key. The admin page then says "Smart Match is on". This is Step H.

Words you will hear: **console** (the control panel), **project** (the folder), **pod** (one running program), **deployment** (the thing that keeps the pod running), **image** (the built package), **route** (the public address), **secret** (the locked box for passwords), **build** (turning our code into the image).

---

## What the console looks like (read this once)

This is the newer console. It has **no Developer view and no "+Add" page**. Where things are:

- **Left menu** (under a box called **Core platform**): Home, Favorites, **Ecosystem**, **Workloads**, Virtualization, Migration, Serverless, Networking, Storage, **Builds**, Pipelines, Observe, User Management, Administration. Click a name to open its sub-menu.
- **Ecosystem** has **Software Catalog**, Installed Operators and Helm. **Workloads** has **Topology**, Pods, **Deployments**, **DeploymentConfigs**, StatefulSets, **Secrets**, ConfigMaps and more.
- **Top bar**, right side: an apps grid, a **+** button called **Quick create** (menu: Import YAML, **Import from Git**, Container images), a `>_` command-line terminal, a `?` help menu, and your user name.
- Under the top bar, a **Project:** box. Yours is named after your user, ending in `-dev` (for example `yourname-dev`). Keep it selected.

Use these exact paths in the steps below.

---

## Before you begin

### What you need

- A Red Hat account (free). Sign-up asks for a **phone number to verify**. No credit card is needed.
- The project on GitHub. Step A says whether OpenShift can read it as it is or needs a token.
- About 45 minutes the first time. Two browser tabs: GitHub and OpenShift.

### The 30-day clock

The Sandbox **lasts 30 days from the day you start it**, then it is deleted (see "When the Sandbox expires" below). The Sandbox page shows "Your free trial expires in 30 days". Started on 2026-11-30, it ends around 2026-12-30. If the defense is later than that, start it later.

### Two facts about the Sandbox

- Red Hat says pods are **deleted automatically after running 12 hours in a row**, and adds "you simply need to start a new pod". So the app and the database may be switched off when you come back. Do the check in "Before the defense" below. A database on **temporary storage** would lose its data each time that happens, which is why Step C uses the persistent one.
- The Sandbox has limits on memory and storage. The console shows them.

---

## Step A. Can OpenShift read your repo? (5 min)

The OpenShift files are on the branch **`feat/openshift-deploy`** (pushed 2026-11-30). Open the repo on GitHub, switch to that branch, and check that `Dockerfile` is there. Once the branch is merged into `main`, use `main` in Step E.

Then check whether the repo is public: open its address in a private browser window. If you can see the files without logging in, it is **public**, and OpenShift can download it with no token. **Skip A2 and leave the Source Secret empty in Step E.** (On 2026-11-30 the repo was public, and the build worked this way.)

### A2. Only if the repo is private: make a read-only token

A private repo can't be downloaded without permission. Give OpenShift a token that can only read this one repo:

1. On GitHub, click your picture (top right), **Settings**, then **Developer settings** (bottom of the left menu), **Personal access tokens**, **Fine-grained tokens**, **Generate new token**. *(unverified: the menu names)*
2. Token name `openshift-reclaim`. Expiration **30 days**.
3. Repository access: **Only select repositories**, then choose `ReClaim`.
4. Under **Repository permissions**, set **Contents** to **Read-only**. Leave the rest alone.
5. Click **Generate token** and copy it. GitHub shows it only once.

Keep the token to yourself: paste it only into OpenShift in Step E, never into chat, a document or a commit. Delete the token on GitHub after grading.

**You should see:** `Dockerfile` on the `feat/openshift-deploy` branch, and (private repo only) a long token on screen, copied.

---

## Step B. Start the Sandbox (10 min)

1. Go to `https://developers.redhat.com/developer-sandbox` and click **Start your sandbox for free**.
2. Log in with your Red Hat account (or create one) and enter the code sent to your phone.
3. You land on `sandbox.redhat.com`: "Welcome, <your name>", "Your free trial expires in 30 days", and a **Catalog** of cards (OpenShift, Dev Spaces, Ansible Automation Platform, OpenShift Virtualization, and more).
4. On the **OpenShift** card, click **Try it**. The console opens in a **new browser tab**.

**You should see:** a page titled with your project name (for example `yourname-dev`), the word **Active** beside it, and a "Getting started resources" box. Everything below happens in this tab.

---

## Step C. Add MySQL (5 min)

1. In the left menu click **Ecosystem**, then **Software Catalog**.
2. In the box "Filter by keyword" type `mysql`.
3. Click the card named **MySQL** ("MySQL database service, with persistent storage"). **Not** "MySQL (Ephemeral)": that one loses its data when its pod is replaced.
4. A panel opens on the right. Click **Instantiate Template**.
5. Fill in the form. Leave everything not listed as it is:

| Field | Value |
| :-- | :-- |
| Database Service Name | `mysql` |
| MySQL Connection Username / Password / root user Password | leave empty (they are generated) |
| MySQL Database Name | change `sampledb` to `reclaim` |
| Volume Capacity | `1Gi` (the default) |
| Version of MySQL Image | `8.0-el8` (the default) |

6. Click **Create**.

**You should see:** the **Topology** page (Workloads, Topology) with a circle showing the MySQL dolphin and a label `DC mysql`. ("DC" means DeploymentConfig; the banner about DeploymentConfigs being deprecated is harmless.) Click the circle. The panel on the right shows **Resources**, **Pods**, and a pod named like `mysql-1-xxxxx` with the status **Running**.

---

## Step D. Create the tables (5 min)

1. In that panel, click the pod name (`mysql-1-xxxxx`). Open its **Terminal** tab. You should get a prompt like `sh-4.4$`.
2. Click inside the black area once, so it has focus.
3. Load the tables. Type the first line below, then paste the **whole contents of `db/schema.sql`** from your laptop (open the file, select all, copy), then type `EOF` on its own line and press Enter:

   ```sh
   mysql -h 127.0.0.1 -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE" <<'EOF'
   ```

   The terminal may look messy while the text goes in. That is only how it draws fast input. The pod already knows `MYSQL_USER`, `MYSQL_PASSWORD` and `MYSQL_DATABASE` (checked on the real pod).
4. Do the same with **`db/seed.sql`** (the three demo accounts, password `password123`, and four sample reports).
5. Check:

   ```sh
   mysql -h 127.0.0.1 -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE" -e "SHOW TABLES; SELECT email FROM users;"
   ```

**You should see:** a warning line "Using a password on the command line interface can be insecure" (normal), then five tables (`activity_logs`, `claims`, `item_reports`, `match_suggestions`, `users`) and three emails (`student@`, `staff@`, `admin@reclaim.test`). If an `ERROR` line appears instead, the paste was cut off; run the check again to see what's missing and paste the missing file again.

Skip `db/seed-demo.sql`. Its 120 reports come without the AI's numbers, so Smart Search can't find them. For the demo, file a report or two yourself.

Use `schema.sql` and `seed.sql` here, not `db/install.sql`. The Sandbox's MySQL already has its database and its login, made by OpenShift in Step C, so the app uses those and doesn't need the `reclaim_app` login that `install.sql` creates.

---

## Step E. Add the app (10 min)

1. Click the **+** (**Quick create**) button in the top bar, then **Import from Git**.
2. Fill in the form. The page grows as you go:

| Field | Value |
| :-- | :-- |
| Git Repo URL | your repo address, for example `https://github.com/yourname/ReClaim.git`. A green **Validated** appears. |
| Show advanced Git options, then **Git reference** | `feat/openshift-deploy` (use `main` once the branch is merged) |
| Source Secret (same advanced box) | leave empty for a public repo. For a private repo: **Create new Secret**, name `github-token`, authentication type **Basic Authentication**, username = your GitHub username, password = the token from A2 *(unverified: the labels)* |
| Import Strategy | the console picks **Builder Image** and says "Unable to detect the Builder Image". Click **Edit Import Strategy** and choose the **Dockerfile** card. |
| Dockerfile path | type `Dockerfile`. A green **Validated** appears. |
| Application name and Name | both `reclaim` (the form fills in a name like `re-claim-git`; change both) |
| Build option | `BuildConfig` (leave) |
| Resource type | the default is **Serverless Deployment**. Change it to **Deployment**. (Serverless scales the app to 0 when idle.) |
| Target port | `8080` (filled in from the Dockerfile) |
| Create a route | ticked (leave) |
| Show advanced Routing options | **Secure Route** is already ticked, TLS termination **Edge**, insecure traffic **Redirect**. Leave them. |

3. Click **Create** (it stays grey until the Dockerfile path is valid).

**You should see:** a green toast "Resource added: Deployment created successfully" with the **public address** of the app (it looks like `https://reclaim-<project>.apps.<cluster>.openshiftapps.com`; write it down), and then the **Topology** page. The build runs in the background. In the left menu open **Builds**, then **Builds**: a build `reclaim-1` goes to **Complete**, in about a minute (51 seconds on 2026-11-30). The app then starts **and stops with an error**. That's expected: it doesn't know the database yet. Open its pod's **Logs** tab; they say `ReClaim: DB_HOST is not set`. Step F fixes it.

---

## Step F. Tell the app where the database is (10 min)

**First, a trap.** While the app keeps crashing, the console refreshes the form below by itself and **wipes what you typed**. So stop the crashing first:

1. **Scale the app to 0.** Workloads, **Deployments**, click `reclaim`. On the **Details** tab choose **Actions**, then **Edit Pod count**, press **−** until it says `0`, and **Save**.
2. **Set the variables.** Open the **Environment** tab. Under **Single values (env)** add four rows:
   - First row: Name `DB_HOST`, Value `mysql`.
   - Click **Add from ConfigMap or Secret**. In the new row type the Name `DB_NAME`. Click **Select a resource**, type `mysql` in its search box, and pick the secret called exactly `mysql` (**not** `mysql-persistent-parameters-...`). Click **Select a key** and pick `database-name`.
   - Repeat with Name `DB_USER`, key `database-user`.
   - Repeat with Name `DB_PASSWORD`, key `database-password`.

| Name | Value |
| :-- | :-- |
| `DB_HOST` | type `mysql` |
| `DB_NAME` | secret `mysql`, key `database-name` |
| `DB_USER` | secret `mysql`, key `database-user` |
| `DB_PASSWORD` | secret `mysql`, key `database-password` |

   The keys in the list are `database-name`, `database-password`, `database-root-password` and `database-user`. Use the **Add from ConfigMap or Secret** link for the last three, so the password is never typed anywhere you can see it. Scroll down and click **Save**: a green bar says "Successfully updated the environment variables."
3. **Scale the app back to 1.** Back on the **Details** tab, click the small up arrow beside the grey **Scaled to 0** ring.

**You should see:** the ring turns solid blue and says `1 Pod`. On the **Pods** tab the pod is **Running**, `1/1`, with 0 restarts. Its **Logs** tab shows about 44 lines ending with "Server startup in ... milliseconds", and **no password and no errors**.

---

## Step G. Open it and check it works (5 min)

The address is in the green toast from Step E. To find it again: Workloads, **Topology**, click the `reclaim` circle, and in the panel on the right stay on the **Resources** tab and scroll to **Routes**. The **Location** line is the address; the little arrow-box icon beside it opens it and the copy icon copies it. (The circle itself also has a small arrow-box icon in its top-right corner that opens the same address. **Networking**, **Routes** lists it too.) If the address starts with `http://`, the route isn't secure. Open **Networking**, **Routes**, `reclaim`, **Actions**, **Edit Route**, tick **Secure Route**, choose TLS termination **Edge** and insecure traffic **Redirect**, and save. *(unverified: the route came out secure by default, so this was not needed)*

Open the address and check:

| # | Check | You should see | Tried on the Sandbox? |
| :-- | :-- | :-- | :-- |
| 1 | The address starts with `https://` | the ReClaim login page ("Log in") | yes, 2026-11-30 |
| 2 | Log in as `student@reclaim.test` (password `password123`), then `staff@reclaim.test`, then `admin@reclaim.test` | each role's own pages. As the student, opening `/staff/claims` gives "403". | yes: all three log in, student gets 403 |
| 3 | As the student, file a report | it appears on the board | not yet |
| 4 | Workloads, Pods: open the `reclaim` pod, **Actions**, **Delete Pod**. Wait for the new one. Reload. | your report is still there | not yet |
| 5 | The same with the `mysql` pod | your report is still there (the persistent database keeps it) | not yet |
| 6 | After logging in, look at the address bar; also open the `http://` address | still `https://`; the `http://` address jumps to `https://` | yes |
| 7 | No AI key set: open any item page | no "Possible matches" panel, and nothing is broken | board checked, item page not yet |
| 8 | Look at the time on the report you filed in check 3 (and in the admin's activity log) | Manila time, not 8 hours behind *(unverified)* | not yet |

Write down the address. That is what you give the panel.

---

## Step H. Turn on Smart Match, the AI (10 min)

Skip this if you don't want the AI on the Sandbox. The site works the same without it, only without the "Possible matches" panel.

**How it works, in one line.** The AI key goes in an OpenShift secret, the app reads it as the setting `GEMINI_API_KEY`, and at start-up the app writes its own AI settings file from that key (`openshift/setenv.sh`). The key is never in the code, the image or the log.

1. **Get a Gemini key** from Google AI Studio (`aistudio.google.com`, **Get API key**). Best is a **new** key only for this site, and revoke it after grading (same idea as the Escriva key in `docs/demo-setup.md`: don't reuse your laptop key). Keep it to yourself: paste it only into the form in step 2, never into chat or a document.
2. **Make the secret.** In the left menu: Workloads, **Secrets**, **Create**, **Key/value secret**. Secret name `reclaim-ai`. Key `GEMINI_API_KEY`. Value: paste your key. Click **Create**.
3. **Give the app the key.** Workloads, **Deployments**, `reclaim`, **Environment** tab. Click **Add from ConfigMap or Secret**. Name `GEMINI_API_KEY`, resource `reclaim-ai`, key `GEMINI_API_KEY`. Scroll down and **Save**. The app restarts by itself.
4. **Check.** Log in as `admin@reclaim.test`, open the **Smart Match** page (address `/admin/smartmatch`). You should see a green box: "Smart Match is on. Embeddings: ... Ranking: ...". (Red or yellow with "no AI key is configured" means step 3 didn't take: check the names.)
5. **Let the AI read the sample reports.** The four sample reports have no AI numbers yet. Log in as `staff@reclaim.test`, open each report and press **Find matches again**. Wait about 10 seconds per report (the app spaces AI calls 6 seconds apart on purpose, to stay inside the free limit), then reload. Matching reports now show a "Possible matches" panel to their owner and staff.

If you set the secret up **after** the app was built from an older branch, start a new build first (Builds, `reclaim`, **Actions**, **Start build**), because the code that reads `GEMINI_API_KEY` is part of the image.

---

## Before the defense: check that nothing is switched off

Do this 30 minutes before. The Sandbox can switch pods off (see "Two facts about the Sandbox"), and a switched-off app shows "Application is not available".

1. Open Workloads, **Topology**. Both circles (`mysql` and `reclaim`) should have a solid blue ring.
2. If a circle has no ring, or says 0 pods, scale it up: click it, open its **Details** tab, and press the up arrow beside the pod count. Start `mysql` first, wait for its ring to turn blue, then do `reclaim`. *(unverified for the idle case; the arrow itself worked in Step F)*
3. Open the public address, log in as the student and open the board. If the "Unavailable" page shows, wait a minute and reload: the database may still be starting.
4. If the database was temporary and is empty, repeat Step D.

---

## Updating an existing Sandbox install

This is only for a Sandbox you set up before 2026-11-30. A new install (Steps A to H) needs none of it: Step D already loads the current `db/schema.sql`. **Not tested on the real Sandbox.**

Two things changed. The `item_reports` table lost one column (`academic_term`) that the new code no longer writes, and the old column has no default, so on an old database every new report would fail. And the `Dockerfile` now deletes the WAR's own `META-INF/context.xml` and MySQL driver jar from the image. The app carries its own pool for an ordinary Tomcat, but here the pool built from the `DB_*` variables must be the only `jdbc/reclaim`.

1. **Back up first.** Open the `mysql` pod's Terminal as in Step D and run:

   ```sh
   mysqldump -h 127.0.0.1 -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE" > /tmp/reclaim-backup.sql
   ```

   The file stays inside the pod and goes when the pod is replaced *(unverified: that the pod has `mysqldump`)*. On a Sandbox holding only demo data you can skip this.
2. **Run the migration before the new image starts.** In the same Terminal, as in Step D: type the first line below, paste the whole contents of `db/migrate-2026-11-30.sql`, then type `EOF` on its own line.

   ```sh
   mysql -h 127.0.0.1 -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE" <<'EOF'
   ```

   Between this step and step 3 the old app can't file reports, because it still writes the column that's now gone. Do the two close together.
3. **Start the new build.** Builds, `reclaim`, **Actions**, **Start build**, from a branch that has the 2026-11-30 changes. When it is **Complete** the app should restart on the new image *(unverified: if the old pod keeps running, delete it under Workloads, Pods)*.
4. **Check.** Log in as `student@reclaim.test` and file a report: it appears on the board. Log in as `admin@reclaim.test`: you land on **Accounts**, and the navbar has only Accounts, Activity log and Smart Match.

---

## When something goes wrong

### I can't find "+Add" or the Developer view

They are gone in this console. Use the **+** (**Quick create**) button in the top bar, and the left-menu paths in "What the console looks like".

### Create is greyed out in Import from Git

The Import Strategy is still **Builder Image**. Click **Edit Import Strategy**, choose **Dockerfile**, and type `Dockerfile` as the Dockerfile path.

### The build fails

Open **Builds**, **Builds**, the failed build, **Logs**. Three likely causes:

- *It can't download the code* (the log mentions authentication, "could not read Username", or "not found"). For a private repo, check the Source Secret from Step E: the token must be unexpired, limited to `ReClaim` with **Contents: Read-only**, and pasted as the password. Check that the branch name is exactly `feat/openshift-deploy`.
- *It can't download the base image* (a pull limit on Docker Hub, which many students share). Wait ten minutes and start the build again. If it keeps failing, change the first line of `Dockerfile` to `FROM public.ecr.aws/docker/library/tomcat:9.0-jdk17-temurin` (a copy of the same image) and push *(unverified)*.
- *A Java error.* Run `ant clean dist` on the laptop. If that fails, fix it there first.

### The Environment form empties itself

The app is crash-looping and the console keeps refreshing the form. Scale the app to 0 first, as in Step F.

### The app keeps restarting

Open the pod's **Logs**. If they say `DB_HOST is not set` (or `DB_USER`, `DB_PASSWORD`), Step F is missing a variable.

### The site shows "Unavailable" (the 503 page)

The app is running but can't use the database. Open the pod's **Logs**: the app writes a line "ReClaim cannot reach its database" with the reason. Check that the `mysql` pod is running, that `DB_HOST` is exactly `mysql`, and that you didn't change the password in MySQL after creating the secret.

### The address says "Application is not available"

Either a pod is switched off (do "Before the defense"), or the address starts with `http://` while the route is https-only, or the other way round. Check the route as in Step G.

### I can't log in

The tables are empty. Repeat Step D.

### If the database is temporary

If you chose **MySQL (Ephemeral)** in Step C, its data is erased every time its pod is replaced, at least every 12 hours. The site still comes back, but with no accounts. Whenever that happens, repeat Step D (about 5 minutes). Do it again right before the defense, and say so honestly if a panelist asks.

---

## When the Sandbox expires (day 30)

Red Hat deletes the whole Sandbox after 30 days: the app, the database and everything in them. Nothing is lost that you can't rebuild: the code is on GitHub and the demo accounts come from `db/seed.sql`. Reports filed on the Sandbox are lost. To start again, start a new Sandbox (Step B) and repeat Steps C to G. It takes about 30 minutes the second time. Make a new GitHub token too if the repo is private and the old token has expired (A2). The Red Hat FAQ says the team may extend a Sandbox on request: `devsandbox@redhat.com`.

---

## Things to say out loud at the defense

- "A Dockerfile is the recipe. OpenShift builds our code from GitHub using it. We tested the image on a laptop with Docker first."
- "The database password is in an OpenShift Secret, not in the code, the image or the log."
- "It is a free 30-day Sandbox, not production."
- "The AI is optional. With no key the site works the same, without the match panel."
