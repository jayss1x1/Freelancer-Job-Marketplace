package com.skillconnect;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.*;
import java.util.*;
import java.util.Base64;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/*
 * SKILLCONNECT — OOP-FIRST BACKEND REFERENCE
 *
 * OOP concepts are introduced before the service implementation:
 * 1. Classes and Objects: User and its role-specific model classes.
 * 2. Encapsulation: private model fields exposed through controlled getters/setters.
 * 3. Inheritance: Admin, Client, and Freelancer extend the abstract User class.
 * 4. Polymorphism: each role overrides dashboardLabel(); implementations can be
 *    referenced through the common User type.
 * 5. Abstraction and Interfaces: User defines an abstract operation and
 *    MatchingEngine defines a contract implemented by SmartMatchingEngine.
 * 6. Constructors and Methods: constructors initialize object state, while
 *    methods expose the behavior of each model and service.
 *
 * The remaining sections contain utilities, JDBC, API services, seeders,
 * and the application entry point. All database and HTTP behavior is retained.
 */
// ============================================================================
// USER — Abstract base model for every account. Demonstrates abstraction through an abstract class, encapsulation through private fields, and polymorphism through dashboardLabel().
// ============================================================================
abstract class User {
    /** Abstract base model for every account. Demonstrates abstraction through an abstract class, encapsulation through private fields, and polymorphism through dashboardLabel(). */
    /** Unique primary key from the users table. */
    private long id;
    private String name, email, role;
    protected User(long id, String name, String email, String role) {
        this.id=id;
        this.name=name;
        this.email=email;
        this.role=role;
    }
    /** Returns the database ID of this user. */
    public long getId() {
        return id;
    }
    public String getName() {
        return name;
    }
    public String getEmail() {
        return email;
    }
    public String getRole() {
        return role;
    }
    /** Updates the display name while keeping the field encapsulated. */
    public void setName(String name) {
        this.name=name;
    }
    public abstract String dashboardLabel();
}


// ============================================================================
// ADMIN — Specialized User role for administrators. Demonstrates inheritance and method overriding.
// ============================================================================
class Admin extends User {
    /** Specialized User role for administrators. Demonstrates inheritance and method overriding. */
    /** Calls the parent constructor with the ADMIN role. */
    public Admin(long id, String n, String e) {
        super(id, n, e, "ADMIN");
    }
    @Override public String dashboardLabel() {
        return "Admin Dashboard";
    }
}


// ============================================================================
// CLIENT — Specialized User role for clients who publish jobs. Demonstrates inheritance, encapsulation of companyName, and overriding.
// ============================================================================
class Client extends User {
    /** Specialized User role for clients who publish jobs. Demonstrates inheritance, encapsulation of companyName, and overriding. */
    /** Company name shown on the client profile. */
    private String companyName;
    /** Initializes the shared user details and the client company name. */
    public Client(long id, String n, String e, String company) {
        super(id, n, e, "CLIENT");
        companyName=company;
    }
    /** Returns the company name associated with this client. */
    public String getCompanyName() {
        return companyName;
    }
    @Override public String dashboardLabel() {
        return "Client Dashboard";
    }
}


// ============================================================================
// FREELANCER — Specialized User role for freelancers who apply for jobs. Demonstrates inheritance, encapsulation of profile fields, and overriding.
// ============================================================================
class Freelancer extends User {
    /** Specialized User role for freelancers who apply for jobs. Demonstrates inheritance, encapsulation of profile fields, and overriding. */
    /** Freelancer headline and recorded years of experience. */
    private String headline;
    private double experienceYears;
    /** Initializes shared user details and freelancer-specific profile information. */
    public Freelancer(long id, String n, String e, String h, double years) {
        super(id, n, e, "FREELANCER");
        headline=h;
        experienceYears=years;
    }
    /** Returns the freelancer profile headline. */
    public String getHeadline() {
        return headline;
    }
    public double getExperienceYears() {
        return experienceYears;
    }
    @Override public String dashboardLabel() {
        return "Freelancer Dashboard";
    }
}


// ============================================================================
// MATCHINGENGINE — Interface contract that abstracts the matching calculation from its implementation.
// ============================================================================
interface MatchingEngine {
    /** Interface contract that abstracts the matching calculation from its implementation. */
    Map<String, Object> calculate(long freelancerId, long jobId) throws Exception;
}


// ============================================================================
// SMARTMATCHINGENGINE — Concrete matching implementation. Demonstrates interface implementation and polymorphism; computes a weighted score from skills, experience, performance, reliability, and availability.
// ============================================================================
class SmartMatchingEngine implements MatchingEngine {
    /** Concrete matching implementation. Demonstrates interface implementation and polymorphism; computes a weighted score from skills, experience, performance, reliability, and availability. */
    // Weighted score: skills 40%, experience 20%, performance 15%, reliability 15%, availability 10%.
    /** Loads job requirements and freelancer signals, then returns the weighted match and trust scores. */
    public Map<String, Object> calculate(long freelancerId, long jobId)throws Exception {
        String sql="SELECT j.required_skills,j.experience_level,fp.experience_years,fp.availability,COALESCE(AVG(r.rating),3) avg_rating,COUNT(DISTINCT wh.id) completed FROM jobs j JOIN freelancer_profiles fp ON fp.user_id=? LEFT JOIN reviews r ON r.reviewee_id=fp.user_id LEFT JOIN work_history wh ON wh.freelancer_id=fp.user_id WHERE j.id=? GROUP BY j.id,j.required_skills,j.experience_level,fp.experience_years,fp.availability";
        try(Connection c=Database.getConnection(); PreparedStatement p=c.prepareStatement(sql)) {
            p.setLong(1, freelancerId);
            p.setLong(2, jobId);
            try(ResultSet r=p.executeQuery()) {
                if(!r.next())throw new IllegalArgumentException("Profile or job not found");
                Set<String> req=new HashSet<>();
                for(String s:r.getString("required_skills").split(","))req.add(s.trim().toLowerCase());
                Set<String> have=new HashSet<>();
                try(PreparedStatement q=c.prepareStatement("SELECT s.name FROM skills s JOIN freelancer_skills fs ON fs.skill_id=s.id WHERE fs.freelancer_id=?")) {
                    q.setLong(1, freelancerId);
                    try(ResultSet x=q.executeQuery()) {
                        while(x.next())have.add(x.getString(1).toLowerCase());
                    }
                }
                long matched=req.stream().filter(have::contains).count();
                double skill=req.isEmpty()?0:100.0*matched/req.size();
                double target=switch(r.getString("experience_level")) {
                    case "EXPERT"->5;
                    case "INTERMEDIATE"->2;
                    default->0;
                }
                ;
                double exp=target==0?100:Math.min(100, r.getDouble("experience_years")/target*100);
                double performance=r.getDouble("avg_rating")*20;
                double reliability=Math.min(100, r.getInt("completed")*10+performance*.5);
                double availability=switch(r.getString("availability")) {
                    case "AVAILABLE"->100;
                    case "LIMITED"->60;
                    default->0;
                }
                ;
                double match=skill*.4+exp*.2+performance*.15+reliability*.15+availability*.1;
                Map<String, Object> out=new LinkedHashMap<>();
                out.put("matchScore", round(match));
                out.put("trustScore", round(performance*.65+reliability*.35));
                out.put("skillScore", round(skill));
                out.put("experienceScore", round(exp));
                out.put("performanceScore", round(performance));
                out.put("reliabilityScore", round(reliability));
                out.put("availabilityScore", round(availability));
                return out;
            }
        }
    }
    /** Rounds a score to two decimal places for API output. */
    private double round(double n) {
        return Math.round(n*100.0)/100.0;
    }
}


// ============================================================================
// PASSWORDUTIL — Stateless utility for secure password hashing and verification using PBKDF2-HMAC-SHA256.
// ============================================================================
final class PasswordUtil {
    /** Stateless utility for secure password hashing and verification using PBKDF2-HMAC-SHA256. */
    private PasswordUtil() {
    }
    /** Creates a salted PBKDF2-HMAC-SHA256 password hash suitable for storage instead of plaintext. */
    public static String hash(String password)throws Exception {
        byte[] salt=new byte[16];
        new SecureRandom().nextBytes(salt);
        PBEKeySpec s=new PBEKeySpec(password.toCharArray(), salt, 120000, 256);
        byte[] h=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(s).getEncoded();
        return Base64.getEncoder().encodeToString(salt)+":"+Base64.getEncoder().encodeToString(h);
    }
    /** Recomputes the password hash with the stored salt and compares bytes using a timing-safe comparison. */
    public static boolean verify(String password, String stored)throws Exception {
        String[] a=stored.split(":");
        byte[] salt=Base64.getDecoder().decode(a[0]), expected=Base64.getDecoder().decode(a[1]);
        PBEKeySpec s=new PBEKeySpec(password.toCharArray(), salt, 120000, 256);
        byte[] actual=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(s).getEncoded();
        return MessageDigest.isEqual(expected, actual);
    }
}


// ============================================================================
// DATABASE — Central JDBC connection utility. Reads connection settings from environment variables and creates MySQL connections.
// ============================================================================
final class Database {
    /** Central JDBC connection utility. Reads connection settings from environment variables and creates MySQL connections. */
    private Database() {
    }
    /** Returns an environment variable when configured, otherwise the supplied default. */
    private static String env(String k, String d) {
        String v=System.getenv(k);
        return v==null?d:v;
    }
    /** Opens a JDBC connection using DB_URL, DB_USER, and DB_PASSWORD or local development defaults. */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(env("DB_URL", "jdbc:mysql://localhost:3306/skillconnect?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"), env("DB_USER", "root"), env("DB_PASSWORD", ""));
    }
    /** Checks database connectivity and prints the connected database catalog. */
    public static void testConnection() throws SQLException {
        try(Connection c=getConnection()) {
            System.out.println("MySQL connected: "+c.getCatalog());
        }
    }
}


// ============================================================================
// APISERVER — HTTP server and backend service layer. Routes API requests and coordinates authentication, profile, job, matching, messaging, review, and admin operations through JDBC.
// ============================================================================
class ApiServer {
    /** HTTP server and backend service layer. Routes API requests and coordinates authentication, profile, job, matching, messaging, review, and admin operations through JDBC. */
    /** TCP port used by the embedded HTTP server. */
    private final int port;
    /** Maps issued session tokens to authenticated user IDs. */
    private final Map<String, Long> sessions=new ConcurrentHashMap<>();
    /** Matching service used when calculating freelancer/job compatibility. */
    private final SmartMatchingEngine matcher=new SmartMatchingEngine();
    public ApiServer(int port) {
        this.port=port;
    }
    // HTTP SERVER LIFECYCLE AND STATIC FILE DELIVERY
    /** Starts the embedded HTTP server, registers the API and static-file contexts, and assigns a request executor. */
    public void start()throws IOException {
        HttpServer s=HttpServer.create(new InetSocketAddress(port), 0);
        s.createContext("/api/", this::api);
        s.createContext("/", this::staticFile);
        s.setExecutor(Executors.newCachedThreadPool());
        s.start();
    }
    /** Serves frontend files from the static resources directory and rejects unsafe path traversal. */
    private void staticFile(HttpExchange e)throws IOException {
        String p=e.getRequestURI().getPath();
        if(p.equals("/"))p="/index.html";
        if(p.contains("..")) {
            e.sendResponseHeaders(400, -1);
            return;
        }
        java.nio.file.Path f=java.nio.file.Path.of("src/main/resources/static"+p);
        if(!java.nio.file.Files.exists(f)) {
            e.sendResponseHeaders(404, -1);
            return;
        }
        String n=f.toString();
        String t=n.endsWith(".css")?"text/css":n.endsWith(".js")?"application/javascript":n.endsWith(".txt")?"text/plain":n.endsWith(".pdf")?"application/pdf":"text/html";
        byte[] b=java.nio.file.Files.readAllBytes(f);
        e.getResponseHeaders().set("Content-Type", t+"; charset=utf-8");
        e.sendResponseHeaders(200, b.length);
        e.getResponseBody().write(b);
        e.close();
    }
    /** Central API dispatcher. Handles CORS preflight, reads query/body parameters, selects the route, and serializes the response. */
    private void api(HttpExchange e)throws IOException {
        cors(e);
        if(e.getRequestMethod().equals("OPTIONS")) {
            e.sendResponseHeaders(204, -1);
            return;
        }
        try {
            String path=e.getRequestURI().getPath();
            Map<String, String> p=parse(e.getRequestURI().getRawQuery()==null?"":e.getRequestURI().getRawQuery());
            p.putAll(parse(new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            Object out;
            if(path.equals("/api/register"))out=register(p);
            else if(path.equals("/api/login"))out=login(p);
            else if(path.equals("/api/jobs")&&e.getRequestMethod().equals("GET"))out=jobs();
            else if(path.equals("/api/freelancers")&&e.getRequestMethod().equals("GET"))out=freelancers(p);
            else {
                long uid=auth(e);
                if(path.equals("/api/me"))out=user(uid);
                else if(path.equals("/api/profile")&&e.getRequestMethod().equals("GET"))out=profile(uid);
                else if(path.equals("/api/profile")&&e.getRequestMethod().equals("POST"))out=saveProfile(uid, p);
                else if(path.equals("/api/jobs"))out=createJob(uid, p);
                else if(path.equals("/api/my-jobs"))out=myJobs(uid);
                else if(path.equals("/api/job/delete"))out=deleteJob(uid, p);
                else if(path.equals("/api/apply"))out=apply(uid, p);
                else if(path.equals("/api/my-applications"))out=myApps(uid);
                else if(path.equals("/api/applicants"))out=applicants(uid, Long.parseLong(req(p, "jobId")));
                else if(path.equals("/api/application/decision"))out=decision(uid, p);
                else if(path.equals("/api/job/complete"))out=completeJob(uid, p);
                else if(path.equals("/api/review"))out=submitReview(uid, p);
                else if(path.equals("/api/my-reviews"))out=myReviews(uid);
                else if(path.equals("/api/match"))out=matcher.calculate(Long.parseLong(req(p, "freelancerId")), Long.parseLong(req(p, "jobId")));
                else if(path.equals("/api/message"))out=sendMessage(uid, p);
                else if(path.equals("/api/messages"))out=messages(uid, p);
                else if(path.equals("/api/conversations"))out=conversations(uid);
                else if(path.equals("/api/notifications"))out=notifications(uid);
                else if(path.equals("/api/admin/users")) {
                    role(uid, "ADMIN");
                    out=adminUsers();
                }
                else if(path.equals("/api/admin/stats")) {
                    role(uid, "ADMIN");
                    out=adminStats();
                }
                else if(path.equals("/api/admin/user-status")) {
                    role(uid, "ADMIN");
                    out=adminUserStatus(p);
                }
                else throw new IllegalArgumentException("Unknown API endpoint");
            }
            json(e, 200, out);
        }
        catch(SecurityException x) {
            json(e, 401, Map.of("error", x.getMessage()));
        }
        catch(IllegalArgumentException x) {
            json(e, 400, Map.of("error", x.getMessage()));
        }
        catch(Exception x) {
            x.printStackTrace();
            json(e, 500, Map.of("error", "Server error: "+x.getMessage()));
        }
    }
    // AUTHENTICATION AND USER MANAGEMENT
    /** Validates registration details, hashes the password, creates the user account, and creates the role-specific profile. */
    private Object register(Map<String, String> p)throws Exception {
        String role=req(p, "role").toUpperCase();
        if(!Set.of("FREELANCER", "CLIENT").contains(role))throw new IllegalArgumentException("Invalid role");
        String pass=req(p, "password");
        if(pass.length()<8)throw new IllegalArgumentException("Password must be at least 8 characters");
        try(Connection c=Database.getConnection()) {
            c.setAutoCommit(false);
            try(PreparedStatement q=c.prepareStatement("INSERT INTO users(name,email,password_hash,role) VALUES(?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                q.setString(1, req(p, "name"));
                q.setString(2, req(p, "email").toLowerCase());
                q.setString(3, PasswordUtil.hash(pass));
                q.setString(4, role);
                q.executeUpdate();
                try(ResultSet r=q.getGeneratedKeys()) {
                    r.next();
                    try(PreparedStatement z=c.prepareStatement(role.equals("FREELANCER")?"INSERT INTO freelancer_profiles(user_id) VALUES(?)":"INSERT INTO client_profiles(user_id) VALUES(?)")) {
                        z.setLong(1, r.getLong(1));
                        z.executeUpdate();
                    }
                }
                c.commit();
                return Map.of("message", "Registered successfully");
            }
            catch(Exception x) {
                c.rollback();
                throw x;
            }
        }
    }
    /** Authenticates an account by verifying its stored password hash and creates a session token. */
    private Object login(Map<String, String> p)throws Exception {
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT id,password_hash,role FROM users WHERE email=? AND is_active=TRUE")) {
            q.setString(1, req(p, "email").toLowerCase());
            try(ResultSet r=q.executeQuery()) {
                if(!r.next()||!PasswordUtil.verify(req(p, "password"), r.getString(2)))throw new SecurityException("Invalid email or password");
                String actualRole=r.getString(3);
                String expected=p.getOrDefault("role", "").toUpperCase();
                if(!expected.isBlank()&&!actualRole.equals(expected))throw new SecurityException("This account is not registered as "+expected.toLowerCase());
                String token=UUID.randomUUID().toString();
                sessions.put(token, r.getLong(1));
                return Map.of("token", token, "userId", r.getLong(1), "role", actualRole);
            }
        }
    }
    /** Reads the request authorization token and resolves it to the authenticated user ID. */
    private long auth(HttpExchange e) {
        String h=e.getRequestHeaders().getFirst("Authorization");
        if(h==null||!h.startsWith("Bearer "))throw new SecurityException("Login required");
        Long id=sessions.get(h.substring(7));
        if(id==null)throw new SecurityException("Session expired");
        return id;
    }
    // CURRENT USER AND PUBLIC JOB DISCOVERY
    /** Returns the current account details used by the client application. */
    private Object user(long id)throws SQLException {
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT id,name,email,role FROM users WHERE id=?")) {
            q.setLong(1, id);
            try(ResultSet r=q.executeQuery()) {
                r.next();
                return Map.of("id", r.getLong(1), "name", r.getString(2), "email", r.getString(3), "role", r.getString(4));
            }
        }
    }
    /** Retrieves open jobs and their related information for marketplace discovery. */
    private Object jobs()throws SQLException {
        List<Map<String, Object>> a=new ArrayList<>();
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT j.*,u.name client_name FROM jobs j JOIN users u ON u.id=j.client_id WHERE j.status='OPEN' ORDER BY j.created_at DESC"); ResultSet r=q.executeQuery()) {
            while(r.next()) {
                Map<String, Object> m=new LinkedHashMap<>();
                m.put("id", r.getLong("id"));
                m.put("clientId", r.getLong("client_id"));
                m.put("clientName", r.getString("client_name"));
                m.put("title", r.getString("title"));
                m.put("description", r.getString("description"));
                m.put("requiredSkills", r.getString("required_skills"));
                m.put("budget", r.getBigDecimal("budget"));
                m.put("experienceLevel", r.getString("experience_level"));
                m.put("deadline", r.getDate("deadline")==null?"":r.getDate("deadline").toString());
                m.put("createdAt", r.getTimestamp("created_at").toString());
                a.add(m);
            }
        }
        return a;
    }
    // JOB AND APPLICATION MANAGEMENT
    /** Creates a job for an authenticated client after checking the client role and required input. */
    private Object createJob(long uid, Map<String, String> p)throws Exception {
        role(uid, "CLIENT");
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("INSERT INTO jobs(client_id,title,description,required_skills,experience_level,budget,deadline) VALUES(?,?,?,?,?,?,?)")) {
            q.setLong(1, uid);
            q.setString(2, req(p, "title"));
            q.setString(3, req(p, "description"));
            q.setString(4, req(p, "requiredSkills"));
            q.setString(5, p.getOrDefault("experienceLevel", "INTERMEDIATE"));
            q.setBigDecimal(6, new java.math.BigDecimal(p.getOrDefault("budget", "0")));
            String d=p.get("deadline");
            if(d==null||d.isBlank())q.setNull(7, Types.DATE);
            else q.setDate(7, java.sql.Date.valueOf(d));
            q.executeUpdate();
            return Map.of("message", "Job posted");
        }
    }
    /** Submits a freelancer application for a job and records its cover letter and resume information. */
    private Object apply(long uid, Map<String, String> p)throws Exception {
        role(uid, "FREELANCER");
        long job=Long.parseLong(req(p, "jobId"));
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("INSERT INTO applications(job_id,freelancer_id,cover_letter,resume_url) SELECT id,?,?,? FROM jobs WHERE id=? AND status='OPEN'")) {
            q.setLong(1, uid);
            q.setString(2, p.getOrDefault("coverLetter", ""));
            q.setString(3, p.getOrDefault("resumeUrl", ""));
            q.setLong(4, job);
            if(q.executeUpdate()==0)throw new IllegalArgumentException("Job is not open");
            return Map.of("message", "Application submitted");
        }
        catch(SQLIntegrityConstraintViolationException x) {
            throw new IllegalArgumentException("Already applied");
        }
    }
    /** Returns the authenticated freelancer’s submitted applications. */
    private Object myApps(long uid)throws SQLException {
        List<Map<String, Object>> a=new ArrayList<>();
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT a.id,a.job_id,a.status,j.title,j.status FROM applications a JOIN jobs j ON j.id=a.job_id WHERE a.freelancer_id=?")) {
            q.setLong(1, uid);
            try(ResultSet r=q.executeQuery()) {
                while(r.next())a.add(Map.of("id", r.getLong(1), "jobId", r.getLong(2), "status", r.getString(3), "jobTitle", r.getString(4), "jobStatus", r.getString(5)));
            }
        }
        return a;
    }
    /** Lists applications submitted to a client-owned job. */
    private Object applicants(long uid, long job)throws Exception {
        List<Map<String, Object>> a=new ArrayList<>();
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT a.id,a.freelancer_id,a.status,u.name,u.email,COALESCE(fp.headline,''),COALESCE(fp.experience_years,0),COALESCE(a.resume_url,''),COALESCE(fp.bio,''),COALESCE(fp.education,''),COALESCE(fp.portfolio_url,'') FROM applications a JOIN jobs j ON j.id=a.job_id JOIN users u ON u.id=a.freelancer_id LEFT JOIN freelancer_profiles fp ON fp.user_id=u.id WHERE j.id=? AND j.client_id=?")) {
            q.setLong(1, job);
            q.setLong(2, uid);
            try(ResultSet r=q.executeQuery()) {
                while(r.next()) {
                    Map<String, Object> m=new LinkedHashMap<>();
                    m.put("applicationId", r.getLong(1));
                    m.put("freelancerId", r.getLong(2));
                    m.put("status", r.getString(3));
                    m.put("name", r.getString(4));
                    m.put("email", r.getString(5));
                    m.put("headline", r.getString(6));
                    m.put("experienceYears", r.getDouble(7));
                    m.put("resumeUrl", r.getString(8));
                    m.put("bio", r.getString(9));
                    m.put("education", r.getString(10));
                    m.put("portfolioUrl", r.getString(11));
                    m.put("match", matcher.calculate(r.getLong(2), job));
                    a.add(m);
                }
            }
        }
        return a;
    }
    /** Allows a client to accept or reject an application and updates related job/application state. */
    private Object decision(long uid, Map<String, String> p)throws Exception {
        role(uid, "CLIENT");
        long app=Long.parseLong(req(p, "applicationId"));
        String d=req(p, "decision").toUpperCase();
        if(!Set.of("ACCEPTED", "REJECTED").contains(d))throw new IllegalArgumentException("Invalid decision");
        try(Connection c=Database.getConnection()) {
            c.setAutoCommit(false);
            try {
                long job, freelancer;
                try(PreparedStatement q=c.prepareStatement("SELECT a.job_id,a.freelancer_id,a.status FROM applications a JOIN jobs j ON j.id=a.job_id WHERE a.id=? AND j.client_id=? FOR UPDATE")) {
                    q.setLong(1, app);
                    q.setLong(2, uid);
                    try(ResultSet r=q.executeQuery()) {
                        if(!r.next())throw new IllegalArgumentException("Application not found");
                        job=r.getLong(1);
                        freelancer=r.getLong(2);
                        if(!Set.of("PENDING", "UNDER_REVIEW").contains(r.getString(3)))throw new IllegalArgumentException("Already processed");
                    }
                }
                if(d.equals("ACCEPTED")) {
                    try(PreparedStatement q=c.prepareStatement("UPDATE applications SET status='ACCEPTED' WHERE id=?")) {
                        q.setLong(1, app);
                        q.executeUpdate();
                    }
                    try(PreparedStatement q=c.prepareStatement("UPDATE applications SET status='REJECTED' WHERE job_id=? AND id<>? AND status IN ('PENDING','UNDER_REVIEW')")) {
                        q.setLong(1, job);
                        q.setLong(2, app);
                        q.executeUpdate();
                    }
                    try(PreparedStatement q=c.prepareStatement("UPDATE jobs SET status='IN_PROGRESS' WHERE id=? AND status='OPEN'")) {
                        q.setLong(1, job);
                        if(q.executeUpdate()==0)throw new IllegalArgumentException("Job already assigned");
                    }
                    notify(c, freelancer, "Your application was accepted.");
                }
                else {
                    try(PreparedStatement q=c.prepareStatement("UPDATE applications SET status='REJECTED' WHERE id=?")) {
                        q.setLong(1, app);
                        q.executeUpdate();
                    }
                    notify(c, freelancer, "Your application was declined.");
                }
                c.commit();
                return Map.of("message", d.equals("ACCEPTED")?"Freelancer accepted; other pending applications rejected.":"Application rejected");
            }
            catch(Exception x) {
                c.rollback();
                throw x;
            }
        }
    }
    // MESSAGING AND NOTIFICATIONS
    /** Stores a message between marketplace users and creates a notification for the recipient. */
    private Object sendMessage(long uid, Map<String, String> p)throws Exception {
        long other=Long.parseLong(req(p, "recipientId"));
        if(uid==other)throw new IllegalArgumentException("Cannot message yourself");
        long one=Math.min(uid, other), two=Math.max(uid, other);
        String body=req(p, "body");
        Long job=p.get("jobId")==null||p.get("jobId").isBlank()?null:Long.parseLong(p.get("jobId"));
        try(Connection c=Database.getConnection()) {
            c.setAutoCommit(false);
            long conv;
            try(PreparedStatement q=c.prepareStatement("INSERT INTO conversations(user_one,user_two,job_id) VALUES(?,?,?) ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id)", Statement.RETURN_GENERATED_KEYS)) {
                q.setLong(1, one);
                q.setLong(2, two);
                if(job==null)q.setNull(3, Types.BIGINT);
                else q.setLong(3, job);
                q.executeUpdate();
                try(ResultSet r=q.getGeneratedKeys()) {
                    r.next();
                    conv=r.getLong(1);
                }
            }
            try(PreparedStatement q=c.prepareStatement("INSERT INTO messages(conversation_id,sender_id,body) VALUES(?,?,?)")) {
                q.setLong(1, conv);
                q.setLong(2, uid);
                q.setString(3, body);
                q.executeUpdate();
            }
            notify(c, other, "You have a new SkillConnect message.");
            c.commit();
            return Map.of("message", "Sent", "conversationId", conv);
        }
    }
    /** Retrieves the messages associated with the requested conversation. */
    private Object messages(long uid, Map<String, String> p)throws SQLException {
        long other=Long.parseLong(req(p, "otherUserId")), one=Math.min(uid, other), two=Math.max(uid, other);
        List<Map<String, Object>> a=new ArrayList<>();
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT m.sender_id,m.body,m.sent_at FROM conversations v JOIN messages m ON m.conversation_id=v.id WHERE v.user_one=? AND v.user_two=? ORDER BY m.sent_at")) {
            q.setLong(1, one);
            q.setLong(2, two);
            try(ResultSet r=q.executeQuery()) {
                while(r.next())a.add(Map.of("senderId", r.getLong(1), "body", r.getString(2), "sentAt", r.getTimestamp(3).toString()));
            }
        }
        return a;
    }
    /** Builds the authenticated user’s conversation list. */
    private Object conversations(long uid)throws SQLException {
        List<Map<String, Object>> a=new ArrayList<>();
        String sql="SELECT v.id,CASE WHEN v.user_one=? THEN v.user_two ELSE v.user_one END other_id,u.name,COALESCE((SELECT m.body FROM messages m WHERE m.conversation_id=v.id ORDER BY m.sent_at DESC LIMIT 1),'') last_message FROM conversations v JOIN users u ON u.id=CASE WHEN v.user_one=? THEN v.user_two ELSE v.user_one END WHERE v.user_one=? OR v.user_two=? ORDER BY v.created_at DESC";
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement(sql)) {
            q.setLong(1, uid);
            q.setLong(2, uid);
            q.setLong(3, uid);
            q.setLong(4, uid);
            try(ResultSet r=q.executeQuery()) {
                while(r.next()) {
                    Map<String, Object> m=new LinkedHashMap<>();
                    m.put("id", r.getLong(1));
                    m.put("otherUserId", r.getLong(2));
                    m.put("name", r.getString(3));
                    m.put("lastMessage", r.getString(4));
                    a.add(m);
                }
            }
        }
        return a;
    }
    /** Returns notifications belonging to the authenticated account. */
    private Object notifications(long uid)throws SQLException {
        List<Map<String, Object>> a=new ArrayList<>();
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT message,created_at FROM notifications WHERE user_id=? ORDER BY created_at DESC")) {
            q.setLong(1, uid);
            try(ResultSet r=q.executeQuery()) {
                while(r.next())a.add(Map.of("message", r.getString(1), "createdAt", r.getTimestamp(2).toString()));
            }
        }
        return a;
    }
    // ADMIN MANAGEMENT AND FREELANCER DISCOVERY
    /** Retrieves user account information for the administrator view. */
    private Object adminUsers()throws SQLException {
        List<Map<String, Object>> a=new ArrayList<>();
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT id,name,email,role,is_active FROM users"); ResultSet r=q.executeQuery()) {
            while(r.next())a.add(Map.of("id", r.getLong(1), "name", r.getString(2), "email", r.getString(3), "role", r.getString(4), "active", r.getBoolean(5)));
        }
        return a;
    }
    /** Searches active freelancer profiles and aggregates their listed skills. */
    private Object freelancers(Map<String, String> p)throws SQLException {
        List<Map<String, Object>> a=new ArrayList<>();
        String term="%"+p.getOrDefault("q", "").trim()+"%";
        String sql="SELECT u.id,u.name,COALESCE(fp.headline,''),COALESCE(fp.bio,''),COALESCE(fp.experience_years,0),COALESCE(fp.availability,'AVAILABLE'),COALESCE(GROUP_CONCAT(s.name SEPARATOR ', '),'') skills,COALESCE(fp.education,''),COALESCE(fp.resume_url,''),COALESCE(fp.portfolio_url,'') FROM users u JOIN freelancer_profiles fp ON fp.user_id=u.id LEFT JOIN freelancer_skills fs ON fs.freelancer_id=u.id LEFT JOIN skills s ON s.id=fs.skill_id WHERE u.role='FREELANCER' AND u.is_active=TRUE AND (u.name LIKE ? OR fp.headline LIKE ? OR fp.bio LIKE ? OR s.name LIKE ?) GROUP BY u.id,u.name,fp.headline,fp.bio,fp.experience_years,fp.availability,fp.education,fp.resume_url,fp.portfolio_url ORDER BY u.created_at DESC";
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement(sql)) {
            for(int i=1; i<=4; i++)q.setString(i, term);
            try(ResultSet r=q.executeQuery()) {
                while(r.next()) {
                    Map<String, Object> m=new LinkedHashMap<>();
                    m.put("id", r.getLong(1));
                    m.put("name", r.getString(2));
                    m.put("headline", r.getString(3));
                    m.put("bio", r.getString(4));
                    m.put("experienceYears", r.getDouble(5));
                    m.put("availability", r.getString(6));
                    m.put("skills", r.getString(7));
                    m.put("education", r.getString(8));
                    m.put("resumeUrl", r.getString(9));
                    m.put("portfolioUrl", r.getString(10));
                    a.add(m);
                }
            }
        }
        return a;
    }
    // PROFILE MANAGEMENT
    /** Loads the account profile and, for freelancers, the associated skill list. */
    private Object profile(long id)throws SQLException {
        Map<String, Object> m=new LinkedHashMap<>();
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT u.id,u.name,u.email,u.role,COALESCE(fp.headline,''),COALESCE(fp.bio,''),COALESCE(fp.education,''),COALESCE(fp.experience_years,0),COALESCE(fp.availability,'AVAILABLE'),COALESCE(fp.profile_picture,''),COALESCE(fp.resume_url,''),COALESCE(fp.portfolio_url,''),COALESCE(cp.company_name,''),COALESCE(cp.website,''),COALESCE(cp.about,'') FROM users u LEFT JOIN freelancer_profiles fp ON fp.user_id=u.id LEFT JOIN client_profiles cp ON cp.user_id=u.id WHERE u.id=?")) {
            q.setLong(1, id);
            try(ResultSet r=q.executeQuery()) {
                if(!r.next())throw new IllegalArgumentException("Profile not found");
                String[] keys= {
                    "id", "name", "email", "role", "headline", "bio", "education", "experienceYears", "availability", "profilePicture", "resumeUrl", "portfolioUrl", "companyName", "website", "about"
                }
                ;
                for(int i=0; i<keys.length; i++)m.put(keys[i], r.getObject(i+1));
            }
        }
        if("FREELANCER".equals(m.get("role"))) {
            List<String> skills=new ArrayList<>();
            try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT s.name FROM freelancer_skills fs JOIN skills s ON s.id=fs.skill_id WHERE fs.freelancer_id=?")) {
                q.setLong(1, id);
                try(ResultSet r=q.executeQuery()) {
                    while(r.next())skills.add(r.getString(1));
                }
            }
            m.put("skills", String.join(", ", skills));
        }
        return m;
    }
    /** Updates the user name and role-specific profile fields in a JDBC transaction. */
    private Object saveProfile(long id, Map<String, String> p)throws Exception {
        Map<String, Object> me=(Map<String, Object>)user(id);
        String role=(String)me.get("role");
        try(Connection c=Database.getConnection()) {
            c.setAutoCommit(false);
            try(PreparedStatement q=c.prepareStatement("UPDATE users SET name=? WHERE id=?")) {
                q.setString(1, req(p, "name"));
                q.setLong(2, id);
                q.executeUpdate();
            }
            if("FREELANCER".equals(role)) {
                try(PreparedStatement q=c.prepareStatement("UPDATE freelancer_profiles SET headline=?,bio=?,education=?,experience_years=?,availability=?,profile_picture=?,resume_url=?,portfolio_url=? WHERE user_id=?")) {
                    q.setString(1, p.getOrDefault("headline", ""));
                    q.setString(2, p.getOrDefault("bio", ""));
                    q.setString(3, p.getOrDefault("education", ""));
                    q.setBigDecimal(4, new java.math.BigDecimal(p.getOrDefault("experienceYears", "0")));
                    q.setString(5, p.getOrDefault("availability", "AVAILABLE"));
                    q.setString(6, p.getOrDefault("profilePicture", ""));
                    q.setString(7, p.getOrDefault("resumeUrl", ""));
                    q.setString(8, p.getOrDefault("portfolioUrl", ""));
                    q.setLong(9, id);
                    q.executeUpdate();
                }
                try(PreparedStatement d=c.prepareStatement("DELETE FROM freelancer_skills WHERE freelancer_id=?")) {
                    d.setLong(1, id);
                    d.executeUpdate();
                }
                for(String skill:p.getOrDefault("skills", "").split(",")) {
                    String s=skill.trim();
                    if(!s.isEmpty()) {
                        try(PreparedStatement z=c.prepareStatement("INSERT INTO skills(name) VALUES(?) ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id)")) {
                            z.setString(1, s);
                            z.executeUpdate();
                            try(ResultSet r=z.getGeneratedKeys()) {
                                if(r.next())try(PreparedStatement x=c.prepareStatement("INSERT IGNORE INTO freelancer_skills(freelancer_id,skill_id) VALUES(?,?)")) {
                                    x.setLong(1, id);
                                    x.setLong(2, r.getLong(1));
                                    x.executeUpdate();
                                }
                            }
                        }
                    }
                }
            }
            else if("CLIENT".equals(role)) {
                try(PreparedStatement q=c.prepareStatement("UPDATE client_profiles SET company_name=?,website=?,about=? WHERE user_id=?")) {
                    q.setString(1, p.getOrDefault("companyName", ""));
                    q.setString(2, p.getOrDefault("website", ""));
                    q.setString(3, p.getOrDefault("about", ""));
                    q.setLong(4, id);
                    q.executeUpdate();
                }
            }
            c.commit();
            return Map.of("message", "Profile updated");
        }
    }
    /** Returns jobs posted by the authenticated client together with applicant counts. */
    private Object myJobs(long uid)throws SQLException {
        role(uid, "CLIENT");
        List<Map<String, Object>> a=new ArrayList<>();
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT j.id,j.title,j.status,j.budget,j.created_at,(SELECT COUNT(*) FROM applications x WHERE x.job_id=j.id) applicants FROM jobs j WHERE j.client_id=? ORDER BY j.created_at DESC")) {
            q.setLong(1, uid);
            try(ResultSet r=q.executeQuery()) {
                while(r.next()) {
                    Map<String, Object> m=new LinkedHashMap<>();
                    m.put("id", r.getLong(1));
                    m.put("title", r.getString(2));
                    m.put("status", r.getString(3));
                    m.put("budget", r.getBigDecimal(4));
                    m.put("createdAt", r.getTimestamp(5).toString());
                    m.put("applicants", r.getInt(6));
                    a.add(m);
                }
            }
        }
        return a;
    }
    /** Deletes a client-owned job only when its current status permits deletion. */
    private Object deleteJob(long uid, Map<String, String> p)throws Exception {
        role(uid, "CLIENT");
        long job=Long.parseLong(req(p, "jobId"));
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("DELETE FROM jobs WHERE id=? AND client_id=? AND status IN ('OPEN','CANCELLED')")) {
            q.setLong(1, job);
            q.setLong(2, uid);
            if(q.executeUpdate()==0)throw new IllegalArgumentException("Project not found, or it cannot be deleted after work has started or completed.");
        }
        return Map.of("message", "Project deleted successfully");
    }
    /** Marks the active accepted project as completed, updates work history, and notifies the freelancer. */
    private Object completeJob(long uid, Map<String, String> p)throws Exception {
        role(uid, "CLIENT");
        long job=Long.parseLong(req(p, "jobId"));
        try(Connection c=Database.getConnection()) {
            c.setAutoCommit(false);
            try {
                long freelancer;
                try(PreparedStatement q=c.prepareStatement("SELECT a.freelancer_id FROM jobs j JOIN applications a ON a.job_id=j.id AND a.status='ACCEPTED' WHERE j.id=? AND j.client_id=? AND j.status='IN_PROGRESS' FOR UPDATE")) {
                    q.setLong(1, job);
                    q.setLong(2, uid);
                    try(ResultSet r=q.executeQuery()) {
                        if(!r.next())throw new IllegalArgumentException("No active accepted project was found.");
                        freelancer=r.getLong(1);
                    }
                }
                try(PreparedStatement q=c.prepareStatement("UPDATE jobs SET status='COMPLETED' WHERE id=? AND client_id=?")) {
                    q.setLong(1, job);
                    q.setLong(2, uid);
                    q.executeUpdate();
                }
                try(PreparedStatement q=c.prepareStatement("UPDATE applications SET status='COMPLETED' WHERE job_id=? AND freelancer_id=? AND status='ACCEPTED'")) {
                    q.setLong(1, job);
                    q.setLong(2, freelancer);
                    q.executeUpdate();
                }
                try(PreparedStatement q=c.prepareStatement("INSERT INTO work_history(freelancer_id,job_id,summary) VALUES(?,?,?)")) {
                    q.setLong(1, freelancer);
                    q.setLong(2, job);
                    q.setString(3, "Completed project");
                    q.executeUpdate();
                }
                notify(c, freelancer, "Your project has been marked completed. Please leave a review for the client.");
                c.commit();
                return Map.of("message", "Project marked completed. Both parties can now leave a review.");
            }
            catch(Exception x) {
                c.rollback();
                throw x;
            }
        }
    }
    // REVIEWS AND RATINGS
    /** Validates a completed project and stores a review from one project participant to the other. */
    private Object submitReview(long uid, Map<String, String> p)throws Exception {
        long job=Long.parseLong(req(p, "jobId"));
        int rating=Integer.parseInt(req(p, "rating"));
        if(rating<1||rating>5)throw new IllegalArgumentException("Rating must be between 1 and 5.");
        String review=p.getOrDefault("reviewText", "");
        try(Connection c=Database.getConnection()) {
            long client, freelancer;
            try(PreparedStatement q=c.prepareStatement("SELECT j.client_id,a.freelancer_id,j.status FROM jobs j JOIN applications a ON a.job_id=j.id AND a.status='COMPLETED' WHERE j.id=?")) {
                q.setLong(1, job);
                try(ResultSet r=q.executeQuery()) {
                    if(!r.next()||!"COMPLETED".equals(r.getString(3)))throw new IllegalArgumentException("Reviews are available only after project completion.");
                    client=r.getLong(1);
                    freelancer=r.getLong(2);
                }
            }
            String roleName;
            try(PreparedStatement q=c.prepareStatement("SELECT role FROM users WHERE id=?")) {
                q.setLong(1, uid);
                try(ResultSet r=q.executeQuery()) {
                    if(!r.next())throw new SecurityException("Account not found");
                    roleName=r.getString(1);
                }
            }
            long reviewee;
            if(uid==client&&"CLIENT".equals(roleName))reviewee=freelancer;
            else if(uid==freelancer&&"FREELANCER".equals(roleName))reviewee=client;
            else throw new SecurityException("Only the client and assigned freelancer can review each other.");
            try(PreparedStatement q=c.prepareStatement("INSERT INTO reviews(job_id,freelancer_id,client_id,rating,communication_rating,delivery_rating,review_text,reviewer_id,reviewee_id) VALUES(?,?,?,?,5,5,?,?,?)")) {
                q.setLong(1, job);
                q.setLong(2, freelancer);
                q.setLong(3, client);
                q.setInt(4, rating);
                q.setString(5, review);
                q.setLong(6, uid);
                q.setLong(7, reviewee);
                q.executeUpdate();
            }
            catch(SQLIntegrityConstraintViolationException ex) {
                throw new IllegalArgumentException("You have already reviewed this project.");
            }
            notify(c, reviewee, "You received a new project review.");
            return Map.of("message", "Review submitted successfully.");
        }
    }
    /** Retrieves reviews received by the authenticated user. */
    private Object myReviews(long uid)throws SQLException {
        List<Map<String, Object>> rows=new ArrayList<>();
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT r.id,r.job_id,j.title,r.rating,r.review_text,u.name,r.created_at FROM reviews r JOIN jobs j ON j.id=r.job_id JOIN users u ON u.id=r.reviewer_id WHERE r.reviewee_id=? ORDER BY r.created_at DESC")) {
            q.setLong(1, uid);
            try(ResultSet r=q.executeQuery()) {
                while(r.next()) {
                    Map<String, Object> m=new LinkedHashMap<>();
                    m.put("id", r.getLong(1));
                    m.put("jobId", r.getLong(2));
                    m.put("jobTitle", r.getString(3));
                    m.put("rating", r.getInt(4));
                    m.put("reviewText", r.getString(5));
                    m.put("reviewer", r.getString(6));
                    m.put("createdAt", r.getTimestamp(7).toString());
                    rows.add(m);
                }
            }
        }
        return rows;
    }
    /** Calculates marketplace totals for users, jobs, applications, freelancers, and clients. */
    private Object adminStats()throws SQLException {
        Map<String, Object> m=new LinkedHashMap<>();
        try(Connection c=Database.getConnection(); Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT (SELECT COUNT(*) FROM users) users,(SELECT COUNT(*) FROM jobs) projects,(SELECT COUNT(*) FROM applications) applications,(SELECT COUNT(*) FROM users WHERE role='FREELANCER') freelancers,(SELECT COUNT(*) FROM users WHERE role='CLIENT') clients")) {
            r.next();
            m.put("users", r.getInt(1));
            m.put("projects", r.getInt(2));
            m.put("applications", r.getInt(3));
            m.put("freelancers", r.getInt(4));
            m.put("clients", r.getInt(5));
        }
        return m;
    }
    /** Activates or deactivates a non-administrator account. */
    private Object adminUserStatus(Map<String, String> p)throws SQLException {
        long id=Long.parseLong(req(p, "userId"));
        boolean active=Boolean.parseBoolean(req(p, "active"));
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("UPDATE users SET is_active=? WHERE id=? AND role<>'ADMIN'")) {
            q.setBoolean(1, active);
            q.setLong(2, id);
            q.executeUpdate();
        }
        return Map.of("message", "Account status updated");
    }
    // SHARED AUTHORIZATION, NOTIFICATION, REQUEST AND JSON HELPERS
    /** Checks the account role before allowing a role-restricted operation. */
    private void role(long id, String expected)throws SQLException {
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("SELECT role FROM users WHERE id=?")) {
            q.setLong(1, id);
            try(ResultSet r=q.executeQuery()) {
                if(!r.next()||!expected.equals(r.getString(1)))throw new SecurityException("Access denied");
            }
        }
    }
    /** Inserts a notification for a user using the caller’s existing JDBC connection. */
    private void notify(Connection c, long id, String msg)throws SQLException {
        try(PreparedStatement q=c.prepareStatement("INSERT INTO notifications(user_id,message) VALUES(?,?)")) {
            q.setLong(1, id);
            q.setString(2, msg);
            q.executeUpdate();
        }
    }
    /** Reads a required request parameter and rejects missing or blank values. */
    private String req(Map<String, String> p, String k) {
        String v=p.get(k);
        if(v==null||v.isBlank())throw new IllegalArgumentException("Missing "+k);
        return v.trim();
    }
    /** Decodes URL-encoded key/value parameters into a request map. */
    private Map<String, String> parse(String s) {
        Map<String, String> m=new HashMap<>();
        for(String x:s.split("&")) {
            String[] a=x.split("=", 2);
            try {
                m.put(URLDecoder.decode(a[0], "UTF-8"), a.length>1?URLDecoder.decode(a[1], "UTF-8"):"");
            }
            catch(Exception ignored) {
            }
        }
        return m;
    }
    /** Adds the cross-origin request headers used by the frontend. */
    private void cors(HttpExchange e) {
        e.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        e.getResponseHeaders().set("Access-Control-Allow-Headers", "Authorization, Content-Type");
        e.getResponseHeaders().set("Access-Control-Allow-Methods", "GET,POST,OPTIONS");
    }
    /** Writes an object as an HTTP JSON response with the supplied status code. */
    private void json(HttpExchange e, int status, Object o)throws IOException {
        byte[] b=toJson(o).getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        e.sendResponseHeaders(status, b.length);
        e.getResponseBody().write(b);
        e.close();
    }
    /** Converts supported Java values, maps, and collections into JSON text. */
    private String toJson(Object o) {
        if(o==null)return"null";
        if(o instanceof Number||o instanceof Boolean)return o.toString();
        if(o instanceof Map<?, ?> m) {
            List<String>a=new ArrayList<>();
            m.forEach((k, v)->a.add(quote(k.toString())+":"+toJson(v)));
            return"{"+String.join(",", a)+"}";
        }
        if(o instanceof Iterable<?> i) {
            List<String>a=new ArrayList<>();
            for(Object x:i)a.add(toJson(x));
            return"["+String.join(",", a)+"]";
        }
        return quote(o.toString());
    }
    /** Escapes a string so it can safely be represented as a JSON string value. */
    private String quote(String s) {
        return"\""+s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r")+"\"";
    }
}


// ============================================================================
// DEMOSEEDER — Creates or refreshes sample accounts, profiles, jobs, and applications for demonstrations. Uses JDBC transactions to keep related seed operations consistent.
// ============================================================================
class DemoSeeder {
    /** Creates or refreshes sample accounts, profiles, jobs, and applications for demonstrations. Uses JDBC transactions to keep related seed operations consistent. */
    private record Account(long id, String email, String password) {
    }
    public static void main(String[] args) throws Exception {
        try (Connection c = Database.getConnection()) {
            c.setAutoCommit(false);
            try {
                Account alex = user(c, "Alex Kumar", "alex.freelancer@skillconnect.demo", "Alex@12345", "FREELANCER");
                Account priya = user(c, "Priya Sharma", "priya.freelancer@skillconnect.demo", "Priya@12345", "FREELANCER");
                Account nexora = user(c, "Nexora Technologies", "nexora.client@skillconnect.demo", "Nexora@12345", "CLIENT");
                Account bright = user(c, "BrightPath Analytics", "brightpath.client@skillconnect.demo", "Bright@12345", "CLIENT");
                freelancer(c, alex.id(), "Java Backend Developer",
                "Computer science graduate focused on Java backend development, REST APIs and relational databases. Enjoys building maintainable services and collaborating with product teams.",
                "B.E. Computer Science and Engineering — 2025–2029",
                2.0, "AVAILABLE", "/demo-resumes/alex-kumar-resume.txt",
                "https://github.com/", "Java, MySQL, HTML, CSS, JavaScript, REST APIs");
                freelancer(c, priya.id(), "Python & Data Analytics Developer",
                "Entry-level developer with hands-on project experience in Python, data cleaning, dashboards and SQL. Interested in turning operational data into clear decisions.",
                "B.E. Computer Science and Engineering — 2025–2029",
                1.5, "AVAILABLE", "/demo-resumes/priya-sharma-resume.txt",
                "https://github.com/", "Python, SQL, MySQL, Pandas, Data Analysis, Streamlit, HTML");
                client(c, nexora.id(), "Nexora Technologies", "https://example.com",
                "A sample software product company seeking dependable developers for customer-facing web platforms.");
                client(c, bright.id(), "BrightPath Analytics", "https://example.com",
                "A sample analytics consultancy building practical reporting and data-visualisation tools.");
                long jobA = job(c, nexora.id(), "Java Backend API Developer",
                "Build and improve a small REST API for a project marketplace. Work includes designing endpoints, validating requests, integrating MySQL and writing clear documentation. Applicants should explain relevant projects and their approach to database design.",
                "Java, MySQL, REST APIs, SQL", "INTERMEDIATE", 28000);
                long jobB = job(c, bright.id(), "Python Data Dashboard Developer",
                "Create a data dashboard that imports CSV data, cleans and analyses records, and presents useful charts and summary metrics. Experience with Python, Pandas, SQL and Streamlit is useful. Include a portfolio or sample project with your application.",
                "Python, Pandas, Data Analysis, SQL, Streamlit", "ENTRY", 22000);
                apply(c, jobA, alex.id(), "I have built Java and MySQL projects and can implement API endpoints, database queries and validation. I would begin by confirming the data model and API contract.", "/demo-resumes/alex-kumar-resume.txt");
                apply(c, jobA, priya.id(), "I have a foundation in SQL and application development and would be interested in contributing to the data and integration portions while extending my Java skills.", "/demo-resumes/priya-sharma-resume.txt");
                apply(c, jobB, priya.id(), "My Python, Pandas and dashboard project experience aligns with this work. I can clean the source data, build the analysis and present the results in a Streamlit dashboard.", "/demo-resumes/priya-sharma-resume.txt");
                c.commit();
                System.out.println("Demo data is ready. Existing demo accounts were refreshed; no duplicate projects or applications were created.");
                System.out.println("Freelancer 1: alex.freelancer@skillconnect.demo / Alex@12345");
                System.out.println("Freelancer 2: priya.freelancer@skillconnect.demo / Priya@12345");
                System.out.println("Client 1: nexora.client@skillconnect.demo / Nexora@12345");
                System.out.println("Client 2: brightpath.client@skillconnect.demo / Bright@12345");
            }
            catch (Exception ex) {
                c.rollback();
                throw ex;
            }
        }
    }
    /** Creates or refreshes a demo account and returns its generated database ID and credentials. */
    private static Account user(Connection c, String name, String email, String password, String role) throws Exception {
        try (PreparedStatement q=c.prepareStatement(
        "INSERT INTO users(name,email,password_hash,role,is_active) VALUES(?,?,?,?,TRUE) " +
        "ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id),name=VALUES(name),password_hash=VALUES(password_hash),role=VALUES(role),is_active=TRUE", Statement.RETURN_GENERATED_KEYS)) {
            q.setString(1, name);
            q.setString(2, email);
            q.setString(3, PasswordUtil.hash(password));
            q.setString(4, role);
            q.executeUpdate();
            try (ResultSet r=q.getGeneratedKeys()) {
                if(r.next()) return new Account(r.getLong(1), email, password);
            }
        }
        throw new SQLException("Could not create demo account: "+email);
    }
    /** Creates or updates a freelancer profile and replaces its skill associations. */
    private static void freelancer(Connection c, long id, String headline, String bio, String education, double years, String availability, String resume, String portfolio, String skills)throws Exception {
        try(PreparedStatement q=c.prepareStatement("INSERT INTO freelancer_profiles(user_id,headline,bio,education,experience_years,availability,resume_url,portfolio_url) VALUES(?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE headline=VALUES(headline),bio=VALUES(bio),education=VALUES(education),experience_years=VALUES(experience_years),availability=VALUES(availability),resume_url=VALUES(resume_url),portfolio_url=VALUES(portfolio_url)")) {
            q.setLong(1, id);
            q.setString(2, headline);
            q.setString(3, bio);
            q.setString(4, education);
            q.setDouble(5, years);
            q.setString(6, availability);
            q.setString(7, resume);
            q.setString(8, portfolio);
            q.executeUpdate();
        }
        try(PreparedStatement q=c.prepareStatement("DELETE FROM freelancer_skills WHERE freelancer_id=?")) {
            q.setLong(1, id);
            q.executeUpdate();
        }
        for(String skill:skills.split(",")) {
            long sid;
            try(PreparedStatement q=c.prepareStatement("INSERT INTO skills(name) VALUES(?) ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id)", Statement.RETURN_GENERATED_KEYS)) {
                q.setString(1, skill.trim());
                q.executeUpdate();
                try(ResultSet r=q.getGeneratedKeys()) {
                    r.next();
                    sid=r.getLong(1);
                }
            }
            try(PreparedStatement q=c.prepareStatement("INSERT IGNORE INTO freelancer_skills(freelancer_id,skill_id,proficiency) VALUES(?,?,?)")) {
                q.setLong(1, id);
                q.setLong(2, sid);
                q.setString(3, "INTERMEDIATE");
                q.executeUpdate();
            }
        }
    }
    /** Creates or updates the company profile for a demo client. */
    private static void client(Connection c, long id, String company, String website, String about)throws Exception {
        try(PreparedStatement q=c.prepareStatement("INSERT INTO client_profiles(user_id,company_name,website,about) VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE company_name=VALUES(company_name),website=VALUES(website),about=VALUES(about)")) {
            q.setLong(1, id);
            q.setString(2, company);
            q.setString(3, website);
            q.setString(4, about);
            q.executeUpdate();
        }
    }
    /** Updates an existing demo job with the same client/title or inserts it if it does not exist. */
    private static long job(Connection c, long client, String title, String description, String skills, String level, double budget)throws Exception {
        try(PreparedStatement q=c.prepareStatement("SELECT id FROM jobs WHERE client_id=? AND title=?")) {
            q.setLong(1, client);
            q.setString(2, title);
            try(ResultSet r=q.executeQuery()) {
                if(r.next()) {
                    long id=r.getLong(1);
                    try(PreparedStatement u=c.prepareStatement("UPDATE jobs SET description=?,required_skills=?,experience_level=?,budget=?,status='OPEN' WHERE id=?")) {
                        u.setString(1, description);
                        u.setString(2, skills);
                        u.setString(3, level);
                        u.setDouble(4, budget);
                        u.setLong(5, id);
                        u.executeUpdate();
                    }
                    return id;
                }
            }
        }
        try(PreparedStatement q=c.prepareStatement("INSERT INTO jobs(client_id,title,description,required_skills,experience_level,budget,status) VALUES(?,?,?,?,?,?, 'OPEN')", Statement.RETURN_GENERATED_KEYS)) {
            q.setLong(1, client);
            q.setString(2, title);
            q.setString(3, description);
            q.setString(4, skills);
            q.setString(5, level);
            q.setDouble(6, budget);
            q.executeUpdate();
            try(ResultSet r=q.getGeneratedKeys()) {
                r.next();
                return r.getLong(1);
            }
        }
    }
    /** Creates or refreshes a demo application for the specified job and freelancer. */
    private static void apply(Connection c, long job, long freelancer, String cover, String resume)throws SQLException {
        try(PreparedStatement q=c.prepareStatement("INSERT INTO applications(job_id,freelancer_id,cover_letter,resume_url) VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE cover_letter=VALUES(cover_letter),resume_url=VALUES(resume_url),status='PENDING'")) {
            q.setLong(1, job);
            q.setLong(2, freelancer);
            q.setString(3, cover);
            q.setString(4, resume);
            q.executeUpdate();
        }
    }
}


// ============================================================================
// ADMINSEEDER — Command-line utility for creating an administrator account.
// ============================================================================
class AdminSeeder {
    /** Command-line utility for creating an administrator account. */
    public static void main(String[] args) throws Exception {
        Scanner in=new Scanner(System.in);
        System.out.print("Admin name: ");
        String name=in.nextLine().trim();
        System.out.print("Admin email: ");
        String email=in.nextLine().trim();
        System.out.print("Admin password (8+ characters): ");
        String password=in.nextLine();
        if(password.length()<8)throw new IllegalArgumentException("Password must be at least 8 characters.");
        try(Connection c=Database.getConnection(); PreparedStatement q=c.prepareStatement("INSERT INTO users(name,email,password_hash,role) VALUES(?,?,?,'ADMIN')")) {
            q.setString(1, name);
            q.setString(2, email.toLowerCase());
            q.setString(3, PasswordUtil.hash(password));
            q.executeUpdate();
            System.out.println("Administrator account created. Use the Admin login on the homepage.");
        }
    }
}


// ============================================================================
// MAIN — Application entry point: verifies the database connection and starts the HTTP API server.
// ============================================================================
public class Main {
    /** Application entry point: verifies the database connection and starts the HTTP API server. */
    public static void main(String[] args) throws Exception {
        Database.testConnection();
        new ApiServer(8080).start();
        System.out.println("SkillConnect: http://localhost:8080");
    }
}


