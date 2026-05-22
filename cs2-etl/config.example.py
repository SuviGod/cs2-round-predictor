# CS2 ETL Configuration Template
# You can use these values in the notebook or as environment variables

# Directory containing .dem files
DEMO_DIR="demos"

# Output path for the processed Parquet file
OUTPUT_PATH="cs2-snapshots/cs2_snapshots.parquet"

# Optional: Process only a single demo for testing
# SINGLE_DEMO="path/to/demo.dem"

# Pipeline settings
SERVER_TICKRATE=128
TARGET_SECONDS_BETWEEN_SNAPSHOTS=0.5
