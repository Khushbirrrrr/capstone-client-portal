# Final hardening: review and deployment gates

## Scope
Prepared on final-hardening-review, based on sprint4 commit a6ed266. Both live Railway services in sprint4 track sprint4, while staging tracks main. Neither live branch nor deployed configuration has been changed by this review. No real student data should be imported until security and client authorization are complete.

## Code changes in this candidate
- AllocationReleaseSecurityTest: independent generated account names and repeated role/CSRF tests, including anonymous requests and attempts to read another student's allocation.
- TermGroupService and TermRepository: load only active terms for activation. Listing all terms is intentional. Added a regression test.
- Group service tests: generated fake usernames.
- PostgreSQL migration candidate docs/database/001-term-membership-constraint.sql adds same-term uniqueness, fails on duplicate or invalid data and backfills the term ID. It is not automatically run and is not verified on PostgreSQL yet.
- Production Spring profile: requires environment database configuration, secure session cookies, schema validation, no demo initializer. Provision client-authorized accounts separately; merely disabling seeding does not disable existing demo accounts.
- Existing code already includes BCrypt, CSRF, role checks, authenticated-principal allocation lookup, parameterized repository methods, preference uniqueness and indexes.

## Before any database change
1. Confirm sprint4 and staging have separate volume instances and distinct records. A shared service/volume resource ID is not proof of data isolation.
2. Railway read-only inspection found no backup or schedule for the sprint4 PostgreSQL volume instance. Confirm plan availability, retention and cost with the owner. Enable daily backups only after approval; confirm a backup completes. If point-in-time recovery is unavailable, record that limitation and choose a client-approved recovery objective.
3. Restore to a separate disposable environment; never restore over staging or the working sprint4 database. Verify row counts, sample allocations and application startup.
4. Run read-only duplicate checks (see SPRINT4-ENHANCEMENTS.md); resolve duplicate memberships with client approval, never silently delete.
5. Apply the migration to the isolated database using a migration owner. Verify constraints and indexes via pg_constraint and pg_indexes; run EXPLAIN on representative queries. Verify the existing Hibernate join table can insert a membership, reject the same student in a second group in the same term, and accept a membership in a different term. Test deletion and rollback. Only then schedule application of the migration in a maintenance window.

## Credentials, runtime roles and production
- Keep credentials in Railway secrets, not source or handover documents. Review history for exposed credentials and rotate any exposed credentials with coordinated deployment; do not print values.
- Create a separate non-superuser runtime login via a database administrator. Grant CONNECT to the application database, USAGE on the application schema, only necessary table SELECT/INSERT/UPDATE/DELETE and sequence USAGE/SELECT. Do not grant CREATE, ownership, role management, replication or database administration. Retain a separate migration owner; review effective grants including PUBLIC and inherited roles. Verify the app cannot create/alter/drop tables or access unrelated data. Do not blindly revoke shared privileges.
- Configure DB_URL, DB_USERNAME, DB_PASSWORD using the dedicated login, then set SPRING_PROFILES_ACTIVE=production only in the verified final environment. Use HTTPS and verify cookie Secure/HttpOnly/SameSite attributes. Schema validation must pass. Ensure production accounts are provisioned, active demo accounts are explicitly disabled/rotated and sessions invalidated, and the client approves access. Do not use real institutional credentials.
- Confirm database network exposure is restricted, confirm transport encryption where required, and check rate limiting/login abuse protection before real data. Review dependency vulnerabilities and the full repository history. These checks remain pending.
- Run direct API tests for unauthenticated and wrong-role access, CSRF, cross-student and cross-term isolation, invalid inputs and persisted account changes; review login and session lifecycle. MockMvc tests alone do not establish deployed security.

## Final gates
Green backend/frontend CI on the candidate; verify migration/role/backup and restore in an isolated PostgreSQL environment; address faculty UI and stale error; run live edge cases and regression; record exact results; update Trello; obtain client sign-off; merge verified changes into main only with a deployment and rollback plan (main currently deploys to staging). Do not mark security complete from code or notes alone.

## Railway read-only verification (December 10, 2026)
- Sprint4 and staging have distinct PostgreSQL volume instance IDs. This supports storage isolation; cross-environment API/data tests remain pending.
- Sprint4 has 21 valid indexes, including project (term,status), preference (project_id), group (term_id), membership (user_id), and unique constraints for preference (user_id,term,project_id) and (user_id,term,rank_order), final allocation (term_id,project_id) and (term_id,group_id), published allocation (term_id,student_username), and membership (group_id,user_id). Same-term membership constraint is still missing. Query plans and duplicate-insert behavior remain to be tested.
- No public TCP proxy for Sprint4 Postgres. Backend variable names include DB_URL, DB_USERNAME, DB_PASSWORD, SESSION_COOKIE_SECURE and demo variables. Values are redacted; actual login privileges, secure-cookie flag and private JDBC routing cannot be established from variable names.
- Sprint4 Postgres is standalone, no volume backups/schedules, PITR disabled. Railway backup scheduling is Pro and backup storage is billed; obtain approval before changes. No database mutation or paid features enabled.
- Health audit reports no critical findings, one warning about missing pg_stat_statements, and two informational server defaults. No settings changed.
- Faculty UI candidate: grouped responsive summary, publication state, labeled group-name search and clear button, history count/empty state, formatted timestamps, feedback for confirmation/publication and stale error cleanup. Automated tests added. Browser review and regression are still required.
