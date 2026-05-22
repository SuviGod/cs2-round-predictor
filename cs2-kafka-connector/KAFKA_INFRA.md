# Kafka Infrastructure — CS2 Predictor Pipeline

Managed **Redpanda Cloud** (Serverless, eu-central-1). All pipeline components connect
to the same public endpoint regardless of where they run — no listener split needed.

---

## Connection

| Property             | Value                                                                 |
|----------------------|-----------------------------------------------------------------------|
| `bootstrap.servers`  | `d85nitghvfrjvm53g2ug.any.eu-central-1.mpx.prd.cloud.redpanda.com:9092` |
| Security protocol    | `SASL_SSL`                                                            |
| SASL mechanism       | `SCRAM-SHA-256`                                                       |
| Username             | `cs2-brocker`                                                         |
| Password             | see `config/bridge-config.yaml` (do not commit to public repos)       |

All clients must use TLS + SASL. The local Docker broker setup in `docker/redpanda/`
is kept as a local fallback but is no longer the active environment.

---

## Topics

### `cs2.gsi.events` — GSI bridge output / inference app input

| Property   | Value            |
|------------|------------------|
| Partitions | 1                |
| Replicas   | 3 (cloud minimum)|
| Retention  | 1 hour           |

**Message format:**

| Field   | Value                                                                                      |
|---------|--------------------------------------------------------------------------------------------|
| Key     | `provider.steamid` — routes all events from the same game server to the same partition     |
| Value   | Raw GSI JSON body (String, UTF-8) — forwarded unchanged from CS2                          |
| Headers | none                                                                                       |

Relevant top-level JSON fields the inference app can rely on:

```
provider.steamid    — partition key / session identifier
map.mode            — always "competitive" (bridge filters non-competitive by default)
map.phase           — always "live" (bridge filters warmup/halftime/gameover)
map.name            — map identifier, e.g. "de_dust2"
map.round           — current round number
allplayers          — object keyed by player SteamID; always present and non-empty
round.phase         — "freezetime" | "live" | "over" (bridge does NOT filter on this)
previously          — diff object (fields that changed from last tick); may be absent
```

### `cs2.gsi.predictions` — inference app output

| Property   | Value            |
|------------|------------------|
| Partitions | 1                |
| Replicas   | 3 (cloud minimum)|
| Retention  | 1 hour           |

| Field | Suggested value                                                                             |
|-------|---------------------------------------------------------------------------------------------|
| Key   | `provider.steamid` — keeps prediction and event in the same partition order                 |
| Value | JSON with prediction results + source event metadata                                        |

### `cs2.gsi.manual.requests` — UI manual prediction requests

UI sends a prediction request here; the inference app picks it up and replies on `manual.responses`.

| Property   | Value              |
|------------|--------------------|
| Partitions | 1                  |
| Replicas   | 3 (cloud minimum)  |
| Retention  | 1 hour             |

### `cs2.gsi.manual.responses` — inference app manual prediction replies

| Property   | Value             |
|------------|-------------------|
| Partitions | 1                 |
| Replicas   | 3 (cloud minimum) |
| Retention  | 1 hour            |

---

## Useful `rpk` commands

All commands require the connection flags shown below. Replace `<pass>` with the actual password.

```bash
FLAGS="-X brokers=d85nitghvfrjvm53g2ug.any.eu-central-1.mpx.prd.cloud.redpanda.com:9092 \
       -X tls.enabled=true \
       -X sasl.mechanism=SCRAM-SHA-256 \
       -X user=cs2-brocker \
       -X pass=<pass>"

# list topics
rpk $FLAGS topic list

# tail live messages
rpk $FLAGS topic consume cs2.gsi.events

# consume from the beginning
rpk $FLAGS topic consume cs2.gsi.events --offset start

# describe topic config
rpk $FLAGS topic describe cs2.gsi.events -c

# cluster health
rpk $FLAGS cluster health
```

---

## ACL requirements for cs2-brocker

The user needs the following ACLs in Redpanda Cloud → Security → ACLs:

| Resource type | Name | Operations     |
|---------------|------|----------------|
| Topic         | `*`  | All            |
| Group         | `*`  | All            |
| Cluster       | `*`  | Describe       |

Without the Cluster DESCRIBE ACL, `rpk topic list` returns empty even though
topics exist and produce/consume works.

---

## Local fallback (Docker)

The custom broker image in `docker/redpanda/` still works for offline development.
To use it instead of the cloud cluster, update `config/bridge-config.yaml`:

```yaml
kafka:
  bootstrapServers: "localhost:9092"
  securityProtocol: ""   # blank disables SASL_SSL
  saslMechanism: ""
  saslUsername: ""
  saslPassword: ""
```

Run with:
```bash
docker build -t cs2-redpanda docker/redpanda
docker run -d --name redpanda-cs2 -p 9092:9092 cs2-redpanda
```

---

## Notes

- `bridge-config.yaml` contains the SASL password — do not commit it to a public repository.
  Add it to `.gitignore` or move credentials to environment variables before open-sourcing.
- The bridge uses `acks=all` on the cloud cluster (stronger durability than the local `acks=1`).
- The inference app consumer group ID is not yet assigned — pick one and document it here.
