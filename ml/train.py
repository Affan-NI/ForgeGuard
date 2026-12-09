#!/usr/bin/env python
"""Train all models and write ml/models/pdm_bundle.joblib + metrics.json.

    python train.py            # uses data/ai4i2020.csv
"""
import argparse
from pathlib import Path

from pdm_ml.training import train_and_save

if __name__ == "__main__":
    here = Path(__file__).resolve().parent
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", default=str(here / "data" / "ai4i2020.csv"))
    ap.add_argument("--out", default=str(here / "models"))
    ap.add_argument("--folds", type=int, default=5)
    a = ap.parse_args()
    train_and_save(a.data, a.out, a.folds)
