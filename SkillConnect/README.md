# SkillConnect — Intelligent Freelance Marketplace

SkillConnect is a local freelance marketplace demo with separate Freelancer, Client and Administrator workspaces. It demonstrates profile management, project publishing, applications, weighted candidate matching, messaging and manual hiring decisions.

## What is included

- **Freelancer workspace:** professional profile, education, skills, experience, availability, resume and portfolio links, project search, applications and messaging.
- **Client workspace:** company profile, project creation, freelancer discovery, applicant review, resume/portfolio links, match breakdowns and manual accept/reject decisions.
- **Administrator workspace:** restricted administrator sign-in, user management, project monitoring and platform statistics.
- **Matching formula:** skills 40%, experience 20%, previous performance 15%, reliability 15%, availability 10%.
- **Hiring workflow:** the client makes the decision. When one applicant is accepted for a single-position project, other pending applications for that project are rejected automatically.
- **Demo dataset:** two complete freelancer profiles, two client accounts, two client-created projects and three applications. Both freelancers apply to Client 1's project; Freelancer 2 also applies to Client 2's project, so you can compare both applicants and cross-client matching.

## Requirements

- Java JDK 17 or newer (JDK 26 is suitable).
- XAMPP MySQL/MariaDB.
- MySQL Connector/J JAR inside `lib/` (already included in this package).

## First-time database setup

1. Start **MySQL** in XAMPP.
2. Open phpMyAdmin: `http://localhost/phpmyadmin`.
3. If this is a **new installation**, import `database/schema.sql`.
4. If you already have a SkillConnect database from the previous version, select the `skillconnect` database in phpMyAdmin and execute `database/update_existing_database.sql`. This migration is safe to re-run and adds only missing columns.
5. Check `src/main/java/com/skillconnect/config/Database.java`. The default XAMPP settings are `localhost:3306`, user `root`, blank password. Change them or set `DB_URL`, `DB_USER` and `DB_PASSWORD` if your setup differs.

## Add the sample accounts and applications

Run this once after the database is ready (or run it again to refresh the sample profiles and ensure sample applications exist):

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\seed-demo.ps1
```

### Demo login credentials

| Role | Email | Password |
|---|---|---|
| Freelancer 1 — Alex Kumar | `alex.freelancer@skillconnect.demo` | `Alex@12345` |
| Freelancer 2 — Priya Sharma | `priya.freelancer@skillconnect.demo` | `Priya@12345` |
| Client 1 — Nexora Technologies | `nexora.client@skillconnect.demo` | `Nexora@12345` |
| Client 2 — BrightPath Analytics | `brightpath.client@skillconnect.demo` | `Bright@12345` |

The demo seeder refreshes these four demo account passwords and sample profile details each time it runs. Do not use these demo passwords for a public deployment.

### Sample project/application layout

| Client | Project | Applications |
|---|---|---|
| Nexora Technologies | Java Backend API Developer | Alex Kumar + Priya Sharma |
| BrightPath Analytics | Python Data Dashboard Developer | Priya Sharma |

Each freelancer profile includes a headline, bio, education, skills, experience, availability, resume link and portfolio link. Sample resume text files are served locally from `/demo-resumes/`.

## Create your own Administrator account

Administrator registration is intentionally unavailable on the public sign-up form.

1. Open a second PowerShell terminal in the project folder.
2. Run:

   ```powershell
   Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
   .\create-admin.ps1
   ```

3. Enter your administrator name, email and password once.
4. On the homepage, choose **Admin** and sign in using those credentials. The administrator sign-in is separate from Freelancer and Client sign-in.

## Start the application

In the project folder, run:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\run.ps1
```

Then open `http://localhost:8080` in your browser. Keep the terminal open while using the app. Press `Ctrl+C` in the terminal to stop the server.

## Suggested test flow

1. Sign in as **Nexora Technologies** and open **My projects → Review applicants**. Compare Alex and Priya's overall match percentages and the individual score components.
2. Sign out, then sign in as **BrightPath Analytics** and review Priya's application to the Python dashboard project.
3. Sign in as each freelancer to view their applications and profile details.
4. Sign in as Administrator to inspect registered users and projects.
5. Test manual approval/rejection with care: accepting one applicant automatically rejects other pending applications for that same project.

## Resume and profile files

The demo includes local sample resume text files. In normal profile editing, resume, portfolio and profile-picture fields accept URLs. Direct user file upload/storage is not implemented in this version; use a trusted file host and paste its share URL for your own documents.

## Notes and limitations

- `run.ps1` compiles all Java sources before starting the server.
- `seed-demo.ps1` compiles the sources and runs the repeatable demo data seeder.
- Sessions are stored in memory and are cleared when the server restarts.
- This is a local academic/demo application, not a production deployment. A production version needs HTTPS, secure session storage, robust file upload handling, audit logging and further security hardening.


## Project deletion and two-way reviews

This version adds the following workflow:

1. A client can delete a project while it is **OPEN** or **CANCELLED**. Deleting it also deletes its applications.
2. After accepting a freelancer, the client can use **Mark completed** in **My projects** when the work is finished.
3. Once completed, the client can select **Review freelancer** and the assigned freelancer can select **Review client** from **Applications**.
4. Each participant can submit one 1–5 star rating and an optional written review for that project. Ratings received by freelancers are used by the matching engine's performance score.

Projects that are **IN_PROGRESS** or **COMPLETED** cannot be deleted, preserving their work and review history.

### Update an existing database

If you are upgrading the previous SkillConnect database:

1. Open phpMyAdmin and select the `skillconnect` database.
2. Execute `database/update_existing_database.sql` if you have not already applied it.
3. Execute `database/update_delete_reviews.sql` once. This adds reviewer/recipient tracking and keeps existing client-to-freelancer reviews.
4. Run the app using `.\run.ps1`.

For a completely new database, import the updated `database/schema.sql` instead. Do not run the upgrade migration on a database that was created from the updated schema.


## Java source organization
All Java application and helper classes are consolidated in `src/main/java/com/skillconnect/Main.java`. The file is divided into clearly labelled sections: application startup, database connectivity, password utilities, user models, matching engine, API/server operations, and demo/admin seeders. HTML, CSS, JavaScript, SQL schema/migrations, and PowerShell scripts remain separate because they are used by the browser, MySQL, and Windows respectively.

## Updated interface
Application submission, rating/review submission, approve/reject, project deletion, and project completion now use SkillConnect-styled modal dialogs instead of browser `prompt()` / `confirm()` popups.
