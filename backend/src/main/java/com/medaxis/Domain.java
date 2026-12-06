package com.medaxis;
import jakarta.persistence.*;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public class Domain {
  @Entity @Table(name = "users") public static class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name; @Column(unique = true) public String email; public String passwordHash; public String role;
    public String headline, specialization, license, skills; @Column(length = 2000) public String summary; }
  @Entity @Table(name = "jobs", indexes = @Index(columnList = "status,specialty")) public static class Job {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long employerId; public String employerName, title, specialty, location, salary, skills, status = "ACTIVE";
    @Column(length = 4000) public String description; public long createdAt = System.currentTimeMillis(); }
  @Entity @Table(name = "applications", uniqueConstraints = @UniqueConstraint(columnNames = {"jobId", "candidateId"})) public static class Application {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long jobId, candidateId; public String status = "APPLIED"; @Column(length = 1000) public String coverNote; }
  @Entity @Table(name = "posts") public static class Post {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long authorId; public String authorName, authorHeadline, category, title, tags;
    @Column(length = 4000) public String content; public long createdAt = System.currentTimeMillis(); }
  @Entity @Table(name = "post_likes", uniqueConstraints = @UniqueConstraint(columnNames = {"postId", "userId"})) public static class Like {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id; public Long postId, userId; }
  @Entity @Table(name = "post_comments") public static class Comment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id; public Long postId; public String authorName;
    @Column(length = 1000) public String text; public long createdAt = System.currentTimeMillis(); }

  public interface Users extends JpaRepository<User, Long> { Optional<User> findByEmail(String e); }
  public interface Jobs extends JpaRepository<Job, Long> { List<Job> findByStatusOrderByIdDesc(String s); List<Job> findByEmployerIdOrderByIdDesc(Long e); }
  public interface Apps extends JpaRepository<Application, Long> {
    List<Application> findByCandidateId(Long c); List<Application> findByJobId(Long j); boolean existsByJobIdAndCandidateId(Long j, Long c); }
  public interface Posts extends JpaRepository<Post, Long> { List<Post> findAllByOrderByIdDesc(); }
  public interface Likes extends JpaRepository<Like, Long> { Optional<Like> findByPostIdAndUserId(Long p, Long u); long countByPostId(Long p); }
  public interface Comments extends JpaRepository<Comment, Long> { List<Comment> findByPostIdOrderByIdAsc(Long p); }
}
