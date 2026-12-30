# Sentix — Java 21, Spring Boot 4, Security, Git & Cloud Interview Notes

> **Student-Friendly Study Guide (Hinglish + Real-World Examples)**
> *Isko apne GitHub repo (`lakhanpatidar7316/Sentix`) me upload kar do — GitHub website ya phone app pe kahin se bhi padh sakte ho!*

---

## 🎤 Quick Intro: "Tell Me About Your Sentix Project"

### 30-Second Version
> "I built **Sentix**, a full-stack feedback and sentiment analysis web app using **Java 21, Spring Boot 4.2.1, Spring Security (JWT + BCrypt), MySQL/PostgreSQL (JPA),** and a responsive HTML/CSS/JS frontend. Users can sign up/login, analyze raw paragraphs or upload `.txt`/`.csv` feedback files, view sentiment scores and ranked keywords (powered by `TreeMap`, `ArrayList`, and `Comparator`), save history, and export reports as CSV. It uses a file-based **English + Hinglish lexicon (6,800+ words)** that supports negation, intensifiers, and live updates, and is deployed via **Docker on Render + Neon PostgreSQL**."

### Live Links (Remember These!)
- **Live App:** `https://sentix-4ekw.onrender.com`
- **GitHub Repo:** `https://github.com/lakhanpatidar7316/Sentix`

---

## 1. Core Java & Collections (Used in Sentix)

### Q1. Tumne `HashSet` kyu use kiya word lists ke liye, `ArrayList` kyu nahi?
- **Answer:** `HashSet` me search (`contains()`) average **O(1)** time me hota hai (chahe 6,800 words hon ya 60,000!). `ArrayList` me har word ko start se end tak scan karna padta hai — **O(n)** time.
- **Real-world example:** Socho ek 7,000 pages ki dictionary me word dhoondhna:
  - `ArrayList` = page 1 se end tak ek-ek line padhna.
  - `HashSet` = seedha exact index pe jump maarna!

### Q2. `TreeMap` aur `Comparator` kaha use hua?
- **Answer:**
  - `TreeMap<String, Integer>` matched sentiment keywords aur unki count store karta hai — automatically **alphabetical order** me sorted rehta hai.
  - Phir entries ko `ArrayList` me daal ke custom **`Comparator`** se **highest frequency first** sort karte hain (tie hone pe alphabetical!).
- **Real-world example:** Swiggy/Amazon reviews me "Top Mentioned Words" — jaise `fast (12)`, `clean (7)`, `late (3)`.

### Q3. `ConcurrentHashMap.newKeySet()` kyu use kiya `HashSet` ki jagah?
- **Answer:** Normal `HashSet` thread-safe nahi hai. Web server pe ek saath multiple users analysis run kar sakte hain aur usi time koi naya word `addWord()` se add ho sakta hai — `ConcurrentHashMap.newKeySet()` crash (`ConcurrentModificationException`) se bachata hai.

### Q4. Java 21 `record` kya hota hai? Tumne DTOs me kyu use kiya?
- **Answer:** `record` immutable data class hota hai jo constructor, getters, `equals()`, `hashCode()`, aur `toString()` automatically generate kar deta hai — kam boilerplate code!
- **Example:** `public record LoginRequest(String email, String password) {}` (50 lines ki class → 1 line!).

---

## 2. Spring Boot 4 & Project Architecture

### Q5. Layered Architecture kya hoti hai? Sentix ke packages explain karo.
- **Answer:** Har layer ka ek clear kaam hota hai (*Separation of Concerns*):
  - **`controller/`** — HTTP requests receive karna & JSON response bhejna (Receptionist)
  - **`service/`** — Actual business logic (Sentiment engine, file handling) (Chef / Brain)
  - **`repository/`** — Database queries via JPA (Storekeeper)
  - **`entity/`** — Database table mapping classes (Data Blueprint)
  - **`dto/`** — Request/Response objects (Safe parcel box)
  - **`security/`** — Login, JWT verification, CORS, BCrypt (Security Guard)
- **Real-world example:** Restaurant — Customer (`Browser`) → Waiter (`Controller`) → Chef (`Service`) → Fridge (`Repository` + `DB`). Waiter khana nahi pakata!

### Q6. Dependency Injection (Constructor Injection) kya hai?
- **Answer:** Class khud `new SentimentService()` nahi banati — Spring automatically object (**Bean**) bana ke constructor me pass kar deta hai.
- **Benefit:** Loose coupling, easy testing, aur easy upgrade (e.g., kal ko `AiSentimentService` swap karna super easy!).

### Q7. `@PostConstruct` kya karta hai?
- **Answer:** `@PostConstruct` wala method Spring bean create hone ke **turant baad ek baar** run hota hai. Sentix me `LexiconStorageService.init()` isse startup pe chaaron `.txt` files ek baar memory me load karta hai — har request pe file disk se dubara read nahi hoti (bahut fast!).

### Q8. Spring Profiles kya hote hain? Tumne kaise use kiye?
- **Answer:** Alag environment ke liye alag settings:
  - **Default (`application.properties`)** → Local laptop **MySQL 8** (`${MYSQL_PASSWORD}`)
  - **`prod` (`application-prod.properties`)** → Live **Render + Neon PostgreSQL** (`SPRING_PROFILES_ACTIVE=prod`)
- **Benefit:** Java code **1 line bhi change nahi** hota!

### Q9. Environment Variables kyu use karte hain?
- **Answer:** Real passwords (`MYSQL_PASSWORD`, `DB_PASSWORD`, `JWT_SECRET`) kabhi code ya GitHub pe hardcode nahi karte. Environment variables code ke bahar (IntelliJ Run Config / Render dashboard) securely rakhe jaate hain.

---

## 3. Database, JPA & Hibernate

### Q10. `@Entity` aur `@ManyToOne` ka kya matlab hai?
- **Answer:**
  - `@Entity` Java class ko database table se map karta hai (`User` → `users`, `AnalysisRecord` → `analysis_records`).
  - `@ManyToOne` relationship batata hai: **Bahut saare `AnalysisRecord` ek single `User` ke ho sakte hain** (Foreign Key: `user_id`).

### Q11. `JpaRepository` se bina SQL likhe queries kaise chalti hain?
- **Answer:** Spring Data JPA **derived method names** se SQL auto-generate karta hai.
  - `findByEmailIgnoreCase(email)` → `SELECT * FROM users WHERE LOWER(email) = LOWER(?)`
  - `findByIdAndUserId(id, userId)` → PreparedStatement use karta hai → **SQL Injection safe!**

### Q12. Locally MySQL aur Live pe PostgreSQL — kaise chala bina code badle?
- **Answer:** **Hibernate ORM** dialect translate karta hai! MySQL driver local pe `MySQLDialect` use karta hai, aur Neon PostgreSQL live pe `PostgreSQLDialect`. Java entities aur repository methods **100% same** rehte hain.

### Q13. `spring.jpa.hibernate.ddl-auto=update` kya karta hai?
- **Answer:** Startup pe agar `users` ya `analysis_records` table nahi hai to auto-create kar deta hai, aur naye columns add karta hai bina purana data delete kiye. *(Large production enterprise apps me Flyway/Liquibase migrations prefer hoti hain.)*

---

## 4. Spring Security 7, BCrypt & JWT

### Q14. Hashing (`BCrypt`) vs Encryption me kya difference hai?
- **Answer:**
  - **Encryption (2-way):** Data encrypt karke key se wapas original padh sakte hain.
  - **Hashing (1-way):** Password ko scrambled hash banate hain — **wapas original password koi nahi nikal sakta** (even admin bhi nahi!). Login ke waqt `passwordEncoder.matches(input, savedHash)` se verify hota hai.
- **Bonus:** BCrypt automatically random **salt** add karta hai, so 2 users ka same password `"123456"` hone pe bhi unka hash **alag** hota hai!

### Q15. JWT (JSON Web Token) kya hai aur kaise kaam karta hai?
- **Answer:** JWT ek digitally signed token hai (**3 parts: `Header.Payload.Signature`**).
  1. Login successful → server signed JWT deta hai (24 hr expiry).
  2. Client usse `Authorization: Bearer <token>` header me har request ke saath bhejta hai.
  3. **`JwtAuthFilter`** (`OncePerRequestFilter`) token verify karta hai bina DB session table ke (**Stateless Auth**).
- **Real-world example:** Movie theatre ticket / event wristband — entry pe ek baar ID check hui, phir band dikha ke andar-bahar ja sakte ho!

### Q16. `401 Unauthorized` vs `403 Forbidden` me difference?
- **Answer:**
  - **`401 Unauthorized`:** Login nahi ho / token missing ya invalid hai (*"Tum kaun ho?"*).
  - **`403 Forbidden`:** Logged-in ho, par is action ki permission nahi hai (*"Pata hai tum kaun ho, par allowed nahi ho!"*).

### Q17. Ek user dusre user ka analysis kaise delete nahi kar sakta?
- **Answer:** `DELETE /api/analysis/{id}` me hum `findById(id)` nahi, **`findByIdAndUserId(id, loggedInUser.getId())`** call karte hain! Agar ID kisi aur user ki hai to record nahi milega (`404 Not Found`) — **IDOR security vulnerability** prevent hoti hai!

### Q18. DTO kyu zaroori hai? Direct `User` ya `AnalysisRecord` entity kyu nahi return karte?
- **Answer:**
  1. Security: `User` entity return karne se **`passwordHash` leak** ho sakta hai!
  2. Stability: `FetchType.LAZY` Hibernate proxies JSON serialization me **`LazyInitializationException`** de sakte hain.

---

## 5. File Handling & Sentiment Engine Logic

### Q19. Lexicon files `D:\Amstech\...` se kyu nahi read ki?
- **Answer:** Hardcoded Windows paths (`D:\...`) Linux/Docker/Render servers pe exist nahi karte — app crash ho jayega! Isliye seed files ko **`src/main/resources/lexicon/`** (`ClassPathResource`) me rakha, jo JAR ke andar travel karti hain.

### Q20. Seed files (`resources/lexicon/`) vs Runtime folder (`lexicon-data/`) kyu banaya?
- **Answer:** JAR ke andar ki files **read-only** hoti hain (runtime me naya word append nahi kar sakte).
  - Startup pe agar `lexicon-data/` me file nahi hai → `Files.copy()` seed file copy kar deta hai.
  - Phir saare read & append (`Files.newBufferedWriter(..., APPEND)`) operations **`lexicon-data/`** pe hote hain — bina restart kiye live update!
- **Cloud limitation (honest answer!):** Free Render ka container filesystem ephemeral hota hai (restart/redeploy pe reset hota hai), isliye permanent dictionary updates hum `src/main/resources/lexicon/` me add karke Git push karte hain. *(Future upgrade: DB table ya AWS S3 bucket!)*

### Q21. StopWord filtering me tumne kaunsa smart edge case handle kiya?
- **Answer:** `StopWord.txt` me `not`, `no`, `never`, `very`, `best`, `like` jaise words bhi the! Agar hum blindly sab delete kar dete, to **`"not good"`** se `not` hat jata aur wo **POSITIVE** ban jata!
  - Fix: Negation words, intensifiers, aur sentiment words ko **preserve** kiya.

### Q22. Hinglish `"accha nahi"` kaise handle hota hai?
- **Answer:** English me negation word **pehle** aata hai (`i - 1`: `"not good"`). Hinglish me **`nahi`/`nhi`/`na`** aksar **baad me** aata hai (`i + 1`: `"accha nahi"`). Sentix dono check karta hai + intensifiers (`very`, `bahut`, `ekdum`) pe **`1.5x` weight** lagata hai!

### Q23. Sentiment Score ka formula kya hai?
- **Formula:**
  $$\text{Score} = \frac{\text{rawScoreSum}}{\text{maxPossibleSum}} \times 100$$
- Range: **`-100`** (pure negative) se **`+100`** (pure positive).
- Threshold: `>= +15` → **POSITIVE**, `<= -15` → **NEGATIVE**, beech me → **NEUTRAL**.

---

## 6. REST APIs, Validation & Error Handling

### Q24. Sentix me kaunse HTTP Status Codes use hue?
| Code | Meaning | Sentix Example |
| :--- | :--- | :--- |
| `200 OK` | Success | Login, History, Stats, Export CSV |
| `201 Created` | New resource created | Register user, New analysis saved, Word added |
| `400 Bad Request` | Invalid input | Empty text, wrong file type, `@Valid` failed |
| `401 Unauthorized` | Auth missing/invalid | Wrong password, expired/missing JWT |
| `404 Not Found` | Resource missing | Deleting non-existent / other user's record |
| `409 Conflict` | Duplicate | Email already registered |
| `413 Payload Too Large` | File too big | Uploading file > 2MB |

### Q25. `@RestControllerAdvice` (`GlobalExceptionHandler`) ka kya kaam hai?
- **Answer:** Saare controllers ke errors ko ek central jagah catch karke **clean JSON message** return karta hai (`{"error": "Only .txt and .csv files are supported."}`) — user ko ugly Java stack trace nahi dikhta!

---

## 7. Git & GitHub

### Q26. Git vs GitHub me kya difference hai?
- **Git:** Tumhare laptop pe chalne wala **version control tool** (code history/snapshots track karta hai).
- **GitHub:** Cloud website jaha Git repositories **online store, share, aur collaborate** hoti hain.

### Q27. Roz use hone wali Git commands ka cheat-sheet:
| Command | Kaam |
| :--- | :--- |
| `git init` | Folder ko Git repo banana (`.git` banata hai) |
| `git status` | Check karna kya changed/staged/ignored hai |
| `git add .` | Changes ko staging area me daalna |
| `git commit -m "msg"` | Permanent snapshot (save point) banana |
| `git branch -M main` | Main branch ka naam `main` rakhna |
| `git remote add origin URL` | Local repo ko GitHub URL se jodna |
| `git push -u origin main` | Commits GitHub pe upload karna (next time sirf `git push`) |

### Q28. `.gitignore` me `lexicon-data/`, `target/`, `.idea/` kyu rakhte hain?
- **Answer:** `target/` generated build output hai (doosre machines pe Maven khud banata hai), `.idea/` personal IDE settings hai, aur `lexicon-data/` runtime copy hai (real seed `src/main/resources/lexicon/` me hai). GitHub pe sirf **source code** rakhte hain!

---

## 8. Docker, Render & Neon (Cloud Deployment)

### Q29. Docker kya hai aur Render pe kyu use kiya?
- **Answer:** Docker tumhare app + Java 21 + Maven + dependencies ko ek lightweight box (**Container Image**) me pack karta hai — *"Mere laptop pe chal raha hai, server pe bhi 100% same chalega!"* Render natively Java 21 runtime nahi deta, isliye **Dockerfile** se deploy kiya.

### Q30. Multi-stage `Dockerfile` ka kya fayda hai?
- **Answer:**
  - **Stage 1 (`maven:3.9-eclipse-temurin-21`):** Code compile karke `.jar` banata hai.
  - **Stage 2 (`eclipse-temurin:21-jre`):** Sirf `.jar` aur lightweight **JRE** copy hota hai — final image chhoti, fast, aur zyada secure hoti hai!

### Q31. Render pe `PORT=10000` kyu aaya jab locally `8080` tha?
- **Answer:** `Dockerfile` me `-Dserver.port=${PORT}` diya hai — Render apna dynamic port (`10000`) inject karta hai, so app cloud port pe automatically bind ho jata hai!

### Q32. Render pe auto-deploy (CI/CD) kaise hota hai?
- **Answer:** Render tumhare GitHub `main` branch se connected hai. Jaise hi `git push` karte ho → Render automatically naya Docker build bana ke **same URL** pe zero manual upload ke live kar deta hai!

---

## 9. Tricky Follow-Up Questions (Jo Interviewer Pooch Sakta Hai!)

1. **Q: Sarcasm ya Hinglish unknown words pe kya limitation hai?**
   - *Answer:* Pure lexicon engine context/sarcasm (e.g., `"Great, it crashed again!"`) nahi samajh sakta aur unknown words ko neutral maan leta hai. **Next upgrade:** Hybrid AI fallback — pehle fast Java lexicon, aur low-confidence / 0-hit text pe **Gemini AI API** call karke accurate sentiment + self-learning new words file/DB me save karna!
2. **Q: Agar user 100MB ki `.csv` file upload kar de to?**
   - *Answer:* Humne `spring.servlet.multipart.max-file-size=2MB` set kiya hai + `MaxUploadSizeExceededException` (`413`) handle kiya hai, aur file reading streaming (`BufferedReader`) se hoti hai (poori file ek saath RAM me load nahi hoti).
3. **Q: Is app ko 10,000 users ke liye scale kaise karoge?**
   - *Answer:* Lexicon ko DB/Redis ya AWS S3 pe move karenge (instead of local container disk), `AnalysisRecord` pe database index (`user_id`, `created_at`) + pagination (`Pageable`) add karenge, aur heavy file processing ko async queue/background worker pe daalenge.
4. **Q: GitHub Pages pe Java app kyu host nahi ho sakta?**
   - *Answer:* GitHub Pages sirf **static files** (HTML/CSS/JS) serve karta hai. Spring Boot ko backend JVM server + database chahiye hota hai, isliye **Render + Neon** use kiya.

---

*Happy Learning, Lakhan! Revise these before every Java / Spring Boot interview.* 🚀
