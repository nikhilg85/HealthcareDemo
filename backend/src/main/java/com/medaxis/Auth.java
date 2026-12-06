package com.medaxis;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.regex.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** HS256 JWT issue/verify + request filter. Public: /api/auth/**, GET /api/jobs, GET /api/posts. */
@Component
public class Auth extends OncePerRequestFilter {
  @Value("${app.jwt.secret}") String secret;
  static final Base64.Encoder E = Base64.getUrlEncoder().withoutPadding();

  String sign(String d) { try { Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(secret.getBytes(), "HmacSHA256")); return E.encodeToString(m.doFinal(d.getBytes())); } catch (Exception e) { throw new RuntimeException(e); } }
  public String token(Domain.User u) {
    String h = E.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes());
    String p = E.encodeToString(("{\"sub\":\"" + u.id + "\",\"role\":\"" + u.role + "\",\"exp\":" + (System.currentTimeMillis() + 7L * 86400000) + "}").getBytes());
    return h + "." + p + "." + sign(h + "." + p); }

  @Override protected void doFilterInternal(HttpServletRequest rq, HttpServletResponse rs, FilterChain c) throws ServletException, IOException {
    String path = rq.getRequestURI(), a = rq.getHeader("Authorization"); boolean ok = false;
    if (a != null && a.startsWith("Bearer ")) {
      String[] t = a.substring(7).split("\\.");
      if (t.length == 3 && MessageDigest.isEqual(sign(t[0] + "." + t[1]).getBytes(), t[2].getBytes())) {
        String j = new String(Base64.getUrlDecoder().decode(t[1]));
        Matcher id = Pattern.compile("\"sub\":\"(\\d+)\"").matcher(j), ro = Pattern.compile("\"role\":\"(\\w+)\"").matcher(j), ex = Pattern.compile("\"exp\":(\\d+)").matcher(j);
        if (id.find() && ro.find() && ex.find() && Long.parseLong(ex.group(1)) > System.currentTimeMillis()) {
          rq.setAttribute("uid", Long.parseLong(id.group(1))); rq.setAttribute("role", ro.group(1)); ok = true; } } }
    boolean pub = path.startsWith("/api/auth/") || (rq.getMethod().equals("GET") && (path.equals("/api/jobs") || path.equals("/api/posts"))) || rq.getMethod().equals("OPTIONS") || !path.startsWith("/api");
    if (!ok && !pub) { rs.setStatus(401); rs.setContentType("application/json"); rs.getWriter().write("{\"error\":\"Login required\"}"); return; }
    c.doFilter(rq, rs); }
}
