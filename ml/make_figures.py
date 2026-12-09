"""Regenerate every figure of the report from the trained bundle + metrics.json."""
import json
import warnings
from pathlib import Path

import joblib
import pandas as pd

from pdm_ml import plots, training as T
from pdm_ml.training import or_of_modes

warnings.filterwarnings("ignore")
here = Path(__file__).resolve().parent
out = here.parent / "docs" / "figures"
m = json.loads((here / "models" / "metrics.json").read_text())
b = joblib.load(here / "models" / "pdm_bundle.joblib")
sp = T.split_data(T.load_data(here / "data" / "ai4i2020.csv"))

p_final = or_of_modes({k: mdl.predict_proba(sp["X_test"])[:, 1] for k, mdl in b["mode_models"].items()})
raw = T.build_pipeline("Gradient Boosting", "raw", smote=True).fit(sp["X_dev"], sp["y_dev"])
p_raw = raw.predict_proba(sp["X_test"])[:, 1]

plots.model_comparison(pd.DataFrame(m["cv_comparison"]), out / "model_comparison.png")
plots.confusion(m["test"]["confusion_matrix"], out / "confusion_matrix.png")
plots.roc_pr(sp["y_test"], p_final, p_raw, out / "roc_pr.png")
plots.mode_importance(b["mode_models"], out / "mode_importance.png")
plots.failure_modes(pd.DataFrame(m["failure_modes_test"]), out / "failure_modes.png")
print("figures written to", out)
