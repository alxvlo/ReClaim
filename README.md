# ReClaim: Campus Lost & Found (Milestone 2)

## Data storage

MySQL, through the Tomcat connection pool `jdbc/reclaim`. Schema and demo data are in `db/`. The pool (with the database password) is configured in
Tomcat's own `conf/context.xml` by `scripts/configure-tomcat.ps1`, so neither the repo nor the WAR contains a password.
If the database is unreachable, pages that need it show a 503 message.

## Demo accounts

Loaded by `db/seed.sql`, all with the password `password123`:

| Email | Role |
| :---- | :---- |
| `student@reclaim.test` | Student |
| `staff@reclaim.test` | Staff |
| `admin@reclaim.test` | Admin |

## Setup (first time)

Requirements: JDK 17 or newer, Apache Tomcat 9, MySQL 8 or newer, Apache NetBeans.

1. **Create the database and its login.** Open `db/setup-local.sql` and change `'Password'` to a password of your choice. Then run it as MySQL root.
   It creates an empty `reclaim` database and a `reclaim_app` login for the website.
2. **Create the tables.** Run `db/schema.sql` as root.
3. **Add the demo accounts.** Run `db/seed.sql` as root. Optional: `db/seed-demo.sql` adds sample reports.

   In PowerShell, `<` does not work. Run each file from the project folder like this:
   ```powershell
   mysql --commands -u root -p -e "source db/setup-local.sql"
   ```
4. **Connect Tomcat to the database.** Run this with the path to your own Tomcat:
   ```powershell
   pwsh scripts\configure-tomcat.ps1 -TomcatHome "C:\path\to\apache-tomcat-9.x"
   ```
   When it asks for a password, enter the one from step 1. The script puts the MySQL driver in `<tomcat>\lib` and adds the
   `jdbc/reclaim` connection to `<tomcat>\conf\context.xml`. Without `pwsh`, use
   `powershell -ExecutionPolicy Bypass -File scripts\configure-tomcat.ps1 -TomcatHome "..."`.
5. **Restart Tomcat**, then in NetBeans open the project, **Clean and Build**, and right-click → **Run**.
   The app opens at `http://localhost:8080/ReClaim/`.

If the site says "The database is not reachable right now", check that MySQL is running, that step 4 was done with the same password as step 1,
and that Tomcat was restarted afterwards.
