# Black Cat Market API

Black Cat Market is a Java Focus Academy Capstone 3 grocery e-commerce REST API. The starter uses Java 17, Spring Boot, Maven, MySQL, Spring Data JPA, and JWT authentication. Categories, cart, profile, and checkout work are tracked in GitHub Projects.

## Local setup

1. Use Java 17 and MySQL. For a fresh local database, run `database/create_database_grocerystore.sql`. The script drops and recreates `grocerystore`, so use it only for disposable local data.
2. Set `DB_USERNAME` and `DB_PASSWORD` privately if your local MySQL instance requires them. The starter defaults to database `grocerystore` on `localhost:3307` and supports overriding the database name with `DB_NAME`.
3. Set `JWT_SECRET` to a privately generated Base64 value containing at least 64 random bytes. The existing JWT provider uses HS512. To generate and set a temporary value for the current PowerShell session:

   ```powershell
   $jwtSecretBytes = [byte[]]::new(64)
   $jwtRandomSource = [System.Security.Cryptography.RandomNumberGenerator]::Create()
   try {
       $jwtRandomSource.GetBytes($jwtSecretBytes)
       $env:JWT_SECRET = [Convert]::ToBase64String($jwtSecretBytes)
   } finally {
       $jwtRandomSource.Dispose()
   }
   ```

   For IntelliJ, set the variables in a private, unshared run configuration. Keep secret values out of Git and screenshots. Generating a new key invalidates previously issued tokens.
4. From the same PowerShell session, run `./mvnw.cmd spring-boot:run`. The default API address is `http://localhost:8080`. The starter provides an OpenAPI contract in `openapi.yaml`.

## Capstone deliverables

The final README will include screenshots of verified workflows and an explanation of an interesting piece of code. The two instructor product fixes each require a regression test. The presentation is planned for 10 minutes.
