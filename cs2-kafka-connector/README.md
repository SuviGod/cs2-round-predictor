# cs2-gsi-bridge

A lightweight HTTP-to-Kafka bridge for CS2 Game State Integration. It receives raw GSI JSON payloads from the CS2 game client, validates and filters them, and forwards actionable in-game events to a Kafka topic for downstream processing.

```
CS2 game client
    │  HTTP POST (GSI JSON)
    ▼
cs2-gsi-bridge  (this app, port 8080)
    │  Kafka message (key = provider.steamid, value = raw JSON)
    ▼
Kafka topic: cs2.gsi.events
    │
    ▼
cs2-predictor-inference  (Spark Streaming app)
```

Only live, competitive-mode rounds with player data present are forwarded. All other payloads (menu screens, warmup, halftime, non-competitive modes) are silently dropped.

---

## Prerequisites

| Requirement | Version |
|---|---|
| Java | 17+ |
| Maven | 3.9+ (for Maven / fat-jar method) |
| Docker | 24+ (for Docker methods) |
| Kafka broker | reachable from the machine running the bridge |

---

## Configuration

Before starting the bridge, edit `config/bridge-config.yaml`:

```yaml
server:
  port: 8080
  endpointPath: "/gsi"
  authToken: "PredictionModelSecretToken2026"   # must match the token in your CS2 GSI config
  requireCompetitiveMode: true                  # set false to also forward casual/deathmatch

kafka:
  bootstrapServers: "localhost:9092"            # comma-separated list of broker addresses
  topic: "cs2.gsi.events"
  acks: "1"                                     # use "all" for stronger durability
  lingerMs: 5
  compressionType: "lz4"
```

All keys are required. The application will fail to start if any key is missing or the file is not found.

---

## Deployment

### Method 1 — Plain Java (fat jar)

**Build:**
```bash
mvn package -Dmaven.test.skip=true
```
This produces `target/cs2-gsi-bridge-0.0.1-SNAPSHOT.jar` (self-contained, all dependencies included).

**Run:**
```bash
java -jar target/cs2-gsi-bridge-0.0.1-SNAPSHOT.jar
```

The application looks for `config/bridge-config.yaml` relative to the working directory. Make sure the `config/` folder is present next to wherever you run the command from.

---

### Method 2 — Maven (build and run in one step)

```bash
mvn compile exec:java -Dexec.mainClass="com.cs2predictor.gsibridge.GsiBridgeApplication"
```

Or package and run separately:
```bash
mvn package -Dmaven.test.skip=true
java -jar target/cs2-gsi-bridge-0.0.1-SNAPSHOT.jar
```

---

### Method 3 — Docker

The application reads all settings — Kafka bootstrap servers, auth token, topic name — from `config/bridge-config.yaml`. The image ships with a default config, but you will almost always need to supply your own. The way to do this in Docker is to **mount a local directory over `/app/config`** inside the container.

**Step 1.** Create a `config/` directory anywhere on your host and put your `bridge-config.yaml` in it:

```
my-deployment/
└── config/
    └── bridge-config.yaml   ← your real Kafka address, auth token, etc.
```

**Step 2.** Run the container, mounting that directory:

```bash
# Linux / macOS
docker run --rm \
  -p 8080:8080 \
  -v "$(pwd)/config:/app/config" \
  --name cs2-gsi-bridge \
  sulimaivan/cs2-gsi-bridge:latest
```

```powershell
# Windows (PowerShell)
docker run --rm `
  -p 8080:8080 `
  -v "${PWD}/config:/app/config" `
  --name cs2-gsi-bridge `
  sulimaivan/cs2-gsi-bridge:latest
```

> **Note:** `localhost` inside a container refers to the container itself, not your host machine.
> If Kafka runs on your host, use `host.docker.internal:9092` (Docker Desktop) or your host's LAN IP.
> If Kafka runs in another container on the same Docker network, use the container name (e.g. `redpanda:9092`).

#### Option A: Build the image locally

```bash
docker build -t sulimaivan/cs2-gsi-bridge:latest .
```

Then run with the volume mount as shown above.

#### Option B: Pull from Docker Hub

```bash
docker pull sulimaivan/cs2-gsi-bridge:latest
```

Then run with the volume mount as shown above.

---

## Connecting to other components

### Kafka

Set `kafka.bootstrapServers` to the address(es) of your Kafka broker. The bridge publishes to the topic named in `kafka.topic` (default: `cs2.gsi.events`).

If the bridge and Kafka run in the same Docker network, use the container name as the hostname:
```bash
docker run --rm \
  -p 8080:8080 \
  -v "$(pwd)/config:/app/config" \
  --network your-kafka-network \
  --name cs2-gsi-bridge \
  sulimaivan/cs2-gsi-bridge:latest
```

Then set `kafka.bootstrapServers` to e.g. `kafka:9092` (or `redpanda:9092` if using Redpanda).

---

## Broker requirements

The pipeline expects the following Kafka/Redpanda infrastructure.

### Connection
Managed **Redpanda Cloud** (Serverless) is used for production. For local development, a plaintext broker is sufficient.

| Property | Value |
|---|---|
| `bootstrap.servers` | see `config/bridge-config.yaml` |
| Security protocol | `SASL_SSL` (Cloud) / `PLAINTEXT` (Local) |
| SASL mechanism | `SCRAM-SHA-256` (Cloud) |

### Topics
The following topics must be created before running the full pipeline:

| Topic Name | Purpose | Partitions | Retention |
|---|---|---|---|
| `cs2.gsi.events` | GSI bridge output | 1 | 1 hour |
| `cs2.gsi.predictions` | Inference output | 1 | 1 hour |
| `cs2.gsi.manual.requests` | UI manual requests | 1 | 1 hour |
| `cs2.gsi.manual.responses` | Inference manual replies | 1 | 1 hour |

### ACLs
If using a managed service, the user requires:
- `Topic: *` (All)
- `Group: *` (All)
- `Cluster: *` (Describe)

---

## Local Redpanda guide (Docker)

For offline development or testing without Redpanda Cloud, you can run a local Redpanda instance using Docker.

### 1. Build and run
A custom Redpanda image is provided in `docker/redpanda/` (it includes auto-creation of topics).

```powershell
# Build the local broker image
docker build -t cs2-redpanda docker/redpanda

# Run the container
docker run -d --name redpanda-cs2 -p 9092:9092 cs2-redpanda
```

### 2. Configure the bridge
Update your `config/bridge-config.yaml` to point to the local instance:

```yaml
kafka:
  bootstrapServers: "localhost:9092"
  securityProtocol: ""   # leave blank for PLAINTEXT
  saslMechanism: ""
  saslUsername: ""
  saslPassword: ""
```

### 3. Verification
You can use `rpk` (Redpanda CLI) to check the cluster:
```bash
# List topics
docker exec -it redpanda-cs2 rpk topic list
```

---

## CS2 GSI configuration

CS2 sends GSI payloads based on a config file placed inside the CS2 installation.

**File name:** `gamestate_integration_cs2predictor.cfg`

**Location:**

| Platform | Path |
| --- | --- |
| Windows | `C:\Program Files (x86)\Steam\steamapps\common\Counter-Strike Global Offensive\game\csgo\cfg\` |
| Linux | `~/.steam/steam/steamapps/common/Counter-Strike Global Offensive/game/csgo/cfg/` |

**File contents:**

```
"CS2 Predictor"
{
    "uri"               "http://127.0.0.1:8080/gsi"
    "timeout"           "5.0"
    "buffer"            "0.1"
    "throttle"          "0.5"
    "heartbeat"         "10.0"
    "auth"
    {
        "token"         "PredictionModelSecretToken2026"
    }
    "data"
    {
        "provider"               "1"
        "map"                    "1"
        "map_round_wins"         "1"
        "round"                  "1"
        "player_id"              "1"
        "player_state"           "1"
        "allplayers_id"          "1"
        "allplayers_state"       "1"
        "allplayers_match_stats" "1"
        "bomb"                   "1"
        "phase_countdowns"       "1"
    }
}
```

- The `token` value must exactly match `server.authToken` in `bridge-config.yaml`.
- If the bridge runs on a different machine than the game client, replace `127.0.0.1` with the bridge's IP address.
- After placing the file, restart CS2 for the GSI integration to activate.
