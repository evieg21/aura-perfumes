# Aura Perfumes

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
