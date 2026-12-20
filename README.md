# Three-Point Verification: reference implementation

Code that accompanies the monograph *Verifying Business Outcomes in Distributed Transactional Systems with Asynchronous Messaging* by Aleksei Taranenko.

A test follows one operation under one identifier through three observation points: the request and response at the entry point (REST or SOAP), the messages in the broker, and the persisted state in the database. The scenarios are the same for Kafka and for a JMS queue. Only the broker component changes.

## Contents

| Path | What it is |
|---|---|
| `operations-service/` | The system under test: a Spring Boot service that accepts a credit operation over REST or SOAP, publishes it to the broker, posts it to PostgreSQL in an asynchronous consumer and publishes the outcome. |
| `tpv-tests/` | The test project on the Citrus Framework and JUnit, with an Allure report. |
| `docker-compose.yml` | PostgreSQL and the two brokers: Apache Kafka (profile `kafka`) and ActiveMQ Artemis (profile `jms`). |

## What to install

- JDK 21
- Apache Maven 3.9
- Docker with the Compose plugin (the `docker compose` command)

Ports 5432, 8080 and 8090 must be free, together with 9092 for Kafka or 61616 for JMS. The containers, the service and the stub in the tests listen on the loopback interface only. The user names and passwords in the files are for this demonstration.

## Build the service

Run the commands from the root of the repository unless a step changes the directory.

```
mvn -f operations-service/pom.xml package
```

## Run on Kafka

1. Start PostgreSQL and Kafka:

   ```
   docker compose --profile kafka up -d
   ```

2. Wait until both commands succeed:

   ```
   docker compose exec postgres pg_isready -U operations -d operations
   docker compose exec kafka /opt/kafka/bin/kafka-broker-api-versions.sh --bootstrap-server localhost:9092
   ```

3. Start the service and leave it running. It is ready when the log shows `Started OperationsApplication`.

   ```
   java -jar operations-service/target/operations-service-1.0.0.jar --spring.profiles.active=kafka
   ```

4. Run the tests in a second terminal, opened in the root of the repository:

   ```
   cd tpv-tests
   mvn verify
   ```

5. Stop the service with Ctrl+C in the first terminal and remove the containers with their data:

   ```
   docker compose --profile kafka down -v
   ```

## Run on JMS

Stop the Kafka run first: the two runs share the database and the service port.

1. Start PostgreSQL and ActiveMQ Artemis:

   ```
   docker compose --profile jms up -d
   ```

2. Wait until the first command succeeds and the second one shows `AMQ221007: Server is now active`:

   ```
   docker compose exec postgres pg_isready -U operations -d operations
   docker compose logs artemis
   ```

3. Start the service and leave it running:

   ```
   java -jar operations-service/target/operations-service-1.0.0.jar --spring.profiles.active=jms
   ```

4. Run the tests in a second terminal, opened in the root of the repository:

   ```
   cd tpv-tests
   mvn verify -Dtpv.broker=jms
   ```

5. Stop the service with Ctrl+C in the first terminal and remove the containers with their data:

   ```
   docker compose --profile jms down -v
   ```

Artemis stops accepting messages when the disk is more than 90 % full, and the tests then fail on timeouts. Free some disk space and repeat the run.

## Scenarios

| Class | What it checks |
|---|---|
| `CreditOperationIT` | A credit submitted over REST or SOAP is posted once and is correct at all three points. |
| `RedeliveryIT` | A message delivered twice has one business effect. |
| `ErrorPathIT` | A malformed message reaches the dead-letter channel and leaves no posting. |
| `WaitingProtocolIT` | The waiting protocol classifies an operation as completed on time, completed late, not processed or processed incorrectly. |
| `ScreeningIT` | The test plays a downstream screening service on port 8090, which acknowledges at once and decides later. |

The service injects faults by account prefix (`SLOW-`, `LOST-`, `MISAPPLIED-`, `NONIDEMPOTENT-`, see `application.yml`), so `WaitingProtocolIT` passes when it recognizes a fault. The timeouts in the code are example settings for this demonstration service.

## The test that fails on purpose

`RedeliveryIT.missingDeduplicationIsDetected` shows that the model detects a consumer without deduplication. The service posts operations on `NONIDEMPOTENT-` accounts without deduplication, the test delivers one operation twice, finds two postings where one is expected, and fails. The test carries the tag `fault-demo` and is left out of the runs above. With the containers and the service running, start it separately in `tpv-tests`:

```
mvn verify -Dtpv.groups=fault-demo
```

For the JMS run, add `-Dtpv.broker=jms`. Maven ends with `BUILD FAILURE`, and the log shows the failed check: `Validation failed for column: 'postings' found value: '2' expected value: 1`. Every other test is expected to pass.

## Report

Each test writes its steps to `tpv-tests/target/allure-results`. The results open as a report in the Allure command-line tool, which is installed separately.
