# MedAxis
Healthcare jobs portal + medical community. React 18 (Vite) · Spring Boot 3.3 / Java 21 · MySQL 8.

Run everything: `docker compose up --build` then open http://localhost
Dev: backend `cd backend && mvn spring-boot:run` (needs MySQL on :3306, root/root); frontend `cd frontend && npm i && npm run dev` (http://localhost:5173).
Before production: set JWT_SECRET and DB passwords, enable HTTPS, restrict CORS (same-origin via nginx already).
