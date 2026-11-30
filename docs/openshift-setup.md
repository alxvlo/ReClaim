# ReClaim: Put It on the OpenShift Developer Sandbox

Written 2026-11-30. This is the course bonus: ReClaim running on a public `https://` address on Red Hat's free OpenShift Developer Sandbox. The design is in `docs/superpowers/specs/2026-11-30-openshift-deploy-design.md`.

**Nothing in this guide has been run on a real Sandbox yet.** The image was built and run on the laptop with Docker, against a MySQL 8 container, the way OpenShift runs it (a random non-root user): the three demo logins worked with an awkward database password, a write was stored in Manila time, a wrong password gave the 503 page, and the password never showed up in the log. That MySQL was the standard `mysql:8.0` image, not Red Hat's template image, so the pod's own variable names (Step 3) are still a guess. The OpenShift console steps are written from Red Hat's documentation and memory. Steps that rely on a guess are marked *(unverified)*. When one turns out wrong, fix it here.

At the end you'll have:

- a public `https://...` address that shows the ReClaim login page;
- a real MySQL database behind it, with the three demo accounts;
- the AI (Smart Match) switched off, unless you do the optional Step 7.

---

## How it fits together (the 30-second version)

OpenShift runs programs in **containers**, small sealed boxes. Three things matter here:

| Piece | What it is | In this project |
| :-- | :-- | :-- |
| **Dockerfile** | A recipe: "start from Tomcat, add the MySQL driver, compile ReClaim, copy the settings". | `Dockerfile` in the repo. OpenShift reads it and builds the app itself. You never install Docker. |
| **Secret** | A place OpenShift keeps passwords, so they are not in the code. | The database password lives in the secret OpenShift makes for MySQL. The app reads it as `DB_PASSWORD`. |
| **Route** | The public address of the app. | OpenShift gives you an `https://...` address. |

The settings the app needs from OpenShift:

| Variable | Needed? | Meaning | Where it comes from |
| :-- | :-- | :-- | :-- |
| `DB_HOST` | yes | Where MySQL is | the value `mysql` (the database's service name) |
| `DB_USER` | yes | Database user | the MySQL secret, key `database-user` |
| `DB_PASSWORD` | yes | Database password | the MySQL secret, key `database-password` |
| `DB_NAME` | no (default `reclaim`) | Database name | the MySQL secret, key `database-name` |
| `DB_PORT` | no (default `3306`) | Database port | leave it out |

If `DB_HOST`, `DB_USER` or `DB_PASSWORD` is missing, the app stops at start-up and the log says which one. That is on purpose: it's easier to read than a half-working site.

The password is also kept out of the log on purpose. Tomcat prints its Java options when it starts, and anyone in the project can read the log, so the settings go through the environment and not through Java options. The app and the database use Manila time (`-Duser.timezone` in `openshift/setenv.sh`, `connectionTimeZone` in `openshift/context.xml`; the database half is *(unverified)* on a real MySQL pod).

---

## Before you begin

### What you need

- A Red Hat account (free). Sign-up asks for a **phone number to verify**. No credit card is needed.
- The project on GitHub. The repo is **private**, so OpenShift needs a read-only GitHub token to download it (Step 0).
- About 45 minutes the first time.

### The 30-day clock

The Sandbox **lasts 30 days from the day you start it**, then it is deleted (see "When the Sandbox expires" below). Started on 2026-11-30, it ends around 2026-12-30. If the defense is later than that, start it later.

### Two facts about the Sandbox

- Red Hat says pods are **deleted automatically after running 12 hours in a row**, and adds "you simply need to start a new pod". So the app and the database may be switched off when you come back. Do the check in "Before the defense" below. A database on **temporary storage** would lose its data each time that happens, which is why Step 2 asks for the persistent one.
- The Sandbox has limits on memory and storage. The console shows them.

---

## Step 0. Get the files onto GitHub, and make a read-only token [owner]

OpenShift builds from GitHub, so GitHub must have `Dockerfile` and the `openshift/` folder. They are on the branch **`feat/openshift-deploy`** (pushed 2026-11-30). Open the repo on GitHub, switch to that branch, and check that `Dockerfile` is there. Once the branch is merged into `main`, use `main` in Step 4.

The repo is private, so OpenShift can't download it without permission. Give it a token that can only read this one repo:

1. On GitHub, click your picture (top right), **Settings**, then **Developer settings** (bottom of the left menu), **Personal access tokens**, **Fine-grained tokens**, **Generate new token**. *(unverified: the menu names)*
2. Token name `openshift-reclaim`. Expiration **30 days**.
3. Repository access: **Only select repositories**, then choose `ReClaim`.
4. Under **Repository permissions**, set **Contents** to **Read-only**. Leave the rest alone.
5. Click **Generate token** and copy it. GitHub shows it only once.

Keep the token to yourself: paste it only into OpenShift in Step 4, never into chat, a document or a commit. Delete the token on GitHub after grading.

---

## Step 1. Start the Sandbox

1. Go to `https://developers.redhat.com/developer-sandbox` and choose to start it.
2. Log in with your Red Hat account and finish the phone check.
3. Open the console when it offers. You'll land on a web page with a menu on the left. Switch to the **Developer** view (top-left) if it isn't already. *(unverified: menu names may differ)*

Everything below happens in this one web page.

---

## Step 2. Add MySQL

1. Choose **+Add**, then **Database** (or **Developer Catalog**, then search `MySQL`).
2. Look at the MySQL entries. **Choose `MySQL (Persistent)`.** If you only see `MySQL (Ephemeral)`, read "If the database is temporary" in the problems section before going on.
3. Click **Instantiate Template** and fill in:

| Field | Value |
| :-- | :-- |
| Database Service Name | `mysql` |
| MySQL Database Name | `reclaim` |
| MySQL Connection Username / Password | leave the generated values (letters and digits only) |
| Version of MySQL Image | any `8.x` |

4. Click **Create**. In **Topology**, wait until the `mysql` circle has a dark blue ring (the pod is running).

---

## Step 3. Create the tables [owner]

1. In **Topology**, click the `mysql` circle, then its pod (under **Pods**), then the **Terminal** tab.
2. Start the MySQL client. The pod already knows the user, password and database name *(unverified: the variable names come from Red Hat's MySQL image)*:

   ```sh
   mysql -h 127.0.0.1 -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE"
   ```

3. On your laptop, open `db/schema.sql`, copy everything, and paste it into the terminal. Press Enter. Do the same with `db/seed.sql`. (It adds the three demo accounts, password `password123`.)
4. Check: type `SHOW TABLES;` and Enter. You should see `activity_logs`, `claims`, `item_reports`, `match_suggestions` and `users`. Then type `exit`.

Skip `db/seed-demo.sql`. Its 120 reports come without the AI's numbers, so Smart Search can't find them. For the demo, file a report or two yourself.

---

## Step 4. Add the app

1. **+Add**, then **Import from Git**.
2. Fill in:

| Field | Value |
| :-- | :-- |
| Git Repo URL | your repo address, for example `https://github.com/alxvlo/ReClaim.git` |
| Git reference (the branch) | `feat/openshift-deploy` (use `main` once the branch is merged) |
| Source Secret (click **Show advanced Git options**) | **Create new Secret**: name `github-token`, authentication type **Basic Authentication**, username = your GitHub username, password = the token from Step 0 *(unverified: the labels)* |
| Import Strategy | **Dockerfile** (the console should detect it; if not, pick it) |
| Name | `reclaim` |
| Resource type | **Deployment** |
| Target port | `8080` |
| Create a route | ticked |
| Secure Route (under Advanced options, Routing) | ticked; TLS termination **Edge**; insecure traffic **Redirect** *(unverified: the labels)* |

3. Click **Create**. OpenShift now builds the app. This takes a few minutes. Watch it under **Builds**, then **Logs**.
4. When the build finishes the app starts, **and stops with an error**. That's expected: it doesn't know the database yet. Step 5 fixes it.

---

## Step 5. Tell the app where the database is

1. In **Topology**, click the `reclaim` circle, then **Actions**, then **Edit Deployment** (or open the deployment and choose its **Environment** tab). *(unverified)*
2. Add these four variables:

| Name | Value |
| :-- | :-- |
| `DB_HOST` | type `mysql` |
| `DB_NAME` | from the `mysql` secret, key `database-name` |
| `DB_USER` | from the `mysql` secret, key `database-user` |
| `DB_PASSWORD` | from the `mysql` secret, key `database-password` |

   Use **Add from ConfigMap or Secret** for the last three, so the password is never typed anywhere you can see it.
3. Save. OpenShift restarts the app by itself.

---

## Step 6. Make it public and check it works

1. In **Topology**, click the `reclaim` circle. The **Routes** box shows the address. If it starts with `http://`, the route isn't secure. Open **Networking**, **Routes**, `reclaim`, **Actions**, **Edit Route**, tick **Secure Route**, choose TLS termination **Edge** and insecure traffic **Redirect**, and save. If there is no route at all, create one with the same settings (**Create Route**, pointing at the `reclaim` service). *(unverified)*
2. Open the address. Check:

| # | Check | You should see |
| :-- | :-- | :-- |
| 1 | The address starts with `https://` | the ReClaim login page |
| 2 | Log in as `student@reclaim.test` (password `password123`), then `staff@reclaim.test`, then `admin@reclaim.test` | each role's own pages. As the student, opening `/staff/claims` gives "403". |
| 3 | As the student, file a report | it appears on the board |
| 4 | In **Topology**, open the `reclaim` pod and **Delete** it. Wait for the new one. Reload. | your report is still there |
| 5 | The same with the `mysql` pod | your report is still there (only if you chose the persistent database) |
| 6 | After logging in, look at the address bar | still `https://` |
| 7 | No AI key set: open any item page | no "Possible matches" panel, and nothing is broken |
| 8 | Look at the time on the report you filed in check 3 (and in the admin's activity log) | Manila time, not 8 hours behind *(unverified)* |

---

## Step 7. Turn on Smart Match (optional)

Skip this unless you want the AI on the Sandbox.

1. Get a **new** Gemini key from Google AI Studio, only for this site. Revoke it after grading. (Same idea as the Escriva key in `docs/demo-setup.md`: don't reuse your laptop key.)
2. Create a secret: **Workloads**, **Secrets**, **Create**, **Key/value secret**. Name it `reclaim-ai`. Key `smartmatch.properties`. Value: the contents of `smartmatch.properties.example` with your key in `apiKey`.
3. Mount it where the app looks for it: edit the `reclaim` deployment's YAML and add *(unverified)*:

   ```yaml
   # under spec.template.spec.containers[0]:
   volumeMounts:
     - name: ai
       mountPath: /usr/local/tomcat/conf/smartmatch.properties
       subPath: smartmatch.properties
   # under spec.template.spec:
   volumes:
     - name: ai
       secret:
         secretName: reclaim-ai
   ```

4. Save. The app restarts. The AI works only for reports filed after this point; there are no saved AI numbers for older ones.

---

## Before the defense: check that nothing is switched off

Do this 30 minutes before. The Sandbox can switch pods off (see "Two facts about the Sandbox"), and a switched-off app shows "Application is not available".

1. Open **Topology**. Both circles (`mysql` and `reclaim`) should have a dark blue ring.
2. If a circle has no ring, or says 0 pods, scale it up: click it, open the **Details** tab, and press the up arrow beside the pod count. Start `mysql` first, wait for its ring to turn dark blue, then do `reclaim`. *(unverified)*
3. Open the public address, log in as the student and open the board. If the "Unavailable" page shows, wait a minute and reload: the database may still be starting.
4. If the database was temporary and is empty, repeat Step 3.

---

## When something goes wrong

### The build fails

Open **Builds**, the failed build, **Logs**. Two likely causes:

- *It can't download the base image* (a pull limit on Docker Hub, which many students share). Wait ten minutes and start the build again. If it keeps failing, change the first line of `Dockerfile` to `FROM public.ecr.aws/docker/library/tomcat:9.0-jdk17-temurin` (a copy of the same image) and push *(unverified)*.
- *A Java error.* Run `ant clean dist` on the laptop. If that fails, fix it there first.

### The app keeps restarting

Open the pod's **Logs**. If they say `DB_HOST is not set` (or `DB_USER`, `DB_PASSWORD`), Step 5 is missing a variable. 
### The site shows "Unavailable" (the 503 page)

The app is running but can't use the database. Check that the `mysql` pod is running, that `DB_HOST` is exactly `mysql`, and that you didn't change the password in MySQL after creating the secret.

### I can't log in

The tables are empty. Repeat Step 3.

### If the database is temporary

If the catalog only offers `MySQL (Ephemeral)`, its data is erased every time its pod is replaced, at least every 12 hours. The site still comes back, but with no accounts. Whenever that happens, repeat Step 3 (about 5 minutes). Do it again right before the defense, and say so honestly if a panelist asks.

---

## When the Sandbox expires (day 30)

Red Hat deletes the whole Sandbox after 30 days: the app, the database and everything in them. Nothing is lost that you can't rebuild: the code is on GitHub and the demo accounts come from `db/seed.sql`. Reports filed on the Sandbox are lost. To start again, start a new Sandbox (Step 1) and repeat Steps 2 to 6. It takes about 30 minutes the second time. The Red Hat FAQ says the team may extend a Sandbox on request: `devsandbox@redhat.com`.

---

## Things to say out loud at the defense

- "A Dockerfile is the recipe. OpenShift builds our code from GitHub using it. We never installed Docker."
- "The database password is in an OpenShift Secret, not in the code or the image."
- "It is a free 30-day Sandbox, not production."
- "The AI is optional. With no key the site works the same, without the match panel."
