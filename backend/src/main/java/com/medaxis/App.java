package com.medaxis;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
@SpringBootApplication @EnableJpaRepositories(considerNestedRepositories = true)
public class App { public static void main(String[] a) { SpringApplication.run(App.class, a); } }
