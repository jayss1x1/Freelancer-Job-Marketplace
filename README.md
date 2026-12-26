# SkillConnect – Intelligent Freelance Job Marketplace

**Connecting skilled freelancers with the right opportunities through intelligent skill-based matching.**

SkillConnect is a web-based freelance marketplace that connects freelancers with clients. It provides a platform where freelancers can showcase their skills, discover projects, and apply for opportunities, while clients can publish projects, discover suitable candidates, and manage applications.

The platform features an intelligent candidate-matching system that evaluates freelancers based on skills, experience, previous performance, reliability, and availability.

## ✨ Key Features

### 👨‍💻 Freelancer Workspace
- Create and manage professional profiles.
- Add skills, education, experience, and availability.
- Add resume and portfolio links.
- Browse available freelance projects.
- Apply for projects with personalized cover letters.
- Track application status.
- Communicate directly with clients.
- Review clients after project completion.

### 🏢 Client Workspace
- Create and manage company profiles.
- Publish and manage freelance projects.
- Discover freelancers based on matching scores.
- View candidate profiles and resumes.
- Review project applications.
- Accept or reject applicants.
- Manage project completion.
- Review freelancers after successful projects.

### 🛡️ Administrator Workspace
- Secure administrator authentication.
- Manage registered users.
- Monitor published projects.
- View platform statistics.

### 🧠 Intelligent Matching System

SkillConnect uses a weighted scoring algorithm to identify suitable freelancers for available projects.

| Matching Criteria | Weight |
|---|---:|
| Skills Compatibility | 40% |
| Experience | 20% |
| Previous Performance | 15% |
| Reliability | 15% |
| Availability | 10% |
| **Total** | **100%** |

The system calculates an overall compatibility score and provides a breakdown of individual matching components to help clients make informed hiring decisions.

### ⭐ Additional Features
- Secure password hashing.
- Role-based access for freelancers, clients, and administrators.
- Application management.
- Direct messaging.
- Notifications.
- Project completion tracking.
- Two-way review and rating system.
- Responsive web interface.

## 🛠️ Technology Stack

| Technology | Purpose |
|---|---|
| Java | Backend development |
| Java HttpServer | HTTP server and API handling |
| JDBC | Database connectivity |
| MySQL | Database management |
| HTML5 | Frontend structure |
| CSS3 | Styling and responsive design |
| JavaScript | Frontend functionality |
| PowerShell | Build and execution scripts |

**Development Tools:** VS Code, XAMPP, MySQL Connector/J.

## 📂 Project Structure

```text
SkillConnect/
│
├── database/
│   ├── schema.sql
│   ├── update_delete_reviews.sql
│   └── update_existing_database.sql
│
├── lib/
│   └── mysql-connector-j-26.10.0.jar
│
├── src/
│   └── main/
│       ├── java/
│       │   └── com/skillconnect/
│       │       └── Main.java
│       │
│       └── resources/
│           └── static/
│               ├── index.html
│               ├── css/
│               │   └── style.css
│               ├── js/
│               │   └── app.js
│               └── demo-resumes/
│
├── create-admin.ps1
├── seed-demo.ps1
├── run.ps1
└── README.md
```

## ⚙️ Installation and Setup

### Prerequisites

Make sure you have installed:

- Java JDK 17 or later.
- XAMPP.
- MySQL.
- MySQL Connector/J (included in the project).

### Step 1: Clone the Repository

```bash
git clone https://github.com/YOUR_USERNAME/SkillConnect.git
```

Navigate into the project:

```bash
cd SkillConnect
```

### Step 2: Configure the Database

1. Start Apache and MySQL from XAMPP.
2. Open phpMyAdmin.
3. Create the database by importing:

```text
database/schema.sql
```

The schema creates the required tables and initial skill records.

**Database Configuration:**

The default configuration is:

| Setting | Value |
|---|---|
| Host | localhost |
| Port | 3306 |
| Database | skillconnect |
| Username | root |
| Password | Blank |

You can configure your database credentials using the following environment variables:

```text
DB_URL
DB_USER
DB_PASSWORD
```

### Step 3: Insert Demo Data

Run PowerShell inside the project directory:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\seed-demo.ps1
```

This creates sample freelancer accounts, client accounts, projects, and applications.

### Step 4: Create an Administrator Account

Run:

```powershell
.\create-admin.ps1
```

Enter your administrator name, email, and password when prompted.

### Step 5: Run the Application

Execute:

```powershell
.\run.ps1
```

The application will compile the Java source files and start the server.

Open your browser:

```text
http://localhost:8080
```

## 🧪 Demo Accounts

Use the following accounts to explore the application.

| Role | Email | Password |
|---|---|---|
| Freelancer | alex.freelancer@skillconnect.demo | Alex@12345 |
| Freelancer | priya.freelancer@skillconnect.demo | Priya@12345 |
| Client | nexora.client@skillconnect.demo | Nexora@12345 |
| Client | brightpath.client@skillconnect.demo | Bright@12345 |

These are local demonstration credentials only. Do not use them in a public deployment.

## 🔄 Application Workflow

1. Freelancers register and create their professional profiles.
2. Clients register and publish freelance projects.
3. Freelancers browse projects and submit applications.
4. The matching engine evaluates candidate compatibility.
5. Clients review applicant profiles and matching scores.
6. Clients accept or reject applications.
7. Accepted projects move into the work-in-progress stage.
8. After completion, both participants can submit reviews.

## 🚀 Future Enhancements

- AI-powered resume analysis.
- Advanced project recommendation system.
- Real-time messaging.
- Cloud-based resume storage.
- Improved candidate recommendation algorithms.
- Production deployment with enhanced security.

## ⚠️ Limitations

- Designed primarily as a local academic/demo application.
- User sessions are stored in memory and reset when the server restarts.
- Resume and portfolio information is currently stored through URLs rather than direct file uploads.
- Production deployment requires additional security hardening.

## 👨‍💻 Developer

**Jayakrishnan S**

Computer Science and Engineering Student

- GitHub: [@jayss1x1](https://github.com/jayss1x1)

---

⭐ If you find this project interesting, consider giving the repository a star!

**SkillConnect – Bringing Skills and Opportunities Together.**
