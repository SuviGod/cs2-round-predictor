# CS2 Predictor: Parquet Snapshot Schema Documentation

This document describes the schema of the Parquet snapshot file expected by the Spark application (`cs2-predictor`). This schema represents a series of game-state samples (snapshots) taken during Counter-Strike 2 matches.

## Data Structure Overview

The application expects a flat Parquet file where each row represents a single point in time (tick) within a match.

### 1. Meta-Information
These columns are used for data partitioning, filtering, and rolling statistics calculation.

| Column | Type | Description |
| :--- | :--- | :--- |
| `match_id` | STRING | Unique identifier for the match. Used to split training/test sets to avoid data leakage. |
| `round_number` | INT | The current round number (typically 1–30+). |
| `tick` | LONG | The specific game tick at which the snapshot was captured. Used to order events and identify the final state of a round. |

### 2. Instantaneous Round State
Current status of players on both sides (Counter-Terrorists - CT, and Terrorists - T).

| Column | Type | Description |
| :--- | :--- | :--- |
| `ct_alive` | INT | Number of CT players currently alive (0–5). |
| `t_alive` | INT | Number of T players currently alive (0–5). |
| `ct_total_hp` | INT | Sum of HP for all living CT players. |
| `t_total_hp` | INT | Sum of HP for all living T players. |
| `ct_min_hp` | INT | The HP of the most wounded (lowest HP) living CT player. |
| `t_min_hp` | INT | The HP of the most wounded (lowest HP) living T player. |
| `ct_players_below50` | INT | Count of CT players with less than 50 HP. |
| `t_players_below50` | INT | Count of T players with less than 50 HP. |

### 3. Economy and Equipment
Financial state and equipment value for both teams.

| Column | Type | Description |
| :--- | :--- | :--- |
| `ct_money` | INT | Current total cash available to the CT team. |
| `t_money` | INT | Current total cash available to the T team. |
| `ct_equip_value` | INT | Total dollar value of weapons and armor currently held by the CT team. |
| `t_equip_value` | INT | Total dollar value of weapons and armor currently held by the T team. |
| `ct_util_value` | INT | Estimated dollar value of grenades (utility) held by the CT team. |
| `t_util_value` | INT | Estimated dollar value of grenades (utility) held by the T team. |

### 4. Bomb and Time
State of the round's objective.

| Column | Type | Description |
| :--- | :--- | :--- |
| `bomb_planted` | BOOLEAN | `true` if the bomb has been planted, `false` otherwise. Rows where this is `null` are filtered out. |
| `bomb_site` | STRING | The site where the bomb is planted ("A", "B"). Use "none" if not planted. |
| `time_remaining` | DOUBLE | Seconds remaining on the round clock or the defuse/explosion timer. |

### 6. Cumulative Round Performance
These columns track performance *accumulated so far in the current round*. They are used to derive "recent form" signals (rolling stats) from previous rounds.

| Column | Type | Description |
| :--- | :--- | :--- |
| `ct_kills_round` | INT | Total kills achieved by the CT team in the current round up to this tick. |
| `t_kills_round` | INT | Total kills achieved by the T team in the current round up to this tick. |
| `ct_deaths_round` | INT | Total deaths suffered by the CT team in the current round up to this tick. |
| `t_deaths_round` | INT | Total deaths suffered by the T team in the current round up to this tick. |
| `ct_damage_round` | INT | Total damage dealt by the CT team in the current round up to this tick. |
| `t_damage_round` | INT | Total damage dealt by the T team in the current round up to this tick. |

### 7. Label (Target Variable)

| Column | Type | Description |
| :--- | :--- | :--- |
| `ct_won` | INT | The ground truth for the model. `1` if the Counter-Terrorists eventually won the round, `0` otherwise. |

## Important Requirements

1.  **No Nulls:** The application expects most feature columns to be populated. `bomb_planted` must not be null.
2.  **Snapshot Frequency:** Snapshots should be taken consistently (e.g., every 128 ticks or every 2 seconds) to ensure a representative distribution of game states.
3.  **Label Consistency:** The `ct_won` value must be identical for all snapshots within the same `match_id` and `round_number`.
4.  **Data Types:** While Parquet is schema-rich, ensure that numeric values are stored as `INT` or `LONG` where appropriate to avoid precision issues during Spark ingestion.
