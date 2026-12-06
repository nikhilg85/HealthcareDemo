package com.medaxis;
import com.medaxis.Domain.*;
import java.util.*;
import java.util.stream.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api")
public class Api {
  final Users users; final Jobs jobs; final Apps apps; final Posts posts; final Likes likes; final Comments comments; final Auth auth;
  final BCryptPasswordEncoder enc = new BCryptPasswordEncoder();
  Api(Users u, Jobs j, Apps a, Posts p, Likes l, Comments c, Auth au) { users = u; jobs = j; apps = a; posts = p; likes = l; comments = c; auth = au; }

  static ResponseStatusException err(HttpStatus s, String m) { return new ResponseStatusException(s, m); }
  static Set<String> skillSet(String s) { return s == null ? Set.of() : Arrays.stream(s.split(",")).map(x -> x.trim().toLowerCase()).filter(x -> !x.isEmpty()).collect(Collectors.toSet()); }
  User me(Long uid) { return users.findById(uid).orElseThrow(() -> err(HttpStatus.UNAUTHORIZED, "Unknown user")); }
  void need(String have, String want) { if (!want.equals(have)) throw err(HttpStatus.FORBIDDEN, "Requires " + want); }

  Map<String, Object> pub(User u) {
    int c = 0; if (notEmpty(u.headline)) c += 20; if (notEmpty(u.specialization)) c += 20; if (notEmpty(u.license)) c += 20;
    if (skillSet(u.skills).size() >= 3) c += 25; if (u.summary != null && u.summary.length() >= 30) c += 15;
    Map<String, Object> m = new LinkedHashMap<>(); m.put("id", u.id); m.put("name", u.name); m.put("email", u.email); m.put("role", u.role);
    m.put("headline", u.headline); m.put("specialization", u.specialization); m.put("license", u.license); m.put("skills", u.skills); m.put("summary", u.summary); m.put("completion", c); return m; }
  static boolean notEmpty(String s) { return s != null && !s.isBlank(); }
  Map<String, Object> session(User u) { return Map.of("token", auth.token(u), "user", pub(u)); }

  // ---------- Auth & profile ----------
  @PostMapping("/auth/register") Map<String, Object> register(@RequestBody Map<String, String> b) {
    if (!notEmpty(b.get("email")) || !notEmpty(b.get("password")) || !notEmpty(b.get("name"))) throw err(HttpStatus.BAD_REQUEST, "Name, email and password are required");
    if (users.findByEmail(b.get("email")).isPresent()) throw err(HttpStatus.CONFLICT, "Email already registered");
    User u = new User(); u.name = b.get("name"); u.email = b.get("email").toLowerCase(); u.passwordHash = enc.encode(b.get("password"));
    u.role = "EMPLOYER".equals(b.get("role")) ? "EMPLOYER" : "CANDIDATE"; return session(users.save(u)); }
  @PostMapping("/auth/login") Map<String, Object> login(@RequestBody Map<String, String> b) {
    User u = users.findByEmail(String.valueOf(b.get("email")).toLowerCase()).orElseThrow(() -> err(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
    if (!enc.matches(b.get("password"), u.passwordHash)) throw err(HttpStatus.UNAUTHORIZED, "Invalid credentials"); return session(u); }
  @GetMapping("/me") Map<String, Object> getMe(@RequestAttribute Long uid) { return pub(me(uid)); }
  @PutMapping("/me") Map<String, Object> putMe(@RequestAttribute Long uid, @RequestBody Map<String, String> b) {
    User u = me(uid); if (b.containsKey("name")) u.name = b.get("name"); u.headline = b.get("headline"); u.specialization = b.get("specialization");
    u.license = b.get("license"); u.skills = b.get("skills"); u.summary = b.get("summary"); return pub(users.save(u)); }

  // ---------- Jobs & applications ----------
  @GetMapping("/jobs") List<Map<String, Object>> listJobs(@RequestAttribute(required = false) Long uid, @RequestParam(defaultValue = "") String q) {
    Set<String> mine = uid == null ? Set.of() : skillSet(users.findById(uid).map(x -> x.skills).orElse(null)); String k = q.toLowerCase();
    return jobs.findByStatusOrderByIdDesc("ACTIVE").stream().filter(j -> (j.title + " " + j.specialty + " " + j.location + " " + j.employerName).toLowerCase().contains(k)).map(j -> {
      Set<String> req = skillSet(j.skills); long hit = req.stream().filter(mine::contains).count();
      Map<String, Object> m = new LinkedHashMap<>(); m.put("job", j); m.put("match", req.isEmpty() || mine.isEmpty() ? null : (int) (45 + 54 * hit / req.size())); return m; }).toList(); }
  @PostMapping("/jobs") Job postJob(@RequestAttribute Long uid, @RequestAttribute String role, @RequestBody Job j) {
    need(role, "EMPLOYER"); j.id = null; j.employerId = uid; j.employerName = me(uid).name; j.status = "ACTIVE"; j.createdAt = System.currentTimeMillis(); return jobs.save(j); }
  @GetMapping("/jobs/mine") List<Job> myJobs(@RequestAttribute Long uid) { return jobs.findByEmployerIdOrderByIdDesc(uid); }
  @PostMapping("/jobs/{id}/apply") Application apply(@PathVariable Long id, @RequestAttribute Long uid, @RequestAttribute String role, @RequestBody(required = false) Map<String, String> b) {
    need(role, "CANDIDATE"); if (!jobs.existsById(id)) throw err(HttpStatus.NOT_FOUND, "Job not found");
    if (apps.existsByJobIdAndCandidateId(id, uid)) throw err(HttpStatus.CONFLICT, "Already applied");
    Application a = new Application(); a.jobId = id; a.candidateId = uid; a.coverNote = b == null ? null : b.get("coverNote"); return apps.save(a); }
  @GetMapping("/applications/mine") List<Map<String, Object>> myApps(@RequestAttribute Long uid) {
    return apps.findByCandidateId(uid).stream().map(a -> Map.<String, Object>of("application", a, "job", jobs.findById(a.jobId).orElse(new Job()))).toList(); }
  @GetMapping("/jobs/{id}/applications") List<Map<String, Object>> jobApps(@PathVariable Long id, @RequestAttribute Long uid) {
    Job j = jobs.findById(id).orElseThrow(() -> err(HttpStatus.NOT_FOUND, "Job not found")); if (!j.employerId.equals(uid)) throw err(HttpStatus.FORBIDDEN, "Not your job");
    return apps.findByJobId(id).stream().map(a -> Map.<String, Object>of("application", a, "candidate", pub(me(a.candidateId)))).toList(); }
  @PatchMapping("/applications/{id}/status") Application setStatus(@PathVariable Long id, @RequestAttribute Long uid, @RequestBody Map<String, String> b) {
    Application a = apps.findById(id).orElseThrow(() -> err(HttpStatus.NOT_FOUND, "Not found")); Job j = jobs.findById(a.jobId).orElseThrow();
    if (!j.employerId.equals(uid)) throw err(HttpStatus.FORBIDDEN, "Not your job");
    if (!List.of("APPLIED", "SHORTLISTED", "INTERVIEW", "HIRED", "REJECTED").contains(b.get("status"))) throw err(HttpStatus.BAD_REQUEST, "Bad status");
    a.status = b.get("status"); return apps.save(a); }

  // ---------- Community ----------
  Map<String, Object> view(Post p, Long uid) {
    Map<String, Object> m = new LinkedHashMap<>(); m.put("post", p); m.put("likes", likes.countByPostId(p.id));
    m.put("liked", uid != null && likes.findByPostIdAndUserId(p.id, uid).isPresent()); m.put("comments", comments.findByPostIdOrderByIdAsc(p.id)); return m; }
  @GetMapping("/posts") List<Map<String, Object>> feed(@RequestAttribute(required = false) Long uid, @RequestParam(required = false) String category) {
    return posts.findAllByOrderByIdDesc().stream().filter(p -> category == null || category.isBlank() || category.equals(p.category)).map(p -> view(p, uid)).toList(); }
  @PostMapping("/posts") Map<String, Object> newPost(@RequestAttribute Long uid, @RequestBody Post p) {
    if (!notEmpty(p.content)) throw err(HttpStatus.BAD_REQUEST, "Write something first"); User u = me(uid);
    p.id = null; p.authorId = uid; p.authorName = u.name; p.authorHeadline = u.headline != null ? u.headline : u.role; p.createdAt = System.currentTimeMillis(); return view(posts.save(p), uid); }
  @PostMapping("/posts/{id}/like") Map<String, Object> like(@PathVariable Long id, @RequestAttribute Long uid) {
    var ex = likes.findByPostIdAndUserId(id, uid); if (ex.isPresent()) likes.delete(ex.get()); else { Like l = new Like(); l.postId = id; l.userId = uid; likes.save(l); }
    return view(posts.findById(id).orElseThrow(() -> err(HttpStatus.NOT_FOUND, "Post not found")), uid); }
  @PostMapping("/posts/{id}/comments") Map<String, Object> comment(@PathVariable Long id, @RequestAttribute Long uid, @RequestBody Map<String, String> b) {
    Post p = posts.findById(id).orElseThrow(() -> err(HttpStatus.NOT_FOUND, "Post not found")); Comment c = new Comment(); c.postId = id; c.authorName = me(uid).name; c.text = b.get("text"); comments.save(c); return view(p, uid); }
  @DeleteMapping("/posts/{id}") void delPost(@PathVariable Long id, @RequestAttribute Long uid) {
    Post p = posts.findById(id).orElseThrow(() -> err(HttpStatus.NOT_FOUND, "Post not found")); if (!p.authorId.equals(uid)) throw err(HttpStatus.FORBIDDEN, "Not your post"); posts.delete(p); }
}
