# Eclipse IDE for Enterprise Java setup (backend)

Tested environment: Eclipse JEE 2025-12 (m2e 2.7, JDT 3.44), JDK 17.0.12, SQL Server 2025 with Windows authentication. No extra plugin is needed.

## 1. One-time prerequisites

1. Create the database (once): `sqlcmd -S localhost -E -C -i database\create-database.sql`
2. Create `backend/application-local.yml` from `backend/application-local.example.yml` and set the JWT secret (see README). This file is git-ignored.
3. Register JDK 17 in Eclipse: **Window > Preferences > Java > Installed JREs > Add... > Standard VM**, JRE home `C:\Program Files\Java\jdk-17` (already present in the current workspace as `jdk-17`).
4. Map the execution environment: **Installed JREs > Execution Environments > JavaSE-17**, tick `jdk-17`. Eclipse itself runs on its bundled Java 21. Without this mapping, the project could be built and run with Java 21 instead of 17.

## 2. Import

1. **File > Import... > Maven > Existing Maven Projects**.
2. Root directory: the `backend` folder of the repository. Select `backend/pom.xml` and click **Finish**.
3. Wait for "Building workspace" to finish. The project is named `backend`.
4. If Eclipse shows "Project configuration is not up-to-date", run **right click > Maven > Update Project... > OK**.

During import, m2e copies `mssql-jdbc_auth-13.4.0.x64.dll` to `backend/target/native`. This is triggered by `<?m2e execute onConfiguration?>` on the `copy-mssql-auth-dll` execution in `pom.xml`. If the folder is missing, run **right click on pom.xml > Run As > Maven build...** with goal `initialize`, or `.\mvnw.cmd initialize` in `backend`.

Compiler settings (Java 17, `-parameters`) come from the Spring Boot parent pom. Spring needs `-parameters` to resolve `@PathVariable` / `@RequestParam` names. Check **Project > Properties > Java Compiler**: compliance 17 and "Store information about method parameters" ticked.

## 3. Launch

Use the shared launch configuration `backend/TalentMatch-backend.launch`:
**Run > Run Configurations... > Java Application > TalentMatch-backend > Run**. It is also available as **right click on the file > Run As > TalentMatch-backend**.

It is equivalent to **right click on `TalentMatchApplication.java` > Run As > Java Application** with:

| Setting | Value |
|---|---|
| Main class | `com.talentmatch.TalentMatchApplication` |
| VM arguments | `-Djava.library.path=target/native` |
| Working directory | `${workspace_loc:backend}` (project folder, needed to find `application-local.yml` and `target/native`) |
| JRE | JavaSE-17 (`jdk-17`) |

If you create your own launch configuration from Run As, add the VM argument above in the **Arguments** tab. The default working directory is already the project folder.

Expected console output:
- `Schema [dbo] is up to date`;
- `Started TalentMatchApplication in ... seconds`.

Then:
- Swagger: http://localhost:8080/swagger-ui.html
- Frontend: `cd frontend; npx ng serve`, then http://localhost:4200. It calls the API on port 8080, and CORS allows `localhost:4200`.

## Running the tests in Eclipse

Right click on `src/test/java` (or a test class) > **Run As > JUnit Test**. The test classes activate the `test` profile themselves, so no launch setting is needed besides the native library:
- add `-Djava.library.path=target/native` to the JUnit launch VM arguments (**Run Configurations > JUnit > Arguments**);
- create the test database once with `database\create-test-database.sql`.

The tests never touch the main `TalentMatch` database.

## Troubleshooting

| Symptom | Cause / fix |
|---|---|
| `This driver is not configured for integrated authentication` / `no mssql-jdbc_auth... in java.library.path` | VM argument missing or `target/native` not created: see sections 2 and 3 |
| `talentmatch.jwt.secret is not set` | `application-local.yml` missing, or working directory is not the `backend` folder |
| `Refusing to run tests against database 'TalentMatch'` | A test ran without the `test` profile or with a wrong URL. Tests must target `TalentMatch_Test` |
| `Port 8080 already in use` | Another backend instance is running (Eclipse or terminal); stop it |
| `Name for argument of type [java.lang.Long] not specified` | Compiler option "Store information about method parameters" is off: Maven > Update Project |

## Verification

### Manual verification in the Eclipse GUI (2026-12-06)
- **Import:** the backend was imported with **Existing Maven Projects**, with the JavaSE-17 execution environment mapped to `jdk-17`.
- **Launch:** the backend was started with the shared `TalentMatch-backend` launch configuration. Spring Boot started in 10.662 s, with Tomcat on port 8080.
- **Database:** SQL Server Windows integrated authentication worked.
- **Frontend:** Angular was started separately from PowerShell (`npm start`). Administrator login worked.
- **Dashboard:** it showed the live database values at that date: 13 active users, 8 published offers, 41 applications, 5 hires and 1 upcoming interview.
- **Not done in Eclipse:** the JUnit tests were not run through Eclipse (**Run As > JUnit Test**). They were run with `mvnw test` only.

### Known non-blocking marker
Eclipse shows an error marker on `pom.xml`: `Cannot access session scope outside of a scoping block`. It comes from the Eclipse Maven integration (m2e) and did not prevent the build, the launch or the application from working. If it is distracting, run **right click on the project > Maven > Update Project...**. The marker can otherwise be ignored. The command-line build (`mvnw`) is not affected.

### Earlier checks without the GUI (2026-12-05)
- **Compilation with the Eclipse compiler:** the backend sources were compiled with Eclipse's own compiler (`org.eclipse.jdt.core.compiler.batch` 3.44, `--release 17 -parameters`) against the Maven runtime classpath, with 0 errors.
- **Launch with the same settings as Eclipse:** the backend was started with the launch-configuration settings (main class, `backend` working directory, `-Djava.library.path=target/native`). Windows authentication worked and Swagger UI returned HTTP 200.