# Deploy MuleTrace to Railway

## 1. Create the services

Use one application replica and one PostgreSQL service in the same Railway project and environment. Add the PostgreSQL service first. The examples below assume it is called Postgres. Use its actual service name in the reference variables.

Create a private GitHub repository from the extracted bundle contents, with Dockerfile, railway.json, pom.xml and src at its root. Connect that repository to a Railway service. If Railway starts a build immediately, add the variables below and redeploy before generating a public domain. Alternatively, use the Railway CLI from the extracted folder with railway login, railway link and railway up after selecting the intended application service.

The Dockerfile builds and runs the tests with Java 17, then starts the JAR with the postgres and railway profiles. Leave the build and start command overrides empty. Railway supplies PORT. The app uses the Railway HTTPS proxy and secure session cookies. Never expose the database directly for this app.

## 2. Set variables on the application service

Use the Railway reference picker or paste the following into the Variables raw editor. Replace the three email placeholders first. Store your real sending API key only in the Railway dashboard.

~~~dotenv
PGHOST=${{Postgres.PGHOST}}
PGPORT=${{Postgres.PGPORT}}
PGDATABASE=${{Postgres.PGDATABASE}}
PGUSER=${{Postgres.PGUSER}}
PGPASSWORD=${{Postgres.PGPASSWORD}}
MULETRACE_APPROVED_EMAILS=first@example.com,second@example.com
MULETRACE_MAIL_FROM=login@your-verified-domain.example
RESEND_API_KEY=replace-with-your-private-sending-key
~~~

Use Resend over HTTPS on Railway Free, Trial and Hobby. Verify a domain you own in Resend and use a sender on that domain. Gmail recipients are supported. The app domain and the mail sender domain can be different. Gmail SMTP is an alternative on plans that permit SMTP. For that option remove both Resend variables and set GMAIL_ADDRESS and GMAIL_APP_PASSWORD. VS Code prompts apply only to local launches.

## 3. Verify the deployment

1. Deploy the changes. Railway checks /healthz for HTTP 200 for up to 180 seconds during startup. It checks application readiness, mail configuration presence and a database query. It does not send an email or verify the provider credentials.
2. In the app service open Settings, Networking, Generate Domain. Open the resulting HTTPS address. The health endpoint returns an empty response on success.
3. In a private browser window check that /workspace.html requires sign-in. Enter an address outside the list. Expect "Unauthorized email address" without a code form.
4. Request a code for an approved address. Check the actual inbox, including spam. Use it in the same browser within five minutes. Confirm logout protects the workspace again.
5. Use a small anonymized CSV, inspect History and reopen its report after a redeploy. The cloud database starts separately from local H2. Set up database backups before relying on retained records.

## 4. Troubleshooting and limits

- For a failed startup check the application logs for missing PG variables, private host connectivity and the sign-in warnings. A missing approval list or incomplete sender settings keep /healthz at 503.
- For accepted requests without mail, check Resend delivery logs, sender verification and API key scope. No OTP appears in application logs. The provider sends only to approved addresses.
- A 429 means a cooldown or limit. Each email gets up to six codes per rolling hour with a 60-second gap. The application also limits requests per source address. Use a trusted edge rate limit for a public service. Direct feedback allows visitors to check whether a mailbox is approved.
- Session state, pending codes and the active graph are held in one server process. A restart clears pending codes and sessions. Every approved investigator has access to the same uploads and history. Only use trusted reviewers and anonymized demonstration data until you have reviewed privacy, access controls, resources and dependency security.
- Do not upload local H2 files, private financial data, secrets or .env files. The sample CSVs under src/test are isolated fixtures, not active data.

## References

- https://docs.railway.com/variables
- https://docs.railway.com/databases/postgresql
- https://docs.railway.com/networking/outbound-networking
- https://docs.railway.com/deployments/healthchecks
- https://docs.railway.com/networking/public-networking
- https://resend.com/docs/dashboard/domains/introduction
