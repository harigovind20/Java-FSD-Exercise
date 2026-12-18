# Approval Workflow: Live Deployment

## Live Links

| Component | Platform | URL |
|-----------|----------|-----|
| Frontend (React + Vite) | Vercel | https://java-fsd-exercise-zeta.vercel.app |
| Backend (Spring Boot API) | Render | https://approval-workflow-jwt.onrender.com |

## Tech Stack

- **Frontend:** React (Vite)
- **Backend:** Spring Boot with JWT authentication
- **Hosting:** Vercel (frontend), Render (backend)

## How the Frontend Connects to the Backend

The browser only talks to the Vercel domain. Requests to `/api/*` are proxied by Vercel to the Render backend using a rewrite rule in `vercel.json`, so the API appears same-origin to the browser and the HttpOnly `accessToken` and `XSRF-TOKEN` cookies work as first-party cookies.

```
Browser -> Vercel (/api/*) -> Render (Spring Boot)
```

## Project Structure

```
Java-FSD-Exercise/
├── 05-Spring-Boot-Approval-Workflow-JWT/        # Spring Boot API (deployed on Render)
└── 06-Spring-Boot-Approval-Workflow-Frontend/   # React + Vite app (deployed on Vercel)
```

## Roles

The app supports role-based access with **ADMIN**, **REVIEWER** and **USER** roles. Sample accounts for each role are listed on the login page.

## Note on First Load

The backend runs on Render's free tier, which sleeps after a period of inactivity. The first request after a break can take 30-60 seconds while the service wakes up. Open the backend link once, wait for it to respond, then use the frontend.

## Deployment Notes

- **Frontend:** Vercel project with Root Directory set to `06-Spring-Boot-Approval-Workflow-Frontend` and the Vite preset. Auto-deploys on every push to `main`.
- **Backend:** Render web service built from `05-Spring-Boot-Approval-Workflow-JWT`. Auto-deploys on every push to `main`.
- **Backend configuration** (database connection, JWT secret, CORS allowed origins and cookie settings) is stored as environment variables in the Render dashboard and is never committed to the repository.
# React + Vite

This template provides a minimal setup to get React working in Vite with HMR and some ESLint rules.

Currently, two official plugins are available:

- [@vitejs/plugin-react](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react) uses [Oxc](https://oxc.rs)
- [@vitejs/plugin-react-swc](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react-swc) uses [SWC](https://swc.rs/)

## React Compiler

The React Compiler is not enabled on this template because of its impact on dev & build performances. To add it, see [this documentation](https://react.dev/learn/react-compiler/installation).

## Expanding the ESLint configuration

If you are developing a production application, we recommend using TypeScript with type-aware lint rules enabled. Check out the [TS template](https://github.com/vitejs/vite/tree/main/packages/create-vite/template-react-ts) for information on how to integrate TypeScript and [`typescript-eslint`](https://typescript-eslint.io) in your project.
