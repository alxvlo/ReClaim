> **Superseded 2026-11-29** by `README.md` (setup, what exists, known limits) and `docs/documentation-and-flow.md` (how it works). Kept as history: it still describes the service layer, removed on 2026-11-29.

# Milestone 2: workflow on MySQL

Acceptance criteria and design: `docs/superpowers/specs/2026-11-08-m2-final-design.md` (approved 2026-11-08). Checked by `scripts/smoke-m2.ps1`
against a running Tomcat and MySQL. This file says how to set it up and what the code looks like; it does not restate the criteria.

## Set up (once)

1. **Database.** Edit the password in `db/setup-local.sql`, then as MySQL root run `db/setup-local.sql`, `db/schema.sql`, `db/seed.sql` in that order
   (the exact PowerShell commands are in each file's first lines; `<` redirection does not work in PowerShell, use `--commands -e "source ..."`; MySQL 26 clients ignore `source` without `--commands`).
   The first creates an empty `reclaim` database and a `reclaim_app` user limited to it. Nothing existing is touched.
2. **Tomcat.** `pwsh scripts\configure-tomcat.ps1` installs the MySQL JDBC driver into `<tomcat>\lib` and adds the `jdbc/reclaim` pool to
   `<tomcat>\conf\context.xml`, asking for the `reclaim_app` password with a hidden prompt. The password lives only in Tomcat's conf, so the WAR and the repo
   never contain it. Restart Tomcat afterwards.
3. **Build and run.** `ant clean dist`, deploy as before. Demo accounts (all `password123`): `student@reclaim.test`, `staff@reclaim.test`, `admin@reclaim.test`.
4. **Check.** `pwsh scripts\smoke-m2.ps1` (it registers throwaway users and files throwaway reports in the database each run).

## What exists

| Area | Behaviour |
| :---- | :---- |
| Roles | Student, Staff, Admin. `AuthFilter` checks the URL prefix (`/staff/*` Staff only, `/admin/*` Admin only) and re-reads the role and suspension state from MySQL on every request. |
| Reports | File, edit own while OPEN, soft delete with a reason (kept, status REMOVED), My Reports, academic term, abuse flag, board with FULLTEXT search, filters and 10-per-page paging. Admins cannot file reports. |
| Claims | Students claim an OPEN found report they did not file (explanation of 20 characters or more, private to the claimant and staff), edit or cancel while PENDING, one claim per user per item. |
| Staff | Verify that a found item is at the custody desk, claims queue, side-by-side review, approve or reject, mark RETURNED, clear flags. Approval is one transaction: item row locked first, then claim row; other pending claims are rejected automatically. |
| Admin | Create, edit and suspend accounts (never delete), read-only claims list, activity log, reports list. All tables are paged, sortable and filterable and show names, not ids. Admins never decide claims. |
| Audit | Every state change inserts an `activity_logs` row on the same connection as the change, so the log commits or rolls back with it. |
| Forms | Every POST carries a CSRF token (`_csrf`); a missing or wrong one is a 403. |
| Failure | If MySQL cannot be reached, any page that needs it answers 503 with a plain message. |

Layers: servlet (`controller`) calls a service (`service`, where the rules live and each method is one transaction), which calls stateless DAOs (`dao`)
that take the connection. `util.Db.tx` opens the connection from the Tomcat pool, commits on return and rolls back on any exception.

## Known limits

- Check-then-insert for the duplicate-report rule is not atomic; two identical submits at the same instant could both pass (noted in `ReportService`).
- A cancelled claim is deleted, so there is no history of it except the log row. A rejected claim blocks the same user from claiming the item again (unique key).
- Search words under 3 characters are below InnoDB's FULLTEXT minimum, so a query containing one falls back to `LIKE`.
- Not scripted, checked by hand: data surviving a Tomcat restart (M2-1), the password hash being PBKDF2 in the table (M2-3), the log rolling back when its insert fails (M2-25), and the visual layout and contrast.
- M2-4 (MySQL stopped) is exercised with the pool missing instead of the service stopped; both raise the same exception path.
- The Final (Smart Match and the evaluation run) is built: setup, behaviour and limits are in `docs/final.md`; its criteria are in the spec.
