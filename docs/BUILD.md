# Build and run the Unitech transfer demo

Use Git and Docker with the Compose plugin. The Dockerfiles build the Java services with Maven.

## Start the full project

From PowerShell with Docker running, clone the full project and generate a local signing key. Docker Compose passes the same `JWT_SECRET` to `ms-auth` and `api-gateway`.

```powershell
git clone --branch main https://github.com/maqa817/finalprojectunitech.git
Set-Location finalprojectunitech
$key = New-Object byte[] 32
$generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$generator.GetBytes($key)
$generator.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($key)
docker compose up --build -d
docker compose ps
```

Keep using the same terminal for the demo. Wait for the services to start and register with Eureka. Send requests through the API gateway at `http://localhost:8080`.

## Prepare test accounts

Use Postman or another HTTP client. Skip account setup if you already have two active accounts and the sender has funds.

1. Register with `POST /api/auth/register`. Send `fullName`, `email`, a seven-character `fin`, a `password` of at least eight characters, and `role` set to `USER`.
2. Log in with `POST /api/auth/login` using the same email and password. Save the returned `token` and `user.id`. Include `Authorization: Bearer <token>` on the remaining requests.
3. Create two accounts with `POST /api/accounts`, using your `user.id` as `userId` and `AZN` as `currency`. Save the account IDs as the sender and recipient.
4. Fund the sender with `POST /api/accounts/{senderId}/deposit` and a body of `{"amount": 100}`.

## Run the Saga and idempotency checks

1. Send `POST /api/transfers` with `fromAccountId`, `toAccountId`, and a positive `amount`. Add an `Idempotency-Key` header with a fresh value such as `demo-transfer-1`. A successful response has status `COMPLETED`.
2. Repeat the same request with the same key. Check that the response has the same transfer ID and that the sender was debited only once. Use `GET /api/accounts/{senderId}` to check the balance.
3. Enable the simulated credit failure. Wait for `ms-transfer` to start again before sending the next request.

   ```powershell
   $env:FAIL_CREDIT = 'true'
   docker compose up -d --no-deps --force-recreate ms-transfer
   ```

4. Check the sender's balance, then submit another funded transfer with a new key. Expect `COMPENSATED` when the refund succeeds. The sender's balance should match its value just before that transfer. Inspect the transfer logs and reset the demo flag when finished.

   ```powershell
   docker compose logs --tail 15 ms-transfer
   $env:FAIL_CREDIT = 'false'
   docker compose up -d --no-deps --force-recreate ms-transfer
   ```
