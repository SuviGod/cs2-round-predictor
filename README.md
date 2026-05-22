# CS2 Round Outcome Predictor — Unified Pipeline

A comprehensive machine-learning pipeline for real-time Counter-Strike 2 (CS2) round outcome prediction. This system processes historical match data to train models, bridges live game events to Kafka, performs real-time inference, and visualizes predictions on a web dashboard.

## System Overview

The project is composed of five specialized components that form a complete data processing and prediction loop.

### Architecture & Data Flow

#### 1. Data Preparation (Offline)
- **Data Ingestion**: Raw CS2 demos (`.dem`) are parsed using `awpy` in the **cs2-etl** component.
- **Feature Engineering**: Snapshots are processed and saved as Parquet files.
- **Model Training**: The **cs2-predictor** (Spark MLlib) trains a Logistic Regression model on the Parquet data, producing a `PipelineModel`.

#### 2. Live Prediction Pipeline
- **Data Capture**: The **cs2-kafka-connector** receives Game State Integration (GSI) data from the **CS2 Game Client** via HTTP.
- **Event Streaming**: Raw events are published to Kafka (`cs2.gsi.events`).
- **Real-time Inference**: The **cs2-predictor-inference** (Spark Streaming) consumes events, computes stateful features, and applies the trained model.
- **Prediction Publishing**: CT win probabilities are sent to Kafka (`cs2.gsi.predictions`).
- **Visualization**: The **cs2-predictor-ui** consumes predictions and displays them on a **Browser Dashboard** via WebSockets.
- **Interactive Mode**: Users can also send manual "what-if" feature sets from the UI to the inference service for instant feedback.

---

## Project Structure

| Component | Language/Tech | Purpose |
|---|---|---|
| [**cs2-etl**](./cs2-etl/) | Python / Jupyter | Processes raw CS2 demos into Parquet files for training. |
| [**cs2-predictor**](./cs2-predictor/) | Java / Spark | ML trainer that produces a `PipelineModel` and evaluation metrics. |
| [**cs2-kafka-connector**](./cs2-kafka-connector/) | Java / Spring | HTTP-to-Kafka bridge for CS2 Game State Integration. |
| [**cs2-predictor-inference**](./cs2-predictor-inference/) | Java / Spark | Real-time streaming inference service (Kafka-to-Kafka). |
| [**cs2-predictor-ui**](./cs2-predictor-ui/) | Node.js / React | Live dashboard and manual prediction interface. |

---

## Getting Started

### 1. Data Preparation & Training
If you want to train your own model:
- Follow the [ETL Guide](./cs2-etl/README.md) to convert demos to Parquet.
- Use the [Predictor Guide](./cs2-predictor/README.md) to train the Spark ML model.

### 2. Infrastructure Setup
The live pipeline requires a Kafka or Redpanda broker.
- See the [Broker Requirements](./cs2-kafka-connector/README.md#broker-requirements) for topic specifications.
- A [Local Redpanda Guide](./cs2-kafka-connector/README.md#local-redpanda-guide-docker) is available for quick starts.

### 3. Running the Live Pipeline
To see predictions in real-time:
1.  **Inference**: Start the [inference service](./cs2-predictor-inference/README.md) (requires a trained model).
2.  **UI**: Launch the [web dashboard](./cs2-predictor-ui/README.md).
3.  **Bridge**: Run the [GSI bridge](./cs2-kafka-connector/README.md) and ensure your CS2 client is configured to send events to it.

---

## Configuration

Each project contains `.example` configuration files. You should copy these to their real counterparts (e.g., `config.yaml`) and adjust the settings (Kafka brokers, file paths, etc.) for your environment.

> **Note**: Sensitive credentials and local environment files are excluded from version control via `.gitignore`.
