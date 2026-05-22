# CS2 Predictor — Web UI

A real-time browser dashboard for Counter-Strike 2 round outcome predictions. It consumes live predictions from Kafka, displays probability charts, round history, and allows manual ad-hoc predictions.

## Requirements

- **Node.js**: version 20 or later (tested with v22)
- **Kafka**: A running Kafka or Redpanda broker (local or cloud)
- **Inference Service**: The Java `cs2-predictor-inference` service must be running for manual predictions to work.
- **Docker** (optional): For containerized deployment.

## Setup & Configuration

### Environment Variables

The application is configured via environment variables. Create a `.env` file or set them in your shell:

| Variable | Default | Description |
|---|---|---|
| `WEB_PORT` | `3000` | HTTP listen port |
| `KAFKA_BROKERS` | `localhost:9092` | Comma-separated broker list |
| `KAFKA_TOPIC` | `cs2.gsi.predictions` | Live prediction topic (read) |
| `MANUAL_REQUEST_TOPIC` | `cs2.gsi.manual.requests` | Manual prediction requests (write) |
| `MANUAL_RESPONSE_TOPIC` | `cs2.gsi.manual.responses` | Manual prediction responses (read) |
| `KAFKA_SASL_MECHANISM` | _(empty)_ | e.g. `scram-sha-256`; enables SSL+SASL when set |
| `KAFKA_SASL_USERNAME` | _(empty)_ | SASL username |
| `KAFKA_SASL_PASSWORD` | _(empty)_ | SASL password |
| `CONSUMER_GROUP` | `cs2-predictor-ui` | Base name for Kafka consumer groups |
| `CLEAR_KEY` | `cs2clear` | Secret key for clearing history in UI |

## Deployment

### Running with Node.js

1. Navigate to the UI directory:
   ```bash
   cd cs2-predictor-ui
   ```
2. Install dependencies:
   ```bash
   npm install
   ```
3. Start the server:
   ```bash
   # Local broker
   WEB_PORT=3000 KAFKA_BROKERS=localhost:9092 node server.js
   
   # Cloud broker with SASL
   KAFKA_BROKERS=your-broker:9092 \
   KAFKA_SASL_MECHANISM=scram-sha-256 \
   KAFKA_SASL_USERNAME=user \
   KAFKA_SASL_PASSWORD=pass \
   node server.js
   ```

### Running with Docker

#### Option A: Pull from Docker Hub (Recommended)

You can run the pre-built image directly from Docker Hub:

```bash
docker run -p 3000:3000 --dns 8.8.8.8 \
  -e KAFKA_BROKERS=your-cloud-broker:9092 \
  -e KAFKA_SASL_MECHANISM=scram-sha-256 \
  -e KAFKA_SASL_USERNAME=user \
  -e KAFKA_SASL_PASSWORD=pass \
  sulimaivan/cs2-predictor-ui:latest
```

#### Option B: Build locally

1. Build the image:
   ```bash
   docker build -t cs2-predictor-ui .
   ```
2. Run the container:
   ```bash
   # Connecting to a local broker (ensure advertised.listeners is set to host.docker.internal)
   docker run -p 3000:3000 \
     -e KAFKA_BROKERS=host.docker.internal:9092 \
     cs2-predictor-ui
     
   # Connecting to Redpanda Serverless (requires --dns 8.8.8.8)
   docker run -p 3000:3000 --dns 8.8.8.8 \
     -e KAFKA_BROKERS=your-cloud-broker:9092 \
     -e KAFKA_SASL_MECHANISM=scram-sha-256 \
     -e KAFKA_SASL_USERNAME=user \
     -e KAFKA_SASL_PASSWORD=pass \
     -e CONSUMER_GROUP=cs2-predictor-ui-prod \
     cs2-predictor-ui
   ```

## Troubleshooting

- **No live data**: If the stream is empty, it might be a "ghost" consumer holding the partition. Change the `CONSUMER_GROUP` environment variable to a fresh value (e.g., `cs2-predictor-ui-2`).
- **Connection errors in Docker**: Ensure you use `--dns 8.8.8.8` when connecting to cloud brokers, as Docker's internal DNS might not resolve advertised hostnames.
- **Local Kafka in Docker**: The broker must advertise `host.docker.internal:9092` so the UI container can reach it.
