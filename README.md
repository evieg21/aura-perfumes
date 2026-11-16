# Aura Perfumes

## Desktop integration and persistence

With JDK 25, launch the JavaFX application from the repository root:

```sh
mvn -B -ntp install -DskipTests
mvn -B -ntp -pl app javafx:run
```

The GUI is a demonstration session. U1 and U2 share product, stock and loyalty
repositories. U2 and U4 share the **same** `DatabaseOrderRepository`, implementing
both existing order gateway contracts. U2 still commits through
`DatabaseOrderTransactionGateway`; U4 reads and version-checks updates against
that same synchronized store. No order is mirrored into a second storage system.
The existing single-JVM atomic transaction and stock/loyalty locking are preserved.

After placing an order, copy its UUID into **Boutique Orders**. The existing demo
sales associate UUID is `33333333-3333-3333-3333-333333333333`. Supported transitions
and employee permissions are enforced by U4, including confirmation before preparation.
Orders, inventory and loyalty changes last until the GUI session closes. They are
**not restored after restart**. The previous standalone SQLite U4 adapter and its
existing tables remain available for legacy callers; the GUI does not use them for
session orders or merge historic SQLite orders into its session.

Consultations and employees retain their existing SQLite storage in
`aura-perfumes.db` (relative to the launch working directory). Consultation bookings
survive reopening the application. Demonstration setup reuses the existing seeder;
email confirmation remains a console simulation. No schema migration is required.
SQLite operations for U3/U4 run on the GUI session worker, with results dispatched
back to JavaFX. The demo loyalty rate remains 0.10 per point, not an approved business rate.

`ApplicationIntegrationTest` covers U2-to-U4 lifecycle processing, failed atomic
confirmation, U1/U2 stock synchronization, navigation dependency reuse, session
scope, and persistent consultation booking with duplicate rejection.

## Continuous integration

GitLab CI compiles and tests the complete Maven multi-module project on pushes
to all branches, including feature branches, `shared-core`, and `main`, and on
merge requests. The pipeline uses Maven 3.10.0 with Eclipse Temurin JDK 25,
matching the Java release configured in the root POM.

Run the equivalent commands locally from the repository root with JDK 25 and Maven installed.

```sh
mvn -B -ntp -DskipTests compile
mvn -B -ntp clean test
```

CI caches Maven dependencies in `.m2/repository` under the project directory.
Test failures fail the test job. JUnit XML reports from `core`, `services`, and
`app` are published even when tests fail.

In GitLab, open **Build > Pipelines** for job status and logs. Open a pipeline's
**Tests** tab or the merge request test summary to inspect JUnit results.
