# Sprint 4 enhancements — verification pending

This branch is based on sprint4. Do not merge or deploy it over the working staging or Sprint 4 environment until the build, database preflight and end-to-end tests are complete.

## Faculty and student workflow

1. Faculty selects a term in Matching Preview. The summary displays grouped students, groups, approved projects and confirmed/unconfirmed counts.
2. Generate and review recommendations, optionally override with a reason, then confirm. Confirmation is still one-time per term. Group creation/deletion is blocked after confirmation to preserve assignment integrity.
3. View saved allocations, filter confirmed override records by group and download a CSV. History is the immutable final override record (previous project ID, final project, reason, actor and time), not a log of every unsaved draft edit.
4. Publish to students. Publication requires all current groups to be confirmed, approved projects, and distinct active student members. It creates immutable per-student snapshots. There is no unpublish/reassignment workflow.
5. A student sees only their own published allocation for the active term, including group, project and group usernames. Before release they see a pending state. Faculty audit fields are not returned by the student API.

## Technical advisor response

| Recommendation | Code change / outstanding verification |
| --- | --- |
| TA-01 targeted queries | DataInitializer retrieves legacy accounts only and uses project existence query. Summary uses project count. Verify behavior on empty and existing databases. |
| TA-02 uniqueness | Existing ranked preference constraints retained; new unique group/user pair and published term/student pair. Same-term membership across different groups is checked by service in a serializable transaction; a database-wide term/student membership constraint remains a future schema migration. |
| TA-03 indexes | Added project term/status, preference project ID, group term and membership user indexes. Existing preference unique indexes already cover user/term. Verify actual PostgreSQL schema and query plans. |
| TA-04–06 security | Student endpoint is role restricted and scoped to authenticated principal; repository queries are parameterized. CSV cells are quoted and formula prefixes neutralized. Existing environment-based credential configuration retained. Repository history audit, secret rotation, runtime least-privilege role and production configuration review remain open. |
| TA-07–08 recovery | Confirm Railway backup availability, retention, cost and point-in-time recovery support. No paid features enabled and no recovery claim made. Test restores only in an isolated environment. |

## Before deployment

- Confirm isolated PostgreSQL database and backup/restore path; do not touch Sprint 3.
- Check for duplicates before adding constraints. Read-only examples (PostgreSQL):

```sql
SELECT group_id, user_id, COUNT(*) FROM student_group_members
GROUP BY group_id, user_id HAVING COUNT(*) > 1;

SELECT g.term_id, m.user_id, COUNT(*) FROM student_group_members m
JOIN student_groups g ON g.id = m.group_id
GROUP BY g.term_id, m.user_id HAVING COUNT(*) > 1;

SELECT user_id, term, project_id, COUNT(*) FROM ranked_preferences
GROUP BY user_id, term, project_id HAVING COUNT(*) > 1;
```

- Review migration plan if any duplicates exist; do not delete data automatically. Hibernate ddl-auto=update is retained from the prototype; verify that the new constraints/indexes actually exist in PostgreSQL, rather than assuming annotation changes migrated existing data.
- Run backend `bash mvnw test` and frontend `npm ci`, `npm run build`, `npm test -- --watch=false --browsers=ChromeHeadless`.
- Verify the existing Sprint 4 flows plus publication before/after student access, cross-student denial, duplicate membership, term isolation, summary counts, CSV escaping, audit history, refresh persistence and group changes after confirmation.
- Record actual test results and screenshots. New tests have been authored; results are not yet verified.
- Confirm client acceptance of one-time confirmation/publication and active-term-only student view; freeze code 24 hours before demo.

