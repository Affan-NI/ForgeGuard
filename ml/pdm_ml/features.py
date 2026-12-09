"""Feature definitions shared by training (train.py / notebook) and serving (service/app.py).

Keeping this in ONE module guarantees there is no training/serving skew.
"""
from __future__ import annotations

import numpy as np
import pandas as pd

# ---- internal (short) column names used by every model ---------------------
RAW_FEATURES = ["type", "air_temp", "process_temp", "rpm", "torque", "tool_wear"]
NUMERIC_RAW = ["air_temp", "process_temp", "rpm", "torque", "tool_wear"]
CATEGORICAL = ["type"]

ENGINEERED = ["temp_diff", "power_w", "wear_torque", "strain_ratio", "power_margin", "wear_zone"]
NUMERIC_ENGINEERED = NUMERIC_RAW + ENGINEERED

# ---- mapping from the AI4I csv header to internal names ---------------------
CSV_RENAME = {
    "Type": "type",
    "Air temperature [K]": "air_temp",
    "Process temperature [K]": "process_temp",
    "Rotational speed [rpm]": "rpm",
    "Torque [Nm]": "torque",
    "Tool wear [min]": "tool_wear",
    "Machine failure": "failure",
}
MODES = ["TWF", "HDF", "PWF", "OSF"]          # predictable failure modes
ALL_MODES = MODES + ["RNF"]                   # RNF = random failure (not predictable)

MODE_NAMES = {
    "TWF": "Tool wear failure",
    "HDF": "Heat dissipation failure",
    "PWF": "Power failure",
    "OSF": "Overstrain failure",
    "RNF": "Random failure",
}

# Overstrain limits (min*Nm) per product quality variant, from the AI4I 2020 paper.
OVERSTRAIN_LIMIT = {"L": 11000.0, "M": 12000.0, "H": 13000.0}
POWER_LOW, POWER_HIGH = 3500.0, 9000.0        # W – outside this band => power failure


def add_features(X: pd.DataFrame) -> pd.DataFrame:
    """Add physically-motivated features. Accepts a frame with RAW_FEATURES.

    The derived quantities (temperature difference, mechanical power, wear x torque)
    are the physical variables the dataset documentation uses to define failure modes,
    so they are standard domain-knowledge features for this problem.
    """
    X = X.copy()
    for c in NUMERIC_RAW:                      # SMOTENC may hand back object dtypes
        X[c] = pd.to_numeric(X[c], errors="coerce").astype(float)
    X["type"] = X["type"].astype(str)

    X["temp_diff"] = X["process_temp"] - X["air_temp"]
    X["power_w"] = X["torque"] * X["rpm"] * 2.0 * np.pi / 60.0
    X["wear_torque"] = X["tool_wear"] * X["torque"]
    limit = X["type"].map(OVERSTRAIN_LIMIT).fillna(OVERSTRAIN_LIMIT["L"])
    X["strain_ratio"] = X["wear_torque"] / limit
    X["power_margin"] = np.minimum(X["power_w"] - POWER_LOW, POWER_HIGH - X["power_w"])
    X["wear_zone"] = (X["tool_wear"] >= 200).astype(float)
    return X


def passthrough_raw(X: pd.DataFrame) -> pd.DataFrame:
    """Identity step with dtype clean-up (used by the raw-feature baseline)."""
    X = X.copy()
    for c in NUMERIC_RAW:
        X[c] = pd.to_numeric(X[c], errors="coerce").astype(float)
    X["type"] = X["type"].astype(str)
    return X
