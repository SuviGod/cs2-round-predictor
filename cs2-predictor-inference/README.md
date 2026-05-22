# cs2-predictor-inference

Real-time CS2 round-outcome inference service. Consumes CS2 Game State Integration
events from Kafka, computes 10 model features (including stateful per-player kill/damage
history over the last 3 rounds), applies a trained Spark `PipelineModel`, and publishes
CT win probabilities back to Kafka.

---

## Requirements

| Requirement | Version |
|---|---|
| Java (JDK) | 17 |
| Apache Maven | 3.9+ |
| Docker | 24+ (for container deployment) |
| Kafka / Redpanda broker | any (PLAINTEXT or SASL_SSL) |
| Trained PipelineModel | from `cs2-predictor` trainer repo |

The application runs in **Spark local mode** — no separate Spark cluster is needed.
Minimum 5 GB of RAM is recommended (`-Xmx4g` is set in `entrypoint.sh`).

---

## System context

```
cs2-gsi-bridge  ──►  Kafka: cs2.gsi.events
                              │
                      cs2-predictor-inference   ◄── this app
                       │               ▲
                       │     Kafka: cs2.gsi.manual.requests   ◄── cs2-predictor-ui
                       │     Kafka: cs2.gsi.manual.responses  ──► cs2-predictor-ui
                       │
                      Kafka: cs2.gsi.predictions
                              │
                      cs2-predictor-ui (live stream)
```

This application sits between two external components:

- **Upstream — `cs2-gsi-bridge`:** A bridge process running alongside CS2 that
  forwards raw Game State Integration JSON payloads to `cs2.gsi.events`. Each
  Kafka record uses the player's Steam ID as the key; the value is the full GSI
  JSON string.
- **Downstream — consumers:** Any service reading `cs2.gsi.predictions`. The
  `cs2-predictor-ui` web app is the primary consumer.
- **Manual predictions — `cs2-predictor-ui`:** The web UI can also send ad-hoc
  feature sets to `cs2.gsi.manual.requests` and receive responses on
  `cs2.gsi.manual.responses`. See [Manual prediction interface](#manual-prediction-interface).
- **Model artifact — `cs2-predictor`:** The trainer repo produces a Spark
  `PipelineModel` saved to disk. This application loads that artifact once at
  startup and uses it for every micro-batch.

---

## Input interface

**Kafka topic:** `cs2.gsi.events`

| Field | Value |
|---|---|
| Record key | Player Steam ID (string) — used as the session key |
| Record value | Raw GSI JSON string |
| Relevant GSI fields | `provider.steamid`, `map.round`, `map.phase`, `round.phase`, `phase_countdowns.phase_ends_in`, `allplayers` |

The application processes events when `round.phase` is `live` or `bomb`. Events
with phase `freezetime` or `over` are consumed silently to maintain stateful
kill/damage history but produce no prediction output.

---

## Output interface

**Kafka topic:** `cs2.gsi.predictions`

| Field | Value |
|---|---|
| Record key | Session key (Steam ID, same as input) |
| Record value | JSON string (see below) |

Output JSON schema:

```json
{
  "sessionKey": "76561198329629332",
  "round": 7,
  "probCtWin": 0.7341,
  "timestamp": 1778534359000
}
```

| Field | Type | Description |
|---|---|---|
| `sessionKey` | string | Steam ID of the game server / player session |
| `round` | integer | Current round number |
| `probCtWin` | float | Model-estimated probability that CT side wins this round (0–1) |
| `timestamp` | long | Event timestamp in epoch milliseconds |

For development, set `output.mode: "console"` to print predictions to stdout
instead of writing to Kafka.

---

## Manual prediction interface

In addition to the live streaming pipeline, the application runs a **manual
prediction daemon** as a background thread. It allows external clients (primarily
the web UI) to submit arbitrary feature sets and receive CT win probabilities
on demand — without a live CS2 session.

### How it works

The feature uses a Kafka request-response pattern over two dedicated topics:

| Topic | Direction | Purpose |
|---|---|---|
| `cs2.gsi.manual.requests` | client → app | Submit a feature set |
| `cs2.gsi.manual.responses` | app → client | Return the probability |

1. Client publishes a request JSON to `cs2.gsi.manual.requests`.
2. The daemon polls the topic (500 ms interval), picks up the request, runs it
   through the loaded `PipelineModel` as a single-row Spark DataFrame, and
   publishes the result to `cs2.gsi.manual.responses`.
3. Client matches the response by `correlationId` (UUID generated per request).
   The `cs2-predictor-ui` server applies a 10-second timeout.

The daemon shares the same `PipelineModel` and `SparkContext` as the main
streaming query. It calls `spark.newSession()` to get a thread-safe view of the
session.

### Request format

Published to `cs2.gsi.manual.requests` (key = `correlationId`, value = JSON):

```json
{
  "correlationId": "a1b2c3d4-...",
  "ctAlive": 3,
  "tAlive": 2,
  "ctTotalHp": 250,
  "tTotalHp": 180,
  "bombPlanted": 0,
  "remainingTime": 45.0,
  "ctAliveKillsPrev3": 4,
  "ctAliveDamagePrev3": 320,
  "tAliveKillsPrev3": 2,
  "tAliveDamagePrev3": 150
}
```

All 10 fields correspond exactly to the model's input features. Because there is
no active session, the `prev3` values must be provided by the caller (the web UI
lets the user enter them manually).

### Response format

Published to `cs2.gsi.manual.responses` (key = `correlationId`, value = JSON):

**Success:**
```json
{
  "correlationId": "a1b2c3d4-...",
  "probCtWin": 0.7564
}
```

**Error:**
```json
{
  "correlationId": "a1b2c3d4-...",
  "error": "reason string"
}
```

---

## Deployment

### Option 1 — Run directly with Maven

Requires Java 17 and Maven installed locally. The trained model must be available
on the local filesystem.

```bash
# Clone and build
git clone <repo-url>
cd cs2-predictor-inference
mvn package -DskipTests

# Run (config path is the first argument)
mvn exec:java -Dexec.args="config/inference-config.yaml"
```

The `exec-maven-plugin` already sets all required `--add-opens` JVM flags and
`-Xmx4g`. Edit `config/inference-config.yaml` to point `model.pipelineModelPath`
at your local model directory.

### Option 2 — Run the fat JAR directly

```bash
mvn package -DskipTests
# The fat JAR is produced at target/cs2-predictor-inference.jar

java \
  --add-opens=java.base/java.lang=ALL-UNNAMED \
  --add-opens=java.base/java.nio=ALL-UNNAMED \
  --add-opens=java.base/sun.nio.ch=ALL-UNNAMED \
  --add-opens=java.base/java.util=ALL-UNNAMED \
  --add-opens=java.base/java.util.concurrent=ALL-UNNAMED \
  --add-opens=java.base/java.util.concurrent.atomic=ALL-UNNAMED \
  --add-opens=java.base/java.io=ALL-UNNAMED \
  --add-opens=java.base/java.net=ALL-UNNAMED \
  --add-opens=java.base/sun.security.action=ALL-UNNAMED \
  --add-opens=java.base/java.lang.invoke=ALL-UNNAMED \
  --add-opens=java.base/java.lang.reflect=ALL-UNNAMED \
  --add-opens=java.base/java.time=ALL-UNNAMED \
  --add-opens=java.base/java.math=ALL-UNNAMED \
  --add-opens=java.base/sun.util.calendar=ALL-UNNAMED \
  -Xmx4g \
  -jar target/cs2-predictor-inference.jar config/inference-config.yaml
```

### Option 3 — Build and run with Docker

The trained model directory must be present in `model/` before building the image
(the Dockerfile bakes it in):

```
cs2-predictor-inference/
└── model/          ← copy pipeline-model/ contents here
    ├── metadata/
    └── stages/
```

```bash
# Build the image
docker build -t cs2-predictor-inference .

# Run (model and config are baked into the image)
docker run --name cs2-predictor-inference --dns 8.8.8.8 \
  cs2-predictor-inference:latest
```

The container uses `config/inference-config-docker.yaml` by default (set via `CMD`
in the Dockerfile). The application needs at least **5 GB of memory** allocated
in Docker Desktop.

### Option 4 — Pull from Docker Hub

A pre-built multi-arch image (amd64 + arm64) is published to Docker Hub:

```bash
docker pull sulimaivan/cs2-predictor-inference:latest

docker run --name cs2-predictor-inference --dns 8.8.8.8 \
  sulimaivan/cs2-predictor-inference:latest
```

The Docker Hub image has the trained model and `inference-config-docker.yaml`
baked in. No volume mounts are required.

---

## Configuration

The config file path is passed as the first command-line argument. If omitted,
the application looks for `config/inference-config.yaml` relative to the working
directory.

### Full reference

```yaml
spark:
  appName: "cs2-predictor-inference"   # Spark UI / log label
  master: "local[4]"                    # local[N] — N parallel threads; no cluster needed
  shufflePartitions: 4                  # keep low for local mode (default 200 is too high)
  triggerIntervalMs: 1000               # micro-batch interval in ms; 1000 matches CS2 GSI throttle

kafkaInput:
  bootstrapServers: "localhost:9092"    # comma-separated host:port list
  topic: "cs2.gsi.events"              # input topic name
  startingOffsets: "latest"            # "latest" for live; "earliest" to replay from start
  groupId: "cs2-predictor-inference"   # Kafka consumer group ID

kafkaOutput:
  bootstrapServers: "localhost:9092"   # may differ from input (separate cluster)
  topic: "cs2.gsi.predictions"         # output topic name

# Optional — omit entirely for a plaintext local broker
kafkaSecurity:
  securityProtocol: "SASL_SSL"         # PLAINTEXT | SASL_SSL | SSL
  saslMechanism: "SCRAM-SHA-256"       # PLAIN | SCRAM-SHA-256 | SCRAM-SHA-512
  saslUsername: "your-username"
  saslPassword: "your-password"

model:
  pipelineModelPath: "/path/to/pipeline-model"   # Spark PipelineModel directory

output:
  mode: "kafka"                        # "kafka" — write to Kafka; "console" — print to stdout
```

### Key settings explained

**`spark.master: "local[4]"`** — Runs Spark in-process with 4 worker threads. Sufficient
for a single-client stream. Increase the thread count on machines with more cores.

**`spark.triggerIntervalMs: 1000`** — Controls the micro-batch interval. CS2 GSI sends
one event per ~0.5 s, so a 1-second trigger processes at most 2 events per batch with
minimal latency.

**`kafkaInput.startingOffsets: "earliest"`** — Set this to replay historical events from
the beginning of the topic. Useful for testing or backfilling predictions.

**`kafkaSecurity`** — The entire block is optional. When absent (or when
`securityProtocol` is `PLAINTEXT`), the application connects without authentication.
Security options are applied identically to both the Spark Kafka source (input),
the Spark Kafka sink (output), and any internal Kafka admin client.

**`output.mode: "console"`** — Disables the Kafka sink entirely and prints prediction
rows to the console. Use this for local development without a downstream consumer.

### Config for Redpanda Serverless (or other managed brokers)

Managed brokers typically require SASL_SSL. Example:

```yaml
kafkaSecurity:
  securityProtocol: "SASL_SSL"
  saslMechanism: "SCRAM-SHA-256"
  saslUsername: "<your-username>"
  saslPassword: "<your-password>"
```

The JAAS config string is constructed internally from `saslUsername` and `saslPassword`
— credentials are never hardcoded in the application.

---

## Project structure

```
cs2-predictor-inference/
├── pom.xml
├── Dockerfile
├── entrypoint.sh
├── config/
│   ├── inference-config.yaml          # local development config
│   └── inference-config-docker.yaml   # config baked into the Docker image
├── model/                             # paste pipeline-model/ contents here before docker build
└── src/main/java/com/cs2predictor/inference/
    ├── Cs2InferenceApplication.java   # entry point
    ├── config/                        # YAML config records + ConfigLoader
    ├── spark/SparkSessionFactory.java
    ├── model/ModelLoader.java
    ├── schema/GsiSchema.java          # Spark StructType for GSI JSON
    └── stream/
        ├── GsiStreamReader.java       # Kafka source
        ├── GsiEventParser.java        # from_json + column extraction
        ├── StatelessFeatureExtractor.java
        ├── SessionStateFunction.java  # flatMapGroupsWithState + MatchSessionState
        └── PredictionSink.java        # Kafka / console output
```