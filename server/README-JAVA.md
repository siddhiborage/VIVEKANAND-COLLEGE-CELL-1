# Java backend

This folder now contains a Spring Boot replacement for the Express backend.

## Requirements

- Java 17 or newer
- Apache Maven
- MySQL running with the existing `college_placement` database and tables

The Java server reads `DB_HOST`, `DB_USER`, `DB_PASSWORD`, and `DB_NAME` from `server/.env` and listens on port `5000`.

## Run

From this `server` directory:

```powershell
mvn spring-boot:run
```

To start the frontend and backend together on Windows, run this from the repository root:

```powershell
.\start-dev.ps1
```

The script serves the repository root at `http://localhost:5500` and starts this Spring Boot backend at `http://localhost:5000` in separate windows. Open `http://localhost:5500/Home/` for the frontend; opening the root URL redirects there. It uses `mvn.cmd` from `PATH` when available, otherwise it checks the NetBeans 20 Maven path used by the project. Set `MAVEN_CMD` before running the script if Maven is installed elsewhere.

Or build and run the jar:

```powershell
mvn clean package
java -jar target/college-placement-server-1.0.0.jar
```

The existing frontend remains available at:

```text
http://localhost:5000/
```

The Java controller keeps the existing `/api` routes for authentication, students, companies, placement drives, and notifications, so the HTML frontend does not need URL changes.

The old Node backend is retained as `node-server-legacy.js` as a rollback option until the Java server has been tested against the local database.
