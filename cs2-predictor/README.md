# CS2 Round Outcome Predictor — Training Application

A machine-learning application built with Java and Apache Spark MLlib that predicts the probability of a Counter-Terrorist (CT) team winning a round in Counter-Strike 2 (CS2) based on real-time game snapshots.

The trainer uses Logistic Regression to ensure calibrated probabilities and sub-millisecond inference, processing Parquet files containing match snapshots and producing a deployment-ready `PipelineModel`.

## Requirements

- **Java 17** (required for Spark 4.1.0 compatibility)
- **Apache Maven 3.8+**
- **Hardware**: Recommended 8+ cores and 8GB+ RAM (Spark is configured to use `local[N]` for development).
- **Input Data**: Preprocessed Parquet snapshots (see `PARQUET_SCHEMA.md` for details).

## Setup & Configuration

### Configuration File
The application is configured via `config/training-config.yaml`. This file controls Spark settings, data paths, model hyperparameters, and evaluation metrics.

Key sections in `training-config.yaml`:
- `spark`: Master URL, app name, and shuffle partitions.
- `input`: Path to the input Parquet data.
- `split`: Proportions for training/validation/test sets (match-grouped to prevent data leakage).
- `model`: Logistic regression parameters and hyperparameter grid for `regParam`.
- `evaluation`: Calibration bins and slicing dimensions for metrics.
- `output`: Destination for the trained model and metrics.

### Environment
Ensure your environment has enough heap memory allocated for the Spark driver. In local mode, this is set via JVM arguments (e.g., `-Xmx8g`).

## How to Use

### Development Workflow (Maven)

Use `mvn exec:exec` to run the application with the default configuration. This ensures that the required Java 17 module flags are correctly applied.

```bash
# Compile the project
mvn clean compile

# Run with default config (./config/training-config.yaml)
mvn exec:exec

# Run with a custom configuration file
mvn exec:exec -Dexec.args="./config/my-config.yaml"
```

### Running Tests
Execute unit tests using Maven:
```bash
mvn test
```

## Deployment

### 1. Build the Packaged JAR
Generate a fat-JAR containing all dependencies:
```bash
mvn clean package
```
The artifact will be created at `target/cs2-predictor-0.1.0-SNAPSHOT.jar`.

### 2. Run as a Java Application
When running the JAR directly, you **must** include the Java 17 module flags required by Spark to access internal Java APIs.

```bash
java -Xmx8g \
  --add-opens=java.base/java.lang=ALL-UNNAMED \
  --add-opens=java.base/java.lang.invoke=ALL-UNNAMED \
  --add-opens=java.base/java.lang.reflect=ALL-UNNAMED \
  --add-opens=java.base/java.io=ALL-UNNAMED \
  --add-opens=java.base/java.net=ALL-UNNAMED \
  --add-opens=java.base/java.nio=ALL-UNNAMED \
  --add-opens=java.base/java.util=ALL-UNNAMED \
  --add-opens=java.base/java.util.concurrent=ALL-UNNAMED \
  --add-opens=java.base/java.util.concurrent.atomic=ALL-UNNAMED \
  --add-opens=java.base/sun.nio.ch=ALL-UNNAMED \
  --add-opens=java.base/sun.nio.cs=ALL-UNNAMED \
  --add-opens=java.base/sun.security.action=ALL-UNNAMED \
  --add-opens=java.base/sun.util.calendar=ALL-UNNAMED \
  -jar target/cs2-predictor-0.1.0-SNAPSHOT.jar \
  ./config/training-config.yaml
```

## Output Artifacts
The training process produces a model bundle in the configured `output.modelDir` (default: `models/cs2-predictor/`):
- `pipeline-model/`: The Spark `PipelineModel` for use in inference.
- `metrics.json`: Detailed performance metrics (AUC, Log Loss, Brier score, ECE).
- `model-metadata.json`: Training timestamp, row counts, and best hyperparameters.
- `config.snapshot.yaml`: A copy of the configuration used for the run.
- `reference-predictions/`: (Optional) Test-set predictions for further analysis.
