# CS2 ETL Processor

This repository contains a CS2 demo processing pipeline centered on `cs2_demo_processor.ipynb`. The notebook parses `.dem` match files using `awpy`, builds snapshot-level features, and exports processed data to Parquet.

## Requirements

- Python 3.10+ (Python 3.11 recommended)
- `awpy`
- `numpy`
- `pandas`
- `pyarrow`
- `tqdm`

You can install the required packages with pip:

```bash
pip install awpy numpy pandas pyarrow tqdm
```

If you use a Conda environment, create and activate one before installing:

```bash
conda create -n cs2-etl python=3.11 -y
conda activate cs2-etl
pip install awpy numpy pandas pyarrow tqdm
```

## Files

- `cs2_demo_processor.ipynb` - main processing notebook
- `demos/` - input folder containing `.dem` files
- `cs2-snapshots/` - output folder for Parquet snapshot data
- `PARQUET_SCHEMA.md` - schema documentation for the output data

## How to use

1. Open `cs2_demo_processor.ipynb` in Jupyter or VS Code.
2. Edit the notebook configuration near the top:
   - `DEMO_DIR` - folder containing your `.dem` files
   - `OUTPUT_DIR` - location where the Parquet file should be written
   - `SINGLE_DEMO` - optional single demo file for testing
   - `SERVER_TICKRATE`, `TARGET_SECONDS_BETWEEN_SNAPSHOTS`, and other timing values if you need to customize sample spacing
3. Run the cells sequentially from top to bottom.

The notebook includes:

- demo parsing with `awpy.Demo`
- building valid rounds and per-player round stats
- snapshot grid generation
- instantaneous state aggregation for alive players
- prior-3-round feature construction
- bomb-planted and remaining-time calculation
- final DataFrame validation and export

## Processing a full folder

The notebook exposes a directory-level helper function:

- `process_demo_directory(demo_dir, output_path, pattern="*.dem")`

Example in the notebook:

```python
summary = process_demo_directory(
    demo_dir="demos",
    output_path="cs2-snapshots/cs2_snapshots.parquet",
    pattern="*.dem",
)
```

This will:

- find all matching `.dem` files under `demos/`
- process each demo
- concatenate results into a single Parquet file
- write the output to `cs2-snapshots/cs2_snapshots.parquet`

## Notes

- The notebook uses `match_id` derived from the demo filename stem.
- Invalid or incomplete rounds are filtered out during preprocessing.
- Output columns are cast to typed arrays and validated for nulls.
- If all demos fail, the processing helper raises an error and does not write output.

## Troubleshooting

- If no `.dem` files are found, verify `DEMO_DIR` and the file pattern.
- If parsing fails, ensure the demo files are compatible with `awpy` and the expected CS2 data version.
- If notebook execution is interrupted, rerun from the top after fixing any configuration changes.
